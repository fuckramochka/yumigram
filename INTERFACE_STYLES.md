# Interface styles (Yumigram)

This file records the current implementation status. The complete scope, milestones and release
criteria are in [INTERFACE_VARIANTS_PLAN.md](INTERFACE_VARIANTS_PLAN.md). Interface work is in
progress; the project-wide redesign is not complete yet.

New or revised Yumior components follow the [Yumior design standard](YUMIOR_DESIGN.md).

The selected interface and Telegram color theme are independent. New variant components read
semantic roles from the active Telegram theme and, where supplied, a chat-local
`Theme.ResourcesProvider`. A variant must not replace the user's `.attheme`, accent or wallpaper.

## Variant contracts

| Key | Navigation | Chat list | Profile | Message grouping |
|---|---|---|---|---|
| `yumi` | Spaces and Yumi dock | Spaces | Yumi identity | Modular |
| `standard_telegram` | Existing Telegram | Existing Telegram rows | Existing Telegram | Existing Telegram |
| `md3_pixel` | Labeled bar | Structured rows | Identity card | Grouped |
| `liquid_glass_ios` | Floating bar | Floating surface | Collapsing media | Continuous |

These are structural directions, not a claim that all corresponding screens are implemented.

## Current code

- The style picker now labels MD3 Pixel, Liquid Glass and Yumi as "In development" on each visual
  preview card, and explains that some screens still use Telegram's standard layout. Standard
  Telegram is not marked as a work in progress. This makes the current release scope clear while
  the remaining screen coverage is completed.

- `InterfaceStyle` retains the four persisted keys.
- `StyleSpec` combines shape, material, type, motion, layout, spacing, chat-list, composer, player,
  profile and settings metrics plus a navigation iconography contract for icon and label placement
  and selected-state emphasis.
- Variant TextViews and custom-painted navigation, folder, app-bar and profile labels now use
  Android's system font scaling. Standard keeps Telegram's existing dp-based metrics, and chat message text
  continues to follow Telegram's per-chat font-size setting. Neither changes the selected color
  theme.
- `ProfileMetrics` now owns each style's expanded/collapsed header spacing, media cover height,
  title scale, header offset and action-row height; user-selected profile-header modes override
  these dimensions through the same contract instead of scattering fixed dp values across screens.
- Self-profile story actions now use the selected style's button radius, aligned with their outer
  action surface; Standard retains Telegram's 19 dp button corners.
- Non-user profile sections now carry a subtle Yumi accent wash or Liquid Glass translucency
  from the active Telegram theme; MD3 remains a crisp theme-backed surface and Standard is unchanged.
- `InterfaceLayout` describes the structural choices above.
- `ThemeRoles` resolves semantic colors through Telegram's current theme provider.
- `StyleComponentFactory` builds card, module and message surfaces from theme roles plus the active
  shape contract; preview cards request a target variant without swapping the live UI.
- Message bubbles now use a more visible per-variant contour: a crisp text-tone stroke for MD3,
  a restrained glass edge, and a theme-accent edge for Yumi. Standard continues to use Telegram's
  original drawable without the Yumigram contour.
- Reaction chips and saved-tag pills now use matching per-variant theme contours and retain their
  separate size and radius metrics; Standard keeps the original unoutlined controls.
- Photo and video album tiles use their own per-variant inner-corner radius, while outer album
  corners continue to follow the selected message shape. Standard retains Telegram's 4 dp seam.
- Shared action-menu rows follow the active variant's hit-height, inset, corner and type metrics;
  Standard keeps Telegram's existing menu rows.
- Shared popup menus now use style-specific outer silhouettes with theme-live backgrounds: MD3 is
  compact and structured, Glass is broad and soft, and Yumi uses a rounded module. Standard keeps
  Telegram's original NinePatch popup surface and padding. Popup row cascades and exit transitions
  use the same style/system reduced-motion policy as the rest of the client.
- Shared alert dialogs follow each variant's row height, inset, text scale and button silhouette,
  including positive, negative and neutral actions; Standard retains Telegram's existing 48 dp rows,
  23 dp inset, 20 dp button radius and dp-based typography.
- The country picker uses structured MD3 rows, floating Glass cards and Yumi modules; its country
  selection, search and phone-code behavior remain Telegram-owned. Standard keeps Telegram's rows.
- Client-owned action-menu geometry is held in `MenuMetrics`, so popup and row radii, row hit-height
  and horizontal inset stay part of each variant contract instead of being selected inline in the view.
- The shared screen app bar reads title scale, subtitle scale and title vertical inset from
  `AppBarMetrics`; this reaches conversation, profile, settings and list pages through their common
  ActionBar. Standard retains its existing typography and padding.
- The photo viewer's title, subtitle and counter use the active app-bar typography and motion
  profile; Liquid Glass can also use its frosted back control when its effects are allowed, while
  Standard keeps Telegram's sizing and control treatment.
