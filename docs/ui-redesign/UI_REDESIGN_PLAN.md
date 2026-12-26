# MyApp — UI/UX Redesign Plan and Screen Inventory

**Status:** Direction approved; specification milestone  
**Approved direction:** Automation Lab  
**Approved palette:** Trust Blue & Emerald  
**Date:** 2026-12-26

## 1. Source audit

Inspected the uploaded project ZIP, Kotlin sources, XML layouts, manifest, Gradle configuration, theme resources, and README. The separate `MyApp_code_guide.txt` and `Android_UI_UX_Master_Prompt.txt` were also supplied and read in the conversation.

### Actual project baseline

- Native Android application using Kotlin, XML layouts, ViewBinding, AppCompat, Material Components, and ViewPager2.
- Namespace/application ID: `com.example.myapp`.
- `minSdk 24`, `targetSdk 34`, `compileSdk 34`, Java/Kotlin target 17.
- Existing main navigation is a `ViewPager2` with six tabs in `MainActivity`: Run, Steps, Loadout, Values, Library, Code.
- `SetupActivity` hosts `SetupFragment`; it is opened from the Steps workflow. `SetupFragment` is not one of the six main tabs.
- Additional activities: grid calibration, click-point setup, last-read result, and step settings.
- Core automation is implemented in `AutomationService`; board planning, OCR, storage, Termux command handling, and floating windows are separate code areas.
- Existing theme uses Material Components DayNight and currently has a teal palette.
- No `plan.md` exists in the uploaded ZIP. The README contains a roadmap section, but parts of it conflict with the code and feature guide; it must not be treated as a reliable list of unbuilt features without verification.

## 2. Feature preservation map

The redesign must preserve the following real workflows and their data:

- Accessibility service enablement and notification/status behavior.
- Loadout creation, rename, deletion, switching, and per-loadout settings.
- Start Loop, stop, pause, countdown, run status, and run history.
- Sort Board, Merge Chain, Hold Summon, and Test Tap.
- Steps list, repetitions, step ordering, editing, deletion/undo, and custom actions.
- Tap, hold, swipe, wait, sort/merge/summon, find text/picture, and other existing step types.
- Record and replay workflows.
- Groups, if/else blocks, variables, functions, and nested function execution.
- Grid profiles, multi-region calibration, manual and fast-grid placement.
- Named click points and screen-size/orientation handling.
- Board screenshot reading, OCR, confidence states, result overlay, and last-read data.
- Tile Library, assigning levels, locking, lock-all, and deleting unlocked entries.
- Floating run panel, click window, markers, overlay positioning, and emergency stop behavior.
- Termux commands, script execution, page agent, and token-based authorization.
- Code tab's read-only source copies and copy action.

No persisted storage schema or protocol may be changed solely for visual reasons.

## 3. Screen inventory and redesign scope

