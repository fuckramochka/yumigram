package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.content.ClipData;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.DragEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.TLObject;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AudioPlayerAlert;
import org.telegram.ui.Components.PlayPauseDrawable;

import java.util.ArrayList;
import java.util.Arrays;

final class YumiActionDock {
    private enum Module {
        AI(R.string.YumiMenuAI, R.drawable.yumi_category_ai),
        SAVED(R.string.SavedMessages, R.drawable.msg_saved),
        SEARCH(R.string.Search, R.drawable.outline_search_1_24),
        MUSIC(R.string.Music, R.drawable.yumi_category_player),
        COMPOSE(R.string.NewMessageTitle, R.drawable.filled_fab_compose_32),
        PRIVACY(R.string.YumiSectionGhost, R.drawable.yumi_category_ghost),
        UPDATES(R.string.YumiMenuUpdate, R.drawable.yumi_category_update),
        SETTINGS(R.string.YumiSettings, R.drawable.yumi_category_interface);

        final int title, icon;
        Module(int title, int icon) {
            this.title = title;
            this.icon = icon;
        }
    }

    private final MainTabsActivity host;
    private final int account;
    private final long owner;
    private final Context context;
    private final SharedPreferences preferences;
    private final ArrayList<Module> modules = new ArrayList<>();
    private final LinearLayout content;
    private BottomSheet sheet;
    private boolean editing;

    YumiActionDock(MainTabsActivity host) {
        this.host = host;
        account = host.getCurrentAccount();
        owner = UserConfig.getInstance(account).getClientUserId();
        context = host.getParentActivity();
        preferences = context.getSharedPreferences("yumi_dock_" + preferenceOwnerKey(account, owner), Context.MODE_PRIVATE);
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        content.setPadding(dp(12), dp(6), dp(12), dp(14));
        for (String key : preferences.getString("order", "").split(",")) {
            try {
                Module module = Module.valueOf(key);
                if (!modules.contains(module)) modules.add(module);
            } catch (IllegalArgumentException ignored) {}
        }
        if (modules.isEmpty()) modules.addAll(Arrays.asList(Module.values()));
    }

    static boolean hasCustomPreferences(Context context, int account) {
        if (context == null || account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) return false;
        long owner = UserConfig.getInstance(account).getClientUserId();
        String defaults = android.text.TextUtils.join(",", Arrays.asList(Module.values()));
        String saved = context.getSharedPreferences("yumi_dock_" + preferenceOwnerKey(account, owner), Context.MODE_PRIVATE)
                .getString("order", "");
        return !saved.isEmpty() && !saved.equals(defaults);
    }

    static void resetPreferences(Context context, int account) {
        if (context == null || account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) return;
        long owner = UserConfig.getInstance(account).getClientUserId();
        context.getSharedPreferences("yumi_dock_" + preferenceOwnerKey(account, owner), Context.MODE_PRIVATE)
                .edit().remove("order").apply();
    }

    private static String preferenceOwnerKey(int account, long owner) {
        return owner != 0 ? Long.toString(owner) : "slot" + account;
    }

    BottomSheet build() {
        ScrollView scroll = new ScrollView(context);
        scroll.addView(content);
        sheet = new BottomSheet.Builder(context, false, host.getResourceProvider())
                .setCustomView(scroll).create();
        render();
        return sheet;
    }

    private TextView label(String title, int size, int color) {
        TextView text = new TextView(context);
        text.setText(title);
        text.setTypeface(AndroidUtilities.bold());
        text.setTextSize(size);
        text.setTextColor(Theme.getColor(color, host.getResourceProvider()));
        text.setGravity(Gravity.CENTER);
        text.setMinHeight(dp(48));
        text.setPadding(dp(8), dp(8), dp(8), dp(8));
        return text;
    }