- Media-viewer control panels now switch without custom motion when Android or the active profile
  requests reduced motion; image zoom/recenter and the selected-media tray use the same motion policy.
- The photo counter chip now uses a crisp compact MD3 shape, a wide Glass capsule and a Yumi module
  shape with style-specific padding; Standard preserves Telegram's original count-chip geometry.
- The photo position counter exposes its localized current/total count to screen readers only while
  visible, and announces position changes through a polite live region.
- The selected-photo filmstrip counter exposes a button role and localized selection count, with a
  48 dp touch target in MD3/Yumi and 52 dp in Glass; Standard keeps Telegram's 40 dp control.
- The Live Captions settings gear in the video menu uses matching 48/52 dp targets and ripple while
  its divider and caption labels preserve clear spacing; Standard retains the 40 dp gear.
- The video editor's mute control announces its current sound state to accessibility services and
  uses a 48 dp target in MD3/Yumi, 52 dp in Glass, and Telegram's original 40 dp in Standard.
- Client-owned bottom sheets use each variant's sheet radius and theme-derived background;
  Standard retains Telegram's original shadow drawable and geometry.
- `ChatListMetrics` drives dialog/forum row heights and avatar size through `DialogCell`; larger
  interface or system text scales expand row height while retaining avatar size. Yumi
  rows render on theme-backed modular surfaces; Liquid Glass rows use individually inset floating
  surfaces; MD3 keeps structured flat rows. Standard retains Telegram's original unboxed rows.
- Contact rows now use style-specific vertical rhythm and the selected variant's text scale, while
  preserving Telegram's existing call actions, selection controls, and Standard measurements.
- Call-history rows now use the same distinct MD3, floating Glass and Yumi module surfaces, with
  density- and text-aware heights; Standard retains its original row height, typography and selection
  placement. Call avatars, callback controls and Telegram's call actions remain unchanged.
- Group voice-chat rows use the same variant surfaces and height rhythm, scale the join control to
  the active style, and preserve Telegram's join action and channel metadata. Standard keeps its
  original button size, offset and row treatment.
- Unread counters and forum bubbles use per-variant corner radii from `ChatListMetrics`; Standard
  retains Telegram's original 11.5 dp and 10.33 dp radii.
- The existing folder selector now takes per-variant item spacing, label size and selected-space
  geometry from `FilterTabsMetrics`. Yumi treats these Telegram folders as spaces in its visual
  language and allows account-scoped display names, optional emoji marks and a custom tab order
  keyed by Telegram's stable filter ID; chat
  membership, unread counts, folder editing and swipe navigation keep Telegram's existing filter
  model and actions. Yumi can hide individual spaces from its selector per account; the underlying
  Telegram folder remains intact, and hiding the selected space returns to All Chats. Standard
  retains the previous selector metrics, names and visibility. Yumi's long-press folder menu
  mirrors the same custom names, icons, visibility and ordering.
- `FragmentSearchField` follows each variant's input radius and text scale. Blur is available only
  to Liquid Glass when its profile and Telegram's effect settings allow it; MD3 and Yumi use
  theme-backed solid surfaces, and Standard retains its existing search field. Search icon,
  filter-width and close-button transitions follow the variant's motion profile.
- The selected-message indicator, grouped bubble corners and quote preview read the active
  variant's bubble-near radius while preserving Telegram's current theme colors.
- Connected message corners use each variant's near radius: MD3 has structured joins, Glass keeps
  a tighter continuous seam, and Yumi keeps a distinct but compact modular join. Profile message
  shape overrides still control these radii; Standard continues to use Telegram's saved radius.
- Reaction and saved-tag chips use per-style height, corner radius and line spacing. MD3 has compact
  structured corners, Glass uses taller capsule chips and Yumi keeps a compact rounded-module shape;
  reaction colors still resolve from the active Telegram theme. Standard retains the original 26 dp
  chip height, 4 dp gap and pill radius.
- Message reply, forward and comment context rows use each variant's own row size, inter-row rhythm,
  icon spacing and avatar silhouette; compact-layout media cards also use a variant-specific image
  radius. This keeps metadata and media attached to each style's visual language while content and
  click targets still use Telegram's existing message implementation; Standard retains the existing
  16 dp context row, spacing and 12 dp compact-media radius.
- `ComposerMetrics` drives the chat input's minimum height and vertical inset through
  `ChatActivityEnterView`; the input island uses each variant's input shape. Send, draft and
  recording actions still use Telegram's existing implementation. The text field follows the
  active variant's type scale while Standard retains Telegram's original size.
- `ChatActivity` and `ChatAttachAlert` choose flat or glass backed surfaces from the active
  variant and the user's LiteMode / chat blur preferences. The attachment action grid adopts the
  active variant's control shape.
