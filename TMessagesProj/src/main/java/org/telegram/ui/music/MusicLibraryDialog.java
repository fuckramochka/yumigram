package org.telegram.ui.music;

import android.app.*;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import android.text.*;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MusicQueueOrder;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.PlayPauseDrawable;
import java.util.*;
import java.lang.ref.WeakReference;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.ui.music.MusicUI.*;

public final class MusicLibraryDialog extends Dialog implements NotificationCenter.NotificationCenterDelegate {
    private final Activity activity;
    private final MusicLibraryController lib;
    private List<MusicLibraryFilter.Entry<MessageObject>> indexedSongs = Collections.emptyList();
    private final ArrayList<MusicLibraryFilter.Row<MessageObject>> visibleRows = new ArrayList<>();
    private final MusicLibraryFilter.Loads loads = new MusicLibraryFilter.Loads();
    // Candidate is deliberately default-off until the paired real-device gate passes.
    private final boolean useProjectionWorker;
    private final boolean useRustProjection;
    private final MusicLibraryProjection.Gate projectionGate = new MusicLibraryProjection.Gate();
    private ExecutorService projectionExecutor;
    private MusicLibraryProjection.Worker projectionWorker;
    // UI-owned references only; worker receives the parallel immutable value corpus.
    private List<MessageObject> projectionSongs = Collections.emptyList();
    private MusicLibraryProjection.Corpus projectionCorpus;
    private long loadSequence;
    private int selectedAccountAtStart;
    private boolean projectionPending;
    private final boolean dark;
    private final boolean animate;
    private final int ink;
    private final int bgColor;
    private final int surfaceColor;
    private final int strokeColor;
    private int accentColor = 0xff8b5a72;

    private LibraryAdapter adapter;
    private RecyclerView recycler;
    private EditText search;
    private ImageView clearSearch;
    private TextView empty, heading, countLabel;
    private LinearLayout quickActions;
    private LinearLayout tabsRow;
    private LinearLayout miniBar;
    private BackupImageView miniCover;
    private TextView miniTitle, miniArtist;
    private ImageView miniPlayBtn;
    private PlayPauseDrawable miniPlayGlyph;
    private View miniProgressFill;
    private int category;
    private View filterHost;
    private String list, group;
    private final Runnable filterRunnable = this::filter;

    boolean fromPlayer;
    String initialSearch;

    public MusicLibraryDialog(Activity a, int account) {
        super(a, Theme.isCurrentThemeDark() ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar);
        activity = a;
        lib = MusicLibraryController.getInstance(account);
        useProjectionWorker = BuildConfig.YUMI_CORE_QA_EXPERIMENT
                && lib.prefs.getBoolean("rust_music_projection_worker", true);
        useRustProjection = useProjectionWorker && BuildConfig.YUMI_CORE_QA_EXPERIMENT
                && lib.prefs.getBoolean("rust_music_projection_native", true);
        animate = lib.prefs.getBoolean("animate", true);
        int themePref = lib.prefs.getInt("theme", 0);
        dark = themePref == 0 ? Theme.isCurrentThemeDark() : themePref == 1;
        ink = dark ? 0xfffafafa : 0xff181622;
        bgColor = dark ? 0xff0f0e16 : 0xfff7f4f8;
        surfaceColor = dark ? 0xff1c1a27 : 0xffffffff;
        strokeColor = ColorUtils.setAlphaComponent(ink, dark ? 26 : 18);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Context c = getContext();
        Window window = getWindow();
        if (window != null) {
            window.setLayout(-1, -1);
            window.setStatusBarColor(Color.TRANSPARENT);
            window.setNavigationBarColor(Color.TRANSPARENT);
            WindowCompat.setDecorFitsSystemWindows(window, false);
            WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
            if (controller != null) {
                controller.setAppearanceLightStatusBars(!dark);
                controller.setAppearanceLightNavigationBars(!dark);
            }
        }

        LinearLayout body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        filterHost = body;
        body.setBackgroundColor(bgColor);
        setContentView(body);

        ViewCompat.setOnApplyWindowInsetsListener(body, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(dp(16) + bars.left, dp(8) + bars.top, dp(16) + bars.right, dp(10) + bars.bottom);
            return insets;
        });

        // Header
        LinearLayout header = row(c);
        body.addView(header, -1, dp(52));
        TextView title = heading = label(c, "‹  Yumi Music", 24, ink);
        title.setSingleLine();
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        if (Build.VERSION.SDK_INT >= 21) title.setLetterSpacing(-0.025f);
        action(title, this::onBackPressed);
        weight(header, title);

        LinearLayout listsBtn = row(c);
        listsBtn.setPadding(dp(12), dp(7), dp(14), dp(7));
        listsBtn.setBackground(glassPill(surfaceColor, strokeColor, 18));
        ImageView listIcon = new ImageView(c);
        listIcon.setImageDrawable(new VectorIcon(VectorIcon.QUEUE_LIST, ink));
        listsBtn.addView(listIcon, dp(16), dp(16));
        TextView listsLabel = label(c, tr("Плейлисти", "Плейлисты", "Playlists"), 13.5f, ink);
        listsLabel.setPadding(dp(7), 0, 0, 0);
        listsBtn.addView(listsLabel, -2, -2);
        action(listsBtn, this::playlists);
        attachSpringPress(listsBtn, animate);
        header.addView(listsBtn, -2, -2);

        // Glassmorphic Search Bar with VectorIcon search & clear button
        LinearLayout searchWrap = row(c);
        searchWrap.setBackground(glassPill(surfaceColor, strokeColor, 16));
        searchWrap.setPadding(dp(13), dp(2), dp(8), dp(2));

