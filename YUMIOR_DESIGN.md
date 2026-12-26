# Yumior design standard

Owner-approved design requirements (2026-12-26). These apply to new and revised
Yumior-owned settings and components. The aim is a distinctive, restrained,
native-feeling interface, not a generic AI-generated dashboard. Retain the
user's chosen Telegram appearance and the real behavior/data behind controls.

## Twenty rules

| # | Rule | Implementation and review criterion |
|---|---|---|
| 1 | No ornamental colored left borders | Do not add colored stripes to decorate cards, sections or rows. Use spacing, type and surface hierarchy. |
| 2 | Remove extra copy | Every visible label should help the user find a setting, understand a state, or perform an action. Remove repeated explanations and duplicate destinations. |
| 3 | Never stack modals | Only one interaction sheet/dialog should be active at a time. Dismiss/complete the first before presenting the next. |
| 4 | Use plain language | Short, specific, localized labels rather than marketing phrases or invented terminology. Keep real warnings and accessibility descriptions. |
| 5 | Critique, then simplify again | Review the actual screen at normal phone size; remove unnecessary ornament, repeated labels and redundant controls before calling it finished. |
| 6 | Badges are exceptional | Use badges for meaningful exceptional states, not to label every row. Do not remove genuine user/account badges or real selected/check semantics. |
| 7 | No unintended layout shift | Reserve stable space for asynchronous values; avoid clipped headers or rows jumping as data arrives. Intentional user-driven navigation and transforms are allowed. |
| 8 | Whole-row interaction | Settings navigation/action rows have one coherent accessible hit target, not a tiny icon-only hotspot. Preserve independent switch/secondary actions when their semantics differ. |
| 9 | Learn from real applications | Inspect actual native screens, scrolling, touch feedback and controls; use principles, do not copy another product's identity or proprietary assets. |
| 10 | One loading skeleton | Reuse a coherent existing loading pattern; never fabricate content or build unrelated placeholders for each page. |
| 11 | No decorative glows or gradients | Prefer solid theme-resolved surfaces. Preserve real user-selected appearance/artwork; do not confuse Android's solid-color GradientDrawable implementation with an actual gradient. |
| 12 | Emojis are not UI icons | Use coherent vector assets or existing semantic icons. Emoji in user content and actual data are unaffected. |
| 13 | No fabricated live indicators | An activity dot, spinner or animation must reflect a real state. Do not imply connectivity, playback or progress that is not occurring. |
| 14 | No redundant eyebrow text | Do not stack small categorical taglines above a title; real section headings remain where they help navigation. |
| 15 | Make scrolling native and reliable | Scrollbars and scroll affordances respect clipping, insets, theme, accessibility and actual content length. No decorative duplicate scrollbars. |
| 16 | Name actions directly | Button text explains what a tap does; use the existing action or setting name, not an ambiguous slogan. |
| 17 | Fewer type sizes | Reuse semantic typography tokens for title, body and supporting text rather than creating a size for every component. Honor system font scaling. |
| 18 | Avoid ornamental glyphs | Do not substitute unusual symbols for words or icons. Legitimate mathematical/time/unit notation and localized typography are exempt. |
| 19 | Never invent metrics | Show verified version, time, count, status or progress. Unknown/unavailable is a legitimate state; never hallucinate a bitrate, percentage, badge or balance. |
| 20 | Reuse components | Extend shared Yumior tokens, native rows, controls and dialogs rather than duplicating implementations or introducing a one-off style per screen. |

## Acceptance checklist

- Review normal/dark/light themes, user accents, narrow/wide screens, large
  fonts, Ukrainian/English/Russian/German, and RTL where supported.
- Check the actual interactive route, full-row hit area, independent controls,
  focus, TalkBack semantics, and dismiss/back behavior. Retain native settings
  keys, feature permissions, ordinary Telegram behavior and stored user data.
- Check stable header/list geometry when scrolling or receiving new status,
  and keep motion purposeful, interruptible, smooth and disabled when reduced
  motion is requested. Do not run unnecessary animation work while hidden.
- Prefer evidence from rendered, running Android screens. Source tests and
  reference boards support review but do not prove visual/device acceptance.
- Remove redundant exposed advanced player controls; keep deliberate advanced
  actions discoverable through existing menus/settings, with a clean default.
