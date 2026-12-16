package com.oryno.piggy_ledger.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.photoeditor.AspectRatioBottomSheet
import com.oryno.piggy_ledger.ui.photoeditor.CropAspectPreset
import com.oryno.piggy_ledger.ui.photoeditor.CropBoxRect
import com.oryno.piggy_ledger.ui.photoeditor.CropOverlayCanvas
import com.oryno.piggy_ledger.ui.photoeditor.EditorSubMode
import com.oryno.piggy_ledger.ui.photoeditor.EditorTool
import com.oryno.piggy_ledger.ui.photoeditor.PerspectiveOverlayCanvas
import com.oryno.piggy_ledger.ui.photoeditor.PerspectiveQuad
import com.oryno.piggy_ledger.ui.photoeditor.PhotoEditorBitmapEngine
import com.oryno.piggy_ledger.ui.photoeditor.PhotoEditorBottomDock
import com.oryno.piggy_ledger.ui.photoeditor.PhotoEditorSnapshot
import com.oryno.piggy_ledger.ui.photoeditor.PhotoEditorTopUtilityBar
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Composable
fun ImageCropEditorDialog(
    imageUri: Uri,
    onDismiss: () -> Unit,
    onConfirm: (Uri) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        ImageCropEditorScreen(
            imageUri = imageUri,
            onDismiss = onDismiss,
            onConfirm = onConfirm
        )
    }
}

