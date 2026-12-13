package org.telegram.messenger.yumigram.player;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import java.util.Collections;
import java.util.WeakHashMap;
import java.util.Map;
import java.util.Set;

import androidx.palette.graphics.Palette;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.audioinfo.AudioInfo;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.ui.Components.AudioPlayerAlert;
import org.telegram.ui.Components.PlayPauseDrawable;
import org.telegram.ui.Components.SeekBarView;

/**
 * Spotify Player Styler for Yumigram (Юмиграм).
 * Applies Spotify's aesthetic:
 * 1. Prominent Spotify Green (#1DB954) 54x54 circular Play/Pause button with black icon
 * 2. Spotify Green seekbar progress indicator with translucent white track
 * 3. Rounded album artwork container (12dp radius)
 * 4. Dynamic album gradient background or dark Spotify palette (#121212)
 */
public class YumiSpotifyPlayer {

    public static final int SPOTIFY_GREEN = 0xFF1DB954;
    public static final int SPOTIFY_DARK_BG = 0xFF121212;
    public static final int SPOTIFY_ELEVATED_BG = 0xFF181818;
    private static final Map<Bitmap, Integer> PALETTE_CACHE = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Set<Bitmap> PALETTE_PENDING = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<View, Integer> BACKGROUND_COLORS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<View, Integer> BACKGROUND_TARGETS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<View, GradientDrawable> PLAYER_BACKGROUNDS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<View, ValueAnimator> BACKGROUND_ANIMATORS = Collections.synchronizedMap(new WeakHashMap<>());

    public static void applySpotifyStyle(
            AudioPlayerAlert alert,
            View containerView,
            FrameLayout playerLayout,
            View coverContainer,
            ImageView playButton,
            SeekBarView seekBarView,
            MessageObject messageObject
    ) {
        if (!YumiConfig.isSpotifyPlayerEnabled()
                || org.telegram.messenger.yumigram.style.UiStyleManager.getCurrent()
                == org.telegram.messenger.yumigram.style.InterfaceStyle.STANDARD_TELEGRAM) {
            return;
        }

        try {
            // 1. Style Play/Pause button as iconic Spotify circular button
            if (playButton != null) {
                ViewGroup.LayoutParams lp = playButton.getLayoutParams();
                if (lp != null && (lp.width != dp(54) || lp.height != dp(54))) {
                    lp.width = dp(54);
                    lp.height = dp(54);
                    playButton.setLayoutParams(lp);
                }

                GradientDrawable playBg = new GradientDrawable();
                playBg.setShape(GradientDrawable.OVAL);
                playBg.setColor(SPOTIFY_GREEN);

                RippleDrawable ripple = new RippleDrawable(
                        ColorStateList.valueOf(0x33FFFFFF),
                        playBg,
                        null
                );
                playButton.setBackground(ripple);
                playButton.setElevation(dp(4));

                if (playButton.getDrawable() instanceof PlayPauseDrawable) {
                    ((PlayPauseDrawable) playButton.getDrawable()).setColor(Color.BLACK);
                } else {
                    playButton.setColorFilter(Color.BLACK, PorterDuff.Mode.SRC_IN);
                }
            }

            // 2. Style SeekBar with Spotify Green
            if (seekBarView != null) {
                seekBarView.setColors(0x33FFFFFF, SPOTIFY_GREEN);
            }

            // 3. Dynamic background gradient from album artwork
            int topColor = SPOTIFY_ELEVATED_BG;
            boolean hasPalette = false;
            Bitmap coverBitmap = null;
            if (YumiConfig.isSpotifyDynamicColorEnabled()) {
                AudioInfo audioInfo = MediaController.getInstance().getAudioInfo();
                if (audioInfo != null && audioInfo.getCover() != null) {
                    coverBitmap = audioInfo.getCover();
                    Integer cached = PALETTE_CACHE.get(coverBitmap);
                    if (cached != null) {
                        topColor = cached;
                        hasPalette = true;
                    }
                }
            }

            // Palette generation can scan a large cover. Keep it off the UI thread and give
            // every view its own Drawable so both backgrounds retain correct invalidation.
            if (hasPalette) {
                applyAnimatedBackground(playerLayout, topColor);
                if (containerView != playerLayout) applyAnimatedBackground(containerView, topColor);
            } else {
                applyBackground(playerLayout, topColor);
                if (containerView != playerLayout) applyBackground(containerView, topColor);
            }
            if (coverBitmap != null && !coverBitmap.isRecycled() && !PALETTE_CACHE.containsKey(coverBitmap))
                loadPalette(containerView, playerLayout, messageObject, coverBitmap);

            // 4. Style cover artwork container
            if (coverContainer != null) {
                coverContainer.setElevation(dp(6));
            }

        } catch (Throwable e) {
            // Safe fallback
        }
    }