- Never satisfy a visual guideline by deleting user data or masking a real
  error, nor by changing a shared Telegram component outside the intended scope.

Source of requirements: the two design-rule images shared by the project owner
in chat; this document translates those principles into Yumior-specific checks.

## Component implementation contract

Use the design system before writing a one-off settings screen. The native
component is the source of truth for behavior; the Yumior layer supplies
the visual and interaction contract without changing Telegram's global theme.

| Need | Reuse |
|---|---|
| Theme, contrast and surfaces | `YumiorTokens` semantic colors, `YumiorControls` adapter-local resources provider |
| Text, focus, pressed/disabled state | `YumiorStyle` typography and state drawables; native item callbacks |
| Navigation and setting groups | `YumiorGroupSurface` + `YumiorRowLayout` in explicitly opted-in native adapters |
| Discrete choices | `YumiorChoiceGroup` and real checked radio semantics; measured fallback rows |
| Switches | Scoped Yumior rendering of the native switch and its existing whole-row setting route |
| Dialogs and input forms | Native dialog with Yumior provider, adaptive labeled actions, native text input/validation |
| Page boundary | `YumiorHeaderContinuity` and `YumiorPageDecoration`, stable opaque toolbar viewport and native scrollbar |
| Dashboard | `YumiorDashboardLayout` measured slot geometry, real release and playback state |
| Loading and progress | Actual confirmed state; reserve stable visual space; indeterminate/unknown instead of fabricated percentage |

Follow the same rules for hover/focus, touch, loading, disabled, pending,
selected, error and reduced-motion states. When a component must change its
height for a larger font or narrow width, measure the real content instead of
truncating it. Long content may scroll; it must not get hidden behind controls
or pretend to fit. Explicitly opt in from the built-in settings pages; plugin
and stock screens are not a test surface for Yumior changes.

### Native interaction and state acceptance

- Text over a composed/tinted surface must retain at least 4.5:1 contrast.
  Press/focus feedback on Yumior custom targets uses the shared transparent
  outline in `YumiorStyle.outlineFeedback` (3dp pressed, 2dp focused);
  it must not obscure text or a real progress indicator. Non-text control
  boundaries need at least 3:1 contrast against the surface they occupy.
- Native grouped rows and specifically opted-in flat rows use the existing
  native click callback with the rendered action identity. A delayed touch
  or accessibility action must not target a replaced, detached, disabled,
  or otherwise stale row. Other clients and plugin lists keep stock routing.
- A settings view rebuilt with a closed search field starts with no hidden
  transient query. Real saved filters, user settings and favorites remain.
- Modals are attached-page/account-owned. Dismiss the current modal before
  a follow-up, reject obsolete callbacks, and do not write credentials or
  preferences from a retired view. Use real Android text fields and actions.
- Timed labels reflect current controller state; maintain at most one
  refresh while the page is visible. Unknown transfer length is not 0%;
  progress and cancellation actions must belong to the displayed release.
- Native acceptance is documented in
  `TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md`. Host source checks do not
  substitute for the isolated Android test suite or actual device review.

### Readability and keyboard input

Disabled native settings rows keep readable, solid semantic `disabledInk`;
the disabled control indicator, accessibility state and input behavior still
communicate inactivity. Re-enable and recycling restore the original theme
role, including accent/error labels. Keep this scoped to Yumior groups.

DPAD Center, Enter and Space activate only an opted-in native focused row
using its rendered action identity; repeat, stale rebind, focus loss and
disabled rows must not dispatch. Other lists, child inputs and navigation keys
retain native handling. Avoid adding a second clickable target.

An activity label is based on the actual single operation, not the lifetime
of the page that started it. A newly opened page must not silently perform
the initiating page's selection or mutation.

### Shared form feedback and transfer track

- Owned form actions use `YumiorFormControls.footerAction` or `plainAction`:
  solid semantic backing, no contrast-lowering pressed tint, readable disabled
  label, native button accessibility role, visible keyboard focus and 48dp
  minimum target. Keep actual callbacks and credential storage independent of
  presentation.
- Release and developer transfer screens use `YumiorProgressTrack` with a
  solid bordered, neutral interior and contrast-correct measured fill, mirrored
  for RTL. Unknown progress is blank, not an invented zero. Text retains actual
  byte/timing state and the developer card participates in live theme updates.
