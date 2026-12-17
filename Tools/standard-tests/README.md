# Standard Telegram acceptance

Host check: `python3 Tools/standard-tests/check_standard_consumers.py` (Java 21).
It inspects the actual consumer methods for the stock tab hierarchy, DialogCell
row-surface bypass, and real ProfileActivity layout/actions routing, then executes
the production lightweight settings-cache/home/list gates with a fake pager.
It does not instantiate Android views, render a screenshot, sign in, or use an APK.

## First device pass

Start on **Yumi**, open its Settings tab, and enter **Yumigram → Interface**.
The visible label is **Standard Telegram** / **Стандартный Telegram** /
**Стандартний Telegram**. Select it, then press the explicit **Apply** button;
merely selecting a preview must not apply anything.

| Action | Expected |
|---|---|
| Back to Settings tab, which was opened before switching | Stock `SettingsActivity`, with the normal Telegram settings list and a Yumigram entry; no cached Yumi settings body. |
| Go to Chats, reveal search and folder filters | Normal horizontal dock and stock row/search/filter treatment, no tinted individual variant cards, no Pixel FAB, no Yumi-only home mini-player. An ordinary existing Telegram blur does not count as a leak. |
| Open Interface again through Yumigram; apply MD3 or Yumi; return | Variant Settings page returns. Current chats/folder and account remain intact. Repeat Yumi → Standard once. |
| With Calls configured in the optional tab position, switch both ways | That position stays Calls, not forcibly replaced with Settings. |
| Open yourself, a contact, and a bot with Profile V2 enabled, then turn it off and revisit | Independent V2 switch affects user profiles; disabling it returns legacy header/actions rather than a hybrid left over from the previous view. |
| Open a group and forum topic under Standard | Legacy chat/group/topic profile layouts and their existing action eligibility, independent of the user-profile toggle. |
| Open music via the active-track bar | Playback is shared; the full Yumigram music player can still open through a shared route. Don't confuse it with the Spotify/Enhanced additions to legacy AudioPlayerAlert, which Standard bypasses. |

A device pass should record exact build/Android version and a screenshot or concise
description of the first mismatch, without account names or chat data. No runtime
pass is implied by the host check.
