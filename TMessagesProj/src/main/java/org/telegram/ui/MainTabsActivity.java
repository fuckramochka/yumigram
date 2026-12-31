package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.lerp;
import static org.telegram.messenger.LocaleController.getString;
import static org.telegram.ui.Components.Premium.LimitReachedBottomSheet.TYPE_ACCOUNTS;

import org.telegram.messenger.FileLog;
import android.animation.Animator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextPaint;
import android.text.style.ReplacementSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityEvent;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.math.MathUtils;
import androidx.core.view.WindowInsetsCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.Emoji;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.ActionBarMenuSubItem;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.EdgeToEdgeSupportMode;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.Bulletin;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.FolderDrawable;
import org.telegram.ui.Components.HintsController;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.Premium.LimitReachedBottomSheet;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.BlurredBackgroundWithFadeDrawable;
import org.telegram.ui.Components.blur3.RenderNodeWithHash;
import org.telegram.ui.Components.blur3.capture.IBlur3Hash;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl;
import org.telegram.utils.glass.GlassEngine;
import org.telegram.utils.glass.GlassSettings;
import org.telegram.utils.glass.source.GlassSourceColor;
import org.telegram.utils.glass.source.GlassSourceRenderNode;
import org.telegram.ui.Components.chat.ViewPositionWatcher;
import org.telegram.ui.Components.glass.GlassTabView;
import org.telegram.ui.Stories.recorder.HintView2;
import org.telegram.ui.Wallet.WalletActivity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Collections;

import me.vkryl.android.animator.BoolAnimator;
import me.vkryl.android.animator.FactorAnimator;

public class MainTabsActivity extends ViewPagerActivity implements NotificationCenter.NotificationCenterDelegate, FactorAnimator.Target {

    public static final int TABS_COUNT = 4;
    /**
     * The first two pages follow the news_feed app config: News, Chats when it lets this user have News; Chats, Contacts
     * when it doesn't. The app starts at Chats either way ({@link #getStartPosition}).
     */
    private int positionChats() {
        return newsTabShown ? 1 : 0;
    }
    private int positionNewsOrContacts() {
        return newsTabShown ? 0 : 1;
    }
    /** Settings, or Calls when the user asked for that tab; with News there is no Calls tab. */
    private static final int POSITION_CALLS_OR_SETTINGS = 2;
    private static final int POSITION_PROFILE = 3;

    private static final int INDEX_CHATS = 0;
    private static final int INDEX_NEWS = 1;
    private static final int INDEX_CONTACTS = 2;
    private static final int INDEX_SETTINGS = 3;
    private static final int INDEX_CALLS = 4;
    private static final int INDEX_PROFILE = 5;

    /** The tabs left to right: News before Chats, Contacts after it (only one of the two is shown). */
    private static final int[] TABS_ORDER = {INDEX_NEWS, INDEX_CHATS, INDEX_CONTACTS, INDEX_SETTINGS, INDEX_CALLS, INDEX_PROFILE};

    private int indexToPosition(int index) {
        switch (index) {
            case INDEX_CHATS: return positionChats();
            case INDEX_NEWS:
            case INDEX_CONTACTS: return positionNewsOrContacts();
            case INDEX_SETTINGS:
            case INDEX_CALLS: return POSITION_CALLS_OR_SETTINGS;
            default: return POSITION_PROFILE;
        }
    }

    /**
     * What the first two pages and the page at {@link #POSITION_CALLS_OR_SETTINGS} are now. Known from the constructor on:
     * {@link #prepareDialogsActivity} places Chats before the fragment is created.
     */
    private boolean newsTabShown, callsTabShown;
    /** A News change came while the pager moved: it is applied at the scroll's end. */
    private boolean optionalTabsPending;
    /** Pages of a kind that is no longer theirs: each is dropped once the pager rests on another page, see {@link #checkReplacedFragments}. */
    private final boolean[] replaceFragmentAtPosition = new boolean[TABS_COUNT];

    private static final int ANIMATOR_ID_TABS_VISIBLE = 0;
    private final BoolAnimator animatorTabsVisible = new BoolAnimator(ANIMATOR_ID_TABS_VISIBLE,
        this, CubicBezierInterpolator.EASE_OUT_QUINT, org.telegram.messenger.yumigram.style.UiStyleManager.duration(380), true);


    private IUpdateLayout updateLayout;

    private UpdateLayoutWrapper updateLayoutWrapper;
    private FrameLayout tabsViewWrapper;
    private MainTabsLayout tabsView;
    private ImageView pixelComposeButton;
    private YumiMiniPlayerView yumiMiniPlayer;
    private boolean pixelComposeActionAvailable = true;
    private HomeComposition composition;
    private BlurredBackgroundDrawable tabsViewBackground;
    private View fadeView;

    public MainTabsActivity() {
        super();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            iBlur3SourceTabGlass = createTabSource(false);
            iBlur3SourceTabFrosted = createTabSource(true);
        } else {
            iBlur3SourceTabGlass = null;
            iBlur3SourceTabFrosted = null;
        }

        iBlur3SourceColor = new GlassSourceColor();

        // the pages are made by these two, and checkOptionalTabs() keeps them, the tabs and the pages together
        newsTabShown = getMessagesController().newsFeedAllowed();
        callsTabShown = getMessagesController().callsTabShown();

        Bulletin.Delegate delegate = new Bulletin.Delegate() {
            @Override
            public int getBottomOffset(int tag) {
                return navigationBarHeight + dp(DialogsActivity.MAIN_TABS_HEIGHT + DialogsActivity.MAIN_TABS_MARGIN);
            }
        };

