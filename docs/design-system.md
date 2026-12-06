# Voice Lock Design System v1.1 — Prototype Violet

The Home reference is the supplied Voice Lock HTML prototype. Its colors define
the shared app palette; reusable UI must use the semantic resources below instead
of introducing screen-specific brand colors. App color values live in
`app/src/main/res/values/colors.xml`, type sizes in `dimens.xml`, and text roles
in `typography.xml`.

## Color palette

| Token | Value | Use |
|---|---|---|
| `primary` | `#7454C8` | Primary actions, active controls, and brand icons |
| `primary_light` | `#F0EBFA` | Soft selected and theme surfaces |
| `primary_dark` | `#6345AF` | Pressed and emphasized violet |
| `primaryHighlight` | `#C7AEF2` | Light accent and gradient start |
| `primaryOutline` | `#E1DDE8` | Outlines and separators |
| `bg` | `#FAF9FD` | Screen and window background |
| `surface` | `#F1EFF5` | Cards and standard content surfaces |
| `surfaceSunken` | `#EEE9FA` | Recessed and hero surfaces |
| `surfaceElevated` | `#FFFFFF` | Small white control and icon details |
| `border` | `#E1DDE8` | Neutral card and input outlines |
| `primary_text` | `#25212D` | Titles and primary copy |
| `secondary_text` | `#736A82` | Subtitles and supporting copy |
| `tertiary_text` | `#9890A5` | Hints and tertiary labels |
| `success` | `#27875D` | Successful and enabled state feedback |
| `warning` | `#F59E0B` | Warning feedback |
| `error` | `#EF4444` | Error feedback |

The shared violet gradient uses `brand_gradient_start`, `brand_gradient_center`,
and `brand_gradient_end` (`#C7AEF2`, `#7454C8`, `#6345AF`). Pro tags keep their
prototype gold treatment (`badge_pro_bg`, `badge_pro_text`). Error and success
colors are state feedback, not alternate brand palettes. Wallpaper previews,
user photos, camera previews, and theme artwork retain their supplied imagery.

Every app screen canvas uses `bg`, matching the Home background. Standard cards,
choice rows, and shared sheet panels use `surface`, matching the Home method cards.
Selected wallpapers, user photos, and live camera imagery remain content inside
their screens; they do not replace the app canvas color.
The lock screen uses a black canvas by default, with selected wallpapers and
custom photos rendered over it.

## Typography

Use Sora and `Text.VoiceLock.*` roles for app UI. Their font weights, sizes, and
line heights are defined in `typography.xml`; their sizes reference shared
dimensions in `dimens.xml`. Layouts must not add literal text sizes.

| Role | Size / line height | Weight | Use |
|---|---|---|---|
| `titleXL` | 20 / 28 sp | Semibold | Screen title |
| `titleL` | 18 / 28 sp | Semibold | Dialog or secondary heading |
| `titleM` | 16 / 24 sp | Semibold | Card title |
| `titleS` | 15 / 20 sp | Semibold | Compact section heading |
| `bodyL` | 14 / 22 sp | Medium | Main row and button copy |
| `bodyM` | 13 / 20 sp | Regular | Subtitle and description |
| `bodyS` | 12 / 20 sp | Regular | Helper copy |
| `caption` | 11 / 16 sp | Regular | Compact hint or navigation label |
| `overline` | 11 / 14 sp | Semibold | Badge or category label |
| `buttonL` | 14 / 24 sp | Bold | Main action |
| `buttonS` | 12 / 20 sp | Bold | Compact action |

The HTML Home prototype and shared success screen use Roboto, with
prototype-specific roles in `Text.VoiceLock.Home.*`; Home title is 22/26 sp,
subtitle is 13/16 sp, row titles are 14/17 sp, and method labels are 12/16 sp.
Use shared title, card-title, and subtitle dimensions on all other screens.

## Geometry and components

- Use ConstraintLayout for screen layouts and component positioning. Preserve
  the existing navigation and behavior while applying shared tokens.
- Spacing tokens: 4, 8, 12, 16, 20, 24, 32, 40, and 48 dp. Radius tokens:
  8, 12, 16, 20, and 24 dp. Use shared spacing tokens for screen margins and
  padding; keep art and component alignment offsets in named dimensions.
- Cards use `surface`, `radius_md`, and no decorative selected border unless the
  component recipe requires one. Selected state must also have a semantic cue.
- Primary buttons and active controls use `primary`; pressed states use
  `primary_dark`; disabled controls use `surfaceDisabled` and `textDisabled`.
- Feature icons share the violet brand accent and `icon_bg_brand` tile. Do not
  assign a different brand color to PIN, fingerprint, camera, voice, or settings.
- Use `surface` for standard dialog cards and sheet panels. Inputs use `field`,
  `border`, and semantic error styling. Status must remain readable without color.
- Keep touch targets at least 48 dp and support 360–412 dp widths, system insets,
  and increased font scaling.

## Home prototype match

The Home native ad and its loading shimmer use 140 dp square media with the
CTA in the right-hand column.

Keep the Home geometry and content order from the HTML source: fixed 68 dp
header; microphone artwork at 232 × 108 dp; 96 dp lock-method cards; 40 dp feature
icons; 54 × 62 dp theme preview; horizontal native ad. Method cards keep a
constant surface with no selection border or fill; show only the selected check.
The microphone artwork stays violet in both switch states. It uses three small,
soft violet rings only while Voice Protection is active. Remove side-wave bars
and stop animation while Home is hidden. Keep
the prototype’s 44 × 26 dp switches and 20 dp thumbs inside 48 dp touch targets.
Do not alter these reference dimensions during app-wide theme maintenance.

The Home voice setup prompt uses a centered rounded surface, a violet lock
icon, Home typography, a primary pill button, and a secondary text action.

The shared success screen centers a static green seal and the next action.
Its bottom native ad stacks media, attribution and headline, and a full-width
CTA. Ad eligibility follows the existing account settings.

Settings uses the Home title and row typography, a violet premium banner,
and flat rows with circular icon surfaces. Language and theme values appear
in compact pills at the end of their rows.

For any shared-token change, check its consumers across Home, setup, settings,
themes, premium, camera, lock, onboarding, and intruder-selfie screens. Update
this guide and the common resource files together.
