# Markvacy editor: stable inspector

Approved mobile layout: one nonmodal inspector detent, consistent across Isi, Tampilan, Hasil and tool subgroups. 295 CSS pixels at 390×844, safely reduced on shorter screens; expanded and closed detents remain available by grabber. Keyboard accommodation uses the visual viewport (and resized layout-viewport detection), temporarily frees dock space, and scrolls the active input into view. It does not persist document contents or change save/export semantics.

- Isi: compact existing grouped form, original required/optional fields and purpose presets.
- Tampilan: Teks (font, B/I/U, size), Pola (angle, density), Warna (palette, custom color, opacity). Original backing values/recipe retained. Desktop all-controls panel remains available.
- Hasil: four real format choices in a 2×2 grid on mobile, selected state synchronized with the existing format value, desktop themed picker retained. Dynamic limitations and original/no-watermark export remain intact.
- Switching tool panes animates only their content; the stage and inspector height stay fixed. A single-line live status avoids unexpected canvas resize; full messages stay in DOM and eligible actions show toasts. Reduced motion disables the content animation.
- Existing emerald, surface and semantic colors; grouped controls and native button states communicate selection, not decoration. One focal point (document), structural spacing around fields, no new asset.

## Scoped design gate and evidence

Direction: restrained utility (energy 1, rhythm 2, motion 1); existing identity and green accent, photo/document first. Panel layout and grouped controls follow approved direction and Apple nonmodal sheet/detent principles, not a claim of native SwiftUI. No new illustrations, statistics, external calls or decorative assets.

Real click-through: 320×568, 390×844 dark and 430×932 light, synthetic landscape and portrait fixtures; compare actual canvas bounds and inspector top/height across all sections and subgroups. Tests include four format selections, custom color/presets, typography, reset, calendar, crop, PDF/ZIP export, save, drag/collapse, and safe simulated keyboard resize. Styling uses existing color tokens and accessible native controls/labels, minimum 44px touch targets, selected and focus states; no global horizontal overflow. On compact screens longer content scrolls inside the inspector. Desktop 768/1440 also verified. Physical keyboard and Android WebView runtime still need device validation.

Unaffected features, app data, native package/key and CDN APK remain unchanged. Release is a web revision of the 1.0.15 wrapper, so existing APK can refresh its UI without a new installer.
