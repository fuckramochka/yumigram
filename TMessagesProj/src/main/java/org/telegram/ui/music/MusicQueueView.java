package org.telegram.ui.music;

import android.content.Context;
import android.view.*;
import android.widget.TextView;
import androidx.recyclerview.widget.*;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import java.util.ArrayList;
import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.ui.music.MusicUI.*;

final class MusicQueueView extends RecyclerView {
    private final MediaController media = MediaController.getInstance();
    private ArrayList<MessageObject> items = new ArrayList<>();
    private MessageObject current;

    MusicQueueView(Context c, int ink, boolean animate) {
        super(c);
        LinearLayoutManager layout = new LinearLayoutManager(c);
        setLayoutManager(layout);
        addOnScrollListener(new OnScrollListener() {
            @Override public void onScrolled(RecyclerView view, int dx, int dy) {
                if (dy > 0 && layout.findLastVisibleItemPosition() >= items.size() - 8)
                    media.loadMoreMusic();
            }
        });
        if (!animate) setItemAnimator(null);
        setAdapter(new Adapter<ViewHolder>() {
            @Override public int getItemCount() { return items.size(); }
            @Override public ViewHolder onCreateViewHolder(ViewGroup parent, int type) {
                TextView v = label(c, "", 16, ink);
                v.setMaxLines(2);
                v.setPadding(dp(12), 0, dp(12), 0);
                v.setLayoutParams(new LayoutParams(-1, dp(62)));
                return new ViewHolder(v) {};
            }
            @Override public void onBindViewHolder(ViewHolder holder, int i) {
                MessageObject song = items.get(i);
                TextView v = (TextView)holder.itemView;
                v.setBackground(song == current ? rounded(0x24ffffff, 14) : null);
                v.setText((song == current ? "♫   " : "≡   ") + song.getMusicTitle() + "\n      " + song.getMusicAuthor());
                action(v, () -> media.selectMusicTrack(song));
            }
        });
        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP | ItemTouchHelper.DOWN, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override public int getMovementFlags(RecyclerView recycler, ViewHolder holder) {
                int i = holder.getAdapterPosition();
                return i < 0 || items.get(i) == current ? 0 : super.getMovementFlags(recycler, holder);
            }
            @Override public boolean onMove(RecyclerView recycler, ViewHolder from, ViewHolder to) {
                int a = from.getAdapterPosition(), b = to.getAdapterPosition();
                if (a < 0 || b < 0 || current != media.getPlayingMessageObject()) return false;
                items.add(b, items.remove(a));
                media.playMusicQueue(items, current, true);
                getAdapter().notifyItemMoved(a, b);
                return true;
            }
            @Override public void onSwiped(ViewHolder holder, int direction) {
                int i = holder.getAdapterPosition();
                if (i < 0 || current != media.getPlayingMessageObject() || items.get(i) == current) {
                    refresh();
                    return;
                }
                items.remove(i);
                media.playMusicQueue(items, current, true);
                getAdapter().notifyItemRemoved(i);
            }
        }).attachToRecyclerView(this);
    }

    void refresh() {
        MessageObject previous = current;
        current = media.getPlayingMessageObject();
        items = media.musicQueue();
        getAdapter().notifyDataSetChanged();
        if (current != previous)
            ((LinearLayoutManager)getLayoutManager()).scrollToPositionWithOffset(Math.max(0, items.indexOf(current)), 0);
    }

    void pulse(long position) {
        int index = items.indexOf(current);
        if (index < 0) return;
        ViewHolder holder = findViewHolderForAdapterPosition(index);
        if (holder != null && holder.itemView.getBackground() != null)
            holder.itemView.getBackground().setAlpha((int)(42 + 16 * Math.sin(position / 210.0)));
    }
}
