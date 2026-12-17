package org.telegram.ui.music;

import android.content.Context;
import android.graphics.*;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.*;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.recyclerview.widget.*;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.style.UiStyleManager;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.Components.BackupImageView;
import java.util.ArrayList;
import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.ui.music.MusicUI.*;

/**
 * Pixel-polished playback queue:
 * - True transparent DST_IN top/bottom fade mask over ambient mesh
 * - Frosted glass highlight card + dynamic palette warm highlight title on active track
 * - Album art thumbnails with subtle specular rim, tabular duration, drag handles, live EQ bars
 * - Tactile rose swipe-to-remove background + Undo toast bar
 * - DiffUtil updates + O(1) currentIndex + deferred drag commit in clearView()
 */
final class MusicQueueView extends LinearLayout {
    interface Actions {
        void onSaveQueue(ArrayList<MessageObject> queue);
    }

    private final MediaController media = MediaController.getInstance();
    private final RecyclerView recycler;
    private final LinearLayoutManager layout;
    private final QueueAdapter adapter;
    private final TextView summaryText;
    private final LinearLayout undoBar;
    private final TextView undoLabel;
    private final int ink;
    private final boolean dark;
    private final boolean animate;
    private final Actions actions;
    private final Paint swipeBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF swipeRect = new RectF();
    private final VectorIcon trashIcon;

    private ArrayList<MessageObject> items = new ArrayList<>();
    private MessageObject current;
    private int currentIndex = -1;
    private int activeTitleColor;
    private boolean dragDirty;
    private QueueGestureSnapshot<MessageObject> gesture;
    private RecyclerView.ViewHolder gestureHolder;
    private int gestureAction;
    private boolean playing;
    private float energy;

    private PendingQueueRemoval<MessageObject> pendingRemoval;
    private final Runnable hideUndo = this::hideUndoBar;

    private void hideUndoBar() {
        pendingRemoval = null;
        undoBar.setVisibility(GONE);
    }

