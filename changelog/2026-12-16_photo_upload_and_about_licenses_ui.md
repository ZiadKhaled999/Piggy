# Changelog — 2026-12-16 (Photo Editor Image Load/Upload Fix & About/Licenses Floating Header Redesign)

## Summary
Fixed the photo editor failure that blocked loading and uploading images across all formats/extensions, replaced the solid top header bars on About and Open Source Licenses with a floating circular back button matching the AI Chat screen, and simplified the Open Source Licenses cards to link directly to each library's webpage in the in-app WebView.

---

## Changes

### 1. Multi-Extension Photo Editor Loading & Profile Upload Fix
- **`ui/photoeditor/PhotoEditorBitmapEngine.kt`**:
  - Fixed a critical bug in `loadOrientedBitmap()` where `BitmapFactory.decodeStream(..., inJustDecodeBounds = true)` returned `null` and triggered an early `?: return null` for all image formats.
  - Added Android 9+ (`Build.VERSION_CODES.P`) `ImageDecoder` decoding with `ALLOCATOR_SOFTWARE` and target downscaling to support JPEG, PNG, WebP, HEIC/HEIF, AVIF, GIF, BMP, and automatic EXIF orientation handling in a single read.
  - Added single-pass temporary file buffering fallback for `content://` URIs and pre-API 28 devices so transient Photo Picker / third-party URIs are never opened multiple times.
- **`ui/ProfileSettingsView.kt`**:
  - Handled `file://` cropped output URIs cleanly via direct file copy before `Clerk.user.setProfileImage(...)`.
  - Surfaced `ClerkResult.Failure` messages in the profile status banner instead of silently failing, and cleaned up Clerk's `compressed_` cache sidecar files.
- **`ui/auth/AuthRoutesAndState.kt`**:
  - Consolidated `renderTransformedAvatarJpeg` decoding onto `PhotoEditorBitmapEngine.loadOrientedBitmap(...)` and cleaned up `compressed_` cache files after sign-up avatar upload.

### 2. About & Open Source Licenses Floating Header and Direct Link Cards
- **`ui/AboutScreen.kt`**:
  - Removed the solid top header bar above the scroll container so content scrolls full-bleed underneath a floating circular back button (`about_back_button`) matching `AiChatScreen`.
- **`ui/AboutLicensesAndWebView.kt`**:
  - Removed the solid sticky top header on `OpenSourceLicensesScreen` and replaced it with a floating circular back button (`licenses_back_button`), moving the page title and subtitle into the scrollable `LazyColumn`.
  - Simplified each license card to show the library name and `author • licenseType` with a trailing `OpenInNew` link icon, opening `DarkPinkWebViewScreen` directly on card tap without an intermediate bottom sheet.

### 3. Tests
- **`app/src/test/java/com/oryno/piggy_ledger/ui/PhotoEditorTest.kt`**: Added `bitmapEngine_loadOrientedBitmap_supportsAllImageExtensionsAndContentUris` covering PNG, JPG, JPEG, WEBP, `file://`, and `content://` URIs.
- **`app/src/test/java/com/oryno/piggy_ledger/ui/AboutLicensesScreenTest.kt`**: Added Robolectric Compose UI test verifying the floating back button, touch target size, and direct URL redirect on license card click.
