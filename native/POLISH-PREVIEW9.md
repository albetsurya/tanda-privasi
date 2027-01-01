# Native preview.9

- Shared field focus/IME: Search, Next, Done, hardware Enter; taps outside clear focus after tap delivery without committing drafts. Focused field requests scroll into view. Password fields remain masked and explicit confirmation remains mandatory. Clear buttons reserve a stable slot.
- Home entry animation: one 620ms timeline for individual paper lift/fan, staggered and settled, no cyclic motion or scrolling-triggered replay; reduced motion respected. More compact list (separate empty folder ratio); badges remain inside art.
- Typography: normal secondary/field labels, selected dock controls medium; device font-weight adjustment reported in native diagnostic, never override accessibility preferences.
- Android immutable preview LRU (16 MiB by allocation bytes, thumbnail/full-preview separate), cache invalidation on lock/prune and activity trim/close. Export remains independent from previews. Preview resets by asset key and distinguishes loading/errors. Watermark text geometry cached in draw layer.
- Shared status uses operation generation to reject stale progress callbacks. Slow metadata writes show contextual progress; quick writes avoid flashing. Repeated notices restart their timer; status colors reflect failure. No new disk cache, no uploads or autosave.
- Desktop regressions cover IME and outside taps, masked password fields without automatic commit, entry animation/settled geometry, and existing rapid inspector retap. Physical Android device/IME and frame timing still require validation.