@Composable
fun ImageCropEditorScreen(
    imageUri: Uri,
    onDismiss: () -> Unit,
    onConfirm: (Uri) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val stagePaddingPx = with(density) { 24.dp.toPx() }

    var rawBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var workingBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isProcessing by remember { mutableStateOf(false) }

    // Sub-mode & Menu sheets
    var subMode by remember { mutableStateOf(EditorSubMode.MAIN_CROP) }
    var activeTool by remember { mutableStateOf(EditorTool.CROP) }
    var showAspectSheet by remember { mutableStateOf(false) }

    // Transform State
    var totalQuarterTurns by remember { mutableIntStateOf(0) }
    var straightenDegrees by remember { mutableFloatStateOf(0f) }
    var isMirrored by remember { mutableStateOf(false) }
    var userScale by remember { mutableFloatStateOf(1f) }
    var userPan by remember { mutableStateOf(Offset.Zero) }
    var aspectPreset by remember { mutableStateOf(CropAspectPreset.SQUARE) }
    var showCircleGuide by remember { mutableStateOf(true) }
    var cropBox by remember { mutableStateOf(CropBoxRect()) }
    var committedPerspectiveQuad by remember { mutableStateOf(PerspectiveQuad.Identity) }
    var draftPerspectiveQuad by remember { mutableStateOf(PerspectiveQuad.Identity) }

    // Canvas & gesture tracking
    var canvasSize by remember { mutableStateOf(Size.Zero) }
    var isCropInitialized by remember { mutableStateOf(false) }
    var isDraggingCrop by remember { mutableStateOf(false) }
    var isScrubbingStraighten by remember { mutableStateOf(false) }
    var isHoldingOriginal by remember { mutableStateOf(false) }

    // Undo / Redo Stacks
    val undoStack = remember { mutableStateListOf<PhotoEditorSnapshot>() }
    val redoStack = remember { mutableStateListOf<PhotoEditorSnapshot>() }
    var preSubModeSnapshot by remember { mutableStateOf<PhotoEditorSnapshot?>(null) }
    var gestureUndoPushed by remember { mutableStateOf(false) }

    val quarterTurnsMod = ((totalQuarterTurns % 4) + 4) % 4
    val animatedQuarterRotation by animateFloatAsState(
        targetValue = totalQuarterTurns * 90f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "quarterRotation"
    )
    val animatedMirrorScaleX by animateFloatAsState(
        targetValue = if (isMirrored) -1f else 1f,
        animationSpec = tween(durationMillis = 200),
        label = "mirrorFlip"
    )
    val animatedZoom by animateFloatAsState(
        targetValue = userScale,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "zoomScale"
    )

    val bitmapPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }

    val hasModifications = remember(
        quarterTurnsMod,
        straightenDegrees,
        isMirrored,
        userScale,
        userPan,
        committedPerspectiveQuad,
        draftPerspectiveQuad,
        subMode
    ) {
        quarterTurnsMod != 0 ||
            abs(straightenDegrees) >= 0.1f ||
            isMirrored ||
            abs(userScale - 1f) >= 0.02f ||
            userPan.getDistance() >= 2f ||
            !committedPerspectiveQuad.isIdentity ||
            (subMode == EditorSubMode.PERSPECTIVE_QUAD && !draftPerspectiveQuad.isIdentity)
    }

    fun captureSnapshot(): PhotoEditorSnapshot = PhotoEditorSnapshot(
        quarterTurns = quarterTurnsMod,
        straightenDegrees = straightenDegrees,
        isMirrored = isMirrored,
        userScale = userScale,
        userPan = userPan,
        aspectPreset = aspectPreset,
        showCircleGuide = showCircleGuide,
        cropBox = cropBox,
        committedPerspectiveQuad = committedPerspectiveQuad
    )

    fun pushUndo(snapshot: PhotoEditorSnapshot = captureSnapshot()) {
        undoStack.add(snapshot)
        if (undoStack.size > 30) undoStack.removeAt(0)
        redoStack.clear()
    }

    fun applySnapshot(snap: PhotoEditorSnapshot) {
        totalQuarterTurns = snap.quarterTurns
        straightenDegrees = snap.straightenDegrees
        isMirrored = snap.isMirrored
        userScale = snap.userScale
        userPan = snap.userPan
        aspectPreset = snap.aspectPreset
        showCircleGuide = snap.showCircleGuide
        cropBox = snap.cropBox
        if (snap.committedPerspectiveQuad != committedPerspectiveQuad) {
            committedPerspectiveQuad = snap.committedPerspectiveQuad
            rawBitmap?.let { raw ->
                workingBitmap = PhotoEditorBitmapEngine.warpPerspectiveBitmap(raw, snap.committedPerspectiveQuad)
            }
        }
    }

    fun recalcCropBox(preset: CropAspectPreset = aspectPreset, turns: Int = quarterTurnsMod) {
        val bmp = workingBitmap ?: return
        if (canvasSize.width <= 0f || canvasSize.height <= 0f) return
        cropBox = PhotoEditorBitmapEngine.computeCropBoxForPreset(
            preset = preset,
            bitmapWidth = bmp.width,
            bitmapHeight = bmp.height,
            quarterTurns = turns,
            canvasSize = canvasSize,
            stagePaddingPx = stagePaddingPx
        )
    }

    fun resetAllEdits() {
        pushUndo()
        totalQuarterTurns = 0
        straightenDegrees = 0f
        isMirrored = false
        userScale = 1f
        userPan = Offset.Zero
        committedPerspectiveQuad = PerspectiveQuad.Identity
        draftPerspectiveQuad = PerspectiveQuad.Identity
        workingBitmap = rawBitmap
        recalcCropBox(preset = aspectPreset, turns = 0)
    }

    val isReady = !isLoading && workingBitmap != null && rawBitmap != null && canvasSize.width > 0f

    // Load oriented source bitmap once
    LaunchedEffect(imageUri) {
        isLoading = true
        val loaded = withContext(Dispatchers.IO) {
            try {
                PhotoEditorBitmapEngine.loadOrientedBitmap(context, imageUri)
            } catch (e: Exception) {
                Log.e("ImageCropEditor", "Failed to load bitmap", e)
                null
            }
        }
        rawBitmap = loaded
        workingBitmap = loaded
        isLoading = false
        if (loaded != null && canvasSize.width > 0f && canvasSize.height > 0f && !isCropInitialized) {
            recalcCropBox()
            isCropInitialized = true
        }
    }

    BackHandler {
        when {
            showAspectSheet -> showAspectSheet = false
            subMode != EditorSubMode.MAIN_CROP -> {
                preSubModeSnapshot?.let { applySnapshot(it) }
                preSubModeSnapshot = null
                subMode = EditorSubMode.MAIN_CROP
                activeTool = EditorTool.CROP
            }
            else -> onDismiss()
        }
    }

    if (showAspectSheet) {
        AspectRatioBottomSheet(
            selectedPreset = aspectPreset,
            showCircleGuide = showCircleGuide,
            onSelectPreset = { preset ->
                pushUndo()
                aspectPreset = preset
                recalcCropBox(preset = preset)
                showAspectSheet = false
            },
            onToggleCircleGuide = { enabled ->
                pushUndo()
                showCircleGuide = enabled
            },
            onDismiss = { showAspectSheet = false }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("photo_editor_root")
    ) {
        // Piggy Ledger Pink Mist Light Background
        PinkLightStromalBackground(modifier = Modifier.fillMaxSize())

        Column(modifier = Modifier.fillMaxSize()) {
            PhotoEditorTopUtilityBar(
                subMode = subMode,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                isMirrored = isMirrored,
                straightenDegrees = straightenDegrees,
                aspectPreset = aspectPreset,
                onCloseClick = {
                    if (subMode != EditorSubMode.MAIN_CROP) {
                        preSubModeSnapshot?.let { applySnapshot(it) }
                        preSubModeSnapshot = null
                        subMode = EditorSubMode.MAIN_CROP
                        activeTool = EditorTool.CROP
                    } else {
                        onDismiss()
                    }
                },
                onUndoClick = {
                    if (undoStack.isNotEmpty()) {
                        val prev = undoStack.removeAt(undoStack.lastIndex)
                        redoStack.add(captureSnapshot())
                        applySnapshot(prev)
                    }
                },
                onRedoClick = {
                    if (redoStack.isNotEmpty()) {
                        val next = redoStack.removeAt(redoStack.lastIndex)
                        undoStack.add(captureSnapshot())
                        applySnapshot(next)
                    }
                },
                onToggleStraightenClick = {
                    if (!isReady) return@PhotoEditorTopUtilityBar
                    preSubModeSnapshot = captureSnapshot()
                    subMode = EditorSubMode.STRAIGHTEN_FRAMING
                    activeTool = EditorTool.STRAIGHTEN
                },
                onOpenAspectSheetClick = { if (isReady) showAspectSheet = true },
                onMirrorClick = {
                    if (!isReady) return@PhotoEditorTopUtilityBar
                    pushUndo()
                    isMirrored = !isMirrored
                },
                onRotate90Click = {
                    if (!isReady) return@PhotoEditorTopUtilityBar
                    pushUndo()
                    val delta = if (isMirrored) -1 else 1
                    totalQuarterTurns += delta
                    val nextTurns = ((totalQuarterTurns % 4) + 4) % 4
                    recalcCropBox(turns = nextTurns)
                },
                onOpenPerspectiveClick = {
                    if (!isReady) return@PhotoEditorTopUtilityBar
                    draftPerspectiveQuad = committedPerspectiveQuad
                    if (preSubModeSnapshot == null) {
                        preSubModeSnapshot = captureSnapshot()
                    }
                    subMode = EditorSubMode.PERSPECTIVE_QUAD
                    activeTool = EditorTool.PERSPECTIVE
                }
            )

            // Main Interactive Canvas Stage
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .onGloballyPositioned { coords ->
                        val newSize = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
                        if (newSize != canvasSize && newSize.width > 0f && newSize.height > 0f) {
                            canvasSize = newSize
                            if (!isCropInitialized && workingBitmap != null) {
                                recalcCropBox()
                                isCropInitialized = true
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = PinkPrimary,
                        modifier = Modifier.testTag("photo_editor_loading")
                    )
                } else if (workingBitmap != null && rawBitmap != null) {
                    val activeBmp = if (isHoldingOriginal || subMode == EditorSubMode.PERSPECTIVE_QUAD) {
                        rawBitmap!!
                    } else {
                        workingBitmap!!
                    }

                    LaunchedEffect(workingBitmap, canvasSize) {
                        if (!isCropInitialized && canvasSize.width > 0f && canvasSize.height > 0f) {
                            recalcCropBox()
                            isCropInitialized = true
                        }
                    }

                    if (subMode == EditorSubMode.PERSPECTIVE_QUAD && !isHoldingOriginal) {
                        // Perspective stage: show raw bitmap fitted cleanly with 4 draggable corners + loupe
                        val baseFit = PhotoEditorBitmapEngine.computeBaseFitScale(
                            bitmapWidth = activeBmp.width,
                            bitmapHeight = activeBmp.height,
                            quarterTurns = 0,
                            canvasSize = canvasSize,
                            stagePaddingPx = stagePaddingPx
                        )
                        val dispW = activeBmp.width * baseFit
                        val dispH = activeBmp.height * baseFit
                        val imageRect = Rect(
                            left = (canvasSize.width - dispW) / 2f,
                            top = (canvasSize.height - dispH) / 2f,
                            right = (canvasSize.width + dispW) / 2f,
                            bottom = (canvasSize.height + dispH) / 2f
                        )

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val perspMatrix = Matrix().apply {
                                postScale(baseFit, baseFit)
                                postTranslate(imageRect.left, imageRect.top)
                            }
                            drawIntoCanvas { canvas ->
                                canvas.nativeCanvas.drawBitmap(activeBmp, perspMatrix, bitmapPaint)
                            }
                        }

                        PerspectiveOverlayCanvas(
                            bitmap = activeBmp,
                            imageDisplayRect = imageRect,
                            quad = draftPerspectiveQuad,
                            onQuadDragStart = {},
                            onQuadChanged = { draftPerspectiveQuad = it },
                            onQuadDragEnd = {}
                        )
                    } else {
                        // Crop / Straighten / Hold-Original Stage with pinch, pan, double-tap zoom
                        val displayBaseFit = if (isHoldingOriginal) {
                            PhotoEditorBitmapEngine.computeBaseFitScale(
                                bitmapWidth = activeBmp.width,
                                bitmapHeight = activeBmp.height,
                                quarterTurns = 0,
                                canvasSize = canvasSize,
                                stagePaddingPx = stagePaddingPx
                            )
                        } else {
                            PhotoEditorBitmapEngine.computeBaseFitScale(
                                bitmapWidth = activeBmp.width,
                                bitmapHeight = activeBmp.height,
                                quarterTurns = quarterTurnsMod,
                                canvasSize = canvasSize,
                                stagePaddingPx = stagePaddingPx
                            )
                        }

                        val straightenCover = if (isHoldingOriginal) 1f else {
                            PhotoEditorBitmapEngine.computeStraightenCoverScale(
                                bitmapWidth = activeBmp.width,
                                bitmapHeight = activeBmp.height,
                                quarterTurns = quarterTurnsMod,
                                baseFitScale = displayBaseFit,
                                straightenDegrees = straightenDegrees,
                                cropWidth = cropBox.width,
                                cropHeight = cropBox.height
                            )
                        }

                        val displayEffectiveScale = if (isHoldingOriginal) 1f else max(animatedZoom, straightenCover)

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(canvasSize, cropBox, workingBitmap, subMode) {
                                    if (isHoldingOriginal) return@pointerInput
                                    detectTapGestures(
                                        onDoubleTap = { tapOffset ->
                                            pushUndo()
                                            if (userScale > 1.15f) {
                                                userScale = 1f
                                                userPan = Offset.Zero
                                            } else {
                                                val targetScale = 2.2f
                                                val center = Offset(canvasSize.width / 2f, canvasSize.height / 2f)
                                                val deltaToCenter = (center - tapOffset) * (targetScale - 1f)
                                                userScale = targetScale
                                                userPan = PhotoEditorBitmapEngine.clampPan(
                                                    pan = userPan + deltaToCenter,
                                                    bitmapWidth = activeBmp.width,
                                                    bitmapHeight = activeBmp.height,
                                                    quarterTurns = quarterTurnsMod,
                                                    baseFitScale = displayBaseFit,
                                                    effectiveScale = max(targetScale, straightenCover),
                                                    cropBox = cropBox,
                                                    canvasSize = canvasSize
                                                )
                                            }
                                        }
                                    )
                                }
                                .pointerInput(canvasSize, cropBox, workingBitmap, quarterTurnsMod, straightenDegrees) {
                                    if (isHoldingOriginal) return@pointerInput
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        if (!gestureUndoPushed) {
                                            pushUndo()
                                            gestureUndoPushed = true
                                        }
                                        val nextScale = (userScale * zoom).coerceIn(1f, 6f)
                                        userScale = nextScale
                                        val nextEffective = max(nextScale, straightenCover)
                                        userPan = PhotoEditorBitmapEngine.clampPan(
                                            pan = userPan + pan,
                                            bitmapWidth = activeBmp.width,
                                            bitmapHeight = activeBmp.height,
                                            quarterTurns = quarterTurnsMod,
                                            baseFitScale = displayBaseFit,
                                            effectiveScale = nextEffective,
                                            cropBox = cropBox,
                                            canvasSize = canvasSize
                                        )
                                    }
                                }
                                .pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            if (event.changes.all { !it.pressed }) {
                                                gestureUndoPushed = false
                                            }
                                        }
                                    }
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val matrix = if (isHoldingOriginal) {
                                    PhotoEditorBitmapEngine.buildDisplayMatrix(
                                        bitmapWidth = activeBmp.width,
                                        bitmapHeight = activeBmp.height,
                                        baseFitScale = displayBaseFit,
                                        quarterTurns = 0,
                                        isMirrored = false,
                                        straightenDegrees = 0f,
                                        effectiveScale = 1f,
                                        userPan = Offset.Zero,
                                        canvasCenter = Offset(size.width / 2f, size.height / 2f)
                                    )
                                } else {
                                    Matrix().apply {
                                        postTranslate(-activeBmp.width / 2f, -activeBmp.height / 2f)
                                        postScale(displayBaseFit, displayBaseFit)
                                        postRotate(animatedQuarterRotation)
                                        postScale(animatedMirrorScaleX, 1f)
                                        postRotate(straightenDegrees)
                                        postScale(displayEffectiveScale, displayEffectiveScale)
                                        postTranslate(size.width / 2f + userPan.x, size.height / 2f + userPan.y)
                                    }
                                }
                                drawIntoCanvas { canvas ->
                                    canvas.nativeCanvas.drawBitmap(activeBmp, matrix, bitmapPaint)
                                }
                            }

                            if (!isHoldingOriginal) {
                                val rotAspect = run {
                                    val w = if (quarterTurnsMod % 2 == 0) activeBmp.width else activeBmp.height
                                    val h = if (quarterTurnsMod % 2 == 0) activeBmp.height else activeBmp.width
                                    w.toFloat() / h.toFloat().coerceAtLeast(1f)
                                }
                                CropOverlayCanvas(
                                    cropBox = cropBox,
                                    canvasSize = canvasSize,
                                    lockedRatio = aspectPreset.resolveRatio(rotAspect),
                                    showCircleGuide = showCircleGuide,
                                    showFineGrid = isScrubbingStraighten || isDraggingCrop,
                                    onCropDragStart = {
                                        pushUndo()
                                        isDraggingCrop = true
                                    },
                                    onCropBoxChanged = { cropBox = it },
                                    onCropDragEnd = { isDraggingCrop = false }
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.photo_editor_load_error),
                        color = TextLight,
                        fontSize = 15.sp
                    )
                }
            }

            PhotoEditorBottomDock(
                subMode = subMode,
                activeTool = activeTool,
                isMirrored = isMirrored,
                hasModifications = hasModifications,
                isReady = isReady,
                isProcessing = isProcessing,
                straightenDegrees = straightenDegrees,
                onToolSelected = { tool ->
                    when (tool) {
                        EditorTool.CROP -> {
                            if (activeTool == EditorTool.CROP) {
                                showAspectSheet = true
                            }
                            activeTool = EditorTool.CROP
                        }
                        EditorTool.STRAIGHTEN -> {
                            preSubModeSnapshot = captureSnapshot()
                            subMode = EditorSubMode.STRAIGHTEN_FRAMING
                            activeTool = EditorTool.STRAIGHTEN
                        }
                        EditorTool.ROTATE -> {
                            pushUndo()
                            val delta = if (isMirrored) -1 else 1
                            totalQuarterTurns += delta
                            val nextTurns = ((totalQuarterTurns % 4) + 4) % 4
                            recalcCropBox(turns = nextTurns)
                        }
                        EditorTool.PERSPECTIVE -> {
                            preSubModeSnapshot = captureSnapshot()
                            draftPerspectiveQuad = committedPerspectiveQuad
                            subMode = EditorSubMode.PERSPECTIVE_QUAD
                            activeTool = EditorTool.PERSPECTIVE
                        }
                        EditorTool.MIRROR -> {
                            pushUndo()
                            isMirrored = !isMirrored
                        }
                    }
                },
                onHoldOriginalChanged = { holding -> isHoldingOriginal = holding },
                onStraightenDragStart = { isScrubbingStraighten = true },
                onStraightenChange = { straightenDegrees = it },
                onStraightenDragEnd = { isScrubbingStraighten = false },
                onResetClick = {
                    if (subMode == EditorSubMode.PERSPECTIVE_QUAD) {
                        draftPerspectiveQuad = PerspectiveQuad.Identity
                    } else {
                        resetAllEdits()
                    }
                },
                onCancelClick = {
                    when (subMode) {
                        EditorSubMode.STRAIGHTEN_FRAMING -> {
                            preSubModeSnapshot?.let { applySnapshot(it) }
                            preSubModeSnapshot = null
                            subMode = EditorSubMode.MAIN_CROP
                            activeTool = EditorTool.CROP
                        }
                        EditorSubMode.PERSPECTIVE_QUAD -> {
                            draftPerspectiveQuad = committedPerspectiveQuad
                            preSubModeSnapshot = null
                            subMode = EditorSubMode.MAIN_CROP
                            activeTool = EditorTool.CROP
                        }
                        EditorSubMode.MAIN_CROP -> onDismiss()
                    }
                },
                onConfirmClick = {
                    when (subMode) {
                        EditorSubMode.STRAIGHTEN_FRAMING -> {
                            preSubModeSnapshot?.let { pushUndo(it) }
                            preSubModeSnapshot = null
                            subMode = EditorSubMode.MAIN_CROP
                            activeTool = EditorTool.CROP
                        }
                        EditorSubMode.PERSPECTIVE_QUAD -> {
                            val raw = rawBitmap ?: return@PhotoEditorBottomDock
                            isProcessing = true
                            scope.launch {
                                val warped = withContext(Dispatchers.IO) {
                                    PhotoEditorBitmapEngine.warpPerspectiveBitmap(raw, draftPerspectiveQuad)
                                }
                                preSubModeSnapshot?.let { pushUndo(it) }
                                preSubModeSnapshot = null
                                committedPerspectiveQuad = draftPerspectiveQuad
                                workingBitmap = warped
                                userPan = Offset.Zero
                                userScale = 1f
                                subMode = EditorSubMode.MAIN_CROP
                                activeTool = EditorTool.CROP
                                isProcessing = false
                                recalcCropBox()
                            }
                        }
                        EditorSubMode.MAIN_CROP -> {
                            val bmp = workingBitmap ?: return@PhotoEditorBottomDock
                            if (isProcessing) return@PhotoEditorBottomDock
                            isProcessing = true
                            scope.launch {
                                try {
                                    val croppedUri = withContext(Dispatchers.IO) {
                                        PhotoEditorBitmapEngine.cropAndSavePrecise(
                                            context = context,
                                            workingBitmap = bmp,
                                            quarterTurns = quarterTurnsMod,
                                            isMirrored = isMirrored,
                                            straightenDegrees = straightenDegrees,
                                            userScale = userScale,
                                            userPan = userPan,
                                            cropBox = cropBox,
                                            canvasSize = canvasSize,
                                            stagePaddingPx = stagePaddingPx
                                        )
                                    }
                                    if (croppedUri != null) {
                                        onConfirm(croppedUri)
                                    } else {
                                        isProcessing = false
                                    }
                                } catch (e: Exception) {
                                    Log.e("ImageCropEditor", "Crop export failed", e)
                                    isProcessing = false
                                }
                            }
                        }
                    }
                }
            )
        }
    }
}
