package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.LinearSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.yumior.YumiorStyle;
import org.telegram.ui.Components.yumior.YumiorControls;
import org.telegram.ui.Components.yumior.YumiorTokens;

import java.util.List;

/**
 * 3D-style Wheel / Carousel Picker BottomSheet.
 * The selected item is prominent, bold, and centered.
 * Items above and below scale down and fade with distance.
 */
public class YumiWheelPickerDialog extends BottomSheet {

    public interface OnItemSelectedListener {
        void onSelected(int index, String value);
    }

    private final Theme.ResourcesProvider tideProvider;
    private final boolean tide;
    private final YumiorTokens tokens;
    private final int rowHeightDp;
    private final List<String> items;
    private int selectedIndex;
    private final OnItemSelectedListener listener;
    private java.util.function.BooleanSupplier selectionAllowed = () -> true;
    private boolean ownedSelection;

    public void setSelectionAllowed(java.util.function.BooleanSupplier allowed) {
        selectionAllowed = allowed;
        ownedSelection = true;
    }

    private RecyclerView recyclerView;
    private WheelAdapter adapter;
    private LinearLayoutManager layoutManager;

    public YumiWheelPickerDialog(
            Context context,
            String title,
            List<String> items,
            int initialIndex,
            OnItemSelectedListener listener
    ) {
        this(context, title, items, initialIndex, null, listener);
    }

    public YumiWheelPickerDialog(Context context, String title, List<String> items,
                                 int initialIndex, Theme.ResourcesProvider provider, OnItemSelectedListener listener) {
        super(context, false, provider);
        tideProvider = provider;
        tide = provider instanceof org.telegram.ui.Components.yumior.YumiorControls;
        tokens = tide ? ((YumiorControls) provider).getTokens() : null;
        final int accent = tide ? tokens.accent : Theme.getColor(tide ? Theme.key_dialogTextBlue2 : Theme.key_featuredStickers_addButton, provider);
        rowHeightDp = tide ? Math.max(48, Math.min(112,
                Math.round(56 * context.getResources().getConfiguration().fontScale))) : 46;
        final int viewportDp = tide ? rowHeightDp * 3 : 174;
        final int paddingDp = (viewportDp - rowHeightDp) / 2;
        this.items = tide ? new java.util.ArrayList<>(items) : items;
        this.selectedIndex = tide && this.items.isEmpty() ? -1 : Math.max(0, Math.min(initialIndex, this.items.size() - 1));
        this.listener = listener;
        if (tide) {
            buildTideList(context, title);
            return;
        }

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, dp(12), 0, dp(16));
        root.setBackgroundColor(tide ? tokens.surface : Theme.getColor(Theme.key_dialogBackground, tideProvider));

        // Drag pill handle
        View pill = new View(context);
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setCornerRadius(dp(3));
        pillBg.setColor(Theme.getColor(Theme.key_sheet_scrollUp, tideProvider));
        pill.setBackground(pillBg);
        root.addView(pill, LayoutHelper.createLinear(36, 4, Gravity.CENTER_HORIZONTAL, 0, 0, 0, 12));

