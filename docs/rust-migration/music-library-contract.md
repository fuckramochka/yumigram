# D01 — Music library contract

Evidence source: current `optimization` working tree, 2027-01-01. Read-only inventory; no behavior changed.

## UI categories and routing

`MusicLibraryDialog.onCreate` builds tabs in this exact order: index 0 All, 1 Recent, 2 Favorites, 3 Downloads, 4 Artists, 5 Albums (localized Ukrainian/Russian/English). Clicking 1 loads name `recent`, clicking 2 loads `favorites`; all other tabs call `load(null)`. The selected `category` index remains the category selector. The filter constants explicitly define ALL=0, DOWNLOADS=3, ARTISTS=4, ALBUMS=5. `MusicLibraryFilter.categoryFor` changes category to ALL when opening a playlist (`list/` prefix); selected tab then returns -1.

`load(name)` resets group, stores list name, updates heading, clears prior index, advances a request sequence and calls `lib.load`. Delivery is accepted only while the dialog's `Loads` token matches and it is started. Loaded metadata is snapshotted once. Search is debounced 110 ms and lowercased with `Locale.ROOT`, trimmed at projection time. Dismiss/stop invalidates in-flight sequence (see lifecycle implementation in dialog; verify callsites before port).

## Projection rules

- Snapshot keeps original song object and captures title, author, album, and lowercase search terms. Null metadata becomes empty string. Album metadata is fetched only for category 5.
- Artists sort snapshot by author, case-insensitive; Albums sort by album, case-insensitive. No explicit secondary sort or stable tie-break is specified in this helper; preserve observed Java sort behavior when making an oracle.
- Search matches substring over title + author; album is appended only for Albums category.
- Artists/Albums with no selected group produce group-header rows with counts, in first-seen key order (`LinkedHashMap`); selecting a group filters exact case-sensitive key equality and emits tracks.
- Downloads filters on `MessageObject.mediaExists`. All other categories do not apply that predicate.
- Diff identity for songs is `(currentAccount, id, dialogId)`; group identity is group name. Content equality also requires same song object reference, downloaded state, title/author/group/count.

## IDs, queue, callbacks and settings

Dialog catalog identifiers are `null` (all library refs), `recent`, `favorites`, and `list/<name>`; Downloads/Artists/Albums are projections over the all-catalog load, not separate stored lists. Controller storage namespace is SharedPreferences `yumi_music_<account>_<user>`. `favorites` is delegated to `YumiMusicLibrary.favoriteMessageRefs`; other names use stored comma-separated refs. `recent` is capped at 200 on add. `list/` keys supply custom playlist names. Track key and ref resolution are controller-owned; inventory does not assert their protocol beyond source code.

Row tap on a group selects it; row tap on a song queues visible songs and starts at selected song via `MediaController.playMusicQueue`. Long-press offers add-to-playlist and play-next; saved/list rows can be removed, while unsaved catalog rows can be added to `saved`. Quick play/shuffle queues visible songs; shuffle updates `SharedConfig.shuffleMusic` playback order. These callbacks must stay in Android/MediaController ownership.

## Oracle and gaps

Existing `Tools/player-tests/MusicLibraryFilterTest.java` exercises representative category projection, album search, downloads, request generations and row content; it is not evidence of exhaustive behavior. D02 still needs a broader oracle for Unicode, duplicate IDs, category ordering/ties, empty/malformed values, group order, and playlist category reset. D01 does not verify runtime rendering, account-switch lifecycle, controller async ordering, all preference mutation routes, or real-device playback.

Primary source files: `TMessagesProj/src/main/java/org/telegram/ui/music/MusicLibraryFilter.java`, `MusicLibraryDialog.java`, `MusicLibraryController.java`, `Tools/player-tests/MusicLibraryFilterTest.java`.
