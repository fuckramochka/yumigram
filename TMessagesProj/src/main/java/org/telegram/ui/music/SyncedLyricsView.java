package org.telegram.ui.music;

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
import android.util.DisplayMetrics;
import android.view.*;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.LinearSmoothScroller;
import androidx.recyclerview.widget.RecyclerView;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import java.util.ArrayList;
import java.util.Locale;
import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.ui.music.MusicUI.*;

/**
 * Pixel-perfect Apple Music synced lyrics view:
 * - True transparent top/bottom DST_IN alpha fade mask over living ambient background
 * - Dynamic 48% bottom padding so final lines reach the upper reading sweet spot
 * - Display typography (27sp, -0.03 tracking), smooth scale/alpha/blur transitions
 * - Enhanced LRC word-by-word karaoke fill
 * - Animated 3-dot instrumental breather during intro / long breaks
 * - Frosted floating timing sync pill (-0.5s / 0.0s / +0.5s) + long-press copy
 */
final class SyncedLyricsView extends FrameLayout {
    private final AlphaFadeLayout fadeHost;
    private final RecyclerView recycler;
    private final LinearLayoutManager layout;
    private final BreatherDotsView breather;
    private final LinearLayout offsetBar;
    private final TextView offsetValue;
    private final int ink;
    private final int dimmedWordColor;
    private final boolean animate;
    private final boolean dark;
    private final RenderEffect inactiveBlur;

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
        this.dark = dark;
        this.animate = animate;
        this.dimmedWordColor = ColorUtils.setAlphaComponent(ink, 112);
        this.inactiveBlur = (animate && Build.VERSION.SDK_INT >= 31)
                ? RenderEffect.createBlurEffect(dp(1.8f), dp(1.8f), Shader.TileMode.CLAMP)
                : null;