        ImageView searchIcon = new ImageView(c);
        searchIcon.setImageDrawable(new VectorIcon(VectorIcon.SEARCH, ColorUtils.setAlphaComponent(ink, 130)));
        LinearLayout.LayoutParams siLp = new LinearLayout.LayoutParams(dp(18), dp(18));
        siLp.rightMargin = dp(10);
        searchWrap.addView(searchIcon, siLp);

        search = new EditText(c);
        search.setSingleLine();
        search.setBackground(null);
        search.setTextColor(ink);
        search.setHintTextColor(ColorUtils.setAlphaComponent(ink, 115));
        search.setTextSize(15);
        search.setHint(tr("Пошук треку або виконавця", "Поиск трека или исполнителя", "Search songs or artists"));
        searchWrap.addView(search, new LinearLayout.LayoutParams(0, dp(44), 1f));

        clearSearch = new ImageView(c);
        clearSearch.setImageDrawable(new VectorIcon(VectorIcon.CLOSE_X, ColorUtils.setAlphaComponent(ink, 145)));
        clearSearch.setPadding(dp(8), dp(8), dp(8), dp(8));
        clearSearch.setVisibility(View.GONE);
        action(clearSearch, () -> search.setText(""));
        searchWrap.addView(clearSearch, dp(34), dp(34));

        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, dp(46));
        searchParams.topMargin = dp(4);
        searchParams.bottomMargin = dp(10);
        body.addView(searchWrap, searchParams);

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                scheduleFilter(s);
            }
            public void afterTextChanged(Editable e) {}
        });

        // Category Pill Tabs
        HorizontalScrollView scroll = new HorizontalScrollView(c);
        scroll.setHorizontalScrollBarEnabled(false);
        tabsRow = row(c);
        scroll.addView(tabsRow);
        LinearLayout.LayoutParams tabsParams = new LinearLayout.LayoutParams(-1, dp(40));
        tabsParams.bottomMargin = dp(10);
        body.addView(scroll, tabsParams);

        String[] names = {
                tr("Усі", "Все", "All"),
                tr("Недавні", "Недавние", "Recent"),
                tr("Улюблені", "Любимые", "Favorites"),
                tr("Завантажені", "Скачано", "Downloads"),
                tr("Виконавці", "Исполнители", "Artists"),
                tr("Альбоми", "Альбомы", "Albums")
        };
        for (int i = 0; i < names.length; i++) {
            int index = i;
            TextView tab = label(c, names[i], 13.5f, ink);
            tab.setPadding(dp(14), dp(7), dp(14), dp(7));
            tab.setGravity(Gravity.CENTER);
            action(tab, () -> {
                category = index;
                load(index == 1 ? "recent" : index == 2 ? "favorites" : null);
            });
            attachSpringPress(tab, animate);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(36));
            lp.rightMargin = dp(8);
            tabsRow.addView(tab, lp);
        }

        // Tactile Play All / Shuffle Quick Action Pills
        quickActions = row(c);
        quickActions.setPadding(0, 0, 0, dp(8));
        LinearLayout playAll = pillAction(c, VectorIcon.PLAY_FILLED, tr("Грати все", "Играть все", "Play all"), true, () -> playVisible(false));
        LinearLayout shuffleAll = pillAction(c, VectorIcon.SHUFFLE, tr("Перемішати", "Перемешать", "Shuffle"), false, () -> playVisible(true));
        LinearLayout.LayoutParams btnLp1 = new LinearLayout.LayoutParams(0, dp(42), 1f);
        btnLp1.rightMargin = dp(8);
        quickActions.addView(playAll, btnLp1);
        quickActions.addView(shuffleAll, new LinearLayout.LayoutParams(0, dp(42), 1f));
        body.addView(quickActions, -1, dp(50));

        countLabel = label(c, "", 12, ColorUtils.setAlphaComponent(ink, 140));
        countLabel.setPadding(dp(4), 0, dp(4), dp(4));
        body.addView(countLabel, -1, -2);

        // Main RecyclerView + Empty state
        FrameLayout listContainer = new FrameLayout(c);
        recycler = new RecyclerView(c);
        recycler.setLayoutManager(new LinearLayoutManager(c));
        recycler.setClipToPadding(false);
        recycler.setOverScrollMode(View.OVER_SCROLL_NEVER);
        recycler.setPadding(0, dp(2), 0, dp(16));
        recycler.setAdapter(adapter = new LibraryAdapter());
        listContainer.addView(recycler, new FrameLayout.LayoutParams(-1, -1));

        empty = label(c, "", 15.5f, ColorUtils.setAlphaComponent(ink, 165));
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(24), dp(36), dp(24), dp(36));
        listContainer.addView(empty, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        body.addView(listContainer, new LinearLayout.LayoutParams(-1, 0, 1f));

        // Floating Now-Playing Glass Mini-Card pinned at bottom
        miniBar = buildNowPlayingMiniBar(c);
        LinearLayout.LayoutParams miniLp = new LinearLayout.LayoutParams(-1, -2);
        miniLp.topMargin = dp(6);
        body.addView(miniBar, miniLp);

        if (!TextUtils.isEmpty(initialSearch)) {
            search.setText(initialSearch);
        }
        updateNowPlayingBar();
    }

    private LinearLayout buildNowPlayingMiniBar(Context c) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(glassPill(surfaceColor, strokeColor, 18));
        card.setElevation(dp(8));
        card.setClipToOutline(true);
        card.setVisibility(View.GONE);

        LinearLayout inner = row(c);
        inner.setPadding(dp(10), dp(8), dp(10), dp(8));

        miniCover = new BackupImageView(c);
        miniCover.setRoundRadius(dp(9));
        inner.addView(miniCover, new LinearLayout.LayoutParams(dp(42), dp(42)));

        LinearLayout copy = new LinearLayout(c);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(dp(10), 0, dp(8), 0);
        miniTitle = label(c, "", 14.5f, ink);
        miniTitle.setTypeface(Typeface.DEFAULT_BOLD);
        miniTitle.setSingleLine();
        miniTitle.setEllipsize(TextUtils.TruncateAt.END);
        miniArtist = label(c, "", 12.5f, ColorUtils.setAlphaComponent(ink, 165));
        miniArtist.setSingleLine();
        miniArtist.setEllipsize(TextUtils.TruncateAt.END);
        copy.addView(miniTitle);
        copy.addView(miniArtist);
        inner.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));

        miniPlayBtn = new ImageView(c);
        miniPlayGlyph = new PlayPauseDrawable(20);
        miniPlayGlyph.setColorFilter(new PorterDuffColorFilter(ink, PorterDuff.Mode.SRC_IN));
        miniPlayBtn.setImageDrawable(miniPlayGlyph);
        miniPlayGlyph.setParent(miniPlayBtn);
        miniPlayBtn.setScaleType(ImageView.ScaleType.CENTER);
        miniPlayBtn.setBackground(glassCircle(ColorUtils.setAlphaComponent(ink, dark ? 24 : 14), strokeColor));
        action(miniPlayBtn, () -> {
            MediaController mc = MediaController.getInstance();
            MessageObject now = mc.getPlayingMessageObject();
            if (now == null) return;
            if (mc.isMessagePaused()) mc.playMessage(now);
            else mc.pauseMessage(now);
            updateNowPlayingBar();
        });
        attachSpringPress(miniPlayBtn, animate);
        inner.addView(miniPlayBtn, new LinearLayout.LayoutParams(dp(38), dp(38)));
        card.addView(inner, -1, -2);

        // Subtle 2.5dp progress bar along bottom edge of mini-card
        FrameLayout progTrack = new FrameLayout(c);
        progTrack.setBackgroundColor(ColorUtils.setAlphaComponent(ink, 24));
        miniProgressFill = new View(c);
        miniProgressFill.setBackgroundColor(ink);
        progTrack.addView(miniProgressFill, new FrameLayout.LayoutParams(0, -1, Gravity.START));
        card.addView(progTrack, -1, dp(2.5f));

        action(card, () -> {
            dismiss();
            if (!fromPlayer) YumiMusicPlayer.open(activity, null).show();
        });
        return card;
    }

    private void updateNowPlayingBar() {
        if (miniBar == null) return;
        MediaController mc = MediaController.getInstance();
        MessageObject now = mc.getPlayingMessageObject();
        if (now == null || !now.isMusic() || now.getDocument() == null || now.currentAccount != lib.account) {
            miniBar.setVisibility(View.GONE);
            return;
        }
        miniBar.setVisibility(View.VISIBLE);
        miniTitle.setText(now.getMusicTitle());
        miniArtist.setText(now.getMusicAuthor());
        miniPlayGlyph.setPause(!mc.isMessagePaused(), animate);
        ArtworkManager.bindPalette(miniCover, now, true, palette -> accentColor = palette.accent);
        updateMiniProgress(now.audioProgress);
    }

    private void updateMiniProgress(float progress) {
        if (miniProgressFill == null || miniBar.getWidth() <= 0) return;
        int targetW = Math.round(miniBar.getWidth() * Math.max(0f, Math.min(1f, progress)));
        ViewGroup.LayoutParams lp = miniProgressFill.getLayoutParams();
        if (Math.abs(lp.width - targetW) >= 2) {
            lp.width = targetW;
            miniProgressFill.setLayoutParams(lp);
        }
    }

    @Override protected void onStart() {
        super.onStart();
        loads.start();
        projectionGate.start();
        selectedAccountAtStart = UserConfig.selectedAccount;
        loadSequence = loads.next();
        if (useProjectionWorker) {
            projectionExecutor = Executors.newSingleThreadExecutor();
            WeakReference<MusicLibraryDialog> reference = new WeakReference<>(this);
            projectionWorker = new MusicLibraryProjection.Worker(projectionExecutor,
                    AndroidUtilities::runOnUIThread, result -> deliverProjection(reference, result));
        }
        NotificationCenter nc = NotificationCenter.getInstance(lib.account);
        if (useProjectionWorker) {
            NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.activeAccountChanged);
            nc.addObserver(this, NotificationCenter.appDidLogout);
        }
        nc.addObserver(this, NotificationCenter.messagePlayingDidStart);
        nc.addObserver(this, NotificationCenter.messagePlayingPlayStateChanged);
        nc.addObserver(this, NotificationCenter.messagePlayingProgressDidChanged);
        nc.addObserver(this, NotificationCenter.messagePlayingDidReset);
        load(list);
        updateNowPlayingBar();
    }

    @Override protected void onStop() {
        loads.stop();
        projectionGate.stop();
        projectionPending = false;
        if (projectionWorker != null) projectionWorker.close();
        if (projectionExecutor != null) projectionExecutor.shutdownNow();
        projectionWorker = null;
        projectionExecutor = null;
        projectionCorpus = null;
        projectionSongs = Collections.emptyList();
        filterHost.removeCallbacks(filterRunnable);
        NotificationCenter nc = NotificationCenter.getInstance(lib.account);
        if (useProjectionWorker) {
            NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.activeAccountChanged);
            nc.removeObserver(this, NotificationCenter.appDidLogout);
        }
        nc.removeObserver(this, NotificationCenter.messagePlayingDidStart);
        nc.removeObserver(this, NotificationCenter.messagePlayingPlayStateChanged);
        nc.removeObserver(this, NotificationCenter.messagePlayingProgressDidChanged);
        nc.removeObserver(this, NotificationCenter.messagePlayingDidReset);
        super.onStop();
    }

    @Override public void didReceivedNotification(int id, int account, Object... args) {
        if (useProjectionWorker && (id == NotificationCenter.activeAccountChanged || id == NotificationCenter.appDidLogout)) {
            // An account switch away and back must not resurrect an old request.
            projectionGate.invalidate();
            dismiss();
            return;
        }
        if (!ownerActive()) return;
        if (id == NotificationCenter.messagePlayingProgressDidChanged) {
            MessageObject now = MediaController.getInstance().getPlayingMessageObject();
            if (now != null) updateMiniProgress(now.audioProgress);
        } else {
            updateNowPlayingBar();
            if (adapter != null) adapter.notifyDataSetChanged();
        }
    }

    private LinearLayout pillAction(Context c, int iconKind, String text, boolean primary, Runnable run) {
        LinearLayout b = row(c);
        int fg = primary ? (dark ? 0xff111018 : Color.WHITE) : ink;
        b.setBackground(primary ? rounded(ink, 14) : glassPill(surfaceColor, strokeColor, 14));
        ImageView iv = new ImageView(c);
        iv.setImageDrawable(new VectorIcon(iconKind, fg));
        b.addView(iv, dp(16), dp(16));
        TextView tv = label(c, text, 14, fg);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(8), 0, 0, 0);
        b.addView(tv, -2, -2);
        action(b, run);
        attachSpringPress(b, animate);
        return b;
    }

    private void selectTabVisual(int activeIdx) {
        for (int j = 0; j < tabsRow.getChildCount(); j++) {
            TextView tab = (TextView) tabsRow.getChildAt(j);
            boolean active = j == activeIdx;
            tab.setTextColor(active ? (dark ? 0xff111018 : Color.WHITE) : ColorUtils.setAlphaComponent(ink, 180));
            tab.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.create("sans-serif-medium", Typeface.NORMAL));
            tab.setBackground(active ? rounded(ink, 18) : glassPill(surfaceColor, strokeColor, 18));
        }
    }

    private void playVisible(boolean shuffle) {
        if (useProjectionWorker && (projectionPending || !ownerActive())) return;
        ArrayList<MessageObject> tracks = new ArrayList<>();
        for (MusicLibraryFilter.Row<MessageObject> row : visibleRows) {
            if (row.song != null) tracks.add(row.song);
        }
        if (tracks.isEmpty()) return;
        MediaController mc = MediaController.getInstance();
        if (shuffle) {
            Collections.shuffle(tracks);
            if (!SharedConfig.shuffleMusic) mc.setPlaybackOrderType(2);
        } else if (SharedConfig.shuffleMusic) {
            mc.setPlaybackOrderType(0);
        }
        mc.playMusicQueue(tracks, tracks.get(0), false);
        dismiss();
        if (!fromPlayer) YumiMusicPlayer.open(activity, null).show();
    }

    @Override public void onBackPressed() {
        if (group == null) super.onBackPressed();
        else {
            group = null;
            heading.setText("‹  Yumi Music");
            filter();
        }
    }

    private boolean ownerActive() {
        return loads.accepts(loadSequence) && (!useProjectionWorker ||
                selectedAccountAtStart == UserConfig.selectedAccount && MusicLibraryController.isCurrent(lib));
    }

    private void load(String name) {
        if (!ownerActive()) return;
        filterHost.removeCallbacks(filterRunnable);
        group = null;
        list = name;
        category = MusicLibraryFilter.categoryFor(category, name);
        selectTabVisual(MusicLibraryFilter.selectedTab(category, name));
        heading.setText("‹  " + (name != null && name.startsWith("list/") ? name.substring(5) : "Yumi Music"));
        final long sequence = loadSequence = loads.next();
        projectionGate.beginLoad(sequence);
        if (projectionWorker != null) projectionWorker.invalidate(true);
        empty.setText(tr("Завантаження…", "Загрузка…", "Loading…"));
        indexedSongs = Collections.emptyList();
        projectionCorpus = null;
        projectionSongs = Collections.emptyList();
        projectionPending = false;
        // The loading state clears the old rows immediately even on the worker path.
        applyRows(new ArrayList<>());
        WeakReference<MusicLibraryDialog> reference = new WeakReference<>(this);
        lib.load(name, result -> deliverLoad(reference, sequence, result));
    }

    private static void deliverLoad(WeakReference<MusicLibraryDialog> reference, long sequence,
                                    ArrayList<MessageObject> result) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            AndroidUtilities.runOnUIThread(() -> deliverLoad(reference, sequence, result));
            return;
        }
        MusicLibraryDialog dialog = reference.get();
        if (dialog != null) dialog.onLoaded(sequence, result);
    }

    private void onLoaded(long sequence, ArrayList<MessageObject> result) {
        if (!ownerActive() || !loads.accepts(sequence)) return;
        if (useProjectionWorker) {
            ArrayList<MessageObject> songs = new ArrayList<>(result);
            ArrayList<MusicLibraryProjection.Metadata> metadata = new ArrayList<>(songs.size());
            for (int i = 0; i < songs.size(); i++) {
                MessageObject song = songs.get(i);
                // Metadata, locale and preference access all stay on the UI owner.
                metadata.add(new MusicLibraryProjection.Metadata(i, song.getMusicTitle(), song.getMusicAuthor(),
                        category == MusicLibraryFilter.ALBUMS ? album(song) : ""));
            }
            projectionSongs = songs;
            projectionCorpus = new MusicLibraryProjection.Corpus(category, metadata);
        } else {
            showLoadedEmptyMessage();
            indexedSongs = MusicLibraryFilter.snapshot(result, category,
                    MessageObject::getMusicTitle, MessageObject::getMusicAuthor, this::album);
        }
        filterHost.removeCallbacks(filterRunnable);
        filter();
    }

    private void showLoadedEmptyMessage() {
        empty.setText(tr(
                "Немає треків. Увімкніть пісню в чаті або додайте її через меню повідомлення.",
                "Нет треков. Включите песню в чате или добавьте её через меню сообщения.",
                "No songs yet. Play a track in chat or add one from the message menu."));
    }

    private String album(MessageObject m) {
        return lib.prefs.getString("album/" + MusicLibraryController.key(m), tr("Без альбому", "Без альбома", "Unknown album"));
    }

    private void scheduleFilter(CharSequence value) {
        clearSearch.setVisibility(value.length() > 0 ? View.VISIBLE : View.GONE);
        if (useProjectionWorker) {
            projectionGate.invalidate();
            if (projectionWorker != null) projectionWorker.invalidate(false);
            if (projectionCorpus != null) projectionPending = true;
        }
        filterHost.removeCallbacks(filterRunnable);
        filterHost.postDelayed(filterRunnable, 110);
    }

    private void filter() {
        if (adapter == null || !ownerActive()) return;
        if (!useProjectionWorker) {
            applyRows(MusicLibraryFilter.projectLegacy(indexedSongs, category, group,
                    search.getText().toString(), song -> song.mediaExists));
            return;
        }
        if (projectionCorpus == null) {
            // Still loading; the newest query will be read when the load delivers.
            return;
        }
        boolean[] downloaded = null;
        if (MusicLibraryProjection.needsDownloads(projectionCorpus, group)) {
            downloaded = new boolean[projectionSongs.size()];
            for (int i = 0; i < downloaded.length; i++) downloaded[i] = projectionSongs.get(i).mediaExists;
        }
        MusicLibraryProjection.Request request = new MusicLibraryProjection.Request(lib.account, lib.user,
                loadSequence, projectionGate.next(), projectionCorpus, group, search.getText().toString(), downloaded,
                useRustProjection);
        projectionPending = true;
        if (projectionWorker == null || !projectionWorker.submit(request)) {
            acceptProjection(new MusicLibraryProjection.Result(request, Collections.emptyList(),
                    new java.util.concurrent.RejectedExecutionException("Music projection unavailable")));
        }
    }

    private static void deliverProjection(WeakReference<MusicLibraryDialog> reference, MusicLibraryProjection.Result result) {
        MusicLibraryDialog dialog = reference.get();
        if (dialog != null) dialog.acceptProjection(result);
    }

    private void acceptProjection(MusicLibraryProjection.Result result) {
        MusicLibraryProjection.Request request = result.request();
        if (!ownerActive() || request.account != lib.account || request.user != lib.user
                || request.corpus != projectionCorpus || !projectionGate.accepts(request.load, request.revision)) return;
        if (result.failure() != null) {
            // The fallback uses the original immutable values, not a newer query or another account.
            result = MusicLibraryProjection.synchronous(request);
        }
        ArrayList<MusicLibraryFilter.Row<MessageObject>> rows = new ArrayList<>(result.rows().size());
        for (MusicLibraryFilter.Row<MusicLibraryProjection.Metadata> row : result.rows()) {
            if (row.song == null) {
                rows.add(new MusicLibraryFilter.Row<>(row.groupName, row.groupCount));
            } else {
                MessageObject song = projectionSongs.get(row.song.sourceIndex());
                rows.add(new MusicLibraryFilter.Row<>(new MusicLibraryFilter.Entry<>(song, row.title,
                        row.author, "", ""), row.downloaded));
            }
        }
        showLoadedEmptyMessage();
        projectionPending = false;
        applyRows(rows);
    }

    private void applyRows(ArrayList<MusicLibraryFilter.Row<MessageObject>> next) {
        ArrayList<MusicLibraryFilter.Row<MessageObject>> old = new ArrayList<>(visibleRows);
        DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override public int getOldListSize() { return old.size(); }
            @Override public int getNewListSize() { return next.size(); }
            @Override public boolean areItemsTheSame(int o, int n) {
                MusicLibraryFilter.Row<MessageObject> a = old.get(o), b = next.get(n);
                if (a.song != null && b.song != null) return a.song.currentAccount == b.song.currentAccount && a.song.getId() == b.song.getId() && a.song.getDialogId() == b.song.getDialogId();
                return a.song == null && b.song == null && TextUtils.equals(a.groupName, b.groupName);
            }
            @Override public boolean areContentsTheSame(int o, int n) {
                MusicLibraryFilter.Row<MessageObject> a = old.get(o), b = next.get(n);
                return a.sameContents(b);
            }
        }, false);
        visibleRows.clear();
        visibleRows.addAll(next);
        diff.dispatchUpdatesTo(adapter);

        boolean hasPlayable = !visibleRows.isEmpty() && visibleRows.get(0).song != null;
        quickActions.setVisibility(hasPlayable ? View.VISIBLE : View.GONE);
        empty.setVisibility(visibleRows.isEmpty() ? View.VISIBLE : View.GONE);
        countLabel.setVisibility(visibleRows.isEmpty() ? View.GONE : View.VISIBLE);
        if (!visibleRows.isEmpty()) {
            countLabel.setText(hasPlayable
                    ? (visibleRows.size() + " " + tr("треків", "треков", "tracks"))
                    : (visibleRows.size() + " " + tr("груп", "групп", "groups")));
        }
    }

    private void onRowClick(int position) {
        if (useProjectionWorker && (projectionPending || !ownerActive())) return;
        if (position < 0 || position >= visibleRows.size()) return;
        MusicLibraryFilter.Row<MessageObject> item = visibleRows.get(position);
        if (item.song == null) {
            group = item.groupName;
            heading.setText("‹  " + group);
            filter();
            return;
        }
        ArrayList<MessageObject> queue = new ArrayList<>();
        for (MusicLibraryFilter.Row<MessageObject> r : visibleRows) if (r.song != null) queue.add(r.song);
        MediaController.getInstance().playMusicQueue(queue, item.song, false);
        dismiss();
        if (!fromPlayer) YumiMusicPlayer.open(activity, null).show();
    }

    private void onRowLongClick(int position) {
        if (useProjectionWorker && (projectionPending || !ownerActive())) return;
        if (position < 0 || position >= visibleRows.size()) return;
        MusicLibraryFilter.Row<MessageObject> item = visibleRows.get(position);
        if (item.song == null) return;
        MessageObject m = item.song;
        boolean saved = lib.ids("saved").contains(MusicLibraryController.key(m));
        String option = list != null
                ? tr("Прибрати зі списку", "Убрать из списка", "Remove from list")
                : saved
                ? tr("Прибрати зі збережених", "Убрать из сохранённых", "Unsave")
                : tr("Зберегти в медіатеку", "Сохранить в медиатеку", "Save to library");

        YumiGlassSheet sheet = new YumiGlassSheet(getContext(), dark, animate, accentColor,
                m.getMusicTitle(), m.getMusicAuthor())
                .add(VectorIcon.PLAYLIST_ADD, tr("Додати до плейлиста", "Добавить в плейлист", "Add to playlist"),
                        () -> playlist(activity, lib, Collections.singletonList(m), dark, animate, accentColor))
                .add(VectorIcon.SKIP_NEXT, tr("Відтворити наступним", "Воспроизвести следующим", "Play next"),
                        () -> next(activity, m));
        if (list != null || saved) {
            sheet.addDestructive(VectorIcon.TRASH, option, () -> {
                lib.remove(list == null ? "saved" : list, m);
                load(list);
            });
        } else {
            sheet.add(VectorIcon.LIBRARY_NOTES, option, () -> {
                lib.add("saved", m);
                load(list);
            });
        }
        sheet.show();
    }

    private final class LibraryHolder extends RecyclerView.ViewHolder {
        final FrameLayout thumbBox;
        final BackupImageView cover;
        final View activeScrim;
        final MiniEqualizerBarsView eq;
        final FrameLayout badgeBox;
        final TextView title;
        final ImageView downloadedIcon;
        final TextView subtitle;
        final TextView trailing;
        final StringBuilder clockBuf = new StringBuilder(8);

        LibraryHolder(Context c) {
            super(new LinearLayout(c));
            LinearLayout root = (LinearLayout) itemView;
            root.setOrientation(LinearLayout.HORIZONTAL);
            root.setGravity(Gravity.CENTER_VERTICAL);
            root.setPadding(dp(8), dp(7), dp(8), dp(7));
            root.setLayoutParams(new RecyclerView.LayoutParams(-1, dp(64)));

            thumbBox = new FrameLayout(c);
            cover = new BackupImageView(c);
            cover.setRoundRadius(dp(10));
            thumbBox.addView(cover, new FrameLayout.LayoutParams(-1, -1));

            View coverRim = new View(c);
            coverRim.setBackground(glassPill(0x00000000, strokeColor, 10));
            thumbBox.addView(coverRim, new FrameLayout.LayoutParams(-1, -1));

            activeScrim = new View(c);
            activeScrim.setBackground(rounded(0x78000000, 10));
            activeScrim.setVisibility(View.GONE);
            thumbBox.addView(activeScrim, new FrameLayout.LayoutParams(-1, -1));

            eq = new MiniEqualizerBarsView(c, Color.WHITE, animate);
            eq.setVisibility(View.GONE);
            thumbBox.addView(eq, new FrameLayout.LayoutParams(dp(18), dp(16), Gravity.CENTER));

            badgeBox = new FrameLayout(c);
            badgeBox.setBackground(glassPill(surfaceColor, strokeColor, 10));
            ImageView noteIv = new ImageView(c);
            noteIv.setImageDrawable(new VectorIcon(VectorIcon.LIBRARY_NOTES, ColorUtils.setAlphaComponent(ink, 200)));
            badgeBox.addView(noteIv, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
            badgeBox.setVisibility(View.GONE);
            thumbBox.addView(badgeBox, new FrameLayout.LayoutParams(-1, -1));
            root.addView(thumbBox, new LinearLayout.LayoutParams(dp(48), dp(48)));

            LinearLayout copy = new LinearLayout(c);
            copy.setOrientation(LinearLayout.VERTICAL);
            copy.setPadding(dp(12), 0, dp(8), 0);
            title = label(c, "", 15.5f, ink);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setSingleLine();
            title.setEllipsize(TextUtils.TruncateAt.END);
            copy.addView(title);

            LinearLayout subRow = row(c);
            subRow.setGravity(Gravity.CENTER_VERTICAL);
            downloadedIcon = new ImageView(c);
            downloadedIcon.setImageDrawable(new VectorIcon(VectorIcon.DOWNLOAD_DONE, ColorUtils.setAlphaComponent(ink, 145)));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(12), dp(12));
            dlp.rightMargin = dp(5);
            subRow.addView(downloadedIcon, dlp);

            subtitle = label(c, "", 13, ColorUtils.setAlphaComponent(ink, 165));
            subtitle.setSingleLine();
            subtitle.setEllipsize(TextUtils.TruncateAt.END);
            subRow.addView(subtitle, new LinearLayout.LayoutParams(0, -2, 1f));
            copy.addView(subRow);
            root.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));

            trailing = tabularLabel(c, "", 12, ColorUtils.setAlphaComponent(ink, 145));
            root.addView(trailing, -2, -2);
        }
    }

    private final class LibraryAdapter extends RecyclerView.Adapter<LibraryHolder> {
        @Override public int getItemCount() { return visibleRows.size(); }

        @NonNull @Override public LibraryHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            return new LibraryHolder(parent.getContext());
        }

        @Override public void onBindViewHolder(@NonNull LibraryHolder h, int position) {
            MusicLibraryFilter.Row<MessageObject> item = visibleRows.get(position);
            if (item.song == null) {
                h.itemView.setBackground(null);
                h.cover.setVisibility(View.GONE);
                h.activeScrim.setVisibility(View.GONE);
                h.eq.setVisibility(View.GONE);
                h.badgeBox.setVisibility(View.VISIBLE);
                h.downloadedIcon.setVisibility(View.GONE);
                h.title.setText(item.groupName);
                h.subtitle.setText(item.groupCount + " " + tr("треків", "треков", "tracks"));
                h.trailing.setText("›");
            } else {
                MessageObject m = item.song;
                MessageObject playing = MediaController.getInstance().getPlayingMessageObject();
                boolean isCurrent = playing != null && playing.getId() == m.getId() && playing.getDialogId() == m.getDialogId();
                h.itemView.setBackground(isCurrent ? glassPill(surfaceColor, strokeColor, 14) : null);
                h.badgeBox.setVisibility(View.GONE);
                h.cover.setVisibility(View.VISIBLE);
                h.activeScrim.setVisibility(isCurrent ? View.VISIBLE : View.GONE);
                h.eq.setVisibility(isCurrent ? View.VISIBLE : View.GONE);
                h.eq.setPlaying(isCurrent && !MediaController.getInstance().isMessagePaused());
                h.title.setText(item.title);
                h.downloadedIcon.setVisibility(m.mediaExists ? View.VISIBLE : View.GONE);
                h.subtitle.setText(item.author);
                MusicFormatUtils.formatClock((long) Math.max(0, m.getDuration()), h.clockBuf);
                h.trailing.setText(h.clockBuf);
                ArtworkManager.bindPalette(h.cover, m, true, null);
            }
            action(h.itemView, () -> onRowClick(h.getAdapterPosition()));
            h.itemView.setOnLongClickListener(v -> {
                onRowLongClick(h.getAdapterPosition());
                return true;
            });
        }
    }

    private void playlists() {
        ArrayList<String> names = lib.playlistNames();
        YumiGlassSheet sheet = new YumiGlassSheet(getContext(), dark, animate, accentColor,
                tr("Плейлисти", "Плейлисты", "Playlists"),
                names.isEmpty() ? tr("Створіть свій перший плейлист", "Создайте свой первый плейлист", "Create your first playlist") : null);
        sheet.add(VectorIcon.PLUS, tr("Створити плейлист", "Создать плейлист", "Create playlist"),
                () -> openNameInputSheet(activity, dark, animate, accentColor,
                        tr("Новий плейлист", "Новый плейлист", "New playlist"), "", name -> {
                            append(activity, lib, name, Collections.emptyList());
                        }));
        for (int i = 0; i < names.size(); i++) {
            String chosen = names.get(i);
            int count = lib.ids("list/" + chosen).size();
            Runnable openActions = () -> {
                new YumiGlassSheet(getContext(), dark, animate, accentColor, chosen,
                        count + " " + tr("треків", "треков", "tracks"))
                        .add(VectorIcon.PLAY_FILLED, tr("Відкрити плейлист", "Открыть плейлист", "Open playlist"), () -> {
                            load("list/" + chosen);
                        })
                        .add(VectorIcon.EDIT_PENCIL, tr("Перейменувати", "Переименовать", "Rename"), () ->
                                openNameInputSheet(activity, dark, animate, accentColor,
                                        tr("Перейменувати плейлист", "Переименовать плейлист", "Rename playlist"), chosen, newName -> {
                                            if (lib.renamePlaylist(chosen, newName) && ("list/" + chosen).equals(list)) {
                                                load("list/" + newName);
                                            }
                                        }))
                        .addDestructive(VectorIcon.TRASH, tr("Видалити плейлист", "Удалить плейлист", "Delete playlist"), () -> {
                            lib.deletePlaylist(chosen);
                            if (("list/" + chosen).equals(list)) load(null);
                            Toast.makeText(activity, tr("Видалено", "Удалено", "Deleted"), Toast.LENGTH_SHORT).show();
                        })
                        .show();
            };
            if (i == 0) sheet.addSection(VectorIcon.QUEUE_LIST, chosen, Integer.toString(count), ("list/" + chosen).equals(list), openActions);
            else sheet.add(VectorIcon.QUEUE_LIST, chosen, Integer.toString(count), ("list/" + chosen).equals(list), openActions);
        }
        sheet.show();
    }

    private static void openNameInputSheet(Context c, boolean dark, boolean animate, int accent,
                                           String title, String initial, java.util.function.Consumer<String> onConfirm) {
        int fg = dark ? Color.WHITE : 0xff181622;
        int fieldFill = ColorUtils.setAlphaComponent(fg, dark ? 24 : 16);
        int fieldStroke = ColorUtils.setAlphaComponent(fg, dark ? 34 : 24);

        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(10), dp(4), dp(10), dp(12));

        EditText field = new EditText(c);
        field.setSingleLine();
        field.setText(initial);
        field.setSelection(initial.length());
        field.setTextColor(fg);
        field.setHintTextColor(ColorUtils.setAlphaComponent(fg, 115));
        field.setHint(tr("Назва плейлиста", "Название плейлиста", "Playlist name"));
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        field.setPadding(dp(14), dp(12), dp(14), dp(12));
        field.setBackground(glassPill(fieldFill, fieldStroke, 14));
        box.addView(field, -1, dp(48));

        TextView confirmBtn = label(c, tr("Зберегти", "Сохранить", "Save"), 15, dark ? 0xff14121c : Color.WHITE);
        confirmBtn.setTypeface(Typeface.DEFAULT_BOLD);
        confirmBtn.setGravity(Gravity.CENTER);
        confirmBtn.setBackground(rounded(fg, 14));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, dp(46));
        blp.topMargin = dp(12);
        box.addView(confirmBtn, blp);

        YumiGlassSheet sheet = new YumiGlassSheet(c, dark, animate, accent, title, null).setCustomContent(box);
        Runnable submit = () -> {
            String value = field.getText().toString().trim();
            if (!value.isEmpty()) {
                sheet.dismissSmooth();
                onConfirm.accept(value);
            }
        };
        action(confirmBtn, submit);
        field.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                submit.run();
                return true;
            }
            return false;
        });
        attachSpringPress(confirmBtn, animate);
        sheet.show();
        field.post(() -> {
            field.requestFocus();
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(field, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        });
    }

    private static void append(Context c, MusicLibraryController lib, String name, List<MessageObject> tracks) {
        LinkedHashSet<String> ids = new LinkedHashSet<>(lib.ids("list/" + name));
        for (MessageObject m : tracks) {
            if (MusicLibraryController.allowed(m) && m.currentAccount == lib.account) {
                ids.add(MusicLibraryController.key(m));
            }
        }
        lib.save("list/" + name, new ArrayList<>(ids));
        Toast.makeText(c, name + " · " + ids.size(), Toast.LENGTH_SHORT).show();
    }

    static void playlist(Context c, MusicLibraryController lib, List<MessageObject> tracks) {
        boolean isDark = Theme.isCurrentThemeDark();
        playlist(c, lib, tracks, isDark, lib.prefs.getBoolean("animate", true), 0xff8b5a72);
    }

    static void playlist(Context c, MusicLibraryController lib, List<MessageObject> tracks,
                         boolean dark, boolean animate, int accent) {
        boolean eligible = false;
        for (MessageObject track : tracks) if (MusicLibraryController.allowed(track)) eligible = true;
        if (!eligible) {
            Toast.makeText(c, tr("Немає доступних для збереження треків", "Нет доступных для сохранения треков", "No tracks available to save"), Toast.LENGTH_SHORT).show();
            return;
        }
        ArrayList<String> names = lib.playlistNames();
        if (names.isEmpty()) {
            openNameInputSheet(c, dark, animate, accent,
                    tr("Новий плейлист", "Новый плейлист", "New playlist"), "", name -> append(c, lib, name, tracks));
            return;
        }
        YumiGlassSheet sheet = new YumiGlassSheet(c, dark, animate, accent,
                tr("Додати до плейлиста", "Добавить в плейлист", "Add to playlist"), null);
        sheet.add(VectorIcon.PLUS, tr("Створити новий плейлист", "Создать новый плейлист", "Create new playlist"),
                () -> openNameInputSheet(c, dark, animate, accent,
                        tr("Новий плейлист", "Новый плейлист", "New playlist"), "", name -> append(c, lib, name, tracks)));
        for (int i = 0; i < names.size(); i++) {
            String n = names.get(i);
            String count = Integer.toString(lib.ids("list/" + n).size());
            if (i == 0) sheet.addSection(VectorIcon.QUEUE_LIST, n, count, false, () -> append(c, lib, n, tracks));
            else sheet.add(VectorIcon.QUEUE_LIST, n, count, false, () -> append(c, lib, n, tracks));
        }
        sheet.show();
    }

    private static void next(Context c, MessageObject m) {
        MediaController media = MediaController.getInstance();
        MessageObject playing = media.getPlayingMessageObject();
        ArrayList<MessageObject> queue = media.musicQueue();
        if (!MusicLibraryController.allowed(playing) || playing.currentAccount != m.currentAccount || !queue.contains(playing)) {
            Toast.makeText(c, tr("Спочатку увімкніть музику", "Сначала включите музыку", "Start playback first"), Toast.LENGTH_SHORT).show();
            return;
        }
        if (!MusicQueueOrder.insertNext(queue, playing, m, MusicLibraryController::key)) return;
        media.playMusicQueue(queue, playing, true);
        Toast.makeText(c, tr("Далі · ", "Далее · ", "Next · ") + m.getMusicTitle(), Toast.LENGTH_SHORT).show();
    }

    public static void add(Activity activity, MessageObject m) {
        MusicLibraryController lib = MusicLibraryController.getInstance(m.currentAccount);
        boolean isDark = Theme.isCurrentThemeDark();
        boolean anim = lib.prefs.getBoolean("animate", true);
        new YumiGlassSheet(activity, isDark, anim, 0xff8b5a72,
                m.getMusicTitle(), m.getMusicAuthor())
                .add(VectorIcon.LIBRARY_NOTES, tr("Зберегти в медіатеку", "Сохранить в медиатеку", "Save to library"), () -> {
                    if (lib.add("saved", m)) Toast.makeText(activity, tr("Додано", "Добавлено", "Added"), Toast.LENGTH_SHORT).show();
                })
                .add(VectorIcon.SKIP_NEXT, tr("Відтворити наступним", "Воспроизвести следующим", "Play next"),
                        () -> next(activity, m))
                .add(VectorIcon.PLAYLIST_ADD, tr("Додати до плейлиста", "Добавить в плейлист", "Add to playlist"),
                        () -> playlist(activity, lib, Collections.singletonList(m), isDark, anim, 0xff8b5a72))
                .show();
    }
}
