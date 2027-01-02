package org.telegram.ui;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.messenger.yumigram.player.YumiPlayerController;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/** Focused controls for audio playback features. */
public class YumiPlayerSettingsActivity extends YumiSettingsPage {

    private static final int ID_SPOTIFY_PLAYER = 1;
    private static final int ID_DYNAMIC_COLOR = 2;
    private static final int ID_ENHANCED_PLAYER = 3;
    private static final int ID_EQUALIZER = 4;
    private static final int ID_PRESETS = 6;
    private static final int ID_FAVORITES = 7;

    static int searchItemIdForQuery(String query) {
        String normalized = query == null ? "" : query.toLowerCase(java.util.Locale.ROOT);
        if (org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.matches(query,
                "favorites favorite saved music избранное избранные обране улюблене улюблені")) return ID_FAVORITES;
        if (org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.matches(query,
                "sleep timer bedtime таймер сна таймер відкладений таймер відтворення")) return ID_SLEEP_TIMER;
        if (normalized.contains("preset") || normalized.contains("пресет")) return ID_PRESETS;
        if (org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.matches(query,
                "equalizer эквалайзер sound звук аудио")) return ID_EQUALIZER;
        if (org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.matches(query,
                "spotify dynamic color album cover обложка цвет обкладинка колір")) return ID_DYNAMIC_COLOR;
        if (org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.matches(query,
                "enhanced player full player расширенный плеер повний плеєр")) return ID_ENHANCED_PLAYER;
        if (org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.matches(query,
                "spotify player music музыка музика плеер плеєр")) return ID_SPOTIFY_PLAYER;
        return ID_SPOTIFY_PLAYER;
    }

    static int searchFallbackItemId() { return ID_SPOTIFY_PLAYER; }
    static int searchFallbackItemId(int requested) {
        return requested == ID_PRESETS || requested == ID_EQUALIZER ? ID_EQUALIZER : ID_SPOTIFY_PLAYER;
    }
    private YumiEqualizerView equalizerView;
    private long playerDialogEpoch;
    // Capture the account/user which rendered the page, not the account
    // that happens to be selected when a later row/dialog callback arrives.
    private int playerPageAccount = -1;
    private long playerPageOwner;

    private boolean matchesPlayerPageOwner() {
        return playerPageAccount >= 0 && playerPageAccount < UserConfig.MAX_ACCOUNT_COUNT
                && playerPageAccount == currentAccount && playerPageAccount == UserConfig.selectedAccount
                && playerPageOwner != 0 && playerPageOwner == UserConfig.getInstance(playerPageAccount).getClientUserId();
    }

    private boolean canHandlePlayerRow(View row) {
        return matchesPlayerPageOwner() && !isFinished && !isPaused()
                && getParentActivity() != null && fragmentView != null && fragmentView.isAttachedToWindow()
                && row != null && row.isAttachedToWindow() && listView != null
                && listView.findContainingItemView(row) != null;
    }

    /**
     * Native dialog actions belong to the visible page and the account that
     * rendered it. AlertDialog may animate its exit; BaseFragment calls the
     * actual dismissal callback before clearing visibleDialog, so follow-up
     * presentation waits until the next UI dispatch.
     */
    private final class PlayerDialogOwner {
        private final Context context = getParentActivity();
        private final View page = fragmentView;
        private final int account = currentAccount;
        private final long owner = org.telegram.messenger.UserConfig.getInstance(account).getClientUserId();
        private final long epoch = ++playerDialogEpoch;
        private AlertDialog active;
        private Runnable followup;

        boolean current() {
            return matchesPlayerPageOwner() && context != null && !isFinished && !isPaused() && page != null
                    && fragmentView == page && page.isAttachedToWindow() && getParentActivity() == context
                    && currentAccount == account && org.telegram.messenger.UserConfig.selectedAccount == account
                    && org.telegram.messenger.UserConfig.getInstance(account).getClientUserId() == owner
                    && epoch == playerDialogEpoch;
        }

        boolean accepts(android.content.DialogInterface dialog) {
            return current() && active != null && active == dialog && visibleDialog == dialog
                    && !active.isDismissed() && active.isShowing() && followup == null;
        }

        void show(AlertDialog dialog) {
            if (!current() || visibleDialog != null || active != null) return;
            active = dialog;
            if (showDialog(dialog, dismissed -> {
                if (dismissed != active) return;
                Runnable next = followup;
                followup = null;
                active = null;
                if (next != null) timerHandler.post(() -> {
                    if (current() && visibleDialog == null && active == null
                            && dialog.isDismissed() && !dialog.isShowing()) next.run();
                });
            }) == null) {
                active = null;
                followup = null;
            }
        }

