# Audit loading Markvacy — 1 Januari 2027 (lanjutan)

Scope: actual app entry point /app, native WebView's same HTML, collection, folders, editor, scan, tool launch, privacy, file writing, APK update. Synthetic fixtures only. Identitas visual emerald, glass controls, 44px interaction, and existing dark/light theme retained; visual feedback follows the activity indicator / determinate progress distinction and reduced motion.

## Findings resolved

| Prioritas | Temuan | Perbaikan |
| --- | --- | --- |
| P0 | Initial collection used a generic status away from the list, and could render a false empty state on a failed read. | Centered local radial indicator after 140ms, no empty state or fake counts before success, actionable inline retry. |
| P0 | Folder navigation and each search character called getAll across all records; writes nulled the whole cached snapshot. | Filter cached metadata synchronously, coalesce reads, retain current list while refreshing, use the successful transaction snapshot after document mutation/backup/save. A concurrent local write invalidates in-flight reads. |
| P1 | Thumbnails kept a static icon while decoding and decoded into a full-sized intermediary canvas. | Visible-row 12-segment spinner after 140ms; directly downsample to the existing 192px thumbnail cache. Revalidate revision/lock before displaying; retain icon on failure. |
| P1 | Save destination reread the entire collection even when known. | Reuse loaded folder metadata; the atomic write still validates folder existence, revision and quota. |
| P1 | Import navigation never reported the final actual milestone; progress surfaces cleared before exit; some short CPU work painted no feedback. | Report actual completion exactly when preview is ready; keep the last rendered meter through modal exit, retain controls on cancellation/failure, paint before scanner/crop processing. Long non-navigation work uses the common completed-state settle. |
| P1 | Camera permission was plain text, APK transfer used a separate native progress element. | Same radial glyph while acquiring camera, cancellable permission state; shared themed APK meter with received bytes, percent and separate verify stage. |

## Checked existing paths

Save/update/new, export PDF/PNG/ZIP, document open and import (gallery/file/scan), scanner perspective and page operations, compression, OCR, redaction, password unlock/biometrics, multi-document lock/merge/share, encrypted backup, native download acknowledgements and update flow. Existing safety: no fake percentages, no upload, no document overwrite without explicit save/update, same IndexedDB store and origin, transaction/revision guards. Platform UI (Android photo picker/system install or biometric prompt) remains OS-owned.

No database schema migration, native package/signature change, or user-document processing. Initial cold read remains a single IndexedDB snapshot; a separate metadata store may be considered only after a large-library benchmark. Browser tests use actual local IndexedDB, controlled delays/errors, 320/390/430px and desktop, reduced motion, synthetic 5/20-page workflows; native bridge tests use a mock/source contract, not a physical device.
