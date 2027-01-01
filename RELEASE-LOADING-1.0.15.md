# Markvacy 1.0.15 — konsistensi feedback proses

Follow-up to AUDIT-LOADING-2027-01-01.md. This release resolves its seven approved P0/P1 findings. Scope is existing Markvacy controls, not a new design. Privacy remains local-only, manual document saving, same Android package and storage origin.

| Audit item | Implementation |
|---|---|
| Temporary unlock / biometrics | Visible authentication, decrypt and preview phases; protect submit/back while work runs; wrong password retry remains possible. |
| Opening tools | Shared opening surface before reading local records, exclusive owner prevents duplicate opening. |
| Redact page navigation | Immediate activity, disabled navigation/drawing and dimmed old preview until decode; retained page on failure. |
| OCR and PDF compression | Shared emerald meter with indeterminate activity during unknown tasks and actual page/attempt milestones; explicit finalization; cancel only before irreversible commit. |
| Scanner and page manager | Pixel-row checkpoints during large perspective transform; encode/A4, rotate, append, split and save real phases, transactional source preservation. |
| Batch actions | Actual per-document/per-page share, merge, encryption, redaction and backup progress; safe commit protection; no data loss or unnecessary modal for quick actions. |
| Android export | Streaming acknowledged chunks and explicit native success after flush/close/publication; keep progress active during writing/finalization; one success toast. Browser and pre-1.0.15 wrapper keep compatible behavior without claiming confirmed write. |

## Quality gates

Existing tokens, spacing, light/dark and reduced-motion treatment retained. No invented completion percentage or decorative new components. Synthetic browser fixtures cover 320, 390 and desktop 1440px, five and twenty pages, actual OCR including offline, source/transaction integrity, cancellation, error and retry, and mock native success/failure. The Android source contract and executed bridge JS validate acknowledged byte counts and legacy API compatibility. Android 1.0.15 is signed with existing production certificate (v2/v3); actual physical-device runtime has not been independently exercised.

APK: https://downloads.askstudio.web.id/markvacy/1.0.15/Markvacy.apk
Package: web.id.askstudio.tandaprivasi, versionCode 15; 161366 bytes, SHA-256 47fd2fa6aafc7787b56ee069a72e780c9fce2a70581b2c2c23df112aee54ad57.

Remaining P2 recommendation: initial large-library metadata-only query and skeleton optimization after storage migration/benchmark testing. No changes to storage format or user records in this release.
