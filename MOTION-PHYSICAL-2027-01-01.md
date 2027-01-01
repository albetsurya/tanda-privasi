# Markvacy: spatial motion and protruding folder artwork

Direction: Markvacy's established emerald, quiet Apple-inspired local document workspace. Energy 1 / rhythm 2 / motion 2. User feedback: prioritize tangible movement rather than fade; paper should extend past the folder opening.

## Findings and corrections
- The previous root surfaces combined very short offsets and near-zero alpha; this read as dissolving rather than opening. Ordinary sheets move from below the viewport; scanner/crop and full preview enter from below. Root collection moves horizontally. The supplied FAB menu expands from its actual bottom-right anchor; its close button remains stationary and rotates between plus and cross.
- Anchored popovers materialize from the measured trigger via scale, and return along the same path. Centered alerts scale from their actual center. No ordinary dialog uses an opacity-only transition. Keep dimming of the scrim and existing preview-to-canvas morph because they communicate modal depth rather than being the primary movement. Reduced Motion remains static.
- Folder navigation and scanner stage changes move along a directional axis, at opaque alpha. Selection dock slides instead of dissolving. Existing interactive carousel and inspector springs remain untouched.
- Folder art now has three layers: colored back, round-corner paper, translucent front pocket. The back starts at 28% of the artwork height; paper tops start at 11–13% and remain entirely inside its reserved footprint, while visibly projecting above the lip. The same illustration continues to represent 0/1/2/3+ documents with 0/1/2/3 papers. Paper lifts independently on press; no opacity changes. Color and selection ring are preserved. No document images or content were copied into the artwork.
- Compatibility path uses each surface's defined spatial exit target, not an unconditional opacity zero; native modal interaction and confirm-before-discard semantics are preserved.

## Scoped delivery gate
- R-19/R-31: purpose of motion is spatial origin and reversible direction, not decoration. Layering explains the folder metaphor.
- R-03/R-34: check 320, 390, 430 px light/dark and reduced motion; folder list/grid, measured paper coordinates, FAB and picker alignment. No changes to typography, user copy, privacy model, or navigation destinations.
- R-26/R-32/R-35/R-39: functional browser tests open and dismiss Add, PDF, Scan, menu, calendar, crop, preview, confirm and folder prompt with actual controls; select/rename/delete empty only; edge gesture and reduced motion; legacy support detection simulation. No image assets created or external document data sent.
- R-25/R-40: existing theme contrast and text/color tokens preserved; new animation primarily translate/scale on compositor, no new running loops. No measured physical-device frame rate claimed.
- R-23/R-37: artwork is a revision of approved CSS folder illustration; no external assets.
- Other blocks: existing content, security, and product scope not changed. Physical Android / native iOS QA remains unverified.

References: Apple HIG Motion (https://developer.apple.com/design/human-interface-guidelines/motion), Apple Design skill, Anti-Slop scoped review.
