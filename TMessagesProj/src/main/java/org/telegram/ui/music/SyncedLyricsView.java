package org.telegram.ui.music;

import android.content.Context;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.*;
import android.widget.TextView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import java.util.ArrayList;
import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.ui.music.MusicUI.*;

final class SyncedLyricsView extends RecyclerView {
    private final LinearLayoutManager layout;
    private final boolean animate;
    private ArrayList<LrcParser.Line> lines = new ArrayList<>();
    private int active = -1;
    private long resume;
    private MessageObject song;

    SyncedLyricsView(Context c, int ink, boolean animate) {
        super(c);
        this.animate = animate;
        setLayoutManager(layout = new LinearLayoutManager(c));
        setClipToPadding(false);
        if (!animate) setItemAnimator(null);
        setAdapter(new Adapter<ViewHolder>() {
            @Override public int getItemCount() { return lines.size(); }
            @Override public ViewHolder onCreateViewHolder(ViewGroup parent, int type) {
                TextView text = label(c, "", 25, ink);
                text.setTypeface(Typeface.DEFAULT_BOLD);
                text.setPadding(dp(4), dp(12), dp(4), dp(12));
                text.setLayoutParams(new LayoutParams(-1, -2));
                return new ViewHolder(text) {};
            }
            @Override public void onBindViewHolder(ViewHolder holder, int i) {
                TextView text = (TextView)holder.itemView;
                LrcParser.Line line = lines.get(i);
                text.setText(line.text);
                text.setAlpha(i == active || line.ms < 0 ? 1f : .48f);
                text.setOnClickListener(null);
                if (line.ms >= 0) action(text, () -> {
                    MediaController.getInstance().seekToProgressMs(song, line.ms);
                    resume = 1;
                    update(line.ms);
                });
            }
        });
        addOnScrollListener(new OnScrollListener() {
            @Override public void onScrollStateChanged(RecyclerView view, int state) {
                if (state == SCROLL_STATE_DRAGGING) resume = Long.MAX_VALUE;
                else if (state == SCROLL_STATE_IDLE && resume == Long.MAX_VALUE) resume = SystemClock.elapsedRealtime() + 3500;
            }
        });
    }

    void display(MessageObject song, ArrayList<LrcParser.Line> timed, String plain, boolean instrumental) {
        this.song = song;
        lines = timed;
        if (lines.isEmpty()) {
            if (TextUtils.isEmpty(plain)) plain = instrumental ? tr("Инструментальная композиция", "Instrumental")
                    : tr("Текст пока недоступен", "Lyrics unavailable");
            for (String line : plain.split("\\n")) lines.add(new LrcParser.Line(-1, line));
        }
        resume = 0;
        active = -1;
        getAdapter().notifyDataSetChanged();
        layout.scrollToPositionWithOffset(0, 0);
    }

    void update(long ms) {
        if (lines.isEmpty() || lines.get(0).ms < 0 || isComputingLayout()) return;
        int index = LrcParser.active(lines, ms);
        boolean changed = index != active;
        if (changed) {
            if (active >= 0) getAdapter().notifyItemChanged(active);
            active = index;
            if (active >= 0) getAdapter().notifyItemChanged(active);
        }
        if (resume > SystemClock.elapsedRealtime() || (!changed && resume == 0)) return;
        resume = 0;
        int pos = Math.max(0, index);
        View target = layout.findViewByPosition(pos);
        if (animate && target != null) smoothScrollBy(0, target.getTop() - getHeight()/3);
        else layout.scrollToPositionWithOffset(pos, getHeight()/3);
    }
}