- `ChatAvatarContainer` uses variant typography and avatar geometry for the conversation header,
  while Standard keeps Telegram's exact title sizing and avatar radius.
- Shared preference rows and section headings use `SettingsMetrics` plus the variant type scale;
  section header height and divider inset also follow the style. Standard retains the existing
  50/64 dp row heights, 40 dp section heading and 20 dp divider inset.
- Shared empty/loading states use per-style illustration size, text scale and whitespace from
  `SpacingTokens`, while their labels and progress colors continue to resolve from Telegram's theme.
  Their visibility transitions also honor the per-style reduced-motion preference.
- `PlayerMetrics` gives the persistent audio panel variant-specific panel height, cover size and
  inset, cover silhouette and speed-slider shape; its colors still come from the active Telegram
  theme.
- `MainTabsActivity` applies variant-specific dock insets and shape. Standard keeps its original
  tab-bar material behavior. Navigation labels follow the variant's type scale.
- Non-standard dock tabs expose the localized destination, selected state and visible badge count
  as one screen-reader control; Standard retains its original accessibility tree.
- Navigation icon size, vertical rhythm and selected icon emphasis are variant metrics. MD3 uses a
  tighter icon-and-label stack, Glass keeps a centered floating rhythm, and Yumi gives the dock a
  slightly stronger selected icon. Standard keeps its original 44 dp icon and offsets.
- `ProfileActivity` selects the redesigned profile composition for personal, group and channel
  profiles in non-standard variants and varies header spacing, action-row height and card radius by
  the profile contract. Topics and Standard retain their existing path.
- Profile cover action buttons, music controls and gift treatments use glass only when the active
  variant's effect policy allows it; MD3 and Yumi use their solid/high-contrast fallbacks, while
  Standard preserves its existing treatment.
- Profile shared-media headers, tab strip, action mode, search-tag surfaces and fast-scroll affordances
  use Liquid Glass materials only when that style's effect policy allows them; MD3 and Yumi use
  theme-backed solid surfaces, while Standard retains the existing glass treatment.
- `ProfileActivity2` also reads the profile-header and card-shape contracts when directly used.
- Profile section cards use theme-derived outlines with variant-specific emphasis; Yumi keeps its
  low-contrast pattern while MD3 and Liquid Glass use a quieter, unpatterned profile backdrop.
- `UiVariantProfile` stores versioned per-variant list density, interface text scale, avatar and
  message shape, reduced-motion preference, Glass-effects preference and profile-header layout.
  Schema 3 reads schema-1 and schema-2 profiles and defaults the new text-scale field; the interface
  settings screen exposes compact, default and large text scale; changing these controls reapplies
  the active UI while preserving all Telegram theme settings.
- The Android system animation scale is honored in every variant, including Standard; pre-26 devices
  use the system animator-duration setting. The per-variant reduced-motion preference remains
  independent and is available only for non-Standard styles.
- Reduced motion shortens the main navigation, chat-header width changes, profile search, media-header, profile page, avatar
  progress and tab reorder transitions, chat action mode, sheet presentation, story visibility,
  chat-space/folder selection, unread-banner and
  edit-state animations, tab counters, composer transitions and style-switch feedback. Other
  chat-list unread/reaction counters and search-filter insertion/removal also use the reduced
  duration. Glass navigation indicators also stop their extra stretch effect when reduced motion
  is enabled; Yumi AI replaces its pulsing avatar and spinner with a static working state. Other
  Yumi AI drawer and interface-preview tab transitions also become immediate. Other Telegram
  screen transitions still need accessibility integration.
- Android `dp()` helpers perform density conversion only. Variant dimensions belong to their
  components; there is no application-wide style scale.
- Variant message radii are resolved by their renderers. Switching styles no longer writes the
  user's saved Telegram bubble radius or LiteMode flags; Standard continues to read those values.
- Standard ignores variant density, avatar-shape and reduced-motion overrides. Its new
  customization controls are hidden while it is selected.
- Glass material never force-enables LiteMode effects. The visual layer must respect user settings
  and device capability.
- `BaseFragmentSimpleGlass` selects its render-node, frosted or static theme-color source through
  the same effect policy. MD3 and Yumi use static theme-backed materials; Standard retains its
  existing factory path.
- Reply and quote previews now use each style's own accent-rail width and leading corner geometry:
  MD3 is crisp, Glass is broad and soft, Yumi is modular, and Standard keeps Telegram's original
  3dp rail and radius calculation. Theme-derived peer colors and reply hit targets are unchanged.
- Media timestamp surfaces follow the same visual language: MD3 uses tighter corners, Glass uses
  a soft capsule, and Yumi uses a medium rounded card; Standard retains Telegram's radius exactly.