| Screen / surface | Current source | Proposed destination / treatment | Priority |
|---|---|---|---|
| Main host/navigation | `MainActivity.kt`, `activity_main.xml` | Four-destination Run / Builder / Assets / More architecture; preserve state and back behavior | P0 |
| Run dashboard | `RunFragment.kt`, `fragment_run.xml` | Service status, loadout selector, primary Start, common actions, recent activity | P0 |
| Steps / builder | `ClicksFragment.kt`, `activity_actions.xml` | Visual step list, add-step actions, reorder/edit, run list, grid tools entry | P0 |
| Loadout settings | `LoadoutFragment.kt`, `activity_settings.xml` | Group settings into General, Timing, Loop, Sort & Merge, Battery; preserve every field | P0 |
| Values / logic | `LogicFragment.kt` | Organize variables, functions, conditions, Termux; preserve existing operations | P1 |
| Tile Library | `LibraryFragment.kt`, `activity_library.xml` | Search/filter/grouping if supported by current data; tile edit/lock and bulk actions | P1 |
| Code viewer | `CodeFragment.kt`, `fragment_code.xml` | Secondary destination under More; retain read-only and copy behavior | P2 |
| Setup hub | `SetupActivity.kt`, `SetupFragment.kt`, `fragment_setup.xml` | Assets hub for grids, points, read board, results, saved profiles | P0 |
| Grid calibration | `CalibrationActivity.kt`, `activity_calibration.xml`, `GridOverlayView.kt` | Focused image workspace with visible modes, region controls, undo/save | P0 |
| Click-point setup | `ClickPointActivity.kt`, `activity_click_point.xml` | Focused screenshot/point placement workspace | P1 |
| Last-read result | `ReadResultActivity.kt`, `activity_read_result.xml`, `ResultOverlayView.kt` | Clear legend, result summary, readable overlay and recovery actions | P1 |
| Step settings | `ActionSettingsActivity.kt` | Contextual bottom sheet/dialog or focused editor; retain all current parameters | P1 |
| Floating run panel | `AutomationService.kt` | Compact always-available Start/Pause/Stop/status surface; keep overlay permissions/behavior | P0 |
| Floating click window | `AutomationService.kt` | Compact action palette with grouped secondary actions; retain all buttons and marker controls | P0 |
| Notifications / stop action | `AutomationService.kt`, `StopReceiver.kt` | Consistent status and stop affordance; no behavior regression | P0 |
| Termux / page agent | `Logic.kt`, `TermuxReceiver.kt`, `Agent.kt`, `agent.py` | More > Integrations/help; do not invent an in-app AI assistant screen | P1 |
| Empty/loading/error/progress states | Across fragments/activities/service | Consistent reusable patterns, honest progress, explicit recovery | P0 |

## 4. Proposed navigation map

- **Run:** readiness, active loadout, Start/Stop, Merge, Sort, Summon, Test Tap, recent run status.
- **Builder:** step sequence, add/edit/reorder actions, record, groups/conditions/functions, list execution.
- **Assets:** grid profiles, click points, OCR/read board, last result, Tile Library.
- **More:** loadout settings, advanced Values/Termux options, Code viewer, app preferences.

The final placement of Values and loadout management will be validated against actual usage and available screen width. Do not duplicate the same setting in multiple places. The floating run and click windows remain overlays, not destinations.

## 5. Roadmap audit and uncertainty

The README's roadmap lists auto-sort, manual click set, sequencer, auto-merge, floating panel, keep-alive/battery, and profile management as future work. The current source and code guide already describe Sort Board, custom action lists, Merge Chain, floating panel, battery optimization guidance, and loadouts. Therefore those README roadmap entries are stale or ambiguous, not safe evidence of missing features. This redesign will preserve the implemented behavior and will not mark any roadmap item complete or add speculative features.

The page agent exists as a Termux-driven workflow, but the code guide says there is no in-app button for it. The design may provide accurate integration guidance, but it must not fabricate an AI Assistant feature.

## 6. Implementation batches after this specification

1. **Foundation:** resource palette, theme variants, typography/spacing/shape tokens, shared styles/drawables, edge-to-edge/insets helpers, accessibility baseline.
2. **Navigation + Run:** main navigation host, Run dashboard, status, loadout selector, common actions and recent run state.
3. **Builder:** step list, add/edit/reorder flows, recording entry, step settings surface.
4. **Assets:** setup hub, grid calibration, click-point editor, OCR result, tile library.
5. **More + settings:** Loadout settings, Values/Functions, Termux information, Code viewer, app settings.
6. **Floating surfaces + polish:** run panel, click window, markers, dialogs, empty/loading/error/progress states, responsive and dark-mode refinements.
7. **Verification:** build, unit tests, UI/instrumentation tests where available, manual workflow checklist, data-preservation checks, screenshots across supported layouts.

Batches must remain substantial and logically scoped. Do not split into cosmetic micro-patches.

## 7. Non-goals / constraints

- No Compose migration.
- No new AI Assistant, scheduler, cloud sync, account system, or other unimplemented feature.
- No changes to OCR algorithms, board-planning rules, automation timing semantics, Termux command protocol, or persisted data formats for styling purposes.
- No removal of Code, Values, Loadouts, Setup, floating tools, or advanced controls merely to simplify navigation.
- No claim that tests pass until they are run and results recorded.
