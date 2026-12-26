package org.telegram.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.view.View;
import android.widget.Toast;
import com.exteragram.messenger.plugins.ui.PluginsInfoActivity;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.yumigram.YumiDiagnostics;
import org.telegram.messenger.yumigram.YumiDiagnostics.Component;
import org.telegram.messenger.yumigram.YumiProcessExitHistory;
import org.telegram.messenger.yumigram.update.YumiUpdateManager;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.ui.Components.yumior.YumiorPageDecoration;

import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

import static org.telegram.messenger.yumigram.util.YumiLocale.getString;

public class YumiDiagnosticsActivity extends UniversalFragment {
    private static final int RECORD = 1, CATEGORY = 2, PERIOD = 3, ERRORS = 4, SDK = 5, EXPORT = 6, CLEAR = 7;
    private static final int SAVE = 5501;
    private String query = "", preview = "", pending;
    private int category, period;
    private boolean errors;
    private int exitRequest;
    private boolean exitRequested, exitReadUnavailable;
    private YumiProcessExitHistory.Result exitHistory;
    private final long[] ages = {604800000L,86400000L,3600000L};

    @Override protected CharSequence getTitle() { return getString(R.string.YumiDiagnosticsTitle); }
    @Override protected boolean useSimpleActionBar() { return true; }
    @Override protected RecyclerListView getListViewForSimpleGlass() { return listView; }
    @Override public boolean isSupportEdgeToEdge() { return true; }
    @Override protected boolean onLongClick(UItem item, View v, int position, float x, float y) { return false; }