- Yumior's toolbar and list share the same local top safe inset; the stock
  toolbar retains its default measurement. A delayed row action survives only
  consecutive equivalent binds, not a changed/recycled/detached row.
- Native file/diagnostic result handling is tied to the initiating page,
  account, and visible confirmation. Do not discard a valid result solely
  because Android delivers it before the fragment resumes.

### Mirrored choice and shortcut semantics

- The native radio indicator is shared by the model wheel and badge gallery.
  Mirror the actual checked drawable physically for app RTL (Android framework
  RTL is disabled in this client), not just the label. Keep a single native
  radio action and reuse the form footer, including disabled/focus states.
- The style preview strip and Studio share explicit app-direction ordering,
  logical scroll offsets, and native swipe semantics on rebuild or resize.
- Shortcut editing retires the originating choice dialog before the next one,
  and a drag/drop belongs to one rendered dashboard and unchanged slot snapshot.
  Avoid duplicate writes and preserve keyboard/TalkBack edit access.
- A favorites row describes the exact currently rendered playback action.
  If that changes before dispatch, refresh rather than execute the opposite
  action. Reopening an active owner-bound favorites queue preserves wrappers
  but does not borrow identity from ordinary chat/profile playlists.
- Real update metadata is bound to release identity; a new cached asset must
  not inherit another asset's progress/cancel controls. Rejected diagnostic
  queue admission displays unavailable rather than indefinitely loading.

### Visible-window ownership and native preview sizing

- Native preview cards use their actual unbounded content measurement at their
  intended width, with a common tallest minimum. A synthetic cap must not clip
  enlarged localized labels or starve the illustrated preview.
- Scoped switch animation and its ripple settle/retire on detachment; the
  underlying checked state and the native stock switch path remain unchanged.
- Dashboard now-playing commands refer to the exact rendered track and
  paused-state affordance. Rebinding or replacing the action retires the old
  press, and an obsolete press refreshes instead of controlling another track.
- Settings confirmation windows and the optional native favorites removal
  accessibility action use the original attached view, account, and current
  visible native dialog. A retired modal cannot mutate a replacement page.
- Developer transfer progress is owned by the actual operation, not its card.
  Recreating a view preserves real measured state; a result from a retired
  view requires an explicit subsequent install action, not automatic launch.

### Measured sections, short panes, and localized actions

- Section titles use actual native measured height even without a reset action.
  Empty right labels must not create phantom buttons. Apply physical locale
  alignment on every bind. A reset child retains identity only for equivalent
  rendered scope/action; retirement clears its pending input and callback.
- Now-playing and pinned-row physical ordering follows app RTL, even when
  framework RTL is disabled. The media seek direction remains native.
- Studio's sample retains its real minimum in short, large-text panes. If
  fixed chrome cannot leave that space, scroll the full column with only one
  active vertical scroll range; always keep the actual native actions reachable.
- The custom sleep interval uses the shared numeric form. Unavailable EQ
  controls use their neutral disabled tint, not a misleading active accent.
- Developer update view presents full build identity once and shares the
  measured transfer detail component; real preparing/download status labels
  never invent a percentage, build or time.
- Empty transliteration is not a wildcard. Meaningful localized and
  wrong-keyboard-layout queries keep the established matching routes.

### Final interaction and caption checks

- The section header is deliberately not a list tap target. Its independent
  enabled reset child remains actionable; reject a disabled/retired child,
  not the intentionally disabled parent. Press/focus feedback is transparent
  and contrast-safe, as for the AI hero.
- Search keeps setting matches, top-level settings destinations and plugins
  in truthful localized groups. No empty header or reset action in search.
- Scoped plain captions explicitly align to app locale even with framework
  RTL disabled, and recycling restores the previously observed native style.
- Native immediate radio rows represent only a committed preset. Custom and
  default EQ modes show no selected option; a rejected hardware change
  refreshes actual state with a localized failure message, not optimistic UI.
- A Studio gesture that starts while the active vertical surface can scroll
  toward its beginning belongs to that surface for the whole gesture. A new
  gesture at the top retains native sheet dismissal. Horizontal and fixed
  controls keep their ordinary paths.
