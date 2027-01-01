# Native Android context menu

## Physical device evidence
Inline rendering reduced one reported popover's deadline misses from 6/14
to 1/24 and RAF max from 116.5 ms to 66.6 ms, but Albet still reports visible
stutter. GPU p95 remains 67.8 ms (simple controls 4.5–4.9 ms).
Small sample sizes and Window metrics do not identify a unique GPU cause.
Stop repeated CSS edits and exercise a genuinely different renderer.

## Release 1.0.18
Collection and editor context menus use Android Button/ScrollView and
a rounded native overlay attached to the Activity content, with an anchored
ViewPropertyAnimator hardware layer only for the animation. No WebView
menu is opened when the native renderer succeeds. Same emerald light/dark
surface, native text sizing, row spacing, rounded outline and existing
icon meanings. Theme and other dialogs remain on their previous paths;
this is not a whole-app native rewrite.

WebView provides only a fixed action allowlist, current visible row
labels and enabled states, theme, viewport/anchor geometry, reduced-motion
and a transient session token. The bridge validates bounds/size/IDs,
does not read documents and executes no supplied code. Native callback
is accepted only for the active token, visible enabled action.
Back, outside tap, pause, navigation and configuration changes release
the overlay. Underlying web accessibility/focus is restored. Native action
dispatch reuses existing application functions. Restore backup asks the
user to tap a real WebView confirmation before opening its chooser.
On missing bridge, rejection, native failure or timeout, existing inline
menu remains available. Browser unchanged. Window frame probe now reports
the actual native/inline/top-layer path. Native metrics are still not
physical display presentation FPS.

## Gate
Build with SDK 34, min API 24, same package and signing certificate.
Check bridge request and response in real app page with synthetic local
folder, dark/light/reduced motion, no uploads, stale token, selection,
theme, backup confirmation, crop, editor and fallback. Test in-app update,
legacy inline and browser behavior. Android native source compiles and
APK cryptographic checks pass; physical Android UI cannot be exercised
in this environment. Do not claim that native motion is smooth before
Albet's own test.

Scoped Anti-Slop: retain the existing iOS-inspired workspace identity,
energy 1/rhythm 2/motion 2. R-19/R-31: native spatial motion has a
hierarchy purpose and avoids WebView compositing. R-26/R-32/R-35/R-39:
native controls are real Buttons, underlying focus and accessibility
are blocked/restored, OS reduced animation settings respected, action
bridge and fallback click-through tested. R-03/R-25/R-34: clamp anchored
geometry and max height, themed high contrast; native visual appearance
still requires physical device verification. R-33: source edits directly.
R-36/R-40/C-5: no unsupported performance claims. No new assets, pricing,
storage or redesign. Other blocks unchanged.
