package org.telegram.ui.music;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.media.AudioManager;
import android.os.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import org.telegram.messenger.*;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.audioinfo.AudioInfo;
import org.telegram.messenger.yumigram.style.UiStyleManager;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AudioPlayerAlert;
import org.telegram.ui.Components.BackupImageView;
import java.util.ArrayList;
import java.util.Locale;
import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.ui.music.MusicUI.*;

public final class YumiMusicPlayer extends Dialog implements NotificationCenter.NotificationCenterDelegate {
    private static final int PICK_COVER = 6141, PICK_LRC = 6142;
    private static final Handler TIMER = new Handler(Looper.getMainLooper());
    private static Runnable sleep;
    private final MediaController media = MediaController.getInstance();
    private final LyricsRepository repository = new LyricsRepository();
    private final MusicLibraryController library;
    private final Activity activity;
    private final Theme.ResourcesProvider provider;
    private final int ink;
    private final boolean dark;
    private final boolean animate;
    private boolean dragging, paused, lyricsRequested;
    private MessageObject song, picking;
    private AudioInfo info;
    private DynamicBackgroundView background;
    private FrameLayout stage, artwork;
    private BackupImageView cover;
    private TextView title, artist, elapsed, remaining, favorite, placeholder, lyricsTab, queueTab;
    private ImageView play, shuffle, repeat;
    private SeekBar seek;
    private AudioManager audio;
    private SyncedLyricsView lyrics;
    private MusicQueueView queue;
    private int mode;

    public static Dialog open(Context c, Theme.ResourcesProvider provider) {
        MessageObject song = MediaController.getInstance().getPlayingMessageObject();
        Activity activity = AndroidUtilities.getActivity(c);
        if (activity == null || song == null || !song.isMusic() || song.getDocument() == null)
            return new AudioPlayerAlert(c, provider);
        return new YumiMusicPlayer(activity, provider, song);
    }