        fadeHost = new AlphaFadeLayout(c, 34, 62);
        recycler = new RecyclerView(c);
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
                text.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
                return new RecyclerView.ViewHolder(text) {};
            }

            @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int i) {
                TextView text = (TextView) holder.itemView;
                LrcParser.Line line = lines.get(i);
                boolean timed = line.ms >= 0;
                boolean isActive = i == active || !timed;
                applyWordHighlight(text, line, i);
                applyRowStyle(text, isActive, timed, false);
                text.setOnClickListener(null);
                if (timed) {
                    action(text, () -> {
                        if (song == null || holder.getAdapterPosition() != i) return;
                        long targetMs = Math.max(0, line.ms - offsetMs);
                        if (!MediaController.getInstance().seekToProgressMs(song, targetMs)) return;
                        setManualMode(false);
                        resume = 1;
                        update(targetMs);
                    });
                }
                text.setOnLongClickListener(v -> {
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
                applyRowStyle(text, i == active || line.ms < 0, line.ms >= 0, false);
            }
        });

        recycler.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrollStateChanged(@NonNull RecyclerView view, int state) {
                if (state == RecyclerView.SCROLL_STATE_DRAGGING) {
                    resume = Long.MAX_VALUE;
                    setManualMode(true);
                } else if (state == RecyclerView.SCROLL_STATE_IDLE && resume == Long.MAX_VALUE) {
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

        // Sleek frosted floating timing offset pill
        offsetBar = row(c);
        offsetBar.setBackground(glassPill(
                dark ? 0x440d0b14 : 0x88ffffff,
                ColorUtils.setAlphaComponent(ink, dark ? 34 : 26), 18));
        offsetBar.setPadding(dp(6), dp(2), dp(6), dp(2));
        offsetBar.setAlpha(0.78f);

        TextView minus = label(c, "−0.5s", 11.5f, ink);
        minus.setPadding(dp(10), dp(6), dp(10), dp(6));
        action(minus, () -> shiftOffset(-500));

        offsetValue = tabularLabel(c, "0.0s", 11.5f, ColorUtils.setAlphaComponent(ink, 195));
        offsetValue.setPadding(dp(6), dp(6), dp(6), dp(6));
        action(offsetValue, () -> setOffset(0));

        TextView plus = label(c, "+0.5s", 11.5f, ink);
        plus.setPadding(dp(10), dp(6), dp(10), dp(6));
        action(plus, () -> shiftOffset(500));

        offsetBar.addView(minus);
        offsetBar.addView(offsetValue);
        offsetBar.addView(plus);
        offsetBar.setVisibility(GONE);
        LayoutParams barParams = new LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        barParams.bottomMargin = dp(6);
        addView(offsetBar, barParams);
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (h > 0) {
            recycler.setPadding(0, dp(28), 0, Math.max(dp(140), (int) (h * 0.48f)));
        }
    }

    void bindLibrary(MusicLibraryController library) {
        this.library = library;
    }

    private void shiftOffset(long delta) {
        setOffset(Math.max(-10000, Math.min(10000, offsetMs + delta)));
    }

    private void setOffset(long value) {
        offsetMs = value;
        updateOffsetLabel();
        offsetBar.setAlpha(1f);
        offsetBar.animate().alpha(0.78f).setStartDelay(1200).setDuration(300).start();
        if (library != null && song != null && song.getDocument() != null) {
            library.setLyricsOffset(MusicLibraryController.key(song), value);
        }
        long pos = MediaController.getInstance().getCurrentPosition();
        if (pos >= 0) update(pos);
    }

    private void updateOffsetLabel() {
        offsetValue.setText(String.format(Locale.ROOT, "%+.1fs", offsetMs / 1000f));
    }

    private void setManualMode(boolean manual) {
        if (manualMode == manual) return;
        manualMode = manual;
        updateVisibleRows(true);
    }

    private void applyRowStyle(TextView text, boolean isActive, boolean timed, boolean withAnim) {
        float targetAlpha = isActive ? 1f : (manualMode ? 0.74f : 0.34f);
        float targetScale = (isActive || !timed) ? 1f : 0.94f;
        if (withAnim && animate) {
            text.animate().alpha(targetAlpha).scaleX(targetScale).scaleY(targetScale).setDuration(320).start();
        } else {
            text.animate().cancel();
            text.setAlpha(targetAlpha);
            text.setScaleX(targetScale);
            text.setScaleY(targetScale);
        }
        if (Build.VERSION.SDK_INT >= 31) {
            text.setRenderEffect((!isActive && timed && !manualMode) ? inactiveBlur : null);
        }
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
                applyRowStyle((TextView) vh.itemView, i == active || line.ms < 0, line.ms >= 0, withAnim);
            }
        }
    }

    void display(MessageObject song, ArrayList<LrcParser.Line> timed, String plain, boolean instrumental) {
        recycler.stopScroll();
        this.song = song;
        lines = new ArrayList<>(timed);
        boolean hasTimed = !lines.isEmpty() && lines.get(0).ms >= 0;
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
        updateOffsetLabel();
        offsetBar.setVisibility(hasTimed ? VISIBLE : GONE);
        breather.setVisibility(GONE);
        resume = 0;
        manualMode = false;
        active = -1;
        lastWordEnd = -1;
        recycler.getAdapter().notifyDataSetChanged();
        layout.scrollToPositionWithOffset(0, 0);
    }

    void update(long ms) {
        if (lines.isEmpty() || lines.get(0).ms < 0 || recycler.isComputingLayout()) return;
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
            active = index;
            lastWordEnd = -1;
            if (previous >= 0 && previous < lines.size()) {
                RecyclerView.ViewHolder prevVh = recycler.findViewHolderForAdapterPosition(previous);
                if (prevVh != null) {
                    TextView tv = (TextView) prevVh.itemView;
                    tv.setText(lines.get(previous).text);
                    applyRowStyle(tv, false, true, true);
                }
            }
            if (active >= 0 && active < lines.size()) {
                RecyclerView.ViewHolder nextVh = recycler.findViewHolderForAdapterPosition(active);
                if (nextVh != null) {
                    applyRowStyle((TextView) nextVh.itemView, true, true, true);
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
        if (!changed && resume == 0) return;
        resume = 0;

        int pos = Math.max(0, index);
        if (animate && recycler.getHeight() > 0) {
            int targetOffset = (int) (recycler.getHeight() * 0.24f);
            LinearSmoothScroller scroller = new LinearSmoothScroller(getContext()) {
                @Override protected float calculateSpeedPerPixel(DisplayMetrics dm) {
                    return 100f / dm.densityDpi;
                }
                @Override public int calculateDtToFit(int viewStart, int viewEnd, int boxStart, int boxEnd, int snapPreference) {
                    return (boxStart + targetOffset) - viewStart;
                }
            };
            scroller.setTargetPosition(pos);
            layout.startSmoothScroll(scroller);
        } else {
            layout.scrollToPositionWithOffset(pos, (int) (recycler.getHeight() * 0.24f));
        }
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
            for (int i = 0; i < 3; i++) {
                float wave = animate ? (float) (0.5 + 0.5 * Math.sin(t - i * 0.85)) : 0.7f;
                float r = baseR * (0.76f + 0.34f * wave);
                paint.setColor(ColorUtils.setAlphaComponent(color, (int) (75 + 165 * wave)));
                canvas.drawCircle(baseR + dp(2) + i * spacing, cy, r, paint);
            }
            if (animate && isAttachedToWindow() && getVisibility() == VISIBLE) {
                postInvalidateOnAnimation();
            }
        }
    }
}
