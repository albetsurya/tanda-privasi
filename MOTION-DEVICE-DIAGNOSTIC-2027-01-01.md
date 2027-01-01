# Markvacy: device-side motion diagnosis

User reported that the browser on the same phone is smooth while the installed APK still stutters. The preceding browser performance optimizations are retained; do not infer the APK's compositor bottleneck from desktop headless measurements. The Android wrapper uses a WebView with target API 34, no explicit software layer, and standard hardware acceleration behavior. The actual WebView provider version, frame cadence, native rendering, refresh-rate policy and power constraints have not been measured.

## Opt-in diagnostic
Open the collection or editor ellipsis > Uji kelancaran > Mulai pengukuran. The app runs short idle, standard transform, and independent translate/scale controls using an illustrated chip, then returns to the same workspace. Try the actions that stutter, and reopen Uji kelancaran to see the report. Salin hasil copies it (or selects it for manual copying). Recording automatically stops at 60 seconds, on page background, or when reopened. Reduced motion skips synthetic movement.

The report includes app version, web revision, browser versus APK, Chromium/Android major, coarse viewport and device pixel ratio, overlay feature support, per-operation RAF callback gap median/p95/max, count >25ms, and optional long task count. Only named categories in a fixed allowlist are recorded. The diagnostic never reads or includes document/file/folder names, images, contents, typed values, coordinate histories, account/advertising IDs, or raw user agent. It never uploads; no persistent storage, server telemetry or production WebView remote debugging is enabled. The user manually chooses whether to share the result. RAF callback gaps are not actual GPU presented frame timings.

## Scope and delivery gate
- R-19/R-31: do not alter existing motion/Apple-style workspace. Control motion is solely to diagnose performance. Temporary menu access is functional and unobtrusive.
- R-03/R-34/R-39: existing theme tokens, 44px minimum actions, clear labels, narrow viewport and dark/light states; diagnostics respect reduced motion.
- R-26/R-32/R-35: test real open, start, stop, copy, close, actual folder/add/scan actions, native bridge simulation, no network writes, no synthetic document title in report. Existing menu, scanner and gesture regressions checked.
- R-38/R-40: no claimed frame-rate guarantee; collection is opt-in, memory-only, bounded duration and capped samples/long-task count. No new third-party requests or external assets. No APK code/permissions/signature changes.
- Other product appearance/features untouched. Native Android window/compositor tracing remains a follow-up if basic RAF samples remain normal while visual output is stuttering.

Reference: Chrome DevTools remote WebView debugging (https://developer.chrome.com/docs/devtools/remote-debugging/webviews), Chromium anatomy of jank (https://www.chromium.org/developers/how-tos/trace-event-profiling-tool/anatomy-of-jank/).