- Video duration and media-info overlays use the same MD3, Glass and Yumi corner ranges as their
  timestamp chips, while Standard retains the original bubble-derived radius.
- Link-preview photo counts and video duration chips share the same overlay-radius contract, so
  metadata keeps a consistent silhouette across normal media and link cards.
- Media fills and gradient covers inside link previews use the active compact-media radius; Standard
  keeps Telegram's original 4 dp link-image corners.
- Media thumbnails and duration chips embedded in poll explanations follow the same compact-media
  and overlay contracts; Standard retains its original 6 dp thumbnail and capsule label.
- Link attachment tiles used while creating polls use distinct compact MD3, Glass and Yumi corners;
  Standard keeps the existing 7 dp preview tile.
- Poll result bars have a crisp short MD3 profile, a taller soft Glass track and a rounded Yumi
  module; vote submission and result calculations stay Telegram-owned. Standard keeps its 5 dp bar.
- Poll answer and task-completion ripple surfaces use structured MD3 corners, broad Glass corners and
  rounded Yumi corners. Standard keeps its original square ripple bounds.
- Link-preview instant-view actions use each style's button silhouette across both the fill, ripple
  and loading state; Standard retains its original 6 dp control radius.
- Voice-message waveforms use distinct bar spacing and thickness for MD3, Glass and Yumi; seeking,
  waveform data and theme-derived progress colors remain shared, and Standard keeps Telegram's 3/2 dp bars.
- Audio progress sliders use style-specific track thickness and idle/pressed thumb radii while keeping
  Telegram's original 24 dp touch target, playback state and seek behavior. Standard keeps its 2/6/8 dp geometry.
- The interface settings page contains live side-by-side miniatures using the active Telegram theme;
  each miniature shows a conversation list, profile identity, message bubble, compact player and navigation sample,
  with the selected variant's typography and geometry; each variant's saved density, text-scale,
  avatar, profile-header and message-shape overrides appear in its miniature. Choosing a miniature only stages the preview;
  the separate Apply action changes the active variant. Per-variant message shape can be set to default, compact or
  rounded. Profile headers support each style's default, compact identity, identity card and large
  media cover; both profile implementations consume the setting and the miniature previews it.
  A profile can be reset independently, exported as JSON, and imported only when its
  schema and variant match; import never carries theme, account or chat data. Local named presets
  can be saved, applied, renamed, duplicated by saving under another name, deleted and shared as a profile.
- The main Settings tab now opens the Yumigram settings hub in MD3 Pixel, Liquid Glass and Yumi;
  Standard continues to open Telegram's original Settings page. The hub owns its search/action bar,
  reserves space for the home navigation, refreshes its dashboard when reselected, and scrolls to
  the top on a repeated tab press. Its music card now uses the active track's album art when available.
- The settings dashboard arranges its live modules by style: MD3 places quick access before playback,
  Glass leads with playback, and Yumi leads with release status. Dashboard cards also use each
  variant's card radius, section spacing and profile text scale. The same state and actions are retained.
- Yumi's home mini-player now shows album art and playback progress, supports touch seeking and
  exposes the current time range to screen readers. It still uses Telegram's shared MediaController
  and full player rather than a separate audio engine.
- In the expanded player, the clickable artist filter uses a padded, theme-aware chip sized for each
  style's card geometry. Standard retains its original text padding and selector radius.
- The player's track queue now follows style-specific row rhythm and cover sizes: MD3 and Yumi use
  structured 62 dp rows, Glass uses roomier 68 dp rows, and Standard retains Telegram's 56 dp rows.
  Queue action buttons also meet the larger MD3 and Glass touch targets while text avoids the wider
  controls in both left-to-right and right-to-left layouts; their ripple follows the new target size.
- The currently playing queue item has a theme-accented active surface in MD3, Glass and Yumi; MD3
  uses an outline, Yumi adds a leading marker, and Standard keeps the original unselected row.
  Queue accessibility also reports the active track as selected and remains readable before text
  layouts finish measuring.

The interface settings now include an interactive five-screen sample studio for chats, conversation,
profile, settings and the player. It uses isolated demonstration data and theme-bound style surfaces;
its screen transitions follow the target style's motion profile, including reduced motion. It does not
yet host the production screen views themselves. Message grouping still shares Telegram's renderer;
variant-specific bubble contours, album tile corners, reaction chips, reply/quote previews, timestamp
surfaces and several touch dimensions are integrated. A message-type-by-message-type pass over media,
metadata and hit targets remains incomplete. Menus, media presentation, broader navigation and deeper
profile personalization also remain incomplete. A one-time compatibility migration restores legacy
snapshot values only when the old style manager's forced defaults are still present. The remaining
work follows the implementation plan.

## Verification status

`StyleTokensTest` was updated for distinct Yumi and Standard contracts. No local build or tests have
been run for the current changes.
