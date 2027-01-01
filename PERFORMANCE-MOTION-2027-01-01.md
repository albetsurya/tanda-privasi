# Markvacy: motion performance without losing Apple-style appearance

Design: keep quiet, emerald, iOS-inspired geometry, spatial transitions, protruding folder papers, transparent rim highlights, and direct gestures. ENERGY 1 / RHYTHM 2 / MOTION 2.

## Diagnosis and changes
- Collection opening previously decoded multiple full-sized source bitmaps during the transition. Generate only 192px JPEG thumbnails on an OffscreenCanvas worker when supported. The worker is local, lazy, idle-terminated, and never sends records to a server. Recheck the record revision and lock state before showing a thumbnail; preserve the existing bounded cache and a working compatibility fallback. Defer speculative thumbnail/adjacent-page work until the transition settles; cached previews remain immediate.
- Build the folder and document lists in a fragment, count documents once, and reuse the date formatter. Animate only the visible folder cards, not offscreen items.
- Replace costly live mobile backdrop sampling with frosted tint, border highlights, depth and transparency. Desktop materials remain unchanged. This is intentionally a close static material approximation, not a change to the Apple-inspired design direction.
- The inspector formerly resized the entire preview layout on every spring tick. For button-driven open/close/detent changes, lay out the target geometry first, move the actual inspector and inverse-transform the preview and controls into place. On interruption restore the visible height; direct drag and velocity-based release retain the physical spring. Older engines without independent transforms fall back to the existing spring.
- Cache gesture geometry (folder nodes, carousel stride and sheet expanded limit); avoid repeated read/write layout cycles. Reduced Motion remains respected, and resize cancels in-progress carousel motion.
- Preserve the full-resolution watermark rendering and export path; sample pixel-exact tests still pass. No change to document data format, signing identity or user-visible scope.

## Measurement (synthetic laboratory evidence, not native-device FPS)
Chrome 151 headless with mobile viewport 390x844, 4x CPU throttle, eight folders and 33 synthetic local documents (2000x1500 pixels). Run `MARKVACY_BASELINE=/path/to/old/index.html CHROMIUM_PATH=/path/to/chrome node tests/motion-performance.mjs`.
CDP Performance metrics and requestAnimationFrame callback gaps, measured over 700ms (folder/menu) or 850ms (inspector). Callback gaps are a main-thread responsiveness proxy, not actual GPU presented frames.

| Operation | Baseline | Optimized | Evidence |
|---|---:|---:|---|
| Enter folder, p95 callback gap | 166.6 ms | 33.4 ms | Isolated second run |
| Back from folder, p95 callback gap | 83.3 ms | 16.8 ms | Isolated second run |
| Enter folder, main-thread task time | 753 ms | 490 ms | Isolated second run |
| Back from folder, main-thread task time | 691 ms | 268 ms | Isolated second run |
| Open inspector, layout count | 28 | 15 | Isolated second run |
| Close inspector, layout count | 33 | 21 | Isolated second run |

A prior repeat showed folder open p95 149.9 → 16.8 ms, back 16.8 → 16.7 ms, inspector open/close main-thread task time 515 → 373 ms and 571 → 410 ms. Variance is significant. The isolated inspector opening p95 remained 50 ms; closing changed from 16.8 to 33.3 ms. The inspector still needs physical-device profiling. Menu/scan p95 remained approximately 16.7–16.8 ms in the isolated run, with occasional stalls. Do not claim universal 60 FPS or that WebView is proven to be the root cause.

## Scoped delivery gate
- R-19/R-31: motion conveys origin and preserves continuity. Mobile tinted material reduces live blur without losing the layered folder metaphor.
- R-03/R-34: light/dark at 320, 390, 430, desktop 1440 widths across the affected flows; inspect folder grid and FAB screenshot. No changed branding/layout/end state.
- R-26/R-32/R-35/R-39: actual folder selection, long press, rename/delete, add, scanner flow, swipe/carousel, inspector detents, keyboard and reduced motion tested. OffscreenCanvas fallback tested. The synthetic benchmark confirms worker actually ran.
- R-25/R-40: existing contrast/labels maintained, no repeated decorative loop or appended assets; static material and transform motion reduce expensive drawing work. Exact GPU performance and physical Android FPS not measured.
- Privacy: no real identity data in testing, no upload, thumbnail revalidation retained, export pixel-exact.
- Untouched blocks: app functionality, visual branding, copy, network architecture, APK package and signing.

Tests: adaptive-inspector, ios-motion, workspace-motion, scan-loupe-collection, page-swipe-toolbar, carousel-layout, instant-watermark, motion-performance, web-release.
