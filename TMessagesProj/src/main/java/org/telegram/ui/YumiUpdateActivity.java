package org.telegram.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.messenger.yumigram.update.YumiDevUpdateManager;
import org.telegram.messenger.yumigram.update.YumiUpdateManager;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.io.File;
import java.util.ArrayList;

/**
 * Dedicated Auto-Update & Releases Screen for Yumigram.
 * Shows current version, checks GitHub releases for green builds,
 * downloads arm64-v8a APK with live progress, and triggers system installer.
 */
public class YumiUpdateActivity extends UniversalFragment {

    private static final int ID_AUTO_CHECK = 1;
    private static final int ID_CHECK_NOW = 2;
    private static final int ID_DOWNLOAD_INSTALL = 3;
    private static final int ID_DEV_TOKEN = 4;
    private static final int ID_DEV_INSTALL = 5;

    private boolean isChecking = false;
    private YumiUpdateManager.UpdateInfo updateInfo;
    private Boolean hasUpdateAvailable = null;
    private String downloadProgress = null;
    private File readyApkFile = null;
    private int lastRenderedProgress = -1;
    private long lastProgressRenderTime;

    private YumiDevUpdateManager.RunInfo devRun;
    private File devApk;
    private LinearLayout devProgressView;
    private ProgressBar devProgressBar;
    private TextView devProgressText;

