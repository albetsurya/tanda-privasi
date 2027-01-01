# APK native rendering diagnosis

## Evidence
On the same physical device, browser motion is smooth while APK 1.0.16
is visibly jerky. Revision 20270101070135 using a simpler transform
did not fix it. User's report: three controls p95 16.7 ms and zero
intervals above 25 ms; collection popover p95 49.9 ms, max 116.6 ms,
6/27 intervals above 25 ms and no observed long tasks. Before the
transform change the popover measured p95 50 ms, max 66.5 ms, 5/29
intervals above 25 ms. This rules against treating transform syntax
as the only problem; neither JS RAF nor a browser CPU-throttle test
measures actual Android presentation.

## Scope
APK 1.0.17 adds opt-in Android Window FrameMetrics alongside the
existing JS probe. No UI redesign, animation tuning, forced refresh
rate, WebView replacement, GPU flag override or document changes.
No access to a physical Android device in this environment.

- Android API 24+ Window.FrameMetrics listener on a dedicated HandlerThread.
- API 31+ GPU_DURATION and DEADLINE, API 26+ intended VSYNC timestamp
  separates phases; unavailable values shown as '-'.
- Aggregate total p95/max, GPU/draw/sync/unknown-delay p95, deadline misses
  and dropped callback reports. First draw frames excluded.
- Fixed numeric phases for idle, transform controls, popover, add,
  scan, folder and panel. Aggregate and phase caps 720 records each.
- Capture hardware-accelerated state, current display refresh rate,
  power saver state and WebView provider major version only.
- Explicit start from Uji kelancaran; 60-second timeout; stop on result,
  pause or destruction. Only primitive timings retained in memory.
  No filenames, actions' user text, screenshots, device identifiers,
  persistence, telemetry, logging or network upload.
- Browser and APK 1.0.16 keep existing probe behavior.
- The Android Window results are not proof of FPS physically presented
  by the WebView compositor. Compare to RAF; if both look normal despite
  visible jank, actual device system trace/SurfaceFlinger is needed.

## Test and release gate
User's existing Apple-inspired visuals remain untouched: energy 1,
rhythm 2, motion 2. Scoped Anti-Slop R-26/32/35/39: existing controls,
keyboard, dismiss, report copy and reduced-motion unchanged; test the
same four light/dark/native/legacy variations, verify fixed phase
labels only and no POST. R-33: direct source edits. R-36/40/C-5: separate
observed measurements from inference, no claims of device FPS.
Build native code against SDK 34 with min API 24, check version, package
and identical signing certificate to 1.0.16. Immutable CDN installer,
hash and size checked. No uninstall, existing WebView origin unchanged.
