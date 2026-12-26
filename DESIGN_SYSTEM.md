# MyApp Design System — Trust Blue & Emerald

## Direction

Approved direction: **Automation Lab**, using the **Trust Blue & Emerald** palette. The visual language is a calm, professional automation workspace: clear hierarchy, compact controls, readable surfaces, and restrained accent color. Avoid purple, excessive glow, decorative gradients, and nested card overload.

## Color tokens

| Token | Light | Dark | Use |
|---|---|---|---|
| `app_background` | `#F7F9FC` | `#0B1727` | Main screen canvas |
| `surface` | `#FFFFFF` | `#122238` | Cards, panels, lists |
| `surface_variant` | `#EDF2F8` | `#1A304B` | Secondary surfaces |
| `text_primary` | `#10243E` | `#EDF4FC` | Primary text |
| `text_secondary` | `#52657D` | `#A8B9CC` | Supporting text |
| `brand_primary` | `#0D4C9B` | `#4C91E3` | Primary actions and selection |
| `brand_accent` | `#2FA67A` | `#42BD8D` | Success and positive actions |
| `error` | `#C6283D` | `#FF7181` | Destructive / stop states |
| `outline` | `#D8E1EC` | `#30465F` | Dividers and boundaries |

The 60/30/10 guidance is a composition principle, not a per-widget formula. Blue remains the primary brand color; emerald is reserved for positive status and secondary emphasis. Red remains semantically distinct for stop/destructive actions.

## Typography and controls

- Use the system sans family and native Android font scaling.
- Primary buttons have a 48dp minimum height, bold sentence-case labels, and 14dp rounded corners.
- Text inputs have a 52dp minimum height and clear hint/foreground contrast.
- Checkboxes and radio controls use the primary blue selection color and a 48dp minimum row height.
- Lists use the current theme surface with a subtle divider.
- Keep screenshots and OCR canvases on a dedicated dark canvas so image contrast remains stable in both themes.

## Theme behavior

`values/colors.xml` defines the light palette. `values-night/colors.xml` defines its dark counterpart. Theme colors are referenced through tokens; avoid introducing new one-off hex values in layouts. Existing semantic success/error colors should remain semantic and not be recolored as generic brand decoration.

## Navigation

The six existing feature destinations remain intact: Run, Steps, Loadout, Values, Library, and Code. The home screen now uses a compact brand header, a full-height content pager, and a bottom tab strip. This is a visual/navigation placement change only; fragment ownership and page order are unchanged.

## Preservation constraints

Do not change `AutomationService`, OCR algorithms, gesture dispatch, board planning, storage formats, loadout serialization, Termux command semantics, or floating-window behavior as part of a visual-only change. Preserve view IDs because Kotlin view binding and screen controllers depend on them.
