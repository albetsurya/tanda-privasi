# Markvacy Native 2.0.0

Android APK, written with Kotlin and Compose Multiplatform; no WebView. This first native release promotes the accepted preview.12 UI, including app-specific typography. It uses the existing Native package identity and signer so installed Native previews can update in place. The legacy 1.x WebView is a separate application with different storage and remains available; automatic migration of its IndexedDB collection is not implemented. Do not uninstall 1.x before exporting or backing up any important documents.

## Android release

- Version 2.0.0, version code 13, Android 7+ (API 24), ARM64.
- APK: https://downloads.askstudio.web.id/markvacy/native/2.0.0/Markvacy.apk
- Feed: https://downloads.askstudio.web.id/markvacy/native/update.json
- Earlier Native previews use their original feed and compatible APK path. The signed bytes are identical.
- The installer validates package identity, increasing version code, file size, SHA-256, and signer. Android requires install confirmation.

All document processing and collection storage are local. The native updater is the application-controlled network path, and does not upload document data.

## Build and verify

JDK 17, Android SDK 36, Build Tools 36.0.0; from `native/`:

```sh
./gradlew :shared:desktopTest :androidApp:testReleaseUnitTest :androidApp:assembleRelease :androidApp:lintVitalRelease
```

Sign with the established Native signing identity. Publish immutable APK bytes, verify CDN download/checksum, then update the dedicated Native feed. Never replace the legacy WebView feed with a different package.

## Scope

Collection, scanner/photo import, manual crop and perspective correction, page management, local OCR, watermark editor, output PNG/JPG/PDF/ZIP, PDF tools and share, password-based encryption and backup, themes, type sliders, and native frame diagnostics. The owner accepted the preview.12 appearance on Android 16. This release is not evidence of full legacy feature parity or hardware validation on every Android device. Temporary unlock, biometric lock, automatic legacy collection migration and searchable PDF parity remain open. The iOS project requires separate Mac/device validation.

Window FrameMetrics reports callback frame durations, not presented FPS. UI fixture tests exercise the Compose desktop target and font scaling, not all Android OEM behavior.
