# Personal Digital Vault

Offline-first Android document vault (Kotlin, Jetpack Compose, Material 3, Room).

## Build the APK on GitHub
1. Upload everything in this folder (including the hidden `.github` folder) to your repository.
2. Add the four signing secrets once (see below).
3. Open **Actions → Build APK → Run workflow**.
4. Download **PersonalDigitalVault-debug-apk** from the run's Artifacts and install `app-debug.apk`.

## Signing secrets (needed once, so updates install over older builds)
Repository → Settings → Secrets and variables → Actions → New repository secret:
`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
Keep the values private. Never upload them to the repository.

## Phase 4 status
Everything from Phase 3, plus offline OCR (ML Kit) for photos and PDFs, text reading for
Word (.docx) and Excel (.xlsx), automatic category detection, holder-name and owner matching,
issue/expiry date detection, a "please confirm" prompt for uncertain results, and a safety
screen that rejects files containing ATM PINs, CVVs, OTPs or passwords before anything is saved.
Documents are not yet encrypted (Phase 8). OCR reads Latin-script text only.
