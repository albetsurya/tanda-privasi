# Native foundation verification (2027-01-01)

Scope: isolated Android performance preview; NOT a production replacement or completed scanner/editor migration. Preview is limited to labelled synthetic fixtures, local folder metadata, and motion diagnostics.

## Evidence
- Shared Kotlin sources compile into Android and desktop targets. Desktop Compose UI exercises real shared composables with headless Skia virtual viewports 411×857 and 360×720. Six UI tests, five domain tests: 11/11 passing. The initial test exposed a created folder appended offscreen; the UI now sorts new user-created folders first, and the regression passes.
- UI: repeated animated menu opens/closes (5), sheet opens/closes (3), route navigation, outside dismissal, long-press selection, create, rename, delete confirm, list/grid, dark mode, search, document preview page controls, diagnostic dialog actions, invalid data retry and duplicate-name validation.
- Visual: reviewed actual rendered light list, create sheet, anchored popover and dark grid captures at 411×857. No horizontal clipping, title/action collision or overlapping menu text observed; list vertical overflow is scrollable. Focus/ripple states and native semantic names retained. Theme contrast calculations: light body 14.12:1, muted 4.90:1, accent 5.44:1; dark body 16.81:1, muted 9.51:1, accent 10.67:1; white on primary 6.99:1; destructive light/dark 5.91/7.15:1.
- No Android emulator/physical handset or macOS/Xcode on the build host. Android startup, GPU cadence/presentation, Android-specific IME/accessibility, actual system bars, iOS build and secure document migration are pending. Do not claim a native smoothness result or replace the current APK before these are validated. Test fixture is explicitly synthetic and no document import exists yet.

## Design delivery gate (preview scope)
Hard gate:
- R-02: PASS; user-facing source strings use ordinary punctuation.
- R-03: PASS in tested viewport screenshots and headless interactions; physical viewport/large text still pending.
- R-17/R-18/R-36/R-38: PASS; no fabricated marketing stats/testimonials/security or performance claims; sample data labelled.
- R-23/R-24: PASS; existing logo motif and reference pocket art, no ghost tabs or dead navigation.
- R-25: PASS for defined active text and controls; contrast measured above.
- R-26/R-27: PASS for real preview actions; input validation, empty, load error, retry and save states, no buttons for unimplemented scanner/editor.
- R-28: N/A, non-landing workspace.
- R-32/R-39: native clickable/semantic roles, keyboard Escape/back handler, reduced-motion duration zero, 48dp circles; desktop interaction test passed. Physical accessibility/keyboard validation remains in production gate.
- R-33: PASS; source-defined native UI, no external runtime patch.
- R-34: PASS in actual light/dark screenshots and theme interaction test.
- R-35: PASS for preview shared UI: actual desktop Compose click-through and compiled Android release. Android device runtime validation pending.
- R-37: PASS; product direction and identity documented in DESIGN.md.
- R-40: PASS; bounded art dimensions, explicit rendering state, no unmeasured performance claim.

Purpose gate:
- R-01: tinted static gradient conveys pocket depth and emerald is primary action.
- R-04/R-06/R-08: simple functional icon strokes, native sans without tracking, chevron indicates navigation. No decorative arrow on all actions.
- R-07/R-09/R-13/R-14/R-22: no decorative grids/glows/badges, no generic feature cards or illustrations. Paper motif intentionally communicates folder contents.
- R-10/R-12: static translucent pocket (no live blur), elevation only popover/sheet/toast.
- R-19: spatial route slide, scale from anchored menu and slide-in sheet; no endless motion. Actual repeated transitions tested in Compose.
Liveliness:
- ENERGY 1 / RHYTHM 2 / MOTION 2; content first, list/grid rhythm, intentional limited motion.
- Folder/paper art and document thumbnails anchor hierarchy, spacing supports reading, green highlights action and selection; no generic template composition.
Craftsmanship:
- C-1/C-3/R-05/R-20/R-29/R-30/R-31: existing product identity, purpose reasons recorded in DESIGN.md, limited functional palette; no generic dashboard template.
- C-2/R-15/R-16: specific real actions, no marketing buzzwords, no fake controls.
- R-11: varied radius for pocket, row, sheet and circular controls.
- R-21/C-4: light/dark/system and state tests, physical validation still required.
- C-5: all preview capabilities accurately described.

Production verdict: HOLD until Infinix motion acceptance, scanner/editor parity, actual local migration tests and signed-update continuity. Do not promote this preview through the existing update manifest.

Android build: `assembleRelease` and lintVitalRelease successful; 11/11 desktop tests passed on final source. APK aligned and verified v2/v3 with separate preview signer. Package `web.id.askstudio.markvacy.nativepreview`, version `2.0.0-preview.1`, code 1; min Android 7.0 (API24), target API35. Size 1,260,543 bytes. SHA-256 `550620d92b6872021efaacb7832ce58543c6b062619c396e72a97fcf86574615`. Manifest has no INTERNET permission and no application-debuggable flag. Production package/signing and update feed unchanged.
