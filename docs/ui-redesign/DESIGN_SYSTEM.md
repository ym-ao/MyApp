# MyApp Automation Studio — Design System

**Status:** Approved direction; design foundation only  
**Direction:** Automation Lab  
**Palette:** Trust Blue & Emerald  
**Approval:** User-approved on 2026-12-26  
**Implementation status:** Not yet applied to production UI

## 1. Design principles

1. **Automation-first:** make service readiness, the next useful action, and run state immediately understandable.
2. **Calm precision:** use a clean SaaS interface rather than a decorative sci-fi dashboard.
3. **Progressive disclosure:** frequent actions stay visible; advanced settings, Termux tools, code, and less-used actions live in secondary destinations or contextual surfaces.
4. **Preserve capability:** visual simplification must not remove or silently change automation behavior.
5. **Reusable by default:** common controls, cards, status indicators, spacing, typography, and feedback states share definitions.
6. **Responsive and accessible:** support compact phones, larger screens, system font scaling, screen readers, and both Android navigation modes.

## 2. Brand palette

### Light theme — approved source colors

| Token | Value | Usage |
|---|---|---|
| `colorBackground` | `#F7F9FC` | Main app background |
| `colorSurface` | `#FFFFFF` | Cards, sheets, dialogs, input surfaces |
| `colorTextPrimary` | `#10243E` | Main text and headings |
| `colorBrand` | `#0D4C9B` | Primary actions, selected navigation, links, focus |
| `colorAccent` | `#2FA67A` | Success, healthy/active status, secondary positive emphasis |

The 60/30/10 ratio is a composition guideline for the overall visual balance, not a requirement that every screen or component use exact area percentages.

### Supporting semantic colors

These are functional colors, not additional brand colors:

| Token | Suggested value | Usage |
|---|---|---|
| `colorDanger` | `#B42318` | Stop, delete, destructive confirmation, critical error |
| `colorWarning` | `#9A6700` | Caution, uncertain OCR, non-critical warning |
| `colorInfo` | `#176B87` | Neutral information and progress |
| `colorOutline` | `#D8E1EC` | Dividers, subtle borders |
| `colorSurfaceMuted` | `#EEF3F8` | Quiet panels, selected row backgrounds |

### Dark theme — proposed complementary tokens

Dark mode is a companion theme, not a literal inversion. Keep the same blue/emerald identity while maintaining readable contrast.

| Token | Value | Usage |
|---|---|---|
| `colorBackground` | `#0B1728` | Main background |
| `colorSurface` | `#12243A` | Cards and sheets |
| `colorSurfaceElevated` | `#19314D` | Elevated panels and menus |
| `colorTextPrimary` | `#F3F7FC` | Main text |
| `colorTextSecondary` | `#B8C7D9` | Secondary text |
| `colorBrand` | `#69A7F5` | Primary actions, links, selected state |
| `colorBrandContainer` | `#173F70` | Selected/brand surfaces |
| `colorAccent` | `#55C99A` | Success and active status |
| `colorDanger` | `#FF8178` | Destructive and error states |
| `colorOutline` | `#344B65` | Borders and dividers |

Dark values are design proposals and must be contrast-checked in implementation, including disabled and pressed states.

## 3. Contrast and color-use rules

Calculated WCAG contrast for the approved light palette:

- `#10243E` on `#FFFFFF`: **15.63:1**.
- `#10243E` on `#F7F9FC`: **14.82:1**.
- `#0D4C9B` on `#FFFFFF`: **8.32:1**.
- `#2FA67A` on `#FFFFFF`: **3.06:1**.

Important accessibility consequence: emerald `#2FA67A` is suitable for accents, icons, indicators, and non-text emphasis on white, but it must **not** be used as the background for small white CTA text because its contrast is below WCAG AA for normal text. Use Trust Blue for primary filled buttons, or use a sufficiently dark emerald variant for a filled green action after contrast verification. On pale green surfaces, use dark navy/green text.

Color must never be the only way to communicate state. Pair status colors with text and/or recognizable icons.

## 4. Typography

- Use the Android system sans-serif / Roboto family; avoid adding a font dependency for the first redesign.
- Screen title: 22–24sp, semibold.
- Section heading: 16–18sp, semibold.
- Body: 14–16sp, regular.
- Supporting/helper text: 12–14sp, with readable contrast.
- Button labels: 14–16sp, medium.
- Numeric automation values: use tabular figures where the platform/widget supports them.
- Do not hard-code line heights that clip user-scaled text.

