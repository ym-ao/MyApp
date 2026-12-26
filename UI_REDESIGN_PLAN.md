# MyApp UI Redesign Plan

## Product and architecture baseline

The supplied project is a native Android application using Kotlin, XML layouts, AppCompat/Material Components, ViewPager2, fragments, activities, and an AccessibilityService. The automation engine and its local storage are separate from most presentation code. The redesign therefore prioritizes XML resources, screen composition, theme tokens, and presentation-only Kotlin view construction.

No `plan.md` exists in the supplied project. `README.md` contains a section labelled `Roadmap (not yet built)`, but its items overlap features that the current source already implements (manual click/action lists, sequencing, sort/merge, floating controls, and loadout/profile management). Treat those roadmap bullets as stale historical documentation, not as authorization to add or remove product scope. The source and the current behavior guide are the baseline for existing capabilities.

## Confirmed existing destinations and workflows

| Destination / workflow | Existing functionality to preserve | Proposed presentation |
|---|---|---|
| Run | Accessibility status, loadout selection, start loop, floating windows, individual Merge/Sort/Summon/Test Tap | Status summary, loadout panel, primary run controls, grouped quick actions |
| Steps | Custom tap/swipe/hold/wait and built-in actions; reorder, edit, delete/undo, repeat count | Sequence overview, clear add/run controls, readable step rows and contextual actions |
| Loadout | Grid/click point selection, timing ranges, loop behavior, safety settings, ordered loop steps | Grouped configuration sections, concise descriptions, clear advanced settings hierarchy |
| Values | Named values, Termux commands and permissions, functions | Distinct Termux, Values and Functions sections; selectable rows |
| Library | Tile images, level assignment, lock, bulk lock and delete-unlocked | Summary, management actions and readable saved tile rows; future grid/gallery only if compatible with current data model |
| Code | Read-only source copies and copy action | Source selector and readable code workspace |
| Setup hub | Grid calibration, click points, OCR read, last result, saved profiles | Dedicated setup actions and saved profile list |
| Grid calibration | Screenshot, manual/fast grid, multiple regions, undo/clear/save | Screenshot-first workspace with distinct calibration controls |
| Click-point setup | Screenshot, mark/reposition point, save | Screenshot-first point placement workspace |
| Last-read result | Screenshot and result overlay | Full image canvas and readable result summary |
| Step settings | Hold/swipe/wait timing, delay, repetitions, jitter, delete/cancel/save | Focused step editor with grouped fields and clear commit actions |
| Floating run panel | Start/stop, loadout, click window, hide, draggable overlay | High-contrast compact overlay; preserve drag and action behavior |
| Floating click toolbar | Add tap/swipe/hold, feature steps, recording, find, functions, markers, loadout, status, pause/stop | Compact grouped tool palette and status strip; preserve every action and touch target |

## Shared UI foundation

- Semantic color resources live in `res/values/colors.xml` and `res/values-night/colors.xml`.
- Common controls are themed centrally in `res/values/themes.xml`.
- Shared surface shapes live in `res/drawable/`.
- Layout resource names and existing view IDs are preserved so generated ViewBinding classes and existing controller code remain connected.
- Keep typography scalable in `sp`; touch targets should remain at least 48dp where practical.
- Avoid screen-specific hex colors. Use semantic tokens for brand, surface, text, success, warning, error and outline.

## Navigation approach

The existing six feature destinations remain in their current order and continue using the existing fragment adapter. The navigation strip has moved to the bottom of the main shell, and the shell now supplies a compact brand header. This is a presentation placement change, not a feature consolidation. Do not remove Loadout, Values, Library or Code to imitate a four-tab concept unless a later product decision explicitly approves that information-architecture change.

## Extension compatibility

The current source includes Termux integration and a page agent, saved loadouts, grid profiles, click points, custom actions, functions, OCR and a tile library. Their current destinations and workflows must remain discoverable. The redesign should use grouped sections and secondary surfaces instead of adding speculative destinations. No new roadmap feature is introduced by this redesign plan.

## Regression boundaries

Presentation-only changes must not alter:

- Accessibility service registration, permissions or service lifecycle.
- Screenshot capture, gesture dispatch or floating overlay window types/flags.
- OCR thresholds, tile matching, grid geometry or board-reading logic.
- BoardPlanner sort/merge rules and safety checks.
- ActionStore, SettingsStore, LoadoutStore, GridStorage, ClickPointStorage, TileLibrary or RunLog formats.
- Termux token/command protocol, page-agent protocol or file exchange.
- Existing click/step IDs, fragment order, intent extras, or navigation contracts.

Any required behavioral change must be separately explained and tested.
