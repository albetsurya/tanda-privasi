# Android context menu: single-screen compositing

## Physical device evidence
APK 1.0.17, Chromium/WebView 159, Android 16, 411 × 857 CSS px,
DPR 2.625, 60 Hz, hardware acceleration enabled, power saver off.
The three JS controls maintained 16.7 ms p95. Real collection popover
RAF p95 66.5 ms/max 116.5 ms, 5/24 over 25 ms, no observed long tasks.
Native Window transform controls GPU p95 5.2/5.3 ms, deadline misses
1/62 and 0/62. Popover GPU p95 71.5 ms, unknown-delay p95 102.8 ms,
native total p95/max 268.1/268.1 ms, deadline misses 6/14.
The window metrics corroborate a rendering-path bottleneck relative to
the controls. They do not uniquely identify the GPU driver or prove
a particular top-layer implementation is the sole cause.

## Change
Android-only collection/editor/theme anchored menus use the same
dialog markup with non-modal show() in the active screen, rather than
showModal() creating another native top-layer. Collection menus
mount inside the existing full-screen library; editor menus remain
in the document. No animated full-screen backdrop. Transparent hit
shield and inert siblings preserve modality and prevent passing a
tap through to another action. Actual menu geometry, colors, widths,
labels, anchor origin, and short transform are unchanged.
Restore previous DOM placement, inert state and aria-modal on close.
Keep focus loop, Escape, Android Back, tap-outside, reduced motion,
and synchronous restoration before opening the next dialog.
Old WebViews without inert use the original modal path. Browser
remains unchanged. Other dialog categories remain unchanged pending
physical evidence; no unsupported claim that all motion is fixed.
APK remains 1.0.17, with web-only reload through existing update channel.

## Reproduction and tests
`MARKVACY_BASELINE=/path/to/old/index.html CHROMIUM_PATH=/path/to/chrome node tests/native-popover-motion.mjs`
Test uses headless Chromium bridge mock, 411×857 DPR 2.625, synthetic
local folder and 4× CPU throttle. In isolated comparison, four opens:
intervals >25 ms 5 → 1, worst 63.0 → 38.3 ms. Total main-thread task
time 722 → 542 ms. Four closes had one interval >25 ms in each variant.
The unpaired functional rerun under greater host load was worse,
so this benchmark cannot establish a stable speedup. Not actual Android
GPU timing or a guarantee of 60 FPS.
Structural assertion verifies collection/editor/theme use nonmodal
dialog in Android mode and the browser retains :modal. Test focus
loop, outside tap including underlying add button, Escape and Android
Back, direct menu actions, picker, light/dark and reduced motion.
User's actual phone must validate GPU and frame pacing using existing
local probe; report now states inline versus top-layer rendering path.

## Scoped Anti-Slop delivery gate
Existing privacy-first workspace, emerald accent, controlled spatial
motion: energy 1 / rhythm 2 / motion 2, no new brand assets or layout.
R-03/R-25/R-34: inspect light/dark screenshots, retain geometry,
contrast and no overflow. R-26/R-32/R-35/R-39: real menu and keyboard
click-through, outside blocking, focus and reduced motion.
R-33: direct source edits. R-19/R-31: eliminate competing rendering
surfaces while keeping meaningful anchored movement.
R-36/R-40/C-5: measured results clearly scoped to simulation and
physical baseline; no claim of device fix until retest.
