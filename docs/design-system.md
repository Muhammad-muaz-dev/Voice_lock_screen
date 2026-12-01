# Voice Lock design system — Version 1.0 (Clean Modern Violet)

Approved reference: **Voice Lock Design System v1.0** (Secure. Smart. Yours.).
This specification defines the reusable visual language for the Voice Lock app.
Reference values below are transcribed from the approved design board; component recipes
describe its visual intent.

## Foundations

- Theme: Light / Clean Modern. Use the lavender-pink app_bg artwork on app pages with violet controls and violet-to-pink gradients for prominent actions.
- Typeface: **Plus Jakarta Sans** (with Sora compatibility), weights 400, 500, 600, 700.
- Reference frame: **390 × 844 dp**, adapting to **360–412 dp** widths.
- Android sizes: dp for geometry, sp for text.
- Source resources: `app/src/main/res/values/colors.xml`, `dimens.xml`,
  `typography.xml`, `themes.xml`.

## Color tokens

### 01. Color Palette

Use app_bg on the pre-login and post-login hosts, including the area behind the transparent status bar. Standard pages use the host background and retain system insets. The default lock wallpaper also uses app_bg.
Selected themes, user photos and live camera previews provide their own imagery.
Keep readable surfaces for dialogs, toolbars, cards and controls over the artwork.
The flat bg token is used for startup, window fallbacks and opaque navigation surfaces.

| Group | Token / Resource | Hex Value | Role |
|---|---|---|---|
| **Primary** | `primary` | #7130F4 | Main brand violet; primary buttons, active toggles, accents |
| **Primary** | `primary_light` / `primaryLight` | #F1E7FF | Soft lavender; icon backgrounds, tags, selected tints |
| **Primary** | `primary_dark` / `primaryDark` | #5523BC | Deep violet for pressed and emphasized states |
| **Brand gradient** | `brand_gradient_start` / `brand_gradient_center` / `brand_gradient_end` | #5945F4 / #982DF2 / #F32DC2 | Violet-to-pink gradient for prominent actions and illustrations |
| **Background** | `bg` / `bg_screen` | #F2E6FA | Window and status bar fallback |
| **Background** | `surface` / `card` | #FAF4FD | Light lavender card surface; switch off tracks retain their separate #D6D6D6 token |
| **Background** | `surfaceElevated` / `navBar` | #FFFFFF / #F6EDFC | Elevated sheets and bottom navigation container |
| **Background** | `border` | #E7D9F1 | Input outlines and unselected controls |
| **Text** | `primary_text` / `textPrimary` | #100D2D | Headings, titles, main body text |
| **Text** | `secondary_text` / `textSecondary` | #454064 | Subtitles, helper text, captions |
| **Text** | `tertiary_text` / `textTertiary` | #716989 | Placeholders, disabled text, search hints |
| **Semantic** | `success` / `semantic_success` | #22C55E | Success states, active badges, positive toast |
| **Semantic** | `warning` / `semantic_warning` | #F59E0B | Warning indicators, quotes accent |
| **Semantic** | `error` / `semantic_error` | #EF4444 | Error outlines, error text, alerts |
| **Semantic** | `info` / `semantic_info` | #7130F4 | Info badges, notifications, new tags |

### Component & Badge Specific Tokens

