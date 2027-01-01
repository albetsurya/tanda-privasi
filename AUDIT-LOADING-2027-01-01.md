# Markvacy audit loading — 1 Januari 2027

Scope: browser source and native bridge, loading feedback, actionable status, real progress, cancellation and error recovery. No user document used. Browser regression checks cover synthetic files, saved documents, scanner, PDF append, exports, toast and modal behavior. Native runtime is not verified on a physical phone.

## Already aligned / verified
- Editor save and export preparation: real phases, active pending lane, contextual completion and safe cancellation before commit.
- Import image(s)/PDF, scan from gallery, append pages and opening a saved document: prominent centered progress surface with activity before decoding, real photo count / page phase, no click-through. First selected photo is decoded once.
- Short folder create/rename/delete/tag/favorite and small mutations: contextual button or status spinner; no need for a modal for each quick action.
- APK update: native transfer exposes downloaded bytes and verification; installer requires Android approval. 1.0.14 has authoritative document download result with one success toast; no duplicate web success notification on old Android releases.

## Gaps and priorities (not yet implemented)
| Priority | Entry point | Observed implementation | Recommended behavior |
| --- | --- | --- | --- |
| P0 | Temporary unlock, password or biometrics | Button disabled while deriveKey/decrypt/openTemporary runs, no progress label during password-based opening; biometric prompt only covers authentication | Inline spinner immediately with distinct decrypt/open phase; block duplicate submissions/back until safe, preserve wrong-password retry |
| P0 | Open page manager, compression, OCR, redaction | Each awaits full IndexedDB record before dialog appears; runDocAction has no busy owner for those initial awaits | Immediate tool-opening state, exclusive action ownership, display outcome or error |
| P0 | Redaction: page navigation | redactLoad awaits decode with no spinner or control lock; old page remains active while decoding | Keep old preview visibly dimmed, lock drawing and navigation until new page loaded, show retry |
| P1 | PDF compression, OCR and searchable PDF | Native/default progress element distinct from shared work meter; compression starts at zero during record fetch; OCR export reads record and sets status later | Shared theme and continuous indeterminate phase; switch to real page/attempt progress, show finalizing, accessible cancellation |
| P1 | Scanner perspective, finish/A4 and page rotate/split/save | Context spinner or text, not a common phase meter; scan perspective computation can block main thread during a large image | Context spinner for short tasks; longer tasks yield before CPU work, use real phase/page progress; benchmark before adding a worker |
| P1 | Batch share, encrypt/lock, backup/restore, merge and permanent redaction | docWork spinner or status only; expensive multi-file loops lack page/file counts; some direct document form callbacks only disable buttons | Shared inline status for short actions and shared progress panel for large batches; count actual completed work, retain transactional commit/safe cancellation |
| P1 | Native download writing beyond export preparation | 1.0.14 sends verified completion only; web export preparation dialog may close while bridge writes to Downloads | Native byte count and completion handshake, keep visible status until finalization; do not claim saved before write succeeds or fake percentages |
| P2 | Initial large library / thumbnails | Existing status spinner, collection caching, lazy thumbnail decode; full getAll can become slow | Skeleton only for first load, no flash for cache hit, metadata-only IndexedDB reads once integrity and migrations tested |

## Design decision
Use one emerald progress system in both themes: spinner in pressed control for quick tasks, inline/centered shared work meter for multi-phase operations, determinate only when count/bytes known, animated indeterminate during unmeasured stages. Avoid blocking dialogs for every tap or artificial progress. Let completion update the view and use one meaningful toast. For destructive/atomic commits, prevent interruption; for cancellable preparation, cancel safely and retain the current source/draft.

## Acceptance
Synthetic 1/5/20 pages, light/dark, slow IndexedDB/decoding, error and cancellation cases. Do not claim Android hardware timings or physical flow until measured on device.

## Follow-up: 1.0.15
The seven P0/P1 items approved by the owner were implemented. See [release details and validation](RELEASE-LOADING-1.0.15.md). P2 first-load library optimization remains separate.
