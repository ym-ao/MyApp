# MyApp UI Redesign Progress

## Approved design

- [x] Automation Lab visual philosophy.
- [x] Trust Blue & Emerald light palette: `#F7F9FC`, `#FFFFFF`, `#10243E`, `#0D4C9B`, `#2FA67A`.
- [x] Complementary dark palette and automatic Android DayNight behavior.
- [x] Complete redesign scope approved; preserve all existing features and technical invariants.

## Source-level implementation complete

- [x] Central semantic light/dark color tokens and Material theme styles.
- [x] Theme-aware status/navigation bars, buttons, text fields, checkboxes, radio controls and lists.
- [x] Reusable card, soft-surface and list-row resources with touch feedback.
- [x] Edge-to-edge main and utility screens with safe system-bar, display-cutout and keyboard insets.
- [x] Main shell with brand header and four primary destinations: Run, Builder, Assets, More.
- [x] New Trust Blue & Emerald robot launcher icon with adaptive-icon and legacy density assets.
- [x] Builder hub groups the original Steps, Loadouts, and Values & Functions fragments.
- [x] Assets hub groups the original Tile Library and Grid & Click Points / OCR setup fragments.
- [x] More keeps the existing Code reference viewer available.
- [x] Run dashboard hierarchy refined for status, loadout, automation and quick actions.
- [x] Steps list rows, sequence controls and secondary actions refined.
- [x] Tile Library rows show the image, level and confirmation/lock state separately.
- [x] Setup hub exposes grid, click point, OCR, last result and saved profiles.
- [x] Loadout settings receive a clear title, grouped sections and theme-aware fields.
- [x] Values & Functions receives theme-aware sections and selectable rows.
- [x] Code viewer separates source selection from readable code content.
- [x] Grid calibration and click-point screens receive clear introductions and screenshot workspaces.
- [x] Last-read result receives an explanatory header and dedicated image canvas.
- [x] Dynamic per-step editor receives a themed header, grouped form and differentiated actions.
- [x] Floating run panel, click toolbar, markers and status strip use semantic blue/emerald/error colors.
- [x] Existing dialogs inherit the Material DayNight theme; delete/cancel actions are visually distinguished where customized.
- [x] Existing loading, empty, warning, error and success messages remain available and inherit theme colors.
- [x] README, design system, navigation plan and progress record updated.
- [x] All original feature fragments and workflows remain accessible; no feature implementation was removed.

## Screen inventory

| Screen / state | Source-level status |
|---|---|
| Main shell / navigation | Redesigned; four grouped destinations |
| Run dashboard | Redesigned |
| Steps / custom action list | Redesigned |
| Add-step and action dialogs | Material DayNight theme; existing behavior retained |
| Loadout settings | Redesigned hierarchy and theme |
| Values and Functions | Redesigned hierarchy and theme |
| Tile Library and level editor | Redesigned rows and theme |
| Grid / click-point setup hub | Redesigned |
| Grid calibration | Redesigned title, controls and screenshot workspace |
| Click-point calibration | Redesigned title, controls and screenshot workspace |
| OCR / last-read result | Redesigned explanatory header and image canvas |
| Code reference | Redesigned source selector and code workspace |
| Individual step settings | Redesigned dynamic form and actions |
| Floating run panel | Palette and surface aligned; service behavior preserved |
| Floating click toolbar / markers | Palette and surface aligned; service behavior preserved |
| Empty / warning / error / success states | Existing messages retained and theme-aware |

## Regression boundaries

No intentional changes were made to automation algorithms, gesture dispatch, screenshot capture, OCR, board planning, storage serialization, loadout formats, Termux command handling, page-agent protocol, or accessibility service lifecycle. Navigation groups existing fragments. Existing view IDs, layout resource names, intents and data contracts remain preserved.

## Verification performed

- Project based on the user's uploaded `MyApp.zip` and previous redesign Batch 01.
- All 29 XML resource files parsed successfully.
- Resource-reference audit found no unresolved color, drawable, layout, mipmap, string, style or XML references.
- Every original layout resource name and every original layout view ID is preserved.
- Every original project file remains present.
- Source comparison confirms changes are limited to UI/presentation files, navigation grouping, system-inset and keyboard configuration, launcher branding, user-facing navigation labels and documentation; engine, OCR, board-planning, model, storage, Termux and agent logic were not intentionally modified.
- `MainActivity.kt` and `HubFragments.kt` compiled successfully against minimal Android/AndroidX API stubs.
- ZIP integrity will be checked on the final package.
- Full Android build was not run: no Gradle executable, Gradle wrapper scripts/JAR or Android SDK/dependency classpath is available in this environment.
- No Android device/emulator is available here; runtime navigation, accessibility, screen-reader, font-scaling, gesture and automation regression tests remain unverified.