    private void add(LinearLayout row, View child, float weight) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(weight == 0 ? -2 : 0, -1, weight);
        params.setMargins(dp(4), dp(4), dp(4), dp(4));
        row.addView(child, params);
    }

    private LinearLayout row() {
        LinearLayout line = new LinearLayout(context);
        line.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(line, -1, -2);
        return line;
    }

    private void renderAfterKeyboardAction(View action, String fallbackTag) {
        // Preserve input focus only. Do not steal touch-exploration focus or enter touch mode.
        String focusedTag = action.isFocused() ? (String) action.getTag() : null;
        render();
        if (focusedTag == null) return;
        View replacement = content.findViewWithTag(focusedTag);
        if (replacement == null || !replacement.isEnabled()) {
            replacement = fallbackTag == null ? null : content.findViewWithTag(fallbackTag);
        }
        if (replacement == null || !replacement.isEnabled()) replacement = content.findViewWithTag("edit");
        if (replacement != null) replacement.requestFocus();
    }

    private void render() {
        content.removeAllViews();
        LinearLayout header = row();
        TextView title = label("Yumigram", 22, Theme.key_windowBackgroundWhiteBlackText);
        title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        add(header, title, 1);
        TextView edit = label(YumiLocale.getString(editing ? R.string.Done : R.string.Edit), 15, Theme.key_windowBackgroundWhiteBlueText);
        edit.setTag("edit");
        edit.setFocusable(true);
        edit.setOnClickListener(v -> {
            if (!ensureAccountCurrent()) {
                if (sheet != null) sheet.dismiss();
                return;
            }
            if (editing) {
                String oldOrder = preferences.getString("order", "");
                String newOrder = android.text.TextUtils.join(",", modules);
                String defaultOrder = android.text.TextUtils.join(",", Arrays.asList(Module.values()));
                String effectiveOldOrder = oldOrder.isEmpty() ? defaultOrder : oldOrder;
                if (!effectiveOldOrder.equals(newOrder)) {
                    SharedPreferences.Editor editor = preferences.edit();
                    // Keep the default state represented by no preference. This
                    // lets reset/custom-state detection stay accurate if a user
                    // opens edit mode and restores the original module order.
                    if (newOrder.equals(defaultOrder)) editor.remove("order");
                    else editor.putString("order", newOrder);
                    editor.apply();
                    org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                            R.string.YumiQuickAccess, moduleOrderLabel(oldOrder), moduleOrderLabel(newOrder));
                }
            }
            editing = !editing;
            renderAfterKeyboardAction(v, null);
        });
        add(header, edit, 0);
        if (editing) {
            TextView hint = label(YumiLocale.getString(R.string.YumiDockEditHint), 12,
                    Theme.key_windowBackgroundWhiteGrayText);
            hint.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            hint.setPadding(dp(8), dp(6), dp(8), dp(10));
            content.addView(hint, -1, -2);
            ArrayList<Module> choices = new ArrayList<>(modules);
            for (Module m : Module.values()) if (!choices.contains(m)) choices.add(m);
            for (Module m : choices) {
                LinearLayout line = row();
                line.setOrientation(LinearLayout.VERTICAL);
                LinearLayout titleRow = new LinearLayout(context);
                titleRow.setGravity(Gravity.CENTER_VERTICAL);
                line.addView(titleRow, -1, -2);
                LinearLayout reorderRow = new LinearLayout(context);
                reorderRow.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
                int index = modules.indexOf(m);
                String toggleTag = m.name() + ":toggle";
                line.setOnDragListener((target, event) -> {
                    if (event.getAction() == DragEvent.ACTION_DRAG_STARTED)
                        return event.getLocalState() instanceof Module && modules.contains(m);
                    if (event.getAction() == DragEvent.ACTION_DRAG_ENTERED) {
                        target.setAlpha(.65f);
                        return true;
                    }
                    if (event.getAction() == DragEvent.ACTION_DRAG_EXITED || event.getAction() == DragEvent.ACTION_DRAG_ENDED) {
                        target.setAlpha(1f);
                        return true;
                    }
                    if (event.getAction() == DragEvent.ACTION_DROP && modules.contains(m)) {
                        Object state = event.getLocalState();
                        if (!(state instanceof Module)) return false;
                        int from = modules.indexOf((Module) state);
                        int to = modules.indexOf(m);
                        if (from < 0 || to < 0) return true;
                        int destination = YumiDockOrder.insertionIndex(from, to, event.getY(), target.getHeight());
                        if (destination != from) {
                            modules.add(destination, modules.remove(from));
                            render();
                        }
                        return true;
                    }
                    return true;
                });
                TextView name = label(YumiLocale.getString(m.title), 15, Theme.key_windowBackgroundWhiteBlackText);
                name.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                name.setPaddingRelative(dp(8), dp(6), dp(8), dp(6));
                titleRow.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
                if (index >= 0) {
                    View.OnLongClickListener startDrag = v -> {
                        ClipData data = ClipData.newPlainText("yumi-module", m.name());
                        View.DragShadowBuilder shadow = new View.DragShadowBuilder(line);
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                            return v.startDragAndDrop(data, shadow, m, 0);
                        }
                        return v.startDrag(data, shadow, m, 0);
                    };
                    name.setOnLongClickListener(startDrag);
                    name.setContentDescription(YumiLocale.getString(m.title) + ", "
                            + YumiLocale.getString(R.string.YumiDockDragToReorder));
                    ImageView dragHandle = moveButton(R.drawable.yumi_drag_handle,
                            R.string.YumiDockDragToReorder);
                    dragHandle.setClickable(false);
                    dragHandle.setOnLongClickListener(startDrag);
                    addReorderControl(reorderRow, dragHandle, name.getText());
                }
                if (index > 0) {
                    ImageView up = moveButton(R.drawable.caption_arrow_up, R.string.YumiDockUp);
                    up.setTag(m.name() + ":up");
                    up.setOnClickListener(v -> {
                        java.util.Collections.swap(modules, index, index - 1);
                        renderAfterKeyboardAction(v, toggleTag);
                    });
                    addReorderControl(reorderRow, up, name.getText());
                }
                if (index >= 0 && index < modules.size() - 1) {
                    ImageView down = moveButton(R.drawable.caption_arrow_down, R.string.YumiDockDown);
                    down.setTag(m.name() + ":down");
                    down.setOnClickListener(v -> {
                        java.util.Collections.swap(modules, index, index + 1);
                        renderAfterKeyboardAction(v, toggleTag);
                    });
                    addReorderControl(reorderRow, down, name.getText());
                }
                android.widget.CheckBox check = new android.widget.CheckBox(context);
                check.setTag(toggleTag);
                check.setMinWidth(dp(48));
                check.setMinHeight(dp(48));
                check.setContentDescription(name.getText());
                check.setChecked(index >= 0);
                check.setEnabled(index < 0 || modules.size() > 1);
                check.setOnClickListener(v -> {
                    if (index < 0) modules.add(m); else modules.remove(m);
                    renderAfterKeyboardAction(v, "edit");
                });
                LinearLayout.LayoutParams toggle = new LinearLayout.LayoutParams(dp(48), -2);
                toggle.setMarginEnd(dp(4));
                titleRow.addView(check, toggle);
                if (reorderRow.getChildCount() > 0) {
                    line.addView(reorderRow, -1, -2);
                }
            }
            TextView reset = label(YumiLocale.getString(R.string.Reset), 15, Theme.key_windowBackgroundWhiteBlueText);
            reset.setTag("reset");
            reset.setFocusable(true);
            reset.setOnClickListener(v -> {
                modules.clear();
                modules.addAll(Arrays.asList(Module.values()));
                renderAfterKeyboardAction(v, null);
            });
            content.addView(reset);
            return;
        }
        addPinnedShelf();
        LinearLayout line = null;
        int count = 0;
        for (Module m : modules) {
            if (count++ % 2 == 0) line = row();
            MessageObject track = currentTrack();
            if (m == Module.MUSIC && track != null) {
                add(line, musicTile(track), 1);
                continue;
            }
            TextView tile = label(YumiLocale.getString(m.title), 15, Theme.key_windowBackgroundWhiteBlackText);
            tile.setMaxLines(2);
            tile.setEllipsize(android.text.TextUtils.TruncateAt.END);
            tile.setMinHeight(dp(100));
            tile.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                    host.getResourceProvider(), org.telegram.messenger.yumigram.style.InterfaceStyle.YUMI,
                    org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.CARD));
            int accent = Theme.getColor(Theme.key_windowBackgroundWhiteBlueText, host.getResourceProvider());
            int tileRadius = dp(org.telegram.messenger.yumigram.style.StyleSpec.of(
                    org.telegram.messenger.yumigram.style.InterfaceStyle.YUMI).shapes.cardRadius);
            tile.setForeground(Theme.createRadSelectorDrawable(
                    Theme.multAlpha(accent, .14f), tileRadius, tileRadius));
            android.graphics.drawable.Drawable icon = context.getDrawable(m.icon).mutate();
            icon.setTint(accent);
            icon.setBounds(0, 0, dp(26), dp(26));
            tile.setCompoundDrawables(null, icon, null, null);
            tile.setCompoundDrawablePadding(dp(8));
            tile.setPadding(dp(10), dp(16), dp(10), dp(12));
            tile.setContentDescription(YumiLocale.getString(m.title));
            tile.setFocusable(true);
            tile.setOnClickListener(v -> open(m));
            add(line, tile, 1);
        }
    }

    private String moduleOrderLabel(String value) {
        ArrayList<String> names = new ArrayList<>();
        if (value != null && !value.isEmpty()) for (String key : value.split(",")) {
            try { names.add(YumiLocale.getString(Module.valueOf(key).title)); }
            catch (IllegalArgumentException ignored) {}
        }
        if (names.isEmpty()) for (Module module : Module.values()) names.add(YumiLocale.getString(module.title));
        return android.text.TextUtils.join(" · ", names);
    }

    private void addReorderControl(LinearLayout row, ImageView control, CharSequence moduleName) {
        control.setContentDescription(control.getContentDescription() + ", " + moduleName);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(48), dp(48));
        params.setMarginEnd(dp(4));
        row.addView(control, params);
    }

    private ImageView moveButton(int drawable, int description) {
        ImageView button = new ImageView(context);
        button.setImageResource(drawable);
        button.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText, host.getResourceProvider()));
        button.setScaleType(ImageView.ScaleType.CENTER);
        button.setMinimumWidth(dp(48));
        button.setMinimumHeight(dp(48));
        button.setPadding(dp(16), dp(16), dp(16), dp(16));
        button.setContentDescription(YumiLocale.getString(description));
        button.setFocusable(true);
        button.setClickable(true);
        button.setForeground(Theme.createRadSelectorDrawable(
                Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText, host.getResourceProvider()), .14f),
                dp(18), dp(18)));
        return button;
    }

    private View musicTile(MessageObject track) {
        LinearLayout tile = new LinearLayout(context);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                host.getResourceProvider(), org.telegram.messenger.yumigram.style.InterfaceStyle.YUMI,
                org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.MODULE));
        tile.setContentDescription(track.getMusicTitle() + " — " + track.getMusicAuthor());
        tile.setFocusable(true);
        tile.setForeground(Theme.createRadSelectorDrawable(Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText,
                host.getResourceProvider()), .14f), dp(20), dp(20)));

        LinearLayout controls = new LinearLayout(context);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        controls.setPadding(dp(12), dp(10), dp(8), dp(8));

        LinearLayout labels = new LinearLayout(context);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label(track.getMusicTitle(), 14,
                Theme.key_windowBackgroundWhiteBlackText);
        title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        labels.addView(title, new LinearLayout.LayoutParams(-1, -2));
        TextView subtitle = label(track.getMusicAuthor(), 12,
                Theme.key_windowBackgroundWhiteGrayText);
        subtitle.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        subtitle.setSingleLine(true);
        subtitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        labels.addView(subtitle, new LinearLayout.LayoutParams(-1, -2));
        controls.addView(labels, new LinearLayout.LayoutParams(0, -1, 1));

        boolean paused = MediaController.getInstance().isMessagePaused();
        ImageView toggle = new ImageView(context);
        PlayPauseDrawable glyph = new PlayPauseDrawable(24);
        glyph.setPause(!paused, false);
        glyph.setColorFilter(new android.graphics.PorterDuffColorFilter(
                Theme.getColor(Theme.key_featuredStickers_buttonText, host.getResourceProvider()),
                android.graphics.PorterDuff.Mode.SRC_IN));
        toggle.setImageDrawable(glyph);
        glyph.setParent(toggle);
        toggle.setBackground(Theme.createRoundRectDrawable(dp(24), Theme.getColor(
                Theme.key_featuredStickers_addButton, host.getResourceProvider())));
        toggle.setFocusable(true);
        toggle.setContentDescription(YumiLocale.getString(paused ? R.string.AccActionPlay : R.string.AccActionPause));
        toggle.setOnClickListener(v -> {
            if (!ensureAccountCurrent()) { sheet.dismiss(); return; }
            MediaController controller = MediaController.getInstance();
            if (controller.isMessagePaused()) controller.playMessage(track);
            else controller.pauseMessage(track);
            glyph.setPause(!controller.isMessagePaused());
            toggle.setContentDescription(YumiLocale.getString(controller.isMessagePaused()
                    ? R.string.AccActionPlay : R.string.AccActionPause));
        });
        controls.addView(toggle, new LinearLayout.LayoutParams(dp(42), dp(42)));
        tile.addView(controls, new LinearLayout.LayoutParams(-1, -2));
        tile.addView(new TrackProgressView(context, track), new LinearLayout.LayoutParams(-1, dp(3)));
        tile.setOnClickListener(v -> open(Module.MUSIC));
        return tile;
    }

    /** Live progress for the compact Yumi dock tile; updates only while visible. */
    private final class TrackProgressView extends View implements Runnable {
        private final MessageObject track;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int backgroundColor;
        private final int progressColor;
        private int differentTrackTicks;

        TrackProgressView(Context context, MessageObject track) {
            super(context);
            this.track = track;
            backgroundColor = Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText,
                    host.getResourceProvider()), .12f);
            progressColor = Theme.getColor(Theme.key_featuredStickers_addButton, host.getResourceProvider());
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float h = getHeight();
            float radius = h / 2f;
            paint.setColor(backgroundColor);
            canvas.drawRoundRect(0, 0, getWidth(), h, radius, radius, paint);
            MessageObject playing = MediaController.getInstance().getPlayingMessageObject();
            float progress = playing != null && playing.currentAccount == track.currentAccount
                    && playing.getDialogId() == track.getDialogId() && playing.getId() == track.getId()
                    ? track.audioProgress : 0f;
            progress = Math.max(0f, Math.min(1f, progress));
            float width = getWidth() * progress;
            if (width > 0) {
                paint.setColor(progressColor);
                if (org.telegram.messenger.LocaleController.isRTL)
                    canvas.drawRoundRect(getWidth() - width, 0, getWidth(), h, radius, radius, paint);
                else
                    canvas.drawRoundRect(0, 0, width, h, radius, radius, paint);
            }
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (isShown()) postDelayed(this, 250);
        }

        @Override protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            removeCallbacks(this);
            if (visibility == VISIBLE && isShown()) postDelayed(this, 250);
        }

        @Override public void run() {
            if (!isAttachedToWindow() || !isShown()) return;
            MessageObject playing = MediaController.getInstance().getPlayingMessageObject();
            boolean sameTrack = playing != null && playing.currentAccount == track.currentAccount
                    && playing.getDialogId() == track.getDialogId() && playing.getId() == track.getId();
            if (!sameTrack && ++differentTrackTicks >= 2) {
                // Rebuild the dock once the current item actually changes so its
                // title and play/pause control stay aligned with the player.
                render();
                return;
            }
            if (sameTrack) differentTrackTicks = 0;
            invalidate();
            postDelayed(this, 250);
        }

        @Override protected void onDetachedFromWindow() {
            removeCallbacks(this);
            super.onDetachedFromWindow();
        }
    }

    private void addPinnedShelf() {
        android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout shelf = new LinearLayout(context);
        shelf.setGravity(Gravity.CENTER_VERTICAL);
        shelf.setPadding(dp(4), dp(3), dp(4), dp(3));
        scroll.addView(shelf);
        MessagesController controller = MessagesController.getInstance(account);
        int pinnedCount = 0;
        for (var dialog : controller.getDialogs(0)) {
            if (!dialog.pinned || dialog instanceof org.telegram.tgnet.TLRPC.TL_dialogFolder) continue;
            long id = dialog.id;
            if (id == 0 || DialogObject.isEncryptedDialog(id)) continue;
            TLObject peer = id > 0 ? controller.getUser(id) : controller.getChat(-id);
            if (peer == null) continue;
            String title = DialogObject.getName(account, id);
            LinearLayout contact = new LinearLayout(context);
            contact.setGravity(Gravity.CENTER_HORIZONTAL);
            contact.setOrientation(LinearLayout.VERTICAL);
            contact.setPadding(dp(4), dp(2), dp(4), dp(2));
            contact.setFocusable(true);
            contact.setClickable(true);
            BackupImageView image = new BackupImageView(context);
            AvatarDrawable placeholder = new AvatarDrawable();
            placeholder.setInfo(peer);
            image.setRoundRadius(dp(18));
            image.setForUserOrChat(peer, placeholder);
            android.widget.FrameLayout avatarFrame = new android.widget.FrameLayout(context);
            avatarFrame.addView(image, new android.widget.FrameLayout.LayoutParams(dp(54), dp(54)));
            int unread = Math.max(0, dialog.unread_count);
            if (unread > 0) {
                TextView badge = label(org.telegram.messenger.LocaleController.formatNumber(unread, ','), 11,
                        Theme.key_chats_unreadCounterText);
                badge.setMinHeight(dp(20));
                badge.setMinWidth(dp(20));
                badge.setPadding(dp(5), 0, dp(5), 0);
                badge.setBackground(Theme.createRoundRectDrawable(dp(10),
                        Theme.getColor(Theme.key_chats_unreadCounter, host.getResourceProvider())));
                badge.setElevation(dp(2));
                android.widget.FrameLayout.LayoutParams badgeParams = new android.widget.FrameLayout.LayoutParams(
                        -2, dp(20), Gravity.TOP | (org.telegram.messenger.LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT));
                avatarFrame.addView(badge, badgeParams);
            }
            contact.addView(avatarFrame, dp(58), dp(58));
            TextView name = label(title, 13, Theme.key_windowBackgroundWhiteBlackText);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setMinHeight(dp(30));
            contact.addView(name, dp(86), -2);
            String description = unread > 0
                    ? title + ", " + org.telegram.messenger.LocaleController.formatPluralString("NewMessages", unread)
                    : title;
            contact.setContentDescription(description);
            contact.setOnClickListener(v -> {
                sheet.dismiss();
                if (!ensureAccountCurrent()) return;
                Bundle args = new Bundle();
                args.putLong(id > 0 ? "user_id" : "chat_id", Math.abs(id));
                host.presentFragment(new ChatActivity(args));
            });
            shelf.addView(contact, -2, -2);
            pinnedCount++;
            if (shelf.getChildCount() >= 20) break;
        }
        if (pinnedCount > 0) {
            TextView heading = label(org.telegram.messenger.LocaleController.getString(R.string.ArchiveHintHeader3),
                    14, Theme.key_windowBackgroundWhiteBlackText);
            heading.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            heading.setPadding(dp(8), dp(10), dp(8), dp(2));
            content.addView(heading, -1, -2);
            content.addView(scroll, -1, -2);
        }
    }

    private MessageObject currentTrack() {
        MessageObject track = MediaController.getInstance().getPlayingMessageObject();
        return track != null && track.currentAccount == account && track.isMusic() ? track : null;
    }

    private boolean ensureAccountCurrent() {
        if (account == UserConfig.selectedAccount && owner != 0
                && owner == UserConfig.getInstance(account).getClientUserId()) return true;
        if (host.getParentActivity() != null) {
            new org.telegram.ui.ActionBar.AlertDialog.Builder(host.getParentActivity())
                    .setMessage(YumiLocale.getString(R.string.YumiSettingsAccountChanged))
                    .setPositiveButton(YumiLocale.getString(R.string.OK), null)
                    .show();
        }
        return false;
    }

    private void open(Module module) {
        sheet.dismiss();
        if (!ensureAccountCurrent() || host.getParentActivity() == null) return;
        switch (module) {
            case AI: host.presentFragment(new YumiAiCopilotActivity()); break;
            case PRIVACY: host.presentFragment(new YumiGhostSettingsActivity()); break;
            case SETTINGS: host.presentFragment(new YumiSettingsActivity()); break;
            case UPDATES: host.presentFragment(new YumiUpdateActivity()); break;
            case COMPOSE: host.openYumiComposeAction(); break;
            case SEARCH: host.openYumiSearchAction(); break;
            case MUSIC:
                if (currentTrack() == null) host.presentFragment(new YumiMusicFavoritesActivity());
                else new AudioPlayerAlert(context, host.getResourceProvider()).show();
                break;
            case SAVED:
                Bundle args = new Bundle();
                args.putLong("user_id", owner);
                host.presentFragment(new ChatActivity(args));
                break;
        }
    }
}