## 5. Spacing, shape, and elevation

Use a 4dp base spacing grid:

- 4dp: icon/text micro-gap.
- 8dp: compact control spacing.
- 12dp: related content spacing.
- 16dp: standard screen/card padding.
- 20dp: section separation.
- 24dp: major section separation.
- 32dp: large visual grouping.

Shape scale:

- 8dp: compact inputs and small chips.
- 12dp: buttons and standard cards.
- 16dp: prominent cards and bottom sheets.
- 24dp: large hero surfaces only where useful.

Use subtle elevation only to distinguish interactive surfaces. Avoid nested cards, heavy shadows, excessive outlines, and decorative gradients. The Automation Lab identity comes from precise layout, blue hierarchy, emerald status cues, and restrained visual polish—not glow effects.

## 6. Components and states

Create shared XML styles, color resources, drawable backgrounds, and small Kotlin view helpers only where repeated behavior requires them. Keep the existing View/XML architecture; do not migrate to Compose as part of the visual redesign.

Shared component patterns:

- Primary, secondary, text, and destructive buttons.
- Standard and compact cards.
- Section headers with optional trailing action.
- Status row: icon + explicit status label + optional detail.
- Setting row: title + description + current value/control.
- Empty state: clear explanation + one relevant next action.
- Loading/progress state: label + progress where measurable; no fake percentage.
- Error state: plain-language cause + retry/recovery action where safe.
- Confirmation dialog for destructive actions.
- Bottom sheet for contextual editing when it improves the current workflow.
- Chips for filters, selected modes, and compact metadata.

Every interactive component needs default, pressed, focused, disabled, selected, and (where relevant) loading/error states. Minimum touch target: 48dp.

## 7. Navigation and information architecture

Proposed top-level destinations:

1. **Run** — service readiness, active loadout, start/stop, common one-shot actions, recent run status.
2. **Builder** — step list, recording, step creation/editing, conditions, groups, functions, and sequence controls.
3. **Assets** — grid profiles, click points, OCR/read results, and Tile Library.
4. **More** — loadout configuration, Values/Functions management if not fully placed in Builder, Termux connection/help, Code viewer, and app preferences.

A compact bottom navigation is the leading proposal for phones. Secondary sections should use clear in-screen navigation or menus rather than adding more permanent tabs. Preserve back-stack and screen state appropriately.

**This is an information-architecture proposal, not a claim that these destinations exist yet.** Existing destinations and workflows must be migrated deliberately, with no feature dropped. The existing floating run panel and click window remain independent overlays and must not be confused with in-app navigation.

## 8. Fullscreen, edge-to-edge, and responsive behavior

- Adopt Android edge-to-edge with `WindowInsetsCompat` and explicit handling for status, navigation, display-cutout, and IME insets.
- Do not draw important content or touch targets under system bars.
- Keep primary actions reachable; scroll long settings forms and preserve visible section context.
- Support portrait first; preserve existing landscape behavior for the read-result view.
- Use adaptive widths and scroll behavior rather than fixed phone-only dimensions.
- Test gesture navigation and three-button navigation.
- Do not hide system bars globally; use immersive behavior only for a justified workflow.

## 9. Motion and feedback

- Short, restrained transitions; avoid animation that delays automation controls.
- Show immediate pressed feedback.
- Use clear confirmation for service activation and destructive changes.
- Automation progress must reflect real service callbacks/state; never show fabricated progress percentages.
- Stop must remain visually prominent and distinct from pause.
- Respect reduced-motion/accessibility settings where practical.

## 10. Engineering boundaries

- Preserve `AutomationService`, OCR, board-planning, storage formats, Termux protocol, receivers, and accessibility configuration unless a separately justified bug fix is approved.
- Keep presentation changes in layouts/resources and thin UI code; do not move business logic into views.
- Avoid new dependencies unless a concrete requirement cannot be met with existing AndroidX/Material libraries.
- Do not rename or remove persisted preference keys, JSON fields, loadout identifiers, or file formats as part of styling.
- Treat floating windows as a special UI surface with their own contrast, touch target, and overlay-position checks.