    MusicQueueView(Context c, int ink, boolean dark, boolean animate, Actions actions) {
        super(c);
        this.ink = ink;
        this.dark = dark;
        this.animate = animate;
        this.actions = actions;
        this.activeTitleColor = dark ? 0xffffd2b8 : ink;
        this.trashIcon = new VectorIcon(VectorIcon.TRASH, Color.WHITE);
        swipeBgPaint.setColor(0x66ff4560);
        setOrientation(VERTICAL);

        // Sleek Queue Header
        LinearLayout header = row(c);
        header.setPadding(dp(4), dp(2), dp(4), dp(8));
        summaryText = label(c, "", 13.5f, ColorUtils.setAlphaComponent(ink, 195));
        summaryText.setSingleLine();
        summaryText.setEllipsize(TextUtils.TruncateAt.END);
        weight(header, summaryText);

        LinearLayout savePill = row(c);
        savePill.setPadding(dp(11), dp(5), dp(12), dp(5));
        savePill.setBackground(glassPill(
                ColorUtils.setAlphaComponent(ink, dark ? 28 : 20),
                ColorUtils.setAlphaComponent(ink, dark ? 32 : 22), 14));
        ImageView saveIcon = new ImageView(c);
        saveIcon.setImageDrawable(new VectorIcon(VectorIcon.PLAYLIST_ADD, ink));
        savePill.addView(saveIcon, dp(15), dp(15));
        TextView saveText = label(c, tr("Зберегти", "Сохранить", "Save"), 12.5f, ink);
        saveText.setPadding(dp(6), 0, 0, 0);
        savePill.addView(saveText, -2, -2);
        action(savePill, () -> {
            if (this.actions != null && !items.isEmpty()) this.actions.onSaveQueue(new ArrayList<>(items));
        });
        attachSpringPress(savePill, animate);
        header.addView(savePill, -2, -2);
        addView(header, -1, dp(36));

        // Queue list inside transparent AlphaFadeLayout
        AlphaFadeLayout fadeHost = new AlphaFadeLayout(c, 16, 38);
        recycler = new RecyclerView(c);
        recycler.setLayoutManager(layout = new LinearLayoutManager(c));
        recycler.setClipToPadding(false);
        recycler.setOverScrollMode(View.OVER_SCROLL_NEVER);
        recycler.setPadding(0, dp(4), 0, dp(24));
        if (!animate) recycler.setItemAnimator(null);

        recycler.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(@NonNull RecyclerView view, int dx, int dy) {
                if (dy > 0 && layout.findLastVisibleItemPosition() >= items.size() - 8) {
                    media.loadMoreMusic();
                }
            }
        });

        adapter = new QueueAdapter();
        recycler.setAdapter(adapter);
        fadeHost.addView(recycler, new FrameLayout.LayoutParams(-1, -1));
        addView(fadeHost, new LayoutParams(-1, 0, 1f));

        // Frosted Undo snackbar for swipe removal
        undoBar = row(c);
        undoBar.setBackground(glassPill(dark ? 0xd81b1826 : 0xea1f1c2a, 0x30ffffff, 16));
        undoBar.setPadding(dp(14), dp(8), dp(10), dp(8));
        undoLabel = label(c, "", 13, Color.WHITE);
        undoLabel.setSingleLine();
        undoLabel.setEllipsize(TextUtils.TruncateAt.END);
        undoLabel.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        weight(undoBar, undoLabel);
        TextView undoBtn = label(c, tr("Скасувати", "Отменить", "Undo"), 13, 0xffffc4a8);
        undoBtn.setTypeface(Typeface.DEFAULT_BOLD);
        undoBtn.setPadding(dp(10), dp(4), dp(8), dp(4));
        action(undoBtn, this::undoRemove);
        undoBar.addView(undoBtn, -2, -2);
        undoBar.setVisibility(GONE);
        LayoutParams undoParams = new LayoutParams(-1, dp(42));
        undoParams.topMargin = dp(6);
        addView(undoBar, undoParams);

        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN,
                ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override public int getMovementFlags(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder holder) {
                int i = holder.getAdapterPosition();
                return current == null || i < 0 || i >= items.size() || items.get(i) == current ? 0 : super.getMovementFlags(r, holder);
            }

            @Override public void onSelectedChanged(RecyclerView.ViewHolder holder, int actionState) {
                super.onSelectedChanged(holder, actionState);
                if (holder == null || actionState == ItemTouchHelper.ACTION_STATE_IDLE) return;
                boolean abandonedMove = dragDirty;
                clearQueueGesture();
                if (abandonedMove) {
                    // The newer selection supersedes an older recovery animation.
                    // Restore authoritative order before another gesture may edit it.
                    post(() -> {
                        if (gesture == null) refresh();
                    });
                    return;
                }
                int i = holder.getAdapterPosition();
                if (i < 0 || i >= items.size() || current == null || items.get(i) == current) return;
                gestureHolder = holder;
                gestureAction = actionState;
                gesture = new QueueGestureSnapshot<>(items, current, items.get(i));
            }

            @Override public boolean onMove(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder from, @NonNull RecyclerView.ViewHolder to) {
                int a = from.getAdapterPosition(), b = to.getAdapterPosition();
                if (from != gestureHolder || gestureAction != ItemTouchHelper.ACTION_STATE_DRAG
                        || a < 0 || b < 0 || a >= items.size() || b >= items.size()
                        || gesture == null || !gesture.targets(items.get(a))
                        || !gesture.matches(media.getPlayingMessageObject(), media.musicQueue())) {
                    return false;
                }
                dragDirty = true;
                moveRow(a, b);
                return true;
            }

            @Override public void onChildDraw(@NonNull Canvas canvas, @NonNull RecyclerView rv,
                                              @NonNull RecyclerView.ViewHolder vh, float dX, float dY,
                                              int actionState, boolean isCurrentlyActive) {
                if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE && Math.abs(dX) > dp(6)) {
                    View item = vh.itemView;
                    float frac = Math.min(1f, Math.abs(dX) / (item.getWidth() * 0.45f));
                    swipeBgPaint.setAlpha((int) (130 * frac));
                    swipeRect.set(item.getLeft(), item.getTop() + dp(3), item.getRight(), item.getBottom() - dp(3));
                    canvas.drawRoundRect(swipeRect, dp(14), dp(14), swipeBgPaint);
                    int iconSize = dp(20);
                    int cy = (item.getTop() + item.getBottom()) / 2;
                    int cx = dX > 0 ? item.getLeft() + dp(26) : item.getRight() - dp(26);
                    trashIcon.setAlpha((int) (255 * frac));
                    trashIcon.setBounds(cx - iconSize / 2, cy - iconSize / 2, cx + iconSize / 2, cy + iconSize / 2);
                    trashIcon.draw(canvas);
                }
                super.onChildDraw(canvas, rv, vh, dX, dY, actionState, isCurrentlyActive);
            }

            @Override public void clearView(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder holder) {
                super.clearView(r, holder);
                // A previous recovery animation can clear a different holder
                // while another gesture is already active.
                if (holder != gestureHolder || gestureAction != ItemTouchHelper.ACTION_STATE_DRAG) return;
                boolean moved = dragDirty;
                boolean canCommit = moved && gesture != null
                        && gesture.matches(media.getPlayingMessageObject(), media.musicQueue());
                clearQueueGesture();
                if (canCommit) {
                    media.playMusicQueue(new ArrayList<>(items), current, true);
                } else if (moved) {
                    refresh();
                }
            }

            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder holder, int direction) {
                int i = holder.getAdapterPosition();
                boolean selectedSwipe = holder == gestureHolder && gestureAction == ItemTouchHelper.ACTION_STATE_SWIPE;
                boolean canRemove = selectedSwipe && gesture != null && i >= 0 && i < items.size()
                        && items.get(i) != current && gesture.targets(items.get(i))
                        && gesture.matches(media.getPlayingMessageObject(), media.musicQueue());
                if (selectedSwipe) clearQueueGesture();
                if (!canRemove) {
                    refresh();
                    int reset = holder.getAdapterPosition();
                    if (reset >= 0 && reset < items.size()) adapter.notifyItemChanged(reset);
                    return;
                }
                removeRowWithUndo(i);
            }
        }).attachToRecyclerView(recycler);
    }

    private void moveRow(int from, int to) {
        items.add(to, items.remove(from));
        currentIndex = items.indexOf(current);
        adapter.notifyItemMoved(from, to);
    }

    private void removeRowWithUndo(int index) {
        MessageObject removed = items.remove(index);
        currentIndex = items.indexOf(current);
        media.playMusicQueue(new ArrayList<>(items), current, true);
        adapter.notifyItemRemoved(index);
        updateSummary();
        showUndo(removed, index);
    }

    private boolean canAccessQueueRow(View view) {
        return view.isAttachedToWindow() && view.isShown() && gesture == null && !dragDirty;
    }

    private void addQueueAction(AccessibilityNodeInfoCompat info, int id, int label) {
        if (id != 0) {
            info.addAction(new AccessibilityNodeInfoCompat.AccessibilityActionCompat(id, YumiLocale.getString(label)));
        }
    }

    void setAccentHighlight(int color) {
        activeTitleColor = dark ? color : ColorUtils.blendARGB(color, 0xff181622, 0.55f);
        if (currentIndex >= 0) {
            RecyclerView.ViewHolder vh = recycler.findViewHolderForAdapterPosition(currentIndex);
            if (vh instanceof RowHolder) {
                ((RowHolder) vh).title.setTextColor(activeTitleColor);
            }
        }
    }

    private void showUndo(MessageObject track, int index) {
        removeCallbacks(hideUndo);
        pendingRemoval = new PendingQueueRemoval<>(items, index, track);
        undoLabel.setText(tr("Видалено: ", "Удалено: ", "Removed: ") + track.getMusicTitle());
        undoBar.setVisibility(VISIBLE);
        postDelayed(hideUndo, 3600);
    }

    private void undoRemove() {
        removeCallbacks(hideUndo);
        PendingQueueRemoval<MessageObject> undo = pendingRemoval;
        hideUndoBar();
        if (undo == null || current == null || current != media.getPlayingMessageObject()) return;
        int target = undo.restore(items, media.musicQueue());
        if (target < 0) {
            refresh();
            return;
        }
        currentIndex = items.indexOf(current);
        media.playMusicQueue(new ArrayList<>(items), current, true);
        adapter.notifyItemInserted(target);
        updateSummary();
    }

    private void clearQueueGesture() {
        gesture = null;
        gestureHolder = null;
        gestureAction = ItemTouchHelper.ACTION_STATE_IDLE;
        dragDirty = false;
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(hideUndo);
        hideUndoBar();
        boolean moved = dragDirty;
        clearQueueGesture();
        if (moved) refresh();
        super.onDetachedFromWindow();
    }

    int getItemCount() {
        return items.size();
    }

    void refresh() {
        MessageObject previous = current;
        current = media.getPlayingMessageObject();
        ArrayList<MessageObject> nextItems = media.musicQueue();
        if (pendingRemoval != null && !pendingRemoval.matches(nextItems)) {
            removeCallbacks(hideUndo);
            hideUndoBar();
        }
        if (gesture != null) {
            if (!gesture.matches(current, nextItems)) {
                clearQueueGesture();
            } else if (dragDirty) {
                // Unrelated playback notification: don't undo a valid
                // optimistic move while the user's finger is still down.
                return;
            }
        }
        int oldActive = currentIndex;
        int newActive = nextItems.indexOf(current);

        final ArrayList<MessageObject> oldItems = items;
        DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override public int getOldListSize() { return oldItems.size(); }
            @Override public int getNewListSize() { return nextItems.size(); }
            @Override public boolean areItemsTheSame(int o, int n) {
                MessageObject a = oldItems.get(o), b = nextItems.get(n);
                return a == b || QueueGestureSnapshot.sameTrack(a.currentAccount, a.getDialogId(), a.getId(),
                        b.currentAccount, b.getDialogId(), b.getId());
            }
            @Override public boolean areContentsTheSame(int o, int n) {
                return (o == oldActive) == (n == newActive) && oldItems.get(o) == nextItems.get(n);
            }
        }, false);

        items = nextItems;
        currentIndex = newActive;
        diff.dispatchUpdatesTo(adapter);
        updateSummary();

        if (current != previous && currentIndex >= 0) {
            layout.scrollToPositionWithOffset(currentIndex, dp(10));
        }
    }

    void setPlaybackState(boolean isPlaying, float audioEnergy) {
        playing = isPlaying;
        energy = audioEnergy;
        if (currentIndex < 0) return;
        RecyclerView.ViewHolder vh = recycler.findViewHolderForAdapterPosition(currentIndex);
        if (vh instanceof RowHolder) {
            RowHolder rh = (RowHolder) vh;
            rh.eq.setEnergy(audioEnergy);
            rh.eq.setPlaying(isPlaying);
        }
    }

    private void updateSummary() {
        long totalSec = 0;
        for (int i = 0; i < items.size(); i++) {
            totalSec += Math.max(0, (long) items.get(i).getDuration());
        }
        String dur = MusicFormatUtils.formatTotalDuration(totalSec,
                tr("год", "ч", "h"), tr("хв", "мин", "m"));
        summaryText.setText(tr("На черзі", "В очереди", "Up next") + "  ·  " + items.size() + "  ·  " + dur);
    }

    private final class RowHolder extends RecyclerView.ViewHolder {
        final FrameLayout coverBox;
        final BackupImageView cover;
        final View activeScrim;
        final MiniEqualizerBarsView eq;
        final TextView title;
        final TextView artist;
        final TextView duration;
        final ImageView dragHandle;
        final StringBuilder clockBuf = new StringBuilder(8);
        final QueueAccessibilityActions<MessageObject> queueActions = new QueueAccessibilityActions<>();

        RowHolder(Context c) {
            super(new LinearLayout(c));
            LinearLayout root = (LinearLayout) itemView;
            root.setOrientation(HORIZONTAL);
            root.setGravity(Gravity.CENTER_VERTICAL);
            root.setPadding(dp(8), dp(6), dp(6), dp(6));
            int rowHeight = Math.max(62, UiStyleManager.player().queueRowHeight);
            root.setLayoutParams(new RecyclerView.LayoutParams(-1, dp(rowHeight)));

            int coverDp = Math.min(48, Math.max(44, UiStyleManager.player().queueCoverSize));
            coverBox = new FrameLayout(c);
            cover = new BackupImageView(c);
            cover.setRoundRadius(dp(9));
            coverBox.addView(cover, new FrameLayout.LayoutParams(-1, -1));

            View coverRim = new View(c);
            coverRim.setBackground(glassPill(0x00000000, ColorUtils.setAlphaComponent(ink, dark ? 34 : 22), 9));
            coverBox.addView(coverRim, new FrameLayout.LayoutParams(-1, -1));

            activeScrim = new View(c);
            activeScrim.setBackground(rounded(0x78000000, 9));
            activeScrim.setVisibility(GONE);
            coverBox.addView(activeScrim, new FrameLayout.LayoutParams(-1, -1));

            eq = new MiniEqualizerBarsView(c, Color.WHITE, animate);
            eq.setVisibility(GONE);
            coverBox.addView(eq, new FrameLayout.LayoutParams(dp(18), dp(16), Gravity.CENTER));
            root.addView(coverBox, new LinearLayout.LayoutParams(dp(coverDp), dp(coverDp)));

            LinearLayout copy = new LinearLayout(c);
            copy.setOrientation(VERTICAL);
            copy.setPadding(dp(12), 0, dp(8), 0);
            title = label(c, "", 15.5f, ink);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setSingleLine();
            title.setEllipsize(TextUtils.TruncateAt.END);
            artist = label(c, "", 13.5f, ColorUtils.setAlphaComponent(ink, 175));
            artist.setSingleLine();
            artist.setEllipsize(TextUtils.TruncateAt.END);
            copy.addView(title);
            copy.addView(artist);
            root.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));

            duration = tabularLabel(c, "", 12, ColorUtils.setAlphaComponent(ink, 160));
            duration.setPadding(dp(4), 0, dp(6), 0);
            root.addView(duration, -2, -2);

            dragHandle = new ImageView(c);
            dragHandle.setImageResource(R.drawable.yumi_drag_handle);
            dragHandle.setColorFilter(ColorUtils.setAlphaComponent(ink, 108));
            dragHandle.setPadding(dp(4), dp(8), dp(4), dp(8));
            root.addView(dragHandle, dp(26), dp(36));

            root.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            ViewCompat.setScreenReaderFocusable(root, true);
            ViewCompat.setAccessibilityDelegate(root, new RecyclerViewAccessibilityDelegate.ItemDelegate(recycler.getCompatAccessibilityDelegate()) {
                @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfoCompat info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    if (!canAccessQueueRow(host)) {
                        queueActions.invalidate();
                        return;
                    }
                    if (!queueActions.expose(getAdapterPosition(), items, current,
                            media.getPlayingMessageObject(), media.musicQueue())) return;
                    addQueueAction(info, queueActions.id(QueueAccessibilityActions.UP, items.size()), R.string.YumiQueueMoveUp);
                    addQueueAction(info, queueActions.id(QueueAccessibilityActions.DOWN, items.size()), R.string.YumiQueueMoveDown);
                    addQueueAction(info, queueActions.id(QueueAccessibilityActions.REMOVE, items.size()), R.string.YumiQueueRemoveTrack);
                }

                @Override public boolean performAccessibilityAction(View host, int action, Bundle args) {
                    if (!QueueAccessibilityActions.owns(action)) return super.performAccessibilityAction(host, action, args);
                    if (!canAccessQueueRow(host) || recycler.isComputingLayout()) return false;
                    QueueAccessibilityActions.Edit edit = queueActions.resolve(action, getAdapterPosition(),
                            items, current, media.getPlayingMessageObject(), media.musicQueue());
                    if (edit == null) return false;
                    queueActions.invalidate();
                    if (edit.remove()) {
                        removeRowWithUndo(edit.from());
                    } else {
                        moveRow(edit.from(), edit.to());
                        media.playMusicQueue(new ArrayList<>(items), current, true);
                    }
                    return true;
                }
            });
        }
    }

    private final class QueueAdapter extends RecyclerView.Adapter<RowHolder> {
        @Override public int getItemCount() { return items.size(); }

        @NonNull @Override public RowHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            return new RowHolder(parent.getContext());
        }

        @Override public void onViewRecycled(@NonNull RowHolder h) {
            h.queueActions.bind(null);
            h.itemView.setContentDescription(null);
            super.onViewRecycled(h);
        }

        @Override public void onBindViewHolder(@NonNull RowHolder h, int position) {
            MessageObject song = items.get(position);
            h.queueActions.bind(song);
            boolean isActive = song == current;
            h.itemView.setBackground(isActive
                    ? glassPill(ColorUtils.setAlphaComponent(ink, dark ? 30 : 22),
                    ColorUtils.setAlphaComponent(ink, dark ? 34 : 24), 15)
                    : null);
            h.title.setText(song.getMusicTitle());
            h.title.setTextColor(isActive ? activeTitleColor : ink);
            h.artist.setText(song.getMusicAuthor());
            MusicFormatUtils.formatClock((long) Math.max(0, song.getDuration()), h.clockBuf);
            h.duration.setText(h.clockBuf);
            h.itemView.setContentDescription(h.title.getText() + ", " + h.artist.getText() + ", " + h.duration.getText());
            h.activeScrim.setVisibility(isActive ? VISIBLE : GONE);
            h.eq.setVisibility(isActive ? VISIBLE : GONE);
            h.eq.setEnergy(energy);
            h.eq.setPlaying(isActive && playing);
            h.dragHandle.setVisibility(isActive ? INVISIBLE : VISIBLE);
            ArtworkManager.bindPalette(h.cover, song, true, null);
            action(h.itemView, () -> media.selectMusicTrack(song));
        }
    }
}