    private YumiMusicPlayer(Activity a, Theme.ResourcesProvider provider, MessageObject initial) {
        super(a, android.R.style.Theme_Material_NoActionBar);
        activity = a;
        this.provider = provider;
        library = new MusicLibraryController(initial.currentAccount);
        animate = library.prefs.getBoolean("animate", true);
        int theme = library.prefs.getInt("theme", 0);
        dark = theme == 0 ? (provider == null ? Theme.isCurrentThemeDark() : provider.isDark()) : theme == 1;
        ink = dark ? Color.WHITE : 0xff191822;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Context c = getContext();
        Window window = getWindow();
        window.setLayout(-1, -1);
        window.setStatusBarColor(dark ? 0xff171620 : 0xfff7f2f5);
        window.setNavigationBarColor(dark ? 0xff171620 : 0xfff7f2f5);
        if (!dark && Build.VERSION.SDK_INT >= 26)
            window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        if (!animate) window.setWindowAnimations(0);
        FrameLayout root = new FrameLayout(c);
        root.addView(background = new DynamicBackgroundView(c, dark));
        LinearLayout body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        int margin = dp(UiStyleManager.player().horizontalInset + 4);
        body.setPadding(margin, 0, margin, dp(10));
        root.addView(body);
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 35) root.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        boolean compact = AndroidUtilities.displaySize.y < dp(500);
        View grabber = new View(c);
        grabber.setBackground(rounded(dark ? 0x88ffffff : 0x66000000, 4));
        LinearLayout.LayoutParams grabberParams = new LinearLayout.LayoutParams(dp(38), dp(5));
        grabberParams.gravity = Gravity.CENTER_HORIZONTAL;
        grabberParams.topMargin = dp(7);
        grabberParams.bottomMargin = dp(4);
        body.addView(grabber, grabberParams);
        grabber.setOnClickListener(v -> dismiss());
        grabber.setContentDescription(tr("Згорнути плеєр", "Minimize player"));
        LinearLayout header = row(c);
        body.addView(header, -1, dp(compact ? 36 : 48));
        TextView close = button("⌄", 27, this::dismiss);
        close.setContentDescription(tr("Свернуть","Minimize"));
        header.addView(close, dp(46), -1);
        TextView brand = button("YUMI MUSIC", 12, this::library);
        brand.setLetterSpacing(.15f);
        weight(header, brand);
        TextView options = button("•••", 18, this::menu);
        options.setContentDescription(tr("Настройки плеера","Player settings"));
        header.addView(options, dp(46), -1);
        stage = new FrameLayout(c);
        body.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));
        artwork = new FrameLayout(c);
        stage.addView(artwork, new FrameLayout.LayoutParams(1, 1, Gravity.CENTER));
        stage.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            int side = Math.max(1, Math.min(r-l,b-t) - dp(24));
            if (artwork.getLayoutParams().width != side)
                artwork.setLayoutParams(new FrameLayout.LayoutParams(side, side, Gravity.CENTER));
        });
        artwork.setElevation(dp(12));
        artwork.setClipToOutline(true);
        placeholder = label(c, "", 26, Color.WHITE);
        placeholder.setGravity(Gravity.CENTER);
        placeholder.setPadding(dp(16), 0, dp(16), 0);
        artwork.addView(placeholder);
        artwork.addView(cover = new BackupImageView(c));
        stage.addView(lyrics = new SyncedLyricsView(c, ink, animate));
        stage.addView(queue = new MusicQueueView(c, ink, animate));
        lyrics.setVisibility(View.GONE);
        queue.setVisibility(View.GONE);
        swipe(artwork);
        swipe(brand);
        LinearLayout meta = row(c);
        body.addView(meta, -1, dp(compact ? 52 : 66));
        LinearLayout names = new LinearLayout(c);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setGravity(Gravity.CENTER_VERTICAL);
        weight(meta, names);
        names.addView(title = label(c, "", 21, ink));
        title.setTypeface(Typeface.DEFAULT_BOLD);
        names.addView(artist = label(c, "", 16, ink));
        artist.setAlpha(.72f);
        for (TextView name : new TextView[]{title, artist}) {
            name.setSingleLine();
            name.setEllipsize(TextUtils.TruncateAt.END);
        }
        meta.addView(favorite = button("♡", 30, this::favorite), dp(48), -1);
        body.addView(seek = slider(), -1, dp(32));
        LinearLayout times = row(c);
        body.addView(times, -1, dp(19));
        weight(times, elapsed = label(c, "", 12, ink));
        times.addView(remaining = label(c, "", 12, ink));
        LinearLayout controls = row(c);
        body.addView(controls, -1, dp(compact ? 48 : 68));
        shuffle = icon(controls, R.drawable.player_new_shuffle, tr("Перемешать","Shuffle"), () -> {
            media.setPlaybackOrderType(SharedConfig.shuffleMusic ? 0 : 2);
            order();
        });
        icon(controls, R.drawable.ic_action_previous, tr("Назад","Previous"), media::playPreviousMessage);
        play = icon(controls, R.drawable.ic_action_play, tr("Пауза или воспроизведение","Play or pause"), () -> {
            if (media.isMessagePaused()) media.playMessage(song); else media.pauseMessage(song);
        });
        play.setScaleX(1.3f);
        play.setScaleY(1.3f);
        icon(controls, R.drawable.ic_action_next, tr("Далее","Next"), media::playNextMessage);
        repeat = icon(controls, R.drawable.player_new_repeatall, tr("Повтор","Repeat"), () -> {
            SharedConfig.setRepeatMode((SharedConfig.repeatMode + 1) % 3);
            order();
        });
        audio = (AudioManager)c.getSystemService(Context.AUDIO_SERVICE);
        LinearLayout tabs = row(c);
        tabs.setBackground(rounded(dark ? 0x20ffffff : 0x55ffffff, 24));
        body.addView(tabs, -1, dp(48));
        weight(tabs, lyricsTab = button(tr("Текст","Lyrics"), 14, () -> mode(1)));
        weight(tabs, button(tr("Музыка","Library"), 14, this::library));
        weight(tabs, queueTab = button(tr("Очередь","Queue"), 14, () -> mode(2)));
        View homeIndicator = new View(c);
        homeIndicator.setBackground(rounded(dark ? 0xfff6f3f5 : 0xff24212a, 4));
        LinearLayout.LayoutParams homeIndicatorParams = new LinearLayout.LayoutParams(dp(108), dp(4));
        homeIndicatorParams.gravity = Gravity.CENTER_HORIZONTAL;
        homeIndicatorParams.topMargin = dp(12);
        body.addView(homeIndicator, homeIndicatorParams);
        if (animate) {
            body.setTranslationY(AndroidUtilities.displaySize.y * .45f);
            body.setAlpha(0);
            body.animate().translationY(0).alpha(1).setDuration(320).start();
        }
    }

    private TextView button(String name, int size, Runnable callback) {
        TextView b = label(getContext(), name, size, ink);
        b.setGravity(Gravity.CENTER);
        action(b, callback);
        return b;
    }

    private ImageView icon(LinearLayout row, int drawable, String description, Runnable callback) {
        ImageView icon = new ImageView(getContext());
        icon.setImageResource(drawable);
        icon.setColorFilter(ink);
        icon.setContentDescription(description);
        icon.setPadding(dp(12), dp(14), dp(12), dp(14));
        action(icon, callback);
        weight(row, icon);
        return icon;
    }

    private void swipe(View target) {
        target.setOnTouchListener(new View.OnTouchListener() {
            float x, y;
            @Override public boolean onTouch(View view, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    x = e.getRawX();
                    y = e.getRawY();
                } else if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                    float dx = e.getRawX() - x, dy = e.getRawY() - y;
                    if (dy > dp(65) && dy > Math.abs(dx)) dismiss();
                    else if (Math.abs(dx) > dp(55) && Math.abs(dx) > Math.abs(dy)) {
                        if (dx > 0) media.playPreviousMessage(); else media.playNextMessage();
                    } else view.performClick();
                }
                return true;
            }
        });
    }

    private SeekBar slider() {
        SeekBar bar = new SeekBar(getContext());
        bar.setMax(10000);
        bar.setContentDescription(tr("Перемотка","Seek"));
        bar.setThumbTintList(ColorStateList.valueOf(ink));
        bar.setProgressTintList(ColorStateList.valueOf(ink));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar b) { dragging = true; }
            public void onStopTrackingTouch(SeekBar b) {
                dragging = false;
                media.seekToProgress(song, b.getProgress()/10000f);
            }
            public void onProgressChanged(SeekBar b, int value, boolean user) {
                if (!user) return;
                time((long)(song.getDuration() * value / 10));
                if (!dragging) media.seekToProgress(song, value/10000f);
            }
        });
        return bar;
    }

    private static String clock(long seconds) {
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    private void time(long ms) {
        elapsed.setText(clock(ms / 1000));
        remaining.setText("−" + clock(Math.max(0, (long)song.getDuration() - ms / 1000)));
    }

    private void order() {
        shuffle.setAlpha(SharedConfig.shuffleMusic ? 1f : .5f);
        repeat.setAlpha(SharedConfig.repeatMode == 0 ? .5f : 1f);
        repeat.setImageResource(SharedConfig.repeatMode == 2 ? R.drawable.player_new_repeatone : R.drawable.player_new_repeatall);
        if (mode == 2) queue.refresh();
    }

    private void mode(int value) {
        mode = mode == value ? 0 : value;
        artwork.setVisibility(mode == 0 ? View.VISIBLE : View.GONE);
        lyrics.setVisibility(mode == 1 ? View.VISIBLE : View.GONE);
        queue.setVisibility(mode == 2 ? View.VISIBLE : View.GONE);
        lyricsTab.setBackground(mode == 1 ? rounded(0x44ffffff, 24) : null);
        queueTab.setBackground(mode == 2 ? rounded(0x44ffffff, 24) : null);
        if (mode == 1 && !lyricsRequested) loadLyrics();
        if (mode == 2) queue.refresh();
        if (animate) {
            stage.setAlpha(.4f);
            stage.animate().alpha(1f).setDuration(230).start();
        }
    }

    private void loadLyrics() {
        lyricsRequested = true;
        lyrics.display(song, new ArrayList<>(), tr("Ищем текст…","Finding lyrics…"), false);
        repository.load(library, song, info == null ? null : info.getLyrics(), info == null ? null : info.getAlbum(),
                (lines, text, instrumental) -> lyrics.display(song, lines, text, instrumental));
    }

    private void bind(MessageObject current) {
        repository.cancel();
        song = current;
        info = media.getAudioInfo();
        lyricsRequested = false;
        title.setText(song.getMusicTitle());
        artist.setText(song.getMusicAuthor());
        placeholder.setText(song.getMusicTitle());
        updateFavorite();
        ArtworkManager.bind(cover, song, false, tone -> {
            background.tint(tone, animate);
            artwork.setBackground(rounded(tone, UiStyleManager.player().expandedCoverRadius));
        });
        if (animate) {
            artwork.setAlpha(.25f);
            artwork.animate().alpha(1).setDuration(300).start();
        }
        if (mode == 1) loadLyrics();
        dragging = false;
        paused = !media.isMessagePaused();
        order();
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            MessageObject now = media.getPlayingMessageObject();
            if (now == null || !now.isMusic() || now.getDocument() == null || now.currentAccount != library.account) {
                dismiss();
                return;
            }
            if (now != song || media.getAudioInfo() != info) bind(now);
            else if (mode == 2 && queue.getAdapter().getItemCount() != media.getPlaylist().size()) queue.refresh();
            if (paused != media.isMessagePaused()) {
                paused = media.isMessagePaused();
                play.setImageResource(paused ? R.drawable.ic_action_play : R.drawable.ic_action_pause);
                float size = paused ? .84f : 1f;
                artwork.animate().scaleX(size).scaleY(size).setDuration(animate ? 300 : 0).start();
            }
            long position = Math.max(0, media.getCurrentPosition());
            if (!dragging) {
                seek.setProgress((int)(position * 10 / Math.max(1, song.getDuration())));
                time(position);
            }
            if (mode == 1) lyrics.update(position);
            if (mode == 2 && animate && !paused) queue.pulse(position);
            stage.postDelayed(this, mode == 1 || mode == 2 ? 100 : 300);
        }
    };

    @Override protected void onStart() {
        super.onStart();
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.onActivityResultReceived);
        NotificationCenter.getInstance(library.account).addObserver(this, NotificationCenter.musicDidLoad);
        NotificationCenter.getInstance(library.account).addObserver(this, NotificationCenter.moreMusicDidLoad);
        MessageObject now = media.getPlayingMessageObject();
        if (now != null && now.currentAccount == library.account && now.isMusic() && now.getDocument() != null) bind(now);
        stage.post(tick);
    }

    @Override protected void onStop() {
        NotificationCenter.getInstance(library.account).removeObserver(this, NotificationCenter.musicDidLoad);
        NotificationCenter.getInstance(library.account).removeObserver(this, NotificationCenter.moreMusicDidLoad);
        stage.removeCallbacks(tick);
        repository.cancel();
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.onActivityResultReceived);
        super.onStop();
    }

    private void updateFavorite() {
        favorite.setVisibility(MusicLibraryController.allowed(song) ? View.VISIBLE : View.INVISIBLE);
        favorite.setText(library.ids("favorites").contains(MusicLibraryController.key(song)) ? "♥" : "♡");
        favorite.setContentDescription(tr("Избранное","Favorites"));
    }

    private void favorite() {
        if (library.ids("favorites").contains(MusicLibraryController.key(song))) library.remove("favorites", song);
        else library.add("favorites", song);
        updateFavorite();
    }

    private void library() {
        MusicLibraryDialog dialog = new MusicLibraryDialog(activity, library.account);
        dialog.fromPlayer = true;
        dialog.show();
    }

    private void choose(String[] choices, java.util.function.IntConsumer callback) {
        new AlertDialog.Builder(getContext()).setItems(choices, (d, i) -> callback.accept(i)).show();
    }

    private void menu() {
        choose(new String[]{tr("Скорость","Speed") + "  " + media.getPlaybackSpeed(true) + "×",
                tr("Таймер сна","Sleep timer"), tr("Добавить в плейлист","Add to playlist"),
                tr("Сохранить очередь","Save queue"), tr("Импорт текста .lrc","Import .lrc"),
                tr("Выбрать обложку","Choose artwork"), tr("Тема","Theme"),
                tr("Анимации","Animations") + (animate ? " ✓" : ""),
                tr("Поиск в LRCLIB и iTunes","LRCLIB and iTunes lookup") + (library.prefs.getBoolean("online", true) ? " ✓" : ""),
                tr("Аудиоустройства","Audio devices"), tr("Плеер Telegram","Telegram player")}, i -> {
            switch (i) {
                case 0:
                    float[] speeds = {.5f,.8f,1f,1.2f,1.5f,1.8f,2f};
                    choose(new String[]{"0.5×","0.8×","1×","1.2×","1.5×","1.8×","2×"}, n -> media.setPlaybackSpeed(true, speeds[n]));
                    break;
                case 1:
                    choose(new String[]{tr("Отключить","Off"),"15 min","30 min","45 min","60 min"}, n -> {
                        if (sleep != null) TIMER.removeCallbacks(sleep);
                        int account = library.account;
                        if (n > 0) TIMER.postDelayed(sleep = () -> {
                            MediaController controller = MediaController.getInstance();
                            MessageObject playing = controller.getPlayingMessageObject();
                            if (playing != null && playing.isMusic() && playing.currentAccount == account) controller.pauseMessage(playing);
                        }, n * 900000L);
                    });
                    break;
                case 2: MusicLibraryDialog.playlist(activity, library, java.util.Collections.singletonList(song)); break;
                case 3: MusicLibraryDialog.playlist(activity, library, media.musicQueue()); break;
                case 4: case 5:
                    picking = song;
                    Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                            .setType(i == 5 ? "image/*" : "*/*");
                    try { activity.startActivityForResult(pick, i == 5 ? PICK_COVER : PICK_LRC); }
                    catch (ActivityNotFoundException e) { picking = null; error(); }
                    break;
                case 6:
                    choose(new String[]{tr("Как в приложении","App theme"),tr("Тёмная","Dark"),tr("Светлая","Light")}, n -> {
                        library.prefs.edit().putInt("theme", n).apply();
                        reopen();
                    });
                    break;
                case 7:
                    library.prefs.edit().putBoolean("animate", !animate).apply();
                    reopen();
                    break;
                case 8:
                    library.prefs.edit().putBoolean("online", !library.prefs.getBoolean("online", true)).apply();
                    bind(song);
                    break;
                case 9:
                    devices();
                    break;
                case 10:
                    dismiss();
                    new AudioPlayerAlert(activity, provider).show();
                    break;
            }
        });
    }

    private void devices() {
        android.media.MediaRouter router = (android.media.MediaRouter)activity.getSystemService(Context.MEDIA_ROUTER_SERVICE);
        int type = android.media.MediaRouter.ROUTE_TYPE_LIVE_AUDIO;
        ArrayList<android.media.MediaRouter.RouteInfo> routes = new ArrayList<>();
        ArrayList<String> labels = new ArrayList<>();
        for (int i = 0; i < router.getRouteCount(); i++) {
            android.media.MediaRouter.RouteInfo route = router.getRouteAt(i);
            if (route.isEnabled() && (route.getSupportedTypes() & type) != 0) {
                routes.add(route);
                labels.add(route.getName() + (router.getSelectedRoute(type) == route ? " ✓" : ""));
            }
        }
        labels.add(tr("Настройки Bluetooth", "Bluetooth settings"));
        choose(labels.toArray(new String[0]), i -> {
            if (i < routes.size()) router.selectRoute(type, routes.get(i));
            else {
                Intent settings = new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS);
                if (settings.resolveActivity(activity.getPackageManager()) != null) activity.startActivity(settings);
                else audio.adjustVolume(AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI);
            }
        });
    }

    public boolean awaitingPicker() {
        return picking != null;
    }

    private void reopen() {
        dismiss();
        open(activity, provider).show();
    }

    private void error() {
        Toast.makeText(activity, tr("Не удалось прочитать файл","Could not read file"), Toast.LENGTH_SHORT).show();
    }

    @Override public void didReceivedNotification(int id, int account, Object... args) {
        if (id != NotificationCenter.onActivityResultReceived) {
            if (mode == 2) queue.post(queue::refresh);
            return;
        }
        int code = (int)args[0];
        if (picking == null || code != PICK_COVER && code != PICK_LRC) return;
        MessageObject target = picking;
        picking = null;
        Intent data = (Intent)args[2];
        if ((int)args[1] != Activity.RESULT_OK || data == null || data.getData() == null ||
                !"content".equals(data.getData().getScheme())) return;
        ArtworkManager.importFile(library, target, data.getData(), code == PICK_COVER, () -> {
            if (isShowing() && target == song) bind(song);
        }, this::error);
    }
}