        void afterDismiss(android.content.DialogInterface dialog, Runnable next) {
            if (!accepts(dialog)) return;
            followup = next;
            dialog.dismiss();
        }
    }
    private final Runnable refresh = () -> {
        if (!matchesPlayerPageOwner() || isFinished || isPaused()) return;
        // Media-controller events may retire the native audio session, even
        // when the replacement reports the same frequencies and levels.
        equalizerView = null;
        updateList();
        syncSleepTimerTick();
    };
    private final Runnable refreshBands = () -> {
        if (matchesPlayerPageOwner() && !isFinished && !isPaused()) updateList();
    };
    private final Handler timerHandler = new Handler(Looper.getMainLooper());
    private boolean timerTickPending;
    private final Runnable timerTick = new Runnable() {
        @Override public void run() {
            timerTickPending = false;
            if (isPaused() || isFinished || !matchesPlayerPageOwner()) return;
            // Refresh even on expiry so the final active label cannot linger.
            updateList();
            syncSleepTimerTick();
        }
    };

    private void stopSleepTimerTick() {
        timerHandler.removeCallbacks(timerTick);
        timerTickPending = false;
    }

    private void syncSleepTimerTick() {
        if (isPaused() || isFinished || !matchesPlayerPageOwner() || !YumiPlayerController.isSleepTimerActive()) {
            stopSleepTimerTick();
        } else if (!timerTickPending) {
            // Keep an already scheduled tick: unrelated controller events must
            // not postpone the remaining-time update indefinitely.
            timerTickPending = timerHandler.postDelayed(timerTick, 15_000L);
        }
    }

    @Override public void onResume() {
        super.onResume();
        if (!matchesPlayerPageOwner()) {
            YumiPlayerController.unlisten(refresh);
            stopSleepTimerTick();
            return;
        }
        equalizerView = null;
        YumiPlayerController.listen(refresh);
        updateList();
        syncSleepTimerTick();
    }

    @Override public void onPause() {
        YumiPlayerController.unlisten(refresh);
        stopSleepTimerTick();
        super.onPause();
    }

    private static final int ID_SLEEP_TIMER = 5;

