# MyApp UI Redesign Plan

## Product baseline

MyApp is a native Android accessibility automation app using Kotlin, XML layouts, AppCompat/Material Components, ViewPager2, fragments, activities and an AccessibilityService. Its engine performs screenshot capture, OCR, gesture dispatch, grid/point management, board planning, action lists, loops, floating controls and Termux integration.

No `plan.md` was present in the supplied project. The README includes a stale roadmap section whose items overlap functionality already implemented in source. The uploaded code guide and actual source are therefore the baseline for current scope. No speculative product features are added by this redesign.

## Approved design direction

Automation Lab visual philosophy with the exact Trust Blue & Emerald light palette:

- Background `#F7F9FC`
- Surface `#FFFFFF`
- Primary text `#10243E`
- Primary brand `#0D4C9B`
- Accent `#2FA67A`

A complementary navy/blue/emerald dark palette is provided through Android DayNight resources. Red remains reserved for stop/destructive actions; amber remains semantic for warning/uncertain states.

## Navigation and screen map

| Main destination | Nested destination / workflow | Existing behavior preserved |
|---|---|---|
| Run | Dashboard, service status, loadout selection, start/stop, quick actions, floating windows | Run loop, Merge, Sort, Summon, Test Tap, floating panel and click window |
| Builder | Steps | Add/edit/reorder/delete actions, run list, repeat count, recording and action settings |
| Builder | Loadouts | Grid and click-point assignment, timing ranges, loop settings, safety and loop order |
| Builder | Values & Functions | Values, conditions, groups, functions and Termux setup/commands |
| Assets | Tile Library | Tile image references, level assignment, locking and bulk actions |
| Assets | Grid & Click Points | Grid profiles, calibration, saved points, OCR reading, last result and saved profile selection |
| More | Code reference | Read-only engine source copies and copy action |
| Separate activity | Individual step settings | Touch/hold duration, delay, repetitions, jitter, delete/cancel/save |

The main navigation consolidates six original destinations into four groups. It reuses the existing fragment implementations; it does not remove or replace their data or behavior. Nested hub tabs provide access to all original destinations.

## Shared UI foundation

- Semantic tokens in `res/values/colors.xml` and `res/values-night/colors.xml`.
- Material DayNight theme and shared button/input/checkbox/radio/list styles.
- Reusable surface, soft-surface and list-row drawables.
- Existing view IDs and layout names remain stable for ViewBinding.
- Text uses scalable `sp`; primary touch targets remain at least 48dp where practical.
- Screenshot/OCR canvases remain dark for reliable image contrast in both themes.

## Extension rules

Future features should be placed in the nearest existing hub where appropriate. Add a new top-level destination only when the workflow cannot reasonably fit an existing area. Use secondary tabs or contextual surfaces rather than expanding the primary navigation bar indefinitely. New UI must use the same semantic tokens and shared styles.

## Regression boundaries

Presentation changes must not alter accessibility service registration, permissions, screenshot capture, gesture dispatch, OCR algorithms/thresholds, tile matching, grid geometry, BoardPlanner rules, action execution, storage formats, loadout serialization, Termux command/token protocol, page-agent protocol, or floating overlay window flags and lifecycle. Preserve intent extras and existing binding IDs.

## Floating click-window architecture (approved 2026-12-28)

The floating click window uses two sizes with progressive disclosure:

- **Compact dock:** Run, Add tap, Add hold, and Add swipe remain immediately available. The independent Sequence toggle and More entry remain discoverable.
- **Expanded dock:** exposes secondary tools in named groups without changing the primary action layout.
- **Sequence drawer:** can be opened independently of the dock size, displays the active loadout's current ordered steps, and opens the existing step-settings flow when a row is selected.
- **More groups:** Record & Detect (Recorder, Show/Hide clicks, Find text/image, Save status); Board & Timing (Sort, Merge, Summon, Wait); Edit & Navigate (Remove last step, Functions & Values, Switch loadout, Run window, Open MyApp, Close window).

Future floating actions must be added to an existing or new named group through the grouped-action builder. Promote an action to the compact dock only when it is a frequent primary action; do not add permanent rows or shrink existing touch targets to make room. Long secondary lists must remain scrollable and their viewports must adapt to available display height. Sequence data must always be read from the active `ActionStore` loadout and must not maintain a second editable copy. Existing callbacks, recorder behavior, marker operations, accessibility overlay flags, and storage formats are invariant.