| Group | Token | Value | Role |
|---|---|---|---|
| Badges | `badge_not_setup_bg` / `_text` | #F1E7FF / #7130F4 | "Not Set Up" status pill |
| Badges | `badge_new_bg` / `_text` | #7130F4 / #FFFFFF | "New" feature tag |
| Badges | `badge_pro_bg` / `_text` | #FEF3C7 / #D97706 | "Pro" entitlement tag |
| Badges | `badge_active_bg` / `_text` | #DCFCE7 / #16A34A | "Active" status indicator |
| Icons | `icon_bg_voice` | #F1E7FF | Voice feature icon container |
| Icons | `icon_accent_pin` / `icon_bg_pin` | #7130F4 / #F4EFFE | PIN feature icon & container |
| Icons | `icon_accent_fingerprint` / `icon_bg_fingerprint` | #C32262 / #FDE9F4 | Fingerprint feature icon & container |
| Icons | `icon_accent_camera` / `icon_bg_camera` | #7130F4 / #F1E7FF | Camera feature icon & container |
| Icons | `icon_accent_quotes` / `icon_bg_quotes` | #7130F4 / #F1E7FF | Quotes feature icon & container |
| Icons | `icon_accent_themes` / `icon_bg_themes` | #7130F4 / #F3E8FF | Themes feature icon & container |
| Icons | `icon_accent_settings` / `icon_bg_settings` | #100D2D / #F1E7FF | Settings feature icon & container |
| Controls | `switch_track_on` / `switch_track_off` | #7130F4 / #D6D6D6 | Switch track on / off |
| Overlays | `dialog_btn_cancel_bg` | #F1F2F6 | Dialog secondary / cancel button |
| Overlays | `scrim` / `scrimStrong` | #66000000 / #CC000000 | Coach-mark dim / full guide overlay above system settings |
| Glow | `primaryGlow` | #337130F4 | Soft violet halos, illustration glows, pressed-mic ring |
| Glow | `successGlow` | #3322C55E | Success badge halo |
| Semantic | `successStrong` | #16A34A | Voice-enrolment progress arc and check (with `successSoft` track) |
| Glass | `glassFill` / `glassDot` | #40FFFFFF / #99FFFFFF | Frosted keys and dots on wallpapers; translucent chips on the violet hero |
| Glass | `whiteSoft` / `whiteMuted` | #1FFFFFFF / #D9FFFFFF | Decorative circles and secondary text on the violet hero card |
| Overlays | `toast_bg_dark` / `toast_bg_info` | #1E293B / #EFF6FF | Dark toast / info banner backgrounds |

## Typography

Set every screen title directly with `android:textSize="20sp"`. Keep title sizes independent of dimension resources. Use `Text.VoiceLock.<role>` for typography roles. Size and line height
are in sp. Every screen has one title (maximum two lines); descriptions use
`textSecondary`. Reuse a role from this table rather than inventing a size.

| Role | Size / line | Weight | Use |
|---|---|---|---|
| displayNumber | 44 / 52 | 700 | Paywall price |
| clock | 36 / 44 | 700 | Lock screen time |
| display | 34 / 42 | 700 | Paywall title |
| headline | 28 / 36 | 700 | Onboarding title |
| titleXL | 20 / 20 | 600 | Tab screen title |
| titleL | 20 / 28 | 600; 700 for success | Sub-screen title |
| titleM | 18 / 24 | 700 | Card title |
| titleS | 16 / 24 | 600 | Section heading |
| bodyL | 15 / 22 | 500 | List row, text input |
| bodyM | 14 / 20 | 400 | Description |
| bodyS | 13 / 20 | 400 | Hint, helper text |
| caption | 12 / 16 | 400 | Small hint, navigation label |
| overline | 11 / 14 | 600 | Badge, tag |
| buttonL | 16 / 24 | 700 | Main button |
| buttonS | 14 / 20 | 700 | Small button, chip |

Use bundled `sora_regular`, `sora_medium`, `sora_semibold`, and `sora_bold`
for their respective weights, or resolve the corresponding weight through the
`sora` font family. Text must wrap without clipping at increased font scale.

## Geometry

| Scale | Tokens and values (dp) |
|---|---|
| Spacing | xs 4, sm 8, md 12, lg 16, xl 20, xxl 24, xxxl 32, huge 40, max 48 |
| Radius | xs 8 (tags), sm 12 (icon squares), md 16 (cards/buttons), lg 20 (large cards), xl 24 (big surfaces) |
| Border | 1 default, 2 selected outline |
| Shadow | Cards use 0 dp elevation; overlays may use elevation when they need separation |
| Icon | xs 12 small, sm 16 standard, md 20 large, lg 24 extra large |

Android spacing and radius names are `spacing_<scale>` and `radius_<scale>`.
The existing 28/32 dp radii are compatibility extensions, not part of this board.
Set `elevation_card` to 0 dp so cards remain flat. Existing `card_shadow_gutter`
values may remain as layout spacing at scroll boundaries. Icon sizes describe
artwork, not touch areas.

## Reusable component recipes