## Final status

The **source-level redesign is complete** across the existing app screens, navigation, dialogs, dynamically built views and floating overlays. Build and device acceptance are separate remaining verification steps; they are not claimed as passed.

## CI follow-up fix — ColorStateList import

- Latest GitHub Actions run (commit `fbbb0e5a89c9ffe2c995062fd4069a06674723cf`) passed Android resource processing and reached Kotlin compilation.
- The only compiler diagnostics in the supplied full log were two `Unresolved reference: ColorStateList` errors in `ActionSettingsActivity.kt` at the two button tint assignments.
- Added the missing Android framework import `android.content.res.ColorStateList`; retained both existing tint assignments and their `surface_variant` color so Delete and Cancel keep their intended appearance.
- Reviewed the complete activity: the two references share the same missing type import; no additional code changes were needed in that screen. `minSdk 24` also remains compatible with the activity's existing `getColor()` calls.
- Static verification: import is present exactly once, both references resolve by package/type name, all project XML remains parseable, and ZIP integrity passes.
- Full Gradle/Kotlin Android compilation and device regression testing still require the GitHub Actions Android toolchain; they are not claimed as passed here.

## Device / build acceptance still required

1. Run the Android build in GitHub Actions and resolve any compiler/resource failures revealed by the real Android toolchain.
2. Install the APK and check all four main destinations and every nested destination.
3. Verify light/dark mode, font scaling, small displays, landscape calibration, dialogs and floating overlays.
4. Re-run automation, OCR, Termux and storage workflows to confirm no regressions.


## Screenshot-driven UI polish (2026-12-27)

Reviewed the installed-app screenshots for Run, Builder, Assets and More. The Trust Blue / Emerald visual direction and four-destination navigation are consistent. Applied a focused spacing/viewport polish without changing view IDs or application behavior:

- Added consistent 4dp horizontal and 3dp vertical margins through the shared Material button style so adjacent actions no longer visually collide.
- Increased the Run dashboard's trailing scroll space and disabled clipping of scroll padding so the final card/actions can clear the bottom edge comfortably.
- Preserved the existing four navigation destinations, fragment hierarchy, action IDs, list behavior, and source-reference content.

Screenshot-only limitations: the supplied captures do not establish light-theme appearance, alternate device widths, or every screen's interaction behavior. Those still require device acceptance.


## Floating Functions & Values menu redesign (2026-12-27)

Replaced the system `AlertDialog.setItems()` text-only list in `Logic.kt` with a custom Trust Blue / Emerald floating panel:

- Added grouped sections for Functions, Conditions & Loops, and Values & Tools.
- Added concise action descriptions, visual icon tiles, separators, a dedicated close control, and a persistent end-of-list hint.
- Made the action list scrollable with a display-height-aware maximum so the panel remains usable on shorter screens.
- Kept the original 13 action indices and moved their existing handlers into `runLogicMenuAction()` unchanged; selection still invokes the same forms, box picker, ActionStore operations, and Termux integrations.
- Device validation is still required for overlay sizing, scrolling, touch targets, and every action workflow. A full Android Gradle build was not available in this environment.


## Click-step persistence and stale-marker fix (2026-12-28)

Investigated the reported sequence-empty / "That step no longer exists" failure in the uploaded Functions & Values redesign ZIP. Confirmed a lifecycle data-loss bug:

- `ClicksFragment.onPause()` called `saveRepeat()`.
- The old `saveRepeat()` persisted the Fragment's entire in-memory `CustomActions` snapshot, not just the repeat count.
- The accessibility service adds click/hold/swipe steps while the app is backgrounded. When the Builder Fragment paused, its stale snapshot could overwrite the service's newly saved steps with the earlier empty list.
- This explains both symptoms: the floating window reports that a click was added, but opening its marker then cannot find the indexed step, and Builder's automation sequence remains empty.

Fixes:
- `saveRepeat()` now reloads the latest active-loadout actions from `ActionStore`, changes only the repeat count, and saves that fresh snapshot. It no longer writes stale step data during `onPause()`.
- Floating-window add confirmations now use the actual insertion index returned by `ActionStore.insert()`, so messages remain correct when the insertion cursor is set inside the list.

Audit:
- Reviewed the other `ActionStore.save()` call sites in the uploaded Kotlin sources. Service-side click/marker writes load the current list before modifying it; the settings editor loads its selected step on entry; no second matching background-pause whole-list overwrite was found in the reviewed call sites.
- ZIP integrity and duplicate-entry checks passed. Source-level regression assertions passed.
- Full Gradle compilation/device execution could not be run here because the archive has no Gradle wrapper and Gradle is not installed in this environment. Build and on-device verification remain required.

