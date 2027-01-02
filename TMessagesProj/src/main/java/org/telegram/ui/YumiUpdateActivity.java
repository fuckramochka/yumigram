package org.telegram.ui;

import android.app.AlertDialog;
import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.messenger.yumigram.update.YumiDevUpdateManager;
import org.telegram.messenger.yumigram.update.YumiUpdateDownloadService;
import org.telegram.messenger.yumigram.update.YumiUpdateManager;
import org.telegram.messenger.browser.Browser;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.ui.Components.yumior.YumiorProgressTrack;
import org.telegram.ui.Components.yumior.YumiorStyle;
import org.telegram.ui.Components.yumior.YumiorTokens;

import java.io.File;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Dedicated Auto-Update & Releases Screen for Yumigram.
 * Shows current version, checks GitHub releases for green builds,
 * downloads arm64-v8a APK with live progress, and triggers system installer.
 */
public class YumiUpdateActivity extends YumiSettingsPage {

    private static final int ID_AUTO_CHECK = 1;
    private static final int ID_CHECK_NOW = 2;
    private static final int ID_DOWNLOAD_INSTALL = 3;
    private static final int ID_DEV_TOKEN = 4;
    private static final int ID_DEV_INSTALL = 5;
    private static final int ID_CANCEL_DOWNLOAD = 6;
    private static final int ID_PAUSE_DOWNLOAD = 7;

    private static final int ID_ACTIONS = 8;
    private static final int ID_RELEASE_HISTORY = 9;
    private static final int ID_CANCEL_OTHER_DOWNLOAD = 10;
    private static final int ID_OPEN_PATCH = 11;
    private boolean actions;
    private UpdateHero hero;
    private boolean verifying, failed, downloadFailed;
    private boolean isChecking = false;
    private YumiUpdateManager.UpdateInfo updateInfo;
    private Boolean hasUpdateAvailable = null;
    private String downloadProgress = null;
    private String otherDownloadInfo = null;
    private YumiUpdateManager.UpdateInfo otherPausedAsset;
    private UpdateActionTicket currentActionTicket, otherActionTicket;
    private boolean downloadPaused;
    private long pausedDownloadBytes, pausedDownloadTotal;
    private File readyApkFile = null;
    private int lastRenderedProgress = -1;
    private long lastProgressRenderTime;
    private long speedSampleTime;
    private long speedSampleBytes;
    private long lastSpeedBytesPerSecond;
    private long resumePollUntil;

    /** Open the existing developer tools without passing through release settings. */
    static YumiUpdateActivity forDeveloperActions() {
        YumiUpdateActivity page = new YumiUpdateActivity();
        page.actions = true;
        return page;
    }

    static int searchItemIdForQuery(String query) {
        if (org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.matches(query,
                "patch yumpatch патч патча патчі патчи встановити патч установить патч")) return ID_OPEN_PATCH;
        if (org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.matches(query,
                "developer developers builds build actions workflow github actions token разработчик разработчики сборки сборка токен")) return ID_ACTIONS;
        if (org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.matches(query,
                "history version versions releases changelog release notes история версий история релизов версии журнал изменений історія версій історія релізів")) return ID_RELEASE_HISTORY;
        if (org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.matches(query,
                "automatic auto check updates проверка обновлений автоматическая перевірка оновлень")) return ID_AUTO_CHECK;
        var cached = YumiUpdateManager.getCachedUpdate();
        if (cached != null && cached.isNewerThan(YumiUpdateManager.CURRENT_VERSION)) return ID_DOWNLOAD_INSTALL;
        return ID_CHECK_NOW;
    }

    static int searchFallbackItemId() { return ID_AUTO_CHECK; }

    private YumiDevUpdateManager.RunInfo devRun;
    private static final long DEV_INSTALL_TIMEOUT_MS = 15_000L;
    private YumiDevUpdateManager.VerifiedArtifact devApk;
    private Runnable devInstallTimeout;
    private int devInstallNotice;
    private LinearLayout devProgressView;
    private YumiorProgressTrack devProgressBar;
    private TextView devProgressText;
    private DeveloperOperation devOperation, devArtifactOwner;

    /** The current operation owns the truthful progress snapshot, not a View.
     * Weak origin references only decide whether an automatic install is still
     * eligible; the verified result may survive recreation for an explicit tap. */
    private static final class DeveloperOperation {
        final int account;
        final long clientId;
        final WeakReference<View> view;
        final WeakReference<Activity> activity;
        boolean autoInstall = true;
        YumiDevUpdateManager.RunInfo run;
        boolean hasProgress;
        long bytes, total, speed, sampleTime, sampleBytes;

        DeveloperOperation(int account, long clientId, View view, Activity activity) {
            this.account = account;
            this.clientId = clientId;
            this.view = new WeakReference<>(view);
            this.activity = new WeakReference<>(activity);
        }
    }

