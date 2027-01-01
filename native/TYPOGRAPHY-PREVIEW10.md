# Markvacy native typography system – preview.10

Replaces UI-specific inline font sizes with semantic TypeRole tokens and explicit leading. Inter Regular/Medium/Semibold remain bundled and system font scaling/weight preferences are respected. Material3 typography slots, dialogs, dropdowns and shared components use the same roles.

| Role | size / leading (sp) | weight |
| --- | --- | --- |
| PageTitle | 22/28 | semibold |
| SheetTitle | 20/25 | semibold |
| Navigation | 17/22 | semibold |
| Headline | 17/22 | medium |
| Body | 17/22 | regular |
| Description | 15/20 | regular |
| Label/Action | 15/20 | medium |
| Metadata | 13/18 | regular |
| Data/Error | 13/18 | medium |
| Dock | 12/16 | regular, medium when active |

Larger type uses measured line-height in navigation and input bounds, scrollable menus and forms, adaptive horizontal scrolling in home/selection toolbars, two-row editor dock, stacked sheet actions and date/font controls, flexible export cards and grid-to-list fallback. Saved geometry does not change on ordinary navigation or editor tab switching. Save displays a spinner rather than reducing font size. Actual watermark renderer and sample document inscriptions remain unchanged.

CI desktop fixture exercises 100% default across existing screens, 130% compact editor and 200% editor/form/scanner journeys; these are Compose font-scale fixtures (not verification of Android's physical nonlinear scaling or OEM font-weight settings). Android release builds and unit/lint gates also required before publishing.