        Bulletin.addDelegate(this, delegate);
        Bulletin.addDelegate(contentView, delegate);
    }

    /** The pages under the tabs: an intermediate node over one or two of them, their glass or their frosted glass. */
    @RequiresApi(api = Build.VERSION_CODES.S)
    private GlassSourceRenderNode createTabSource(boolean frosted) {
        final GlassSourceRenderNode source = new GlassSourceRenderNode(null);
        source.setupRenderer(new RenderNodeWithHash.Renderer() {
            @Override
            public void renderNodeCalculateHash(IBlur3Hash hash) {
                hash.add(getThemedColor(Theme.key_windowBackgroundWhite));
                hash.add(SharedConfig.chatBlurEnabled());

                for (int a = 0, N = fragmentsArr.size(); a < N; a++) {
                    final FragmentState state = fragmentsArr.valueAt(a);
                    final BaseFragment fragment = state.fragment;
                    if (fragment.fragmentView == null) {
                        continue;
                    }
                    if (!ViewPositionWatcher.computeRectInParent(fragment.fragmentView, contentView, fragmentPosition)) {
                        continue;
                    }
                    if (fragmentPosition.right <= 0 || fragmentPosition.left >= fragmentView.getMeasuredWidth()) {
                        continue;
                    }

                    if (fragment instanceof TabFragmentDelegate) {
                        TabFragmentDelegate delegate = (TabFragmentDelegate) fragment;
                        final GlassSourceRenderNode pageSource = frosted ? delegate.getFrostedGlassSource() : delegate.getGlassSource();
                        if (pageSource != null) {
                            hash.addF(fragmentPosition.left);
                            hash.addF(fragmentPosition.top);
                            hash.add(fragment.getClassGuid());
                        }
                    }
                }
            }

            @Override
            public void renderNodeUpdateDisplayList(Canvas canvas) {
                final int width = fragmentView.getMeasuredWidth();
                final int height = fragmentView.getMeasuredHeight();

                canvas.drawColor(getThemedColor(Theme.key_windowBackgroundWhite));

                for (int a = 0, N = fragmentsArr.size(); a < N; a++) {
                    final FragmentState state = fragmentsArr.valueAt(a);
                    final BaseFragment fragment = state.fragment;
                    if (fragment.fragmentView == null) {
                        continue;
                    }
                    if (!ViewPositionWatcher.computeRectInParent(fragment.fragmentView, contentView, fragmentPosition)) {
                        continue;
                    }
                    if (fragmentPosition.right <= 0 || fragmentPosition.left >= fragmentView.getMeasuredWidth()) {
                        continue;
                    }

                    if (fragment instanceof TabFragmentDelegate) {
                        TabFragmentDelegate delegate = (TabFragmentDelegate) fragment;
                        final GlassSourceRenderNode pageSource = frosted ? delegate.getFrostedGlassSource() : delegate.getGlassSource();
                        if (pageSource != null) {
                            canvas.save();
                            canvas.translate(fragmentPosition.left, fragmentPosition.top);
                            pageSource.draw(canvas, 0, 0, width, height);
                            canvas.restore();
                        }
                    }
                }
            }
        });
        return source;
    }

    @Override
    protected FrameLayout createContentView(Context context) {
        return new FrameLayout(context) {
            @Override
            protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
                super.onLayout(changed, left, top, right, bottom);
                checkUi_tabsPosition();
                checkUi_fadeView();
                blur3_updateFragmentsGlass();
            }

            @Override
            protected void dispatchDraw(@NonNull Canvas canvas) {
                final int color = getEstBackgroundColor();
                if (insetLeft != 0) {
                    canvas.drawRect(0, 0, insetLeft, getHeight(), Theme.fillingPaint(color));
                }
                if (insetRight != 0) {
                    canvas.drawRect(getWidth() - insetRight, 0, getWidth(), getHeight(), Theme.fillingPaint(color));
                }

                super.dispatchDraw(canvas);
                blur3_invalidateBlur();
                blur3_updateFadeColors();
            }
        };
    }

    @Override
    public void clearViews() {
        // The Pixel compose FAB belongs to the content view hierarchy. A style
        // change rebuilds that hierarchy; keeping this reference makes
        // createPixelComposeButton() mistake the detached view for the new one.
        if (pixelComposeButton != null) {
            pixelComposeButton.setOnClickListener(null);
            pixelComposeButton = null;
        }
        if (yumiMiniPlayer != null) {
            if (dialogsActivity != null) dialogsActivity.setYumiMiniPlayerVisible(false);
            yumiMiniPlayer = null;
        }
        dropSettingsPageForStyleChange();
        super.clearViews();
    }

    private void dropSettingsPageForStyleChange() {
        // ViewPagerActivity clears child views but retains their fragment classes.
        // Only the Settings tab changes its class between Standard and variants.
        FragmentState state = fragmentsArr.get(POSITION_CALLS_OR_SETTINGS);
        if (state == null) return;
        boolean standard = org.telegram.messenger.yumigram.style.UiStyleManager.getCurrent()
                == org.telegram.messenger.yumigram.style.InterfaceStyle.STANDARD_TELEGRAM;
        if ((standard && state.fragment instanceof YumiSettingsActivity)
                || (!standard && state.fragment instanceof SettingsActivity)) {
            dropFragmentAtPosition(POSITION_CALLS_OR_SETTINGS);
        }
    }

    private int getEstBackgroundColor() {
        return ColorUtils.blendARGB(
                getThemedColor(Theme.key_windowBackgroundGray),
                getThemedColor(Theme.key_windowBackgroundWhite),
                viewPager != null ? viewPager.getPositionVisibility(positionChats()) : 1);
    }

    /** The fade over the content behind the tabs; a menu's item lifted out of the content passes under it too. */
    private static class FadeView extends View implements ItemOptions.ScrimOverlay {
        FadeView(Context context) {
            super(context);
        }
    }

    private boolean tabletLayout;
    public void updateLayout() {
        if (viewPager == null || tabsViewWrapper == null || updateLayoutWrapper == null || composition == null) return;
        boolean shouldUseRail = AndroidUtilities.isTablet();
        boolean railOnRight = LocaleController.isRTL;
        composition.updateFormFactor(shouldUseRail);
        if (tabletLayout != shouldUseRail) {
            tabletLayout = shouldUseRail;
            viewPager.setTabletLayout(tabletLayout);
            tabsView.setOrientation(tabletLayout ? android.widget.LinearLayout.VERTICAL : android.widget.LinearLayout.HORIZONTAL);
            FrameLayout.LayoutParams wrapperParams = (FrameLayout.LayoutParams) tabsViewWrapper.getLayoutParams();
            wrapperParams.width = tabletLayout ? dp(88) : LayoutHelper.MATCH_PARENT;
            wrapperParams.height = tabletLayout ? LayoutHelper.MATCH_PARENT : LayoutHelper.WRAP_CONTENT;
            tabsViewWrapper.setLayoutParams(wrapperParams);
            FrameLayout.LayoutParams tabsParams = (FrameLayout.LayoutParams) tabsView.getLayoutParams();
            tabsParams.width = LayoutHelper.MATCH_PARENT;
            tabsParams.height = tabletLayout ? LayoutHelper.MATCH_PARENT : DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS;
            tabsParams.gravity = tabletLayout ? Gravity.FILL : Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            tabsView.setLayoutParams(tabsParams);
            tabsView.setMaxWidth(composition.maxWidth);
        }
        final int updateHeight = updateLayoutWrapper.isUpdateLayoutVisible() ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
        FrameLayout.LayoutParams wrapperParams = (FrameLayout.LayoutParams) tabsViewWrapper.getLayoutParams();
        wrapperParams.gravity = tabletLayout ? HomeComposition.railGravity(railOnRight) : Gravity.BOTTOM;
        wrapperParams.leftMargin = tabletLayout && !railOnRight ? insetLeft : 0;
        wrapperParams.rightMargin = tabletLayout && railOnRight ? insetRight : 0;
        tabsViewWrapper.setLayoutParams(wrapperParams);
        tabsViewWrapper.setPadding(tabletLayout ? 0 : insetLeft,
                tabletLayout ? AndroidUtilities.statusBarHeight + dp(10) : 0,
                tabletLayout ? 0 : insetRight,
                navigationBarHeight + updateHeight + (tabletLayout ? dp(10) : 0));
        FrameLayout.LayoutParams pagerParams = (FrameLayout.LayoutParams) viewPager.getLayoutParams();
        pagerParams.leftMargin = insetLeft + (tabletLayout ? dp(railOnRight ? 6 : 100) : 0);
        pagerParams.rightMargin = insetRight + (tabletLayout ? dp(railOnRight ? 100 : 6) : 0);
        pagerParams.topMargin = tabletLayout ? dp(6) : 0;
        pagerParams.bottomMargin = navigationBarHeight + updateHeight;
        viewPager.setLayoutParams(pagerParams);
        if (yumiMiniPlayer != null) {
            yumiMiniPlayer.setNavigationVisible(!tabletLayout && animatorTabsVisible.getFloatValue() > 0.01f);
            updateYumiMiniPlayerLayout();
        }
        checkUi_fadeView();
        checkUi_tabsPosition();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateLayout();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (yumiMiniPlayer != null) yumiMiniPlayer.refresh();
        blur3_updateColors();
        checkContactsTabBadge();
        checkUnreadCount(true);
        checkOptionalTabs();
        checkReplacedFragments(false);

        showAccountChangeHint();
    }

    private void checkContactsTabBadge() {
        GlassTabView[] currentTabs = tabs;
        if (tabsView == null || currentTabs == null || currentTabs[INDEX_CONTACTS] == null) {
            return;
        }
        if (newsTabShown) {
            currentTabs[INDEX_CONTACTS].setCounter(null, true, false);
            return;
        }
        final boolean hasPermission = ContactsController.hasContactsPermission();
        if (hasPermission) {
            MessagesController.getGlobalNotificationsSettings().edit().putBoolean("askAboutContacts2", true).apply();
        }
        if (UserConfig.getInstance(currentAccount).syncContacts && !hasPermission && MessagesController.getGlobalNotificationsSettings().getBoolean("askAboutContacts2", true)) {
            currentTabs[INDEX_CONTACTS].setCounter("!", true, true);
        } else {
            currentTabs[INDEX_CONTACTS].setCounter(null, true, true);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (accountSwitchHint != null) {
            accountSwitchHint.hide();
        }
    }

    @Override
    public View createView(Context context) {
        super.createView(context);

        boolean standardInterface = org.telegram.messenger.yumigram.style.UiStyleManager.getCurrent()
                == org.telegram.messenger.yumigram.style.InterfaceStyle.STANDARD_TELEGRAM;
        int tabInset = standardInterface ? DialogsActivity.MAIN_TABS_MARGIN + 4
                : org.telegram.messenger.yumigram.style.UiStyleManager.spacing().navigationInset;

        composition = HomeComposition.create(resourceProvider);
        tabletLayout = composition != null && composition.tabletRail;
        viewPager.setTabletLayout(tabletLayout);
        if (composition != null) tabInset = composition.inset;
        tabsView = new MainTabsLayout(context, resourceProvider);
        tabsView.setComposition(composition);
        tabsView.setOrientation(tabletLayout ? android.widget.LinearLayout.VERTICAL : android.widget.LinearLayout.HORIZONTAL);
        tabsView.setClipChildren(false);
        tabsView.setPadding(dp(tabInset), dp(tabInset), dp(tabInset), dp(tabInset));
        tabsView.setMaxWidth(dp(standardInterface ? 328 + DialogsActivity.MAIN_TABS_MARGIN * 2
                : 328 + tabInset * 2));

        if (composition != null) tabsView.setMaxWidth(composition.maxWidth);
        tabs = new GlassTabView[INDEX_PROFILE + 1];
        tabs[INDEX_CHATS] = GlassTabView.createMainTab(context, resourceProvider, GlassTabView.TabAnimation.CHATS, R.string.MainTabsChats);
        tabs[INDEX_NEWS] = GlassTabView.createMainTab(context, resourceProvider, GlassTabView.TabAnimation.NEWS, R.string.NewsTitle);
        tabs[INDEX_CONTACTS] = GlassTabView.createMainTab(context, resourceProvider, GlassTabView.TabAnimation.CONTACTS, R.string.MainTabsContacts);
        tabs[INDEX_SETTINGS] = GlassTabView.createMainTab(context, resourceProvider, GlassTabView.TabAnimation.SETTINGS, R.string.Settings);
        tabs[INDEX_CALLS] = GlassTabView.createMainTab(context, resourceProvider, GlassTabView.TabAnimation.CALLS, R.string.MainTabsCalls);
        tabs[INDEX_PROFILE] = GlassTabView.createAvatar(context, resourceProvider, currentAccount, R.string.MainTabsProfile);
        updateCompositionPageViews();
        tabs[INDEX_CHATS].setOnLongClickListener(this::openFoldersSelector);
        if (composition != null && composition.style == org.telegram.messenger.yumigram.style.InterfaceStyle.YUMI) {
            // Local accelerator for keyboards without a center button that supports long press.
            tabs[INDEX_CHATS].setOnKeyListener((view, keyCode, event) -> {
                if (keyCode != android.view.KeyEvent.KEYCODE_ENTER
                        || !event.hasModifiers(android.view.KeyEvent.META_SHIFT_ON)) return false;
                if (event.getAction() == android.view.KeyEvent.ACTION_UP && !event.isCanceled()) {
                    openFoldersSelector(view);
                }
                return true;
            });
            tabs[INDEX_CHATS].setAccessibilityDelegate(new View.AccessibilityDelegate() {
                @Override
                public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    int longClick = android.view.accessibility.AccessibilityNodeInfo.ACTION_LONG_CLICK;
                    info.removeAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_LONG_CLICK);
                    boolean available = hasUsableSpace(getMessagesController().getDialogFilters());
                    info.setLongClickable(available);
                    if (available) {
                        info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(
                                longClick, getString(R.string.YumiSpacesTitle)));
                    }
                }
            });
        }
        tabs[INDEX_NEWS].setOnLongClickListener(this::openNewsSettings);
        tabs[INDEX_CONTACTS].setOnLongClickListener(this::openContactsSelector);
        tabs[INDEX_CALLS].setOnLongClickListener(this::openCallsSelector);
        tabs[INDEX_PROFILE].setOnLongClickListener(this::openAccountSelector);

        tabsView.addTabToIgnoreClick(tabs[INDEX_CHATS]);
        tabsView.addTabToIgnoreClick(tabs[INDEX_NEWS]);
        tabsView.addTabToIgnoreClick(tabs[INDEX_CONTACTS]);
        tabsView.addTabToIgnoreClick(tabs[INDEX_CALLS]);
        tabsView.addTabToIgnoreClick(tabs[INDEX_PROFILE]);

        for (final int index : TABS_ORDER) {
            final GlassTabView view = tabs[index];

            tabs[index].setOnClickListener(v -> {
                if (viewPager.isManualScrolling() || viewPager.isTouch()) {
                    return;
                }

                final int position = indexToPosition(index); // News moves Chats: the position is the one now

                if (viewPager.getCurrentPosition() == position) {
                    final BaseFragment fragment = getCurrentVisibleFragment();
                    if (fragment instanceof MainTabsActivity.TabFragmentDelegate) {
                        ((MainTabsActivity.TabFragmentDelegate) fragment).onParentScrollToTop();
                    }
                    return;
                }

                selectTab(position, true);
                viewPager.scrollToPosition(position);
            });

            if (composition != null) {
                composition.configure(view);
                if (index == INDEX_SETTINGS && composition.style == org.telegram.messenger.yumigram.style.InterfaceStyle.YUMI) {
                    View hub = composition.createHub(context, this::showYumiActions);
                    tabsView.addView(hub);
                    tabsView.setViewVisible(hub, true, false);
                }
            }
            tabsView.addView(tabs[index]);
            tabsView.setViewVisible(view, true, false);
        }
        checkUi_optionalTabsVisible(false);

        selectTab(viewPager.getCurrentPosition(), false);

        iBlur3SourceColor.setColor(
                org.telegram.messenger.yumigram.style.UiStyleManager.theme(resourceProvider).background);

        final ViewPositionWatcher viewPositionWatcher = new ViewPositionWatcher(contentView);

        boolean useVariantBlur = standardInterface
                || org.telegram.messenger.yumigram.style.UiStyleManager.material().blurEnabled
                && SharedConfig.chatBlurEnabled()
                && org.telegram.messenger.yumigram.style.UiStyleManager.isGlassEffectAllowed();
        BlurredBackgroundDrawableViewFactory iBlur3FactoryGlass = useVariantBlur
                ? new BlurredBackgroundDrawableViewFactory(
                        iBlur3SourceTabGlass != null ? iBlur3SourceTabGlass : iBlur3SourceColor,
                        iBlur3SourceTabFrosted != null ? iBlur3SourceTabFrosted : iBlur3SourceColor,
                        iBlur3SourceColor)
                : new BlurredBackgroundDrawableViewFactory(iBlur3SourceColor);
        iBlur3FactoryGlass.setSourceRootView(viewPositionWatcher, contentView);
        iBlur3FactoryGlass.setLiquidGlassEffectAllowed(standardInterface
                || org.telegram.messenger.yumigram.style.UiStyleManager.isGlassEffectAllowed());

        tabsViewBackground = iBlur3FactoryGlass.create(tabsView, BlurredBackgroundProviderImpl.mainTabs(resourceProvider));
        int dockRadius = standardInterface ? DialogsActivity.MAIN_TABS_HEIGHT / 2
                : org.telegram.messenger.yumigram.style.UiStyleManager.shapes().buttonRadius;
        dockRadius = Math.min(dockRadius, DialogsActivity.MAIN_TABS_HEIGHT / 2);
        tabsViewBackground.setRadius(dp(dockRadius));
        tabsViewBackground.setPadding(standardInterface
                ? dp(DialogsActivity.MAIN_TABS_MARGIN - 0.334f) : dp(tabInset));
        if (composition != null && composition.style == org.telegram.messenger.yumigram.style.InterfaceStyle.MD3_PIXEL) {
            tabsView.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                    resourceProvider, composition.style,
                    org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.NAVIGATION));
        } else {
            if (composition != null) tabsViewBackground.setRadius(dp(composition.style ==
                    org.telegram.messenger.yumigram.style.InterfaceStyle.YUMI ? 21 : 28));
            tabsView.setBackground(tabsViewBackground);
        }

        BlurredBackgroundDrawableViewFactory iBlur3FactoryFade = new BlurredBackgroundDrawableViewFactory(iBlur3SourceColor);
        iBlur3FactoryFade.setSourceRootView(viewPositionWatcher, contentView);

        fadeView = new FadeView(context);
        BlurredBackgroundWithFadeDrawable fadeDrawable = new BlurredBackgroundWithFadeDrawable(iBlur3FactoryFade.create(fadeView, null));
        fadeDrawable.setFadeHeight(dp(60), true);
        fadeView.setBackground(fadeDrawable);

        contentView.addView(fadeView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 0, Gravity.BOTTOM));

        tabsViewWrapper = new FrameLayout(context);
        tabsViewWrapper.setOnClickListener(v -> {});
        tabsViewWrapper.addView(tabsView, tabletLayout
                ? LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL)
                : LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        tabsViewWrapper.setClipToPadding(false);
        if (tabletLayout) {
            tabsViewWrapper.setPadding(0, AndroidUtilities.statusBarHeight + dp(10), 0,
                    navigationBarHeight + dp(10));
        }
        contentView.addView(tabsViewWrapper, tabletLayout
                ? LayoutHelper.createFrame(dp(88), LayoutHelper.MATCH_PARENT, HomeComposition.railGravity(LocaleController.isRTL))
                : LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        if (composition != null && composition.style == org.telegram.messenger.yumigram.style.InterfaceStyle.MD3_PIXEL) {
            createPixelComposeButton(context);
        }
        if (dialogsActivity != null) {
            dialogsActivity.setPixelComposeButtonSuppressed(pixelComposeButton != null);
        }

        updateLayoutWrapper = new UpdateLayoutWrapper(context);
        contentView.addView(updateLayoutWrapper, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        updateLayout = ApplicationLoader.applicationLoaderInstance.takeUpdateLayout(getParentActivity(), updateLayoutWrapper);
        if (updateLayout != null) {
            updateLayout.updateAppUpdateViews(currentAccount, false);
        }

        if (composition != null
                && composition.style == org.telegram.messenger.yumigram.style.InterfaceStyle.YUMI
                && !tabletLayout) {
            yumiMiniPlayer = new YumiMiniPlayerView(context, this, visible -> {
                if (dialogsActivity != null) dialogsActivity.setYumiMiniPlayerVisible(visible);
            });
            contentView.addView(yumiMiniPlayer, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 58,
                    Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 14, 0, 14,
                    DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS + 10));
            yumiMiniPlayer.setPagePosition((viewPager != null ? viewPager.getPositionAnimated() : positionChats()) - positionChats());
            updateYumiMiniPlayerLayout();
        }

        updateLayout();
        updatePixelComposeButton(viewPager != null ? viewPager.getPositionAnimated() : positionChats());
        checkUnreadCount(false);
        return contentView;
    }

    private void createPixelComposeButton(Context context) {
        if (pixelComposeButton != null) return;
        pixelComposeButton = new ImageView(context);
        pixelComposeButton.setImageResource(R.drawable.filled_fab_compose_32);
        pixelComposeButton.setColorFilter(getThemedColor(Theme.key_chats_actionIcon));
        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.OVAL);
        background.setColor(getThemedColor(Theme.key_chats_actionBackground));
        pixelComposeButton.setBackground(new RippleDrawable(
                ColorStateList.valueOf(getThemedColor(Theme.key_chats_actionPressedBackground)),
                background,
                null));
        pixelComposeButton.setElevation(dp(6));
        pixelComposeButton.setScaleType(ImageView.ScaleType.CENTER);
        pixelComposeButton.setContentDescription(getString(R.string.NewMessageTitle));
        pixelComposeButton.setFocusable(true);
        pixelComposeButton.setClickable(true);
        pixelComposeButton.setOnClickListener(v -> {
            if (dialogsActivity != null && !dialogsActivity.performNewMessageAction()) {
                updatePixelComposeButton(viewPager != null ? viewPager.getPositionAnimated() : positionChats());
            }
        });
        pixelComposeButton.setVisibility(View.GONE);
        int composeStartInset = LocaleController.isRTL ? 18 : 0;
        int composeEndInset = LocaleController.isRTL ? 0 : 18;
        contentView.addView(pixelComposeButton, LayoutHelper.createFrame(56, 56,
                Gravity.END | Gravity.BOTTOM, composeStartInset, 0, composeEndInset,
                DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS + 18));

    }

    private void updatePixelComposeButton(float position) {
        if (pixelComposeButton == null) return;
        final float pageFactor = MathUtils.clamp(1f - Math.abs(position - positionChats()), 0f, 1f);
        final float tabsFactor = animatorTabsVisible.getFloatValue();
        final float visibleFactor = pageFactor * tabsFactor * (pixelComposeActionAvailable ? 1f : 0f);
        final boolean reduceMotion = org.telegram.messenger.yumigram.style.UiStyleManager.isReducedMotionEnabled();
        pixelComposeButton.setVisibility(visibleFactor > 0.01f ? View.VISIBLE : View.GONE);
        pixelComposeButton.setAlpha(visibleFactor);
        pixelComposeButton.setScaleX(reduceMotion ? 1f : 0.82f + 0.18f * visibleFactor);
        pixelComposeButton.setScaleY(reduceMotion ? 1f : 0.82f + 0.18f * visibleFactor);
        pixelComposeButton.setTranslationY(reduceMotion ? 0f : dp(18) * (1f - visibleFactor));
        pixelComposeButton.setClickable(visibleFactor > 0.95f);
    }

    private void updateYumiMiniPlayerLayout() {
        if (yumiMiniPlayer == null || yumiMiniPlayer.getLayoutParams() == null) return;
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) yumiMiniPlayer.getLayoutParams();
        boolean updateVisible = updateLayoutWrapper != null && updateLayoutWrapper.isUpdateLayoutVisible();
        int updateHeight = updateVisible ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
        int bottom = navigationBarHeight + updateHeight
                + dp(DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS + 10);
        if (params.bottomMargin != bottom) {
            params.bottomMargin = bottom;
            yumiMiniPlayer.setLayoutParams(params);
        }
    }

    private void checkUnreadCount(boolean animated) {
        if (tabsView == null) {
            return;
        }

        final int unreadCount = MessagesStorage.getInstance(currentAccount).getMainUnreadCount();
        if (unreadCount > 0) {
            final String unreadCountFmt = LocaleController.formatNumber(unreadCount, ',');
            tabs[INDEX_CHATS].setCounter(unreadCountFmt, false, animated);
        } else {
            tabs[INDEX_CHATS].setCounter(null, false, animated);
        }
    }

    public boolean openContactsSelector(View anchor) {
        if (getContext() == null || getParentActivity() == null) return false;
        final ItemOptions o = ItemOptions.makeOptions(this, anchor);
        o.add(R.drawable.msg_contact_add, getString(R.string.NewContact), () -> {
            new NewContactBottomSheet(this, getContext()).show();
        });
        o.add(R.drawable.msg_calls, getString(R.string.VoipChatRecentCalls), () -> {
            Bundle args = new Bundle();
            args.putBoolean("needFinishFragment", false);
            presentFragment(new CallLogActivity(args));
        });
        o.setBlur(true);
        o.translate(0, -dp(4));
        o.setGravity(Gravity.LEFT);
        final ShapeDrawable bg = Theme.createRoundRectDrawable(dp(28), getThemedColor(Theme.key_windowBackgroundWhite));
        bg.getPaint().setShadowLayer(dp(6), 0, dp(1), Theme.multAlpha(0xFF000000, 0.15f));
        o.setScrimViewBackground(bg);
        o.show();
        return true;
    }

    /** [NEWS-SETTINGS] A long press on News opens its settings, through the feed when it is open (it follows a change). */
    private boolean openNewsSettings(View anchor) {
        if (getContext() == null || getParentActivity() == null || !newsTabShown) return false;
        for (int a = 0, N = fragmentsArr.size(); a < N; a++) {
            final BaseFragment fragment = fragmentsArr.valueAt(a).fragment;
            if (fragment instanceof NewsActivity) {
                ((NewsActivity) fragment).openNewsSettings();
                return true;
            }
        }
        presentFragment(new NewsSettingsActivity(null));
        return true;
    }

    public boolean openCallsSelector(View anchor) {
        if (getContext() == null || getParentActivity() == null) return false;
        final ItemOptions o = ItemOptions.makeOptions(this, anchor);
        o.add(R.drawable.menu_call_create, getString(R.string.GroupCallCreate2), () -> CallLogActivity.openCreateCall(this));
        o.add(R.drawable.msg_archive_hide, getString(R.string.HideCallTab), () -> {
            getUserConfig().setShowCallsTab(false);
            NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.callTabsVisibleToggled);
        });
        o.setBlur(true);
        o.translate(0, -dp(4));
        final ShapeDrawable bg = Theme.createRoundRectDrawable(dp(28), getThemedColor(Theme.key_windowBackgroundWhite));
        bg.getPaint().setShadowLayer(dp(6), 0, dp(1), Theme.multAlpha(0xFF000000, 0.15f));
        o.setScrimViewBackground(bg);
        o.show();
        return true;
    }

    private Integer pendingFolderId;
    private org.telegram.messenger.yumigram.style.YumiSpaceNavigation.Owner pendingSpaceOwner;

    private boolean hasUsableSpace(ArrayList<MessagesController.DialogFilter> filters) {
        if (filters == null || UserConfig.selectedAccount != currentAccount
                || UserConfig.getInstance(currentAccount).getClientUserId() <= 0) return false;
        for (MessagesController.DialogFilter folder : filters) {
            if (!folder.isDefault() && !folder.locked
                    && org.telegram.messenger.yumigram.style.YumiSpaceLabels.isVisible(currentAccount, folder.id)) {
                return true;
            }
        }
        return false;
    }

    private boolean openFoldersSelector(View anchor) {
        if (getContext() == null || getParentActivity() == null) return false;
        final ArrayList<MessagesController.DialogFilter> filters = getMessagesController().getDialogFilters();
        boolean yumiSpaces = org.telegram.messenger.yumigram.style.UiStyleManager.getCurrent()
                == org.telegram.messenger.yumigram.style.InterfaceStyle.YUMI;
        if (filters == null || filters.isEmpty() || !yumiSpaces && filters.size() <= 1) return false;

        int[] orderedFilterIndices = yumiSpaces
                ? org.telegram.messenger.yumigram.style.YumiSpaceOrder.orderedIndices(currentAccount, filters)
                : null;
        org.telegram.messenger.yumigram.style.YumiSpaceNavigation.Owner spaceOwner = yumiSpaces
                ? new org.telegram.messenger.yumigram.style.YumiSpaceNavigation.Owner(
                        currentAccount, UserConfig.getInstance(currentAccount).getClientUserId()) : null;
        if (yumiSpaces && !hasUsableSpace(filters)) return false;
        final ItemOptions o = ItemOptions.makeOptions(this, anchor);
        final int displayedSpaceId = yumiSpaces && dialogsActivity != null ? dialogsActivity.getDisplayedSpaceId() : -1;
        for (int position = 0; position < filters.size(); position++) {
            int i = orderedFilterIndices == null ? position : orderedFilterIndices[position];
            final MessagesController.DialogFilter folder = filters.get(i);
            if (yumiSpaces && !folder.isDefault()
                    && (folder.locked || !org.telegram.messenger.yumigram.style.YumiSpaceLabels.isVisible(currentAccount, folder.id))) {
                continue;
            }
            final ActionBarMenuSubItem folderItem = new ActionBarMenuSubItem(getParentActivity(), 2, false, false, getResourceProvider());
            folderItem.setPadding(dp(18), 0, dp(18), 0);
            CharSequence title = folder.isDefault() ? getString(R.string.FilterAllChats) : folder.name;
            boolean customTitle = false;
            if (yumiSpaces && !folder.isDefault()) {
                title = org.telegram.messenger.yumigram.style.YumiSpaceLabels.get(currentAccount, folder.id, folder.name);
                String icon = org.telegram.messenger.yumigram.style.YumiSpaceIcons.get(currentAccount, folder.id);
                if (!icon.isEmpty()) {
                    title = icon + " " + title;
                    customTitle = true;
                }
                if (org.telegram.messenger.yumigram.style.YumiSpaceLabels.hasOverride(currentAccount, folder.id)) {
                    customTitle = true;
                }
            }
            title = Emoji.replaceEmoji(title, folderItem.getTextView().getPaint().getFontMetricsInt(), false);
            if (!folder.isDefault() && !customTitle) {
                title = MessageObject.replaceAnimatedEmoji(title, folder.entities, folderItem.getTextView().getPaint().getFontMetricsInt());
            }
            final int unreadCount = folder.isDefault()
                    ? MessagesStorage.getInstance(currentAccount).getMainUnreadCount()
                    : folder.unreadCount;
            final CharSequence spokenTitle = title;
            if (unreadCount > 0) {
                final SpannableStringBuilder titleWithCounter = new SpannableStringBuilder(title);
                final int counterStart = titleWithCounter.length();
                titleWithCounter.append(String.valueOf(unreadCount));
                titleWithCounter.setSpan(
                        new FolderCounterSpan(unreadCount, hasUnmutedUnreadDialogs(folder)),
                        counterStart,
                        titleWithCounter.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                );
                title = titleWithCounter;
                folderItem.setContentDescription(
                        TextUtils.concat(
                                yumiSpaces ? spokenTitle : title,
                                "\n",
                                LocaleController.formatPluralString("AccDescrUnreadCount", unreadCount)
                        )
                );
            }
            folderItem.setEmojiCacheType(folder.title_noanimate || customTitle
                    ? AnimatedEmojiDrawable.CACHE_TYPE_NOANIMATE_FOLDER : AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES);
            final int color = getMessagesController().folderTags ? folder.color : -1;
            folderItem.setTextAndIcon(title, 0, new FolderDrawable(getContext(), R.drawable.msg_folders, color));
            folderItem.getTextView().setEmojiColor(getThemedColor(Theme.key_featuredStickers_addButton));
            folderItem.setMinimumWidth(160);
            if (yumiSpaces) {
                final boolean selected = displayedSpaceId == folder.id
                        || folder.isDefault() && displayedSpaceId == 0;
                folderItem.setFocusable(true);
                folderItem.setContentDescription(unreadCount > 0 ? folderItem.getContentDescription() : spokenTitle);
                folderItem.getTextView().setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                folderItem.setAccessibilityDelegate(new View.AccessibilityDelegate() {
                    @Override
                    public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                        super.onInitializeAccessibilityNodeInfo(host, info);
                        info.setClassName(android.widget.Button.class.getName());
                        info.setSelected(selected);
                    }
                });
            }
            folderItem.setOnClickListener(e -> {
                o.dismiss();
                openFolder(folder.id, spaceOwner);
            });
            o.addView(folderItem, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        }
//        o.setBlur(true);
        boolean mirror = yumiSpaces && LocaleController.isRTL;
        o.translate(dp(mirror ? 8 : -8), -dp(4));
        o.setMaxHeight(dp(400));
        final ShapeDrawable bg = Theme.createRoundRectDrawable(dp(28), getThemedColor(Theme.key_windowBackgroundWhite));
        bg.getPaint().setShadowLayer(dp(6), 0, dp(1), Theme.multAlpha(0xFF000000, 0.15f));
        o.setScrimViewBackground(bg);
        o.setGravity(mirror ? Gravity.RIGHT : Gravity.LEFT);
        o.show();

        return true;
    }

    private boolean hasUnmutedUnreadDialogs(MessagesController.DialogFilter folder) {
        final MessagesController messagesController = getMessagesController();
        final ArrayList<TLGen_Dialog> dialogs = folder.isDefault()
                ? messagesController.getDialogs(0)
                : messagesController.getAllDialogs();
        for (int i = 0; i < dialogs.size(); i++) {
            final TLGen_Dialog dialog = dialogs.get(i);
            if (!folder.isDefault()) {
                long dialogId = dialog.id;
                if (DialogObject.isEncryptedDialog(dialogId)) {
                    final TLRPC.EncryptedChat encryptedChat = messagesController.getEncryptedChat(DialogObject.getEncryptedChatId(dialogId));
                    if (encryptedChat != null) {
                        dialogId = encryptedChat.user_id;
                    }
                }
                if (!folder.includesDialog(getAccountInstance(), dialogId, dialog)) {
                    continue;
                }
            }
            if ((messagesController.getDialogUnreadCount(dialog) > 0 || dialog.unread_mark)
                    && !messagesController.isDialogMuted(dialog.id, 0)) {
                return true;
            }
        }
        return false;
    }

    private class FolderCounterSpan extends ReplacementSpan {

        private static final float HEIGHT_DP = 17.333f;
        private final String count;
        private final boolean hasUnmutedUnreadDialogs;
        private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float counterWidth;

        FolderCounterSpan(int count, boolean hasUnmutedUnreadDialogs) {
            this.count = String.valueOf(count);
            this.hasUnmutedUnreadDialogs = hasUnmutedUnreadDialogs;
            textPaint.setTextSize(AndroidUtilities.dpf2(11));
            textPaint.setTypeface(AndroidUtilities.bold());
            counterWidth = Math.max(dp(HEIGHT_DP - 10), textPaint.measureText(this.count)) + dp(10);
        }

        @Override
        public int getSize(@NonNull Paint paint, CharSequence text, int start, int end, @Nullable Paint.FontMetricsInt fm) {
            return (int) Math.ceil(dp(5) + counterWidth);
        }

        @Override
        public void draw(@NonNull Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, @NonNull Paint paint) {
            final float left = x + dp(5);
            final float centerY = (top + bottom) / 2f + dp(1);
            final float halfHeight = dp(HEIGHT_DP) / 2f;
            backgroundPaint.setColor(getThemedColor(
                hasUnmutedUnreadDialogs ?
                    Theme.key_featuredStickers_addButton :
                    Theme.key_chats_tabUnreadUnactiveBackground
            ));
            textPaint.setColor(getThemedColor(Theme.key_actionBarDefault));
            AndroidUtilities.rectTmp.set(left, centerY - halfHeight, left + counterWidth, centerY + halfHeight);
            canvas.drawRoundRect(AndroidUtilities.rectTmp, halfHeight, halfHeight, backgroundPaint);
            final Paint.FontMetrics fontMetrics = textPaint.getFontMetrics();
            final float baseline = centerY - (fontMetrics.ascent + fontMetrics.descent) / 2f;
            canvas.drawText(count, left + (counterWidth - textPaint.measureText(count)) / 2f, baseline, textPaint);
        }
    }

    private boolean ownsSpaceSelection(org.telegram.messenger.yumigram.style.YumiSpaceNavigation.Owner owner) {
        return owner == null || UserConfig.selectedAccount == currentAccount
                && org.telegram.messenger.yumigram.style.UiStyleManager.getCurrent()
                    == org.telegram.messenger.yumigram.style.InterfaceStyle.YUMI
                && owner.stillOwns(currentAccount, UserConfig.getInstance(currentAccount).getClientUserId());
    }

    private void openFolder(int folderId, org.telegram.messenger.yumigram.style.YumiSpaceNavigation.Owner owner) {
        if (!ownsSpaceSelection(owner)) return;
        if (viewPager.getCurrentPosition() == positionChats() && dialogsActivity != null) {
            dialogsActivity.scrollToFolder(folderId);
        } else {
            if (dialogsActivity == null) {
                prepareDialogsActivity(null);
            }
            pendingFolderId = folderId;
            pendingSpaceOwner = owner;
            selectTab(positionChats(), true);
            viewPager.scrollToPosition(positionChats());
        }
    }

    public boolean openAccountSelector(View button) {
        final ArrayList<Integer> accountNumbers = new ArrayList<>();

        accountNumbers.clear();
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (UserConfig.getInstance(a).isClientActivated()) {
                accountNumbers.add(a);
            }
        }
        Collections.sort(accountNumbers, (o1, o2) -> {
            long l1 = UserConfig.getInstance(o1).loginTime;
            long l2 = UserConfig.getInstance(o2).loginTime;
            if (l1 > l2) {
                return 1;
            } else if (l1 < l2) {
                return -1;
            }
            return 0;
        });

        ItemOptions o = ItemOptions.makeOptions(this, button);
        if (UserConfig.getActivatedAccountsCount() < UserConfig.MAX_ACCOUNT_COUNT) {
            o.add(R.drawable.msg_addbot, getString(R.string.AddAccount), () -> {
                int freeAccounts = 0;
                Integer availableAccount = null;
                for (int a = UserConfig.MAX_ACCOUNT_COUNT - 1; a >= 0; a--) {
                    if (!UserConfig.getInstance(a).isClientActivated()) {
                        freeAccounts++;
                        if (availableAccount == null) {
                            availableAccount = a;
                        }
                    }
                }
                if (!UserConfig.hasPremiumOnAccounts()) {
                    freeAccounts -= (UserConfig.MAX_ACCOUNT_COUNT - UserConfig.MAX_ACCOUNT_DEFAULT_COUNT);
                }
                if (freeAccounts > 0 && availableAccount != null) {
                    presentFragment(new LoginActivity(availableAccount));
                } else if (!UserConfig.hasPremiumOnAccounts()) {
                    showDialog(new LimitReachedBottomSheet(this, getContext(), TYPE_ACCOUNTS, currentAccount, null));
                }
            });
        }

        if (BuildConfig.DEBUG_PRIVATE_VERSION) {
            o.add(R.drawable.menu_download_round, "Dump Canvas", () -> AndroidUtilities.runOnUIThread(this::dumpCanvas, 1000));
            o.add(R.drawable.menu_feature_paid, "Test", () -> presentFragment(new NestedRecyclerCoordinatorTestActivity()));
        }

        if (accountNumbers.size() > 0) {
            if (o.getItemsCount() > 0) o.addGap();
            for (int acc : accountNumbers) {
                final int account = acc;
                final View btn = accountView(acc, currentAccount == acc);
                btn.setOnClickListener(v -> {
                    if (currentAccount == account) return;
                    o.dismiss();
                    if (LaunchActivity.instance != null) {
                        LaunchActivity.instance.switchToAccount(account, true);
                    }
                });
                o.addView(btn, LayoutHelper.createLinear(230, 48));
            }
        }

        o.setBlur(true);
        o.translate(0, -dp(4));
        final ShapeDrawable bg = Theme.createRoundRectDrawable(dp(28), getThemedColor(Theme.key_windowBackgroundWhite));
        bg.getPaint().setShadowLayer(dp(6), 0, dp(1), Theme.multAlpha(0xFF000000, 0.15f));
        o.setScrimViewBackground(bg);
        o.show();

        HintsController.Hint.AccountSwitchHint.doNotShowAgain();

        return true;
    }

    public LinearLayout accountView(int account, boolean selected) {
        final LinearLayout btn = new LinearLayout(getContext());
        btn.setOrientation(LinearLayout.HORIZONTAL);
        ThemeBind.selectorBackground(btn, Theme.createRadSelectorDrawable(getThemedColor(Theme.key_listSelector), 0, 0), null, ThemeBind.of(Theme.key_listSelector), getResourceProvider());

        final TLGen_User user = UserConfig.getInstance(account).getCurrentUser();

        final AvatarDrawable avatarDrawable = new AvatarDrawable();
        avatarDrawable.setInfo(user);

        final FrameLayout avatarContainer = new FrameLayout(getContext()) {
            private final Paint selectedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override
            protected void dispatchDraw(@NonNull Canvas canvas) {
                if (selected) {
                    selectedPaint.setStyle(Paint.Style.STROKE);
                    selectedPaint.setStrokeWidth(dp(1.33f));
                    selectedPaint.setColor(getThemedColor(Theme.key_featuredStickers_addButton));
                    canvas.drawCircle(getWidth() / 2.0f, getHeight() / 2.0f, dp(16), selectedPaint);
                }
                super.dispatchDraw(canvas);
            }
        };
        btn.addView(avatarContainer, LayoutHelper.createLinear(34, 34, Gravity.CENTER_VERTICAL, 12, 0, 0, 0));

        final BackupImageView avatarView = new BackupImageView(getContext());
        if (selected) {
            avatarView.setScaleX(0.833f);
            avatarView.setScaleY(0.833f);
        }
        avatarView.setRoundRadius(dp(16));
        avatarView.getImageReceiver().setCurrentAccount(account);
        avatarView.setForUserOrChat(user, avatarDrawable);
        avatarContainer.addView(avatarView, LayoutHelper.createLinear(32, 32, Gravity.CENTER, 1, 1, 1, 1));

        final TextView textView = new TextView(getContext());
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        ThemeBind.textColor(textView, Theme.key_dialogTextBlack, getResourceProvider());
        textView.setText(UserObject.getUserName(user));
        textView.setMaxLines(2);
        textView.setEllipsize(TextUtils.TruncateAt.END);
        btn.addView(textView, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, Gravity.CENTER_VERTICAL, 13, 0, 14, 0));

        return btn;
    }

    @Override
    protected void onViewPagerScrollEnd() {
        if (tabsView != null) {
            selectTab(viewPager.getCurrentPosition(), true);
            setGestureSelectedOverride(0, false);
        }
        blur3_invalidateBlur();

        if (viewPager != null) {
            final int currentPosition = viewPager.getCurrentPosition();
            updatePixelComposeButton(currentPosition);
            if (yumiMiniPlayer != null) yumiMiniPlayer.setPagePosition(currentPosition - positionChats());
            checkReplacedFragments(true);
            if (currentPosition != POSITION_PROFILE) {
                dropFragmentAtPosition(POSITION_PROFILE);
            }
            if (pendingFolderId != null && currentPosition == positionChats() && dialogsActivity != null) {
                if (ownsSpaceSelection(pendingSpaceOwner)) dialogsActivity.scrollToFolder(pendingFolderId);
                pendingFolderId = null;
                pendingSpaceOwner = null;
            }
        }
        if (optionalTabsPending) {
            // the pager is still ending its scroll: the pages swap after that
            optionalTabsPending = false;
            AndroidUtilities.runOnUIThread(this::checkOptionalTabs);
        }
    }

    @Override
    protected void onViewPagerTabAnimationUpdate(boolean manual) {
        final boolean isDragByGesture = !manual;

        if (tabsView != null) {
            final float position = viewPager.getPositionAnimated();
            if (composition != null) composition.page = position;
            updatePixelComposeButton(position);
            if (yumiMiniPlayer != null) yumiMiniPlayer.setPagePosition(position - positionChats());
            setGestureSelectedOverride(position, isDragByGesture);
            if (isDragByGesture) {
                selectTab(Math.round(position), true);
            }
        }

        checkUi_fadeView();
        blur3_invalidateBlur();
        contentView.invalidate();
    }


    @Override
    protected int getFragmentsCount() {
        return TABS_COUNT;
    }

    @Override
    protected int getStartPosition() {
        return positionChats();
    }

    private DialogsActivity dialogsActivity;

    @Override
    public boolean onBackPressed(boolean invoked) {
        final boolean result = super.onBackPressed(invoked);
        if (result) {
            final int startPosition = getStartPosition();
            if (viewPager.getCurrentPosition() != startPosition) {
                if (invoked) {
                    viewPager.scrollToPosition(startPosition);
                }
                return false;
            }
        }
        return result;
    }

    public DialogsActivity prepareDialogsActivity(Bundle bundle) {
        if (bundle == null) {
            bundle = new Bundle();
        }

        bundle.putBoolean("hasMainTabs", true);
        dialogsActivity = new DialogsActivity(bundle);
        dialogsActivity.setMainTabsActivityController(new MainTabsActivityControllerImpl());
        configureDialogsComposeButton(dialogsActivity);
        if (yumiMiniPlayer != null) dialogsActivity.setYumiMiniPlayerVisible(yumiMiniPlayer.isVisibleOnHome());
        putFragmentAtPosition(positionChats(), dialogsActivity);
        return dialogsActivity;
    }

    @Override
    protected BaseFragment createBaseFragmentAt(int position) {
        if (position == positionNewsOrContacts()) {
            if (newsTabShown) {
                return new NewsActivity();
            }
            Bundle args = new Bundle();
            args.putBoolean("needPhonebook", true);
            args.putBoolean("needFinishFragment", false);
            args.putBoolean("hasMainTabs", true);
            return new ContactsActivity(args);
        } else if (position == POSITION_CALLS_OR_SETTINGS) {
            if (callsTabShown) {
                Bundle args = new Bundle();
                args.putBoolean("needFinishFragment", false);
                args.putBoolean("hasMainTabs", true);
                return new CallLogActivity(args);
            }
            Bundle args = new Bundle();
            args.putBoolean("hasMainTabs", true);
            if (org.telegram.messenger.yumigram.style.UiStyleManager.getCurrent()
                    != org.telegram.messenger.yumigram.style.InterfaceStyle.STANDARD_TELEGRAM) {
                return new YumiSettingsActivity(args);
            }
            return new SettingsActivity(args);
        } else if (position == positionChats()) {
            Bundle args = new Bundle();
            args.putBoolean("hasMainTabs", true);
            dialogsActivity = new DialogsActivity(args);
            dialogsActivity.setMainTabsActivityController(new MainTabsActivityControllerImpl());
            configureDialogsComposeButton(dialogsActivity);
            if (yumiMiniPlayer != null) dialogsActivity.setYumiMiniPlayerVisible(yumiMiniPlayer.isVisibleOnHome());
            return dialogsActivity;
        } else if (position == POSITION_PROFILE) {
            Bundle args = new Bundle();
            args.putLong("user_id", UserConfig.getInstance(currentAccount).getClientUserId());
            args.putBoolean("my_profile", true);
            // args.putBoolean("expandPhoto", true);
            args.putBoolean("hasMainTabs", true);
            return new ProfileActivity(args);
        }
        return null;
    }

    private void configureDialogsComposeButton(DialogsActivity activity) {
        activity.setPixelComposeButtonSuppressed(org.telegram.messenger.yumigram.style.UiStyleManager.getCurrent()
                == org.telegram.messenger.yumigram.style.InterfaceStyle.MD3_PIXEL);
    }

    private void showYumiActions() {
        if (getParentActivity() != null) showDialog(new YumiActionDock(this).build());
    }

    void openYumiComposeAction() {
        DialogsActivity target = dialogsActivity;
        if (target == null || viewPager == null || getParentActivity() == null) return;
        if (target.performNewMessageAction()) return;
        selectTab(positionChats(), true);
        viewPager.scrollToPosition(positionChats());
        AndroidUtilities.runOnUIThread(() -> {
            if (!isPaused && dialogsActivity == target && viewPager != null && getParentActivity() != null
                    && viewPager.getCurrentPosition() == positionChats()) {
                target.performNewMessageAction();
            }
        }, 450L);
    }

    void openYumiSearchAction() {
        DialogsActivity target = dialogsActivity;
        if (target == null || viewPager == null || getParentActivity() == null) return;
        if (target.performSearchAction()) return;
        selectTab(positionChats(), true);
        viewPager.scrollToPosition(positionChats());
        AndroidUtilities.runOnUIThread(() -> {
            if (!isPaused && dialogsActivity == target && viewPager != null && getParentActivity() != null
                    && viewPager.getCurrentPosition() == positionChats()) {
                target.performSearchAction();
            }
        }, 450L);
    }

    /** [NEWS-PREVIEW] A tab (News) hides the tab bar while its preview stands over the blurred screen. */
    public void setTabsVisibleByTab(boolean visible) {
        animatorTabsVisible.setValue(visible, true);
    }

    public DialogsActivity getDialogsActivity() {
        return dialogsActivity;
    }

    /* */

    public GlassTabView[] tabs;

    public void selectTab(int position, boolean animated) {
        if (composition != null && !animated) composition.page = position;
        GlassTabView[] currentTabs = tabs;
        if (currentTabs == null) return;
        for (int a = 0; a < currentTabs.length; a++) {
            GlassTabView tab = currentTabs[a];
            if (tab != null) tab.setSelected(indexToPosition(a) == position, animated);
        }
    }

    public void setGestureSelectedOverride(float animatedPosition, boolean allow) {
        GlassTabView[] currentTabs = tabs;
        if (currentTabs == null) return;
        for (int index = 0; index < currentTabs.length; index++) {
            final int position = indexToPosition(index);
            final float visibility = Math.max(0, 1f - Math.abs(position - animatedPosition));
            GlassTabView tab = currentTabs[index];
            if (tab != null) tab.setGestureSelectedOverride(visibility, allow);
        }
        if (tabsView != null) tabsView.invalidate();
    }


    /* * */

    public interface TabFragmentDelegate {
        default boolean canParentTabsSlide(MotionEvent ev, boolean forward) {
            return false;
        }

        default void onParentScrollToTop() {

        }

        default void onParentTabAppear() {

        }

        default GlassSourceRenderNode getGlassSource() {
            return null;
        }

        default GlassSourceRenderNode getFrostedGlassSource() {
            return null;
        }
    }

    @Override
    protected boolean canScrollForward(MotionEvent ev) {
        return canScrollInternal(ev, true);
    }

    @Override
    protected boolean canScrollBackward(MotionEvent ev) {
        return canScrollInternal(ev, false);
    }

    private boolean canScrollInternal(MotionEvent ev, boolean forward) {
        final BaseFragment fragment = getCurrentVisibleFragment();
        if (fragment instanceof TabFragmentDelegate) {
            final TabFragmentDelegate delegate = (TabFragmentDelegate) fragment;
            return delegate.canParentTabsSlide(ev, forward);

        }

        return false;
    }


    /* * */

    private int navigationBarHeight;
    private int insetLeft;
    private int insetRight;

    @NonNull
    @Override
    protected WindowInsetsCompat onApplyWindowInsets(@NonNull View v, @NonNull WindowInsetsCompat insets) {
        final Insets systemInsets = AndroidUtilities.getDefaultWindowInsets(insets, false);

        insetLeft = systemInsets.left;
        insetRight = systemInsets.right;

        navigationBarHeight = systemInsets.bottom;
        final boolean isUpdateLayoutVisible = updateLayoutWrapper.isUpdateLayoutVisible();
        final int updateLayoutHeight = isUpdateLayoutVisible ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
        updateLayoutWrapper.setPadding(0, 0, 0, navigationBarHeight);

        ViewGroup.MarginLayoutParams lp;
        {
            final int height = tabletLayout ? 0
                    : navigationBarHeight + updateLayoutHeight + dp(DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS);
            lp = (ViewGroup.MarginLayoutParams) fadeView.getLayoutParams();
            if (lp.height != height) {
                lp.height = height;
                fadeView.setLayoutParams(lp);
            }
        }
        {
            int bottomMargin = isUpdateLayoutVisible ? (navigationBarHeight + updateLayoutHeight) : 0;
            lp = (ViewGroup.MarginLayoutParams) viewPager.getLayoutParams();
            boolean railOnRight = org.telegram.messenger.LocaleController.isRTL;
            int leftMargin = systemInsets.left + (tabletLayout ? dp(railOnRight ? 6 : 100) : 0);
            int rightMargin = systemInsets.right + (tabletLayout ? dp(railOnRight ? 100 : 6) : 0);
            int topMargin = tabletLayout ? dp(6) : 0;
            if (lp.bottomMargin != bottomMargin || lp.leftMargin != leftMargin || lp.rightMargin != rightMargin || lp.topMargin != topMargin) {
                lp.leftMargin = leftMargin;
                lp.rightMargin = rightMargin;
                lp.bottomMargin = bottomMargin;
                lp.topMargin = topMargin;
                viewPager.setLayoutParams(lp);
            }
        }

        if (tabletLayout) {
            FrameLayout.LayoutParams railParams = (FrameLayout.LayoutParams) tabsViewWrapper.getLayoutParams();
            railParams.leftMargin = org.telegram.messenger.LocaleController.isRTL ? 0 : systemInsets.left;
            railParams.rightMargin = org.telegram.messenger.LocaleController.isRTL ? systemInsets.right : 0;
            tabsViewWrapper.setLayoutParams(railParams);
            tabsViewWrapper.setPadding(0, AndroidUtilities.statusBarHeight + dp(10), 0,
                    navigationBarHeight + updateLayoutHeight + dp(10));
        } else {
            tabsViewWrapper.setPadding(systemInsets.left, 0, systemInsets.right, navigationBarHeight);
        }
        updateYumiMiniPlayerLayout();

        final WindowInsetsCompat consumed = isUpdateLayoutVisible ?
            insets.inset(0, 0, 0, navigationBarHeight) : insets;

        checkUi_tabsPosition();
        checkUi_fadeView();

        return super.onApplyWindowInsets(v, consumed);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.notificationsCountUpdated || id == NotificationCenter.updateInterfaces) {
            checkUnreadCount(fragmentView != null && fragmentView.isAttachedToWindow());
            if (id == NotificationCenter.updateInterfaces && yumiMiniPlayer != null) yumiMiniPlayer.refresh();
        } else if (id == NotificationCenter.appUpdateLoading) {
            if (updateLayout != null) {
                updateLayout.updateFileProgress(null);
                updateLayout.updateAppUpdateViews(currentAccount, true);
                updateYumiMiniPlayerLayout();
            }
        } else if (id == NotificationCenter.fileLoaded) {
            String path = (String) args[0];
            if (SharedConfig.isAppUpdateAvailable()) {
                String name = FileLoader.getAttachFileName(SharedConfig.pendingAppUpdate.document);
                if (name.equals(path) && updateLayout != null) {
                    updateLayout.updateAppUpdateViews(currentAccount, true);
                }
            }
        } else if (id == NotificationCenter.fileLoadFailed) {
            String path = (String) args[0];
            if (SharedConfig.isAppUpdateAvailable()) {
                String name = FileLoader.getAttachFileName(SharedConfig.pendingAppUpdate.document);
                if (name.equals(path) && updateLayout != null) {
                    updateLayout.updateAppUpdateViews(currentAccount, true);
                }
            }
        } else if (id == NotificationCenter.fileLoadProgressChanged) {
            if (updateLayout != null) {
                updateLayout.updateFileProgress(args);
            }
        } else if (id == NotificationCenter.appUpdateAvailable) {
            if (updateLayout != null && LaunchActivity.instance != null) {
                updateLayout.updateAppUpdateViews(currentAccount, LaunchActivity.instance.getMainFragmentsStackSize() == 1);
                updateYumiMiniPlayerLayout();
            }
        } else if (id == NotificationCenter.needSetDayNightTheme) {
            clearAllHiddenFragments();
            if (yumiMiniPlayer != null) yumiMiniPlayer.refresh();
        } else if (id == NotificationCenter.mainUserInfoChanged) {
            if (tabs != null && tabs[INDEX_PROFILE] != null) {
                tabs[INDEX_PROFILE].updateUserAvatar(currentAccount);
            }
        } else if (id == NotificationCenter.contactsPermissionBadgeCheck) {
            checkContactsTabBadge();
        } else if (id == NotificationCenter.appConfigUpdated || id == NotificationCenter.currentUserPremiumStatusChanged || id == NotificationCenter.callTabsVisibleToggled) {
            checkOptionalTabs(); // news_feed changed (or Premium, for "premium"), or the user's Calls tab
        }
    }

    /** News or Contacts, Calls or Settings: the tabs and their pages follow the news_feed app config and the user's Calls tab setting. */
    private void checkOptionalTabs() {
        final boolean news = getMessagesController().newsFeedAllowed();
        final boolean calls = getMessagesController().callsTabShown();
        final boolean newsChanged = news != newsTabShown, callsChanged = calls != callsTabShown;
        if (!newsChanged && !callsChanged) {
            return;
        }
        if (destroyed) {
            return; // a deferred check after the tabs were closed
        }
        if (newsChanged && fragmentView != null && viewPager != null && (viewPager.isTouch() || viewPager.isManualScrolling())) {
            // News moves Chats between the first and the second page: the pages swap only while the pager rests. A second
            // page left from a drag the pager refused doesn't hold it up: setPosition() removes it.
            optionalTabsPending = true;
            return;
        }
        newsTabShown = news;
        callsTabShown = calls;
        if (newsChanged) {
            // Chats and the page that was News or Contacts change places, each with its fragment (Chats keeps its state
            // and stays on screen if it was); then that page, of the wrong kind now, is replaced as Calls or Settings is.
            swapFragmentPositions(0, 1);
            final boolean replaceFirst = replaceFragmentAtPosition[0];
            replaceFragmentAtPosition[0] = replaceFragmentAtPosition[1];
            replaceFragmentAtPosition[1] = replaceFirst;
            replaceFragmentAtPosition[positionNewsOrContacts()] = true;
        }
        if (callsChanged) replaceFragmentAtPosition[POSITION_CALLS_OR_SETTINGS] = true;
        if (fragmentView != null && tabsView != null) {
            checkUi_optionalTabsVisible(fragmentView.isAttachedToWindow());
            checkContactsTabBadge();
            if (newsChanged) selectTab(viewPager.getCurrentPosition(), false);
        }
        checkReplacedFragments(false);
    }

    /**
     * Drops the pages marked in {@link #replaceFragmentAtPosition}: each is made anew, of its new kind, when it is next opened.
     * A page is never dropped while the pager shows it: the one the pager rests on first gives way to Chats, and while the pager
     * moves (a swipe, or a scroll to a tab, may hold the page as one of its two) the scroll's end comes back here.
     */
    private void checkReplacedFragments(boolean fromScrollEnd) {
        if (fragmentView == null || viewPager == null) {
            // no views: the pager made with them binds the new page
            for (int position = 0; position < replaceFragmentAtPosition.length; position++) {
                if (replaceFragmentAtPosition[position]) {
                    dropFragmentAtPosition(position);
                    replaceFragmentAtPosition[position] = false;
                }
            }
            return;
        }
        if (viewPager.isTouch() || viewPager.isManualScrolling() || viewPager.getViewPages()[1] != null) {
            return;
        }
        final int currentPosition = viewPager.getCurrentPosition();
        for (int position = 0; position < replaceFragmentAtPosition.length; position++) {
            if (!replaceFragmentAtPosition[position]) {
                continue;
            }
            if (currentPosition != position) {
                dropFragmentAtPosition(position);
                replaceFragmentAtPosition[position] = false;
            } else if (fromScrollEnd) {
                // the pager is still ending its scroll: it starts the next one after that
                AndroidUtilities.runOnUIThread(() -> checkReplacedFragments(false));
            } else {
                viewPager.scrollToPosition(positionChats());
                selectTab(positionChats(), true);
            }
        }
    }

    private void updateCompositionPageViews() {
        if (composition == null || tabs == null) return;
        View[][] groups = new View[TABS_COUNT][];
        groups[positionChats()] = new View[]{tabs[INDEX_CHATS]};
        groups[positionNewsOrContacts()] = new View[]{tabs[INDEX_NEWS], tabs[INDEX_CONTACTS]};
        groups[POSITION_CALLS_OR_SETTINGS] = new View[]{tabs[INDEX_SETTINGS], tabs[INDEX_CALLS]};
        groups[POSITION_PROFILE] = new View[]{tabs[INDEX_PROFILE]};
        composition.setPageViews(groups);
    }

    private void checkUi_optionalTabsVisible(boolean animated) {
        GlassTabView[] currentTabs = tabs;
        if (tabsView == null || currentTabs == null) return;
        updateCompositionPageViews();
        if (currentTabs[INDEX_NEWS] != null) tabsView.setViewVisible(currentTabs[INDEX_NEWS], newsTabShown, animated);
        if (currentTabs[INDEX_CONTACTS] != null) tabsView.setViewVisible(currentTabs[INDEX_CONTACTS], !newsTabShown, animated);
        if (currentTabs[INDEX_SETTINGS] != null) tabsView.setViewVisible(currentTabs[INDEX_SETTINGS], !callsTabShown, animated);
        if (currentTabs[INDEX_CALLS] != null) tabsView.setViewVisible(currentTabs[INDEX_CALLS], callsTabShown, animated);
    }

    private NotificationCenter.ObserversGroup observersGroup;

    @Override
    public boolean onFragmentCreate() {
        observersGroup = NotificationCenter.getInstance(currentAccount)
            .createObserversGroup(this)
            .add(NotificationCenter.fileLoaded)
            .add(NotificationCenter.fileLoadProgressChanged)
            .add(NotificationCenter.fileLoadFailed)
            .add(NotificationCenter.notificationsCountUpdated)
            .add(NotificationCenter.updateInterfaces)
            .add(NotificationCenter.mainUserInfoChanged)
            .add(NotificationCenter.contactsPermissionBadgeCheck)
            .add(NotificationCenter.appConfigUpdated)
            .add(NotificationCenter.currentUserPremiumStatusChanged)
            .add(NotificationCenter.callTabsVisibleToggled)
            .addGlobal(NotificationCenter.appUpdateAvailable)
            .addGlobal(NotificationCenter.appUpdateLoading)
            .addGlobal(NotificationCenter.needSetDayNightTheme);

        // newsTabShown and callsTabShown are set in the constructor (Chats may already be placed); a change since then
        // goes through checkOptionalTabs(), which moves the pages with them
        checkOptionalTabs();

        return super.onFragmentCreate();
    }

    private boolean destroyed;

    @Override
    public void onFragmentDestroy() {
        destroyed = true;
        Bulletin.removeDelegate(this);
        Bulletin.removeDelegate(contentView);

        if (observersGroup != null) {
            observersGroup.removeAllObservers();
            observersGroup = null;
        }

        super.onFragmentDestroy();
    }

    @Override
    public void onFactorChanged(int id, float factor, float fraction, FactorAnimator callee) {
        if (id == ANIMATOR_ID_TABS_VISIBLE) {
            checkUi_tabsPosition();
            checkUi_fadeView();
        }
    }

    private void checkUi_fadeView() {
        if (viewPager == null || fadeView == null) {
            return;
        }

        final float animatedPosition = viewPager.getPositionAnimated();
        final float isProfile = 1f - MathUtils.clamp(Math.abs(POSITION_PROFILE - animatedPosition), 0, 1);
        final float hide = 1f - AndroidUtilities.getNavigationBarThirdButtonsFactor(0, 1f, navigationBarHeight);
        float alpha = (1f - isProfile * hide) * animatorTabsVisible.getFloatValue();
        if (tabletLayout) {
            alpha = 0.0f;
        }

        fadeView.setAlpha(alpha);
        fadeView.setTranslationY(isProfile * dp(48));
        fadeView.setVisibility(alpha > 0 ? View.VISIBLE : View.GONE);
    }

    private void checkUi_tabsPosition() {
        final boolean isUpdateLayoutVisible = updateLayoutWrapper.isUpdateLayoutVisible();
        final int updateLayoutHeight = isUpdateLayoutVisible ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
        final int normalY = -(updateLayoutHeight);
        final int hiddenY = normalY + dp(40);

        final float factor = tabletLayout ? 1f : animatorTabsVisible.getFloatValue();
        final float scale = lerp(0.85f, 1f, factor);

        tabsViewWrapper.setTranslationY(tabletLayout ? 0 : lerp(hiddenY, normalY, factor));
        tabsViewWrapper.setTranslationX(0);
        tabsView.setClickable(factor > 0);
        tabsView.setEnabled(factor > 0);
        tabsView.setAlpha(factor);
        tabsView.setVisibility(factor > 0 ? View.VISIBLE : View.GONE);
        if (yumiMiniPlayer != null) yumiMiniPlayer.setNavigationVisible(factor > 0.01f);
        updatePixelComposeButton(viewPager != null ? viewPager.getPositionAnimated() : positionChats());
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        ArrayList<ThemeDescription> themeDescriptions = super.getThemeDescriptions();

        ThemeDescription.ThemeDescriptionDelegate cellDelegate = this::blur3_updateColors;

        return themeDescriptions;
    }

    /* * */

    private class MainTabsActivityControllerImpl implements MainTabsActivityController {
        @Override
        public void setTabsVisible(boolean visible) {
            animatorTabsVisible.setValue(visible, true);
        }

        @Override
        public void setComposeActionAvailable(boolean available) {
            pixelComposeActionAvailable = available;
            updatePixelComposeButton(viewPager != null ? viewPager.getPositionAnimated() : positionChats());
        }
    }


    /* Slide */

    @Override
    public boolean canBeginSlide() {
        final BaseFragment fragment = getCurrentVisibleFragment();
        return fragment != null && fragment.canBeginSlide();
    }

    @Override
    public void onBeginSlide() {
        super.onBeginSlide();
        final BaseFragment fragment = getCurrentVisibleFragment();
        if (fragment != null) {
            fragment.onBeginSlide();
        }
    }

    @Override
    public void onSlideProgress(boolean isOpen, float progress) {
        final BaseFragment fragment = getCurrentVisibleFragment();
        if (fragment != null) {
            fragment.onSlideProgress(isOpen, progress);
        }
    }

    @Override
    public Animator getCustomSlideTransition(boolean topFragment, boolean backAnimation, float distanceToMove) {
        final BaseFragment fragment = getCurrentVisibleFragment();
        return fragment != null ? fragment.getCustomSlideTransition(topFragment, backAnimation, distanceToMove) : null;
    }

    @Override
    public void prepareFragmentToSlide(boolean topFragment, boolean beginSlide) {
        final BaseFragment fragment = getCurrentVisibleFragment();
        if (fragment != null) {
            fragment.prepareFragmentToSlide(topFragment, beginSlide);
        }
    }


    private HintView2 accountSwitchHint;
    private boolean accountSwitchHintShown;

    private void showAccountChangeHint() {
        if (accountSwitchHintShown || UserConfig.getActivatedAccountsCount() < 2) return;

        if (accountSwitchHint == null && HintsController.Hint.AccountSwitchHint.show()) {
            AndroidUtilities.runOnUIThread(() -> {
                if (getContext() == null || tabs == null) return;

                final View v = tabs[INDEX_PROFILE];
                final float translate = (contentView.getWidth() - ((tabsView.getX() + v.getX()) + v.getWidth()) + v.getWidth() / 2f) / AndroidUtilities.density;

                accountSwitchHint = new HintView2(getContext(), HintView2.DIRECTION_BOTTOM);
                accountSwitchHint.setTranslationY(-navigationBarHeight + dp(4));
                accountSwitchHint.setPadding(dp(7.33f), 0, dp(7.33f), 0);
                accountSwitchHint.setMultilineText(false);
                accountSwitchHint.setCloseButton(true);
                accountSwitchHint.setText(getString(R.string.SwitchAccountHint));
                accountSwitchHint.setJoint(1, -translate + 7.33f);
                contentView.addView(accountSwitchHint, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 100, Gravity.BOTTOM | Gravity.FILL_HORIZONTAL, 0, 0, 0, DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS));
                accountSwitchHint.setOnHiddenListener(() -> AndroidUtilities.removeFromParent(accountSwitchHint));
                accountSwitchHint.setDuration(8000);
                accountSwitchHint.show();

                HintsController.Hint.AccountSwitchHint.increment();
            }, 1500);
        }

        accountSwitchHintShown = true;
    }


    /* * */

    private final @NonNull GlassSourceColor iBlur3SourceColor;
    private final @Nullable GlassSourceRenderNode iBlur3SourceTabGlass;
    private final @Nullable GlassSourceRenderNode iBlur3SourceTabFrosted;

    /** The one the tabs draw now; null with the blur off, they are on the color then. */
    @Nullable
    private GlassSourceRenderNode getActiveTabSource() {
        final GlassSettings settings = GlassEngine.getCurrentGlassSettings();
        if (!settings.isBlurEnabled) {
            return null;
        }
        return settings.isLiquidGlassEnabled && Build.VERSION.SDK_INT >= 33 ? iBlur3SourceTabGlass : iBlur3SourceTabFrosted;
    }

    private final RectF fragmentPosition = new RectF();
    private final RectF tabsCapturePosition = new RectF();
    private final Runnable onFragmentGlassCaptured = this::blur3_onFragmentGlassCaptured;

    private void blur3_onFragmentGlassCaptured() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && iBlur3SourceTabGlass != null) {
            iBlur3SourceTabGlass.invalidateRenderer();
            iBlur3SourceTabFrosted.invalidateRenderer();
            blur3_invalidateBlur();
        }
    }

    /** The tabs go to the capture of the page under them: the full width, the place of the shown tabs whatever they do. */
    private void blur3_updateFragmentsGlass() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || iBlur3SourceTabGlass == null || contentView == null) {
            return;
        }

        final int updateLayoutHeight = updateLayoutWrapper != null && updateLayoutWrapper.isUpdateLayoutVisible() ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
        final int bottom = contentView.getHeight() - navigationBarHeight - updateLayoutHeight - dp(DialogsActivity.MAIN_TABS_MARGIN);
        final int top = bottom - dp(DialogsActivity.MAIN_TABS_HEIGHT);

        for (int a = 0, N = fragmentsArr.size(); a < N; a++) {
            final BaseFragment fragment = fragmentsArr.valueAt(a).fragment;
            final View view = fragment.fragmentView;
            if (view == null || view.getWidth() <= 0 || !(fragment instanceof TabFragmentDelegate)) {
                continue;
            }
            if (top >= view.getHeight()) {
                fragment.setParentGlass(null, null);
            } else {
                tabsCapturePosition.set(0, top - dp(1), view.getWidth(), bottom + dp(1));
                fragment.setParentGlass(tabsCapturePosition, onFragmentGlassCaptured);
            }
        }
    }

    private void blur3_invalidateBlur() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || iBlur3SourceTabGlass == null || fragmentView == null) {
            return;
        }

        final int width = fragmentView.getMeasuredWidth();
        final int height = fragmentView.getMeasuredHeight();

        blur3_updateFragmentsGlass();
        final GlassSourceRenderNode source = getActiveTabSource();
        if (source != null) {
            source.setSize(width, height);
            source.updateDisplayListIfNeeded();
        }
    }

    private void blur3_updateFadeColors() {
        iBlur3SourceColor.setColor(getEstBackgroundColor());
        if (fadeView != null) {
            fadeView.invalidate();
        }
    }

    private void blur3_updateColors() {
        blur3_updateFadeColors();
        if (composition != null && composition.style == org.telegram.messenger.yumigram.style.InterfaceStyle.MD3_PIXEL && tabsView != null) {
            tabsView.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                    resourceProvider, composition.style,
                    org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.NAVIGATION));
        }
        if (tabsViewBackground != null) {
            tabsViewBackground.updateColors();
        }
        blur3_invalidateBlur();
        if (fadeView != null) {
            fadeView.invalidate();
        }
        if (tabsView != null) {
            tabsView.invalidate();
        }
        if (tabs != null) {
            for (GlassTabView tabView : tabs) {
                tabView.updateColorsLottie();
            }
        }
    }

    @Override
    public EdgeToEdgeSupportMode getEdgeToEdgeSupportMode() {
        return EdgeToEdgeSupportMode.FULL;
    }

    @Override
    public void onThemeColorsChanged() {
        try {
            super.onThemeColorsChanged();
            blur3_updateColors();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    /** theme editor: colors this page shows (former ThemeDescription keys) */
    @Override
    public void addThemeColorKeys(HashSet<Integer> keys) {
        super.addThemeColorKeys(keys);
        keys.add(Theme.key_dialogBackground);
        keys.add(Theme.key_windowBackgroundWhite);
    }
}
