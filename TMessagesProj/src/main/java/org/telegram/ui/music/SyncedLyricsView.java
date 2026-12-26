package org.telegram.ui.music;

import android.animation.ValueAnimator;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.*;
import android.os.Build;
import android.os.SystemClock;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.view.*;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.yumigram.style.UiStyleManager;
import java.util.ArrayList;
import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.ui.music.MusicUI.*;

/**
 * Pixel-perfect Apple Music synced lyrics view:
 * - True transparent top/bottom DST_IN alpha fade mask over living ambient background
 * - Dynamic 48% bottom padding so final lines reach the upper reading sweet spot
 * - Display typography (27sp, -0.03 tracking), smooth scale/alpha/blur transitions
 * - Enhanced LRC word-by-word karaoke fill
 * - Animated 3-dot instrumental breather during intro / long breaks
 * - Per-song timing calibration in the player menu + long-press copy
 */
final class SyncedLyricsView extends FrameLayout {
    private final AlphaFadeLayout fadeHost;
    private final RecyclerView recycler;
    private final LinearLayoutManager layout;
    private final BreatherDotsView breather;
    private final int ink;
    private final int dimmedWordColor;
    private final boolean animate;
    private final RenderEffect[] blurLevels;
    private final LyricsSpring scrollSpring = new LyricsSpring(14, .45, 2);
    private final Runnable motionFrame = this::runMotionFrame;
    private boolean framePosted;
    private long frameTime;
    private int scrollTarget = RecyclerView.NO_POSITION;
    private double scrollRemainder;
    private boolean followPending;
    private boolean pointerDown;
    private boolean motionWasEnabled;

    private ArrayList<LrcParser.Line> lines = new ArrayList<>();
    private int active = -1;
    private int lastWordEnd = -1;
    private long resume;
    private boolean manualMode;
    private long offsetMs;
    private MessageObject song;
    private MusicLibraryController library;

    SyncedLyricsView(Context c, int ink, boolean dark, boolean animate) {
        super(c);
        this.ink = ink;
        this.animate = animate;
        this.dimmedWordColor = ColorUtils.setAlphaComponent(ink, 112);
        // Four cached blur levels; no effect/animator allocations in a motion frame.
        blurLevels = animate && Build.VERSION.SDK_INT >= 31 ? new RenderEffect[4] : null;
        if (blurLevels != null) {
            for (int i = 1; i < blurLevels.length; i++) {
                float radius = Math.max(.25f, org.telegram.messenger.AndroidUtilities.dpf2(1.8f * i / (blurLevels.length - 1)));
                blurLevels[i] = RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP);
            }
        }

