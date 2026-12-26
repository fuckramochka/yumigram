package org.telegram.ui.music;

import android.app.Activity;
import android.app.Dialog;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.*;
import android.text.TextUtils;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import org.telegram.messenger.*;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.audioinfo.AudioInfo;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.messenger.yumigram.player.YumiMusicLibrary;
import org.telegram.messenger.yumigram.player.YumiPlayerController;
import org.telegram.messenger.yumigram.style.UiStyleManager;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.AudioPlayerAlert;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.PlayPauseDrawable;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.YumiEqualizerView;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;
import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.ui.music.MusicUI.*;

/**
 * Pixel-perfect Apple Music-inspired Yumi Music Player:
 * - Living saturated ambient mesh backdrop + audio-reactive beat glow
 * - Dynamic colored ambient shadow + specular glass rim + spring pause scaling on artwork
 * - Animated .alt compact header morphing in Lyrics & Queue modes
 * - Interactive drag-to-dismiss sheet & horizontal artwork track-swipe on SpringAnimation
 * - Expanding pill YumiSeekBar with buffering shimmer, fine-scrubbing & timestamp nudge
 * - Optically balanced custom rounded Apple vector icons + active mode dots
 * - Floating liquid-glass bottom dock with spring-sliding active pill indicator
 * - 100% frosted glass YumiGlassSheet dialogs (Speed slider, Equalizer, Sleep timer, Menu, Devices)
 */
