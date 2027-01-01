# Android popover motion, 1 Jan 2027

## Device evidence and scope

APK 1.0.16, web revision 20270101064034, Android 16, Chromium 159,
411 × 857 CSS px, DPR 2.625. User reported browser smooth but APK severely
jerky. Opt-in local measurement: idle and both transform controls p95 16.7 ms,
zero intervals over 25 ms. Collection popover p95 50 ms, max 66.5 ms, 5/29
intervals over 25 ms, no observed long tasks. These are JS RAF intervals, not
GPU presentation timing. No other real interaction was measured in this
report. Root cause at native GPU/compositor level is not proven.

## Change

Use the existing Android bridge flag to scope a simpler anchored menu
animation to APK only: one WAAPI transform, smaller .88 to 1 scale, 240 ms
entry and 180 ms dismissal, no concurrent discrete overlay/display
transition or backdrop opacity animation. Retain modal focus, semantic
dialog, outside tap, system Back, Escape, action dispatch and reduced-motion.
Measure menu geometry while hidden, without the second forced layout read.
The short animation's compositor hint is removed on finish/close. Menu
actions which immediately switch to another surface still close directly.
No changes to storage, document data, scanner, native package, browser
motion, design or release signing.

## Reproduction and measured outcome

`MARKVACY_BASELINE=/path/to/old/index.html CHROMIUM_PATH=/path/to/chrome node tests/native-popover-motion.mjs`
uses a synthetic folder, 411 × 857 DPR 2.625, Android bridge mock and 4× CPU
throttle in headless Chromium. Four open/close cycles per variant, isolated
run. Callback gaps over 25 ms across openings: 3 before, 1 after. Worst
opening gap 66.6 → 59.9 ms. Combined main-thread task time across four opens
211+139+134+209 = 693 ms before, 197+123+144+102 = 566 ms after. Four closes
567 → 442 ms combined. Opening layout count 6 → 10, so this is not a
claim of reduced layout count. Subsequent runs can vary, particularly
under concurrent load. These numbers are not physical Android GPU FPS.

## Scoped Anti-Slop delivery gate

Design read: local document app, calm emerald iOS-inspired material,
energy 1 / rhythm 2 / motion 2. Spatial origin preserves orientation.
R-03/R-25/R-34: same geometry, typography, colors, surfaces in both themes;
inspect actual menu screenshots, assert no horizontal overflow.
R-26/R-32/R-35/R-39: run click-through of collection, editor, themed menu,
choice option, dismiss outside, Escape, native back and reduced-motion;
maintain focus and accessible names. R-33: direct source changes only.
R-19/R-31: one short transform communicates hierarchy and avoids competing
top-layer animations. R-36/R-40/C-5: report only measured callback intervals,
not a promise of 60 FPS or real device GPU validation. No new assets/copy,
navigation or unrelated redesign. Remaining blocks unchanged.

Final release requires passing regression tests; physical phone retest is
still needed. If the problem persists after this targeted iteration,
profile Android Window frame metrics, actual display refresh rate and WebView
provider separately; do not repeatedly alter browser appearance.
