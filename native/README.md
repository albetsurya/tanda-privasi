# Markvacy Native 2.0.1 (storage candidate)

Android APK, written with Kotlin and Compose Multiplatform; no WebView. This first native release promotes the accepted preview.12 UI, including app-specific typography. It uses the existing Native package identity and signer so installed Native previews can update in place. The legacy 1.x WebView is a separate application with different storage and remains available; automatic migration of its IndexedDB collection is not implemented. Do not uninstall 1.x before exporting or backing up any important documents.

## Android release

- Candidate version 2.0.1, version code 14, Android 7+ (API 24), ARM64. Current public feed remains 2.0.0 until the SAF migration/reinstall gate is validated.
- APK: https://downloads.askstudio.web.id/markvacy/native/2.0.0/Markvacy.apk
- Feed: https://downloads.askstudio.web.id/markvacy/native/update.json
- Earlier Native previews use their original feed and compatible APK path. The signed bytes are identical.
- The installer validates package identity, increasing version code, file size, SHA-256, and signer. Android requires install confirmation.

All document processing and collection storage are local. The native updater is the application-controlled network path, and does not upload document data.

## Permanent local collection (Android)

- Select a dedicated empty local folder (e.g. Documents/Markvacy) through the Android Storage Access Framework. Cloud locations are deliberately rejected; broad file permission and OS/cloud backups are not used.
- The selected directory is authoritative after successful migration. All original/edited page files, locked payloads, folder structure (including empty folders), trash, watermark settings and UI preferences are captured. Private working files are Android-sandboxed caches and can be rebuilt.
- A randomly generated 256-bit vault key is protected by the existing PBKDF2-SHA256 (600,000 rounds) + AES-GCM password envelope. Per-file AES-GCM records use fresh nonces and authenticate record order, file identity and end marker; metadata and filenames are not public in plaintext.
- New assets are written and authenticated before publication; an immutable generation index is published last. Failed writes are not acknowledged, and the previous commit is not reclaimed before verification. Missing/corrupt data fails closed, never an empty fallback. Reopen after an ambiguous write.
- Migration starts only from the old private collection or a fresh empty collection. Existing unrelated vaults are never overwritten. The legacy metadata is cleared only after the permanent store has been read back and verified; working files remain in private storage.
- On reinstall, reselect the same folder and enter the original password. This is not a cloud backup or a safeguard against deleting the folder, device loss or forgetting the password. Password is requested when the Android activity is created. No password recovery service.
- The legacy WebView APK remains different; it must be exported/backed up separately. This candidate is not evidence of a verified physical Infinix install/uninstall cycle. Test with synthetic data first.

## Build and verify

JDK 17, Android SDK 36, Build Tools 36.0.0; from `native/`:

```sh
./gradlew :shared:desktopTest :androidApp:testReleaseUnitTest :androidApp:assembleRelease :androidApp:lintVitalRelease
```

Sign with the established Native signing identity. Publish immutable APK bytes, verify CDN download/checksum, then update the dedicated Native feed. Never replace the legacy WebView feed with a different package.

## Scope

Collection, scanner/photo import, manual crop and perspective correction, page management, local OCR, watermark editor, output PNG/JPG/PDF/ZIP, PDF tools and share, password-based encryption and backup, themes, type sliders, and native frame diagnostics. The owner accepted the preview.12 appearance on Android 16. This release is not evidence of full legacy feature parity or hardware validation on every Android device. Temporary unlock, biometric lock, automatic legacy collection migration and searchable PDF parity remain open. The iOS project requires separate Mac/device validation.

Window FrameMetrics reports callback frame durations, not presented FPS. UI fixture tests exercise the Compose desktop target and font scaling, not all Android OEM behavior.

