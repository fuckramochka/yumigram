package org.telegram.ui.Cells;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.AnimatedTextView;
import org.telegram.ui.Components.ClickableAnimatedTextView;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.LoadingDrawable;
import org.telegram.ui.Stories.StoriesController;
import org.telegram.ui.Stories.StoriesListPlaceProvider;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;

public class ProfileChannelCell extends FrameLayout implements Theme.Colorable {

    private final Theme.ResourcesProvider resourcesProvider;

    private final TextView headerView;
    private final AnimatedTextView subscribersView;
    private final ProfileV2ChannelHeader profileV2Header;
    private final int profileV2Account;
    private final long profileV2Owner;

    public final DialogCell dialogCell;

    public ProfileChannelCell(BaseFragment fragment) {
        this(fragment, false);
    }

    public ProfileChannelCell(BaseFragment fragment, boolean profileV2) {
        super(fragment.getContext());
        final Context context = fragment.getContext();
        this.resourcesProvider = fragment.getResourceProvider();
        profileV2Account = fragment.getCurrentAccount();
        profileV2Owner = fragment.getUserConfig().getClientUserId();

        headerView = new TextView(context);
        headerView.setText(LocaleController.getString(R.string.ProfileChannel));
        subscribersView = new ClickableAnimatedTextView(context);
        subscribersView.getDrawable().setHacks(true, true, true);
        subscribersView.setAnimationProperties(.3f, 0, 165, CubicBezierInterpolator.EASE_OUT_QUINT);
        if (profileV2) {
            profileV2Header = new ProfileV2ChannelHeader(context, headerView, subscribersView);
            addView(profileV2Header, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT,
                    LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.FILL_HORIZONTAL));
        } else {
            profileV2Header = null;
            LinearLayout headerLayout = new LinearLayout(context);
            headerLayout.setOrientation(LinearLayout.HORIZONTAL);
            addView(headerLayout, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.FILL_HORIZONTAL | Gravity.TOP, 16.66f, 11.6f, 16.66f, 0));
            headerView.setTypeface(AndroidUtilities.bold());
            headerView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            headerLayout.addView(headerView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.LEFT | Gravity.TOP));
            subscribersView.setTypeface(AndroidUtilities.bold());
            subscribersView.setTextSize(dp(11));
            subscribersView.setPadding(dp(4.33f), 0, dp(4.33f), 0);
            subscribersView.setGravity(Gravity.LEFT);
            headerLayout.addView(subscribersView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 17, Gravity.LEFT | Gravity.TOP, 4, 1, 4, 0));
        }

        dialogCell = new DialogCell(null, context, false, true,
                profileV2 ? profileV2Account : UserConfig.selectedAccount, resourcesProvider);
        if (profileV2) dialogCell.bindProfileChannelPreviewAccount();
        dialogCell.setBackgroundColor(0);
        dialogCell.setDialogCellDelegate(new DialogCell.DialogCellDelegate() {
            @Override
            public void onButtonClicked(DialogCell dialogCell) {

            }

            @Override
            public void onButtonLongPress(DialogCell dialogCell) {

            }

            @Override
            public boolean canClickButtonInside() {
                return true;
            }

            @Override
            public void openStory(DialogCell dialogCell, Runnable onDone) {
                if (profileV2 && !isCurrentProfileV2ChannelStoryScope(fragment)) return;
                if (fragment.getMessagesController().getStoriesController().hasStories(dialogCell.getDialogId())) {
                    fragment.getOrCreateStoryViewer().doOnAnimationReady(onDone);
                    fragment.getOrCreateStoryViewer().open(fragment.getContext(), dialogCell.getDialogId(), StoriesListPlaceProvider.of(ProfileChannelCell.this));
                    return;
                }
            }

            @Override
            public void showChatPreview(DialogCell dialogCell) {

            }

            @Override
            public void openHiddenStories() {
                if (profileV2 && !isCurrentProfileV2ChannelStoryScope(fragment)) return;
                StoriesController storiesController = fragment.getMessagesController().getStoriesController();
                if (storiesController.getHiddenList().isEmpty()) {
                    return;
                }
                boolean unreadOnly = storiesController.getUnreadState(DialogObject.getPeerDialogId(storiesController.getHiddenList().get(0).peer)) != StoriesController.STATE_READ;
                ArrayList<Long> peerIds = new ArrayList<>();
                for (int i = 0; i < storiesController.getHiddenList().size(); i++) {
                    long dialogId = DialogObject.getPeerDialogId(storiesController.getHiddenList().get(i).peer);
                    if (!unreadOnly || storiesController.getUnreadState(dialogId) != StoriesController.STATE_READ) {
                        peerIds.add(dialogId);
                    }
                }

                fragment.getOrCreateStoryViewer().open(context, null, peerIds, 0, null, null, StoriesListPlaceProvider.of(ProfileChannelCell.this), false);
            }
        });
        dialogCell.avatarStart = 15;
        dialogCell.messagePaddingStart = 83;
        addView(dialogCell, profileV2Header != null
                ? LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT,
                        Gravity.FILL_HORIZONTAL | Gravity.BOTTOM, 0, 0, 0, 4)
                : LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.FILL_HORIZONTAL | Gravity.BOTTOM));

        updateColors();

        setWillNotDraw(false);

        loadingDrawable = new LoadingDrawable();
        loadingDrawable.setColors(
                Theme.multAlpha(Theme.getColor(Theme.key_listSelector, resourcesProvider), 1.25f),
                Theme.multAlpha(Theme.getColor(Theme.key_listSelector, resourcesProvider), .8f)
        );
        loadingDrawable.setRadiiDp(8);
    }

    private boolean isCurrentProfileV2ChannelOwner() {
        return profileV2Owner != 0 && profileV2Owner == UserConfig.getInstance(profileV2Account).getClientUserId();
    }

    private boolean isRetiredProfileV2ChannelOwner() {
        return profileV2Header != null && !isCurrentProfileV2ChannelOwner();
    }

    @Override
    public int getImportantForAccessibility() {
        // The framework checks ancestor importance during descendant traversal.
        // Resolve the original owner at query time, even before the next draw.
        return isRetiredProfileV2ChannelOwner() ? IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                : super.getImportantForAccessibility();
    }

    @Override
    public void addChildrenForAccessibility(ArrayList<View> outChildren) {
        if (!isRetiredProfileV2ChannelOwner()) super.addChildrenForAccessibility(outChildren);
    }

    @Override
    public boolean onRequestSendAccessibilityEvent(View child, AccessibilityEvent event) {
        return !isRetiredProfileV2ChannelOwner() && super.onRequestSendAccessibilityEvent(child, event);
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (isRetiredProfileV2ChannelOwner()) {
            info.setText(null);
            info.setContentDescription(null);
            info.setVisibleToUser(false);
            info.setEnabled(false);
            info.setClickable(false);
            info.setLongClickable(false);
            info.setFocusable(false);
            for (AccessibilityNodeInfo.AccessibilityAction action : new ArrayList<>(info.getActionList())) {
                info.removeAction(action);
            }
        }
    }

    @Override
    public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent event) {
        if (isRetiredProfileV2ChannelOwner()) {
            event.getText().clear();
            event.setContentDescription(null);
            return false;
        }
        return super.dispatchPopulateAccessibilityEvent(event);
    }

    @Override
    public boolean performAccessibilityAction(int action, Bundle arguments) {
        return !isRetiredProfileV2ChannelOwner() && super.performAccessibilityAction(action, arguments);
    }

    private boolean isCurrentProfileV2ChannelStoryScope(BaseFragment fragment) {
        return isCurrentProfileV2ChannelOwner() && fragment.getCurrentAccount() == profileV2Account
                && UserConfig.selectedAccount == profileV2Account && !fragment.isPaused() && isAttachedToWindow();
    }

    private boolean loading;
    private AnimatedFloat loadingAlpha = new AnimatedFloat(320, CubicBezierInterpolator.EASE_OUT_QUINT);
    private final LoadingDrawable loadingDrawable;

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (profileV2Header != null && !isCurrentProfileV2ChannelOwner()) return;
        super.dispatchDraw(canvas);

        float loading = loadingAlpha.set(this.loading);
        if (loading > 0) {
            loadingDrawable.setAlpha((int) (0xFF * loading));

            AndroidUtilities.rectTmp.set(
                dialogCell.getX() + dp(dialogCell.messagePaddingStart + 6),
                dialogCell.getY() + dp(38),
                dialogCell.getX() + dp(dialogCell.messagePaddingStart + 6) + getWidth() * .5f,
                dialogCell.getY() + dp(38 + 8.33f)
            );
            loadingDrawable.setBounds(AndroidUtilities.rectTmp);
            loadingDrawable.draw(canvas);

            AndroidUtilities.rectTmp.set(
                    dialogCell.getX() + dp(dialogCell.messagePaddingStart + 6),
                    dialogCell.getY() + dp(38 + 18),
                    dialogCell.getX() + dp(dialogCell.messagePaddingStart + 6) + getWidth() * .36f,
                    dialogCell.getY() + dp(38 + 18 + 8.33f)
            );
            loadingDrawable.setBounds(AndroidUtilities.rectTmp);
            loadingDrawable.draw(canvas);

            AndroidUtilities.rectTmp.set(
                    dialogCell.getX() + dialogCell.getWidth() - dp(16) - dp(43),
                    dialogCell.getY() + dp(12),
                    dialogCell.getX() + dialogCell.getWidth() - dp(16),
                    dialogCell.getY() + dp(12 + 8.33f)
            );
            loadingDrawable.setBounds(AndroidUtilities.rectTmp);
            loadingDrawable.draw(canvas);

            invalidate();
        }
    }

    @Override
    protected boolean verifyDrawable(@NonNull Drawable who) {
        return loadingDrawable == who || super.verifyDrawable(who);
    }

    private boolean set = false;
    public void set(TLGen_Chat channel, ArrayList<MessageObject> messageObjects) {
        if (profileV2Header != null) {
            if (!isCurrentProfileV2ChannelOwner()) channel = null;
            if (channel == null) {
                // A recycled holder must not display the former channel while
                // its new viewed-account channel cache is missing.
                dialogCell.setVisibility(INVISIBLE);
                profileV2Header.setSubscribersShown(false);
                dialogCell.setDialog(0, null, null, 0, false, false);
                subscribersView.setText("", false);
                loading = false;
                loadingAlpha.set(false, true);
                invalidate();
                return;
            }
            dialogCell.setVisibility(VISIBLE);
        }
        final boolean animated = set;
        final boolean subscribersShown = profileV2Header != null
                ? channel != null && channel.participants_count > 0
                : channel == null || channel.participants_count > 0;
        if (profileV2Header != null) {
            final String title = LocaleController.getString(R.string.ProfileChannel);
            if (!TextUtils.equals(headerView.getText(), title)) headerView.setText(title);
            profileV2Header.setSubscribersShown(subscribersShown);
            if (!subscribersShown) subscribersView.setText("", false);
        }
        subscribersView.cancelAnimation();
        subscribersView.setPivotX(profileV2Header != null && !LocaleController.isRTL ? subscribersView.getWidth() : 0);
        if (animated) {
            subscribersView.animate().alpha(subscribersShown ? 1f : 0f).scaleX(subscribersShown ? 1f : .8f).scaleY(subscribersShown ? 1f : .8f).setDuration(420).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
        } else {
            subscribersView.setAlpha(subscribersShown ? 1f : 0f);
            subscribersView.setScaleX(subscribersShown ? 1f : 0f);
            subscribersView.setScaleY(subscribersShown ? 1f : 0f);
        }

        if (channel != null) {
            int[] result = new int[1];
            boolean ignoreShort = AndroidUtilities.isAccessibilityScreenReaderEnabled();
            String shortNumber = ignoreShort ? String.valueOf(result[0] = channel.participants_count) : LocaleController.formatShortNumber(channel.participants_count, result);
            subscribersView.setText(LocaleController.formatPluralString("Subscribers", result[0]).replace(String.format("%d", result[0]), shortNumber), true);
            if (profileV2Header != null) profileV2Header.requestLayout();

            if (loading = (messageObjects == null || messageObjects.isEmpty())) {
                if (profileV2Header != null) {
                    // Clear the former album/thumbnail identity on an empty rebind.
                    dialogCell.setDialog(-channel.id, null, null, 0, false, animated);
                } else {
                    dialogCell.setDialog(-channel.id, null, 0, false, animated);
                }
            } else {
                final MessageObject lastMessage = messageObjects.get(messageObjects.size() - 1);
                dialogCell.setDialog(-channel.id, lastMessage, messageObjects, lastMessage.messageOwner.date, false, animated);
            }
        }

        if (!animated) {
            loadingAlpha.set(loading, true);
        }
        invalidate();

        set = true;
    }


    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (profileV2Header == null) {
            super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(dp(102), MeasureSpec.EXACTLY));
            return;
        }
        // Measure the actual native DialogCell (including three-line mode)
        // so it cannot overlap the title when its height changes.
        final int width = MeasureSpec.getSize(widthMeasureSpec);
        final int rowWidth = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY);
        final int naturalHeight = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        profileV2Header.measure(rowWidth, naturalHeight);
        dialogCell.measure(rowWidth, naturalHeight);
        setMeasuredDimension(width, profileV2Header.getMeasuredHeight()
                + dialogCell.getMeasuredHeight() + dp(8));
    }


    public static class ChannelMessageFetcher {

        public final int currentAccount;
        public boolean loading, loaded, error;
        public ArrayList<MessageObject> messageObjects = new ArrayList<>();

        public ChannelMessageFetcher(int currentAccount) {
            this.currentAccount = currentAccount;
        }

        private int searchId;
        public long channel_id;
        public int message_id;

        public void fetch(TLGen_UserFull userInfo) {
            if (userInfo == null || (userInfo.flags2 & 64) == 0) {
                searchId++;
                loaded = true;
                messageObjects.clear();
                done(false);
                return;
            }
            fetch(userInfo.personal_channel_id, userInfo.personal_channel_message);
        }

        public void fetch(long channel_id, int message_id) {
            if (loaded || loading) {
                if (this.channel_id != channel_id || this.message_id != message_id) {
                    loaded = false;
                    messageObjects.clear();
                } else {
                    return;
                }
            }
            final int thisSearchId = ++this.searchId;
            loading = true;

            this.channel_id = channel_id;
            this.message_id = message_id;

            final long selfId = UserConfig.getInstance(currentAccount).getClientUserId();
            MessagesStorage storage = MessagesStorage.getInstance(currentAccount);
            storage.getStorageQueue().postRunnable(() -> {
                ArrayList<TLRPC.Message> messages = new ArrayList<>();
                ArrayList<TLGen_User> users = new ArrayList<>();
                ArrayList<TLGen_Chat> chats = new ArrayList<>();
                SQLiteCursor cursor = null;
                try {
                    if (message_id <= 0) {
                        cursor = storage.getDatabase().queryFinalized("SELECT data, mid FROM messages_v2 WHERE uid = ? ORDER BY mid DESC LIMIT 10", -channel_id);
                    } else {
                        cursor = storage.getDatabase().queryFinalized("SELECT data, mid FROM messages_v2 WHERE uid = ? AND mid <= ? ORDER BY mid DESC LIMIT 10", -channel_id, message_id);
                    }
                    ArrayList<Long> usersToLoad = new ArrayList<>();
                    ArrayList<Long> chatsToLoad = new ArrayList<>();
                    while (cursor.next()) {
                        NativeByteBuffer data = cursor.byteBufferValue(0);
                        if (data != null) {
                            final TLRPC.Message message = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
                            message.readAttachPath(data, selfId);
                            data.reuse();
                            message.id = cursor.intValue(1);
                            message.dialog_id = -channel_id;
                            MessagesStorage.addUsersAndChatsFromMessage(message, usersToLoad, chatsToLoad, null);
                            messages.add(message);
                        }
                    }
                    cursor.dispose();

                    if (!messages.isEmpty()) {
                        if (!usersToLoad.isEmpty()) {
                            storage.getUsersInternal(usersToLoad, users);
                        }
                        if (!chatsToLoad.isEmpty()) {
                            storage.getChatsInternal(TextUtils.join(",", chatsToLoad), chats);
                        }
                    }
                } catch (Exception e) {
                    FileLog.e(e);
                } finally {
                    if (cursor != null) {
                        cursor.dispose();
                    }
                }
                AndroidUtilities.runOnUIThread(() -> {
                    if (thisSearchId != searchId) return;
                    if (!messages.isEmpty()) {
                        messageObjects.clear();
                        Collections.sort(messages, Comparator.comparingInt(msg -> msg.id));
                        final TLRPC.Message lastMessage = messages.get(messages.size() - 1);
                        final long grouped_id = lastMessage.grouped_id;
                        if (grouped_id != 0) {
                            for (TLRPC.Message message : messages) {
                                if (message.grouped_id == grouped_id) {
                                    messageObjects.add(new MessageObject(currentAccount, message, false, true));
                                }
                            }
                        } else {
                            messageObjects.add(new MessageObject(currentAccount, lastMessage, false, true));
                        }

                        if (!messageObjects.isEmpty()) {
                            done(false);
                            return;
                        }
                    }

                    final TLMethod_channels_getMessages req = new TLMethod_channels_getMessages();
                    req.channel = MessagesController.getInstance(currentAccount).getInputChannel(channel_id);
                    for (int i = 10; i >= 0; --i) {
                        final int id = message_id - i;
                        if (id >= 0)
                            req.id.add(MessagesController.getInputMessage(id));
                    }
                    ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, err) -> AndroidUtilities.runOnUIThread(() -> {
                        if (response instanceof TLGen_messages_Messages) {
                            final TLGen_messages_Messages res = (TLGen_messages_Messages) response;
                            MessagesController.getInstance(currentAccount).putUsers(res.users, false);
                            MessagesController.getInstance(currentAccount).putChats(res.chats, false);
                            storage.putUsersAndChats(res.users, res.chats, true, true);
                            storage.putMessages(res, -channel_id, MessagesController.LOAD_AROUND_MESSAGE, 0, false, 0, 0);

                            if (thisSearchId != searchId) return;

                            if (!res.messages.isEmpty()) {
                                messageObjects.clear();
                                Collections.sort(messages, Comparator.comparingInt(msg -> msg.id));
                                final TLRPC.Message lastMessage = res.messages.get(res.messages.size() - 1);
                                final long grouped_id = lastMessage.grouped_id;
                                if (grouped_id != 0) {
                                    for (TLRPC.Message message : res.messages) {
                                        if (message.grouped_id == grouped_id) {
                                            messageObjects.add(new MessageObject(currentAccount, message, false, true));
                                        }
                                    }
                                } else {
                                    messageObjects.add(new MessageObject(currentAccount, lastMessage, false, true));
                                }

                                if (!messageObjects.isEmpty()) {
                                    done(false);
                                }
                            }
                        } else {
                            if (thisSearchId != searchId) return;
                            done(true);
                        }
                    }));
                });
            });
        }

        private ArrayList<Runnable> callbacks = new ArrayList<>();

        public void subscribe(Runnable callback) {
            if (loaded) {
                callback.run();
            } else {
                callbacks.add(callback);
            }
        }

        private void done(boolean error) {
            loading = false;
            loaded = true;
            this.error = error;
            for (Runnable callback : callbacks) callback.run();
            callbacks.clear();
        }
    }

    public int processColor(int color) {
        return color;
    }

    @Override
    public void updateColors() {
        final int headerColor = processColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader, resourcesProvider));
        subscribersView.setTextColor(headerColor);
        subscribersView.setBackground(profileV2Header != null ? null
                : Theme.createRoundRectDrawable(dp(9f), dp(9f), Theme.multAlpha(headerColor, .1f)));
        headerView.setTextColor(headerColor);
    }
    @Override
    public void addColorKeys(HashSet<Integer> colors) {
        colors.add(Theme.key_windowBackgroundWhiteBlueHeader);
    }

}