## Floating click window: compact / expanded architecture (2026-12-28)

Implemented the approved two-size direction in `AutomationService.kt` while retaining the existing accessibility-service and `ActionStore` execution paths.

- Compact dock keeps Run, Add tap, Add hold, and Add swipe immediately available.
- Expanded tools are grouped into Record & Detect, Board & Timing, and Edit & Navigate; this retains Recorder, Show/Hide clicks, Find text/image, Save status, Sort, Merge, Summon, Wait, Remove last step, Functions & Values (ƒx), Switch loadout, Run window, Open MyApp, and Close window.
- Functions & Values remains available; no action family was intentionally removed.
- Sequence drawer has its own toggle independent of compact/expanded mode, reads the active loadout directly from `ActionStore`, refreshes while open, and opens the existing step settings screen when a row is selected.
- Sequence and More content use independently scrollable, screen-height-adaptive viewports to avoid unbounded overlay growth on smaller displays.
- Existing recorder, marker, action creation, loadout, run-window, and FX callbacks remain the underlying handlers; no new storage format or automation action protocol was introduced.
- The action groups are built through a reusable grouped-action helper so future tools can be added to an appropriate category without changing the primary dock layout.

Verification performed for this update: source-level review of all existing click-window actions and callback targets; static checks for retained action entry points and overlay cleanup; ZIP integrity and XML parsing. A full Gradle build and on-device interaction test were not available in this environment and remain required before acceptance.

## More-tools visibility regression (2026-12-30)

Reviewed the user's screenshot showing a large empty area after opening More tools. Root cause was a nested visibility-state mismatch in `AutomationService.showClickWindow()`:

- `morePanel` (the LinearLayout containing all secondary action groups) was initialized as `GONE`.
- The More toggle and header only changed the parent `moreScroll` visibility, never changing the child's visibility.
- Android therefore displayed the scroll container's reserved viewport while keeping all secondary action rows hidden.

Fix:
- Added one `setMorePanelVisible()` state transition used by both the More button and header toggle.
- The helper synchronizes the parent ScrollView and its child LinearLayout visibility, the expanded-state flag, viewport sizing, and chevron.
- Closing More hides both parent and child; reopening restores all grouped actions.

This fixes the empty More panel without changing the existing action callbacks or action storage. Source-level checks and archive integrity passed. Device interaction and full Gradle compilation still require the user's Android build environment.

## Floating More action tile sizing follow-up
- Fixed long secondary-action labels such as `ƒx Functions & Values` being clipped by the previous fixed 38dp row height.
- More action tiles now support up to two lines, with a taller row when a label needs wrapping; shorter rows remain compact.
- No action labels, callbacks, action types, or persistence behavior were changed.
- Termux integration assessment: the current bridge is useful but not a full bidirectional RPC channel. Termux can send `run`, `list`, `tap`, `set`, and `stop` commands to a live MyApp accessibility service. MyApp can launch Termux scripts and pass recognized text; scripts can write values back through the token-protected `set` command. Current script completion reports only `done`/`failed`, not arbitrary stdout/stderr, and Termux cannot currently query arbitrary MyApp values or receive structured command responses. See the user-facing handoff for a concrete round-trip example and limitations.


## Termux Bridge v2 implementation

- Added authenticated protocol v2 commands: ping, status, get, getall, set, steps, run, agent, tap, stop and script-result callback.
- Termux can inspect/update named MyApp values, inspect the active loadout's steps, start a saved function or current sequence, dispatch a tap and request a stop.
- MyApp Run Termux Script now captures stdout, stderr and exit code and returns them to named values (`NAME.stdout`, `NAME.stderr`, `NAME.exit_code`) while preserving the existing `NAME=done/failed` status contract.
- Added a generated Termux helper in Builder → Values & Functions and documented setup, permissions, commands, limits and troubleshooting in `docs/TERMUX_BRIDGE_V2.md`.
- Receiver commands require the per-install token; values/output are bounded to prevent oversized broadcasts.
- Static source and packaging checks completed. A full Gradle build and real Termux/device round-trip remain required before declaring device acceptance.


## Detection workflow and floating tile sizing update

- More-menu action tiles now use consistent dimensions and centered two-line labels; Remove last step and Functions & Values have balanced line breaks.
- Reworked the screen-detection dialog for readable high-contrast labels, fields, hints and action descriptions.
- Detection can now tap a matched text/image, call a saved function when matched, set a named value when matched, wait for a target, or branch by skipping steps when absent.
- Existing text recognition, image-template selection, and ActionStore serialization are retained. Device verification remains required.