    @Override
    protected CharSequence getTitle() {
        return YumiLocale.getString(R.string.YumiMusicShort);
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        playerPageAccount = currentAccount;
        playerPageOwner = playerPageAccount >= 0 && playerPageAccount < UserConfig.MAX_ACCOUNT_COUNT
                ? UserConfig.getInstance(playerPageAccount).getClientUserId() : 0;
        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        listView.setSections();
        org.telegram.ui.Components.yumior.YumiorPageDecoration.flatten(listView);
        revealSearchTarget();
        return fragmentView;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {

        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiPlayerAppearance)));
        items.add(UItem.asCheck(ID_SPOTIFY_PLAYER, YumiLocale.getString(R.string.YumiSpotifyPlayer))
                .setChecked(YumiConfig.isSpotifyPlayerEnabled())
                .setValue(YumiLocale.getString(R.string.YumiSpotifyPlayerInfo)));
        if (YumiConfig.isSpotifyPlayerEnabled()) {
            items.add(UItem.asCheck(ID_DYNAMIC_COLOR, YumiLocale.getString(R.string.YumiSpotifyDynamicColor))
                    .setChecked(YumiConfig.isSpotifyDynamicColorEnabled()));
        }
        items.add(UItem.asCheck(ID_ENHANCED_PLAYER, YumiLocale.getString(R.string.YumiEnhancedPlayer))
                .setChecked(YumiConfig.isEnhancedPlayerEnabled()));
        String timerValue = YumiPlayerController.isSleepTimerActive()
                ? YumiLocale.formatString("YumiSleepTimerRemaining", R.string.YumiSleepTimerRemaining,
                YumiPlayerController.getSleepTimerRemainingMinutes())
                : YumiLocale.getString(R.string.YumiSleepTimerOff);
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiPlayerTools)));
        items.add(UItem.asButton(ID_FAVORITES, R.drawable.outline_saved_24,
                YumiLocale.getString(R.string.YumiMusicFavorites)));
        items.add(UItem.asButton(ID_SLEEP_TIMER, R.drawable.msg_mini_autodelete_timer, YumiLocale.getString(R.string.YumiSleepTimer), timerValue));

        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiPlayerSound)));
        items.add(UItem.asCheck(ID_EQUALIZER, YumiLocale.getString(R.string.YumiEqualizer))
                .setChecked(YumiConfig.isEqualizerEnabled()));
        if (YumiConfig.isEqualizerEnabled()) {
            var curve = YumiPlayerController.curve();
            if (curve == null) {
                equalizerView = null;
                items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiEqUnavailable)));
            } else {
                if (curve.presets.length > 0) {
                    String activePreset = curve.currentPreset >= 0 && curve.currentPreset < curve.presets.length
                            ? curve.presets[curve.currentPreset]
                            : YumiLocale.getString(curve.currentPreset == -2
                                    ? R.string.YumiEqDefault : R.string.YumiEqCustom);
                    items.add(UItem.asButton(ID_PRESETS, R.drawable.msg_customize,
                            YumiLocale.getString(R.string.YumiEqPresets), activePreset));
                }
                // Preserve native focus/drag ownership on a timer tick or
                // gain commit. New hardware capabilities/session events replace it.
                if (equalizerView == null || !equalizerView.matchesCurve(curve)) {
                    equalizerView = YumiEqualizerView.forTide(getContext(), curve, refreshBands, getResourceProvider());
                }
                items.add(UItem.asCustom(equalizerView));
            }
        } else {
            equalizerView = null;
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item == null || !canHandlePlayerRow(view)) return;
        // Adapter diffs can leave an old conditional row visible for a frame.
        if (item.id == ID_DYNAMIC_COLOR && !YumiConfig.isSpotifyPlayerEnabled()) return;
        if (item.id == ID_PRESETS && !YumiConfig.isEqualizerEnabled()) return;
        switch (item.id) {
            case ID_SPOTIFY_PLAYER:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean(
                        "spotify_player", !YumiConfig.isSpotifyPlayerEnabled());
                updateList();
                break;
            case ID_DYNAMIC_COLOR:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean(
                        "spotify_dynamic_color", !YumiConfig.isSpotifyDynamicColorEnabled());
                updateList();
                break;
            case ID_ENHANCED_PLAYER:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean(
                        "enhanced_player", !YumiConfig.isEnhancedPlayerEnabled());
                updateList();
                break;
            case ID_PRESETS:
                if (visibleDialog != null) break;
                PlayerDialogOwner modal = new PlayerDialogOwner();
                var curve = YumiPlayerController.curve();
                if (modal.current() && curve != null && curve.presets.length > 0) {
                    String[] options = curve.presets.clone();
                    final org.telegram.ui.ActionBar.Theme.ResourcesProvider provider = tideDialogProvider();
                    final AlertDialog[] displayed = new AlertDialog[1];
                    View choices = org.telegram.ui.Components.yumior.YumiorImmediateRadioList.create(
                            getParentActivity(), provider, options, curve.currentPreset, index -> {
                                AlertDialog d = displayed[0];
                                if (!modal.accepts(d) || index < 0 || index >= options.length) return;
                                if (!YumiConfig.isEqualizerEnabled()) { d.dismiss(); updateList(); return; }
                                int previous = curve.currentPreset;
                                if (curve.preset(index)) {
                                    var appliedCurve = YumiPlayerController.curve();
                                    String before = previous >= 0 && previous < curve.presets.length
                                            ? curve.presets[previous]
                                            : YumiLocale.getString(previous == -2 ? R.string.YumiEqDefault : R.string.YumiEqCustom);
                                    int selectedPreset = appliedCurve == null ? index : appliedCurve.currentPreset;
                                    String[] appliedPresets = appliedCurve == null ? curve.presets : appliedCurve.presets;
                                    String after = selectedPreset >= 0 && selectedPreset < appliedPresets.length
                                            ? appliedPresets[selectedPreset]
                                            : YumiLocale.getString(selectedPreset == -2 ? R.string.YumiEqDefault : R.string.YumiEqCustom);
                                    org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                                            R.string.YumiEqPresets, before, after);
                                    equalizerView = null;
                                    updateList();
                                } else {
                                    showPresetFailure();
                                }
                                d.dismiss();
                            });
                    displayed[0] = new AlertDialog.Builder(getParentActivity(), provider)
                            .setTitle(YumiLocale.getString(R.string.YumiEqPresets))
                            .setView(choices)
                            .create();
                    modal.show(displayed[0]);
                } else if (modal.current()) {
                    showPresetFailure();
                }
                break;
            case ID_EQUALIZER:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean(
                        "equalizer", !YumiConfig.isEqualizerEnabled());
                updateList();
                break;
            case ID_SLEEP_TIMER:
                showSleepTimerOptions();
                break;
            case ID_FAVORITES:
                presentFragment(new YumiMusicFavoritesActivity());
                break;
        }
    }

    private void showPresetFailure() {
        // Re-query the existing device state after a rejected or retired
        // native equalizer operation instead of showing an optimistic preset.
        equalizerView = null;
        updateList();
        if (getParentActivity() != null) android.widget.Toast.makeText(getParentActivity(),
                YumiLocale.getString(R.string.YumiEventEqFailed), android.widget.Toast.LENGTH_SHORT).show();
    }

    private void showSleepTimerOptions() {
        if (visibleDialog != null) return;
        PlayerDialogOwner modal = new PlayerDialogOwner();
        if (!modal.current()) return;
        String[] labels = {
                YumiLocale.formatString("YumiSleepTimerMinutes", R.string.YumiSleepTimerMinutes, 15),
                YumiLocale.formatString("YumiSleepTimerMinutes", R.string.YumiSleepTimerMinutes, 30),
                YumiLocale.formatString("YumiSleepTimerMinutes", R.string.YumiSleepTimerMinutes, 45),
                YumiLocale.formatString("YumiSleepTimerMinutes", R.string.YumiSleepTimerMinutes, 60),
                YumiLocale.getString(R.string.YumiSleepTimerCustom),
                YumiLocale.getString(R.string.YumiSleepTimerOff)
        };
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), tideDialogProvider());
        builder.setTitle(YumiLocale.getString(R.string.YumiSleepTimer));
        builder.setItems(labels, (dialog, which) -> {
            if (!modal.accepts(dialog) || which < 0 || which >= labels.length) return;
            if (which < 4) {
                boolean started = startSleepTimer((which + 1) * 15);
                if (!started && getParentActivity() != null) {
                    modal.afterDismiss(dialog, () -> modal.show(new AlertDialog.Builder(getParentActivity(), tideDialogProvider())
                            .setMessage(YumiLocale.getString(R.string.YumiSleepTimerSaveFailed))
                            .setPositiveButton(YumiLocale.getString(R.string.OK), null).create()));
                }
            } else if (which == 4) {
                modal.afterDismiss(dialog, () -> showCustomSleepTimer(modal));
                return;
            }
            else {
                boolean active = YumiPlayerController.isSleepTimerActive();
                YumiPlayerController.cancelSleepTimer();
                if (active) org.telegram.messenger.yumigram.YumiDiagnostics.record(
                        org.telegram.messenger.yumigram.YumiDiagnostics.Event.SLEEP_TIMER_CANCELLED);
            }
            updateList();
            syncSleepTimerTick();
        });
        modal.show(builder.create());
    }

    private void showCustomSleepTimer(PlayerDialogOwner modal) {
        if (!modal.current()) return;
        android.widget.EditText input = new android.widget.EditText(getParentActivity());
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setSingleLine(true);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(5)});
        input.setHint(YumiLocale.getString(R.string.YumiSleepTimerCustomHint));
        input.setContentDescription(YumiLocale.getString(R.string.YumiSleepTimerCustomHint));
        // Reuse the same outlined, contrast-safe native form as other Yumior
        // numeric fields. The technical value stays LTR within an RTL dialog.
        final org.telegram.ui.ActionBar.Theme.ResourcesProvider provider = tideDialogProvider();
        View form = org.telegram.ui.Components.yumior.YumiorFormControls.dialogInput(input, provider, false, true);
        AlertDialog timerDialog = new AlertDialog.Builder(getParentActivity(), provider)
                .setTitle(YumiLocale.getString(R.string.YumiSleepTimerCustom))
                .setView(form)
                .setNegativeButton(YumiLocale.getString(R.string.Cancel), (dialog, which) -> dialog.dismiss())
                .setPositiveButton(YumiLocale.getString(R.string.YumiSleepTimerStart), (dialog, which) -> {
                    if (!modal.accepts(dialog)) return;
                    int minutes;
                    try { minutes = Integer.parseInt(input.getText().toString()); }
                    catch (NumberFormatException error) { minutes = 0; }
                    if (minutes < 1 || minutes > 10080) {
                        // Keep the input and its actual value; don't throw the user
                        // into a second dialog or discard a mistyped number.
                        input.setError(YumiLocale.getString(R.string.YumiSleepTimerRange));
                        input.requestFocus();
                        return;
                    }
                    if (!startSleepTimer(minutes)) {
                        input.setError(YumiLocale.getString(R.string.YumiSleepTimerSaveFailed));
                        return;
                    }
                    dialog.dismiss();
                    updateList();
                    syncSleepTimerTick();
                }).create();
        timerDialog.setDismissDialogByButtons(false);
        modal.show(timerDialog);
    }

    private boolean startSleepTimer(int minutes) {
        boolean started = YumiPlayerController.startSleepTimer(minutes);
        org.telegram.messenger.yumigram.YumiDiagnostics.record(started
                ? org.telegram.messenger.yumigram.YumiDiagnostics.Event.SLEEP_TIMER_STARTED
                : org.telegram.messenger.yumigram.YumiDiagnostics.Event.SLEEP_TIMER_FAILED);
        return started;
    }

    private void updateList() {
        if (listView != null && listView.adapter != null) listView.adapter.update(true);
    }

    @Override
    public void onFragmentDestroy() {
        stopSleepTimerTick();
        YumiPlayerController.unlisten(refresh);
        equalizerView = null;
        super.onFragmentDestroy();
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