    @Override public View createView(Context context) {
        setHasOwnBackground(true);
        // The newly created native search field is closed and empty. Keep
        // category/period/error filters, but reset transient text filtering.
        query = "";
        fragmentView = super.createView(context);
        if (listView.adapter != null) {
            listView.adapter.setYumiTideControlsEnabled(true);
            listView.adapter.setYumiTideGroupedRowsEnabled(true);
        }
        listView.setSections();
        YumiorPageDecoration.flatten(listView);
        final View searchHost = fragmentView;
        simpleActionBar.createMenu().addItem(0,R.drawable.outline_header_search,resourceProvider)
                .setIsSearchField(true).setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                    @Override public void onSearchCollapse() {
                        if (searchHost != fragmentView || isFinished || query.isEmpty()) return;
                        query = "";
                        refresh();
                    }
                    @Override public void onTextChanged(android.widget.EditText value) {
                        if (searchHost != fragmentView || isFinished || simpleActionBar == null
                                || !simpleActionBar.isSearchFieldVisible() || simpleActionBar.getSearchField() != value) return;
                        String next = value.getText().toString().trim().toLowerCase(Locale.ROOT);
                        if (query.equals(next)) return;
                        query = next;
                        refresh();
                    }
                }).setSearchFieldHint(getString(R.string.Search));
        return fragmentView;
    }

    @Override protected boolean useFadeDrawableForActionBar() { return false; }

    @Override protected void onViewCreated(View view) {
        super.onViewCreated(view);
        org.telegram.ui.Components.yumior.YumiorHeaderContinuity.install(simpleActionBar, listView, getResourceProvider());
        org.telegram.ui.Components.yumior.YumiorHeaderContinuity.applyDetailTopViewport(simpleActionBar, listView, mSystemInsets.top);
    }

    @Override public void onInsets(int left, int top, int right, int bottom) {
        super.onInsets(left, top, right, bottom);
        org.telegram.ui.Components.yumior.YumiorHeaderContinuity.applyDetailTopViewport(simpleActionBar, listView, top);
    }

    private String[] components() {
        return new String[]{getString(R.string.YumiLogAll), getString(R.string.YumiLogApp),
                getString(R.string.YumiMenuUpdate), getString(R.string.YumiMenuAI),
                getString(R.string.YumiMusicShort), getString(R.string.YumiSectionPlugins)};
    }

    private String eventName(YumiDiagnostics.Event event) {
        int resource;
        switch (event) {
            case APP_ERROR: resource = R.string.YumiEventAppError; break;
            case FATAL_CRASH: resource = R.string.YumiEventAppCrash; break;
            case SETTINGS_SEARCH_FAILED: resource = R.string.YumiEventSettingsSearchFailed; break;
            case DOWNLOAD_STARTED: resource = R.string.YumiEventDownloadStarted; break;
            case DOWNLOAD_RESUME_ATTEMPTED: resource = R.string.YumiEventDownloadResumeAttempted; break;
            case DOWNLOAD_RANGE_FALLBACK: resource = R.string.YumiEventDownloadRangeFallback; break;
            case CHECK_FAILED: resource = R.string.YumiEventUpdateCheckFailed; break;
            case APK_VERIFIED: resource = R.string.YumiEventApkVerified; break;
            case DOWNLOAD_FAILED: resource = R.string.YumiEventDownloadFailed; break;
            case DOWNLOAD_PAUSED: resource = R.string.YumiEventDownloadPaused; break;
            case RESEARCH_STARTED: resource = R.string.YumiEventResearchStarted; break;
            case RESEARCH_DONE: resource = R.string.YumiEventResearchDone; break;
            case RESEARCH_STOPPED: resource = R.string.YumiEventResearchStopped; break;
            case RESEARCH_FAILED: resource = R.string.YumiEventResearchFailed; break;
            case ANALYSIS_FAILED: resource = R.string.YumiEventAnalysisFailed; break;
            case AI_REQUEST_FAILED: resource = R.string.YumiEventAiRequestFailed; break;
            case EQ_CONNECTED: resource = R.string.YumiEventEqConnected; break;
            case EQ_FAILED: resource = R.string.YumiEventEqFailed; break;
            case TRACK_PLAY_STARTED: resource = R.string.YumiEventTrackPlayStarted; break;
            case TRACK_PLAY_PAUSED: resource = R.string.YumiEventTrackPlayPaused; break;
            case TRACK_PLAY_FAILED: resource = R.string.YumiEventTrackPlayFailed; break;
            case SLEEP_TIMER_STARTED: resource = R.string.YumiEventSleepTimerStarted; break;
            case SLEEP_TIMER_CANCELLED: resource = R.string.YumiEventSleepTimerCancelled; break;
            case SLEEP_TIMER_FINISHED: resource = R.string.YumiEventSleepTimerFinished; break;
            case SLEEP_TIMER_FAILED: resource = R.string.YumiEventSleepTimerFailed; break;
            case PLUGIN_ERROR: resource = R.string.YumiEventPluginError; break;
            default: resource = R.string.YumiLogInfo;
        }
        return getString(resource);
    }

    @Override protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        String[] supportedAbis = Build.SUPPORTED_ABIS;
        String primaryAbi = supportedAbis == null || supportedAbis.length == 0 ? Build.UNKNOWN : supportedAbis[0];
        String system = "Yumigram " + YumiUpdateManager.CURRENT_VERSION + " · " + primaryAbi
                + " · Android " + Build.VERSION.SDK_INT + " · " + YumiDashboard.style();
        items.add(UItem.asShadow(system));
        items.add(UItem.asCheck(RECORD,getString(R.string.YumiLogRecord)).setChecked(YumiDiagnostics.enabled()));
        items.add(UItem.asShadow(getString(R.string.YumiLogPolicy)));
        items.add(UItem.asButton(SDK,R.drawable.plugins_filled,getString(R.string.YumiLogTests)));
        String[] names = components();
        items.add(UItem.asHeader(getString(R.string.YumiLogTitle)));
        items.add(UItem.asButton(CATEGORY,getString(R.string.YumiLogCategory),names[category]));
        items.add(UItem.asButton(PERIOD,getString(R.string.YumiLogPeriod),periods()[period]));
        items.add(UItem.asCheck(ERRORS,getString(R.string.YumiLogErrors)).setChecked(errors));
        items.add(UItem.asButton(EXPORT,R.drawable.msg_download,getString(R.string.YumiLogPreview)));
        items.add(UItem.asButton(CLEAR,R.drawable.msg_delete,getString(R.string.YumiLogClear)));
        var rows = YumiDiagnostics.snapshot();
        long reportTime = System.currentTimeMillis();
        long cutoff = reportTime - ages[period];
        Locale locale = org.telegram.messenger.LocaleController.getInstance().getCurrentLocale();
        DateFormat format = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM,
                locale == null ? Locale.getDefault() : locale);
        StringBuilder report = new StringBuilder(system);
        report.append("\n\n").append(org.telegram.messenger.yumigram.util.YumiLocale.formatString(
                "YumiLogReportFilters", R.string.YumiLogReportFilters,
                names[category], periods()[period], getString(errors ? R.string.YumiLogErrors : R.string.YumiLogAll)));
        report.append("\n").append(org.telegram.messenger.yumigram.util.YumiLocale.formatString(
                "YumiLogReportInterval", R.string.YumiLogReportInterval,
                format.format(new Date(cutoff)), format.format(new Date(reportTime))));
        if (!query.isEmpty()) report.append("\n").append(getString(R.string.YumiLogReportSearch));
        int found = 0;
        for (int i = rows.size()-1; i >= 0; i--) {
            var row = rows.get(i);
            // Former view-once export diagnostics are not a live feature.
            // Keep persisted historical data untouched, but do not display it.
            if (row.event.component == Component.MEDIA) continue;
            int group = row.event.component.ordinal()+1;
            if (row.time < cutoff || errors && !row.event.error || category != 0 && category != group) continue;
            String line = format.format(new Date(row.time)) + " · " + names[group] + "\n"
                    + getString(row.event.error ? R.string.YumiLogError : R.string.YumiLogInfo) + " · " + eventName(row.event);
            String details = row.event == YumiDiagnostics.Event.FATAL_CRASH
                    ? YumiDiagnostics.crashDetails(row.time) : "";
            String trace = details.isEmpty() ? "" : getString(R.string.YumiLogCrashTrace) + "\n" + details;
            if (!(line + "\n" + trace).toLowerCase(Locale.ROOT).contains(query)) continue;
            // Keep the overview readable; full sanitized stack frames remain
            // available in the exact report and searchable by the existing filter.
            String summary = eventName(row.event) + "\n" + format.format(new Date(row.time))
                    + " · " + names[group] + " · " + getString(row.event.error ? R.string.YumiLogError : R.string.YumiLogInfo);
            items.add(UItem.asShadow(summary));
            report.append("\n\n").append(line);
            if (!trace.isEmpty()) {
                if (!query.isEmpty() && trace.toLowerCase(Locale.ROOT).contains(query)) items.add(UItem.asShadow(trace));
                report.append("\n").append(trace);
            }
            found++;
        }
        if (found == 0) items.add(UItem.asShadow(getString(R.string.NoResult)));
        report.append("\n\n").append(org.telegram.messenger.yumigram.util.YumiLocale.formatString(
                "YumiLogReportCount", R.string.YumiLogReportCount, found));
        appendExitHistory(items, report, format, cutoff);
        preview = report.toString();
    }

    private String[] periods() { return new String[]{getString(R.string.YumiLogWeek), getString(R.string.YumiLogDay), getString(R.string.YumiLogHour)}; }
    private void appendExitHistory(ArrayList<UItem> items, StringBuilder report, DateFormat format, long cutoff) {
        if (!YumiDiagnostics.enabled() || category != 0 && category != Component.APP.ordinal() + 1) return;
        String title = getString(R.string.YumiLogOsExitTitle);
        items.add(UItem.asHeader(title));
        report.append("\n\n").append(title);
        String policy = getString(R.string.YumiLogOsExitPolicy);
        items.add(UItem.asShadow(policy));
        report.append("\n").append(policy);
        if (exitHistory == null) {
            String status = getString(exitReadUnavailable ? R.string.YumiLogOsExitUnavailable : R.string.Loading);
            items.add(UItem.asShadow(status));
            report.append("\n").append(status);
            return;
        }
        if (exitHistory.state != YumiProcessExitHistory.State.AVAILABLE) {
            String status = getString(exitHistory.state == YumiProcessExitHistory.State.UNSUPPORTED
                    ? R.string.YumiLogOsExitUnsupported : R.string.YumiLogOsExitUnavailable);
            items.add(UItem.asShadow(status));
            report.append("\n").append(status);
            return;
        }
        int matches = 0;
        for (YumiProcessExitHistory.Exit exit : exitHistory.exits) {
            if (exit.time < cutoff || errors && !exit.isError()) continue;
            int label = switch (exit.kind) {
                case JAVA_CRASH -> R.string.YumiLogOsJavaCrash;
                case NATIVE_CRASH -> R.string.YumiLogOsNativeCrash;
                case ANR -> R.string.YumiLogOsAnr;
                case LOW_MEMORY -> R.string.YumiLogOsLowMemory;
                case SIGNALED -> R.string.YumiLogOsSignaled;
                case INIT_FAILURE -> R.string.YumiLogOsInitFailure;
                case SYSTEM_EXIT -> R.string.YumiLogOsSystemExit;
                default -> R.string.YumiLogOsOtherExit;
            };
            String line = format.format(new Date(exit.time)) + " · " + getString(label) + " (" + exit.reason + ")"
                    + "\n" + exitScalarDetails(exit);
            if (!line.toLowerCase(Locale.ROOT).contains(query)) continue;
            items.add(UItem.asShadow(line));
            report.append("\n").append(line);
            matches++;
        }
        if (matches == 0) {
            String none = getString(R.string.NoResult);
            items.add(UItem.asShadow(none));
            report.append("\n").append(none);
        }
    }

    private String exitScalarDetails(YumiProcessExitHistory.Exit exit) {
        String missing = getString(R.string.YumiLogOsMetricUnavailable);
        String memory = org.telegram.messenger.yumigram.util.YumiLocale.formatString("YumiLogOsLastSample",
                R.string.YumiLogOsLastSample,
                exit.pssKiB >= 0 ? AndroidUtilities.formatFileSize(exit.pssKiB * 1024L) : missing,
                exit.rssKiB >= 0 ? AndroidUtilities.formatFileSize(exit.rssKiB * 1024L) : missing);
        String importance = org.telegram.messenger.yumigram.util.YumiLocale.formatString("YumiLogOsImportance",
                R.string.YumiLogOsImportance, exit.importance >= 0 ? Integer.toString(exit.importance) : missing);
        String result = memory + "\n" + importance;
        String status = exit.status >= 0 ? Integer.toString(exit.status) : missing;
        if (exit.statusKind == YumiProcessExitHistory.StatusKind.EXIT_CODE) {
            result += " · " + org.telegram.messenger.yumigram.util.YumiLocale.formatString("YumiLogOsExitCode",
                    R.string.YumiLogOsExitCode, status);
        } else if (exit.statusKind == YumiProcessExitHistory.StatusKind.SIGNAL) {
            result += " · " + org.telegram.messenger.yumigram.util.YumiLocale.formatString("YumiLogOsSignalNumber",
                    R.string.YumiLogOsSignalNumber, status);
        }
        return result;
    }

    private void loadExitHistory() {
        if (!YumiDiagnostics.enabled()) {
            exitRequest++;
            exitRequested = false;
            exitReadUnavailable = false;
            exitHistory = null;
            return;
        }
        if (isFinished || isPaused() || exitRequested || getContext() == null) return;
        Context context = getContext().getApplicationContext();
        final int request = ++exitRequest;
        exitRequested = true;
        exitReadUnavailable = false;
        WeakReference<YumiDiagnosticsActivity> owner = new WeakReference<>(this);
        boolean posted = Utilities.globalQueue.postRunnable(() -> {
            YumiProcessExitHistory.Result result = YumiProcessExitHistory.read(context, System.currentTimeMillis());
            AndroidUtilities.runOnUIThread(() -> {
                YumiDiagnosticsActivity screen = owner.get();
                if (screen == null || screen.isFinished || screen.isPaused()
                        || screen.exitRequest != request || !YumiDiagnostics.enabled()) return;
                screen.exitHistory = result;
                if (screen.listView != null && screen.listView.adapter != null) screen.listView.adapter.update(true);
            });
        });
        if (!posted) {
            // No worker exists to deliver a result. Say unavailable rather than
            // indefinitely loading; permit the next explicit refresh to retry.
            exitRequested = false;
            exitReadUnavailable = true;
            exitHistory = null;
        }
    }

    private void refresh() {
        loadExitHistory();
        if (listView != null && listView.adapter != null) listView.adapter.update(true);
    }
    @Override public void onResume() {
        super.onResume();
        exitRequested = false;
        refresh();
    }
    @Override public void onPause() {
        super.onPause();
        exitRequest++;
        exitRequested = false;
    }


    /** Native AlertDialog calls the action before its automatic dismissal. Bind
     * each callback to the page that showed it and retire that exact window
     * before changing the filter, clearing the log or opening the system picker. */
    private final class DiagnosticsDialogOwner {
        private final View page = fragmentView;
        private final Activity activity = getParentActivity();
        private final int account = currentAccount;
        private final long clientId = account >= 0 && account < UserConfig.MAX_ACCOUNT_COUNT
                ? UserConfig.getInstance(account).getClientUserId() : 0;

        private boolean isCurrent() {
            return page != null && page == fragmentView && page.isAttachedToWindow()
                    && activity != null && activity == getParentActivity() && !activity.isFinishing()
                    && account >= 0 && account < UserConfig.MAX_ACCOUNT_COUNT
                    && account == currentAccount && account == UserConfig.selectedAccount
                    && clientId == UserConfig.getInstance(account).getClientUserId()
                    && !isFinished && !isFinishing() && !isPaused() && getParentLayout() != null;
        }

        private boolean consume(android.content.DialogInterface source) {
            if (!isCurrent() || !(source instanceof AlertDialog dialog) || dialog.isDismissed()
                    || !dialog.isShowing() || getVisibleDialog() != dialog) return false;
            dialog.dismiss();
            return isCurrent();
        }
    }

    private void beginReportExport(DiagnosticsDialogOwner owner, android.content.DialogInterface source, String snapshot) {
        if (pending != null || !owner.consume(source)) return;
        pending = snapshot;
        try {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("text/plain").putExtra(Intent.EXTRA_TITLE, "yumigram-report.txt");
            startActivityForResult(intent, SAVE);
        } catch (RuntimeException unavailable) {
            pending = null;
            Toast.makeText(owner.activity, getString(R.string.YumiLogFailed), Toast.LENGTH_LONG).show();
        }
    }

    @Override public void onFragmentDestroy() {
        pending = null;
        super.onFragmentDestroy();
    }

    @Override protected void onClick(UItem item, View v, int position, float x, float y) {
        switch (item.id) {
            case RECORD -> YumiDiagnostics.enable(!YumiDiagnostics.enabled());
            case ERRORS -> errors = !errors;
            case CATEGORY, PERIOD -> {
                boolean group = item.id == CATEGORY;
                DiagnosticsDialogOwner owner = new DiagnosticsDialogOwner();
                if (!owner.isCurrent()) return;
                String[] choices = group ? components() : periods();
                showDialog(new AlertDialog.Builder(getContext(), YumiorPageDecoration.providerFor(listView, getResourceProvider())).setItems(choices, (d,index) -> {
                    if (index < 0 || index >= choices.length || !owner.consume(d)) return;
                    if (group) category = index; else period = index;
                    refresh();
                }).create());
                return;
            }
            case SDK -> { presentFragment(new PluginsInfoActivity()); return; }
            case CLEAR -> {
                DiagnosticsDialogOwner owner = new DiagnosticsDialogOwner();
                if (!owner.isCurrent()) return;
                showDialog(new AlertDialog.Builder(getContext(), YumiorPageDecoration.providerFor(listView, getResourceProvider())).setTitle(getString(R.string.YumiLogClear))
                        .setNegativeButton(getString(R.string.Cancel),null)
                        .setPositiveButton(getString(R.string.Clear),(d,index) -> {
                            if (!owner.consume(d)) return;
                            YumiDiagnostics.clear();
                            refresh();
                        }).create());
                return;
            }
            case EXPORT -> {
                DiagnosticsDialogOwner owner = new DiagnosticsDialogOwner();
                if (pending != null || !owner.isCurrent()) return;
                String snapshot = preview;
                showDialog(new AlertDialog.Builder(getContext(), YumiorPageDecoration.providerFor(listView, getResourceProvider())).setTitle(getString(R.string.YumiLogPreview))
                        .setMessage(snapshot).setNegativeButton(getString(R.string.Cancel),null)
                        .setPositiveButton(getString(R.string.Save),(d,index) -> beginReportExport(owner, d, snapshot)).create());
                return;
            }
        }
        refresh();
    }

    @Override public void onActivityResultFragment(int request, int result, Intent data) {
        super.onActivityResultFragment(request,result,data);
        if (request != SAVE) return;
        String snapshot = pending;
        pending = null;
        if (isFinished || snapshot == null || data == null || data.getData() == null || result != Activity.RESULT_OK) return;
        Context fragmentContext = getContext();
        if (fragmentContext == null) return;
        Context context = fragmentContext.getApplicationContext();
        String savedMessage = getString(R.string.YumiLogSaved);
        String failureMessage = getString(R.string.YumiLogFailed);
        Utilities.globalQueue.postRunnable(() -> {
            boolean saved = false;
            try {
                try (OutputStream out = context.getContentResolver().openOutputStream(data.getData(),"wt")) {
                    if (out == null) throw new java.io.IOException();
                    out.write(snapshot.getBytes(StandardCharsets.UTF_8));
                    out.flush();
                }
                saved = true;
            } catch (Exception ignored) {}
            final boolean success = saved;
            AndroidUtilities.runOnUIThread(() -> Toast.makeText(context, success ? savedMessage : failureMessage,
                    Toast.LENGTH_LONG).show());
        });
    }
}
