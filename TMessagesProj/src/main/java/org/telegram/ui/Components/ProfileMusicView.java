package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.AndroidUtilities.lerp;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;
import static org.telegram.ui.ActionBar.Theme.multAlpha;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.animation.ValueAnimator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;

public class ProfileMusicView extends View {

    private final Theme.ResourcesProvider resourcesProvider;
    private final PorterDuffColorFilter filterColorWhite = new PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN);
    private final PorterDuffColorFilter filterColorBlack = new PorterDuffColorFilter(Color.BLACK, PorterDuff.Mode.SRC_IN);

    private Text author, title;
    private CharSequence authorText, titleText;
    private CharSequence trackArtistText, trackTitleText;
    private boolean hasMusicDocument;
    private boolean profileV2;
    private boolean profileV2MusicPlaying;
    private final float[] profileV2BarHeights = {12f, 8f, 4f};
    private final float[] profileV2BarVelocities = {0f, 0f, 0f};
    private final float[] profileV2BarTargets = {12f, 8f, 4f};
    private long profileV2BarsLastTime;
    private float profileV2BarsTime;
    private float profileV2AudioBeat;
    private float profileV2AudioBass;
    private float profileV2AudioEnergy;
    private boolean profileV2PulseAnalyzed;
    private ProfileMusicView trailingView;
    private ProfileMusicView leadingView;

    private boolean isReducedMotionEnabled() {
        return org.telegram.messenger.yumigram.style.UiStyleManager.isReducedMotionEnabled();
    }

    // The two pills share a centered row and the same profile/blur animation state.
    public void setTrailingView(ProfileMusicView view) {
        trailingView = view;
        view.leadingView = this;
        invalidate();
        view.invalidate();
    }

    private final Paint iconPaint = new Paint();
    private final Paint arrowPaint = new Paint();
    private final Path arrowPath = new Path();
    private final Drawable icon;

    private final RectF rect = new RectF();

    public void getButtonBoundsOnScreen(RectF bounds) {
        int[] location = new int[2];
        getLocationOnScreen(location);
        bounds.set(rect);
        bounds.offset(location[0], location[1]);
    }

    private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] profileV2ProgressHsv = new float[3];
    private final Path clipPath = new Path();

    private final ButtonBounce bounce = new ButtonBounce(this);
    private boolean touchCaptured;
    private boolean profileV2PillHovered;
    private boolean scrubStarted, gestureMoved, longPressTriggered;
    private float touchDownX, touchDownY, scrubStart, scrubFraction = -1f;
    private MessageObject profilePlaybackMessage;
    private MessageObject touchPlaybackMessage;
    private int touchPlaybackGeneration;
    private TLRPC.Document profileV2PlaybackDocument;
    private float playbackProgress;
    private float playbackProgressAnchor;
    private long playbackProgressAnchorTime;
    private final int touchSlop;
    private final Runnable longPressRunnable = () -> {
        if (touchCaptured && profileV2 && !isProfileV2PillTouchVisible()) {
            retireProfileV2PillGesture();
            return;
        }
        if (touchCaptured && !gestureMoved && profileV2 && bounce.isPressed()) {
            longPressTriggered = performLongClick();
            if (longPressTriggered) bounce.setPressed(false);
        }
    };

    public ProfileMusicView(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        touchSlop = android.view.ViewConfiguration.get(context).getScaledTouchSlop();

        icon = context.getResources().getDrawable(R.drawable.files_music).mutate();

        arrowPaint.setStyle(Paint.Style.STROKE);
        arrowPaint.setStrokeCap(Paint.Cap.ROUND);
        arrowPaint.setStrokeJoin(Paint.Join.ROUND);
        arrowPath.moveTo(0, -dpf2(3.33f));
        arrowPath.lineTo(dpf2(3.16f), 0);
        arrowPath.lineTo(0, dpf2(3.33f));

        setColor(null);
        setText("Author", " - Title");
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(
                MeasureSpec.getSize(widthMeasureSpec),
                MeasureSpec.EXACTLY
            ),
            MeasureSpec.makeMeasureSpec(
                dp(37),
                MeasureSpec.EXACTLY
            )
        );
    }

    protected int textColor = Color.WHITE;
    protected boolean hasProfileColor;
    private float parentExpanded;
    private int buttonColor;
    private boolean hasColorById;
    private RadialGradient radialGradient;
    private float radialGradientWidth;
    private final Paint shaderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();

    public void setColor(MessagesController.PeerColor peerColor) {
        hasProfileColor = peerColor != null;
        if (trailingView != null) trailingView.setColor(peerColor);
        invalidate();
    }

    // Same color as ProfileActionsView buttons.
    public void setButtonColor(int color, boolean hasColorById) {
        if (trailingView != null) trailingView.setButtonColor(color, hasColorById);
        if (buttonColor == color && this.hasColorById == hasColorById) return;
        buttonColor = color;
        this.hasColorById = hasColorById;
        radialGradient = null;
        backgroundPaint.setColor(color);
        checkTextColor();
    }

    private boolean isButtonColorLight() {
        return AndroidUtilities.computePerceivedBrightness(buttonColor) > 0.72f;
    }

    private void checkTextColor() {
        final boolean useBlackText = !hasColorById && parentExpanded < 0.8f && isButtonColorLight();
        textColor = useBlackText ? Color.BLACK : Color.WHITE;
        icon.setColorFilter(useBlackText ? filterColorBlack : filterColorWhite);
        iconPaint.setColor(textColor);
        arrowPaint.setColor(Theme.multAlpha(textColor, 0.85f));
        invalidate();
    }

    public void setParentExpanded(float expanded) {
        if (trailingView != null) trailingView.setParentExpanded(expanded);
        if (parentExpanded != expanded) {
            parentExpanded = expanded;
            checkTextColor();
            invalidate();
        }
    }



    public void setMusicDocument(TLRPC.Document document) {
        trackArtistText = getAuthor(document);
        trackTitleText = getTitle(document);
        hasMusicDocument = true;
        updateMusicText();
    }

    public static CharSequence getTitle(TLRPC.Document document) {
        if (document == null) {
            return null;
        }
        for (int a = 0; a < document.attributes.size(); a++) {
            TLRPC.DocumentAttribute attribute = document.attributes.get(a);
            if (attribute instanceof TLRPC.TL_documentAttributeAudio) {
                String title = attribute.title;
                if (title == null || title.length() == 0) {
                    title = FileLoader.getDocumentFileName(document);
                }
                return title;
            }
        }
        String fileName = FileLoader.getDocumentFileName(document);
        if (!TextUtils.isEmpty(fileName)) {
            return fileName;
        }
//        return getString(R.string.AudioUnknownTitle);
        return null;
    }

    public static CharSequence getAuthor(TLRPC.Document document) {
        if (document == null) {
            return null;
        }
        for (int a = 0; a < document.attributes.size(); a++) {
            TLRPC.DocumentAttribute attribute = document.attributes.get(a);
            if (attribute instanceof TLRPC.TL_documentAttributeAudio) {
                if (!attribute.voice) {
                    return attribute.performer;
                }
            }
        }
        return null;
    }

    public void setText(CharSequence author, CharSequence title) {
        authorText = author;
        titleText = title;
        this.author = new Text(author, profileV2 ? 12 : 11, AndroidUtilities.bold());
        this.title = new Text(title, profileV2 ? 12 : 11, profileV2 ? AndroidUtilities.regular() : null);

        setContentDescription(getString(R.string.AccDescrProfileMusic) + " " + author + (profileV2 ? title : " — " + title));
    }

    public void setProfileV2(boolean enabled) {
        if (profileV2 == enabled) return;
        if (profileV2 && touchCaptured) retireProfileV2PillGesture();
        profileV2 = enabled;
        radialGradient = null;
        if (hasMusicDocument || profileV2PlaybackDocument != null) {
            updateMusicText();
        } else if (authorText != null && titleText != null) {
            setText(authorText, titleText);
        }
        invalidate();
    }

    public void setMusicPlaying(boolean playing) {
        if (profileV2MusicPlaying == playing) return;
        playbackProgressAnchor = getProfilePlaybackProgress();
        playbackProgressAnchorTime = SystemClock.uptimeMillis();
        profileV2MusicPlaying = playing;
        if (!playing) {
            profileV2AudioBeat = 0f;
            profileV2AudioBass = 0f;
            profileV2AudioEnergy = 0f;
            profileV2PulseAnalyzed = false;
        }
        profileV2BarsLastTime = SystemClock.uptimeMillis();
        if (playing) profileV2BarsTime = 0f;
        invalidate();
    }

    public void setMusicPulse(float bass, float beat, float energy, boolean analyzed) {
        bass = Utilities.clamp01(bass);
        beat = Utilities.clamp01(beat);
        energy = Utilities.clamp01(energy);
        if (Math.abs(profileV2AudioBass - bass) < .01f && Math.abs(profileV2AudioBeat - beat) < .01f && Math.abs(profileV2AudioEnergy - energy) < .01f && profileV2PulseAnalyzed == analyzed) return;
        profileV2AudioBass = bass;
        profileV2AudioBeat = beat;
        profileV2AudioEnergy = energy;
        profileV2PulseAnalyzed = analyzed;
        invalidate();
    }

    public void setProfilePlayback(MessageObject messageObject, float progress) {
        if (profileV2 && profilePlaybackMessage != messageObject) {
            cancelProfileScrub();
        }
        profilePlaybackMessage = messageObject;
        // The caller passes only this profile's account/dialog-scoped playing
        // item, including paused tracks. Progress frames must not rebuild text.
        final TLRPC.Document previousDocument = profileV2PlaybackDocument;
        profileV2PlaybackDocument = messageObject != null ? messageObject.getDocument() : null;
        final boolean trackChanged = profileV2 && previousDocument != profileV2PlaybackDocument;
        if (trackChanged) {
            updateMusicText();
            // Both pills compute their positions from the shared row's widths.
            // Retire the companion's previous display list when the track changes.
            if (trailingView != null) trailingView.invalidate();
        }
        playbackProgress = Utilities.clamp01(progress);
        playbackProgressAnchor = playbackProgress;
        playbackProgressAnchorTime = SystemClock.uptimeMillis();
        if (trackChanged || scrubFraction < 0f) {
            invalidate();
        }
    }

    public boolean hasProfilePlayback() {
        return profilePlaybackMessage != null;
    }

    private float getProfilePlaybackProgress() {
        if (scrubFraction >= 0f) {
            return Utilities.clamp01(scrubFraction);
        }
        float progress = playbackProgress;
        if (profileV2 && profileV2MusicPlaying && profilePlaybackMessage != null && profilePlaybackMessage.getDuration() > 0 && playbackProgressAnchorTime > 0L) {
            final float duration = (float) profilePlaybackMessage.getDuration();
            final float elapsed = Math.max(0f, (SystemClock.uptimeMillis() - playbackProgressAnchorTime) / 1000f);
            progress = Math.min(1f, playbackProgressAnchor + elapsed / duration);
        }
        return Utilities.clamp01(progress);
    }

    private void updateMusicText() {
        CharSequence artist = trackArtistText;
        CharSequence track = trackTitleText;
        if (profileV2) {
            if (profileV2PlaybackDocument != null) {
                artist = getAuthor(profileV2PlaybackDocument);
                track = getTitle(profileV2PlaybackDocument);
            }
            if (TextUtils.isEmpty(track)) track = getString(R.string.AudioUnknownTitle);
            if (TextUtils.isEmpty(artist)) artist = getString(R.string.AudioUnknownArtist);
            setText(track, " - " + artist);
            return;
        }
        if (TextUtils.isEmpty(artist)) {
            if (TextUtils.isEmpty(track)) {
                artist = getString(R.string.AudioUnknownArtist);
                track = " - " + getString(R.string.AudioUnknownTitle);
            } else {
                artist = "";
            }
        } else if (!TextUtils.isEmpty(track)) {
            track = " - " + track;
        } else {
            track = "";
        }
        setText(artist, track);
    }

    /** The pill's glass, like the action buttons'; without it the pill is filled with their color. */
    @Nullable
    private BlurredBackgroundDrawable glass;
    private float glassRadius;

    /** The pill on glass, see {@link ProfileButtonsGlass#actionsFactory}. */
    public void setGlassFactory(@Nullable BlurredBackgroundDrawableViewFactory factory) {
        if (trailingView != null) trailingView.setGlassFactory(factory);
        glass = factory != null ? factory.create(this, ProfileButtonsGlass.NO_COLORS) : null;
        glassRadius = 0;
        invalidate();
    }

    private float currentHeight;

    @Override
    public void setAlpha(float alpha) {
        super.setAlpha(alpha);
        if (profileV2 && touchCaptured && !(getAlpha() > 0f)) retireProfileV2PillGesture();
        if (trailingView != null) trailingView.setAlpha(alpha);
    }

    @Override
    public void setVisibility(int visibility) {
        super.setVisibility(visibility);
        if (profileV2 && touchCaptured && getVisibility() != VISIBLE) retireProfileV2PillGesture();
    }

    protected boolean isOnProfilePhoto() {
        return parentExpanded >= 0.8f;
    }

    public void updatePosition(float y, float newHeight) {
        if (trailingView != null) trailingView.updatePosition(y, newHeight);
        currentHeight = newHeight;
        setTranslationY(y - dp(12));
        if (profileV2 && touchCaptured && !(currentHeight > 0f)) retireProfileV2PillGesture();
        invalidate();
    }

    private boolean isProfileScrubCurrent() {
        if (!profileV2 || touchPlaybackMessage == null || touchPlaybackMessage != profilePlaybackMessage) return false;
        final MediaController controller = MediaController.getInstance();
        return touchPlaybackMessage == controller.getPlayingMessageObject()
                && touchPlaybackGeneration == controller.getPlaybackGeneration()
                && controller.isPlayingMessage(touchPlaybackMessage)
                && !controller.isDownloadingCurrentMessage();
    }

    private void cancelProfileScrub() {
        touchPlaybackMessage = null;
        if (scrubStarted || scrubFraction >= 0f) {
            scrubStarted = false;
            gestureMoved = true; // a retired drag must not turn into a tap
            scrubFraction = -1f;
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        }
    }

    private boolean commitProfileScrub() {
        if (!scrubStarted || !isProfileScrubCurrent()) return false;
        final float progress = scrubFraction < 0f ? getProfilePlaybackProgress() : scrubFraction;
        if (!MediaController.getInstance().seekToProgress(touchPlaybackMessage, progress)) return false;
        playbackProgress = progress;
        playbackProgressAnchor = progress;
        playbackProgressAnchorTime = SystemClock.uptimeMillis();
        return true;
    }

    private boolean isProfileV2PillTouchVisible() {
        return isEnabled() && isClickable() && hasVisibleProfileV2Pill();
    }

    private void retireProfileV2PillGesture() {
        final boolean owned = touchCaptured;
        removeCallbacks(longPressRunnable);
        touchCaptured = false;
        touchPlaybackMessage = null;
        touchPlaybackGeneration = 0;
        scrubStarted = gestureMoved = longPressTriggered = false;
        scrubFraction = -1f;
        bounce.setPressed(false);
        if (owned) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
            invalidate();
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        final int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (profileV2) {
                if (touchCaptured) retireProfileV2PillGesture();
                else removeCallbacks(longPressRunnable);
            }
            touchCaptured = currentHeight > 0 && rect.contains(event.getX(), event.getY())
                    && (!profileV2 || isProfileV2PillTouchVisible());
            touchPlaybackMessage = touchCaptured && profileV2 ? profilePlaybackMessage : null;
            touchPlaybackGeneration = touchPlaybackMessage != null ? MediaController.getInstance().getPlaybackGeneration() : 0;
            scrubStarted = gestureMoved = false;
            touchDownX = event.getX();
            touchDownY = event.getY();
            scrubStart = getProfilePlaybackProgress();
            scrubFraction = -1f;
            longPressTriggered = false;
            bounce.setPressed(touchCaptured);
            if (touchCaptured && profileV2) postDelayed(longPressRunnable, 400);
            return touchCaptured;
        }
        if (!touchCaptured) return false;
        // V2's pill uses a single pointer. A second pointer can replace index
        // zero on POINTER_UP; never let that finish the previous tap or scrub.
        if (profileV2 && (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_POINTER_UP)) {
            retireProfileV2PillGesture();
            return true;
        }
        if (profileV2 && !isProfileV2PillTouchVisible()) {
            retireProfileV2PillGesture();
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            float dx = event.getX() - touchDownX;
            float dy = event.getY() - touchDownY;
            if (!gestureMoved && Math.hypot(dx, dy) > touchSlop) {
                gestureMoved = true;
                removeCallbacks(longPressRunnable);
                if (isProfileScrubCurrent() && Math.abs(dx) > Math.abs(dy) * 1.1f) {
                    scrubStarted = true;
                    scrubStart = getProfilePlaybackProgress();
                    bounce.setPressed(false);
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                } else if (Math.abs(dy) > Math.abs(dx) * 1.1f) {
                    bounce.setPressed(false);
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                } else {
                    bounce.setPressed(false);
                }
            }
            if (scrubStarted && !isProfileScrubCurrent()) cancelProfileScrub();
            if (scrubStarted) {
                scrubFraction = Utilities.clamp01(scrubStart + dx / Math.max(1f, rect.width()));
                invalidate();
            } else if (!gestureMoved) {
                bounce.setPressed(currentHeight > 0 && rect.contains(event.getX(), event.getY()));
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            removeCallbacks(longPressRunnable);
            final boolean clicked = action == MotionEvent.ACTION_UP && !gestureMoved && !longPressTriggered && currentHeight > 0 && bounce.isPressed()
                    && rect.contains(event.getX(), event.getY());
            if (action == MotionEvent.ACTION_UP) commitProfileScrub();
            touchPlaybackMessage = null;
            bounce.setPressed(false);
            touchCaptured = false;
            scrubStarted = gestureMoved = false;
            scrubFraction = -1f;
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
            if (clicked) performClick();
        }
        return true;
    }

    protected float getContentWidth(float maxWidth) {
        if (profileV2) {
            final float textWidth = Math.max(0, maxWidth - dp(16));
            this.author.ellipsize(textWidth);
            this.title.ellipsize(Math.max(0, textWidth - this.author.getWidth()));
            return dp(16) + this.author.getWidth() + this.title.getWidth();
        }
        final float textWidth = Math.max(0, maxWidth - dp(16) - dp(16.6f) - dp(8));
        this.author.ellipsize(textWidth / 2f);
        this.title.ellipsize(Math.max(0, textWidth - this.author.getWidth()));
        return dp(16.6f) + this.author.getWidth() + this.title.getWidth() + dp(8);
    }

    protected void drawContent(Canvas canvas, float alpha) {
        final float cy = getHeight() / 2f;

        if (profileV2) {
            final long now = SystemClock.uptimeMillis();
            final float dt = profileV2BarsLastTime == 0L ? 0f : Math.min(1f / 30f, Math.max(0f, (now - profileV2BarsLastTime) / 1000f));
            profileV2BarsLastTime = now;
            profileV2BarsTime += dt;
            final float[] targets = profileV2BarTargets;
            if (profileV2MusicPlaying) {
                if (isReducedMotionEnabled()) {
                    // Telegram iOS keeps the playing glyph readable, but holds its bars steady under Reduce Motion.
                    targets[0] = 8f;
                    targets[1] = 8.6f;
                    targets[2] = 8f;
                } else if (profileV2PulseAnalyzed) {
                    targets[0] = 4f + 8f * profileV2AudioBass;
                    targets[1] = 4f + 8f * Math.min(.35f * profileV2AudioEnergy + .8f * profileV2AudioBeat, 1f);
                    targets[2] = 4f + 8f * profileV2AudioEnergy * (.55f + .45f * (float) Math.sin(Math.PI * profileV2BarsTime * 2f));
                } else {
                    final float t = profileV2BarsTime;
                    final float bass = .5f + .5f * (float) Math.sin(t * 2f * (float) Math.PI * 1.7f);
                    final float beat = Math.max(0f, (float) Math.sin(t * 2f * (float) Math.PI * 2f));
                    final float energy = .55f + .35f * (float) Math.sin(t * 2f * (float) Math.PI * .9f + 1f);
                    targets[0] = 4f + 8f * bass;
                    targets[1] = 4f + 8f * Math.min(.35f * energy + .8f * beat, 1f);
                    targets[2] = 4f + 8f * energy * (.55f + .45f * (float) Math.sin((float) Math.PI * t * 2f));
                }
            } else {
                targets[0] = 12f;
                targets[1] = 8f;
                targets[2] = 4f;
            }
            final int wasAlpha = iconPaint.getAlpha();
            iconPaint.setAlpha((int) (wasAlpha * alpha));
            boolean barsMoving = profileV2MusicPlaying;
            for (int i = 0; i < profileV2BarHeights.length; i++) {
                profileV2BarVelocities[i] += (380f * (targets[i] - profileV2BarHeights[i]) - 30f * profileV2BarVelocities[i]) * dt;
                profileV2BarHeights[i] += profileV2BarVelocities[i] * dt;
                barsMoving |= Math.abs(targets[i] - profileV2BarHeights[i]) > .05f || Math.abs(profileV2BarVelocities[i]) > .05f;
                final float height = dp(Math.max(2f, Math.min(12f, profileV2BarHeights[i])));
                final float left = dp(i * 3);
                final float barTop = cy - height / 2f;
                canvas.drawRoundRect(left, barTop, left + dp(2), barTop + height, dp(1), dp(1), iconPaint);
            }
            iconPaint.setAlpha(wasAlpha);
            if (barsMoving && isAttachedToWindow()) postInvalidateDelayed(33);
            canvas.translate(dp(16), 0);
            this.author.draw(canvas, 0, cy, textColor, alpha);
            canvas.translate(this.author.getWidth(), 0);
            this.title.draw(canvas, 0, cy, textColor, 0.65f * alpha);
            return;
        }

        final int iconSz = dp(13);
        icon.setBounds(0, (int) cy - iconSz / 2, iconSz, (int) cy + iconSz / 2);
        icon.draw(canvas);

        canvas.translate(dp(16.6f), 0);
        this.author.draw(canvas, 0, cy, textColor, alpha);
        canvas.translate(this.author.getWidth(), 0);
        this.title.draw(canvas, 0, cy, textColor, 0.85f * alpha);
        canvas.translate(this.title.getWidth(), 0);

        arrowPaint.setStrokeWidth(dpf2(1.16f));
        canvas.translate(dpf2(4.8f), cy);
        canvas.drawPath(arrowPath, arrowPaint);
    }

    /** Scale a pill's full content when its frame is narrower than its natural size. */
    protected float getProfileV2ContentScale(float availableWidth) {
        return 1f;
    }

    protected float getProfileV2ContentInset() {
        return dp(14);
    }

    private boolean hasVisibleCompanion() {
        ProfileMusicView companion = trailingView != null ? trailingView : leadingView;
        return companion != null && companion.getVisibility() == VISIBLE;
    }

    protected float getPillWidth(float maxWidth) {
        if (profileV2) {
            final float inset = dp(28);
            return Math.min(Math.max(0, maxWidth), inset + getContentWidth(Math.max(0, maxWidth - inset)));
        }
        return Math.min(Math.max(0, maxWidth), dp(16) + getContentWidth(Math.max(0, maxWidth)));
    }

    private int getProfileV2ProgressFill(float alpha) {
        if (!hasColorById) {
            // A plain light header uses a white button material; deriving
            // the fill from that button would paint white on white. The
            // music island instead uses the current theme's accent ink.
            final int accent = Theme.getColor(Theme.key_featuredStickers_addButton, resourcesProvider);
            return ColorUtils.setAlphaComponent(accent,
                    Math.round(255f * (Theme.isCurrentThemeDark() ? .4f : .22f) * alpha));
        }
        // Colored profiles keep the existing peer-derived hue, with the
        // same luminous fill opacity in both light and dark appearance.
        final int color = buttonColor == 0
                ? Theme.getColor(Theme.key_featuredStickers_addButton, resourcesProvider) : buttonColor;
        Color.colorToHSV(color, profileV2ProgressHsv);
        profileV2ProgressHsv[1] = Math.min(1f, profileV2ProgressHsv[1] * 1.15f);
        profileV2ProgressHsv[2] = 1f;
        return Color.HSVToColor(Math.round(102f * alpha), profileV2ProgressHsv);
    }

    private boolean hasVisibleProfileV2Pill() {
        return currentHeight > 0f && getAlpha() > 0f && !rect.isEmpty()
                && isAttachedToWindow() && isShown() && getWindowVisibility() == VISIBLE;
    }

    /** A decorative overlay must not steal a tap on the visible capsule. */
    public boolean hitVisibleProfileV2Pill(float screenX, float screenY) {
        if (!profileV2 || !isEnabled() || !isClickable() || !hasVisibleProfileV2Pill()) return false;
        final Rect screen = profileV2PillBoundsOnScreen();
        return screenX >= screen.left && screenX < screen.right
                && screenY >= screen.top && screenY < screen.bottom;
    }

    /**
     * The two pills are full-width sibling Views but only their actual
     * capsules are interactive. Map the drawn local rectangle into the same
     * screen space as Android's clipped accessibility bounds.
     */
    private Rect profileV2PillBoundsOnScreen() {
        final Matrix transform = new Matrix();
        // Accumulate the linear transforms from the View and its ancestors.
        // getLocationOnScreen supplies the actual translated local origin,
        // including parent scrolling and the current window's screen offset.
        View view = this;
        while (view != null) {
            transform.postConcat(view.getMatrix());
            final ViewParent parent = view.getParent();
            view = parent instanceof View ? (View) parent : null;
        }
        final float[] origin = {0f, 0f};
        transform.mapPoints(origin);
        final RectF bounds = new RectF(rect);
        transform.mapRect(bounds);
        final int[] location = new int[2];
        getLocationOnScreen(location);
        bounds.offset(location[0] - origin[0], location[1] - origin[1]);
        final Rect screen = new Rect();
        bounds.roundOut(screen);
        return screen;
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (!profileV2) return;

        final Rect screen = new Rect();
        info.getBoundsInScreen(screen);
        final boolean visible = hasVisibleProfileV2Pill() && info.isVisibleToUser()
                && screen.intersect(profileV2PillBoundsOnScreen());
        if (visible) {
            final Rect local = new Rect();
            rect.roundOut(local);
            info.setBoundsInParent(local);
            info.setBoundsInScreen(screen);
            if (Build.VERSION.SDK_INT >= 34) {
                final int[] screenOrigin = new int[2], windowOrigin = new int[2];
                getLocationOnScreen(screenOrigin);
                getLocationInWindow(windowOrigin);
                final Rect window = new Rect(screen);
                window.offset(windowOrigin[0] - screenOrigin[0], windowOrigin[1] - screenOrigin[1]);
                info.setBoundsInWindow(window);
            }
        } else {
            // A balance that consumes the narrow band's full width can leave
            // no music capsule at all. Don't expose a ghost click target.
            screen.setEmpty();
            info.setBoundsInParent(screen);
            info.setBoundsInScreen(screen);
            if (Build.VERSION.SDK_INT >= 34) info.setBoundsInWindow(screen);
            info.setVisibleToUser(false);
            info.setClickable(false);
            info.setLongClickable(false);
            info.setFocusable(false);
            info.removeAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
            info.removeAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_LONG_CLICK);
            info.removeAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_FOCUS);
            info.removeAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_ACCESSIBILITY_FOCUS);
        }
    }

    @Override
    protected boolean dispatchHoverEvent(MotionEvent event) {
        if (!profileV2) return super.dispatchHoverEvent(event);
        final int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_HOVER_EXIT) {
            if (!profileV2PillHovered) return false;
            profileV2PillHovered = false;
            return super.dispatchHoverEvent(event);
        }
        if (action != MotionEvent.ACTION_HOVER_ENTER && action != MotionEvent.ACTION_HOVER_MOVE) {
            return super.dispatchHoverEvent(event);
        }
        if (hasVisibleProfileV2Pill() && rect.contains(event.getX(), event.getY())) {
            profileV2PillHovered = true;
            return super.dispatchHoverEvent(event);
        }
        if (profileV2PillHovered) {
            profileV2PillHovered = false;
            // Native View hover hit-testing uses the full-width host. End
            // its already-entered hover exactly when leaving the capsule,
            // even while the pointer stays inside that host.
            final MotionEvent exit = MotionEvent.obtain(event);
            exit.setAction(MotionEvent.ACTION_HOVER_EXIT);
            super.dispatchHoverEvent(exit);
            exit.recycle();
        }
        return false;
    }

    @Override
    protected void onDetachedFromWindow() {
        profileV2PillHovered = false;
        if (profileV2) retireProfileV2PillGesture();
        if (profileV2) rect.setEmpty();
        super.onDetachedFromWindow();
    }

    @Override
    public boolean performAccessibilityAction(int action, Bundle arguments) {
        if (profileV2 && (action == AccessibilityNodeInfo.ACTION_CLICK
                || action == AccessibilityNodeInfo.ACTION_LONG_CLICK
                || action == AccessibilityNodeInfo.ACTION_FOCUS
                || action == AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)) {
            if (!hasVisibleProfileV2Pill()) return false;
            if (!isEnabled() && (action == AccessibilityNodeInfo.ACTION_CLICK
                    || action == AccessibilityNodeInfo.ACTION_LONG_CLICK)) return false;
            final AccessibilityNodeInfo info = createAccessibilityNodeInfo();
            final boolean visible = info.isVisibleToUser();
            info.recycle();
            if (!visible) return false;
        }
        return super.performAccessibilityAction(action, arguments);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (this.author == null || this.title == null) return;

        final float alpha = Utilities.clamp01((currentHeight) / dp(21));
        final float scale = bounce.getScale(0.02f);
        if (alpha <= 0) {
            if (profileV2) rect.setEmpty();
            if (glass != null) {
                glass.setAlpha(0);
            }
            return;
        }

        final int padding = dp(profileV2 ? 16 : 12);
        final int maxWidth = Math.max(0, getWidth() - padding * 2);

        float containerWidth;
        float left;
        if (hasVisibleCompanion()) {
            ProfileMusicView leading = leadingView != null ? leadingView : this;
            ProfileMusicView trailing = trailingView != null ? trailingView : this;
            // Reserve the balance first so long song titles cannot push it offscreen.
            float trailingWidth = trailing.getPillWidth(profileV2 ? Math.max(0, maxWidth - dp(8)) : maxWidth / 2f);
            float leadingWidth = leading.getPillWidth(Math.max(0, maxWidth - trailingWidth - dp(profileV2 ? 8 : 6)));
            left = (getWidth() - leadingWidth - dp(profileV2 ? 8 : 6) - trailingWidth) / 2f;
            containerWidth = leadingView != null ? trailingWidth : leadingWidth;
            if (leadingView != null) left += leadingWidth + dp(profileV2 ? 8 : 6);
        } else {
            containerWidth = getPillWidth(maxWidth);
            left = (getWidth() - containerWidth) / 2f;
        }

        final float pillHeight = dp(profileV2 ? 24 : 17);
        final float pillTop = dp(profileV2 ? 6.5f : 10);
        rect.set(left, pillTop, left + containerWidth, pillTop + pillHeight * alpha);
        canvas.save();
        canvas.scale(scale, scale, rect.centerX(), getHeight() / 2f);

        if (glass != null) {
            final float radius = rect.height() / 2f;
            if (glassRadius != radius) {
                glassRadius = radius;
                glass.setRadius(radius);
            }
            glass.setBounds((int) rect.left, (int) rect.top, (int) Math.ceil(rect.right), (int) Math.ceil(rect.bottom));
            glass.setAlpha((int) (0xFF * alpha));
            glass.draw(canvas);
        } else {
            final float bgAlpha = hasColorById ? 0.1f : 1f;
            backgroundPaint.setShadowLayer(0, 0, 0, 0);
            int wasAlpha = backgroundPaint.getAlpha();
            backgroundPaint.setAlpha((int) (wasAlpha * alpha * bgAlpha));
            canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, backgroundPaint);
            backgroundPaint.setAlpha(wasAlpha);
            if (hasColorById && buttonColor != 0) {
                if (radialGradient == null || radialGradientWidth != rect.width()) {
                    radialGradientWidth = rect.width();
                    radialGradient = new RadialGradient(
                        rect.width() / 2f, pillHeight / 2f, Math.max(1f, rect.width() * 0.65f),
                        Theme.multAlpha(buttonColor, 0.8f), buttonColor,
                        Shader.TileMode.CLAMP
                    );
                    shaderPaint.setShader(radialGradient);
                }
                matrix.setTranslate(rect.left, rect.top);
                radialGradient.setLocalMatrix(matrix);
                shaderPaint.setAlpha((int) (0xFF * alpha));
                canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, shaderPaint);
            }
        }

        clipPath.rewind();
        clipPath.addRoundRect(rect, rect.height() / 2f, rect.height() / 2f, Path.Direction.CW);

        if (profileV2) {
            final float fraction = getProfilePlaybackProgress();
            if (fraction > 0f) {
                progressPaint.setColor(getProfileV2ProgressFill(alpha));
                canvas.save();
                canvas.clipPath(clipPath);
                canvas.drawRect(rect.left, rect.top, rect.left + rect.width() * fraction, rect.bottom, progressPaint);
                canvas.restore();
            }
            if (scrubFraction < 0f && profileV2MusicPlaying && fraction < 1f && isAttachedToWindow()) {
                postInvalidateDelayed(16);
            }
        }

        canvas.save();
        canvas.clipPath(clipPath);
        final float contentInset = profileV2 ? getProfileV2ContentInset() : dp(8);
        canvas.translate(rect.left + contentInset, 0);
        if (profileV2) {
            final float availableContentWidth = Math.max(0f, rect.width() - contentInset * 2f);
            final float contentScale = Utilities.clamp01(getProfileV2ContentScale(availableContentWidth));
            if (contentScale < .999f) {
                final float naturalContentWidth = availableContentWidth / Math.max(.001f, contentScale);
                canvas.translate(availableContentWidth * .5f, getHeight() * .5f);
                canvas.scale(contentScale, contentScale);
                canvas.translate(-naturalContentWidth * .5f, -getHeight() * .5f);
            }
        }
        drawContent(canvas, alpha);

        canvas.restore();

        canvas.restore();
    }
}
