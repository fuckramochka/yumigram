# Interface styles (Yumigram)

This file describes the current token-based implementation. The proposed move to complete,
independent interfaces is documented in [the interface variants implementation plan](INTERFACE_VARIANTS_PLAN.md).
That plan is not implemented functionality.

Yumigram supports four switchable interface styles. **A style never changes colors, accents or
the color theme.** It only changes shapes, sizes, spacing/positions, materials, typography and
motion. The user's `.attheme`, accent, day/night mode and wallpaper stay exactly as chosen.

Where to switch: **Yumigram Settings → Interface & Spotify Player → Interface Style**.

## Styles

| Style | Geometry | Material / type / motion |
|---|---|---|
| `yumi` (default) | current fork values (bubble radius 17, circle avatars, section padding 12 / radius 16, dp scale 1.0) | unchanged |
| `standard_telegram` | Telegram defaults, same as `yumi` | unchanged |
| `md3_pixel` | bubble radius 20, squircle avatars (0.5), section padding 14, md3 shape scale, dp scale **1.04** | no glass, bundled Roboto, emphasized motion |
| `liquid_glass_ios` | bubble radius 22, circle avatars, section padding 16 / radius 24, capsule controls, dp scale **1.05** | Telegram `GlassEngine` + blur, system font, springy motion |

`yumi` and `standard_telegram` are deliberately no-ops: existing users see exactly the same
interface as before, while the styles become switchable.

## How geometry is applied

- `org.telegram.messenger.yumigram.style.InterfaceStyle` — four enum values persisted in
  `YumiConfig` (`yumigram_config` → `yumi_ui_style`, default `yumi`).
- `StyleSpec` bundles `ShapeTokens`, `MaterialTokens`, `TypeTokens`, `MotionTokens`.
- `UiStyleManager.setStyle(...)` persists the choice, mirrors geometry into Telegram's own
  settings, applies material flags and rebuilds fragment views so new sizes/positions take effect.
  `restore()` is called from `ApplicationLoader` at startup.
- **`ShapeTokens.sizeScale`** is mirrored into `AndroidUtilities.dpScale`, which multiplies
  `AndroidUtilities.dp()`, `dpr()`, `dp2()` and `dpf2()`. Since these helpers produce virtually
  every padding, icon size, cell height and offset, the whole layout becomes slightly more
  compact or spacious depending on the style — without touching a single color key.
- `SharedConfig.bubbleRadius` is mirrored from `ShapeTokens.bubbleRadius`; all existing bubble
  renderers (`MessageDrawable`, `RichMessageLayout`, …) already read it.
- `RecyclerListView.setSections()` uses the section padding/radius tokens; `DialogCell` and
  `com.exteragram.messenger.getAvatarCorners()` use `avatarCornerFraction` (1 = circle).
- `MaterialTokens` toggles `LiteMode.FLAG_LIQUID_GLASS` and `FLAG_CHAT_BLUR`, feeding Telegram's
  existing `GlassEngine` / `BaseFragmentSimpleGlass` / `blur3` pipeline. No color keys are
  overridden; power-saver and low-end devices degrade automatically through LiteMode.
- `AndroidUtilities.regular()` / `bold()` use the style typeface; the cached medium typeface is
  invalidated when the style changes. User font size and `useSystemBoldFont` are preserved.
- `MotionTokens` currently drive the style-change feedback animation in
  `YumiInterfaceSettingsActivity` and are available to other clients via `UiStyleManager.motion()`.

## Reversibility

Before the first non-standard style, `UiStyleManager` snapshots the user's bubble radius and
glass/blur LiteMode flags into `YumiConfig` (`yumi_ui_style_snapshot`). Switching back to `Yumi`
or `Standard Telegram` restores them.

## Localization

`YumiStyleTitle`, `YumiStyleMd3Pixel`, `YumiStyleLiquidGlass`, `YumiStyleYumi`,
`YumiStyleStandard`, `YumiStyleInfo` exist in `res/values`, `values-uk` and `values-ru`.

## Tests

`TMessagesProj/src/test/java/org/telegram/messenger/yumigram/style/StyleTokensTest.java` verifies
style-key round-trips, no-op guarantees, geometry/size tokens and motion scaling without an
Android runtime.

## Explicitly out of scope

No color palettes, no Material You wallpaper colors, no `.attheme` rewriting, no accent changes —
those belong to Telegram's own theme settings and remain independent of interface style.
