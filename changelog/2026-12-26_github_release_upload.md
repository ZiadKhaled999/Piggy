# GitHub Actions Release Publishing Fix (2026-12-26)

## Root Cause
`.github/workflows/build-aab.yml` only called `actions/upload-artifact@v4`, which stores a temporary run artifact instead of creating a GitHub Release, and lacked `permissions: contents: write`.

## Changes
- **`.github/workflows/build-aab.yml`**:
  - Added `permissions: contents: write` so `GITHUB_TOKEN` can create/update tags and GitHub Releases.
  - Added **Prepare Release Metadata & Asset** to read `versionName` and `versionCode` from `app/build.gradle.kts`, verify the built `.aab` exists, and copy it to `release-dist/piggy-ledger-<versionName>-<versionCode>.aab`.
  - Added **Publish GitHub Release** (`softprops/action-gh-release@v2`) using tag `v<versionName>`, `target_commitish: ${{ github.sha }}`, auto-generated release notes, `make_latest: 'true'`, and `fail_on_unmatched_files: true`.
  - Kept the existing **Upload AAB Artifact** step intact.
