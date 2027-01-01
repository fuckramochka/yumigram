# E02 — Profile capability source mismatches

Source-only crosscheck of `profile-v2-capabilities.md` against current
production source routes. This document records discrepancies only; it is not
a replacement capability inventory and makes no runtime or test claim.

## Mismatches found

| E02 statement or omission | Current production source evidence | Required correction to E02 |
| --- | --- | --- |
| The inventory identifies `ProfileActivity2` as the profile route and source owner. | Production call sites in `LaunchActivity`, `ChatActivity`, `MainTabsActivity`, `ProfileActivity`, and other UI routes instantiate `ProfileActivity` or call `ProfileActivity.of(...)`. No production Java call site for `ProfileActivity2` was found outside its own declaration. `ProfileActivity.isProfileV2User()` selects `ProfileLayoutSelector.Layout.USER_V2` inside the active fragment. | Treat `ProfileActivity` plus its conditional USER_V2 layout as the active route. Mark `ProfileActivity2` as an unreferenced source class in this checkout; do not use its behavior as the production route contract. This changes the owner citation on all E02 rows that currently point at it. |
| Open-profile contract is attributed to `ProfileActivity2.of(dialogId)` and claims direct `dialog_id` identity plus zero-to-self fallback for the active route. | `ProfileActivity.of(long)` stores nonnegative IDs as `user_id` and negative IDs as positive `chat_id`. Active `ProfileActivity.onFragmentCreate()` reads `user_id` / `chat_id` and returns false if both are zero. Its `dialog_id` is read in the user branch as encrypted-chat context. Self state is derived from the current user or `my_profile`; it is not a missing-identity fallback. | Replace the active route contract with the `ProfileActivity` argument contract. Do not attribute `ProfileActivity2`'s direct dialog resolution or self fallback to production. Keep encrypted conversation context distinct from profile identity. |
| E02 lists `isMain` as an active route state. | Active `ProfileActivity` reads `hasMainTabs` and uses it for main-tab window/navigation behavior. `isMain` is present in the unreferenced `ProfileActivity2` class, not in active `ProfileActivity`. | Replace `isMain` with the active `hasMainTabs` route state and describe only the behavior verified at the active owner. |
| The Action buttons row is described as `ID_BUTTONS` spacer in `fillItems`, with implementation unestablished. | `ID_BUTTONS` and `items.add(UItem.asSpace(...))` are in `ProfileActivity2`. Active `ProfileActivity` owns `bottomButton` / `bottomButtonContainer`, constructs profile actions, and routes concrete cases such as call, members, statistics, rating and send-money actions. | Remove the spacer as evidence for active action buttons. Inventory the actual `ProfileActivity` action set and its self/other, availability and permission conditions. |
| Profile music and wallet click/state routes are left unestablished based on the `ProfileActivity2` component tree. | Active `ProfileActivity.createView()` constructs `ProfileMusicView` and `ProfileBalanceView`. Music state is bound from `userInfo.saved_music`; actions pass through `handleProfileV2MusicAction` and `MessagesController.SavedMusicList` / `MediaController`, with the player opened through `YumiMusicPlayer`. The wallet pill is sourced from `userInfo.wallet_card`, guarded by `isProfileV2WalletCardCurrent()`, and opens `ProfileWalletCardDialog`. | Replace these as unresolved source paths with the active component and callback path above. Runtime/account-switch behavior remains an evidence question, but current source does establish the route and bound values. |
| The gifts row names `ProfileGiftsView` as the profile gift renderer without recording the active route's implementation branch. | Active `ProfileActivity` uses `ProfileLayoutSelector.allowGiftOrbits(...)`: it creates `ProfileGiftsView` when orbits are allowed, otherwise creates `TelegramProfileGiftsView`. Both are assigned to the active gift-layer slot; the V2 branch also wires rating/pill interaction and music pulse integration. | Record both implementations and the selector condition. A `ProfileGiftsView`-only evidence path does not describe the full active route. |
| The capability table does not include the profile rating control or profile title badge despite the E02 backlog requiring ratings and badges. | Active `ProfileActivity` constructs `StarRatingView`, refreshes it from profile state, gates clicks with `isProfileV2RatingCurrent()`, and opens `showStarRatingBottomSheet(...)`. The profile title path also calls `setYumigramBadgeUser(user.id)`. | Add rating and title-badge presentation/visibility as separate capabilities; document the rating owner-current gate and click route. Do not infer complete badge or permission parity from these source paths alone. |
| Media tabs are described only as `SharedMediaLayout`, while the active route accepts startup tab commands omitted from the inventory. | Active `ProfileActivity.onFragmentCreate()` reads `open_gifts`, `open_gifts_upgradable`, `open_gifts_collection`, `open_common`, `similar`, `open_story_album_id` and `hasMainTabs`. `createView()` maps these to initial media tabs/collection/story-album state and applies an explicit-entry path. | Include these active entry commands in the media route contract. The existing open-evidence note about full tab/permission coverage can remain, but the supported startup commands are not unknown in source. |

## Scope boundary

The mismatches above are source-owner and route-contract corrections. They do
not establish which build configuration selects USER_V2 at runtime for every
account, prove end-to-end navigation from every caller, or verify permissions,
account-switch behavior, TalkBack, device rendering, or backend outcomes.
Those require separate route/runtime evidence. No application source was
changed and no test was run for this audit.

## Sources checked

- `docs/rust-migration/profile-v2-capabilities.md`
- `TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java`
- `TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity2.java`
- Production call-site search under `TMessagesProj/src/main/java/org/telegram/ui/`
- `TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java`
- `TMessagesProj/src/main/java/org/telegram/ui/Stars/TelegramProfileGiftsView.java`
- `TMessagesProj/src/main/java/org/telegram/ui/Components/ProfileMusicView.java`
- `TMessagesProj/src/main/java/org/telegram/ui/Components/ProfileBalanceView.java`
