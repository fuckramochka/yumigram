package org.telegram.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.os.Build;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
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
    private boolean downloadPaused;
    private long pausedDownloadBytes, pausedDownloadTotal;
    private File readyApkFile = null;
    private int lastRenderedProgress = -1;
    private long lastProgressRenderTime;
    private long speedSampleTime;
    private long speedSampleBytes;
    private long lastSpeedBytesPerSecond;
    private long resumePollUntil;

    static int searchItemIdForQuery(String query) {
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
    private ProgressBar devProgressBar;
    private TextView devProgressText;
    private long devSpeedSampleTime;
    private long devSpeedSampleBytes;
    private long devSpeedBytesPerSecond;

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
        // Populate with cached update if exists
        updateInfo = YumiUpdateManager.getCachedUpdate();
        if (updateInfo != null) {
            hasUpdateAvailable = updateInfo.isNewerThan(YumiUpdateManager.CURRENT_VERSION);
            readyApkFile = YumiUpdateManager.getDownloadedApk(updateInfo);
        }

        devProgressView = new LinearLayout(context);
        devProgressView.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        devProgressView.setPadding(pad, pad, pad, pad);
        devProgressBar = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        devProgressBar.setMax(100);
        devProgressBar.setProgress(0);
        devProgressView.addView(devProgressBar, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        devProgressText = new TextView(context);
        devProgressText.setTextSize(14);
        devProgressText.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        devProgressText.setPadding(0, AndroidUtilities.dp(6), 0, 0);
        devProgressView.addView(devProgressText, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        devProgressView.setVisibility(View.GONE);

        hero = new UpdateHero(context, getResourceProvider());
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

    private boolean downloadUiAttached = true;
    private final Runnable downloadStatePoll = new Runnable() {
        @Override public void run() {
            if (!canUpdateDownloadUi()) return;
            syncDownloadState();
            if (listView != null && (YumiUpdateManager.getDownloadSnapshot().active
                    || YumiUpdateManager.isDownloading()
                    || android.os.SystemClock.uptimeMillis() < resumePollUntil))
                listView.postDelayed(this, 500);
        }
    };

    @Override
    public void onFragmentDestroy() {
        downloadUiAttached = false;
        cancelDeveloperInstall();
        if (listView != null) listView.removeCallbacks(downloadStatePoll);
        super.onFragmentDestroy();
    }

    private boolean canUpdateDownloadUi() {
        return downloadUiAttached && fragmentView != null && getParentActivity() != null;
    }

    @Override public void onResume() {
        super.onResume();
        downloadUiAttached = true;
        if (actions && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && devInstallNotice == R.string.YumiUpdateInstallPermission
                && getParentActivity() != null && getParentActivity().getPackageManager().canRequestPackageInstalls()) {
            devInstallNotice = 0;
        }
        syncDownloadState();
        if (listView != null) updateList();
        if (listView != null && (YumiUpdateManager.getDownloadSnapshot().active
                || org.telegram.messenger.yumigram.update.YumiUpdateDownloadService
                .hasRestorableDownload(getParentActivity(), updateInfo)
                || !TextUtils.isEmpty(otherDownloadInfo))) {
            resumePollUntil = android.os.SystemClock.uptimeMillis() + 5000;
            listView.post(downloadStatePoll);
        }
    }

    @Override public void onPause() {
        downloadUiAttached = false;
        cancelDeveloperInstall();
        if (listView != null) listView.removeCallbacks(downloadStatePoll);
        speedSampleTime = 0;
        speedSampleBytes = 0;
        lastSpeedBytesPerSecond = 0;
        lastProgressRenderTime = 0;
        super.onPause();
    }

    private void syncDownloadState() {
        if (updateInfo == null) return;
        YumiUpdateManager.DownloadSnapshot state = YumiUpdateManager.getDownloadSnapshot();
        boolean matchesAsset = updateInfo.tagName.equals(state.tag) && updateInfo.sha256.equalsIgnoreCase(state.sha256);
        var pausedAsset = org.telegram.messenger.yumigram.update.YumiUpdateDownloadService.getPausedDownload(getParentActivity());
        if (!state.active && pausedAsset != null
                && (!updateInfo.tagName.equals(pausedAsset.tagName)
                || !updateInfo.sha256.equalsIgnoreCase(pausedAsset.sha256))) {
            otherPausedAsset = pausedAsset;
            YumiUpdateManager.DownloadSnapshot pausedState = YumiUpdateManager.getDownloadSnapshot(pausedAsset);
            int percent = pausedState.total > 0 ? (int) Math.min(100, pausedState.bytes * 100 / pausedState.total) : 0;
            otherDownloadInfo = YumiLocale.formatString("YumiUpdateDifferentPaused",
                    R.string.YumiUpdateDifferentPaused, pausedAsset.tagName, percent,
                    AndroidUtilities.formatFileSize(pausedState.bytes), AndroidUtilities.formatFileSize(pausedState.total));
            downloadProgress = null;
            downloadPaused = false;
            downloadFailed = false;
            verifying = false;
            updateList();
            return;
        }
        otherPausedAsset = null;
        // After a process restart the service restores active jobs automatically, but a
        // manually paused job has no live process state. Reconstruct its progress from the
        // checksum-scoped range files so the screen can show the real paused position.
        if (!state.active && (!state.paused || !matchesAsset)) {
            state = YumiUpdateManager.getDownloadSnapshot(updateInfo);
            matchesAsset = updateInfo.tagName.equals(state.tag) && updateInfo.sha256.equalsIgnoreCase(state.sha256);
        }
        if (!matchesAsset) {
            if (state.active) {
                otherPausedAsset = null;
                int percent = state.total > 0 ? (int) Math.min(100, state.bytes * 100 / state.total) : 0;
                otherDownloadInfo = YumiLocale.formatString("YumiUpdateDifferentDownload",
                        R.string.YumiUpdateDifferentDownload, state.tag, percent,
                        AndroidUtilities.formatFileSize(state.bytes), AndroidUtilities.formatFileSize(state.total));
                // These controls and samples belong to updateInfo. Never leave them
                // attached to a different release that is using the shared service.
                downloadProgress = null;
                downloadPaused = false;
                downloadFailed = false;
                verifying = false;
                pausedDownloadBytes = pausedDownloadTotal = 0;
                speedSampleTime = speedSampleBytes = lastSpeedBytesPerSecond = 0;
                lastRenderedProgress = -1;
                updateList();
            } else {
                otherDownloadInfo = null;
            }
            if (!state.active && !state.paused) {
                downloadProgress = null;
                verifying = false;
                downloadPaused = false;
                downloadFailed = false;
                if (readyApkFile == null) readyApkFile = YumiUpdateManager.getDownloadedApk(updateInfo);
                updateList();
            }
            return;
        }
        otherDownloadInfo = null;
        if (state.active) {
            int percent = state.total > 0 ? (int) Math.min(100, state.bytes * 100 / state.total) : 0;
            long now = android.os.SystemClock.uptimeMillis();
            boolean wasVerifying = verifying;
            boolean wasPaused = downloadPaused;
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
                    ? AndroidUtilities.formatFileSize(lastSpeedBytesPerSecond) + "/" + YumiLocale.getString(R.string.YumiUpdateSeconds) : "…";
            long remaining = lastSpeedBytesPerSecond > 0 && state.total > state.bytes
                    ? (state.total - state.bytes) / lastSpeedBytesPerSecond : -1;
            String eta = remaining >= 0 ? " · ≈ " + org.telegram.messenger.LocaleController.formatDuration(
                    (int) Math.min(Integer.MAX_VALUE, remaining)) : "";
            downloadPaused = false;
            downloadFailed = false;
            pausedDownloadBytes = pausedDownloadTotal = 0;
            verifying = state.verifying;
            downloadProgress = percent + "%   ·   " + AndroidUtilities.formatFileSize(state.bytes)
                    + " / " + AndroidUtilities.formatFileSize(state.total) + "   ·   " + speed + eta;
            boolean renderProgress = percent != lastRenderedProgress || lastProgressRenderTime == 0
                    || now - lastProgressRenderTime >= 500
                    || wasVerifying != verifying || wasPaused;
            if (renderProgress) {
                if (hero != null) hero.progress(downloadProgress, percent);
                lastRenderedProgress = percent;
                lastProgressRenderTime = now;
                updateList();
            }
        } else if (state.paused) {
            downloadProgress = null;
            verifying = false;
            downloadPaused = true;
            downloadFailed = org.telegram.messenger.yumigram.update.YumiUpdateDownloadService
                    .hasFailedDownload(getParentActivity(), updateInfo);
            pausedDownloadBytes = state.bytes;
            pausedDownloadTotal = state.total;
            updateList();
        } else {
            downloadProgress = null;
            verifying = false;
            downloadPaused = false;
            downloadFailed = false;
            pausedDownloadBytes = pausedDownloadTotal = 0;
            if (readyApkFile == null || !readyApkFile.exists())
                readyApkFile = YumiUpdateManager.getDownloadedApk(updateInfo);
            updateList();
        }
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        addTideSeam(items);
        if (actions) {
            fillActions(items);
            return;
        }
        boolean available = Boolean.TRUE.equals(hasUpdateAvailable);
        boolean ready = available && readyApkFile != null && readyApkFile.isFile();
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
        int pausedPercent = pausedDownloadTotal > 0
                ? (int) Math.min(100, pausedDownloadBytes * 100 / pausedDownloadTotal) : 0;
        String pausedInfo = downloadPaused && pausedDownloadTotal > 0
                ? YumiLocale.formatString("YumiUpdatePausedProgress", R.string.YumiUpdatePausedProgress,
                AndroidUtilities.formatFileSize(pausedDownloadBytes),
                AndroidUtilities.formatFileSize(pausedDownloadTotal), pausedPercent) : null;
        hero.bind(state, YumiLocale.getString(title), version + "  ·  arm64-v8a",
                verifying ? null : downloadProgress != null ? downloadProgress : pausedInfo,
                downloadPaused ? pausedPercent : lastRenderedProgress);
        items.add(UItem.asCustom(hero));
        if (!TextUtils.isEmpty(otherDownloadInfo)) items.add(UItem.asShadow(otherDownloadInfo));
        if (otherPausedAsset != null) {
            items.add(UItem.asButton(ID_CANCEL_OTHER_DOWNLOAD, R.drawable.msg_cancel,
                    YumiLocale.getString(R.string.YumiUpdateCancelDownload), otherPausedAsset.tagName).red());
        }

        // 3. Action Section: Check button
        String checkTitle = isChecking ? YumiLocale.getString(R.string.YumiUpdateChecking)
                : YumiLocale.getString(failed || downloadFailed ? R.string.YumiUpdateRetry : R.string.YumiUpdateCheckButton);
        if (downloadProgress == null && !downloadPaused && TextUtils.isEmpty(otherDownloadInfo)) {
            UItem check = UItem.asButton(ID_CHECK_NOW, R.drawable.msg_download_settings, checkTitle);
            // Installation/download is the primary action when a newer release exists.
            items.add(available ? check : check.accent());
        }

        // 4. Update status & Release Details
        if (hasUpdateAvailable != null && updateInfo != null) {
            items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiUpdateCardHeader)));

            if (hasUpdateAvailable) {
                if (updateInfo.apkSize > 0) {
                    String published = formatPublishedDate(updateInfo.publishedAt);
                    String size = AndroidUtilities.formatFileSize(updateInfo.apkSize);
                    items.add(UItem.asShadow(TextUtils.isEmpty(published)
                            ? YumiLocale.formatString("YumiUpdateAssetSize", R.string.YumiUpdateAssetSize, size)
                            : YumiLocale.formatString("YumiUpdateReleaseMetadata", R.string.YumiUpdateReleaseMetadata,
                                    published, size)));
                }
                String buttonText;
                if (ready) {
                    buttonText = YumiLocale.getString(R.string.YumiUpdateInstallNow);
                } else if (downloadPaused) {
                    buttonText = YumiLocale.getString(R.string.YumiUpdateResumeDownload);
                } else if (downloadProgress != null) {
                    buttonText = downloadProgress;
                } else {
                    String sizeStr = updateInfo.apkSize > 0 ? AndroidUtilities.formatFileSize(updateInfo.apkSize) : "arm64";
                    buttonText = YumiLocale.formatString("YumiUpdateDownloadInstall", R.string.YumiUpdateDownloadInstall, sizeStr);
                }

                if (downloadProgress == null && TextUtils.isEmpty(otherDownloadInfo))
                    items.add(UItem.asButton(ID_DOWNLOAD_INSTALL, R.drawable.msg_download, buttonText, updateInfo.tagName).accent());
                if (downloadProgress != null) {
                    if (!verifying) {
                        items.add(UItem.asButton(ID_PAUSE_DOWNLOAD, R.drawable.ic_pause,
                                YumiLocale.getString(R.string.YumiUpdatePauseDownload)));
                    }
                    items.add(UItem.asButton(ID_CANCEL_DOWNLOAD, R.drawable.msg_cancel, YumiLocale.getString(R.string.YumiUpdateCancelDownload)).red());
                } else if (downloadPaused) {
                    items.add(UItem.asButton(ID_CANCEL_DOWNLOAD, R.drawable.msg_cancel, YumiLocale.getString(R.string.YumiUpdateCancelDownload)).red());
                }

                if (!TextUtils.isEmpty(updateInfo.changelog)) {
                    items.add(UItem.asHeader(YumiLocale.formatString("YumiUpdateChangelog", R.string.YumiUpdateChangelog, updateInfo.tagName)));
                    items.add(UItem.asShadow(updateInfo.changelog));
                }
            } else {
                items.add(UItem.asShadow(YumiLocale.formatString("YumiUpdateLatestInfo", R.string.YumiUpdateLatestInfo, YumiUpdateManager.CURRENT_VERSION)));
                // A saved partial download can outlive an app update (for example,
                // when the APK was installed outside this screen). It is no longer
                // eligible for resume, but must remain cancellable so it cannot
                // reserve the shared downloader and block another release.
                if (downloadPaused) {
                    if (pausedDownloadTotal > 0) {
                        items.add(UItem.asShadow(YumiLocale.formatString("YumiUpdatePausedProgress",
                                R.string.YumiUpdatePausedProgress,
                                AndroidUtilities.formatFileSize(pausedDownloadBytes),
                                AndroidUtilities.formatFileSize(pausedDownloadTotal), pausedPercent)));
                    }
                    items.add(UItem.asButton(ID_CANCEL_DOWNLOAD, R.drawable.msg_cancel,
                            YumiLocale.getString(R.string.YumiUpdateCancelDownload)).red());
                }
            }
        }

        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiUpdateChannel)));
        items.add(UItem.asCheck(ID_AUTO_CHECK, YumiLocale.getString(R.string.YumiUpdateAutoCheck))
                .setChecked(YumiConfig.isAutoCheckUpdatesEnabled())
                .setValue(YumiLocale.getString(R.string.YumiUpdateAutoCheckInfo)));
        items.add(UItem.asButton(ID_RELEASE_HISTORY, R.drawable.msg_recent, YumiLocale.getString(R.string.YumiUpdateHistory)));
        items.add(UItem.asButton(ID_OPEN_PATCH, R.drawable.msg_download, YumiLocale.getString(R.string.YumiPatchTitle)));

        items.add(UItem.asButton(ID_ACTIONS, R.drawable.msg_download_settings, YumiLocale.getString(R.string.YumiActionsTitle)));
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
        items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiActionsInfo)));
        String tokenState = TextUtils.isEmpty(YumiDevUpdateManager.getToken()) ? YumiLocale.getString(R.string.YumiActionsToken) : YumiLocale.getString(R.string.YumiActionsConfigured);
        items.add(UItem.asButton(ID_DEV_TOKEN, R.drawable.msg_download_settings, tokenState));
        boolean verifyingInstall = devInstallTimeout != null;
        String devTitle;
        if (verifyingInstall) {
            devTitle = YumiLocale.getString(R.string.YumiUpdateVerify);
        } else if (devRun == null || devApk == null || !devApk.isAvailable()) {
            devTitle = YumiLocale.getString(R.string.YumiActionsInstall);
        } else {
            devTitle = YumiLocale.getString(R.string.YumiUpdateInstallNow)
                    + " (" + devRun.sha.substring(0, Math.min(7, devRun.sha.length())) + ")";
        }
        items.add(UItem.asButton(ID_DEV_INSTALL, R.drawable.msg_download, devTitle).accent().setEnabled(!verifyingInstall));
        if (devRun != null) items.add(UItem.asShadow(YumiLocale.formatString("YumiActionsBuildMetadata",
                R.string.YumiActionsBuildMetadata, devRun.branch, devRun.sha, devRun.createdAt,
                AndroidUtilities.formatFileSize(devRun.size))));
        if (devInstallNotice != 0) {
            items.add(UItem.asShadow(YumiLocale.getString(devInstallNotice)));
        }
        if (devProgressView != null && devProgressView.getVisibility() == View.VISIBLE) {
            items.add(UItem.asCustom(devProgressView));
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        switch (item.id) {
            case ID_ACTIONS:
                YumiUpdateActivity dev = new YumiUpdateActivity();
                dev.actions = true;
                presentFragment(dev);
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
                if (readyApkFile != null && readyApkFile.exists()) {
                    YumiUpdateManager.installApk(getParentActivity(), readyApkFile);
                    return;
                }

                if (isChecking || updateInfo == null || YumiUpdateManager.isDownloading()) {
                    return;
                }

                failed = verifying = false;
                downloadFailed = false;
                downloadProgress = "0%";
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
                    boolean started = YumiUpdateDownloadService.start(getParentActivity(), updateInfo);
                    if (!started) {
                        downloadProgress = null;
                        syncDownloadState();
                        if (!TextUtils.isEmpty(otherDownloadInfo)) {
                            BulletinFactory.of(this).createSimpleBulletin(R.raw.chats_infotip, otherDownloadInfo).show();
                            if (listView != null) {
                                listView.removeCallbacks(downloadStatePoll);
                                listView.post(downloadStatePoll);
                            }
                        }
                        return;
                    }
                    if (listView != null) listView.post(downloadStatePoll);
                } catch (RuntimeException error) {
                    downloadProgress = null;
                    failed = true;
                    updateList();
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.error,
                            YumiLocale.getString(R.string.YumiUpdateFailed)).show();
                }
                break;

            case ID_PAUSE_DOWNLOAD:
                YumiUpdateManager.pauseDownload(updateInfo);
                break;

            case ID_CANCEL_DOWNLOAD:
                YumiUpdateDownloadService.cancel(getParentActivity(), updateInfo);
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
                YumiUpdateManager.UpdateInfo paused = otherPausedAsset;
                if (paused == null) return;
                YumiUpdateDownloadService.cancel(getParentActivity(), paused);
                otherPausedAsset = null;
                otherDownloadInfo = null;
                syncDownloadState();
                updateList();
                break;

            case ID_DEV_TOKEN:
                Context ctx = getParentActivity();
                EditTextBoldCursor input = new EditTextBoldCursor(ctx);
                input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                input.setHint("ghp_...");
                input.setSingleLine(true);
                input.setSaveEnabled(false);
                new AlertDialog.Builder(ctx)
                        .setTitle(YumiLocale.getString(R.string.YumiActionsTokenTitle))
                        .setMessage(YumiLocale.getString(R.string.YumiActionsSecure))
                        .setView(input)
                        .setPositiveButton(YumiLocale.getString(R.string.Save), (dialog, which) -> {
                            if (!YumiDevUpdateManager.setToken(input.getText().toString())) {
                                showDialog(new AlertDialog.Builder(getParentActivity())
                                        .setMessage(YumiLocale.getString(R.string.YumiActionsTokenInvalid))
                                        .setPositiveButton(YumiLocale.getString(R.string.OK), null).create());
                                return;
                            }
                            updateList();
                        })
                        .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                        .show();
                break;

            case ID_DEV_INSTALL:
                if (devInstallTimeout != null) return;
                if (devApk != null && devApk.isAvailable()) {
                    startDeveloperInstall(devApk);
                    return;
                }
                if (TextUtils.isEmpty(YumiDevUpdateManager.getToken())) {
                    BulletinFactory.of(YumiUpdateActivity.this).createSimpleBulletin(
                            R.raw.error,
                            YumiLocale.getString(R.string.YumiActionsToken)
                    ).show();
                    return;
                }
                if (devProgressView.getVisibility() == View.VISIBLE) return;
                devApk = null;
                devInstallNotice = 0;
                devProgressView.setVisibility(View.VISIBLE);
                devProgressBar.setProgress(0);
                devProgressText.setText(YumiLocale.getString(R.string.YumiActionsLookup));
                updateList();
                lookupDeveloperRun(new WeakReference<>(this));
                break;
        }
    }

    private static void checkForStableUpdate(WeakReference<YumiUpdateActivity> activityRef) {
        YumiUpdateManager.checkUpdate(true, new YumiUpdateManager.CheckCallback() {
                    @Override
                    public void onSuccess(YumiUpdateManager.UpdateInfo update, boolean hasUpdate) {
                        YumiUpdateActivity activity = activityRef.get();
                        if (activity == null) return;
                        activity.isChecking = false;
                        activity.readyApkFile = null;
                        activity.updateInfo = update;
                        activity.hasUpdateAvailable = hasUpdate;
                        activity.syncDownloadState();
                        if (activity.canUpdateDownloadUi()) {
                            if (!TextUtils.isEmpty(activity.otherDownloadInfo) && activity.listView != null)
                                activity.listView.post(activity.downloadStatePoll);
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

    private static void lookupDeveloperRun(WeakReference<YumiUpdateActivity> activityRef) {
        YumiDevUpdateManager.latestSuccessfulRun(new YumiDevUpdateManager.RunCallback() {
                    @Override
                    public void onSuccess(YumiDevUpdateManager.RunInfo run) {
                        YumiUpdateActivity activity = activityRef.get();
                        if (activity == null) return;
                        activity.devRun = run;
                        activity.devSpeedSampleTime = 0;
                        activity.devSpeedSampleBytes = 0;
                        activity.devSpeedBytesPerSecond = 0;
                        if (activity.canUpdateDownloadUi()) {
                            activity.devProgressText.setText(run.branch + " · " + run.sha.substring(0, Math.min(7, run.sha.length())));
                            activity.updateList();
                        }
                        downloadDeveloperArtifact(activityRef, run);
                    }

                    @Override
                    public void onError(String error) {
                        YumiUpdateActivity activity = activityRef.get();
                        if (activity == null) return;
                        if (activity.devProgressView != null) activity.devProgressView.setVisibility(View.GONE);
                        if (!activity.canUpdateDownloadUi()) return;
                        activity.updateList();
                        activity.showDeveloperUpdateError(error);
                    }
                });
    }

    private static void downloadDeveloperArtifact(WeakReference<YumiUpdateActivity> activityRef, YumiDevUpdateManager.RunInfo run) {
        YumiDevUpdateManager.installLatestRun(run, new YumiDevUpdateManager.DownloadCallback() {
            @Override
            public void onProgress(int percent, long downloaded, long total) {
                YumiUpdateActivity activity = activityRef.get();
                if (activity == null || !activity.canUpdateDownloadUi()
                        || activity.devProgressView == null || activity.devProgressText == null || activity.devProgressBar == null) return;
                activity.devProgressBar.setProgress(percent);
                long now = android.os.SystemClock.uptimeMillis();
                if (activity.devSpeedSampleTime == 0 || now - activity.devSpeedSampleTime >= 1000) {
                    long elapsed = activity.devSpeedSampleTime == 0 ? 0 : now - activity.devSpeedSampleTime;
                    if (elapsed > 0) {
                        activity.devSpeedBytesPerSecond = downloaded >= activity.devSpeedSampleBytes
                                ? (downloaded - activity.devSpeedSampleBytes) * 1000L / elapsed : 0;
                    }
                    activity.devSpeedSampleTime = now;
                    activity.devSpeedSampleBytes = downloaded;
                }
                String speed = activity.devSpeedBytesPerSecond > 0
                        ? AndroidUtilities.formatFileSize(activity.devSpeedBytesPerSecond) + "/"
                        + YumiLocale.getString(R.string.YumiUpdateSeconds) : "…";
                long remaining = activity.devSpeedBytesPerSecond > 0 && total > downloaded
                        ? (total - downloaded) / activity.devSpeedBytesPerSecond : -1;
                String eta = remaining >= 0 ? " · ≈ " + org.telegram.messenger.LocaleController.formatDuration(
                        (int) Math.min(Integer.MAX_VALUE, remaining)) : "";
                activity.devProgressText.setText(percent + "%  " + AndroidUtilities.formatFileSize(downloaded)
                        + " / " + AndroidUtilities.formatFileSize(total) + "  ·  " + speed + eta);
            }

            @Override
            public void onSuccess(YumiDevUpdateManager.VerifiedArtifact apk) {
                YumiUpdateActivity activity = activityRef.get();
                if (activity == null) return;
                activity.devApk = apk;
                activity.devInstallNotice = 0;
                if (activity.devProgressView != null) activity.devProgressView.setVisibility(View.GONE);
                if (!activity.canUpdateDownloadUi()) return;
                activity.updateList();
                activity.startDeveloperInstall(apk);
            }

            @Override
            public void onError(String error) {
                YumiUpdateActivity activity = activityRef.get();
                if (activity == null) return;
                if (activity.devProgressView != null) activity.devProgressView.setVisibility(View.GONE);
                if (!activity.canUpdateDownloadUi()) return;
                activity.updateList();
                activity.showDeveloperUpdateError(error);
            }
        });
    }

    private void cancelDeveloperInstall() {
        if (devInstallTimeout == null) return;
        AndroidUtilities.cancelRunOnUIThread(devInstallTimeout);
        devInstallTimeout = null;
    }

    private void startDeveloperInstall(YumiDevUpdateManager.VerifiedArtifact apk) {
        if (!canUpdateDownloadUi() || devInstallTimeout != null || devApk != apk) return;
        final long deadline = android.os.SystemClock.uptimeMillis() + DEV_INSTALL_TIMEOUT_MS;
        final WeakReference<YumiUpdateActivity> activityRef = new WeakReference<>(this);
        final Runnable token = new Runnable() {
            @Override public void run() {
                YumiUpdateActivity activity = activityRef.get();
                if (activity == null || activity.devInstallTimeout != this) return;
                activity.cancelDeveloperInstall();
                if (!activity.canUpdateDownloadUi()) return;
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
            return activity != null && activity.canUpdateDownloadUi()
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
