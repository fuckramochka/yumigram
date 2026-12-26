# Idle and reconnect message-delivery acceptance

Host tests cover the push dispatcher, private service restart, global preference
ownership, rejected keep-alive work, and Firebase dropped-message catch-up.
They use synthetic accounts and platform boundaries. None establishes delivery
latency on a signed-in phone. The T8->T19 source comparison did not show changes
to the native MTProto connection manager or the core update/difference queue.

## Android device check

Use consenting sender/recipient test accounts and non-sensitive unique markers.
Start with the user's real battery and notification settings; don't force-stop
the app or clear data. Check both the notification shade and chat contents.
Record send time, notification time, and first foreground catch-up time; only
use sanitized diagnostics, not tokens or actual chat contents.

1. Establish foreground delivery on Wi-Fi and mobile data.
2. Independently leave the app in the background with screen off for 10, 20,
   and 30 minutes on each network. Send one marker at the end of each run;
   allow up to two minutes before opening the app. Start a new idle period
   each time, since receiving a push can reset the idle state.
3. Repeat after 10, 20, and 30 minutes with both network paths disconnected;
   send a marker while offline and restore connectivity without opening the
   app, then inspect delivery and foreground catch-up. Repeat with the app
   already open when restoring the network.
4. Repeat with a Wi-Fi/mobile handoff, a secondary activated account, and
   background-service/connection settings explicitly on and off. No existing
   preference values or account data should be erased.
5. If the default battery configuration reproduces the issue, compare with
   the device's temporary unrestricted battery setting, with the owner's
   consent. If third-party plugins are enabled, compare with them disabled
   temporarily (no uninstall or deletion).

Notifications arriving only when the app is opened suggest background delivery
or execution restrictions; messages visible in-app but no notification suggest
notification permission/channel/filter issues. Failure to catch up even after
opening while connected points toward update sync/reconnect or plugin handling.
Firebase dropped-message recovery only runs if Firebase sends that callback; it
is not a timer and is not a guarantee that every short disconnection generates
one.

Do not claim the 30-minute issue fixed until a real device passes these checks.
A separate registration-token overlap race merits a generation/owner-safe
review; this incident change does not alter token registration ownership.
