package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.style.StyleComponentFactory;
import org.telegram.messenger.yumigram.style.ThemeRoles;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AudioPlayerAlert;
import org.telegram.ui.Components.PlayPauseDrawable;

/** Compact Yumi home player bound to Telegram's current music session. */
final class YumiMiniPlayerView extends FrameLayout implements NotificationCenter.NotificationCenterDelegate {
    interface VisibilityListener { void onPlayerVisibilityChanged(boolean visible); }

    private final MainTabsActivity host;
    private final int account;
    private final VisibilityListener visibilityListener;
    private final TextView title;
    private final TextView artist;
    private final ImageView toggle;
    private final ImageView musicIcon;
    private final org.telegram.ui.Components.BackupImageView coverImage;
    private final PlaybackProgressView progressView;
    private final GradientDrawable iconBackground;
    private final android.graphics.drawable.ShapeDrawable toggleBackground;
    private final PlayPauseDrawable glyph;
    private boolean registered;
    private boolean hasTrack;
    private boolean pageActive = true;
    private boolean navigationVisible = true;
    private boolean reportedVisible;
    private boolean showingCover;
    private MessageObject boundTrack;

    YumiMiniPlayerView(Context context, MainTabsActivity host, VisibilityListener visibilityListener) {
        super(context);
        this.host = host;
        this.account = host.getCurrentAccount();
        this.visibilityListener = visibilityListener;
        ThemeRoles colors = org.telegram.messenger.yumigram.style.UiStyleManager.theme(host.getResourceProvider());
        setPadding(dp(10), dp(8), dp(10), dp(8));
        setBackground(StyleComponentFactory.createSurface(host.getResourceProvider(),
                org.telegram.messenger.yumigram.style.InterfaceStyle.YUMI, StyleComponentFactory.Surface.MODULE));
        setFocusable(true);
        setClickable(true);
        setOnClickListener(v -> openPlayer());

        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        addView(row, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        FrameLayout coverSlot = new FrameLayout(context);
        musicIcon = new ImageView(context);
        musicIcon.setImageResource(R.drawable.yumi_category_player);
        musicIcon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        musicIcon.setColorFilter(colors.accent, PorterDuff.Mode.SRC_IN);
        iconBackground = new GradientDrawable();
        iconBackground.setColor(Theme.multAlpha(colors.accent, .12f));
        iconBackground.setCornerRadius(dp(12));
        musicIcon.setBackground(iconBackground);
        musicIcon.setClipToOutline(true);
        int inset = dp(9);
        musicIcon.setPadding(inset, inset, inset, inset);
        musicIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        coverSlot.addView(musicIcon, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        coverImage = new org.telegram.ui.Components.BackupImageView(context);
        coverImage.setRoundRadius(dp(12));
        coverImage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        coverSlot.addView(coverImage, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        row.addView(coverSlot, new LinearLayout.LayoutParams(dp(42), dp(42)));

        LinearLayout copy = new LinearLayout(context);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setGravity(Gravity.CENTER_VERTICAL);
        copy.setPadding(dp(10), 0, dp(8), 0);
        title = new TextView(context);
        title.setTextSize(14);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        title.setTextColor(colors.primaryText);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        copy.addView(title, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        artist = new TextView(context);
        artist.setTextSize(12);
        artist.setTextColor(colors.secondaryText);
        artist.setSingleLine(true);
        artist.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams artistParams = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        artistParams.topMargin = dp(2);
        copy.addView(artist, artistParams);
        row.addView(copy, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));

        toggle = new ImageView(context);
        glyph = new PlayPauseDrawable(22);
        glyph.setColorFilter(new android.graphics.PorterDuffColorFilter(colors.accent, PorterDuff.Mode.SRC_IN));
        toggle.setImageDrawable(glyph);
        glyph.setParent(toggle);
        toggleBackground = Theme.createRoundRectDrawable(dp(20), Theme.multAlpha(colors.accent, .12f));
        toggle.setBackground(toggleBackground);
        toggle.setFocusable(true);
        toggle.setOnClickListener(v -> togglePlayback());
        row.addView(toggle, new LinearLayout.LayoutParams(dp(42), dp(42)));

        progressView = new PlaybackProgressView(context);
        FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, dp(18), Gravity.BOTTOM);
        progressParams.leftMargin = dp(12);
        progressParams.rightMargin = dp(12);
        progressParams.bottomMargin = dp(3);
        progressView.setColors(Theme.multAlpha(colors.accent, .18f), colors.accent);
        addView(progressView, progressParams);
        update();
    }

    void setPagePosition(float position) {
        pageActive = Math.abs(position) < .99f;
        syncVisibility();
    }

    void setNavigationVisible(boolean visible) {
        navigationVisible = visible;
        syncVisibility();
    }

    void refresh() {
        applyTheme();
        update();
    }

    boolean isVisibleOnHome() { return hasTrack && pageActive && navigationVisible; }

    private void applyTheme() {
        ThemeRoles colors = org.telegram.messenger.yumigram.style.UiStyleManager.theme(host.getResourceProvider());
        setBackground(StyleComponentFactory.createSurface(host.getResourceProvider(),
                org.telegram.messenger.yumigram.style.InterfaceStyle.YUMI, StyleComponentFactory.Surface.MODULE));
        title.setTextColor(colors.primaryText);
        artist.setTextColor(colors.secondaryText);
        if (!showingCover) musicIcon.setColorFilter(colors.accent, PorterDuff.Mode.SRC_IN);
        iconBackground.setColor(Theme.multAlpha(colors.accent, .12f));
        progressView.setColors(Theme.multAlpha(colors.accent, .18f), colors.accent);
        glyph.setColorFilter(new android.graphics.PorterDuffColorFilter(colors.accent, PorterDuff.Mode.SRC_IN));
        toggleBackground.getPaint().setColor(Theme.multAlpha(colors.accent, .12f));
        invalidate();
    }

    private void openPlayer() {
        Context context = host.getParentActivity();
        if (context != null && hasTrack) org.telegram.ui.music.YumiMusicPlayer.open(context, host.getResourceProvider()).show();
    }

    private void togglePlayback() {
        MessageObject track = currentTrack();
        if (track == null) return;
        MediaController controller = MediaController.getInstance();
        if (controller.isMessagePaused()) controller.playMessage(track);
        else controller.pauseMessage(track);
        update();
    }

    private MessageObject currentTrack() {
        MessageObject track = MediaController.getInstance().getPlayingMessageObject();
        return track != null && track.currentAccount == account && track.isMusic() ? track : null;
    }

    private void update() {
        MessageObject track = currentTrack();
        hasTrack = track != null;
        if (track != null) {
            CharSequence name = track.getMusicTitle();
            CharSequence author = track.getMusicAuthor();
            title.setText(android.text.TextUtils.isEmpty(name) ? YumiLocale.getString(R.string.YumiNowPlaying) : name);
            artist.setText(android.text.TextUtils.isEmpty(author) ? YumiLocale.getString(R.string.Music) : author);
            progressView.setProgress(track.audioProgress);
            if (boundTrack != track) {
                boundTrack = track;
                if (track.getDocument() != null) {
                    org.telegram.ui.music.ArtworkManager.bind(coverImage, track, true, color -> {});
                } else {
                    coverImage.setImageDrawable(null);
                }
            }
            boolean paused = MediaController.getInstance().isMessagePaused();
            glyph.setPause(!paused, false);
            toggle.setContentDescription(YumiLocale.getString(paused ? R.string.AccActionPlay : R.string.AccActionPause));
            setContentDescription(title.getText() + ", " + artist.getText() + ", " +
                    YumiLocale.getString(paused ? R.string.AccActionPlay : R.string.AccActionPause));
        } else {
            boundTrack = null;
            coverImage.setImageDrawable(null);
            setCover(null);
            progressView.setProgress(0f);
        }
        syncVisibility();
    }

    private void setCover(Bitmap cover) {
        boolean available = cover != null && !cover.isRecycled();
        if (available) {
            musicIcon.setImageBitmap(cover);
            musicIcon.setPadding(0, 0, 0, 0);
            musicIcon.clearColorFilter();
        } else {
            int inset = dp(9);
            musicIcon.setImageResource(R.drawable.yumi_category_player);
            musicIcon.setPadding(inset, inset, inset, inset);
            musicIcon.setColorFilter(org.telegram.messenger.yumigram.style.UiStyleManager
                    .theme(host.getResourceProvider()).accent, PorterDuff.Mode.SRC_IN);
        }
        showingCover = available;
    }

    private void syncVisibility() {
        boolean visible = hasTrack && pageActive && navigationVisible;
        setVisibility(visible ? View.VISIBLE : View.GONE);
        if (reportedVisible != visible) {
            reportedVisible = visible;
            if (visibilityListener != null) visibilityListener.onPlayerVisibilityChanged(visible);
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!registered) {
            NotificationCenter center = NotificationCenter.getInstance(account);
            center.addObserver(this, NotificationCenter.messagePlayingDidStart);
            center.addObserver(this, NotificationCenter.messagePlayingPlayStateChanged);
            center.addObserver(this, NotificationCenter.messagePlayingProgressDidChanged);
            registered = true;
        }
        update();
    }

    @Override protected void onDetachedFromWindow() {
        if (registered) {
            NotificationCenter center = NotificationCenter.getInstance(account);
            center.removeObserver(this, NotificationCenter.messagePlayingDidStart);
            center.removeObserver(this, NotificationCenter.messagePlayingPlayStateChanged);
            center.removeObserver(this, NotificationCenter.messagePlayingProgressDidChanged);
            registered = false;
        }
        super.onDetachedFromWindow();
    }

    @Override public void didReceivedNotification(int id, int notificationAccount, Object... args) {
        if (notificationAccount != account) return;
        if (id == NotificationCenter.messagePlayingProgressDidChanged) {
            MessageObject track = currentTrack();
            if (track != null) {
                if (!progressView.dragging) progressView.setProgress(track.audioProgress);
            } else if (hasTrack) {
                update();
            }
            return;
        }
        update();
    }

    private final class PlaybackProgressView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float progress;
        private int trackColor, progressColor;
        private int describedDuration = -1;
        private boolean dragging;

        PlaybackProgressView(Context context) {
            super(context);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            setClickable(true);
            setFocusable(true);
        }

        void setColors(int trackColor, int progressColor) {
            this.trackColor = trackColor;
            this.progressColor = progressColor;
            invalidate();
        }

        void setProgress(float value) {
            float next = Math.max(0f, Math.min(1f, value));
            boolean progressChanged = progress != next;
            progress = next;
            MessageObject track = currentTrack();
            if (track != null) {
                int duration = Math.max(0, (int) track.getDuration());
                if (progressChanged || duration != describedDuration) {
                    int current = Math.max(0, Math.min(duration, Math.round(duration * progress)));
                    String currentTime = org.telegram.messenger.LocaleController.formatPluralString("Minutes", current / 60)
                            + ' ' + org.telegram.messenger.LocaleController.formatPluralString("Seconds", current % 60);
                    String totalTime = org.telegram.messenger.LocaleController.formatPluralString("Minutes", duration / 60)
                            + ' ' + org.telegram.messenger.LocaleController.formatPluralString("Seconds", duration % 60);
                    String durationDescription = org.telegram.messenger.LocaleController.formatString(
                            "AccDescrPlayerDuration", R.string.AccDescrPlayerDuration, currentTime, totalTime);
                    setContentDescription(title.getText() + ", " + durationDescription);
                    describedDuration = duration;
                }
            } else if (describedDuration != -1) {
                setContentDescription(null);
                describedDuration = -1;
            }
            if (progressChanged) invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float lineHeight = dp(2);
            float top = (getHeight() - lineHeight) / 2f;
            float radius = lineHeight / 2f;
            paint.setColor(trackColor);
            canvas.drawRoundRect(0, top, getWidth(), top + lineHeight, radius, radius, paint);
            paint.setColor(progressColor);
            canvas.drawRoundRect(0, top, getWidth() * progress, top + lineHeight, radius, radius, paint);
        }

        @Override public boolean onTouchEvent(android.view.MotionEvent event) {
            int action = event.getActionMasked();
            if (action == android.view.MotionEvent.ACTION_DOWN) {
                dragging = true;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                updateFromTouch(event.getX());
                return true;
            } else if (action == android.view.MotionEvent.ACTION_MOVE) {
                updateFromTouch(event.getX());
                return true;
            } else if (action == android.view.MotionEvent.ACTION_UP) {
                updateFromTouch(event.getX());
                dragging = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                MessageObject track = currentTrack();
                if (track != null) {
                    MediaController.getInstance().seekToProgress(track, progress);
                }
                performClick();
                return true;
            } else if (action == android.view.MotionEvent.ACTION_CANCEL) {
                dragging = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                MessageObject track = currentTrack();
                if (track != null) setProgress(track.audioProgress);
                return true;
            }
            return super.onTouchEvent(event);
        }

        private void updateFromTouch(float x) {
            if (getWidth() <= 0) return;
            setProgress(x / getWidth());
        }

        @Override public boolean performClick() {
            super.performClick();
            return true;
        }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("android.widget.SeekBar");
            info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(
                    AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_FLOAT, 0f, 1f, progress));
        }

        @Override public boolean performAccessibilityAction(int action, Bundle arguments) {
            if (Build.VERSION.SDK_INT >= 24 && action == 16908349 /* ACTION_SET_PROGRESS */
                    && arguments != null) {
                setProgress(arguments.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, progress));
                MessageObject track = currentTrack();
                if (track != null) MediaController.getInstance().seekToProgress(track, progress);
                return true;
            }
            return super.performAccessibilityAction(action, arguments);
        }
    }
}
