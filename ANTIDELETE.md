# Anti-Delete implementation checklist

This checklist tracks the implementation against the Telegram deletion paths. Line numbers are repository-local and should be refreshed as code moves.

## Deletion-path inventory

- [x] `TL_updateDeleteMessages`: parsed at [`MessagesController.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java#L18904), dispatched to storage at #21341.
- [x] `TL_updateDeleteChannelMessages`: parsed at [`MessagesController.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java#L19430), dispatched through grouped deletion at #21341.
- [x] Common `markMessagesAsDeleted`: entry point at [`MessagesStorage.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java#L15633), implementation at #14810.
- [x] Channel history cutoff deletion: [`MessagesStorage.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java#L15645), including `updateChannelAvailableMessages` dispatch in [`MessagesController.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java#L21364).
- [x] `messagesDeleted` event path: emitted after deletion at [`MessagesController.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java#L9397); this is a UI notification, while message preservation occurs in storage.
- [x] Explicit dialog/history clearing: [`MessagesController.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java#L10026) and [`MessagesStorage.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java#L4626) clear Anti-Delete markers for the cleared dialog.
- [x] Participant history removal: [`MessagesStorage.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java#L4493) routes through common deletion and honors media retention.
- [x] Secret-chat random-ID deletion: [`MessagesStorage.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java#L14810) excludes encrypted dialogs from retention; caller [`SecretChatHelper.java`](TMessagesProj/src/main/java/org/telegram/messenger/SecretChatHelper.java#L126).
- [x] Startup dialog-cache pruning: [`MessagesStorage.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java#L1724) removes matching markers and reloads the account cache.
- [x] Topic removal: [`MessagesStorage.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java#L2387) and #2407 remove markers for the topic messages before dropping their topic index.
- [x] Explicit dialog message reset (`messagesOnly == 2`): [`MessagesStorage.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java#L4715) removes markers for the discarded rows and reloads the cache.
- [x] Full dialog history deletion: [`MessagesStorage.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java#L4747) clears all markers via `YumiStorage.clearDialog` before dropping messages.
- [x] Stale-dialog batch eviction: [`MessagesStorage.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java#L4864) clears markers for all evicted dialog IDs and reloads the cache.
- [x] Invalid local message rollback: [`MessagesStorage.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java#L8952) removes the matching marker with the rejected row.
- [x] Secret-chat sequence rollback: [`MessagesStorage.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java#L10715) only removes temporary outgoing IDs; encrypted dialogs are ineligible for Anti-Delete.
- [x] Channel database reset: [`MessagesStorage.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java#L11728) clears that dialog's marker set before removing its message rows.
- [x] Message ID reconciliation: [`MessagesStorage.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java#L14284) migrates a marker when a retained row receives its server ID; failure cleanup removes the old marker at #14307.
- [x] Server deletion storage paths: common `markMessagesAsDeletedInternal` at [`MessagesStorage.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java#L15214) and channel cutoff at #15777 save only eligible received, non-TTL rows. `messages_topics` entries for retained channel rows are preserved at #15779.
- [x] Retention cleanup and manual archive clearing: [`YumiStorage.java`](TMessagesProj/src/main/java/org/telegram/messenger/yumigram/storage/YumiStorage.java#L124) and #138 remove archived rows and markers together; related indexes and media files are cleaned by `MessagesStorage`.
- [x] Scheduled, quick-reply, and welcome-message deletions are explicitly excluded from archive retention in [`MessagesStorage.java`](TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java#L14810): they are not regular received chat history rows.

## Acceptance criteria

- [x] Deleted messages stay in the chat with a deleted marker, including after app restart (source-level implementation).
- [x] Deleted-message attachments remain available on disk when media retention is enabled (source-level implementation).
- [x] A navigable archive lists deleted messages and opens their original chats. Search is not implemented.
- [x] Retention duration and automatic cleanup are configurable and applied on startup, archive open, settings change, and daily while the app process remains active. Cleanup covers message rows, markers, related indexes, and media files.
- [x] The UI provides confirmed manual cleanup for the full archive.
- [ ] With Anti-Delete disabled, deletion behavior matches upstream Telegram for every deletion path; requires runtime verification on a device/emulator.
- [ ] Secret, view-once, TTL, self-authored deletes, scheduled messages, and cache eviction have explicit runtime-verified policies. Current code excludes encrypted, TTL, and outgoing messages from retention.

## Verification notes

- `git diff --check` passes.
- APK packaging was intentionally not run.
- Java/Android compilation could not be run in this environment because neither `JAVA_HOME` nor a `java` executable is available.
- Runtime scenarios remain unverified until a device/emulator is available.