        // Header Title
        TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextSize(tide ? TypedValue.COMPLEX_UNIT_SP : TypedValue.COMPLEX_UNIT_DIP, 19);
        titleView.setTypeface(AndroidUtilities.bold());
        titleView.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, tideProvider));
        titleView.setGravity(tide ? (YumiorStyle.isRtl(root) ? Gravity.RIGHT : Gravity.LEFT) : Gravity.CENTER);
        if (tide) {
            YumiorStyle.text(titleView, YumiorTokens.TITLE_SP, tokens.ink, true);
            if (android.os.Build.VERSION.SDK_INT >= 28) titleView.setAccessibilityHeading(true);
        }
        root.addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 16, 0, 16, 16));

        // Wheel Container with center highlight line
        FrameLayout wheelContainer = new FrameLayout(context);

        // Center selection bar
        View selectionBar = new View(context);
        GradientDrawable barBg = new GradientDrawable();
        barBg.setCornerRadius(dp(tide ? YumiorTokens.PILL_RADIUS_DP : 12));
        barBg.setColor(tide ? tokens.rowSurface : accent & 0x1FFFFFFF);
        barBg.setStroke(dp(1), tide ? tokens.divider : accent);
        selectionBar.setBackground(barBg);
        wheelContainer.addView(selectionBar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, rowHeightDp, Gravity.CENTER, tide ? YumiorTokens.EDGE_DP : 20, 0, tide ? YumiorTokens.EDGE_DP : 20, 0));

        // Recycler List
        recyclerView = new RecyclerView(context);
        layoutManager = new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false);
        recyclerView.setLayoutManager(layoutManager);
        recyclerView.setClipToPadding(false);
        recyclerView.setPadding(0, dp(paddingDp), 0, dp(paddingDp));

        LinearSnapHelper snapHelper = new LinearSnapHelper();
        snapHelper.attachToRecyclerView(recyclerView);

        adapter = new WheelAdapter();
        recyclerView.setAdapter(adapter);

        recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                updateVisualScales();
            }

            @Override
            public void onScrollStateChanged(@NonNull RecyclerView rv, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    View centerView = snapHelper.findSnapView(layoutManager);
                    if (centerView != null) {
                        int pos = layoutManager.getPosition(centerView);
                        if (pos >= 0 && pos < items.size()) {
                            selectedIndex = pos;
                        }
                    }
                    updateVisualScales();
                }
            }
        });

        wheelContainer.addView(recyclerView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, viewportDp));
        root.addView(wheelContainer, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, viewportDp, 0, 0, 0, 16));

        // Confirm Button
        TextView confirmButton = new TextView(context);
        confirmButton.setText(YumiLocale.getString(R.string.OK));
        confirmButton.setTextSize(tide ? TypedValue.COMPLEX_UNIT_SP : TypedValue.COMPLEX_UNIT_DIP, 15);
        confirmButton.setTypeface(AndroidUtilities.bold());
        confirmButton.setTextColor(tide ? org.telegram.ui.Components.yumior.YumiorTokens.ensure(Color.WHITE, accent, 4.5) : Color.WHITE);
        confirmButton.setGravity(Gravity.CENTER);

        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setCornerRadius(dp(10));
        btnBg.setColor(accent);
        confirmButton.setBackground(btnBg);
        confirmButton.setPadding(0, dp(12), 0, dp(12));
        if (tide) {
            YumiorStyle.text(confirmButton, YumiorTokens.ROW_LABEL_SP, tokens.onAccent, true);
            confirmButton.setBackground(YumiorStyle.ripple(tokens.accent, tokens.onAccent, YumiorTokens.PILL_RADIUS_DP));
            confirmButton.setMinimumHeight(dp(YumiorTokens.MIN_TARGET_DP));
            confirmButton.setPadding(dp(10), dp(10), dp(10), dp(10));
        }

        confirmButton.setOnClickListener(v -> {
            if (!v.isEnabled() || isDismissed() || !selectionAllowed.getAsBoolean()) return;
            if (listener != null && selectedIndex >= 0 && selectedIndex < items.size()) {
                int index = selectedIndex;
                String value = items.get(index);
                if (ownedSelection) {
                    v.setEnabled(false);
                    setOnDismissListener((android.content.DialogInterface.OnDismissListener) dialog -> listener.onSelected(index, value));
                } else {
                    listener.onSelected(selectedIndex, items.get(selectedIndex));
                }
            }
            dismiss();
        });

        root.addView(confirmButton, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, tide ? YumiorTokens.EDGE_DP : 20, 0, tide ? YumiorTokens.EDGE_DP : 20, 8));

        setCustomView(root);

        recyclerView.post(() -> {
            if (selectedIndex >= 0 && selectedIndex < items.size()) {
                recyclerView.scrollToPosition(selectedIndex);
                recyclerView.post(this::updateVisualScales);
            }
        });
    }

    /** A deliberate setting choice is a native radio list, not an animated
     * carousel. Long model names remain readable at large font sizes. */
    private void buildTideList(Context context, String title) {
        final LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        final int edge = dp(YumiorTokens.EDGE_DP);
        root.setPadding(edge, dp(16), edge, dp(16));
        root.setBackgroundColor(tokens.surface);

        TextView heading = new TextView(context);
        YumiorStyle.text(heading, YumiorTokens.TITLE_SP, tokens.ink, true);
        heading.setText(title);
        heading.setGravity(YumiorStyle.isRtl(root) ? Gravity.RIGHT : Gravity.LEFT);
        androidx.core.view.ViewCompat.setAccessibilityHeading(heading, true);
        root.addView(heading, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        final LinearLayout options = new LinearLayout(context);
        options.setOrientation(LinearLayout.VERTICAL);
        final ScrollView scroll = new ScrollView(context) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                // One scroll viewport contains title, all options and Apply.
                // A short landscape/IME window can never strand the footer
                // outside a separately capped list.
                int bound = tideViewportBound(dp(560), getResources().getDisplayMetrics().heightPixels,
                        MeasureSpec.getMode(heightSpec) == MeasureSpec.UNSPECIFIED
                                ? -1 : MeasureSpec.getSize(heightSpec));
                super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(bound, MeasureSpec.AT_MOST));
            }
        };
        scroll.setFillViewport(false);
        root.addView(options, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT,
                0, 8, 0, 8));

        final RadioButton[] buttons = new RadioButton[items.size()];
        for (int i = 0; i < items.size(); i++) {
            final int option = i;
            RadioButton row = new RadioButton(context) {
                @Override public void toggle() {}
            };
            YumiorStyle.text(row, YumiorTokens.LABEL_SP, tokens.ink, true);
            row.setText(items.get(i));
            row.setSingleLine(false);
            row.setMaxLines(Integer.MAX_VALUE);
            row.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_HIGH_QUALITY);
            row.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            row.setLayoutDirection(YumiorStyle.isRtl(root) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
            row.setTextDirection(YumiorStyle.isRtl(root) ? View.TEXT_DIRECTION_FIRST_STRONG_RTL
                    : View.TEXT_DIRECTION_FIRST_STRONG_LTR);
            row.setGravity(Gravity.CENTER_VERTICAL | (YumiorStyle.isRtl(root) ? Gravity.RIGHT : Gravity.LEFT));
            row.setMinHeight(dp(YumiorTokens.MIN_TARGET_DP));
            row.setMinimumHeight(dp(YumiorTokens.MIN_TARGET_DP));
            row.setFocusable(true);
            row.setPadding(dp(8), dp(10), dp(8), dp(10));
            row.setButtonTintList(new ColorStateList(
                    new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                    new int[]{tokens.accent, tokens.controlOutline}));
            buttons[i] = row;
            options.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
            styleOption(row, option == selectedIndex);
            row.setOnClickListener(v -> {
                if (selectedIndex == option) return;
                int old = selectedIndex;
                selectedIndex = option;
                if (old >= 0 && old < buttons.length) styleOption(buttons[old], false);
                styleOption(row, true);
            });
        }
        TextView apply = new TextView(context);
        YumiorStyle.text(apply, YumiorTokens.ROW_LABEL_SP, tokens.onAccent, true);
        apply.setText(YumiLocale.getString(R.string.Apply));
        apply.setGravity(Gravity.CENTER);
        apply.setMinimumHeight(dp(YumiorTokens.MIN_TARGET_DP));
        apply.setPadding(dp(12), dp(10), dp(12), dp(10));
        apply.setBackground(YumiorStyle.choiceBackground(tokens.accent, tokens.onAccent, tokens.onAccent, false));
        apply.setFocusable(true);
        apply.setEnabled(selectedIndex >= 0);
        apply.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host,
                    android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(android.widget.Button.class.getName());
            }
        });
        final boolean[] applied = {false};
        apply.setOnClickListener(v -> {
            if (applied[0] || isDismissed() || !selectionAllowed.getAsBoolean()
                    || selectedIndex < 0 || selectedIndex >= items.size()) return;
            applied[0] = true;
            v.setEnabled(false);
            int index = selectedIndex;
            String value = items.get(index);
            // Dialog's actual dismiss event is later than BottomSheet.onHide.
            // In particular, a local-model choice may open a download
            // confirmation: do not stack it over this sheet.
            setOnDismissListener((android.content.DialogInterface.OnDismissListener) dialog -> {
                if (listener != null) listener.onSelected(index, value);
            });
            dismiss();
        });
        root.addView(apply, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        scroll.addView(root, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        setCustomView(scroll);
        if (selectedIndex >= 0) {
            scroll.post(() -> {
                if (!isDismissed() && selectedIndex < buttons.length) {
                    final View selected = buttons[selectedIndex];
                    int top = options.getTop() + selected.getTop();
                    int bottom = options.getTop() + selected.getBottom();
                    if (bottom > scroll.getHeight()) scroll.scrollTo(0, top);
                }
            });
        }
    }

    static int tideViewportBound(int preferredMax, int displayHeight, int availableParent) {
        int bound = Math.max(1, Math.min(preferredMax, (int) (Math.max(0, displayHeight) * .75f)));
        if (availableParent >= 0) bound = Math.min(bound, availableParent);
        return bound;
    }

    private void styleOption(RadioButton row, boolean checked) {
        row.setChecked(checked);
        int fill = checked ? YumiorTokens.mix(tokens.rowSurface, tokens.accent, .10) : tokens.surface;
        int ink = YumiorTokens.ensure(tokens.ink, fill, 4.5);
        int outline = YumiorTokens.ensure(tokens.accent, fill, 3);
        row.setTextColor(ink);
        row.setBackground(YumiorStyle.choiceBackground(fill, ink, outline, checked));
        // Background changes must not alter the option's native text/hit box.
        row.setPadding(dp(8), dp(10), dp(8), dp(10));
    }

    private void updateVisualScales() {
        int midY = recyclerView.getHeight() / 2;
        for (int i = 0; i < recyclerView.getChildCount(); i++) {
            View child = recyclerView.getChildAt(i);
            int childMidY = (child.getTop() + child.getBottom()) / 2;
            int dist = Math.abs(midY - childMidY);
            float maxDist = dp(75);
            float factor = Math.max(0.0f, Math.min(1.0f, dist / maxDist));

            float scale = tide ? 1f : 1.0f - (factor * 0.18f); // 1.0 -> 0.82
            float alpha = tide ? 1f : 1.0f - (factor * 0.55f); // 1.0 -> 0.45

            if (tide) child.setSelected(layoutManager.getPosition(child) == selectedIndex);
            child.setScaleX(scale);
            child.setScaleY(scale);
            child.setAlpha(alpha);
        }
    }

    private class WheelAdapter extends RecyclerView.Adapter<WheelAdapter.ViewHolder> {

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            FrameLayout frame = new FrameLayout(parent.getContext());
            if (tide) {
                frame.setFocusable(true);
                frame.setAccessibilityDelegate(new View.AccessibilityDelegate() {
                    @Override public void onInitializeAccessibilityNodeInfo(View host,
                            android.view.accessibility.AccessibilityNodeInfo info) {
                        super.onInitializeAccessibilityNodeInfo(host, info);
                        info.setClassName(android.widget.RadioButton.class.getName());
                        info.setCheckable(true);
                        info.setChecked(host.isSelected());
                    }
                });
            }
            frame.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, dp(rowHeightDp)));

            TextView text = new TextView(parent.getContext());
            text.setTextSize(tide ? TypedValue.COMPLEX_UNIT_SP : TypedValue.COMPLEX_UNIT_DIP, 16);
            text.setGravity(Gravity.CENTER);
            text.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, tideProvider));
            text.setTypeface(AndroidUtilities.bold());
            if (tide) {
                YumiorStyle.text(text, YumiorTokens.LABEL_SP, tokens.ink, true);
                text.setDuplicateParentStateEnabled(true);
                text.setTextColor(new ColorStateList(
                        new int[][] {new int[] {android.R.attr.state_selected}, new int[] {}},
                        new int[] {tokens.ink, tokens.secondaryInk}));
            }
            frame.addView(text, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

            return new ViewHolder(frame, text);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            holder.textView.setText(items.get(position));
            if (tide) {
                holder.itemView.setSelected(position == selectedIndex);
                holder.itemView.setContentDescription(items.get(position));
                holder.textView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            }
            holder.itemView.setOnClickListener(v -> {
                selectedIndex = position;
                recyclerView.smoothScrollToPosition(position);
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            final TextView textView;

            ViewHolder(View itemView, TextView textView) {
                super(itemView);
                this.textView = textView;
            }
        }
    }
}