| Component | Recipe and states |
|---|---|
| App bar | Dark background; back affordance at start, Sora screen title, compact circular premium/settings actions at end. Respect status bar inset. |
| Primary button | Violet-to-pink gradient, md radius, white icon and buttonL label. Disabled: surfaceDisabled and textDisabled, with action disabled. |
| Text button | primarySoft/primaryLight label and optional directional icon; no filled background. |
| Card | surface background, md radius, and no stroke or elevation; titleM heading. Large containers may use surfaceSunken with lg/xl radius. |
| Lock status card | Leading lock illustration, title, trailing toggle; inner status/example strip with divider. Status requires text as well as color. |
| Icon tile | Rounded outlined tile; colored circular icon, centered short title, secondary description. Use brand violet for camera and PIN. |
| List row | Rounded surface with border; leading icon tile, bodyL label, secondary caption, trailing chevron or control. |
| Search/input | field background, outline stroke, md radius, leading search icon; placeholder uses textPlaceholder. Error uses error outline and errorSoft helper text. |
| Switch | Off: `switch_track_off` (#D6D6D6) track and white knob. On: violet track and white knob. Keep the knob position synchronized with state. |
| AI Voice Notes hint | Keep each helper hint to one short sentence or phrase. Leave detailed instructions to visible controls and actions. |
| Chip/tag | Compact rounded pill; violet for “New”, gold with dark text for “Pro”; icon optional. |
| Bottom navigation | Light lavender bar flush to the screen sides and bottom; selected item uses a violet icon and bold label without an item background. Other items use ink icons/labels. Keep caption labels and consistent icon sizes. |
| Waveform/progress | accentCyan signal bars on a dark background. Provide a text/state equivalent for recording or loading. |
| Native ad loading | Keep the skeleton at the selected native-ad layout's exact outer and media bounds. Use `radius_xs` (8 dp) for ad container, media, icon, badge, CTA, and skeleton corners. Mirror the icon, badge, headline, description lines, and CTA geometry; animate blocks from `surfaceDisabled` to `surface`. Language and Onboarding native-ad CTAs use `primary_light` fill with `primary_text` labels. Hide the slot on load failure or when ads are disabled. Home and Language native ads use the same media layout. |
| Divider | border color, 1 dp; align with the content it separates. |
| Radio | Unselected radioRing outline; selected primarySelected ring and filled center. |
| Permission dialog | Elevated rounded dark surface, short title and secondary explanation; subdued Cancel and gradient Allow; scrim behind. |
| Empty state | Centered violet illustration, concise primary title, secondary recovery hint or action. |

Exact heights, illustration sizes, and padding for these components are not
dimensioned in the board. **Implementation guidance:** default to 16 dp screen
gutters/card padding, 8–12 dp internal gaps, and 24 dp section gaps, using shared
tokens; adjust to the actual content instead of treating these defaults as measured
reference values. Interactive targets should be at least 48 × 48 dp. Account for
system bars, keyboard, localization, and font scaling. Do not rely on color alone
for status, or claim contrast compliance without checking the actual pairing.

### Credential setup

PIN and pattern enrollment use the shared screen background, a start-aligned title and
back action, and a primary_light instruction panel. Center the entry or
confirmation prompt below the panel. PIN entry uses a 4/6-digit segmented
selector, 14 dp masked progress dots, 72 dp circular keypad targets, Delete,
and Clear. Use the brand gradient for PIN icons and filled progress dots. Keep
empty dots visually distinct. Hide the selector during confirmation. Pattern enrollment uses a
square grid up to 304 dp wide, thin rings, violet centers, and an outlined
Start over action during confirmation. Present validation feedback in the
prompt using error text and the semantic error color.

### Time Lock

Use the lavender analog dial for setup, confirmation, and unlock. Give the
hour and minute hands distinct colors. Show the selected time digitally and
provide keypad entry as an accessible alternative to dragging the hands.

### Intruder Selfie

Use the shared backdrop for setup, photo history, photo details, and settings.
Use the brand gradient for primary Intruder Selfie actions and keep photo previews
in their original colors. Settings separates the attempt-limit card from the alert card. The attempt menu opens below the dropdown icon, and the voice and sound option sheets provide individual previews and a Save action.

### Themes

Use the brand gradient on Themes icons and an emphasized violet gradient for
the selected category. Resting categories use a light gradient with dark text.
Show shimmer in wallpaper cells while fetching the list, the next page, or an
individual thumbnail. Use the same cell size and corner radius for loading and content.

### In-app camera

The live preview fills the display. Use scrim-backed controls along the top
and bottom, white icons and text, and a primary violet Photo/Video selection.
Place Close and Flash at the top and Switch camera beside the shutter.
Use a violet shutter outline at rest, the error color while recording, and
a text status for recording and microphone availability. Respect safe
insets and keep control targets at least 48 dp.

### Lock screen over wallpaper

The lock activity, overlay, unlock preview, and wallpaper and quote previews
use the shared `view_lock_screen` layout. Center the
clock and date on a compact scrim panel. Stack the greeting, quote and
Voice Note card above three 52 dp credential shortcuts. Place the separate
58 dp violet microphone and its instruction below that row. Use white text and
icons over the lock wallpaper scrim. Keep the selected wallpaper edge to edge.
Respect system insets and allow the controls to scroll on short screens or at
larger font sizes.

### Success screens

Use `view_success_screen` for completion UI. The animated PIN checkmark sits
on a soft lavender halo above a 20sp title, optional description, and a violet
action. Keep the success card flat with no elevation or shadow.
Use `view_success_page` when the success screen fills its own viewport.

## Android reuse example

### Language picker extension

The language picker uses white 48 dp minimum rows with 16 dp corners, 2 dp
elevation, 16 dp horizontal padding, 8 dp vertical padding, and 8 dp row gaps.
Use 28 dp circular flags and an 18 dp trailing check for the selected row.
Regional choices are indented 32 dp. The flat app language screen uses leading
circular flags, with a globe for System default. Keep every row white; the check
and accessible selected state identify the current choice.

Rows grow for wrapped labels/font scaling. Group rows toggle expansion; leaf
rows select a locale. Apply the selected locale when Continue is pressed. Flags
retain national colors and are decorative; language names label each row.
Leave all languages unselected when no language preference exists; continuing
without a choice uses the device language. Show the animated primary-colored hand
beside English until the user chooses a language; size the hint at 36 × 33 dp.
The security-question picker reuses the full-screen language-sheet shell with its
close/title header, search field, rounded option rows, and bottom action.

### Onboarding extension

The first voice page uses a native, responsive lock-screen phone illustration
with a live clock/date, glowing lock glyph, sample phrase bubble, and microphone
orb. The phrase waveform, microphone pulse rings, and gentle phone float animate while this page
is selected and the fragment is resumed; stop them when the page is hidden or
the fragment is paused. Use `primary` and `primary_dark` for the active accents.
The artwork is decorative to accessibility; title and description remain native,
localized text below it. Other onboarding pages keep their existing hero artwork
and feature badges. Use headline/Sora bold for centered headings and
bodyL/Sora regular/textSecondary for descriptions. The onboarding title and
description use the compact 18/24 sp and 10/14 sp sizes with 8 dp horizontal
gutters. Keep a bottom navigation row: three 8 dp dots at start (active dot 20 dp
wide in primaryLight), and a primaryLight outlined pill Next button at end,
minimum 48 dp touch height. Swipe and Next advance pages; Next on page three
finishes onboarding through the existing navigation flow. The outlined action
and pill shape match the approved onboarding reference.

The first page's phone has a 196 dp maximum width and a 1:1.78 width-to-height
ratio. ConstraintLayout ratio sizing lets it shrink on short screens and when an
ad slot reduces the available hero area. Keep the phrase bubble and microphone
orb inside the 360–412 dp viewport and leave a clear gap between the artwork and
the title. Home uses its own voice control and six feature
shortcuts. The onboarding illustration is separate from the interactive Home controls.

Onboarding native ads with media use a 130 dp square media area next to a compact
column for the advertiser icon, Ad badge, title, description, and CTA. Descriptions
use up to two lines. The ad slot wraps its content and the CTA keeps a 48 dp touch target.
The loading skeleton uses the same 130 dp media size and column geometry.

### Home, settings, and notification extension

Home uses the supplied lavender-pink reference and the full-bleed app_bg artwork.
The scroll viewport respects Android status, navigation and cutout insets. The header
uses a waveform wordmark and translucent premium and settings buttons. The centered
voice hero scales to 39.9%, 33.4%, and 27.5% of the page width for its halo, inner ring, and orb. At the 360 dp reference width, those measure 144, 120, and 99 dp. Three staggered violet-to-pink circular ripples expand and fade behind the stationary microphone while Home is resumed. The side wave artwork stays still.
The microphone orb opens enrollment and toggles a configured voice lock. The headline and state chip sit above two rows of three
shortcuts. Each shortcut has a 65 dp glass circle, a 1 dp white outline and a centered
wrapping label. A glass Themes banner pairs three wallpaper previews with the title,
subtitle and arrow. Match the artwork and spacing against the 719 × 1600 reference at a 360 dp baseline. The status chip uses an 18 dp shield in a 36 dp minimum-height pill. Home omits the legacy bottom tab bar and ad placements to match
this composition.

The shared palette is defined in colors.xml, and Home typography and glass treatments are defined in home_reference.xml. The brand
gradient runs from #5945F4 through #982DF2 to #F32DC2. Ink is #100D2D, secondary ink
is #454064, shortcut violet is #7130F4, and the fingerprint accent is #FF4B86.
Use Sora bold at 22 sp for the wordmark, 27 sp for the hero headline, 14 sp for shortcuts, and 18 sp for the banner title. Use Sora semibold
at 14 sp for the state chip and Sora regular at 14 sp for the banner subtitle.


Settings uses a 138 dp minimum premium banner with existing theme previews at the
left and native title/description/Upgrade action at the right. Group General
settings and Other in rounded surface containers; each row is at least 68 dp with
a leading icon on a primaryLight tile, bodyL title, bodyS secondary description, and chevron.
Use the brand gradient on Settings row icons, chevrons, and the back arrow.
Keep Rate Us inside the Other group as the fourth row. Content scrolls as needed.

The home notification explanation is a bottom sheet: surfaceElevated, top radius
24 dp, centered overlapping 104 dp badge with a brand-gradient bell and error-colored dot,
titleXL heading, bodyL explanation, Later and Allow pills with 48 dp minimum touch
height, and 62% dimming behind. Show once on home on Android 13+ when permission
is missing and the explanation has not been answered. Later/cancellation records
the explanation as seen; Allow records it and opens Android's permission prompt.
The app cannot restyle the operating system permission prompt itself.

```xml
<TextView
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    style="@style/Text.VoiceLock.titleM"
    android:fontFamily="@font/sora_bold"
    android:textColor="@color/textPrimary"
    android:layout_marginBottom="@dimen/spacing_sm" />
```

Reuse shared drawable and widget styles for shapes and states; avoid copying
complete component markup into each screen when a reusable layout/view suffices.

## Implementation status and future changes

The current color and size resources already contain most board tokens. The Sora
family bundles all four required weights. This definition does not imply every
existing screen conforms to the board.

Known gaps found while defining the system:

- `typography.xml` defines size and line height but not explicit font weights;
  consumers must currently select the correct font/weight themselves.
- `values-night/themes.xml` supplies a separate base theme with fewer semantic
  mappings than `values/themes.xml`; its navigation bar uses the screen background.
- Border widths, shadow levels, and icon sizes are specified here but are not yet
  a complete shared dimension set in `dimens.xml`.
- Existing extra colors/radii and literal values need screen-by-screen review
  before migration; do not assume they are approved system tokens.

For any new or updated UI, check palette, type role/weight, spacing, radius,
component states, 360/390/412 dp layouts, and font scaling. Changes to a shared
token require reviewing its consumers and updating this specification. Keep this
document and the reference board available as the project’s reusable design source.


## Typography implementation note

The app theme sets only `android:fontFamily` (Sora family). Do not add the AppCompat
`fontFamily` theme attribute: AppCompat gives it priority over a view's
`android:fontFamily`, which silently forces every `sora_semibold`/`sora_bold` back to
regular weight.

Voice setup uses separate recording and voice-key review states. Final speech results open review automatically. Keep the shared native ad above the current step, without a step-indicator row. Use the brand gradient on the recording microphone orb, language picker icons, live waveform, and recording timer ring. The waveform sits on a primary_light disc while recording. Review uses a bordered voice-key card, a gradient Continue action, and a tinted Record Again action.

App-rendered native ad CTAs use solid fills. The shared fallback uses primary, and configured placements can supply a solid color and its paired text color.
