# Native layout parity: preview 3
Reference: Markvacy web workspace, current production index.html from the existing repository's WebView release branch. Design direction is the approved Markvacy green, Apple-inspired interface and preview.2 critically damped spatial motion, not a new visual identity. ENERGY 1 / RHYTHM 2 / MOTION 2.

## Component contract
| Component | Native decision and purpose |
| --- | --- |
| Header | Same 54dp strip, 12dp top inset, 16dp lateral inset, 44dp targets and 8dp gaps, independent of destination or search. Leading/trailing/actions use the same vertical center; titles animate horizontally but never resize the strip. Folder retains a single separate clickable breadcrumb; document uses title/path as in web. |
| Search / folder fields | One composite surface and focus ring; 46dp minimum height, 44dp clear target, inline magnifier, Cancel outside, autofocus and IME Search; no Material outlined double rim. Search by folder or child document at root, document names in the current folder. |
| Buttons / dock | Same shared pressed feedback, emerald commit, neutral inactive, red destructive. Root and selection dock use labelled icons; folder count in a capsule. Scanner/PDF and real export are explicitly disabled because their native implementations are not yet present. |
| Canvas | One bounded proportional page area, horizontal swipe pager and symmetric page controls. Long press compares without editing the saved settings. Reuse native springs; no live blur or page-wide opacity. |
| Inspector | Three tabs share one fixed adaptive panel height while open; panel scrolls internally, canvas keeps the same bounds as tabs change. Close restores preview area. Purpose/recipient/capitalization, font, bold/italic/underline, size, angle, opacity, density, and ink colors affect test-page text. |
| Save | A manual Save only when the sample recipe is dirty; updates the same ID, no duplicate. Explicit discard prompt. Existing schema 1 can decode prior preview data via defaults. |
| Privacy | Test pages are synthetic, labelled and stored locally; no network, real imports, camera, PDF, OCR, biometric or migration claims. Production and previous native preview not modified. |

## Release safety
The previous preview signing material was unavailable after the execution environment reset. The normal package ID remains unchanged in source. Gradle property `markvacyIsolatedLayoutPreview=true` builds a separately named package `web.id.askstudio.markvacy.nativepreview.layout` for UI testing with its own signer. It is deliberately not an update of the earlier APK. Neither old app requires uninstall; their private data is untouched. No production or preview update feed is changed.

## Verified preview UI gate
- PASS R-03/R-05/R-11/R-20/R-21/R-29/R-30: rendered actual shared Compose at 411×857 and 360×720; inspected root, search, folder, editor, three inspector tabs and compact dark editor. No collisions; intentional horizontal scrolling in the style selector. The product folder motif, neutral palette, green accent and system typography remain.
- PASS R-23/R-24/R-26/R-27/R-36/R-38: no new externally sourced assets, fabricated claims or dead active links. Disabled Scan, PDF, crop and export explicitly identify unavailable preview functionality; real folder management, search, page browsing, theme, sample watermark and saving have actual handlers; synthetic thumbnails are labelled. Loading, empty collection, empty search, validation and retry states are present.
- PASS R-25 for active text pairs: light muted on background 4.63:1 and field 4.56:1; green on background 5.55:1; white on commit 6.45:1; dark muted on panel 6.10:1, mint on selected 6.09:1. Inactive controls use disabled styling.
- PASS R-32/R-39 within shared preview scope: semantic labels, 44dp input clear/navigation targets, focus indication, Escape/back and reduced-motion support; no native text-selection on page hold. Physical-device accessibility/keyboard behavior remains to be checked.
- PASS R-35: 16/16 automated tests (10 shared Compose interaction, 6 model), including invariant header and control bounds, search clear and folder search, invariant canvas/inspector bounds across tabs, persisted sample recipe, explicit discard, pager swipe and fullscreen dismissal; screenshots in shared/build/reports/native-ui. Android release compile/lint verified separately below.
- PASS R-01/R-04/R-06/R-07/R-08/R-09/R-10/R-12/R-13/R-14/R-19/R-22: neutral app surfaces, purposeful icons, brand folder layering, no generic gradients/background ornaments or exaggerated shadow; native springs signal navigation and overlays, no live blur.
- PASS C-1/C-2/C-3/C-4/C-5 and R-02/R-15/R-16/R-31: design reasons are in the table; local test data is clearly labelled, copy specific and controls reflect actual capabilities, not marketed full parity. Focal points are collection art and canvas; panel height is predictable, scrolling only within constrained tools.
- Liveliness: ENERGY 1 calm, RHYTHM 2 contextual, MOTION 2 spatial. Existing user-approved animated paper motif and interruptible navigation remain. No claim of a measured performance improvement for this build until physical testing.

## Release verification
- Build: `gradle --offline -PmarkvacyIsolatedLayoutPreview=true :shared:desktopTest :androidApp:assembleRelease :androidApp:lintVitalRelease`: BUILD SUCCESSFUL. 16 tests, zero failures/errors/skips.
- APK 1,317,887 bytes; SHA-256 `3e13bc60771259f0ad17b3c513f1763bf842e13f6630adfaec61d398007f805a`.
- Package `web.id.askstudio.markvacy.nativepreview.layout`, v3 / 2.0.0-preview.3, min24 target35 compile36. SHA-256 signer `4f5517a0076b846524b06833b87fc2ab7770f26851d1512afc8df780537f7329`, APK signing v2/v3 and zipalign verified. No Internet or camera permission. Separate from both previous APKs.
- Physical device layout/motion and iOS build remain unverified. This is a preview for layout and sample interactions, not the functional scanner/editor migration.
