# Markvacy: workspace motion and folder selection

Design read: privacy-first document utility, Apple-inspired, ENERGY 1 / RHYTHM 2 / MOTION 2. Preserve the existing emerald actions, glass folder motif, neutral workspace, tool order and storage model. Motion indicates provenance, hierarchy, selection or dismissal, not decoration alone.

## Audit and resolution

| Priority | Surface | Finding and change |
|---|---|---|
| P0 | Create / add source | Existing sheet travel was only 24px; full-screen blur and competing layer transitions obscured the motion. Anchor the source card above the same + control, slide and fade only the card; the aligned modal close control rotates to × and returns to +. The native modal remains responsible for focus and outside dismissal. |
| P0 | PDF tools | Root PDF tool chooser was a generic alert whose fields vanished on close. Present it as a bottom sheet, retain the form through its exit and transition to the next tool without blocking. Other prompts remain centered alerts. Password inputs clear immediately on close. |
| P0 | Scanner | Structural flex properties and the scanner bitmap/state were discarded at logical close. Retain layout through the native exit; immediately stop live camera tracks; release pixels after the short visual exit. Slide internal scan stage, title and controls together. |
| P0 | Context menu / theme / dropdown / calendar / color | Anchored menus were hidden before exit and could start before position was established. Stage the initial transform while hidden; reveal from measured anchor; preserve visibility and structure throughout exit; guard rapid reopen and restore focus. |
| P0 | Folder selection | Previously long-press could trigger system text selection. Use scoped CSS and a cancelled-on-scroll touch recognizer. Long hold directly enters selection, no popup; release cannot open or deselect the folder. Selection menu, keyboard ContextMenu/Shift+F10, select all, cancel, rename and empty-folder delete work with local storage. |
| P1 | Folder art | Preserve the actual 0/1/2/3 illustration and tone. Paper layers settle with staggered motion on root entry and return; press/hold lifts/tilts papers; selection is indicated by ring and check. Opening a folder animates only the decorative art, never a private thumbnail, into the existing navigation transition. |
| P1 | Selection toolbar, search, rows | Selection actions appear/dismiss with coherent translation and opacity; the title and normal dock recover. Selected rows tint rather than jump. Search cancellation restores its header with short arrival motion. |
| P1 | Other dialogs | Shared 24-dialog grammar keeps sheet geometry and progress/safe cancel. Direct user dismissal uses an explicit fallback on older WebViews lacking discrete top-layer CSS. Existing crop, preview morph, carousel, inspector spring, scroll, action feedback and loading states retained. Page manager rows and canvas retain geometry briefly; private password values clear on close. |
| P1 | Performance and accessibility | No animated full-screen blur on mobile sheets, scanner, navigation or progress. Context menu keeps lighter local glass. All new motion respects reduced motion; controls retain accessible names, native keyboard behavior and visible focus. |
| Safety | Folder deletion | Only genuinely empty folders can be removed, including the transaction-time check for trashed documents. A concurrent import prevents deletion. Nonempty folders are protected; rename does not change document IDs. No remote reads/writes of user documents. |

## Delivery gate (scoped interaction change)

- R-03 / R-25 / R-34 / R-39: mobile 320/390/430 and desktop regression; dark/light/reduced-motion; aligned 54px add/dismiss button, visible focus and no blue long-press selection. Existing contrast tokens used.
- R-23 / R-24 / R-26 / R-27 / R-32 / R-35: no new external assets or fake controls; tested true selection, rename, delete confirmation, source/PDF/scan/menus, keyboard navigation, backdrop, collection loading and retry at actual /app. Synthetic fixtures only.
- R-10 / R-19 / R-31 / R-37: limited glass to existing motif and context surfaces; single focal action; deliberate motion distinguishes modal, hierarchy and selection; no indefinite animation or arbitrary blocking delays.
- R-17 / R-18 / R-36 / R-38: no statistics, testimonials or unverified security/marketing claims added.
- C-1 through C-5: maintain existing app hierarchy, real folder operations, theme parity, reduced motion, and explicitly separate browser regression from physical Android verification.
- Outside this interaction change: existing landing page, copy, logo, pricing, typography and export architecture unchanged.
- Physical Android performance still requires device testing. Compatibility fallback tested through simulated feature detection, not an old physical WebView.