    @Override
    protected CharSequence getTitle() {
        return actions ? YumiLocale.getString(R.string.YumiActionsTitle) : YumiLocale.getString(R.string.YumiMenuUpdate);
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        invalidateDownloadRead();
        bindCachedRelease(YumiUpdateManager.getCachedUpdate());
        // An already authorized download can continue, but a replacement view
        // is not an authorization to open the installer automatically.
        if (devOperation != null) devOperation.autoInstall = false;
        cancelDeveloperInstall();
        retireChangedDeveloperOwner();

        devProgressView = new DeveloperProgressCard(context);
        devProgressView.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        devProgressView.setPadding(pad, pad, pad, pad);
        devProgressBar = new YumiorProgressTrack(context);
        devProgressBar.setPercent(-1);
        devProgressBar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        devProgressBar.setVisibility(View.INVISIBLE);
        devProgressView.addView(devProgressBar, LinearLayout.LayoutParams.MATCH_PARENT, AndroidUtilities.dp(4));
        devProgressText = new UpdateHero.TransferDetail(context);
        devProgressText.setMinLines(2);
        devProgressText.setFontFeatureSettings("tnum");
        styleDeveloperProgress();
        devProgressText.setPadding(0, AndroidUtilities.dp(6), 0, 0);
        devProgressView.addView(devProgressText, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        renderDeveloperProgress();

        hero = new UpdateHero(context, getResourceProvider());
        fragmentView = super.createView(context);
        listView.setSections();
        org.telegram.ui.Components.yumior.YumiorPageDecoration.flatten(listView);

        revealSearchTarget();
        return fragmentView;
    }

    /** A shared cache check can replace the release while this page has no
     * view. Never attach old progress or cancel tickets to a different asset. */
    private void bindCachedRelease(YumiUpdateManager.UpdateInfo cached) {
        boolean changed = updateInfo != cached && (updateInfo == null || cached == null
                || !sameAsset(cached, updateInfo.tagName, updateInfo.sha256));
        updateInfo = cached;
        hasUpdateAvailable = cached == null ? null : cached.isNewerThan(YumiUpdateManager.CURRENT_VERSION);
        // Durable metadata is always refreshed off the UI thread on resume.
        readyApkFile = null;
        if (!changed) return;
        downloadProgress = otherDownloadInfo = null;
        otherPausedAsset = null;
        currentActionTicket = otherActionTicket = null;
        failed = downloadFailed = verifying = downloadPaused = false;
        pausedDownloadBytes = pausedDownloadTotal = 0;
        lastRenderedProgress = -1;
        lastProgressRenderTime = 0;
        speedSampleTime = speedSampleBytes = lastSpeedBytesPerSecond = 0;
        resumePollUntil = 0;
    }

    /** Re-resolve semantic tokens on Telegram theme traversal, like UpdateHero. */
    private final class DeveloperProgressCard extends LinearLayout implements Theme.Colorable {
        DeveloperProgressCard(Context context) { super(context); }
        @Override public void updateColors() { styleDeveloperProgress(); }
    }

    private void styleDeveloperProgress() {
        if (devProgressView == null || devProgressBar == null || devProgressText == null) return;
        YumiorTokens tokens = YumiorTokens.resolve(getResourceProvider());
        devProgressView.setBackground(YumiorStyle.rounded(tokens.rowSurface, 16));
        devProgressBar.setTokens(tokens);
        YumiorStyle.text(devProgressText, YumiorTokens.ROW_VALUE_SP,
                YumiorTokens.ensure(tokens.secondaryInk, tokens.rowSurface, 4.5), false);
        boolean rtl = YumiorStyle.isRtl(devProgressText);
        devProgressText.setGravity(rtl ? android.view.Gravity.RIGHT : android.view.Gravity.LEFT);
        devProgressText.setTextDirection(rtl ? View.TEXT_DIRECTION_FIRST_STRONG_RTL : View.TEXT_DIRECTION_FIRST_STRONG_LTR);
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    private boolean downloadUiAttached = true;
    private boolean downloadReadInFlight, downloadStateKnown, notifyBlockedDownload, preparingDownload;
    private long downloadReadGeneration, downloadReadRetryUntil;

    /** Only the UI thread owns generation/in-flight state. One callback at a
     * time may publish results, and every action/resume retires old metadata. */
    private final Runnable downloadStatePoll = this::syncDownloadState;

    private void invalidateDownloadRead() {
        downloadReadGeneration++;
        downloadStateKnown = false;
        downloadReadRetryUntil = android.os.SystemClock.uptimeMillis() + 5000;
        notifyBlockedDownload = false;
        preparingDownload = false;
        if (listView != null) listView.removeCallbacks(downloadStatePoll);
    }

    @Override
    public void onFragmentDestroy() {
        downloadUiAttached = false;
        invalidateDownloadRead();
        cancelDeveloperInstall();
        devOperation = devArtifactOwner = null;
        super.onFragmentDestroy();
    }

    private boolean canUpdateDownloadUi() {
        return downloadUiAttached && fragmentView != null && getParentActivity() != null;
    }

    @Override public void onResume() {
        super.onResume();
        downloadUiAttached = true;
        styleDeveloperProgress();
        retireChangedDeveloperOwner();
        renderDeveloperProgress();
        if (actions && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && devInstallNotice == R.string.YumiUpdateInstallPermission
                && getParentActivity() != null && getParentActivity().getPackageManager().canRequestPackageInstalls()) {
            devInstallNotice = 0;
        }
        invalidateDownloadRead();
        resumePollUntil = 0;
        syncDownloadState();
        if (listView != null) updateList();
    }

    @Override public void onPause() {
        downloadUiAttached = false;
        invalidateDownloadRead();
        cancelDeveloperInstall();
        if (devOperation != null) devOperation.autoInstall = false;
        speedSampleTime = 0;
        speedSampleBytes = 0;
        lastSpeedBytesPerSecond = 0;
        lastProgressRenderTime = 0;
        super.onPause();
    }

    private static final class DownloadRead {
        final YumiUpdateManager.DownloadSnapshot live, state, pausedState;
        final YumiUpdateManager.UpdateInfo pausedAsset;
        final File ready;
        final boolean failed, restorable;
        DownloadRead(YumiUpdateManager.DownloadSnapshot live, YumiUpdateManager.DownloadSnapshot state,
                     YumiUpdateManager.UpdateInfo pausedAsset, YumiUpdateManager.DownloadSnapshot pausedState,
                     File ready, boolean failed, boolean restorable) {
            this.live = live; this.state = state; this.pausedAsset = pausedAsset; this.pausedState = pausedState;
            this.ready = ready; this.failed = failed; this.restorable = restorable;
        }

        static DownloadRead capture(Context context, YumiUpdateManager.UpdateInfo expected) {
            YumiUpdateManager.DownloadSnapshot live = YumiUpdateManager.getDownloadSnapshot();
            // Running jobs publish memory-only progress. No directory scan,
            // preference restoration or filesystem stat on the hot path.
            if (live.active) return new DownloadRead(live, live, null, null, null, false, false);
            YumiUpdateManager.UpdateInfo paused = YumiUpdateDownloadService.getPausedDownload(context);
            boolean other = paused != null && !sameAsset(expected, paused.tagName, paused.sha256);
            YumiUpdateManager.DownloadSnapshot pausedState = other
                    ? YumiUpdateManager.getDownloadSnapshot(paused) : null;
            YumiUpdateManager.DownloadSnapshot state = live.paused && sameAsset(expected, live.tag, live.sha256)
                    ? live : other ? live : YumiUpdateManager.getDownloadSnapshot(expected);
            File ready = YumiUpdateManager.getDownloadedApk(expected);
            return new DownloadRead(live, state, other ? paused : null, pausedState, ready,
                    state.paused && YumiUpdateDownloadService.hasFailedDownload(context, expected),
                    YumiUpdateDownloadService.hasRestorableDownload(context, expected));
        }
    }

    private static boolean sameAsset(YumiUpdateManager.UpdateInfo expected, String tag, String digest) {
        return expected != null && expected.tagName != null && expected.sha256 != null
                && expected.tagName.equals(tag) && expected.sha256.equalsIgnoreCase(digest);
    }

    private static boolean sameIdleObservation(YumiUpdateManager.DownloadSnapshot before,
                                               YumiUpdateManager.DownloadSnapshot after) {
        // A service start/stop/pause between disk scan and UI callback makes
        // the scan obsolete even when the expected release itself is unchanged.
        return !before.active && !after.active && before.paused == after.paused
                && before.verifying == after.verifying && before.bytes == after.bytes
                && before.total == after.total && TextUtils.equals(before.tag, after.tag)
                && TextUtils.equals(before.sha256, after.sha256);
    }

    /** Native adapter binds this immutable owner object to the displayed row.
     * Keep a canonical object across unchanged metadata/progress updates so
     * the adapter need not retire the same real action every half second. */
    private static final class UpdateActionTicket {
        final YumiUpdateManager.UpdateInfo target;
        final long generation;
        UpdateActionTicket(YumiUpdateManager.UpdateInfo target, long generation) {
            this.target = target;
            this.generation = generation;
        }
    }

    private UItem withUpdateTicket(UItem row, YumiUpdateManager.UpdateInfo expected, boolean other) {
        if (expected == null) return row.setEnabled(false);
        UpdateActionTicket ticket = other ? otherActionTicket : currentActionTicket;
        if (ticket == null || ticket.generation != downloadReadGeneration
                || !sameAsset(expected, ticket.target.tagName, ticket.target.sha256)) {
            ticket = new UpdateActionTicket(expected, downloadReadGeneration);
            if (other) otherActionTicket = ticket;
            else currentActionTicket = ticket;
        }
        row.object = ticket;
        return row;
    }

    private YumiUpdateManager.UpdateInfo actionTarget(UItem row, boolean other) {
        UpdateActionTicket current = other ? otherActionTicket : currentActionTicket;
        YumiUpdateManager.UpdateInfo expected = other ? otherPausedAsset : updateInfo;
        if (row == null || !row.enabled || current == null || row.object != current
                || current.generation != downloadReadGeneration
                || !sameAsset(expected, current.target.tagName, current.target.sha256)) return null;
        return current.target;
    }

    private void syncDownloadState() {
        if (actions || !canUpdateDownloadUi() || updateInfo == null || downloadReadInFlight) return;
        final Context context = getParentActivity().getApplicationContext();
        final YumiUpdateManager.UpdateInfo expected = updateInfo;
        final long generation = downloadReadGeneration;
        final WeakReference<YumiUpdateActivity> ref = new WeakReference<>(this);
        downloadReadInFlight = true;
        boolean posted = org.telegram.messenger.Utilities.globalQueue.postRunnable(() -> {
            DownloadRead result;
            try {
                result = DownloadRead.capture(context, expected);
            } catch (RuntimeException error) {
                // Do not expose paths/metadata or publish an invented idle
                // state when a file disappears during the read.
                result = null;
            }
            final DownloadRead read = result;
            AndroidUtilities.runOnUIThread(() -> {
                YumiUpdateActivity page = ref.get();
                if (page != null) page.finishDownloadRead(expected, generation, read);
            });
        });
        if (!posted) {
            downloadReadInFlight = false;
            scheduleDownloadPoll();
        }
    }

    private void finishDownloadRead(YumiUpdateManager.UpdateInfo expected, long generation, DownloadRead read) {
        downloadReadInFlight = false;
        if (!canUpdateDownloadUi() || actions) return;
        if (generation != downloadReadGeneration || expected != updateInfo) {
            syncDownloadState();
            return;
        }
        if (read == null) {
            scheduleDownloadPoll();
            return;
        }
        YumiUpdateManager.DownloadSnapshot now = YumiUpdateManager.getDownloadSnapshot();
        if (now.active) {
            // The latest active observation supersedes any durable result.
            read = new DownloadRead(now, now, null, null, null, false, false);
        } else if (!sameIdleObservation(read.live, now)) {
            syncDownloadState();
            return;
        }
        if (read.restorable && resumePollUntil == 0)
            resumePollUntil = android.os.SystemClock.uptimeMillis() + 5000;
        final boolean wasKnown = downloadStateKnown;
        final File oldReady = readyApkFile;
        downloadStateKnown = true;
        if (!read.state.active) readyApkFile = read.ready;
        else if (sameAsset(expected, read.state.tag, read.state.sha256)) readyApkFile = null;
        final boolean forceRender = !wasKnown || !java.util.Objects.equals(oldReady, readyApkFile);
        if (read.state.active || read.state.paused || read.ready != null || read.pausedAsset != null)
            preparingDownload = false;
        if (!preparingDownload || android.os.SystemClock.uptimeMillis() >= resumePollUntil) {
            preparingDownload = false;
            applyDownloadState(read, forceRender);
        } else {
            // start() accepted but service has not published progress yet.
            // Retain the actual preparing label until a real observation.
            if (forceRender) updateList();
        }
        if (notifyBlockedDownload) {
            notifyBlockedDownload = false;
            if (!TextUtils.isEmpty(otherDownloadInfo))
                BulletinFactory.of(this).createSimpleBulletin(R.raw.chats_infotip, otherDownloadInfo).show();
        }
        scheduleDownloadPoll();
    }

    private void scheduleDownloadPoll() {
        if (!canUpdateDownloadUi() || listView == null) return;
        listView.removeCallbacks(downloadStatePoll);
        long now = android.os.SystemClock.uptimeMillis();
        if ((!downloadStateKnown && now < downloadReadRetryUntil) || YumiUpdateManager.getDownloadSnapshot().active
                || YumiUpdateManager.isDownloading() || now < resumePollUntil)
            listView.postDelayed(downloadStatePoll, 500);
    }

    private void applyDownloadState(DownloadRead read, boolean forceRender) {
        final boolean oldPaused = downloadPaused, oldFailed = downloadFailed, oldVerifying = verifying;
        final String oldProgress = downloadProgress, oldOther = otherDownloadInfo;
        final YumiUpdateManager.UpdateInfo oldOtherPaused = otherPausedAsset;
        final long oldBytes = pausedDownloadBytes, oldTotal = pausedDownloadTotal;
        final int oldPercent = lastRenderedProgress;
        YumiUpdateManager.DownloadSnapshot state = read.state;
        boolean matchesAsset = sameAsset(updateInfo, state.tag, state.sha256);
        var pausedAsset = read.pausedAsset;
        if (!state.active && pausedAsset != null) {
            otherPausedAsset = pausedAsset;
            YumiUpdateManager.DownloadSnapshot pausedState = read.pausedState;
            int percent = YumiTransferPresentation.percent(pausedState.bytes, pausedState.total);
            otherDownloadInfo = YumiLocale.formatString("YumiUpdateDifferentPaused",
                    R.string.YumiUpdateDifferentPaused, pausedAsset.tagName,
                    formatTransferBytes(pausedState.bytes, pausedState.total, percent));
            downloadProgress = null;
            downloadPaused = false;
            downloadFailed = false;
            verifying = false;
            // Keep unrelated release state out of the current controls.
            pausedDownloadBytes = pausedDownloadTotal = 0;
            speedSampleTime = speedSampleBytes = lastSpeedBytesPerSecond = 0;
            lastRenderedProgress = -1;
        } else if (!matchesAsset) {
            otherPausedAsset = null;
            if (state.active) {
                int percent = YumiTransferPresentation.percent(state.bytes, state.total);
                otherDownloadInfo = YumiLocale.formatString("YumiUpdateDifferentDownload",
                        R.string.YumiUpdateDifferentDownload, state.tag,
                        formatTransferBytes(state.bytes, state.total, percent));
                // These controls and samples belong to updateInfo. Never leave them
                // attached to a different release that is using the shared service.
                downloadProgress = null;
                downloadPaused = false;
                downloadFailed = false;
                verifying = false;
                pausedDownloadBytes = pausedDownloadTotal = 0;
                speedSampleTime = speedSampleBytes = lastSpeedBytesPerSecond = 0;
                lastRenderedProgress = -1;
            } else {
                otherDownloadInfo = null;
                downloadProgress = null;
                verifying = false;
                downloadPaused = false;
                downloadFailed = false;
                pausedDownloadBytes = pausedDownloadTotal = 0;
            }
        } else {
            otherPausedAsset = null;
            otherDownloadInfo = null;
            if (state.active) {
                int percent = YumiTransferPresentation.percent(state.bytes, state.total);
                long now = android.os.SystemClock.uptimeMillis();
                if (speedSampleTime == 0 || now - speedSampleTime >= 1000) {
                    long elapsed = speedSampleTime == 0 ? 0 : now - speedSampleTime;
                    if (elapsed > 0) {
                        if (state.bytes >= speedSampleBytes) {
                            long sample = (state.bytes - speedSampleBytes) * 1000L / elapsed;
                            // Smooth small range-completion bursts so the rate and ETA
                            // remain readable, but clear immediately when progress stalls.
                            lastSpeedBytesPerSecond = sample == 0 ? 0
                                    : lastSpeedBytesPerSecond == 0 ? sample
                                    : (lastSpeedBytesPerSecond * 2 + sample) / 3;
                        } else {
                            lastSpeedBytesPerSecond = 0;
                        }
                    }
                    speedSampleTime = now;
                    speedSampleBytes = state.bytes;
                }
                String speed = lastSpeedBytesPerSecond > 0
                        ? " · " + AndroidUtilities.formatFileSize(lastSpeedBytesPerSecond) + "/" + YumiLocale.getString(R.string.YumiUpdateSeconds) : "";
                long remaining = lastSpeedBytesPerSecond > 0 && state.total > state.bytes
                        ? (state.total - state.bytes) / lastSpeedBytesPerSecond : -1;
                String eta = remaining >= 0 ? " · ≈ " + org.telegram.messenger.LocaleController.formatDuration(
                        (int) Math.min(Integer.MAX_VALUE, remaining)) : "";
                downloadPaused = false;
                downloadFailed = false;
                pausedDownloadBytes = pausedDownloadTotal = 0;
                verifying = state.verifying;
                downloadProgress = formatTransferBytes(state.bytes, state.total, percent) + speed + eta;
                boolean renderProgress = forceRender || percent != lastRenderedProgress || lastProgressRenderTime == 0
                        || !TextUtils.equals(oldProgress, downloadProgress)
                        || oldVerifying != verifying || oldPaused;
                if (renderProgress) {
                    lastRenderedProgress = percent;
                    lastProgressRenderTime = now;
                }
            } else if (state.paused) {
                downloadProgress = null;
                verifying = false;
                downloadPaused = true;
                downloadFailed = read.failed;
                pausedDownloadBytes = state.bytes;
                pausedDownloadTotal = state.total;
            } else {
                downloadProgress = null;
                verifying = false;
                downloadPaused = false;
                downloadFailed = false;
                pausedDownloadBytes = pausedDownloadTotal = 0;
            }
        }
        if (!state.active) {
            speedSampleTime = speedSampleBytes = lastSpeedBytesPerSecond = 0;
            lastRenderedProgress = -1;
            lastProgressRenderTime = 0;
        }
        boolean otherAssetChanged = oldOtherPaused == null ? otherPausedAsset != null
                : otherPausedAsset == null || !sameAsset(oldOtherPaused, otherPausedAsset.tagName, otherPausedAsset.sha256);
        if (forceRender || oldPaused != downloadPaused || oldFailed != downloadFailed || oldVerifying != verifying
                || oldBytes != pausedDownloadBytes || oldTotal != pausedDownloadTotal || oldPercent != lastRenderedProgress
                || !TextUtils.equals(oldProgress, downloadProgress) || !TextUtils.equals(oldOther, otherDownloadInfo)
                || otherAssetChanged) updateList();
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (actions) {
            fillActions(items);
            return;
        }
        boolean available = Boolean.TRUE.equals(hasUpdateAvailable);
        boolean ready = available && downloadStateKnown && readyApkFile != null;
        UpdateHero.State state = failed || downloadFailed ? UpdateHero.State.ERROR : isChecking ? UpdateHero.State.CHECKING :
                ready ? UpdateHero.State.READY : verifying ? UpdateHero.State.VERIFYING :
                downloadPaused ? UpdateHero.State.PAUSED : downloadProgress != null ? UpdateHero.State.DOWNLOADING :
                available ? UpdateHero.State.AVAILABLE : UpdateHero.State.IDLE;
        int title = switch (state) {
            case ERROR -> R.string.YumiUpdateFailed;
            case CHECKING -> R.string.YumiUpdateChecking;
            case READY -> R.string.YumiUpdateApkReadyTitle;
            case PAUSED -> R.string.YumiUpdatePaused;
            case VERIFYING -> R.string.YumiUpdateVerify;
            case DOWNLOADING -> R.string.YumiUpdateTransfer;
            case AVAILABLE -> R.string.YumiUpdateAvailable;
            default -> hasUpdateAvailable == null ? R.string.YumiMenuUpdate : R.string.YumiUpdateLatest;
        };
        String version = YumiUpdateManager.CURRENT_VERSION + (available ? " → " + updateInfo.tagName : "");
        int pausedPercent = YumiTransferPresentation.percent(pausedDownloadBytes, pausedDownloadTotal);
        String pausedInfo = downloadPaused
                ? formatTransferBytes(pausedDownloadBytes, pausedDownloadTotal, pausedPercent) : null;
        hero.bind(state, YumiLocale.getString(title), version,
                verifying ? null : downloadProgress != null ? downloadProgress : pausedInfo,
                downloadPaused ? pausedPercent : lastRenderedProgress);
        items.add(UItem.asCustom(hero));
        if (!TextUtils.isEmpty(otherDownloadInfo)) items.add(UItem.asShadow(otherDownloadInfo));
        if (otherPausedAsset != null) {
            items.add(withUpdateTicket(UItem.asButton(ID_CANCEL_OTHER_DOWNLOAD, R.drawable.msg_cancel,
                    YumiLocale.getString(R.string.YumiUpdateCancelDownload), otherPausedAsset.tagName).red(),
                    otherPausedAsset, true));
        }

        // Real release actions directly follow the status card.
        if (hasUpdateAvailable != null && updateInfo != null) {
            if (hasUpdateAvailable) {
                String buttonText;
                if (ready) {
                    buttonText = YumiLocale.getString(R.string.YumiUpdateInstallNow);
                } else if (downloadPaused) {
                    buttonText = YumiLocale.getString(R.string.YumiUpdateResumeDownload);
                } else if (downloadProgress != null) {
                    buttonText = downloadProgress;
                } else {
                    buttonText = updateInfo.apkSize > 0
                            ? YumiLocale.formatString("YumiUpdateDownloadInstall", R.string.YumiUpdateDownloadInstall,
                                    AndroidUtilities.formatFileSize(updateInfo.apkSize))
                            : YumiLocale.getString(R.string.YumiUpdateDownloadInstallPlain);
                }

                if (downloadProgress == null && TextUtils.isEmpty(otherDownloadInfo))
                    items.add(withUpdateTicket(UItem.asButton(ID_DOWNLOAD_INSTALL, R.drawable.msg_download, buttonText)
                            .accent().setEnabled(downloadStateKnown), updateInfo, false));
                if (downloadProgress != null) {
                    if (!verifying) {
                        items.add(withUpdateTicket(UItem.asButton(ID_PAUSE_DOWNLOAD, R.drawable.ic_pause,
                                YumiLocale.getString(R.string.YumiUpdatePauseDownload)), updateInfo, false));
                    }
                    items.add(withUpdateTicket(UItem.asButton(ID_CANCEL_DOWNLOAD, R.drawable.msg_cancel,
                            YumiLocale.getString(R.string.YumiUpdateCancelDownload)).red(), updateInfo, false));
                } else if (downloadPaused) {
                    items.add(withUpdateTicket(UItem.asButton(ID_CANCEL_DOWNLOAD, R.drawable.msg_cancel,
                            YumiLocale.getString(R.string.YumiUpdateCancelDownload)).red(), updateInfo, false));
                }
            } else {
                // The hero already shows the current version and current status.
                // A saved partial download can outlive an app update (for example,
                // when the APK was installed outside this screen). It is no longer
                // eligible for resume, but must remain cancellable so it cannot
                // reserve the shared downloader and block another release.
                if (downloadPaused) {
                    items.add(withUpdateTicket(UItem.asButton(ID_CANCEL_DOWNLOAD, R.drawable.msg_cancel,
                            YumiLocale.getString(R.string.YumiUpdateCancelDownload)).red(), updateInfo, false));
                }
            }
        }

        // A primary install/resume action stays immediately above the secondary
        // re-check action. Keep the same eligibility and exact action tickets.
        String checkTitle = isChecking ? YumiLocale.getString(R.string.YumiUpdateChecking)
                : YumiLocale.getString(failed || downloadFailed ? R.string.YumiUpdateRetry : R.string.YumiUpdateCheckButton);
        if (downloadProgress == null && !downloadPaused && TextUtils.isEmpty(otherDownloadInfo)) {
            UItem check = UItem.asButton(ID_CHECK_NOW, R.drawable.msg_download_settings, checkTitle).setEnabled(!isChecking);
            // Installation/download is the primary action when a newer release exists.
            items.add(available ? check : check.accent());
        }

        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiUpdateChannel)));
        items.add(UItem.asCheck(ID_AUTO_CHECK, YumiLocale.getString(R.string.YumiUpdateAutoCheck))
                .setChecked(YumiConfig.isAutoCheckUpdatesEnabled())
                .setValue(YumiLocale.getString(R.string.YumiUpdateAutoCheckInfo)));
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiOrbitUpdateTools)));
        items.add(UItem.asButton(ID_OPEN_PATCH, R.drawable.msg_download, YumiLocale.getString(R.string.YumiPatchTitle)));
        items.add(UItem.asButton(ID_RELEASE_HISTORY, R.drawable.msg_recent, YumiLocale.getString(R.string.YumiUpdateHistory)));
        items.add(UItem.asButton(ID_ACTIONS, R.drawable.msg_download_settings, YumiLocale.getString(R.string.YumiActionsTitle)));

        if (available && updateInfo != null) {
            if (updateInfo.apkSize > 0) {
                items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiUpdateCardHeader)));
                String published = formatPublishedDate(updateInfo.publishedAt);
                String size = AndroidUtilities.formatFileSize(updateInfo.apkSize);
                items.add(UItem.asShadow(TextUtils.isEmpty(published)
                        ? YumiLocale.formatString("YumiUpdateAssetSize", R.string.YumiUpdateAssetSize, size)
                        : YumiLocale.formatString("YumiUpdateReleaseMetadata", R.string.YumiUpdateReleaseMetadata,
                                published, size)));
            }
            if (!TextUtils.isEmpty(updateInfo.changelog)) {
                items.add(UItem.asHeader(YumiLocale.formatString("YumiUpdateChangelog", R.string.YumiUpdateChangelog, updateInfo.tagName)));
                items.add(UItem.asShadow(updateInfo.changelog));
            }
        }
    }

    private static String formatTransferBytes(long bytes, long total, int percent) {
        String done = AndroidUtilities.formatFileSize(YumiTransferPresentation.safeBytes(bytes));
        return percent >= 0 && total > 0 ? percent + "% · " + done + " / "
                + AndroidUtilities.formatFileSize(total) : done;
    }

    private String formatPublishedDate(String value) {
        if (TextUtils.isEmpty(value)) return "";
        try {
            if (value.length() < 19) return value;
            java.text.SimpleDateFormat parser = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT);
            parser.setLenient(false);
            parser.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date published = parser.parse(value.substring(0, 19));
            Locale locale = org.telegram.messenger.LocaleController.getInstance() == null
                    ? Locale.getDefault() : org.telegram.messenger.LocaleController.getInstance().getCurrentLocale();
            if (locale == null) locale = Locale.getDefault();
            if (published != null) return java.text.DateFormat.getDateTimeInstance(
                    java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, locale).format(published);
        } catch (Exception ignored) {}
        return value;
    }

    private void fillActions(ArrayList<UItem> items) {
        if (devProgressView != null && devProgressView.getVisibility() == View.VISIBLE) {
            items.add(UItem.asCustom(devProgressView));
        }
        String tokenState = TextUtils.isEmpty(YumiDevUpdateManager.getToken()) ? YumiLocale.getString(R.string.YumiActionsToken) : YumiLocale.getString(R.string.YumiActionsConfigured);
        boolean verifyingInstall = devInstallTimeout != null;
        String devTitle;
        if (verifyingInstall) {
            devTitle = YumiLocale.getString(R.string.YumiUpdateVerify);
        } else if (devRun == null || devApk == null || !devApk.isAvailable()) {
            devTitle = YumiLocale.getString(R.string.YumiActionsInstall);
        } else {
            // The complete branch/commit appears once in the metadata just
            // below; keep the button devoted to its real action.
            devTitle = YumiLocale.getString(R.string.YumiUpdateInstallNow);
        }
        items.add(UItem.asButton(ID_DEV_INSTALL, R.drawable.msg_download, devTitle).accent().setEnabled(!verifyingInstall && devOperation == null));
        items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiActionsInfo)));
        if (devRun != null) items.add(UItem.asShadow(YumiLocale.formatString("YumiActionsBuildMetadata",
                R.string.YumiActionsBuildMetadata, devRun.branch, devRun.sha, devRun.createdAt,
                AndroidUtilities.formatFileSize(devRun.size))));
        if (devInstallNotice != 0) {
            items.add(UItem.asShadow(YumiLocale.getString(devInstallNotice)));
        }
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiOrbitUpdateTools)));
        items.add(UItem.asButton(ID_DEV_TOKEN, R.drawable.msg_download_settings, tokenState));
        items.add(UItem.asButton(ID_OPEN_PATCH, R.drawable.msg_download, YumiLocale.getString(R.string.YumiPatchTitle)));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        switch (item.id) {
            case ID_ACTIONS:
                presentFragment(forDeveloperActions());
                break;
            case ID_OPEN_PATCH:
                org.telegram.messenger.yumigram.update.YumiPatchImportActivity.openPicker(getParentActivity());
                break;
            case ID_RELEASE_HISTORY:
                Browser.openUrl(getParentActivity(), "https://github.com/" + YumiUpdateManager.GITHUB_REPO + "/releases");
                break;
            case ID_AUTO_CHECK:
                boolean auto = !YumiConfig.isAutoCheckUpdatesEnabled();
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry
                        .setBoolean("auto_check_updates", auto);
                updateList();
                break;

            case ID_CHECK_NOW:
                if (isChecking || downloadProgress != null) {
                    return;
                }
                failed = false;
                isChecking = true;
                updateList();

                checkForStableUpdate(new WeakReference<>(this));
                break;

            case ID_DOWNLOAD_INSTALL:
                YumiUpdateManager.UpdateInfo installTarget = actionTarget(item, false);
                if (!downloadStateKnown || installTarget == null) { syncDownloadState(); return; }
                if (readyApkFile != null && readyApkFile.exists()) {
                    YumiUpdateManager.installApk(getParentActivity(), readyApkFile);
                    return;
                }

                if (isChecking || updateInfo == null || YumiUpdateManager.isDownloading()) {
                    return;
                }

                invalidateDownloadRead();
                failed = verifying = false;
                downloadFailed = false;
                downloadProgress = YumiLocale.getString(R.string.YumiUpdatePreparingDownload);
                downloadPaused = false;
                pausedDownloadBytes = pausedDownloadTotal = 0;
                lastRenderedProgress = -1;
                lastProgressRenderTime = 0;
                speedSampleTime = 0;
                speedSampleBytes = 0;
                lastSpeedBytesPerSecond = 0;
                resumePollUntil = android.os.SystemClock.uptimeMillis() + 5000;
                updateList();

                try {
                    boolean started = YumiUpdateDownloadService.start(getParentActivity(), installTarget);
                    if (!started) {
                        downloadProgress = null;
                        notifyBlockedDownload = true;
                        syncDownloadState();
                        return;
                    }
                    preparingDownload = true;
                    syncDownloadState();
                } catch (RuntimeException error) {
                    downloadProgress = null;
                    failed = true;
                    syncDownloadState();
                    updateList();
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.error,
                            YumiLocale.getString(R.string.YumiUpdateFailed)).show();
                }
                break;

            case ID_PAUSE_DOWNLOAD:
                YumiUpdateManager.UpdateInfo pauseTarget = actionTarget(item, false);
                if (pauseTarget == null) { syncDownloadState(); return; }
                invalidateDownloadRead();
                YumiUpdateManager.pauseDownload(pauseTarget);
                syncDownloadState();
                break;

            case ID_CANCEL_DOWNLOAD:
                YumiUpdateManager.UpdateInfo cancelTarget = actionTarget(item, false);
                if (cancelTarget == null) { syncDownloadState(); return; }
                invalidateDownloadRead();
                if (!YumiUpdateDownloadService.cancel(getParentActivity(), cancelTarget)) {
                    syncDownloadState();
                    return;
                }
                downloadProgress = null;
                downloadPaused = false;
                verifying = false;
                pausedDownloadBytes = pausedDownloadTotal = 0;
                otherDownloadInfo = null;
                lastRenderedProgress = -1;
                syncDownloadState();
                updateList();
                break;

            case ID_CANCEL_OTHER_DOWNLOAD:
                YumiUpdateManager.UpdateInfo paused = actionTarget(item, true);
                if (paused == null) { syncDownloadState(); return; }
                invalidateDownloadRead();
                if (!YumiUpdateDownloadService.cancel(getParentActivity(), paused)) {
                    syncDownloadState();
                    return;
                }
                otherPausedAsset = null;
                otherDownloadInfo = null;
                syncDownloadState();
                updateList();
                break;

            case ID_DEV_TOKEN:
                showDeveloperTokenDialog();
                break;

            case ID_DEV_INSTALL:
                beginDeveloperInstallRequest();
                break;
        }
    }

    private void showDeveloperTokenDialog() {
        Context ctx = getParentActivity();
        if (ctx == null) return;
        EditTextBoldCursor input = new EditTextBoldCursor(ctx);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setHint("ghp_...");
        input.setSingleLine(true);
        input.setSaveEnabled(false);
        input.setFreezesText(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        View content = org.telegram.ui.Components.yumior.YumiorFormControls.dialogInput(
                input, tideDialogProvider(), false, true);
        AlertDialog dialog = new AlertDialog.Builder(ctx)
                .setTitle(YumiLocale.getString(R.string.YumiActionsTokenTitle))
                .setMessage(YumiLocale.getString(R.string.YumiActionsSecure))
                .setView(content)
                .setPositiveButton(YumiLocale.getString(R.string.Save), null)
                .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!canUpdateDownloadUi()) { dialog.dismiss(); return; }
            if (!YumiDevUpdateManager.setToken(input.getText().toString())) {
                // Keep the single native dialog and retry inline. Never
                // echo the entered token in an error or another modal.
                input.setError(YumiLocale.getString(R.string.YumiActionsTokenInvalid));
                return;
            }
            dialog.dismiss();
            updateList();
        }));
        showDialog(dialog, dismissed -> input.getText().clear());
    }

    private static void checkForStableUpdate(WeakReference<YumiUpdateActivity> activityRef) {
        YumiUpdateManager.checkUpdate(true, new YumiUpdateManager.CheckCallback() {
                    @Override
                    public void onSuccess(YumiUpdateManager.UpdateInfo update, boolean hasUpdate) {
                        YumiUpdateActivity activity = activityRef.get();
                        if (activity == null) return;
                        activity.isChecking = false;
                        activity.invalidateDownloadRead();
                        activity.readyApkFile = null;
                        activity.updateInfo = update;
                        activity.hasUpdateAvailable = hasUpdate;
                        activity.downloadProgress = activity.otherDownloadInfo = null;
                        activity.otherPausedAsset = null;
                        activity.downloadPaused = activity.verifying = activity.downloadFailed = false;
                        activity.pausedDownloadBytes = activity.pausedDownloadTotal = 0;
                        activity.lastRenderedProgress = -1;
                        activity.resumePollUntil = 0;
                        activity.syncDownloadState();
                        if (activity.canUpdateDownloadUi()) {
                            activity.updateList();
                            if (hasUpdate) {
                                BulletinFactory.of(activity).createSimpleBulletin(
                                    R.raw.chats_infotip,
                                    YumiLocale.formatString("YumiUpdateAvailableDetails", R.string.YumiUpdateAvailableDetails, update.tagName)
                                ).show();
                            } else {
                                BulletinFactory.of(activity).createSimpleBulletin(
                                    R.raw.chats_infotip,
                                    YumiLocale.getString(R.string.YumiUpdateLatest)
                                ).show();
                            }
                        }
                    }

                    @Override
                    public void onError(String error) {
                        YumiUpdateActivity activity = activityRef.get();
                        if (activity == null) return;
                        activity.isChecking = false;
                        activity.failed = true;
                        org.telegram.messenger.FileLog.e("Yumi update check failed: " + error);
                        if (!activity.canUpdateDownloadUi()) return;
                        activity.updateList();
                        BulletinFactory.of(activity).createSimpleBulletin(
                                R.raw.error,
                                YumiLocale.getString(R.string.YumiUpdateCheckFailed)
                        ).show();
                    }
                });
    }

    private boolean developerOwnerCurrent(DeveloperOperation operation) {
        return operation != null && operation.account >= 0 && operation.account < UserConfig.MAX_ACCOUNT_COUNT
                && operation.account == currentAccount && operation.account == UserConfig.selectedAccount
                && operation.clientId == UserConfig.getInstance(operation.account).getClientUserId();
    }

    private boolean retireChangedDeveloperOwner() {
        boolean retired = false;
        if (devOperation != null && !developerOwnerCurrent(devOperation)) {
            retired = true;
            devOperation = null;
            devRun = null;
        }
        if (devArtifactOwner != null && !developerOwnerCurrent(devArtifactOwner)) {
            retired = true;
            cancelDeveloperInstall();
            devArtifactOwner = null;
            devApk = null;
            devRun = null;
            devInstallNotice = 0;
        }
        return retired;
    }

    private boolean canUpdateDeveloperUi() {
        return canUpdateDownloadUi() && actions && !isFinished && !isFinishing() && !isPaused()
                && fragmentView.isAttachedToWindow() && !getParentActivity().isFinishing();
    }

    private boolean acceptsDeveloperOperation(DeveloperOperation operation) {
        if (devOperation != operation || isFinished || isFinishing()) return false;
        if (!developerOwnerCurrent(operation)) {
            retireChangedDeveloperOwner();
            if (canUpdateDeveloperUi()) {
                renderDeveloperProgress();
                updateList();
            }
            return false;
        }
        return true;
    }

    private boolean canAutoInstallDeveloperResult(DeveloperOperation operation) {
        return operation.autoInstall && canUpdateDeveloperUi() && developerOwnerCurrent(operation)
                && (getVisibleDialog() == null || !getVisibleDialog().isShowing())
                && operation.view.get() == fragmentView && operation.activity.get() == getParentActivity();
    }

    private void beginDeveloperInstallRequest() {
        if (!canUpdateDeveloperUi() || currentAccount < 0 || currentAccount >= UserConfig.MAX_ACCOUNT_COUNT
                || currentAccount != UserConfig.selectedAccount) return;
        if (retireChangedDeveloperOwner()) {
            renderDeveloperProgress();
            updateList();
        }
        if (devOperation != null || devInstallTimeout != null) return;
        if (devApk != null && devApk.isAvailable() && developerOwnerCurrent(devArtifactOwner)) {
            startDeveloperInstall(devApk);
            return;
        }
        if (TextUtils.isEmpty(YumiDevUpdateManager.getToken())) {
            BulletinFactory.of(YumiUpdateActivity.this).createSimpleBulletin(
                    R.raw.error, YumiLocale.getString(R.string.YumiActionsToken)).show();
            return;
        }
        devApk = null;
        devArtifactOwner = null;
        devRun = null;
        devInstallNotice = 0;
        DeveloperOperation operation = new DeveloperOperation(currentAccount,
                UserConfig.getInstance(currentAccount).getClientUserId(), fragmentView, getParentActivity());
        devOperation = operation;
        renderDeveloperProgress();
        updateList();
        lookupDeveloperRun(new WeakReference<>(this), operation);
    }

    private void renderDeveloperProgress() {
        if (devProgressView == null || devProgressBar == null || devProgressText == null) return;
        DeveloperOperation operation = devOperation;
        if (operation == null) {
            devProgressView.setVisibility(View.GONE);
            devProgressBar.setPercent(-1);
            devProgressBar.setVisibility(View.INVISIBLE);
            return;
        }
        devProgressView.setVisibility(View.VISIBLE);
        int measuredPercent = operation.hasProgress
                ? YumiTransferPresentation.percent(operation.bytes, operation.total) : -1;
        devProgressBar.setVisibility(measuredPercent >= 0 ? View.VISIBLE : View.INVISIBLE);
        devProgressBar.setPercent(measuredPercent);
        if (!operation.hasProgress) {
            devProgressText.setText(YumiLocale.getString(operation.run == null
                    ? R.string.YumiActionsLookup : R.string.YumiUpdatePreparingDownload));
            return;
        }
        String speed = operation.speed > 0
                ? " · " + AndroidUtilities.formatFileSize(operation.speed) + "/"
                + YumiLocale.getString(R.string.YumiUpdateSeconds) : "";
        long remaining = operation.speed > 0 && operation.total > operation.bytes
                ? (operation.total - operation.bytes) / operation.speed : -1;
        String eta = remaining >= 0 ? " · ≈ " + org.telegram.messenger.LocaleController.formatDuration(
                (int) Math.min(Integer.MAX_VALUE, remaining)) : "";
        devProgressText.setText(formatTransferBytes(operation.bytes, operation.total, measuredPercent) + speed + eta);
    }

    private static void lookupDeveloperRun(WeakReference<YumiUpdateActivity> activityRef, DeveloperOperation operation) {
        YumiDevUpdateManager.latestSuccessfulRun(new YumiDevUpdateManager.RunCallback() {
            @Override public void onSuccess(YumiDevUpdateManager.RunInfo run) {
                YumiUpdateActivity activity = activityRef.get();
                if (activity == null || !activity.acceptsDeveloperOperation(operation) || operation.run != null) return;
                operation.run = run;
                activity.devRun = run;
                if (activity.canUpdateDeveloperUi()) {
                    activity.renderDeveloperProgress();
                    activity.updateList();
                }
                downloadDeveloperArtifact(activityRef, operation, run);
            }

            @Override public void onError(String error) {
                YumiUpdateActivity activity = activityRef.get();
                if (activity == null || operation.run != null) return;
                activity.finishDeveloperError(operation, error);
            }
        });
    }

    private static void downloadDeveloperArtifact(WeakReference<YumiUpdateActivity> activityRef,
                                                   DeveloperOperation operation, YumiDevUpdateManager.RunInfo run) {
        YumiDevUpdateManager.installLatestRun(run, new YumiDevUpdateManager.DownloadCallback() {
            @Override public void onProgress(int percent, long downloaded, long total) {
                YumiUpdateActivity activity = activityRef.get();
                if (activity == null || !activity.acceptsDeveloperOperation(operation) || operation.run != run) return;
                operation.hasProgress = true;
                operation.bytes = downloaded;
                operation.total = total;
                long now = android.os.SystemClock.uptimeMillis();
                if (operation.sampleTime == 0 || now - operation.sampleTime >= 1000) {
                    long elapsed = operation.sampleTime == 0 ? 0 : now - operation.sampleTime;
                    if (elapsed > 0) {
                        operation.speed = downloaded >= operation.sampleBytes
                                ? (downloaded - operation.sampleBytes) * 1000L / elapsed : 0;
                    }
                    operation.sampleTime = now;
                    operation.sampleBytes = downloaded;
                }
                if (activity.canUpdateDeveloperUi()) activity.renderDeveloperProgress();
            }

            @Override public void onSuccess(YumiDevUpdateManager.VerifiedArtifact apk) {
                YumiUpdateActivity activity = activityRef.get();
                if (activity == null || !activity.acceptsDeveloperOperation(operation) || operation.run != run) return;
                boolean auto = activity.canAutoInstallDeveloperResult(operation);
                activity.devOperation = null;
                activity.devArtifactOwner = operation;
                activity.devApk = apk;
                activity.devInstallNotice = 0;
                if (!activity.canUpdateDeveloperUi()) return;
                activity.renderDeveloperProgress();
                activity.updateList();
                if (auto) activity.startDeveloperInstall(apk);
            }

            @Override public void onError(String error) {
                YumiUpdateActivity activity = activityRef.get();
                if (activity == null || operation.run != run) return;
                activity.finishDeveloperError(operation, error);
            }
        });
    }

    private void finishDeveloperError(DeveloperOperation operation, String error) {
        if (!acceptsDeveloperOperation(operation)) return;
        devOperation = null;
        devRun = null;
        if (!canUpdateDeveloperUi()) return;
        renderDeveloperProgress();
        updateList();
        showDeveloperUpdateError(error);
    }

    private void cancelDeveloperInstall() {
        if (devInstallTimeout == null) return;
        AndroidUtilities.cancelRunOnUIThread(devInstallTimeout);
        devInstallTimeout = null;
    }

    private void startDeveloperInstall(YumiDevUpdateManager.VerifiedArtifact apk) {
        if (!canUpdateDeveloperUi() || !developerOwnerCurrent(devArtifactOwner)
                || devInstallTimeout != null || devApk != apk) return;
        final long deadline = android.os.SystemClock.uptimeMillis() + DEV_INSTALL_TIMEOUT_MS;
        final WeakReference<YumiUpdateActivity> activityRef = new WeakReference<>(this);
        final Runnable token = new Runnable() {
            @Override public void run() {
                YumiUpdateActivity activity = activityRef.get();
                if (activity == null || activity.devInstallTimeout != this) return;
                activity.cancelDeveloperInstall();
                if (!activity.canUpdateDeveloperUi() || !activity.developerOwnerCurrent(activity.devArtifactOwner)) return;
                activity.devInstallNotice = R.string.YumiActionsInstallUnavailable;
                activity.updateList();
            }
        };
        devInstallTimeout = token;
        devInstallNotice = 0;
        updateList();
        AndroidUtilities.runOnUIThread(token, DEV_INSTALL_TIMEOUT_MS);
        java.util.function.BooleanSupplier current = () -> {
            YumiUpdateActivity activity = activityRef.get();
            return activity != null && activity.canUpdateDeveloperUi() && activity.developerOwnerCurrent(activity.devArtifactOwner)
                    && activity.devInstallTimeout == token && activity.devApk == apk
                    && android.os.SystemClock.uptimeMillis() < deadline;
        };
        YumiDevUpdateManager.install(getParentActivity(), apk, current, result -> {
            YumiUpdateActivity activity = activityRef.get();
            if (activity == null || !current.getAsBoolean()) return;
            activity.cancelDeveloperInstall();
            activity.devInstallNotice = switch (result) {
                case INSTALLER_OPENED -> 0;
                case PERMISSION_SETTINGS_OPENED -> R.string.YumiUpdateInstallPermission;
                case NOT_AVAILABLE -> R.string.YumiActionsInstallUnavailable;
                case APK_INVALID, APK_CHANGED -> R.string.YumiActionsInstallRecheck;
                case VERSION_NOT_ALLOWED -> R.string.YumiActionsInstallOlder;
            };
            switch (result) {
                case APK_INVALID, APK_CHANGED, VERSION_NOT_ALLOWED -> activity.devApk = null;
                default -> { }
            }
            activity.updateList();
        });
    }

    private void showDeveloperUpdateError(String error) {
        if (!canUpdateDownloadUi()) return;
        BulletinFactory.of(this).createSimpleBulletin(
                R.raw.error,
                YumiLocale.getString(R.string.YumiUpdateFailed) + " · " + error
        ).show();
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    private void updateList() {
        if (listView != null && listView.adapter != null) {
            listView.adapter.update(true);
        }
    }
}