public final class YumiMusicPlayer extends Dialog implements
        NotificationCenter.NotificationCenterDelegate,
        Choreographer.FrameCallback {

    private static final int PICK_COVER = 6141, PICK_LRC = 6142;

    private final MediaController media = MediaController.getInstance();
    private final LyricsRepository repository = new LyricsRepository();
    private final MusicLibraryController library;
    private final Runnable favoriteRefreshListener = this::updateFavorite;
    private final Activity activity;
    private final Theme.ResourcesProvider provider;
    private final int ink;
    private final boolean dark;
    private final boolean animate;

    private final StringBuilder elapsedBuf = new StringBuilder(10);
    private final StringBuilder remainingBuf = new StringBuilder(10);

    private boolean paused, lyricsRequested, frameRunning;
    private final PlayerPositionClock positionClock = new PlayerPositionClock();
    private long lastDisplayedSec = -1;
    private long lastDisplayedTotalSec = -1;
    private int currentAccent = 0xff9a586a;
    private MessageObject song, picking;
    private AudioInfo info;

    private FrameLayout root;
    private LinearLayout body;
    private DynamicBackgroundView background;

    private LinearLayout compactHeader;
    private BackupImageView compactCover;
    private TextView compactTitle, compactArtist;
    private ImageView compactFav, compactMore;

    private FrameLayout stage;
    private ArtworkShadowHost artworkHost;
    private FrameLayout artworkCard;
    private View artworkPlaceholderBg;
    private ImageView artworkPlaceholderNote;
    private BackupImageView cover;
    private SyncedLyricsView lyrics;
    private YumiGlassSheet lyricsTimingSheet;
    private MusicQueueView queue;

    private LinearLayout metaRow;
    private TextView title, artist, elapsed, remaining;
    private long[] localMarks = new long[0];
    private long localMarkGeneration;
    private long localMarkDuration = -1;
    private LinearLayout timesRow;
    private TextView speedChip, sleepChip, scrubHint;
    private ImageView favorite, moreBtn, play, shuffle, repeat;
    private View shuffleDot, repeatDot;
    private PlayPauseDrawable playGlyph;
    private YumiSeekBar seek;

    private YumiMusicDockLayout dockContainer;
    private View dockSlidingPill;
    private YumiMusicDockTab lyricsTab, libraryTab, queueTab, audioTab;
    private int dockPillRequest;
    private SpringAnimation dockPillSpring;
    private AudioManager audio;
    private int mode;
    private long lastSleepChipUpdateMs;
    private final int selectedAccountAtOpen;

    private final Runnable sleepRefreshListener = () -> {
        if (isShowing()) updateSleepChip();
    };

    private final Handler repeatSeekHandler = new Handler(Looper.getMainLooper());
    private final TrackSeekGesture<MessageObject> scrubGesture = new TrackSeekGesture<>();

    public static Dialog open(Context c, Theme.ResourcesProvider provider) {
        MessageObject song = MediaController.getInstance().getPlayingMessageObject();
        Activity activity = AndroidUtilities.getActivity(c);
        if (activity == null || song == null || !song.isMusic() || song.getDocument() == null) {
            return new AudioPlayerAlert(c, provider);
        }
        return new YumiMusicPlayer(activity, provider, song);
    }

    private YumiMusicPlayer(Activity a, Theme.ResourcesProvider provider, MessageObject initial) {
        super(a, android.R.style.Theme_Material_NoActionBar);
        activity = a;
        selectedAccountAtOpen = UserConfig.selectedAccount;
        this.provider = provider;
        library = MusicLibraryController.getInstance(initial.currentAccount);
        animate = library.prefs.getBoolean("animate", true);
        int theme = library.prefs.getInt("theme", 0);
        dark = theme == 0 ? (provider == null ? Theme.isCurrentThemeDark() : provider.isDark()) : theme == 1;
        ink = dark ? Color.WHITE : 0xff181622;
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
            if (!animate) window.setWindowAnimations(0);
        }

        root = new FrameLayout(c);
        root.setClipChildren(false);
        background = new DynamicBackgroundView(c, dark, animate);
        root.addView(background, new FrameLayout.LayoutParams(-1, -1));

        body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setClipChildren(false);
        body.setClipToPadding(false);
        int baseMargin = dp(Math.max(24, UiStyleManager.player().horizontalInset + 8));
        body.setPadding(baseMargin, 0, baseMargin, dp(8));
        root.addView(body, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        ViewCompat.setOnApplyWindowInsetsListener(body, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(baseMargin + bars.left, Math.max(dp(6), bars.top), baseMargin + bars.right, dp(8) + bars.bottom);
            return insets;
        });

        boolean compact = AndroidUtilities.displaySize.y < dp(560);

        // Minimalist Apple Music top grabber bar (maximizes square artwork stage height!)
        FrameLayout grabberHit = new FrameLayout(c);
        View grabber = new View(c);
        grabber.setBackground(rounded(ColorUtils.setAlphaComponent(ink, dark ? 150 : 110), 4));
        grabberHit.addView(grabber, new FrameLayout.LayoutParams(dp(40), dp(5), Gravity.CENTER));
        grabberHit.setContentDescription(tr("Згорнути плеєр", "Свернуть плеер", "Minimize player"));
        body.addView(grabberHit, -1, dp(compact ? 24 : 30));
        attachVerticalDismissGesture(grabberHit, this::dismissAnimated);

        // Compact Now-Playing Header (smoothly morphs in during Lyrics/Queue mode like YumiMusic.html .alt)
        compactHeader = row(c);
        compactHeader.setPadding(0, dp(2), 0, dp(8));
        compactHeader.setVisibility(View.GONE);
        FrameLayout miniCoverWrap = new FrameLayout(c);
        compactCover = new BackupImageView(c);
        compactCover.setRoundRadius(dp(9));
        miniCoverWrap.addView(compactCover, new FrameLayout.LayoutParams(-1, -1));
        View miniRim = new View(c);
        miniRim.setBackground(glassPill(0x00000000, ColorUtils.setAlphaComponent(ink, dark ? 42 : 24), 9));
        miniCoverWrap.addView(miniRim, new FrameLayout.LayoutParams(-1, -1));
        action(miniCoverWrap, () -> mode(0));
        compactHeader.addView(miniCoverWrap, new LinearLayout.LayoutParams(dp(50), dp(50)));

        LinearLayout compactNames = new LinearLayout(c);
        compactNames.setOrientation(LinearLayout.VERTICAL);
        compactNames.setPadding(dp(12), 0, dp(8), 0);
        compactTitle = label(c, "", 17, ink);
        compactTitle.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        if (Build.VERSION.SDK_INT >= 21) compactTitle.setLetterSpacing(-0.02f);
        compactTitle.setSingleLine();
        compactTitle.setEllipsize(TextUtils.TruncateAt.END);
        compactArtist = label(c, "", 15, ColorUtils.setAlphaComponent(ink, 178));
        compactArtist.setSingleLine();
        compactArtist.setEllipsize(TextUtils.TruncateAt.END);
        compactNames.addView(compactTitle);
        compactNames.addView(compactArtist);
        action(compactNames, () -> mode(0));
        compactHeader.addView(compactNames, new LinearLayout.LayoutParams(0, -2, 1f));

        compactFav = circularGlassButton(c, VectorIcon.HEART_OUTLINE, 17, tr("Улюблені", "Избранное", "Favorites"), this::favorite);
        compactHeader.addView(compactFav, dp(34), dp(34));

        compactMore = circularGlassButton(c, VectorIcon.MORE_DOTS, 17, tr("Меню", "Меню", "Menu"), this::menu);
        LinearLayout.LayoutParams cmLp = new LinearLayout.LayoutParams(dp(34), dp(34));
        cmLp.leftMargin = dp(8);
        compactHeader.addView(compactMore, cmLp);
        body.addView(compactHeader, -1, dp(60));

        // Center Stage (Artwork with colored ambient shadow / Synced Lyrics / Queue)
        stage = new FrameLayout(c);
        stage.setClipChildren(false);
        stage.setClipToPadding(false);
        body.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1f));

        artworkHost = new ArtworkShadowHost(c, dark);
        artworkHost.setClipChildren(false);
        artworkHost.setClipToPadding(false);
        stage.addView(artworkHost, new FrameLayout.LayoutParams(-1, -1));

        artworkCard = new FrameLayout(c);
        artworkCard.setClipToOutline(true);
        int coverRadiusDp = Math.max(14, Math.min(22, UiStyleManager.player().expandedCoverRadius));
        artworkCard.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(coverRadiusDp));
            }
        });
        artworkHost.addView(artworkCard, new FrameLayout.LayoutParams(1, 1, Gravity.CENTER));
        artworkHost.bindCard(artworkCard);

        // Designer 2-tone gradient placeholder + centered subtle vector music note
        artworkPlaceholderBg = new View(c);
        artworkCard.addView(artworkPlaceholderBg, new FrameLayout.LayoutParams(-1, -1));
        artworkPlaceholderNote = new ImageView(c);
        artworkPlaceholderNote.setImageDrawable(new VectorIcon(VectorIcon.LIBRARY_NOTES, 0x55ffffff));
        artworkCard.addView(artworkPlaceholderNote, new FrameLayout.LayoutParams(dp(72), dp(72), Gravity.CENTER));

        cover = new BackupImageView(c);
        cover.setRoundRadius(dp(coverRadiusDp));
        artworkCard.addView(cover, new FrameLayout.LayoutParams(-1, -1));

        // 0.75dp inner specular glass rim over artwork
        View specularRim = new View(c);
        specularRim.setBackground(glassPill(0x00000000, ColorUtils.setAlphaComponent(ink, dark ? 44 : 24), coverRadiusDp));
        artworkCard.addView(specularRim, new FrameLayout.LayoutParams(-1, -1));

        stage.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int availW = r - l;
            int availH = b - t;
            int side = Math.max(1, Math.min(availW - dp(8), availH - dp(26)));
            ViewGroup.LayoutParams lp = artworkCard.getLayoutParams();
            if (lp.width != side || lp.height != side) {
                artworkCard.setLayoutParams(new FrameLayout.LayoutParams(side, side, Gravity.CENTER));
            }
        });

        lyrics = new SyncedLyricsView(c, ink, dark, animate);
        lyrics.bindLibrary(library);
        lyrics.setVisibility(View.GONE);
        stage.addView(lyrics, new FrameLayout.LayoutParams(-1, -1));

        queue = new MusicQueueView(c, ink, dark, animate, q -> openPlaylistSheet(q));
        queue.setVisibility(View.GONE);
        stage.addView(queue, new FrameLayout.LayoutParams(-1, -1));

        attachArtworkGestures(artworkCard);

        // Full Track Meta Row (22sp bold title + 17.5sp tappable artist + circular frosted Heart & More)
        metaRow = row(c);
        metaRow.setPadding(0, dp(4), 0, dp(4));
        body.addView(metaRow, -1, dp(compact ? 58 : 70));

        LinearLayout names = new LinearLayout(c);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setGravity(Gravity.CENTER_VERTICAL);
        names.setPadding(0, 0, dp(10), 0);
        weight(metaRow, names);

        title = label(c, "", 22, ink);
        title.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        if (Build.VERSION.SDK_INT >= 21) title.setLetterSpacing(-0.025f);
        title.setSingleLine();
        title.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        title.setMarqueeRepeatLimit(-1);
        title.setSelected(true);
        names.addView(title);

        artist = label(c, "", 17.5f, ColorUtils.setAlphaComponent(ink, 178));
        if (Build.VERSION.SDK_INT >= 21) artist.setLetterSpacing(-0.015f);
        artist.setSingleLine();
        artist.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams artLp = new LinearLayout.LayoutParams(-1, -2);
        artLp.topMargin = dp(2);
        action(artist, this::openArtistInLibrary);
        names.addView(artist, artLp);

        favorite = circularGlassButton(c, VectorIcon.HEART_OUTLINE, 18, tr("Улюблені", "Избранное", "Favorites"), this::favorite);
        metaRow.addView(favorite, dp(36), dp(36));

        moreBtn = circularGlassButton(c, VectorIcon.MORE_DOTS, 18, tr("Меню", "Меню", "Menu"), this::menu);
        LinearLayout.LayoutParams moreLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        moreLp.leftMargin = dp(10);
        metaRow.addView(moreBtn, moreLp);

        // Expanding Pill Scrubber (YumiSeekBar)
        seek = new YumiSeekBar(c, ink, dark);
        seek.setContentDescription(tr("Перемотка", "Перемотка", "Seek"));
        seek.setListener(new YumiSeekBar.Listener() {
            @Override public void onStartScrub() {
                scrubGesture.begin(song, media.getPlayingMessageObject());
                scrubHint.setVisibility(View.INVISIBLE);
                if (animate) timesRow.animate().translationY(dp(3)).setDuration(140).start();
            }
            @Override public void onScrub(float progress, float precision) {
                MessageObject target = scrubGesture.preview(song, media.getPlayingMessageObject());
                if (target == null) return;
                long durationMs = displayedDurationMs();
                if (durationMs <= 0) return;
                long ms = PlayerPositionClock.seekPositionMs(durationMs, progress);
                updateTimestamps(ms, true);
                if (precision < 0.99f) {
                    scrubHint.setText(precision <= 0.3f
                            ? tr("Точність 0.25×", "Точность 0.25×", "Fine 0.25×")
                            : tr("Точність 0.5×", "Точность 0.5×", "Fine 0.5×"));
                    scrubHint.setVisibility(View.VISIBLE);
                } else {
                    scrubHint.setVisibility(View.INVISIBLE);
                }
            }
            @Override public void onFinishScrub(float progress) {
                clearScrubHint();
                commitSeek(scrubGesture.finish(song, media.getPlayingMessageObject()), progress);
            }
            @Override public void onFinishLocalMark(long millis, float fraction) {
                clearScrubHint();
                if (!seekLocalMark(scrubGesture.finish(song, media.getPlayingMessageObject()), millis)) {
                    restoreScrubPosition();
                }
            }
            @Override public boolean canSeekLocalMark(long millis) {
                return isLocalMarkAvailable(song, millis);
            }
            @Override public boolean onAccessibilityLocalMark(long millis) {
                return !seek.isDragging() && seekLocalMark(song, millis);
            }
            @Override public boolean canSeek() {
                return TrackSeekGesture.isCurrent(song, song, media.getPlayingMessageObject())
                        && song.getDuration() > 0;
            }
            @Override public boolean onAccessibilitySeek(float progress) {
                return commitSeek(song, progress);
            }
            @Override public void onCancelScrub() {
                scrubGesture.cancel();
                clearScrubHint();
                restoreScrubPosition();
            }
        });
        body.addView(seek, -1, dp(30));

        // Tabular Timestamps + Fine-Scrubbing Hint
        timesRow = row(c);
        body.addView(timesRow, -1, dp(18));
        elapsed = tabularLabel(c, "0:00", 12, ColorUtils.setAlphaComponent(ink, 165));
        elapsed.setTypeface(Typeface.DEFAULT_BOLD);
        elapsed.setOnLongClickListener(v -> markElapsed());
        elapsed.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.removeAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_LONG_CLICK);
                long current = isEligibleLocalTrack(song) ? media.getProgressMs(song) : -1;
                boolean available = !seek.isDragging() && isLocalMarkAvailable(song, current);
                info.setLongClickable(available);
                if (available) {
                    info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(
                            android.view.accessibility.AccessibilityNodeInfo.ACTION_LONG_CLICK,
                            org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.AccSaveLocalAudioMark)));
                }
            }

            @Override public boolean performAccessibilityAction(View host, int action, android.os.Bundle args) {
                if (action == android.view.accessibility.AccessibilityNodeInfo.ACTION_LONG_CLICK) return markElapsed();
                return super.performAccessibilityAction(host, action, args);
            }
        });
        timesRow.addView(elapsed, -2, -2);

        scrubHint = label(c, "", 11, ColorUtils.setAlphaComponent(ink, 210));
        scrubHint.setGravity(Gravity.CENTER);
        scrubHint.setVisibility(View.INVISIBLE);
        weight(timesRow, scrubHint);

        remaining = tabularLabel(c, "−0:00", 12, ColorUtils.setAlphaComponent(ink, 165));
        remaining.setTypeface(Typeface.DEFAULT_BOLD);
        timesRow.addView(remaining, -2, -2);

        // Keep playback speed and the active sleep timer; audio details and EQ live in the menu.
        LinearLayout chips = row(c);
        chips.setPadding(0, dp(4), 0, dp(2));
        speedChip = infoChip(c, "1.0×", this::openSpeedSheet);
        sleepChip = infoChip(c, "", this::openSleepTimerSheet);
        sleepChip.setVisibility(View.GONE);
        chips.addView(speedChip);
        chips.addView(sleepChip);
        body.addView(chips, -1, dp(28));

        // Optically Balanced Apple Music Transport Controls
        LinearLayout controls = row(c);
        controls.setClipChildren(false);
        body.addView(controls, -1, dp(compact ? 64 : 84));

        // Shuffle + active indicator dot
        LinearLayout shuffleBox = modeToggleColumn(c, VectorIcon.SHUFFLE, 20,
                tr("Перемішати", "Перемешать", "Shuffle"), () -> {
            media.setPlaybackOrderType(SharedConfig.shuffleMusic ? 0 : 2);
            order();
        });
        shuffle = (ImageView) shuffleBox.getChildAt(0);
        shuffleDot = shuffleBox.getChildAt(1);
        controls.addView(shuffleBox, new LinearLayout.LayoutParams(dp(42), dp(48)));

        // Prev (rounded Apple double-chevron + hold for -10s)
        FrameLayout prevWrap = transportIconButton(c, VectorIcon.SKIP_PREV, 30,
                tr("Назад", "Назад", "Previous"), media::playPreviousMessage);
        attachHoldFastSeek(prevWrap, -10_000L);
        weight(controls, prevWrap);

        // Hero Play/Pause circular tactile glass/solid button with subtle outer glow halo
        FrameLayout playHalo = new FrameLayout(c);
        int haloSize = dp(compact ? 62 : 74);
        int playSize = dp(compact ? 56 : 66);
        View haloRing = new View(c);
        haloRing.setBackground(circle(ColorUtils.setAlphaComponent(ink, dark ? 24 : 14)));
        playHalo.addView(haloRing, new FrameLayout.LayoutParams(haloSize, haloSize, Gravity.CENTER));

        play = new ImageView(c);
        playGlyph = new PlayPauseDrawable(28);
        playGlyph.setColorFilter(new PorterDuffColorFilter(dark ? 0xff14121c : Color.WHITE, PorterDuff.Mode.SRC_IN));
        play.setImageDrawable(playGlyph);
        playGlyph.setParent(play);
        play.setScaleType(ImageView.ScaleType.CENTER);
        play.setBackground(circle(ink));
        play.setElevation(dp(8));
        play.setContentDescription(tr("Пауза або відтворення", "Пауза или воспроизведение", "Play or pause"));
        action(play, () -> {
            if (song == null) return;
            if (media.isMessagePaused()) media.playMessage(song);
            else media.pauseMessage(song);
        });
        attachSpringPress(play, animate, 0.88f, false);
        playHalo.addView(play, new FrameLayout.LayoutParams(playSize, playSize, Gravity.CENTER));
        controls.addView(playHalo, new LinearLayout.LayoutParams(haloSize + dp(8), haloSize + dp(4)));

        // Next (rounded Apple double-chevron + hold for +10s)
        FrameLayout nextWrap = transportIconButton(c, VectorIcon.SKIP_NEXT, 30,
                tr("Далі", "Далее", "Next"), media::playNextMessage);
        attachHoldFastSeek(nextWrap, 10_000L);
        weight(controls, nextWrap);

        // Repeat + active indicator dot
        LinearLayout repeatBox = modeToggleColumn(c, VectorIcon.REPEAT, 20,
                tr("Повтор", "Повтор", "Repeat"), () -> {
            SharedConfig.setRepeatMode((SharedConfig.repeatMode + 1) % 3);
            order();
        });
        repeat = (ImageView) repeatBox.getChildAt(0);
        repeatDot = repeatBox.getChildAt(1);
        controls.addView(repeatBox, new LinearLayout.LayoutParams(dp(42), dp(48)));

        audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);

        // Floating Liquid-Glass Bottom Dock with Spring-Sliding Active Pill
        dockContainer = new YumiMusicDockLayout(c, dp(4), dp(42), dp(72));
        dockContainer.setBackground(glassPill(
                ColorUtils.setAlphaComponent(ink, dark ? 24 : 18),
                ColorUtils.setAlphaComponent(ink, dark ? 34 : 24), 25));

        dockSlidingPill = dockContainer.getIndicator();
        dockSlidingPill.setBackground(glassPill(
                ColorUtils.setAlphaComponent(ink, dark ? 44 : 28),
                ColorUtils.setAlphaComponent(ink, dark ? 52 : 34), 21));
        dockSlidingPill.setAlpha(0f);

        lyricsTab = dockTab(c, VectorIcon.LYRICS_BUBBLE, tr("Текст", "Текст", "Lyrics"), () -> mode(1));
        libraryTab = dockTab(c, VectorIcon.LIBRARY_NOTES, tr("Музика", "Музыка", "Library"), this::library);
        queueTab = dockTab(c, VectorIcon.QUEUE_LIST, tr("Черга", "Очередь", "Queue"), () -> mode(2));
        audioTab = dockTab(c, VectorIcon.AUDIO_OUTPUT, tr("Аудіо", "Аудио", "Audio"), this::devices);
        dockContainer.addTab(lyricsTab);
        dockContainer.addTab(libraryTab);
        dockContainer.addTab(queueTab);
        dockContainer.addTab(audioTab);

        LinearLayout.LayoutParams dockLp = new LinearLayout.LayoutParams(-1, -2);
        dockLp.topMargin = dp(4);
        body.addView(dockContainer, dockLp);

        View homeIndicator = new View(c);
        homeIndicator.setBackground(rounded(ColorUtils.setAlphaComponent(ink, dark ? 185 : 140), 4));
        LinearLayout.LayoutParams homeParams = new LinearLayout.LayoutParams(dp(114), dp(4.5f));
        homeParams.gravity = Gravity.CENTER_HORIZONTAL;
        homeParams.topMargin = dp(10);
        body.addView(homeIndicator, homeParams);

        if (animate) {
            body.setTranslationY(AndroidUtilities.displaySize.y * 0.28f);
            body.setAlpha(0f);
            body.animate().translationY(0f).alpha(1f).setDuration(310)
                    .setInterpolator(new DecelerateInterpolator(1.9f)).start();
        }
    }

    private ImageView circularGlassButton(Context c, int iconKind, int iconDp, String desc, Runnable callback) {
        ImageView iv = new ImageView(c);
        iv.setImageDrawable(new VectorIcon(iconKind, ink));
        iv.setBackground(glassCircle(
                ColorUtils.setAlphaComponent(ink, dark ? 30 : 18),
                ColorUtils.setAlphaComponent(ink, dark ? 32 : 20)));
        int pad = dp((36 - iconDp) / 2);
        iv.setPadding(pad, pad, pad, pad);
        iv.setContentDescription(desc);
        action(iv, callback);
        attachSpringPress(iv, animate);
        return iv;
    }

    private FrameLayout transportIconButton(Context c, int iconKind, int iconDp, String desc, Runnable callback) {
        FrameLayout wrap = new FrameLayout(c);
        ImageView iv = new ImageView(c);
        iv.setImageDrawable(new VectorIcon(iconKind, ink));
        iv.setContentDescription(desc);
        wrap.addView(iv, new FrameLayout.LayoutParams(dp(iconDp), dp(iconDp), Gravity.CENTER));
        action(wrap, callback);
        attachSpringPress(wrap, animate, 0.84f, true);
        return wrap;
    }

    private LinearLayout modeToggleColumn(Context c, int iconKind, int iconDp, String desc, Runnable callback) {
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        ImageView iv = new ImageView(c);
        iv.setImageDrawable(new VectorIcon(iconKind, ink));
        iv.setContentDescription(desc);
        col.addView(iv, new LinearLayout.LayoutParams(dp(iconDp), dp(iconDp)));
        View dot = new View(c);
        dot.setBackground(circle(ink));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(4), dp(4));
        dlp.topMargin = dp(4);
        col.addView(dot, dlp);
        action(col, callback);
        attachSpringPress(col, animate);
        return col;
    }

    private YumiMusicDockTab dockTab(Context c, int iconKind, String tooltip, Runnable callback) {
        YumiMusicDockTab tab = new YumiMusicDockTab(c, label(c, tooltip, 10, ink), ink,
                new VectorIcon(iconKind, ColorUtils.setAlphaComponent(ink, 215)), dp(20), dp(2));
        action(tab, callback);
        attachSpringPress(tab, animate, 0.92f, false);
        return tab;
    }

    private TextView infoChip(Context c, String text, Runnable callback) {
        TextView chip = tabularLabel(c, text, 10.5f, ColorUtils.setAlphaComponent(ink, 224));
        chip.setTypeface(Typeface.DEFAULT_BOLD);
        if (Build.VERSION.SDK_INT >= 21) chip.setLetterSpacing(0.03f);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(9), dp(3), dp(9), dp(3));
        chip.setBackground(glassPill(
                ColorUtils.setAlphaComponent(ink, dark ? 26 : 16),
                ColorUtils.setAlphaComponent(ink, dark ? 30 : 20), 11));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(22));
        lp.leftMargin = dp(3.5f);
        lp.rightMargin = dp(3.5f);
        chip.setLayoutParams(lp);
        action(chip, callback);
        attachSpringPress(chip, animate);
        return chip;
    }

    private void clearScrubHint() {
        scrubHint.setVisibility(View.INVISIBLE);
        if (animate) timesRow.animate().translationY(0f).setDuration(180).start();
    }

    private boolean isEligibleLocalTrack(MessageObject target) {
        return UserConfig.selectedAccount == selectedAccountAtOpen
                && TrackSeekGesture.isCurrent(target, song, media.getPlayingMessageObject())
                && target.currentAccount == selectedAccountAtOpen
                && target.getId() > 0 && target.getDocument() != null && target.getDocument().id > 0
                && !target.preview && !target.isImportedForward()
                && !org.telegram.messenger.DialogObject.isEncryptedDialog(target.getDialogId())
                && !target.isSecretMedia() && !target.isEphemeral() && !target.isVoiceOnce() && !target.isRoundOnce();
    }

    private boolean isLocalMarkAvailable(MessageObject target, long millis) {
        if (millis < 0 || !isShowing() || !isEligibleLocalTrack(target)
                || media.getLocalMusicSource(target) == 0) return false;
        long duration = media.getDuration();
        return duration > 0 && millis <= duration;
    }

    private boolean seekLocalMark(MessageObject target, long millis) {
        if (!isLocalMarkAvailable(target, millis) || !media.seekToProgressMs(target, millis)
                || !TrackSeekGesture.isCurrent(target, song, media.getPlayingMessageObject())) return false;
        positionClock.anchor(millis, SystemClock.uptimeMillis());
        updateTimestamps(millis, true);
        if (mode == 1) lyrics.update(millis);
        return true;
    }

    private boolean markElapsed() {
        MessageObject target = song;
        if (!isShowing() || seek.isDragging() || !isEligibleLocalTrack(target)) return false;
        long current = media.getProgressMs(target);
        if (!isLocalMarkAvailable(target, current)) return false;
        queueLocalMarks(target, current);
        return true;
    }

    private void loadLocalMark(MessageObject target) {
        localMarks = new long[0];
        localMarkDuration = -1;
        seek.setLocalMarks(new float[0], new long[0]);
        queueLocalMarks(target, -1);
    }

    private void queueLocalMarks(MessageObject target, long current) {
        long generation = ++localMarkGeneration;
        if (target == null || target.getDocument() == null || target.isSecretMedia()
                || org.telegram.messenger.DialogObject.isEncryptedDialog(target.getDialogId())) return;
        int account = target.currentAccount, id = target.getId();
        long owner = UserConfig.getInstance(account).getClientUserId();
        long dialog = target.getDialogId(), document = target.getDocument().id;
        if (owner <= 0) return;
        org.telegram.messenger.Utilities.globalQueue.postRunnable(() -> {
            if (current >= 0) org.telegram.messenger.yumigram.player.LocalAudioMarks.put(
                    account, owner, dialog, id, document, current);
            long[] values = org.telegram.messenger.yumigram.player.LocalAudioMarks.get(
                    account, owner, dialog, id, document);
            AndroidUtilities.runOnUIThread(() -> {
                if (!isShowing() || generation != localMarkGeneration || !isEligibleLocalTrack(target)
                        || UserConfig.selectedAccount != selectedAccountAtOpen
                        || owner != UserConfig.getInstance(account).getClientUserId()) return;
                localMarks = values;
                localMarkDuration = -1;
                refreshLocalMark(media.getDuration());
            });
        });
    }

    private void refreshLocalMark(long duration) {
        if (localMarkDuration == duration) return;
        localMarkDuration = duration;
        float[] marks = new float[localMarks.length];
        int count = 0;
        if (duration > 0) for (long value : localMarks) {
            if (value <= duration) marks[count++] = (float) (value / (double) duration);
        }
        seek.setLocalMarks(java.util.Arrays.copyOf(marks, count), java.util.Arrays.copyOf(localMarks, count));
    }

    private boolean commitSeek(MessageObject target, float progress) {
        if (Float.isNaN(progress) || Float.isInfinite(progress)
                || !TrackSeekGesture.isCurrent(target, song, media.getPlayingMessageObject())
                || !media.seekToProgress(target, progress)
                || !TrackSeekGesture.isCurrent(target, song, media.getPlayingMessageObject())) {
            restoreScrubPosition();
            return false;
        }
        long durationMs = displayedDurationMs();
        // MediaController queues the fraction until the decoder knows its duration.
        if (durationMs <= 0) return true;
        long ms = PlayerPositionClock.seekPositionMs(durationMs, progress);
        positionClock.anchor(ms, SystemClock.uptimeMillis());
        updateTimestamps(ms, true);
        if (mode == 1) lyrics.update(ms);
        return true;
    }

    private void restoreScrubPosition() {
        if (TrackSeekGesture.isCurrent(song, song, media.getPlayingMessageObject())) {
            syncPositionFromPlayer(true);
        }
    }

    private long fastSeekGeneration;

    private void attachHoldFastSeek(View btn, long deltaMs) {
        btn.setOnLongClickListener(v -> {
            final MessageObject target = song;
            if (!TrackSeekGesture.isCurrent(target, song, media.getPlayingMessageObject())) return false;
            final long generation = ++fastSeekGeneration;
            final boolean held = v.isPressed();
            String hintText = deltaMs < 0 ? "−10s" : "+10s";
            Runnable task = new Runnable() {
                private boolean first = true;
                @Override public void run() {
                    if (generation != fastSeekGeneration) return;
                    if ((!first && !v.isPressed()) || !isShowing()
                            || !TrackSeekGesture.isCurrent(target, song, media.getPlayingMessageObject())) {
                        scrubHint.setVisibility(View.INVISIBLE);
                        return;
                    }
                    first = false;
                    long cur = media.getProgressMs(target);
                    if (cur < 0) {
                        restoreScrubPosition();
                        return;
                    }
                    long dur = displayedDurationMs();
                    long limit = dur > 0 ? Math.max(0L, dur - 500L) : Long.MAX_VALUE;
                    long next = Math.max(0L, Math.min(limit, cur + deltaMs));
                    if (!media.seekToProgressMs(target, next)
                            || !TrackSeekGesture.isCurrent(target, song, media.getPlayingMessageObject())) {
                        restoreScrubPosition();
                        return;
                    }
                    positionClock.anchor(next, SystemClock.uptimeMillis());
                    updateTimestamps(next, true);
                    scrubHint.setText(hintText);
                    scrubHint.setVisibility(View.VISIBLE);
                    v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    if (held && v.isPressed()) {
                        repeatSeekHandler.postDelayed(this, 340);
                    } else {
                        repeatSeekHandler.postDelayed(() -> {
                            if (generation == fastSeekGeneration) scrubHint.setVisibility(View.INVISIBLE);
                        }, 340);
                    }
                }
            };
            task.run();
            return true;
        });
    }

    private void attachVerticalDismissGesture(View target, Runnable onTap) {
        target.setOnTouchListener(new View.OnTouchListener() {
            float downY;
            boolean draggingSheet;

            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downY = e.getRawY();
                        draggingSheet = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dy = e.getRawY() - downY;
                        if (dy > dp(10)) draggingSheet = true;
                        if (draggingSheet && dy >= 0) {
                            root.setTranslationY(dy);
                            float frac = Math.min(1f, dy / Math.max(1f, root.getHeight() * 0.7f));
                            root.setAlpha(1f - frac * 0.35f);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        float totalDy = e.getRawY() - downY;
                        if (!draggingSheet) {
                            if (onTap != null) onTap.run();
                        } else if (totalDy > dp(105)) {
                            dismissAnimated();
                        } else {
                            springRootBack();
                        }
                        draggingSheet = false;
                        return true;
                }
                return false;
            }
        });
    }

    private void attachArtworkGestures(View target) {
        target.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY;
            int axis;
            boolean thresholdHit;

            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX();
                        downY = e.getRawY();
                        axis = 0;
                        thresholdHit = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - downX;
                        float dy = e.getRawY() - downY;
                        if (axis == 0 && (Math.abs(dx) > dp(12) || Math.abs(dy) > dp(12))) {
                            axis = Math.abs(dx) > Math.abs(dy) ? 1 : 2;
                        }
                        if (axis == 1) {
                            artworkCard.setTranslationX(dx * 0.62f);
                            artworkCard.setRotation(dx / dp(40));
                            artworkHost.invalidate();
                            boolean over = Math.abs(dx) > dp(74);
                            if (over && !thresholdHit) {
                                thresholdHit = true;
                                artworkCard.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                            } else if (!over) {
                                thresholdHit = false;
                            }
                        } else if (axis == 2 && dy >= 0) {
                            root.setTranslationY(dy);
                            float frac = Math.min(1f, dy / Math.max(1f, root.getHeight() * 0.7f));
                            root.setAlpha(1f - frac * 0.35f);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        float totalDx = e.getRawX() - downX;
                        float totalDy = e.getRawY() - downY;
                        if (axis == 1) {
                            if (Math.abs(totalDx) > dp(74)) {
                                if (totalDx > 0) media.playPreviousMessage();
                                else media.playNextMessage();
                            }
                            springArtworkBack();
                        } else if (axis == 2) {
                            if (totalDy > dp(105)) dismissAnimated();
                            else springRootBack();
                        } else {
                            v.performClick();
                        }
                        axis = 0;
                        return true;
                }
                return false;
            }
        });
    }

    private void springRootBack() {
        SpringAnimation sy = new SpringAnimation(root, DynamicAnimation.TRANSLATION_Y, 0f);
        sy.getSpring().setStiffness(SpringForce.STIFFNESS_MEDIUM).setDampingRatio(0.75f);
        sy.start();
        root.animate().alpha(1f).setDuration(180).start();
    }

    private void springArtworkBack() {
        SpringAnimation sx = new SpringAnimation(artworkCard, DynamicAnimation.TRANSLATION_X, 0f);
        sx.getSpring().setStiffness(SpringForce.STIFFNESS_MEDIUM).setDampingRatio(0.72f);
        sx.addUpdateListener((a, v, vel) -> artworkHost.invalidate());
        sx.start();
        SpringAnimation sr = new SpringAnimation(artworkCard, DynamicAnimation.ROTATION, 0f);
        sr.getSpring().setStiffness(SpringForce.STIFFNESS_MEDIUM).setDampingRatio(0.75f);
        sr.start();
    }

    private void dismissAnimated() {
        if (!animate) {
            dismiss();
            return;
        }
        root.animate().translationY(root.getHeight() * 0.65f).alpha(0f).setDuration(200)
                .withEndAction(this::dismiss).start();
    }

    private void updateTimestamps(long ms, boolean force) {
        long sec = Math.max(0, ms / 1000L);
        long totalSec = displayedDurationMs() / 1000L;
        if (!force && sec == lastDisplayedSec && totalSec == lastDisplayedTotalSec) return;
        lastDisplayedSec = sec;
        lastDisplayedTotalSec = totalSec;
        MusicFormatUtils.formatClock(sec, elapsedBuf);
        MusicFormatUtils.formatRemaining(Math.max(0, totalSec - sec), remainingBuf);
        elapsed.setText(elapsedBuf);
        remaining.setText(remainingBuf);
    }

    private void order() {
        boolean shufOn = SharedConfig.shuffleMusic;
        int repMode = SharedConfig.repeatMode;
        shuffle.setAlpha(shufOn ? 1f : 0.44f);
        shuffleDot.setVisibility(shufOn ? View.VISIBLE : View.INVISIBLE);

        repeat.setAlpha(repMode == 0 ? 0.44f : 1f);
        repeat.setImageDrawable(new VectorIcon(repMode == 2 ? VectorIcon.REPEAT_ONE : VectorIcon.REPEAT, ink));
        repeatDot.setVisibility(repMode == 0 ? View.INVISIBLE : View.VISIBLE);
        if (mode == 2) queue.refresh();
    }

    private void updateDockPill(boolean withAnim) {
        final int request = ++dockPillRequest;
        // The request token protects posted work, not a spring already writing translationX.
        if (dockPillSpring != null) {
            dockPillSpring.cancel();
            dockPillSpring = null;
        }
        lyricsTab.setPanelSelected(mode == 1);
        queueTab.setPanelSelected(mode == 2);
        lyricsTab.setAlpha(mode == 1 ? 1f : 0.68f);
        libraryTab.setAlpha(0.78f);
        queueTab.setAlpha(mode == 2 ? 1f : 0.68f);
        audioTab.setAlpha(0.78f);

        View target = mode == 1 ? lyricsTab : (mode == 2 ? queueTab : null);
        if (target == null) {
            if (withAnim && animate) {
                dockSlidingPill.animate().alpha(0f).setDuration(180).start();
            } else {
                dockSlidingPill.setAlpha(0f);
            }
            return;
        }
        dockContainer.post(() -> {
            if (request != dockPillRequest) return;
            int w = target.getWidth();
            if (w <= 0) return;
            ViewGroup.LayoutParams lp = dockSlidingPill.getLayoutParams();
            if (lp.width != w) {
                lp.width = w;
                dockSlidingPill.setLayoutParams(lp);
            }
            float destX = target.getLeft();
            if (withAnim && animate && dockSlidingPill.getAlpha() > 0.1f) {
                SpringAnimation sx = new SpringAnimation(dockSlidingPill, DynamicAnimation.TRANSLATION_X, destX);
                sx.getSpring().setStiffness(340f).setDampingRatio(0.76f);
                dockPillSpring = sx;
                sx.start();
            } else {
                dockSlidingPill.setTranslationX(destX);
            }
            if (withAnim && animate) {
                dockSlidingPill.animate().alpha(1f).setDuration(200).start();
            } else {
                dockSlidingPill.setAlpha(1f);
            }
        });
    }

    private void mode(int value) {
        int nextMode = mode == value ? 0 : value;
        if (nextMode == mode) return;
        closeLyricsTimingSheet();
        mode = nextMode;

        boolean alt = mode != 0;
        updateDockPill(true);

        if (animate) {
            // Smooth Apple Music .alt morphing between Artwork and Lyrics/Queue
            if (alt) {
                if (compactHeader.getVisibility() != View.VISIBLE) {
                    compactHeader.setVisibility(View.VISIBLE);
                    compactHeader.setAlpha(0f);
                    compactHeader.setTranslationY(-dp(10));
                    compactHeader.animate().alpha(1f).translationY(0f).setDuration(260)
                            .setInterpolator(new DecelerateInterpolator(1.6f)).start();
                }
                metaRow.setVisibility(View.GONE);
                artworkCard.animate().scaleX(0.76f).scaleY(0.76f).setDuration(200)
                        .setUpdateListener(a -> artworkHost.invalidate()).start();
                artworkHost.animate().alpha(0f).setDuration(200)
                        .withEndAction(() -> {
                            if (mode != 0) artworkHost.setVisibility(View.GONE);
                        }).start();
            } else {
                compactHeader.setVisibility(View.GONE);
                metaRow.setVisibility(View.VISIBLE);
                metaRow.setAlpha(0f);
                metaRow.animate().alpha(1f).setDuration(240).start();
                artworkHost.setVisibility(View.VISIBLE);
                artworkHost.setAlpha(0f);
                float targetScale = paused ? 0.84f : 1f;
                artworkCard.setScaleX(targetScale * 0.82f);
                artworkCard.setScaleY(targetScale * 0.82f);
                artworkHost.animate().alpha(1f).setDuration(240).start();
                animateArtworkScale(targetScale);
            }
        } else {
            compactHeader.setVisibility(alt ? View.VISIBLE : View.GONE);
            metaRow.setVisibility(alt ? View.GONE : View.VISIBLE);
            artworkHost.setVisibility(alt ? View.GONE : View.VISIBLE);
            artworkHost.setAlpha(1f);
        }

        lyrics.setVisibility(mode == 1 ? View.VISIBLE : View.GONE);
        queue.setVisibility(mode == 2 ? View.VISIBLE : View.GONE);

        if (mode == 1) {
            if (!lyricsRequested) loadLyrics();
            if (animate) {
                lyrics.setAlpha(0f);
                lyrics.setTranslationY(dp(18));
                lyrics.animate().alpha(1f).translationY(0f).setDuration(260)
                        .setInterpolator(new DecelerateInterpolator(1.6f)).start();
            }
        } else if (mode == 2) {
            queue.refresh();
            queue.setPlaybackState(!paused, 0f);
            if (animate) {
                queue.setAlpha(0f);
                queue.setTranslationY(dp(18));
                queue.animate().alpha(1f).translationY(0f).setDuration(260)
                        .setInterpolator(new DecelerateInterpolator(1.6f)).start();
            }
        }
    }

    private void loadLyrics() {
        if (song == null) return;
        lyricsRequested = true;
        lyrics.display(song, new ArrayList<>(), tr("Шукаємо текст…", "Ищем текст…", "Finding lyrics…"), false);
        repository.load(library, song, info == null ? null : info.getLyrics(), info == null ? null : info.getAlbum(),
                (lines, text, instrumental) -> {
                    lyrics.display(song, lines, text, instrumental);
                    long pos = Math.max(0, media.getCurrentPosition());
                    lyrics.update(pos);
                });
    }

    private void bind(MessageObject current) {
        boolean trackChanged = song != null && song != current;
        if (trackChanged) {
            closeLyricsTimingSheet();
            seek.cancelScrub();
            scrubGesture.cancel();
            repeatSeekHandler.removeCallbacksAndMessages(null);
            clearScrubHint();
        }
        repository.cancel();
        song = current;
        loadLocalMark(song);
        refreshLocalMark(media.getDuration());
        positionClock.reset(SystemClock.uptimeMillis());
        info = media.getAudioInfo();
        lyricsRequested = false;
        lastDisplayedSec = -1;
        lastDisplayedTotalSec = -1;

        String t = song.getMusicTitle();
        String a = song.getMusicAuthor();
        title.setText(t);
        artist.setText(a);
        compactTitle.setText(t);
        compactArtist.setText(a);

        updateFavorite();
        updateInfoChips();

        ArtworkManager.bindPalette(cover, song, false, palette -> {
            currentAccent = palette.accent;
            background.setPalette(palette, animate);
            artworkHost.setShadowTint(palette.primary);
            queue.setAccentHighlight(palette.highlightText);
            artworkPlaceholderNote.setVisibility(palette.blurredBackdrop == null ? View.VISIBLE : View.INVISIBLE);
            GradientDrawable ph = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{palette.accent, palette.primary, palette.secondary});
            artworkPlaceholderBg.setBackground(ph);
        });
        ArtworkManager.bindPalette(compactCover, song, true, null);

        if (animate && mode == 0 && trackChanged) {
            artworkCard.setAlpha(0.35f);
            artworkCard.setScaleX(0.92f);
            artworkCard.setScaleY(0.92f);
            artworkCard.animate().alpha(1f).setDuration(260).start();
            animateArtworkScale(media.isMessagePaused() ? 0.84f : 1f);
        }
        if (mode == 1) loadLyrics();

        paused = !media.isMessagePaused();
        syncPlaybackState(false);
        syncPositionFromPlayer(true);
        order();
    }

    private void updateInfoChips() {
        float sp = media.getPlaybackSpeed(true);
        speedChip.setText(String.format(Locale.ROOT, "%.2g×", sp));
        speedChip.setAlpha(Math.abs(sp - 1f) > 0.04f ? 1f : 0.72f);
        updateSleepChip();
    }

    private void updateSleepChip() {
        if (YumiPlayerController.isSleepAfterCurrentTrack()) {
            sleepChip.setVisibility(View.VISIBLE);
            sleepChip.setText("☾ " + tr("До кінця", "До конца", "End"));
            sleepChip.setTextColor(dark ? 0xffffd8a8 : 0xff7c4a00);
        } else if (YumiPlayerController.isSleepTimerActive()) {
            sleepChip.setVisibility(View.VISIBLE);
            sleepChip.setText("☾ " + YumiPlayerController.getSleepTimerRemainingMinutes() + tr(" хв", " м", "m"));
            sleepChip.setTextColor(dark ? 0xffffd8a8 : 0xff7c4a00);
        } else {
            sleepChip.setVisibility(View.GONE);
        }
    }

    private void animateArtworkScale(float target) {
        SpringAnimation sx = new SpringAnimation(artworkCard, DynamicAnimation.SCALE_X, target);
        SpringAnimation sy = new SpringAnimation(artworkCard, DynamicAnimation.SCALE_Y, target);
        sx.getSpring().setStiffness(220f).setDampingRatio(0.72f);
        sy.getSpring().setStiffness(220f).setDampingRatio(0.72f);
        sx.addUpdateListener((a, v, vel) -> artworkHost.invalidate());
        sx.start();
        sy.start();
    }

    private void syncPlaybackState(boolean animated) {
        boolean nowPaused = media.isMessagePaused();
        if (paused != nowPaused) {
            paused = nowPaused;
            playGlyph.setPause(!paused, animated && animate);
            float scale = paused ? 0.84f : 1f;
            if (animated && animate && mode == 0) {
                animateArtworkScale(scale);
            } else {
                artworkCard.setScaleX(scale);
                artworkCard.setScaleY(scale);
                artworkHost.invalidate();
            }
            artworkHost.setShadowIntensity(paused ? 0.42f : 1f);
            background.setPlaying(!paused);
            if (mode == 2) queue.setPlaybackState(!paused, 0f);
        }
        syncFrameTicker();
    }

    private void syncPositionFromPlayer(boolean forceTime) {
        if (!TrackSeekGesture.isCurrent(song, song, media.getPlayingMessageObject())) return;
        refreshLocalMark(media.getDuration());
        long pos = positionClock.anchor(media.getProgressMs(song), SystemClock.uptimeMillis());
        seek.setBuffering(media.isAudioBuffering() || media.isDownloadingCurrentMessage());
        if (!seek.isDragging()) {
            long durMs = displayedDurationMs();
            seek.setProgress(durMs > 0 ? (float) (pos / (double) durMs) : 0f);
            seek.setBufferedProgress(song.bufferedProgress);
            updateTimestamps(pos, forceTime);
        }
        if (mode == 1) lyrics.update(pos);
    }

    private long displayedDurationMs() {
        return song == null ? 0L : PlayerPositionClock.durationMs(media.getDuration(), song.getDuration());
    }

    private void syncFrameTicker() {
        boolean shouldTick = isShowing() && !paused && song != null;
        if (shouldTick && !frameRunning) {
            frameRunning = true;
            Choreographer.getInstance().postFrameCallback(this);
        } else if (!shouldTick && frameRunning) {
            frameRunning = false;
            Choreographer.getInstance().removeFrameCallback(this);
        }
    }

    @Override public void doFrame(long frameTimeNanos) {
        if (!frameRunning || !isShowing()) return;
        MessageObject now = media.getPlayingMessageObject();
        if (now == null || !now.isMusic() || now.getDocument() == null || now.currentAccount != library.account) {
            dismiss();
            return;
        }
        if (now != song) bind(now);
        long uptime = SystemClock.uptimeMillis();
        boolean buffering = media.isAudioBuffering() || media.isDownloadingCurrentMessage();
        refreshLocalMark(media.getDuration());
        long maxMs = displayedDurationMs();
        long interpolatedMs = positionClock.frame(uptime, !buffering && !media.isMessagePaused(),
                media.getPlaybackSpeed(true), () -> media.getProgressMs(now));
        if (maxMs > 0) interpolatedMs = Math.min(maxMs, interpolatedMs);

        seek.setBuffering(buffering);
        if (!seek.isDragging()) {
            seek.setProgress(maxMs > 0 ? (float) (interpolatedMs / (double) maxMs) : 0f);
            seek.setBufferedProgress(song.bufferedProgress);
            updateTimestamps(interpolatedMs, false);
        }
        if (mode == 1) lyrics.update(interpolatedMs);
        if (uptime - lastSleepChipUpdateMs > 15_000L) {
            lastSleepChipUpdateMs = uptime;
            updateSleepChip();
        }
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override public void show() {
        // Dialog.onStart runs before the window is showing. Guard the opening
        // before it attaches, then start the frame loop only once it is showing.
        if (UserConfig.selectedAccount != selectedAccountAtOpen) return;
        super.show();
        loadLocalMark(song);
        syncFrameTicker();
    }

    @Override protected void onStart() {
        super.onStart();
        NotificationCenter global = NotificationCenter.getGlobalInstance();
        global.addObserver(this, NotificationCenter.onActivityResultReceived);
        global.addObserver(this, NotificationCenter.activeAccountChanged);
        global.addObserver(this, NotificationCenter.messagePlayingSpeedChanged);

        NotificationCenter acc = NotificationCenter.getInstance(library.account);
        acc.addObserver(this, NotificationCenter.musicDidLoad);
        acc.addObserver(this, NotificationCenter.moreMusicDidLoad);
        acc.addObserver(this, NotificationCenter.messagePlayingDidStart);
        acc.addObserver(this, NotificationCenter.messagePlayingPlayStateChanged);
        acc.addObserver(this, NotificationCenter.messagePlayingProgressDidChanged);
        acc.addObserver(this, NotificationCenter.messagePlayingDidSeek);
        acc.addObserver(this, NotificationCenter.messagePlayingDidReset);
        acc.addObserver(this, NotificationCenter.fileLoaded);

        YumiPlayerController.listen(sleepRefreshListener);
        YumiMusicLibrary.listen(favoriteRefreshListener);
        media.setPlayerAudioBeatListener(this, (beat, bass, energy, playing) -> {
            background.setAudioBeat(playing ? beat : 0f, playing ? bass : 0f);
            if (mode == 2) queue.setPlaybackState(playing, energy);
        });

        MessageObject now = media.getPlayingMessageObject();
        if (now != null && now.currentAccount == library.account && now.isMusic() && now.getDocument() != null) {
            bind(now);
        } else {
            dismiss();
        }
    }

    @Override protected void onStop() {
        closeLyricsTimingSheet();
        dockPillRequest++;
        if (dockPillSpring != null) {
            dockPillSpring.cancel();
            dockPillSpring = null;
        }
        localMarkGeneration++;
        seek.cancelScrub();
        scrubGesture.cancel();
        frameRunning = false;
        Choreographer.getInstance().removeFrameCallback(this);
        repeatSeekHandler.removeCallbacksAndMessages(null);
        media.clearPlayerAudioBeatListener(this);
        YumiPlayerController.unlisten(sleepRefreshListener);
        YumiMusicLibrary.unlisten(favoriteRefreshListener);
        background.setPlaying(false);

        NotificationCenter global = NotificationCenter.getGlobalInstance();
        global.removeObserver(this, NotificationCenter.onActivityResultReceived);
        global.removeObserver(this, NotificationCenter.activeAccountChanged);
        global.removeObserver(this, NotificationCenter.messagePlayingSpeedChanged);

        NotificationCenter acc = NotificationCenter.getInstance(library.account);
        acc.removeObserver(this, NotificationCenter.musicDidLoad);
        acc.removeObserver(this, NotificationCenter.moreMusicDidLoad);
        acc.removeObserver(this, NotificationCenter.messagePlayingDidStart);
        acc.removeObserver(this, NotificationCenter.messagePlayingPlayStateChanged);
        acc.removeObserver(this, NotificationCenter.messagePlayingProgressDidChanged);
        acc.removeObserver(this, NotificationCenter.messagePlayingDidSeek);
        acc.removeObserver(this, NotificationCenter.messagePlayingDidReset);
        acc.removeObserver(this, NotificationCenter.fileLoaded);

        repository.cancel();
        super.onStop();
    }

    private void updateFavorite() {
        boolean eligible = MusicLibraryController.allowed(song);
        boolean isFav = eligible && library.isFavorite(song);
        int iconKind = isFav ? VectorIcon.HEART_FILLED : VectorIcon.HEART_OUTLINE;
        int color = isFav ? 0xffff4d6d : ink;
        for (ImageView btn : new ImageView[]{favorite, compactFav}) {
            if (btn == null) continue;
            btn.setVisibility(eligible ? View.VISIBLE : View.INVISIBLE);
            btn.setImageDrawable(new VectorIcon(iconKind, color));
            btn.setContentDescription(tr("Улюблені", "Избранное", "Favorites"));
        }
    }

    private void favorite() {
        if (song == null) return;
        library.toggleFavorite(song);
        updateFavorite();
        popView(favorite, animate);
        popView(compactFav, animate);
    }

    private void library() {
        MusicLibraryDialog dialog = new MusicLibraryDialog(activity, library.account);
        dialog.fromPlayer = true;
        dialog.show();
    }

    private void openArtistInLibrary() {
        if (song == null) return;
        MusicLibraryDialog dialog = new MusicLibraryDialog(activity, library.account);
        dialog.fromPlayer = true;
        dialog.initialSearch = song.getMusicAuthor();
        dialog.show();
    }

    private void openPlaylistSheet(ArrayList<MessageObject> tracks) {
        MusicLibraryDialog.playlist(activity, library, tracks, dark, animate, currentAccent);
    }

    /** Custom Frosted Glass Speed Picker with quick pills + smooth fine slider (0.5x–2.0x). */
    private void openSpeedSheet() {
        Context c = getContext();
        LinearLayout content = new LinearLayout(c);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(10), dp(4), dp(10), dp(12));

        float curSpeed = media.getPlaybackSpeed(true);
        TextView bigReadout = tabularLabel(c, String.format(Locale.ROOT, "%.2f×", curSpeed), 30, ink);
        bigReadout.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        bigReadout.setGravity(Gravity.CENTER);
        bigReadout.setPadding(0, dp(4), 0, dp(10));
        content.addView(bigReadout, -1, -2);

        YumiSeekBar slider = new YumiSeekBar(c, ink, dark);
        slider.setProgress((curSpeed - 0.5f) / 1.5f);
        LinearLayout presets = row(c);
        float[] values = {0.5f, 0.8f, 1.0f, 1.2f, 1.5f, 2.0f};
        TextView[] pills = new TextView[values.length];
        Runnable[] refreshPills = new Runnable[1];
        final float[] activeSpeed = {curSpeed};

        refreshPills[0] = () -> {
            for (int i = 0; i < values.length; i++) {
                boolean active = Math.abs(activeSpeed[0] - values[i]) < 0.001f;
                pills[i].setTextColor(active ? (dark ? 0xff14121c : Color.WHITE) : ink);
                pills[i].setBackground(active
                        ? rounded(ink, 14)
                        : glassPill(ColorUtils.setAlphaComponent(ink, dark ? 24 : 16),
                        ColorUtils.setAlphaComponent(ink, dark ? 30 : 20), 14));
            }
        };

        slider.setListener(new YumiSeekBar.Listener() {
            @Override public void onStartScrub() {}
            @Override public void onScrub(float p, float prec) {
                float sp = PlaybackSpeedSlider.speedAt(p);
                activeSpeed[0] = sp;
                bigReadout.setText(String.format(Locale.ROOT, "%.2f×", sp));
                refreshPills[0].run();
            }
            @Override public void onCancelScrub() {
                float sp = media.getPlaybackSpeed(true);
                activeSpeed[0] = sp;
                slider.setProgress((sp - 0.5f) / 1.5f);
                bigReadout.setText(String.format(Locale.ROOT, "%.2f×", sp));
                refreshPills[0].run();
            }
            @Override public void onFinishScrub(float p) {
                float sp = PlaybackSpeedSlider.speedAt(p);
                activeSpeed[0] = sp;
                media.setPlaybackSpeed(true, sp);
                bigReadout.setText(String.format(Locale.ROOT, "%.2f×", sp));
                refreshPills[0].run();
                updateInfoChips();
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, dp(32));
        slp.bottomMargin = dp(14);
        content.addView(slider, slp);

        for (int i = 0; i < values.length; i++) {
            float val = values[i];
            TextView pill = tabularLabel(c, String.format(Locale.ROOT, "%.2g×", val), 13, ink);
            pill.setTypeface(Typeface.DEFAULT_BOLD);
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(dp(8), dp(9), dp(8), dp(9));
            action(pill, () -> {
                activeSpeed[0] = val;
                media.setPlaybackSpeed(true, val);
                slider.setProgress((val - 0.5f) / 1.5f);
                bigReadout.setText(String.format(Locale.ROOT, "%.2f×", val));
                refreshPills[0].run();
                updateInfoChips();
            });
            attachSpringPress(pill, animate);
            pills[i] = pill;
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, -2, 1f);
            plp.leftMargin = dp(3);
            plp.rightMargin = dp(3);
            presets.addView(pill, plp);
        }
        refreshPills[0].run();
        content.addView(presets, -1, -2);

        new YumiGlassSheet(c, dark, animate, currentAccent,
                tr("Швидкість відтворення", "Скорость воспроизведения", "Playback speed"), null)
                .setCustomContent(content)
                .show();
    }

    /** Custom Frosted Glass Sleep Timer Sheet. */
    private void openSleepTimerSheet() {
        boolean endTrack = YumiPlayerController.isSleepAfterCurrentTrack();
        boolean timed = YumiPlayerController.isSleepTimerActive();
        String sub = endTrack
                ? tr("Зупиниться після поточного треку", "Остановится после текущего трека", "Pauses after current track")
                : timed
                ? tr("Залишилось: ", "Осталось: ", "Remaining: ") + YumiPlayerController.getSleepTimerRemainingMinutes() + tr(" хв", " мин", " min")
                : tr("Автоматична пауза", "Автоматическая пауза", "Automatic pause");

        YumiGlassSheet sheet = new YumiGlassSheet(getContext(), dark, animate, currentAccent,
                tr("Таймер сну", "Таймер сна", "Sleep timer"), sub);
        if (timed || endTrack) {
            sheet.addDestructive(VectorIcon.CLOSE_X, tr("Вимкнути таймер", "Отключить таймер", "Turn off timer"), () -> {
                YumiPlayerController.cancelSleepTimer();
                updateSleepChip();
            });
        }
        final MessageObject selectedTrack = song;
        if (YumiPlayerController.canSleepAfterCurrentTrack(selectedTrack)) {
            sheet.add(VectorIcon.SLEEP_MOON, tr("До кінця треку", "До конца трека", "End of current track"),
                    null, endTrack, () -> {
                        if (!YumiPlayerController.startSleepAfterCurrentTrack(selectedTrack)) {
                            Toast.makeText(activity, tr("Поточний трек змінився або недоступний",
                                    "Текущий трек сменился или недоступен",
                                    "The current track changed or is unavailable"), Toast.LENGTH_SHORT).show();
                        }
                        updateSleepChip();
                    });
        }
        for (int mins : new int[]{10, 15, 30, 45, 60}) {
            sheet.add(VectorIcon.SLEEP_MOON, mins + " " + tr("хвилин", "минут", "minutes"),
                    null, false, () -> {
                        YumiPlayerController.startSleepTimer(mins);
                        updateSleepChip();
                    });
        }
        sheet.show();
    }

    /** Custom Frosted Glass Equalizer Sheet with Dark/Light matched YumiEqualizerView. */
    private void openEqualizerSheet() {
        Context c = getContext();
        LinearLayout container = new LinearLayout(c);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(4), 0, dp(4), dp(8));

        int eqAccent = dark ? ColorUtils.blendARGB(currentAccent, Color.WHITE, 0.35f) : currentAccent;
        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            container.removeAllViews();
            LinearLayout toggleRow = row(c);
            toggleRow.setPadding(dp(12), dp(6), dp(12), dp(10));
            TextView lbl = label(c, tr("Увімкнути еквалайзер", "Включить эквалайзер", "Enable equalizer"), 15.5f, ink);
            lbl.setTypeface(Typeface.DEFAULT_BOLD);
            weight(toggleRow, lbl);
            Switch sw = new Switch(c);
            sw.setChecked(YumiConfig.isEqualizerEnabled());
            if (Build.VERSION.SDK_INT >= 23) {
                sw.setThumbTintList(android.content.res.ColorStateList.valueOf(YumiConfig.isEqualizerEnabled() ? eqAccent : ColorUtils.setAlphaComponent(ink, 190)));
                sw.setTrackTintList(android.content.res.ColorStateList.valueOf(ColorUtils.setAlphaComponent(YumiConfig.isEqualizerEnabled() ? eqAccent : ink, 74)));
            }
            sw.setOnCheckedChangeListener((btn, checked) -> {
                YumiConfig.setEqualizerEnabled(checked);
                YumiPlayerController.refreshEqualizer();
                updateInfoChips();
                container.post(rebuild[0]);
            });
            toggleRow.addView(sw, -2, -2);
            container.addView(toggleRow, -1, dp(46));

            YumiPlayerController.Curve curve = YumiPlayerController.curve();
            if (!YumiConfig.isEqualizerEnabled()) {
                TextView hint = label(c, tr("Увімкніть, щоб налаштувати частоти та пресети.",
                        "Включите, чтобы настроить частоты и пресеты.",
                        "Enable to tune bands and audio presets."), 13.5f, ColorUtils.setAlphaComponent(ink, 165));
                hint.setPadding(dp(12), dp(6), dp(12), dp(12));
                container.addView(hint);
                return;
            }
            if (curve == null) {
                TextView hint = label(c, tr("Аудіосесія ініціалізується. Спробуйте під час відтворення.",
                        "Аудиосессия инициализируется. Попробуйте во время воспроизведения.",
                        "Audio session initializing. Try during playback."), 13.5f, ColorUtils.setAlphaComponent(ink, 165));
                hint.setPadding(dp(12), dp(6), dp(12), dp(12));
                container.addView(hint);
                return;
            }
            if (curve.presets.length > 0) {
                HorizontalScrollView presetsScroll = new HorizontalScrollView(c);
                presetsScroll.setHorizontalScrollBarEnabled(false);
                presetsScroll.setPadding(dp(10), 0, dp(10), dp(6));
                presetsScroll.setClipToPadding(false);
                LinearLayout presetsRow = row(c);
                for (int i = 0; i < curve.presets.length; i++) {
                    int idx = i;
                    boolean selected = curve.currentPreset == i;
                    TextView chip = label(c, curve.presets[i], 12.5f,
                            selected ? (dark ? 0xff14121c : Color.WHITE) : ink);
                    chip.setTypeface(Typeface.DEFAULT_BOLD);
                    chip.setPadding(dp(12), dp(7), dp(12), dp(7));
                    chip.setBackground(selected
                            ? rounded(ink, 14)
                            : glassPill(ColorUtils.setAlphaComponent(ink, dark ? 24 : 16),
                            ColorUtils.setAlphaComponent(ink, dark ? 30 : 20), 14));
                    action(chip, () -> {
                        if (curve.preset(idx)) container.post(rebuild[0]);
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
                    lp.rightMargin = dp(6);
                    presetsRow.addView(chip, lp);
                }
                presetsScroll.addView(presetsRow);
                container.addView(presetsScroll, -1, dp(42));
            }
            container.addView(new YumiEqualizerView(c, curve, rebuild[0], ink, eqAccent), -1, -2);

            TextView resetBtn = label(c, tr("Скинути криву", "Сбросить кривую", "Reset curve"), 13.5f, ColorUtils.setAlphaComponent(ink, 195));
            resetBtn.setGravity(Gravity.CENTER);
            resetBtn.setPadding(dp(14), dp(10), dp(14), dp(10));
            resetBtn.setBackground(glassPill(ColorUtils.setAlphaComponent(ink, dark ? 22 : 14),
                    ColorUtils.setAlphaComponent(ink, dark ? 26 : 18), 14));
            action(resetBtn, () -> {
                YumiPlayerController.resetSavedCurve();
                updateInfoChips();
                container.post(rebuild[0]);
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
            rlp.setMargins(dp(12), dp(8), dp(12), dp(4));
            container.addView(resetBtn, rlp);
        };
        rebuild[0].run();

        new YumiGlassSheet(c, dark, animate, currentAccent,
                tr("Еквалайзер", "Эквалайзер", "Equalizer"), audioBadge(song))
                .setCustomContent(container)
                .show();
    }

    // Only the overflow menu for the exact displayed, playing, timed-lyrics track
    // can edit its local timing calibration. A stale sheet must never write to a new song.
    private boolean canAdjustLyricsTiming(MessageObject target) {
        return isShowing() && mode == 1
                && UserConfig.selectedAccount == selectedAccountAtOpen
                && TrackSeekGesture.isCurrent(target, song, media.getPlayingMessageObject())
                && target.currentAccount == library.account
                && lyrics != null && lyrics.hasTimedLyricsFor(target);
    }

    private boolean changeLyricsTiming(YumiGlassSheet owner, MessageObject target, long delta, boolean reset) {
        if (owner == null || owner != lyricsTimingSheet || !owner.isShowing()
                || !canAdjustLyricsTiming(target)) return false;
        if (reset) {
            lyrics.resetLyricsOffset();
        } else {
            lyrics.shiftLyricsOffset(delta);
        }
        return true;
    }

    private String lyricsTimingLabel() {
        return String.format(Locale.ROOT, "%+.1fs", lyrics.getLyricsOffsetMs() / 1000f);
    }

    private void closeLyricsTimingSheet() {
        YumiGlassSheet sheet = lyricsTimingSheet;
        lyricsTimingSheet = null;
        if (sheet != null) sheet.dismiss();
    }

    private TextView timingAction(Context c, String text, Runnable onClick) {
        TextView row = label(c, text, 15.5f, ink);
        row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        row.setMinHeight(dp(48));
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        row.setBackground(Theme.createSelectorDrawable(ColorUtils.setAlphaComponent(ink, dark ? 26 : 18),
                Theme.RIPPLE_MASK_ROUNDRECT_6DP));
        action(row, onClick);
        return row;
    }

    private void openLyricsTimingSheet(MessageObject target) {
        if (!canAdjustLyricsTiming(target)) return;
        closeLyricsTimingSheet();
        Context c = getContext();
        YumiGlassSheet sheet = new YumiGlassSheet(c, dark, animate, currentAccent,
                YumiLocale.getString(R.string.YumiLyricsTiming), null);
        lyricsTimingSheet = sheet;
        sheet.setOnDismissListener(dialog -> {
            if (lyricsTimingSheet == sheet) lyricsTimingSheet = null;
        });

        LinearLayout content = new LinearLayout(c);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(8), 0, dp(8), dp(8));

        TextView readout = tabularLabel(c, lyricsTimingLabel(), 28, ink);
        readout.setGravity(Gravity.CENTER);
        readout.setTypeface(Typeface.DEFAULT_BOLD);
        readout.setPadding(0, dp(8), 0, dp(18));
        readout.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        content.addView(readout, -1, -2);

        // Repeated 0.5-second adjustments stay here. Each action is a plain full row,
        // so translated labels can wrap without clipping or introducing new pills.
        content.addView(timingAction(c, YumiLocale.getString(R.string.YumiLyricsTimingLater), () -> {
            if (changeLyricsTiming(sheet, target, -500, false)) readout.setText(lyricsTimingLabel());
            else sheet.dismiss();
        }), -1, -2);
        content.addView(timingAction(c, YumiLocale.getString(R.string.YumiLyricsTimingEarlier), () -> {
            if (changeLyricsTiming(sheet, target, 500, false)) readout.setText(lyricsTimingLabel());
            else sheet.dismiss();
        }), -1, -2);
        content.addView(timingAction(c, YumiLocale.getString(R.string.YumiLyricsTimingReset), () -> {
            if (changeLyricsTiming(sheet, target, 0, true)) readout.setText(lyricsTimingLabel());
            else sheet.dismiss();
        }), -1, -2);
        sheet.setCustomContent(content).show();
    }

    /** Custom Frosted Glass Action Menu (replaces stock AlertDialog). */
    private void menu() {
        boolean onlineOn = library.prefs.getBoolean("online", true);
        String speedBadge = String.format(Locale.ROOT, "%.2g×", media.getPlaybackSpeed(true));
        String sleepBadge = YumiPlayerController.isSleepAfterCurrentTrack()
                ? tr("До кінця", "До конца", "End")
                : YumiPlayerController.isSleepTimerActive()
                ? YumiPlayerController.getSleepTimerRemainingMinutes() + tr(" хв", " м", "m")
                : null;
        int themePref = library.prefs.getInt("theme", 0);
        String themeBadge = themePref == 0 ? tr("Авто", "Авто", "Auto")
                : themePref == 1 ? tr("Темна", "Тёмная", "Dark") : tr("Світла", "Светлая", "Light");

        final MessageObject timingTarget = song;
        YumiGlassSheet sheet = new YumiGlassSheet(getContext(), dark, animate, currentAccent,
                song == null ? "Yumi Music" : song.getMusicTitle(),
                song == null ? null : song.getMusicAuthor())
                .add(VectorIcon.SPEED_GAUGE, tr("Швидкість відтворення", "Скорость воспроизведения", "Playback speed"),
                        speedBadge, false, this::openSpeedSheet)
                .add(VectorIcon.EQUALIZER, tr("Еквалайзер", "Эквалайзер", "Equalizer"),
                        YumiConfig.isEqualizerEnabled() ? tr("Увімк.", "Вкл.", "On") : null,
                        YumiConfig.isEqualizerEnabled(), this::openEqualizerSheet)
                .add(VectorIcon.SLEEP_MOON, tr("Таймер сну", "Таймер сна", "Sleep timer"),
                        sleepBadge, sleepBadge != null, this::openSleepTimerSheet)
                .addSection(VectorIcon.PLAYLIST_ADD, tr("Додати до плейлиста", "Добавить в плейлист", "Add to playlist"),
                        null, false, () -> openPlaylistSheet(new ArrayList<>(Collections.singletonList(song))))
                .add(VectorIcon.QUEUE_LIST, tr("Зберегти чергу як плейлист", "Сохранить очередь как плейлист", "Save queue as playlist"),
                        null, false, () -> openPlaylistSheet(media.musicQueue()))
                .add(VectorIcon.CHAT_GOTO, tr("Перейти до повідомлення в чаті", "Перейти к сообщению в чате", "Show in chat"),
                        null, false, this::showInChat)
                .add(VectorIcon.SHARE, tr("Поділитися аудіо", "Поделиться аудио", "Share audio"),
                        null, false, this::shareCurrentTrack)
                .addSection(VectorIcon.SUBTITLES, tr("Імпорт тексту .lrc", "Импорт текста .lrc", "Import .lrc lyrics"),
                        null, false, () -> startPicker(false));
        if (canAdjustLyricsTiming(timingTarget)) {
            sheet.add(VectorIcon.SUBTITLES, YumiLocale.getString(R.string.YumiLyricsTiming),
                    lyricsTimingLabel(), false, () -> openLyricsTimingSheet(timingTarget));
        }
        sheet.add(VectorIcon.IMAGE_ART, tr("Вибрати обкладинку", "Выбрать обложку", "Choose custom artwork"),
                        null, false, () -> startPicker(true))
                .addSection(VectorIcon.THEME_SUN_MOON, tr("Тема плеєра", "Тема плеера", "Player theme"),
                        themeBadge, false, this::openThemeSheet)
                .add(VectorIcon.SPARKLES, tr("Анімації та реакція на біт", "Анимации и реакция на бит", "Animations & beat glow"),
                        null, animate, () -> {
                            library.prefs.edit().putBoolean("animate", !animate).apply();
                            reopen();
                        })
                .add(VectorIcon.GLOBE, tr("Пошук у LRCLIB та iTunes", "Поиск в LRCLIB и iTunes", "LRCLIB & iTunes lookup"),
                        null, onlineOn, () -> {
                            library.prefs.edit().putBoolean("online", !onlineOn).apply();
                            if (song != null) bind(song);
                        })
                .add(VectorIcon.AUDIO_OUTPUT, tr("Аудіопристрої", "Аудиоустройства", "Audio devices"),
                        null, false, this::devices)
                .addSection(VectorIcon.TELEGRAM_PLANE, tr("Стандартний плеєр Telegram", "Стандартный плеер Telegram", "Telegram default player"),
                        null, false, () -> {
                            dismiss();
                            new AudioPlayerAlert(activity, provider).show();
                        })
                .show();
    }

    private void openThemeSheet() {
        int current = library.prefs.getInt("theme", 0);
        new YumiGlassSheet(getContext(), dark, animate, currentAccent,
                tr("Тема плеєра", "Тема плеера", "Player theme"), null)
                .add(VectorIcon.THEME_SUN_MOON, tr("Як у додатку", "Как в приложении", "App theme"), null, current == 0, () -> {
                    library.prefs.edit().putInt("theme", 0).apply();
                    reopen();
                })
                .add(VectorIcon.SLEEP_MOON, tr("Темна", "Тёмная", "Dark"), null, current == 1, () -> {
                    library.prefs.edit().putInt("theme", 1).apply();
                    reopen();
                })
                .add(VectorIcon.SPARKLES, tr("Світла", "Светлая", "Light"), null, current == 2, () -> {
                    library.prefs.edit().putInt("theme", 2).apply();
                    reopen();
                })
                .show();
    }

    private void startPicker(boolean coverPick) {
        picking = song;
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(coverPick ? "image/*" : "*/*");
        try { activity.startActivityForResult(pick, coverPick ? PICK_COVER : PICK_LRC); }
        catch (ActivityNotFoundException e) { picking = null; error(); }
    }

    private void showInChat() {
        if (song == null || !(activity instanceof LaunchActivity) || song.getId() <= 0) return;
        long did = song.getDialogId();
        Bundle args = new Bundle();
        if (DialogObject.isEncryptedDialog(did)) args.putInt("enc_id", DialogObject.getEncryptedChatId(did));
        else if (DialogObject.isUserDialog(did)) args.putLong("user_id", did);
        else args.putLong("chat_id", -did);
        args.putInt("message_id", song.getId());
        dismiss();
        ((LaunchActivity) activity).presentFragment(new ChatActivity(args));
    }

    private void shareCurrentTrack() {
        if (song == null || !MusicLibraryController.allowed(song)) {
            Toast.makeText(activity, tr("Трек захищений від пересилання", "Трек защищён от пересылки", "Track cannot be shared"), Toast.LENGTH_SHORT).show();
            return;
        }
        File f = FileLoader.getInstance(song.currentAccount).getPathToMessage(song.messageOwner);
        if (f == null || !f.isFile()) {
            Toast.makeText(activity, tr("Зачекайте завершення завантаження файлу", "Дождитесь загрузки файла", "Wait for file download to finish"), Toast.LENGTH_SHORT).show();
            return;
        }
        try { AndroidUtilities.openForView(song, activity, provider, false); }
        catch (Exception e) { error(); }
    }

    private void devices() {
        android.media.MediaRouter router = (android.media.MediaRouter) activity.getSystemService(Context.MEDIA_ROUTER_SERVICE);
        int type = android.media.MediaRouter.ROUTE_TYPE_LIVE_AUDIO;
        YumiGlassSheet sheet = new YumiGlassSheet(getContext(), dark, animate, currentAccent,
                tr("Аудіопристрої", "Аудиоустройства", "Audio output"), null);
        if (router != null) {
            android.media.MediaRouter.RouteInfo selected = router.getSelectedRoute(type);
            for (int i = 0; i < router.getRouteCount(); i++) {
                android.media.MediaRouter.RouteInfo route = router.getRouteAt(i);
                if (route.isEnabled() && (route.getSupportedTypes() & type) != 0) {
                    sheet.add(VectorIcon.AUDIO_OUTPUT, String.valueOf(route.getName()), null, route == selected,
                            () -> router.selectRoute(type, route));
                }
            }
        }
        sheet.addSection(VectorIcon.AUDIO_OUTPUT, tr("Налаштування Bluetooth", "Настройки Bluetooth", "Bluetooth settings"),
                null, false, () -> {
                    Intent settings = new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS);
                    if (settings.resolveActivity(activity.getPackageManager()) != null) activity.startActivity(settings);
                    else if (audio != null) audio.adjustVolume(AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI);
                });
        sheet.show();
    }

    public boolean awaitingPicker() {
        return picking != null;
    }

    private void reopen() {
        dismiss();
        open(activity, provider).show();
    }

    private void error() {
        Toast.makeText(activity, tr("Не вдалося прочитати файл", "Не удалось прочитать файл", "Could not read file"), Toast.LENGTH_SHORT).show();
    }

    @Override public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.activeAccountChanged) {
            // Directly shown dialogs aren't owned by the fragment stack. The old
            // song can still be in MediaController after the selected account changes.
            if (UserConfig.selectedAccount != selectedAccountAtOpen) dismiss();
            return;
        }
        if (id == NotificationCenter.onActivityResultReceived) {
            int code = (int) args[0];
            if (picking == null || (code != PICK_COVER && code != PICK_LRC)) return;
            MessageObject target = picking;
            picking = null;
            Intent data = (Intent) args[2];
            if ((int) args[1] != Activity.RESULT_OK || data == null || data.getData() == null ||
                    !"content".equals(data.getData().getScheme())) return;
            ArtworkManager.importFile(library, target, data.getData(), code == PICK_COVER, () -> {
                if (isShowing() && target == song) bind(song);
            }, this::error);
            return;
        }
        if (id == NotificationCenter.messagePlayingSpeedChanged) {
            syncPositionFromPlayer(true);
            updateInfoChips();
            return;
        }
        if (id == NotificationCenter.musicDidLoad || id == NotificationCenter.moreMusicDidLoad) {
            if (mode == 2) queue.post(queue::refresh);
            return;
        }
        if (id == NotificationCenter.messagePlayingDidReset) {
            MessageObject now = media.getPlayingMessageObject();
            if (now == null || !now.isMusic() || now.getDocument() == null || now.currentAccount != library.account) {
                dismiss();
            }
            return;
        }
        if (id == NotificationCenter.messagePlayingDidStart) {
            MessageObject now = media.getPlayingMessageObject();
            if (now == null || !now.isMusic() || now.getDocument() == null || now.currentAccount != library.account) {
                dismiss();
            } else {
                bind(now);
            }
            return;
        }
        if (id == NotificationCenter.messagePlayingPlayStateChanged || id == NotificationCenter.fileLoaded) {
            MessageObject now = media.getPlayingMessageObject();
            if (now == null || !now.isMusic() || now.getDocument() == null || now.currentAccount != library.account) {
                dismiss();
                return;
            }
            if (now != song || media.getAudioInfo() != info) {
                bind(now);
            } else {
                syncPlaybackState(true);
                syncPositionFromPlayer(false);
            }
            return;
        }
        if (id == NotificationCenter.messagePlayingProgressDidChanged || id == NotificationCenter.messagePlayingDidSeek) {
            syncPositionFromPlayer(id == NotificationCenter.messagePlayingDidSeek);
        }
    }

    /**
     * Full-stage host drawing an unclipped colored ambient bloom + soft contact drop shadow
     * locked directly to the album cover card's live scale, translation, and tilt.
     */
    private static final class ArtworkShadowHost extends FrameLayout {
        private final boolean dark;
        private final Paint contactPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix matrix = new Matrix();
        private final RadialGradient unitGlow;
        private View card;
        private int glowColor = 0xff5a3a4a;
        private float intensity = 1f;

        ArtworkShadowHost(Context context, boolean dark) {
            super(context);
            this.dark = dark;
            setWillNotDraw(false);
            unitGlow = new RadialGradient(0f, 0f, 1f,
                    new int[]{0xffffffff, 0x82ffffff, 0x1cffffff, 0x00ffffff},
                    new float[]{0f, 0.48f, 0.78f, 1f}, Shader.TileMode.CLAMP);
            glowPaint.setShader(unitGlow);
            contactPaint.setShader(new RadialGradient(0f, 0f, 1f,
                    new int[]{0xc8000000, 0x52000000, 0x00000000},
                    new float[]{0f, 0.58f, 1f}, Shader.TileMode.CLAMP));
        }

        void bindCard(View card) {
            this.card = card;
        }

        void setShadowTint(int color) {
            if (glowColor == color) return;
            glowColor = color;
            glowPaint.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
            invalidate();
        }

        void setShadowIntensity(float value) {
            if (Math.abs(intensity - value) < 0.01f) return;
            intensity = value;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            int cw = card != null ? card.getWidth() : getWidth();
            int ch = card != null ? card.getHeight() : getHeight();
            if (cw <= 0 || ch <= 0) return;

            float scaleX = card != null ? card.getScaleX() : 1f;
            float scaleY = card != null ? card.getScaleY() : 1f;
            float tx = card != null ? card.getTranslationX() : 0f;
            float ty = card != null ? card.getTranslationY() : 0f;
            float rot = card != null ? card.getRotation() : 0f;
            float cx = (card != null ? (card.getLeft() + cw * 0.5f) : (getWidth() * 0.5f)) + tx;
            float cy = (card != null ? (card.getTop() + ch * 0.5f) : (getHeight() * 0.5f)) + ty;

            // 1. Wide colored ambient bloom spilling smoothly beyond all four edges of the cover
            float rx = cw * 0.64f * scaleX;
            float ry = ch * 0.62f * scaleY;
            matrix.reset();
            matrix.setScale(rx, ry);
            matrix.postRotate(rot);
            matrix.postTranslate(cx, cy + dp(14) * scaleY);
            glowPaint.setAlpha((int) ((dark ? 124 : 78) * intensity));
            canvas.save();
            canvas.concat(matrix);
            canvas.drawCircle(0f, 0f, 1f, glowPaint);
            canvas.restore();

            // 2. Soft dark contact drop shadow anchoring the floating album art
            float cRx = cw * 0.54f * scaleX;
            float cRy = ch * 0.48f * scaleY;
            matrix.reset();
            matrix.setScale(cRx, cRy);
            matrix.postRotate(rot);
            matrix.postTranslate(cx, cy + dp(12) * scaleY);
            contactPaint.setAlpha((int) ((dark ? 152 : 86) * intensity));
            canvas.save();
            canvas.concat(matrix);
            canvas.drawCircle(0f, 0f, 1f, contactPaint);
            canvas.restore();
        }
    }
}