        fadeHost = new AlphaFadeLayout(c, 34, 62);
        recycler = new RecyclerView(c) {
            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    pointerDown = true;
                    stopFollowing();
                }
                // Dispatch (rather than an intercept listener) still sees UP
                // or CANCEL if a child has disallowed parent interception.
                boolean handled = false;
                try {
                    handled = super.dispatchTouchEvent(event);
                    return handled;
                } finally {
                    if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                            || action == MotionEvent.ACTION_DOWN && !handled) {
                        pointerDown = false;
                        if (!manualMode) {
                            followPending = true;
                            // A tap-to-seek can happen while playback is paused.
                            // Resume ownership immediately rather than waiting
                            // for a future playback-progress callback.
                            if (active >= 0 && onScreen() && !isComputingLayout()
                                    && getScrollState() == RecyclerView.SCROLL_STATE_IDLE) {
                                followLine(active);
                            }
                        }
                    }
                }
            }
        };
        recycler.setLayoutManager(layout = new LinearLayoutManager(c));
        recycler.setClipToPadding(false);
        recycler.setOverScrollMode(View.OVER_SCROLL_NEVER);
        recycler.setPadding(0, dp(28), 0, dp(160));
        recycler.setItemAnimator(null);

        recycler.setAdapter(new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            @Override public int getItemCount() { return lines.size(); }

            @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
                TextView text = label(c, "", 27, ink);
                text.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
                if (Build.VERSION.SDK_INT >= 21) {
                    text.setLetterSpacing(-0.03f);
                }
                text.setLineSpacing(dp(2), 1.09f);
                text.setPadding(dp(2), dp(14), dp(4), dp(14));
                text.setPivotX(0f);
                text.setPivotY(0f);
                text.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
                return new LyricHolder(text);
            }

            @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int i) {
                TextView text = (TextView) holder.itemView;
                LrcParser.Line line = lines.get(i);
                final MessageObject boundSong = song;
                boolean timed = line.ms >= 0;
                boolean isActive = i == active || !timed;
                applyWordHighlight(text, line, i);
                applyRowStyle((LyricHolder) holder, isActive, timed, false);
                text.setOnClickListener(null);
                if (timed) {
                    action(text, () -> {
                        if (boundSong == null || song != boundSong || holder.getAdapterPosition() != i
                                || i >= lines.size() || lines.get(i) != line) return;
                        long targetMs = Math.max(0, line.ms - offsetMs);
                        if (!MediaController.getInstance().seekToProgressMs(boundSong, targetMs)) return;
                        setManualMode(false);
                        resume = 1;
                        update(targetMs);
                    });
                }
                text.setOnLongClickListener(v -> {
                    if (song != boundSong || holder.getAdapterPosition() != i
                            || i >= lines.size() || lines.get(i) != line) return false;
                    ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null && !TextUtils.isEmpty(line.text)) {
                        cm.setPrimaryClip(ClipData.newPlainText("Lyrics", line.text));
                        v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                        Toast.makeText(c, tr("Рядок скопійовано", "Строка скопирована", "Line copied"), Toast.LENGTH_SHORT).show();
                        return true;
                    }
                    return false;
                });
            }

            @Override public void onViewAttachedToWindow(@NonNull RecyclerView.ViewHolder holder) {
                int i = holder.getAdapterPosition();
                if (i == RecyclerView.NO_POSITION || i >= lines.size()) return;
                LrcParser.Line line = lines.get(i);
                TextView text = (TextView) holder.itemView;
                applyWordHighlight(text, line, i);
                applyRowStyle((LyricHolder) holder, i == active || line.ms < 0, line.ms >= 0, false);
            }
        });

        recycler.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrollStateChanged(@NonNull RecyclerView view, int state) {
                if (state == RecyclerView.SCROLL_STATE_DRAGGING) {
                    stopFollowing();
                    resume = Long.MAX_VALUE;
                    setManualMode(true);
                } else if (state == RecyclerView.SCROLL_STATE_IDLE && resume == Long.MAX_VALUE) {
                    pointerDown = false;
                    resume = SystemClock.elapsedRealtime() + 4000;
                }
            }
        });

        fadeHost.addView(recycler, new LayoutParams(-1, -1));
        addView(fadeHost, new LayoutParams(-1, -1));

        // Subtle 3-dot animated instrumental breather (shown during intro before first timed line)
        breather = new BreatherDotsView(c, ink, animate);
        breather.setVisibility(GONE);
        LayoutParams bLp = new LayoutParams(dp(56), dp(20), Gravity.TOP | Gravity.START);
        bLp.topMargin = dp(6);
        bLp.leftMargin = dp(4);
        addView(breather, bLp);
        motionWasEnabled = motionEnabled();
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (h > 0) {
            recycler.setPadding(0, dp(28), 0, Math.max(dp(140), (int) (h * 0.48f)));
            stopFollowing();
            if (!manualMode && active >= 0) followPending = true;
        }
    }

    void bindLibrary(MusicLibraryController library) {
        this.library = library;
    }

    boolean hasTimedLyricsFor(MessageObject current) {
        return current != null && current == song && current.getDocument() != null
                && !lines.isEmpty() && lines.get(0).ms >= 0;
    }

    long getLyricsOffsetMs() {
        return offsetMs;
    }

    void shiftLyricsOffset(long delta) {
        setOffset(Math.max(-10000, Math.min(10000, offsetMs + Math.max(-10000, Math.min(10000, delta)))));
    }

    void resetLyricsOffset() {
        setOffset(0);
    }

    private void setOffset(long value) {
        if (!hasTimedLyricsFor(song)) return;
        offsetMs = value;
        if (library != null) {
            library.setLyricsOffset(MusicLibraryController.key(song), value);
        }
        long pos = MediaController.getInstance().getCurrentPosition();
        if (pos >= 0) update(pos);
    }

    private boolean motionEnabled() {
        return animate && SharedConfig.animationsEnabled() && !UiStyleManager.isReducedMotionEnabled()
                && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled());
    }

    private boolean onScreen() {
        return isAttachedToWindow() && isShown() && getWindowVisibility() == VISIBLE;
    }

    private void setManualMode(boolean manual) {
        if (manualMode == manual) return;
        manualMode = manual;
        updateVisibleRows(true);
    }

    private static final class LyricHolder extends RecyclerView.ViewHolder {
        final LyricsSpring alpha = new LyricsSpring(18, .001, .01);
        final LyricsSpring scale = new LyricsSpring(18, .0005, .005);
        final LyricsSpring blur = new LyricsSpring(18, .003, .03);
        int blurIndex = -1;

        LyricHolder(TextView text) {
            super(text);
            alpha.reset(1);
            scale.reset(1);
        }

        boolean moving() {
            return alpha.moving() || scale.moving() || blur.moving();
        }

        void advance(double seconds) {
            alpha.advance(seconds);
            scale.advance(seconds);
            blur.advance(seconds);
        }
    }

    private void applyRowStyle(LyricHolder holder, boolean isActive, boolean timed, boolean withAnim) {
        float targetAlpha = isActive ? 1f : (manualMode ? 0.74f : 0.34f);
        float targetScale = (isActive || !timed) ? 1f : 0.94f;
        boolean enabled = motionEnabled();
        double targetBlur = enabled && !isActive && timed && !manualMode ? 1 : 0;
        if (withAnim && enabled && onScreen()) {
            holder.alpha.retarget(targetAlpha);
            holder.scale.retarget(targetScale);
            holder.blur.retarget(targetBlur);
            if (holder.moving()) requestMotionFrame();
        } else {
            holder.alpha.reset(targetAlpha);
            holder.scale.reset(targetScale);
            holder.blur.reset(targetBlur);
        }
        applyMotion(holder);
    }

    private void applyMotion(LyricHolder holder) {
        View view = holder.itemView;
        float alpha = (float) Math.max(0, Math.min(1, holder.alpha.value()));
        float scale = (float) Math.max(.92, Math.min(1.02, holder.scale.value()));
        if (view.getAlpha() != alpha) view.setAlpha(alpha);
        if (view.getScaleX() != scale) view.setScaleX(scale);
        if (view.getScaleY() != scale) view.setScaleY(scale);
        if (blurLevels != null && Build.VERSION.SDK_INT >= 31) {
            int index = (int) Math.round(Math.max(0, Math.min(1, holder.blur.value())) * (blurLevels.length - 1));
            if (index != holder.blurIndex) {
                holder.blurIndex = index;
                view.setRenderEffect(blurLevels[index]);
            }
        }
    }

    private void requestMotionFrame() {
        if (!framePosted && onScreen()) {
            framePosted = true;
            if (frameTime == 0) frameTime = SystemClock.uptimeMillis();
            postOnAnimation(motionFrame);
        }
    }

    private void stopFollowing() {
        scrollTarget = RecyclerView.NO_POSITION;
        scrollSpring.reset(0);
        scrollRemainder = 0;
    }

    private void stopMotion() {
        removeCallbacks(motionFrame);
        framePosted = false;
        frameTime = 0;
        stopFollowing();
    }

    private void runMotionFrame() {
        framePosted = false;
        if (!onScreen() || !motionEnabled()) {
            int target = scrollTarget;
            stopMotion();
            updateVisibleRows(false);
            if (onScreen() && !manualMode && !pointerDown && target != RecyclerView.NO_POSITION) {
                layout.scrollToPositionWithOffset(target, readingOffset());
            }
            return;
        }
        long now = SystemClock.uptimeMillis();
        double seconds = (now - frameTime) / 1000.0;
        frameTime = now;
        boolean pending = false;
        for (int i = 0; i < recycler.getChildCount(); i++) {
            RecyclerView.ViewHolder raw = recycler.getChildViewHolder(recycler.getChildAt(i));
            if (!(raw instanceof LyricHolder)) continue;
            LyricHolder holder = (LyricHolder) raw;
            if (!holder.moving()) continue;
            holder.advance(seconds);
            applyMotion(holder);
            pending |= holder.moving();
        }
        if (scrollTarget != RecyclerView.NO_POSITION) {
            pending |= advanceFollow(seconds);
        }
        if (pending) requestMotionFrame();
        else frameTime = 0;
    }

    private int readingOffset() {
        return (int) (recycler.getHeight() * .24f);
    }

    private int readingError(View view) {
        return layout.getDecoratedTop(view) - (recycler.getPaddingTop() + readingOffset());
    }

    private boolean advanceFollow(double seconds) {
        if (manualMode || pointerDown || recycler.getScrollState() != RecyclerView.SCROLL_STATE_IDLE) {
            stopFollowing();
            if (!manualMode) followPending = true;
            return false;
        }
        View view = layout.findViewByPosition(scrollTarget);
        if (view == null) {
            // A distant seek/large wrapping row may not be laid out. Do not
            // animate a guessed distance or repeatedly request the same layout.
            layout.scrollToPositionWithOffset(scrollTarget, readingOffset());
            stopFollowing();
            return false;
        }
        if (recycler.isComputingLayout()) return true;
        int error = readingError(view);
        scrollSpring.rebase(-error + scrollRemainder);
        scrollSpring.retarget(0);
        scrollSpring.advance(seconds);
        int dy = (int) Math.round(scrollSpring.value() + error);
        if (!scrollSpring.moving()) dy = error;
        if (dy != 0) {
            recycler.scrollBy(0, dy);
            View updated = layout.findViewByPosition(scrollTarget);
            if (updated == null) {
                // Native layout can recycle an exceptionally tall row during a
                // seek/reversal. Re-anchor once rather than losing follow.
                layout.scrollToPositionWithOffset(scrollTarget, readingOffset());
                stopFollowing();
                return false;
            }
            if (error == readingError(updated)) {
                // Top/bottom clamping: finish at the nearest reachable anchor.
                stopFollowing();
                return false;
            }
            int consumed = error - readingError(updated);
            scrollRemainder = Math.max(-.5, Math.min(.5, scrollSpring.value() + error - consumed));
        } else {
            scrollRemainder = scrollSpring.value() + error;
        }
        if (!scrollSpring.moving()) {
            stopFollowing();
            return false;
        }
        return true;
    }

    private void followLine(int pos) {
        if (manualMode || pointerDown || recycler.getScrollState() != RecyclerView.SCROLL_STATE_IDLE
                || recycler.isComputingLayout()) {
            stopFollowing();
            if (!manualMode) followPending = true;
            return;
        }
        followPending = false;
        View target = layout.findViewByPosition(pos);
        if (!motionEnabled() || !onScreen() || recycler.getHeight() <= 0 || target == null) {
            stopFollowing();
            layout.scrollToPositionWithOffset(pos, readingOffset());
            return;
        }
        if (scrollTarget == RecyclerView.NO_POSITION) {
            scrollSpring.reset(-readingError(target));
            scrollSpring.retarget(0);
        } else if (scrollTarget != pos) {
            // Only the anchor has moved: preserve spring velocity and the
            // subpixel remainder so fast adjacent timings never restart.
            scrollSpring.rebase(-readingError(target) + scrollRemainder);
            scrollSpring.retarget(0);
        }
        scrollTarget = pos;
        if (scrollSpring.moving() || readingError(target) != 0) requestMotionFrame();
        else stopFollowing();
    }

    @Override protected void onVisibilityChanged(@NonNull View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (recycler == null) return;
        if (visibility != VISIBLE || !onScreen()) {
            cancelForVisibility();
        } else if (!manualMode) {
            followPending = true;
        }
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (recycler == null) return;
        if (visibility != VISIBLE) {
            cancelForVisibility();
        }
        if (!manualMode) followPending = true;
    }

    private void cancelForVisibility() {
        stopMotion();
        updateVisibleRows(false);
        pointerDown = false;
        if (manualMode && resume == Long.MAX_VALUE) {
            resume = SystemClock.elapsedRealtime() + 4000;
        }
        if (!manualMode) followPending = true;
    }

    @Override protected void onDetachedFromWindow() {
        cancelForVisibility();
        super.onDetachedFromWindow();
    }

    private void applyWordHighlight(TextView text, LrcParser.Line line, int row) {
        int dimFrom = LyricsRowHighlight.dimFrom(line, row, active, lastWordEnd);
        if (dimFrom < 0) {
            text.setText(line.text);
            return;
        }
        SpannableString span = new SpannableString(line.text);
        span.setSpan(new ForegroundColorSpan(dimmedWordColor), dimFrom, line.text.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setText(span);
    }

    private void updateVisibleRows(boolean withAnim) {
        int first = layout.findFirstVisibleItemPosition();
        int last = layout.findLastVisibleItemPosition();
        if (first < 0 || last < 0) return;
        for (int i = first; i <= last; i++) {
            if (i >= lines.size()) break;
            RecyclerView.ViewHolder vh = recycler.findViewHolderForAdapterPosition(i);
            if (vh != null) {
                LrcParser.Line line = lines.get(i);
                applyRowStyle((LyricHolder) vh, i == active || line.ms < 0, line.ms >= 0, withAnim);
            }
        }
    }

    void display(MessageObject song, ArrayList<LrcParser.Line> timed, String plain, boolean instrumental) {
        stopMotion();
        recycler.stopScroll();
        pointerDown = false;
        this.song = song;
        lines = new ArrayList<>(timed);
        if (lines.isEmpty()) {
            if (TextUtils.isEmpty(plain)) {
                plain = instrumental
                        ? tr("Інструментальна композиція", "Инструментальная композиция", "Instrumental")
                        : tr("Текст поки недоступний", "Текст пока недоступен", "Lyrics unavailable");
            }
            for (String line : plain.split("\\n")) {
                lines.add(new LrcParser.Line(-1, line));
            }
        }
        offsetMs = (library != null && song != null && song.getDocument() != null)
                ? library.lyricsOffset(MusicLibraryController.key(song)) : 0L;
        breather.setVisibility(GONE);
        resume = 0;
        manualMode = false;
        followPending = true;
        active = -1;
        lastWordEnd = -1;
        recycler.getAdapter().notifyDataSetChanged();
        layout.scrollToPositionWithOffset(0, 0);
    }

    void update(long ms) {
        if (lines.isEmpty() || lines.get(0).ms < 0 || recycler.isComputingLayout()) return;
        boolean enabled = motionEnabled();
        if (motionWasEnabled != enabled) {
            motionWasEnabled = enabled;
            stopMotion();
            updateVisibleRows(false);
            breather.invalidate();
            if (!manualMode) followPending = true;
        }
        long adjustedMs = Math.max(0, ms + offsetMs);
        int index = LrcParser.active(lines, adjustedMs);

        // Show subtle animated 3-dot breather during intro before first line
        boolean showIntroDots = index < 0 && lines.get(0).ms - adjustedMs > 1200;
        if (breather.getVisibility() != (showIntroDots ? VISIBLE : GONE)) {
            breather.setVisibility(showIntroDots ? VISIBLE : GONE);
        }

        boolean changed = index != active;
        if (changed) {
            int previous = active;
            if (Math.abs(index - previous) > 1) stopFollowing();
            active = index;
            lastWordEnd = -1;
            if (previous >= 0 && previous < lines.size()) {
                RecyclerView.ViewHolder prevVh = recycler.findViewHolderForAdapterPosition(previous);
                if (prevVh != null) {
                    TextView tv = (TextView) prevVh.itemView;
                    tv.setText(lines.get(previous).text);
                    applyRowStyle((LyricHolder) prevVh, false, true, true);
                }
            }
            if (active >= 0 && active < lines.size()) {
                RecyclerView.ViewHolder nextVh = recycler.findViewHolderForAdapterPosition(active);
                if (nextVh != null) {
                    applyRowStyle((LyricHolder) nextVh, true, true, true);
                }
            }
        }

        // Enhanced LRC word-by-word highlight
        if (active >= 0 && active < lines.size()) {
            LrcParser.Line cur = lines.get(active);
            int end = LrcParser.activeWordEndIndex(cur, adjustedMs);
            if (end != lastWordEnd) {
                lastWordEnd = end;
                RecyclerView.ViewHolder vh = recycler.findViewHolderForAdapterPosition(active);
                if (vh != null) applyWordHighlight((TextView) vh.itemView, cur, active);
            }
        }

        if (resume > SystemClock.elapsedRealtime()) return;
        if (manualMode) setManualMode(false);
        if (!changed && resume == 0 && !followPending) return;
        resume = 0;
        followLine(Math.max(0, index));
    }

    /** Apple Music-style 3 gently pulsing dots during instrumental intros. */
    private static final class BreatherDotsView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int color;
        private final boolean animate;

        BreatherDotsView(Context c, int color, boolean animate) {
            super(c);
            this.color = color;
            this.animate = animate;
        }

        @Override protected void onDraw(Canvas canvas) {
            float cy = getHeight() * 0.5f;
            float baseR = dp(4.5f);
            float spacing = dp(16);
            double t = SystemClock.uptimeMillis() * 0.0042;
            boolean motion = animate && SharedConfig.animationsEnabled() && !UiStyleManager.isReducedMotionEnabled()
                    && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled());
            for (int i = 0; i < 3; i++) {
                float wave = motion ? (float) (0.5 + 0.5 * Math.sin(t - i * 0.85)) : 0.7f;
                float r = baseR * (0.76f + 0.34f * wave);
                paint.setColor(ColorUtils.setAlphaComponent(color, (int) (75 + 165 * wave)));
                canvas.drawCircle(baseR + dp(2) + i * spacing, cy, r, paint);
            }
            if (motion && isAttachedToWindow() && isShown() && getWindowVisibility() == VISIBLE) {
                postInvalidateOnAnimation();
            }
        }
    }
}
