# Yumi Spaces navigation smoke

`python3 Tools/spaces-tests/run.py` with a JDK 17+ on PATH runs the real
selection, nickname/icon, visibility and order code over synthetic folder and
account fixtures, with an in-memory SharedPreferences stand-in reopened from
its saved values. It syntax-checks the two native call sites; it does not
measure the popup or run Android.

Account-required device follow-up: use two disposable test accounts, each
with two custom folders. In Yumi, rename/reorder each account's spaces
differently, restart and check the persisted labels/order; select a space and
trigger a folder-list refresh or hide/delete that space. Check the old chooser
does not select an unrelated folder and verify All Chats when every custom
folder is hidden. Repeat on a 320dp device with an RTL system language and a
long right-to-left alias, checking that the popup stays at the right edge and
rows remain legible. The login-free install smoke cannot exercise these
account-dependent paths. This change does not add persistence for which tab
was selected across process restarts.

### Accessibility replay on Android (not covered by the JVM runner)

1. In Yumi, use two disposable accounts, each with at least two visible Spaces.
   Give a Space with unread messages a short alias. In TalkBack, focus Chats,
   open its actions and choose **Yumi spaces**. Each row should be read once;
   the unread count should be spoken once, and the active row announced as
   selected. Activate a different row and reopen the selector to verify the
   selected state moved. Repeat with an RTL language and a narrow window.
2. With hardware keyboard focus on Chats, use **Shift+Enter** to open the same
   selector (normal Enter still opens Chats). With DPAD, hold Center on Chats
   to invoke its normal long press. Move Down through the rows and activate a
   later Space, including one initially below the fold. Back should dismiss.
   With only All Chats or with every extra Space hidden, TalkBack should not
   offer the Spaces action. Switch account and verify that its own names
   and order are shown; an obsolete callback must never select for a new owner.
3. Open the Quick access dock with Enter/Center, choose Edit, and activate the
   same module's move arrow twice. Keyboard focus should follow that control
   rather than jumping out of the module. At an endpoint where the arrow is
   removed, focus should fall back to the same module's checkbox. Toggle one
   module and confirm Done still saves only for the active owner. TalkBack
   traversal and focus after a redraw should be verified independently.