    @Override
    protected CharSequence getTitle() {
        return YumiLocale.getString(R.string.YumiMenuUpdate);
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        listView.setSections();
        listView.setSectionsDrawBackground(true);

        // Populate with cached update if exists
        updateInfo = YumiUpdateManager.getCachedUpdate();
        if (updateInfo != null) {
            hasUpdateAvailable = updateInfo.isNewerThan(YumiUpdateManager.CURRENT_VERSION);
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
        // 1. Header Top View
        String subtitle = "Current: " + YumiUpdateManager.CURRENT_VERSION + " (arm64-v8a)";
        items.add(UItem.asTopView(YumiLocale.getString(R.string.YumiMenuUpdate), subtitle, "RestrictedEmoji", "🚀"));

        // 2. Settings Section
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiMenuUpdate)));
        items.add(UItem.asCheck(ID_AUTO_CHECK, YumiLocale.getString(R.string.YumiUpdateAutoCheck)).setChecked(YumiConfig.isAutoCheckUpdatesEnabled()));
        items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiUpdateAutoCheckInfo)));

        // 3. Action Section: Check button
        String checkTitle = isChecking ? YumiLocale.getString(R.string.YumiUpdateChecking) : YumiLocale.getString(R.string.YumiUpdateCheckButton);
        items.add(UItem.asButton(ID_CHECK_NOW, R.drawable.msg_download_settings, checkTitle));

        // 4. Update status & Release Details
        if (hasUpdateAvailable != null && updateInfo != null) {
            items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiUpdateCardHeader)));

            if (hasUpdateAvailable) {
                String buttonText;
                if (readyApkFile != null && readyApkFile.exists()) {
                    buttonText = YumiLocale.getString(R.string.YumiUpdateInstallNow);
                } else if (downloadProgress != null) {
                    buttonText = downloadProgress;
                } else {
                    String sizeStr = updateInfo.apkSize > 0 ? AndroidUtilities.formatFileSize(updateInfo.apkSize) : "arm64";
                    buttonText = YumiLocale.formatString("YumiUpdateDownloadInstall", R.string.YumiUpdateDownloadInstall, sizeStr);
                }

                items.add(UItem.asButton(ID_DOWNLOAD_INSTALL, R.drawable.msg_download, buttonText, updateInfo.tagName));

                if (!TextUtils.isEmpty(updateInfo.changelog)) {
                    items.add(UItem.asHeader(YumiLocale.formatString("YumiUpdateChangelog", R.string.YumiUpdateChangelog, updateInfo.tagName)));
                    items.add(UItem.asShadow(updateInfo.changelog));
                }
            } else {
                items.add(UItem.asShadow(YumiLocale.formatString("YumiUpdateLatestInfo", R.string.YumiUpdateLatestInfo, YumiUpdateManager.CURRENT_VERSION)));
            }
        }

        // 5. Developer builds — GitHub token + latest Actions artifact, no release needed.
        items.add(UItem.asHeader("Developer builds"));
        items.add(UItem.asShadow("Authorize with a GitHub token to install the latest successful Actions APK directly, without publishing a release."));
        String tokenState = TextUtils.isEmpty(YumiDevUpdateManager.getToken()) ? "Set GitHub token" : "GitHub token configured";
        items.add(UItem.asButton(ID_DEV_TOKEN, R.drawable.msg_download_settings, tokenState));
        String devTitle = devRun == null
                ? "Install latest CI APK"
                : "Install CI APK (" + devRun.sha.substring(0, Math.min(7, devRun.sha.length())) + ")";
        items.add(UItem.asButton(ID_DEV_INSTALL, R.drawable.msg_download, devTitle));
        if (devProgressView != null && devProgressView.getVisibility() == View.VISIBLE) {
            items.add(UItem.asCustom(devProgressView));
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        switch (item.id) {
            case ID_AUTO_CHECK:
                boolean auto = !YumiConfig.isAutoCheckUpdatesEnabled();
                YumiConfig.setAutoCheckUpdatesEnabled(auto);
                updateList();
                break;

            case ID_CHECK_NOW:
                if (isChecking) {
                    return;
                }
                isChecking = true;
                updateList();

                YumiUpdateManager.checkUpdate(true, new YumiUpdateManager.CheckCallback() {
                    @Override
                    public void onSuccess(YumiUpdateManager.UpdateInfo update, boolean hasUpdate) {
                        isChecking = false;
                        updateInfo = update;
                        hasUpdateAvailable = hasUpdate;
                        updateList();

                        if (hasUpdate) {
                            BulletinFactory.of(YumiUpdateActivity.this).createSimpleBulletin(
                                    R.raw.chats_infotip,
                                    YumiLocale.formatString("YumiUpdateAvailableDetails", R.string.YumiUpdateAvailableDetails, update.tagName)
                            ).show();
                        } else {
                            BulletinFactory.of(YumiUpdateActivity.this).createSimpleBulletin(
                                    R.raw.chats_infotip,
                                    YumiLocale.getString(R.string.YumiUpdateLatest)
                            ).show();
                        }
                    }

                    @Override
                    public void onError(String error) {
                        isChecking = false;
                        updateList();

                        BulletinFactory.of(YumiUpdateActivity.this).createSimpleBulletin(
                                R.raw.error,
                                YumiLocale.formatString("YumiUpdateError", R.string.YumiUpdateError, error)
                        ).show();
                    }
                });
                break;

            case ID_DOWNLOAD_INSTALL:
                if (readyApkFile != null && readyApkFile.exists()) {
                    YumiUpdateManager.installApk(getParentActivity(), readyApkFile);
                    return;
                }

                if (updateInfo == null || YumiUpdateManager.isDownloading()) {
                    return;
                }

                downloadProgress = "⏳ 0%...";
                lastRenderedProgress = -1;
                lastProgressRenderTime = 0;
                updateList();

                YumiUpdateManager.downloadApk(updateInfo, new YumiUpdateManager.DownloadCallback() {
                    @Override
                    public void onProgress(int percent, long downloadedBytes, long totalBytes) {
                        long now = android.os.SystemClock.uptimeMillis();
                        if (percent != 100 && percent - lastRenderedProgress < 5 && now - lastProgressRenderTime < 1000) {
                            return;
                        }
                        lastRenderedProgress = percent;
                        lastProgressRenderTime = now;
                        String dlStr = AndroidUtilities.formatFileSize(downloadedBytes);
                        String totStr = AndroidUtilities.formatFileSize(totalBytes);
                        downloadProgress = YumiLocale.formatString("YumiUpdateDownloading", R.string.YumiUpdateDownloading, percent, dlStr, totStr);
                        updateList();
                    }

                    @Override
                    public void onSuccess(File apkFile) {
                        downloadProgress = null;
                        readyApkFile = apkFile;
                        updateList();

                        BulletinFactory.of(YumiUpdateActivity.this).createSimpleBulletin(
                                R.raw.chats_infotip,
                                YumiLocale.getString(R.string.YumiUpdateInstallNow)
                        ).show();

                        YumiUpdateManager.installApk(getParentActivity(), apkFile);
                    }

                    @Override
                    public void onError(String error) {
                        downloadProgress = null;
                        updateList();

                        BulletinFactory.of(YumiUpdateActivity.this).createSimpleBulletin(
                                R.raw.error,
                                YumiLocale.formatString("YumiUpdateError", R.string.YumiUpdateError, error)
                        ).show();
                    }
                });
                break;

            case ID_DEV_TOKEN:
                Context ctx = getParentActivity();
                EditTextBoldCursor input = new EditTextBoldCursor(ctx);
                input.setHint("ghp_...");
                input.setSingleLine(true);
                input.setText(YumiDevUpdateManager.getToken());
                input.setSelection(input.length());
                new AlertDialog.Builder(ctx)
                        .setTitle("GitHub token")
                        .setMessage("Personal access token with repo/actions read access. Stored only on this device.")
                        .setView(input)
                        .setPositiveButton("Save", (dialog, which) -> {
                            YumiDevUpdateManager.setToken(input.getText().toString());
                            updateList();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
                break;

            case ID_DEV_INSTALL:
                if (devApk != null && devApk.exists()) {
                    YumiDevUpdateManager.install(getParentActivity(), devApk);
                    return;
                }
                if (TextUtils.isEmpty(YumiDevUpdateManager.getToken())) {
                    BulletinFactory.of(YumiUpdateActivity.this).createSimpleBulletin(
                            R.raw.error,
                            "Set a GitHub token first"
                    ).show();
                    return;
                }
                devProgressView.setVisibility(View.VISIBLE);
                devProgressBar.setProgress(0);
                devProgressText.setText("Looking for the latest successful CI run...");
                updateList();
                YumiDevUpdateManager.latestSuccessfulRun(new YumiDevUpdateManager.RunCallback() {
                    @Override
                    public void onSuccess(YumiDevUpdateManager.RunInfo run) {
                        devRun = run;
                        devProgressText.setText("Downloading APK from run " + run.id + "...");
                        YumiDevUpdateManager.installLatestRun(run, new YumiDevUpdateManager.DownloadCallback() {
                            @Override
                            public void onProgress(int percent, long downloaded, long total) {
                                devProgressBar.setProgress(percent);
                                devProgressText.setText(percent + "%  " +
                                        AndroidUtilities.formatFileSize(downloaded) + " / " + AndroidUtilities.formatFileSize(total));
                            }

                            @Override
                            public void onSuccess(File apk) {
                                devProgressText.setText("Installing...");
                                devApk = apk;
                                YumiDevUpdateManager.install(getParentActivity(), apk);
                            }

                            @Override
                            public void onError(String error) {
                                devProgressView.setVisibility(View.GONE);
                                updateList();
                                BulletinFactory.of(YumiUpdateActivity.this).createSimpleBulletin(
                                        R.raw.error,
                                        "Dev update failed: " + error
                                ).show();
                            }
                        });
                    }

                    @Override
                    public void onError(String error) {
                        devProgressView.setVisibility(View.GONE);
                        updateList();
                        BulletinFactory.of(YumiUpdateActivity.this).createSimpleBulletin(
                                R.raw.error,
                                "Dev update failed: " + error
                        ).show();
                    }
                });
                break;
        }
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
