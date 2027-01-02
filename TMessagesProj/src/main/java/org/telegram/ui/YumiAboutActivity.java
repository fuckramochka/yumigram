package org.telegram.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.browser.Browser;
import org.telegram.messenger.yumigram.update.YumiUpdateManager;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.yumior.YumiorPageDecoration;
import org.telegram.ui.Components.yumior.YumiorStyle;
import org.telegram.ui.Components.yumior.YumiorTokens;

import java.util.ArrayList;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.yumigram.util.YumiLocale.getString;

/** Native client identity and existing project/attribution links. */
public final class YumiAboutActivity extends YumiSettingsPage {
    private static final int SOURCE = 1, ATTRIBUTION = 2, LICENSE = 3;
    private IdentityCard identity;
    private int pageAccount = -1;
    private long pageClient;

    @Override protected CharSequence getTitle() { return getString(R.string.YumiAboutApp); }
    @Override protected boolean useSimpleActionBar() { return true; }
    @Override protected RecyclerListView getListViewForSimpleGlass() { return listView; }
    @Override public boolean isSupportEdgeToEdge() { return true; }

    @Override public View createView(Context context) {
        setHasOwnBackground(true);
        pageAccount = currentAccount;
        pageClient = pageAccount >= 0 && pageAccount < UserConfig.MAX_ACCOUNT_COUNT
                ? UserConfig.getInstance(pageAccount).getClientUserId() : 0;
        identity = new IdentityCard(context, getResourceProvider());
        fragmentView = super.createView(context);
        listView.setSections();
        YumiorPageDecoration.flatten(listView);
        return fragmentView;
    }

    @Override protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asCustom(identity));
        items.add(UItem.asHeader(getString(R.string.YumiOrbitAboutLinks)));
        items.add(UItem.asButton(SOURCE, getString(R.string.YumiOrbitSourceCode)));
        items.add(UItem.asButton(ATTRIBUTION, getString(R.string.YumiExteraGramAttribution)));
        items.add(UItem.asButton(LICENSE, "GPL-2.0"));
    }

    @Override protected void onClick(UItem item, View view, int position, float x, float y) {
        // Only a visible captured account/page can launch one of the fixed public links.
        if (fragmentView == null || !fragmentView.isAttachedToWindow() || isFinished || isFinishing()
                || isPaused() || getParentActivity() == null || getParentActivity().isFinishing()
                || pageAccount < 0 || pageAccount >= UserConfig.MAX_ACCOUNT_COUNT
                || currentAccount != pageAccount || UserConfig.selectedAccount != pageAccount
                || UserConfig.getInstance(pageAccount).getClientUserId() != pageClient) return;
        String url = switch (item.id) {
            case SOURCE -> "https://github.com/" + YumiUpdateManager.GITHUB_REPO;
            case ATTRIBUTION -> "https://github.com/exteraSquad/exteraGram";
            case LICENSE -> "https://www.gnu.org/licenses/old-licenses/gpl-2.0.html";
            default -> null;
        };
        if (url != null) Browser.openUrl(getParentActivity(), url);
    }

    @Override protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    private static final class IdentityCard extends LinearLayout implements Theme.Colorable {
        private final Theme.ResourcesProvider provider;
        private final LinearLayout card, labels;
        private final ImageView mark;
        private final TextView name, version;

        IdentityCard(Context context, Theme.ResourcesProvider provider) {
            super(context);
            this.provider = provider;
            setOrientation(VERTICAL);
            setPaddingRelative(dp(16), 0, dp(16), dp(8));
            card = new LinearLayout(context);
            card.setOrientation(HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(16), dp(16), dp(16), dp(16));
            mark = new ImageView(context);
            mark.setImageResource(R.drawable.yumior_tide_mark);
            mark.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            card.addView(mark, dp(44), dp(44));

            labels = new LinearLayout(context);
            labels.setOrientation(VERTICAL);
            name = new TextView(context);
            name.setText("Yumigram");
            version = new TextView(context);
            version.setText(YumiUpdateManager.CURRENT_VERSION);
            version.setPadding(0, dp(3), 0, 0);
            labels.addView(name, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            labels.addView(version, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            card.addView(labels, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            addView(card, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            updateColors();
        }

        @Override public void updateColors() {
            YumiorTokens tokens = YumiorTokens.resolve(provider);
            card.setBackground(YumiorStyle.rounded(tokens.rowSurface, 16));
            mark.setColorFilter(YumiorTokens.ensure(tokens.accent, tokens.rowSurface, 4.5));
            YumiorStyle.text(name, 18, YumiorTokens.ensure(tokens.ink, tokens.rowSurface, 4.5), true);
            YumiorStyle.text(version, 14, YumiorTokens.ensure(tokens.secondaryInk, tokens.rowSurface, 4.5), false);
            boolean rtl = YumiorStyle.isRtl(this);
            card.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            int markIndex = rtl ? 1 : 0;
            if (card.indexOfChild(mark) != markIndex) {
                android.view.ViewGroup.LayoutParams params = mark.getLayoutParams();
                card.removeView(mark);
                card.addView(mark, markIndex, params);
            }
            labels.setPadding(rtl ? 0 : dp(12), 0, rtl ? dp(12) : 0, 0);
            for (TextView label : new TextView[]{name, version}) {
                label.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
                label.setTextDirection(rtl ? View.TEXT_DIRECTION_FIRST_STRONG_RTL : View.TEXT_DIRECTION_FIRST_STRONG_LTR);
            }
        }
    }
}