    private static void applyBackground(View view, int color) {
        if (view == null) return;
        ValueAnimator running = BACKGROUND_ANIMATORS.remove(view);
        if (running != null) running.cancel();
        BACKGROUND_TARGETS.put(view, color);
        setBackgroundColor(view, color);
    }

    private static void applyAnimatedBackground(View view, int color) {
        if (view == null) return;
        boolean reducedMotion = org.telegram.messenger.yumigram.style.UiStyleManager.isReducedMotionEnabled()
                || android.os.Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled();
        Integer previousTarget = BACKGROUND_TARGETS.get(view);
        if (previousTarget != null && previousTarget == color) {
            if (reducedMotion && BACKGROUND_ANIMATORS.containsKey(view)) applyBackground(view, color);
            return;
        }
        Integer current = BACKGROUND_COLORS.get(view);
        if (current == null || current == color || reducedMotion) {
            applyBackground(view, color);
            return;
        }
        ValueAnimator running = BACKGROUND_ANIMATORS.remove(view);
        if (running != null) running.cancel();
        BACKGROUND_TARGETS.put(view, color);
        java.lang.ref.WeakReference<View> target = new java.lang.ref.WeakReference<>(view);
        ValueAnimator animator = ValueAnimator.ofObject(new ArgbEvaluator(), current, color);
        animator.setDuration(org.telegram.messenger.yumigram.style.UiStyleManager.duration(420));
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(value -> {
            View animatedView = target.get();
            if (animatedView != null) setBackgroundColor(animatedView, (int) value.getAnimatedValue());
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (target.get() == null) return;
                ValueAnimator active = BACKGROUND_ANIMATORS.get(target.get());
                if (active == animation) BACKGROUND_ANIMATORS.remove(target.get());
            }
        });
        BACKGROUND_ANIMATORS.put(view, animator);
        animator.start();
    }

    private static void setBackgroundColor(View view, int color) {
        GradientDrawable gradient = PLAYER_BACKGROUNDS.get(view);
        if (gradient == null || view.getBackground() != gradient) {
            gradient = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{color, SPOTIFY_DARK_BG});
            gradient.setCornerRadii(new float[]{dp(16), dp(16), dp(16), dp(16), 0, 0, 0, 0});
            PLAYER_BACKGROUNDS.put(view, gradient);
            view.setBackground(gradient);
        } else {
            gradient.setColors(new int[]{color, SPOTIFY_DARK_BG});
        }
        BACKGROUND_COLORS.put(view, color);
    }

    private static void loadPalette(View container, FrameLayout player, MessageObject requested, Bitmap bitmap) {
        synchronized (PALETTE_PENDING) {
            if (PALETTE_CACHE.containsKey(bitmap) || !PALETTE_PENDING.add(bitmap)) return;
        }
        try {
            Palette.from(bitmap).maximumColorCount(12).generate(palette -> {
                int color = extractDominantColor(palette);
                PALETTE_CACHE.put(bitmap, color);
                synchronized (PALETTE_PENDING) { PALETTE_PENDING.remove(bitmap); }
                AndroidUtilities.runOnUIThread(() -> {
                    MessageObject current = MediaController.getInstance().getPlayingMessageObject();
                    boolean sameTrack = requested == current || requested != null && current != null
                            && requested.currentAccount == current.currentAccount
                            && requested.getDialogId() == current.getDialogId()
                            && requested.getId() == current.getId();
                    if (!sameTrack || !YumiConfig.isSpotifyPlayerEnabled()
                            || !YumiConfig.isSpotifyDynamicColorEnabled()
                            || org.telegram.messenger.yumigram.style.UiStyleManager.getCurrent()
                            == org.telegram.messenger.yumigram.style.InterfaceStyle.STANDARD_TELEGRAM) return;
                    applyAnimatedBackground(player, color);
                    if (container != player) applyAnimatedBackground(container, color);
                });
            });
        } catch (RuntimeException ignored) {
            synchronized (PALETTE_PENDING) { PALETTE_PENDING.remove(bitmap); }
        }
    }

    private static int extractDominantColor(Palette palette) {
        try {
            Palette.Swatch darkVibrant = palette.getDarkVibrantSwatch();
            if (darkVibrant != null) {
                return darkVibrant.getRgb();
            }
            Palette.Swatch muted = palette.getDarkMutedSwatch();
            if (muted != null) {
                return muted.getRgb();
            }
            Palette.Swatch dominant = palette.getDominantSwatch();
            if (dominant != null) {
                int rgb = dominant.getRgb();
                float[] hsv = new float[3];
                Color.colorToHSV(rgb, hsv);
                hsv[2] = Math.min(hsv[2], 0.28f);
                return Color.HSVToColor(hsv);
            }
        } catch (RuntimeException ignored) {
        }
        return SPOTIFY_ELEVATED_BG;
    }
}
