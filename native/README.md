# Markvacy Native 2.0: foundation / isolated preview

This subproject is deliberately separate from the published WebView app. It is the first milestone of the Android+iOS migration. Android preview package is `web.id.askstudio.markvacy.nativepreview`, not the production package. No access to existing IndexedDB, real documents, uploads, or production signer. The preview has no Internet permission and uses explicitly labelled synthetic document records, persisted only inside the preview.

## Build
JDK 17, Android SDK 36, Build Tools 36.0.0, Gradle 8.13. Kotlin 2.2.21, Compose Multiplatform 1.9.3 and AGP 8.11.1. Run from `native/`:
```sh
./gradlew :androidApp:assembleDebug :shared:desktopTest
```
For a small signed non-debug test build use `assembleRelease` and explicitly sign with a separate preview key. Never use the production version code/key or update feed in this milestone.

The shared UI and domain code build for Android, iOS and a desktop test target. iOS source + XcodeGen specification are in iosApp; on a Mac with Xcode and XcodeGen, run `cd iosApp && xcodegen generate`, open the generated project, configure your development team, build. iOS framework targets are present but need validation on Mac.

## Scope
- Native Compose collection, actual folder create/rename/delete, search, list/grid, multi-select, light/dark/system.
- Synthetic paper thumbnails and example doc viewer; no document editing or actual import in this milestone.
- Local preview persistence, schema validation and rollback on write failure.
- Native Android duration probe; start from menu, exercise actual UI, finish and copy report. Compare against prior WebView trace; this is Android Window frame durations, not directly actual presented FPS.

## Why this change
A physical Android 16 test handset trace showed 584 Markvacy actual-timeline frames, 139 app deadline misses and 485 late presentations. A frame with native scroll panel draw took 150.5 ms, of which panel draw 1.02 ms and `WebViewFunctor::drawVk` 143.49 ms; RenderThread waited on Chromium sync token 138.84 ms. Native shared UI removes the WebView rendering dependency; this is an architecture decision, not a guarantee of smoothness. Test on physical device before declaring improvement.

## Release gates before replacing production
1. Repeat native menu, create sheet, folder navigation on same device; 5–10 repeats, both themes, native FrameMetrics plus Perfetto FrameTimeline if needed. Compare presented jank and p95 with prior trace; no claim from simulated build.
2. Implement platform adapters: CameraX/AVFoundation, scanning/crop/filters, OCR locally (bundled model), PDF/export/share, encryption/biometrics. Offload costly work from UI, benchmark preview and full export at realistic sizes.
3. Implement explicit transactional local migration from current origin's IndexedDB in existing app context. Preserve original, files, page order, IDs, presets and lock state; verify checksum and record count before declaring migration complete. Fail closed on disk full/corruption/interruption. Keep old app data and offer backup recovery. Never clear data or require uninstall.
4. Preserve production application ID, same signer, increment version code, publish to CDN and update manifest atomically only after feature parity, device acceptance, migration test, rollback plan. Keep legacy origin/PWA and landing unchanged until production release.
