# MyApp Design System — Automation Lab / Trust Blue & Emerald

## Approved direction

**Automation Lab** is the product direction. The purple visual treatment is replaced by **Trust Blue & Emerald**. The interface is a calm, premium automation workspace: strong hierarchy, compact navigation, crisp white surfaces, clear progress feedback and restrained color. Avoid neon glow, purple, decorative gradients and nested-card overload.

## Color tokens

| Token | Light | Dark | Purpose |
|---|---|---|---|
| `app_background` | `#F7F9FC` | `#0B1727` | Main canvas |
| `surface` | `#FFFFFF` | `#122238` | Cards, lists and panels |
| `surface_variant` | `#EDF2F8` | `#1A304B` | Secondary surface |
| `text_primary` | `#10243E` | `#EDF4FC` | Main text |
| `text_secondary` | `#52657D` | `#A8B9CC` | Supporting text |
| `brand_primary` | `#0D4C9B` | `#4C91E3` | Main action, selection and navigation |
| `brand_accent` | `#2FA67A` | `#42BD8D` | Positive status, progress and secondary emphasis |
| `on_accent` | `#10243E` | `#062318` | Accessible foreground on emerald |
| `error` | `#C6283D` | `#FF7181` | Stop and destructive actions |
| `warning` | `#C88718` | `#E8B65C` | Caution / uncertain recognition |
| `outline` | `#D8E1EC` | `#30465F` | Boundaries and separators |

The 60/30/10 principle guides the overall composition: cool-white canvas and surfaces dominate, blue carries the brand and primary actions, and emerald is used sparingly for positive feedback. The exact palette is centralized in `values/colors.xml` and `values-night/colors.xml`.

## Typography and controls

- System sans typography; use `sp` so Android font scaling remains effective.
- Clear hierarchy: 20–23sp screen titles, 15–17sp section titles, 13–15sp primary content, 11–12sp helper copy.
- Primary controls have a 48dp minimum height, sentence-case labels and 14dp corners.
- Text inputs have a 52dp minimum height and theme-aware foreground/hint colors.
- Checkboxes and radio rows target at least 48dp.
- Lists use theme-aware surfaces, subtle dividers and touch feedback.
- Screenshot/OCR workspaces keep a dedicated dark image canvas in both themes.

## Theme behavior

The app uses Material Components DayNight. The OS theme selects light or dark tokens automatically. Main and full-screen utility activities use transparent system bars with safe status-bar, navigation-bar, display-cutout and IME insets applied to the content root. Light/dark system icon appearance follows the active theme. Avoid new hard-coded colors in layouts or presentation code; use semantic resources.

## Navigation and information architecture

The main shell has four destinations:

1. **Run** — service state, loadout, start/stop, floating controls and quick actions.
2. **Builder** — nested destinations for Steps, Loadouts, and Values & Functions.
3. **Assets** — nested destinations for Tile Library and Grid & Click Points / OCR setup.
4. **More** — Code reference.

This groups the original six primary feature areas without deleting any of them. Secondary tabs remain discoverable, and existing fragments are reused rather than duplicated. The setup hub retains grid calibration, click-point creation, grid reading, last result, and saved profiles.

## Brand assets

The launcher icon and in-app brand mark use a simple automation robot motif in Trust Blue, white and Emerald. Android 8+ uses adaptive icon resources; density-specific raster fallbacks cover earlier Android versions.

## Shared surfaces and interaction

- `bg_surface_card.xml`: white/dark surface with a subtle outline and rounded corners.
- `bg_surface_soft.xml`: secondary surface for supporting information.
- `bg_list_row.xml`: theme-aware row surface with touch feedback.
- Floating run and click windows remain accessibility overlays; their actions, window flags, drag behavior and service lifecycle are preserved.
- Dialogs use the app's DayNight Material theme and existing action semantics.

## Preservation constraints

A visual redesign must not change accessibility service registration, screenshot capture, gesture dispatch, OCR thresholds, grid geometry, board planning, action execution, storage formats, loadout serialization, Termux command protocol, agent protocol, or floating overlay behavior. Preserve existing view IDs, layout resource names, intent extras and storage contracts.


## Floating automation controls

The floating click window uses progressive disclosure: a compact primary dock exposes Run, Add tap, Add hold, and Add swipe; a grouped More surface exposes secondary tools; and the Sequence drawer has an independent visibility toggle. The More surface and Sequence drawer are separate scroll regions with height limits derived from the available display height. New floating actions should be added to a named group through the grouped-action builder, not added as another permanent primary-dock row unless usage data justifies promoting them. Existing action callbacks, storage, recorder, markers, and accessibility overlay lifecycle must remain the source of behavior.
