package com.oryno.piggy_ledger.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.oryno.piggy_ledger.ui.photoeditor.CropAspectPreset
import com.oryno.piggy_ledger.ui.photoeditor.CropBoxRect
import com.oryno.piggy_ledger.ui.photoeditor.CropDragHandle
import com.oryno.piggy_ledger.ui.photoeditor.PerspectiveQuad
import com.oryno.piggy_ledger.ui.photoeditor.PhotoEditorBitmapEngine
import com.oryno.piggy_ledger.ui.photoeditor.resizeCropBox
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h580dp")
class PhotoEditorTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createSampleImageUri(): Uri {
        val context = RuntimeEnvironment.getApplication()
        val file = File(context.cacheDir, "test_profile_src_${System.nanoTime()}.png")
        val bmp = Bitmap.createBitmap(240, 180, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(244, 63, 94))
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bmp.recycle()
        return Uri.fromFile(file)
    }

    @Test
    fun bitmapEngine_straightenCoverScale_preventsEmptyCorners() {
        val zeroTilt = PhotoEditorBitmapEngine.computeStraightenCoverScale(
            bitmapWidth = 400,
            bitmapHeight = 300,
            quarterTurns = 0,
            baseFitScale = 1f,
            straightenDegrees = 0f,
            cropWidth = 300f,
            cropHeight = 300f
        )
        assertEquals(1f, zeroTilt, 0.001f)

        val tilted = PhotoEditorBitmapEngine.computeStraightenCoverScale(
            bitmapWidth = 400,
            bitmapHeight = 300,
            quarterTurns = 0,
            baseFitScale = 1f,
            straightenDegrees = 15f,
            cropWidth = 300f,
            cropHeight = 300f
        )
        assertTrue("Expected cover scale > 1f for 15 deg tilt, got $tilted", tilted > 1.15f)
    }

    @Test
    fun bitmapEngine_loadOrientedBitmap_supportsAllImageExtensionsAndContentUris() {
        val context = RuntimeEnvironment.getApplication()
        val formats = listOf(
            "png" to Bitmap.CompressFormat.PNG,
            "jpg" to Bitmap.CompressFormat.JPEG,
            "jpeg" to Bitmap.CompressFormat.JPEG,
            "webp" to Bitmap.CompressFormat.WEBP_LOSSY
        )

        formats.forEach { (ext, compressFormat) ->
            val srcFile = File(context.cacheDir, "test_ext_${System.nanoTime()}.$ext")
            val srcBmp = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.rgb(244, 63, 94))
            }
            FileOutputStream(srcFile).use { out ->
                srcBmp.compress(compressFormat, 90, out)
            }
            srcBmp.recycle()

            val loadedFromFile = PhotoEditorBitmapEngine.loadOrientedBitmap(context, Uri.fromFile(srcFile))
            assertNotNull("Expected non-null bitmap for .$ext file URI", loadedFromFile)
            assertEquals(320, loadedFromFile!!.width)
            assertEquals(240, loadedFromFile.height)
            loadedFromFile.recycle()

            // Also verify single-read content:// stream via Robolectric ShadowContentResolver
            val contentUri = Uri.parse("content://com.oryno.piggy_ledger.test/images/photo.$ext")
            val shadowResolver = org.robolectric.Shadows.shadowOf(context.contentResolver)
            shadowResolver.registerInputStream(contentUri, srcFile.inputStream())

            val loadedFromContent = PhotoEditorBitmapEngine.loadOrientedBitmap(context, contentUri)
            assertNotNull("Expected non-null bitmap for .$ext content:// URI", loadedFromContent)
            assertEquals(320, loadedFromContent!!.width)
            assertEquals(240, loadedFromContent.height)
            loadedFromContent.recycle()
            srcFile.delete()
        }
    }

    @Test
    fun bitmapEngine_warpPerspectiveAndCropSave_producesValidOutputFile() {
        val context = RuntimeEnvironment.getApplication()
        val bmp = Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(255, 200, 220))
        }

        val warped = PhotoEditorBitmapEngine.warpPerspectiveBitmap(
            source = bmp,
            quad = PerspectiveQuad(
                topLeft = Offset(0.1f, 0.1f),
                topRight = Offset(0.9f, 0.05f),
                bottomRight = Offset(0.95f, 0.9f),
                bottomLeft = Offset(0.05f, 0.95f)
            )
        )
        assertTrue(warped.width >= 64 && warped.height >= 64)

        val outputUri = PhotoEditorBitmapEngine.cropAndSavePrecise(
            context = context,
            workingBitmap = warped,
            quarterTurns = 1,
            isMirrored = true,
            straightenDegrees = 8f,
            userScale = 1.25f,
            userPan = Offset(10f, -6f),
            cropBox = CropBoxRect(left = 50f, top = 50f, right = 250f, bottom = 250f),
            canvasSize = Size(320f, 360f),
            stagePaddingPx = 24f
        )
        assertNotNull(outputUri)
        val outFile = File(outputUri!!.path!!)
        assertTrue(outFile.exists() && outFile.length() > 0L)
        val decoded = BitmapFactory.decodeFile(outFile.absolutePath)
        assertNotNull(decoded)
        assertEquals(decoded!!.width, decoded.height)
    }

    @Test
    fun cropBoxResize_lockedAspectRatio_preservesSquareProportions() {
        val initial = CropBoxRect(left = 60f, top = 80f, right = 260f, bottom = 280f)
        val resized = resizeCropBox(
            box = initial,
            handle = CropDragHandle.BOTTOM_RIGHT,
            drag = Offset(-40f, -20f),
            lockedRatio = 1f,
            minSize = 60f,
            minX = 16f,
            minY = 16f,
            maxX = 304f,
            maxY = 400f
        )
        assertEquals(resized.width, resized.height, 0.5f)
        assertTrue(resized.left >= 16f && resized.right <= 304f)
    }

    @Test
    fun photoEditor_rendersControls_andOpensAspectRatioBottomSheet() {
        val sampleUri = createSampleImageUri()

        composeRule.setContent {
            PiggyLedgerTheme {
                ImageCropEditorScreen(
                    imageUri = sampleUri,
                    onDismiss = {},
                    onConfirm = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5000L) {
            composeRule.onAllNodesWithTag("photo_editor_loading").fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("photo_editor_root").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_editor_top_close")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("photo_editor_aspect_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        assertTrue(composeRule.onAllNodesWithTag("photo_editor_top_straighten").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("photo_editor_top_mirror").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("photo_editor_top_rotate").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("photo_editor_top_perspective").fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("photo_tool_crop").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_tool_straighten").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_tool_rotate").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_tool_perspective").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("photo_tool_mirror").performScrollTo().assertIsDisplayed()

        // Tap Crop explicitly to activate crop frame, then open Aspect Ratio BottomSheet menu
        composeRule.onNodeWithTag("photo_tool_crop").performScrollTo().performClick()
        composeRule.onNodeWithTag("photo_editor_aspect_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("photo_editor_aspect_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("aspect_sheet_circle_guide_switch").assertIsDisplayed().assertIsOff()
        composeRule.onNodeWithTag("aspect_preset_freeform").assertIsDisplayed()
        composeRule.onNodeWithTag("aspect_preset_square").assertIsDisplayed()

        composeRule.onNodeWithTag("aspect_preset_ratio_16_9").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("photo_editor_aspect_sheet").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun photoEditor_subModesAndUndoRedoAndExport_workEndToEnd() {
        val sampleUri = createSampleImageUri()
        var confirmedUri: Uri? = null

        composeRule.setContent {
            PiggyLedgerTheme {
                ImageCropEditorScreen(
                    imageUri = sampleUri,
                    onDismiss = {},
                    onConfirm = { confirmedUri = it }
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5000L) {
            composeRule.onAllNodesWithTag("photo_editor_loading").fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_editor_done_button").assertIsEnabled()

        // Bottom-dock Mirror & Rotate push Undo entries
        composeRule.onNodeWithTag("photo_tool_mirror").performScrollTo().performClick()
        composeRule.onNodeWithTag("photo_tool_rotate").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("photo_editor_hold_original").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_editor_undo").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_editor_redo").assertIsEnabled()

        // Enter Straighten framing mode and return via Done
        composeRule.onNodeWithTag("photo_tool_straighten").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_editor_straighten_ruler").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_editor_done_button").performClick()
        composeRule.waitForIdle()

        // Enter Perspective mode and return cleanly via Cancel
        composeRule.onNodeWithTag("photo_tool_perspective").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_editor_reset_button").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_editor_bottom_cancel").performClick()
        composeRule.waitForIdle()

        // Confirm final export
        composeRule.onNodeWithTag("photo_editor_done_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5000L) {
            confirmedUri != null
        }

        assertNotNull(confirmedUri)
        val outFile = File(confirmedUri!!.path!!)
        assertTrue(outFile.exists() && outFile.length() > 0L)
    }
}
