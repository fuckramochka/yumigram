package org.telegram.ui.Business;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.formatPluralString;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.text.Layout;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.ClickableAnimatedTextView;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Calendar;

public class ProfileHoursCell extends LinearLayout {

    private final Theme.ResourcesProvider resourcesProvider;

    private TextView textView;
    private TextView labelTimeText[] = new TextView[2];
    private ImageView arrowView;
    private FrameLayout todayTimeContainer;
    private final ViewGroup[] lines = new ViewGroup[7];
    private final TextView[] labelText = new TextView[7];
    private final TextView[][] timeText = new TextView[7][];
    private ClickableAnimatedTextView switchText;
    private FrameLayout todayTimeTextContainer;
    private LinearLayout todayTimeTextContainer2;
    private int todayLinesCount = 1;
    private int todayLinesHeight = 0;
    private boolean profileV2Layout;
    private Paint profileV2DividerPaint;

    public ProfileHoursCell(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;

        setOrientation(VERTICAL);
        setClipChildren(false);

        for (int i = 0; i < 7; ++i) {
            if (i == 0) {
                FrameLayout line = new FrameLayout(context) {
                    @Override
                    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(Math.max(MeasureSpec.getSize(heightMeasureSpec), dp(60)), MeasureSpec.getMode(heightMeasureSpec)));
                    }
                };
                line.setMinimumHeight(dp(60));

                textView = new TextView(context);
                textView.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
                textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
                line.addView(textView, LayoutHelper.createFrameRelatively(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.START, 0, 9.33f, 0, 0));

                labelText[i] = new TextView(context);
                labelText[i].setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
                labelText[i].setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
                ThemeBind.textColor(labelText[i], Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider);
                line.addView(labelText[i], LayoutHelper.createFrameRelatively(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.START | Gravity.TOP, 0, 33, 0, 10));

                todayTimeTextContainer2 = new LinearLayout(context);
                todayTimeTextContainer2.setOrientation(VERTICAL);

                todayTimeTextContainer = new FrameLayout(context);
                timeText[i] = new TextView[2];
                for (int a = 0; a < 2; ++a) {
                    timeText[i][a] = new TextView(context);
                    timeText[i][a].setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
                    ThemeBind.textColor(timeText[i][a], Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider);
                    timeText[i][a].setGravity(LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT);
                    todayTimeTextContainer.addView(timeText[i][a], LayoutHelper.createFrameRelatively(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL, 0, 0, 20, 0));
                }

                for (int a = 0; a < 2; ++a) {
                    labelTimeText[a] = new TextView(context);
                    labelTimeText[a].setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
                    ThemeBind.textColor(labelTimeText[a], Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider);
                    labelTimeText[a].setGravity(LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT);
                    todayTimeTextContainer.addView(labelTimeText[a], LayoutHelper.createFrameRelatively(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL, 0, 0, 20, 0));
                }

                arrowView = new ImageView(context);
                arrowView.setScaleType(ImageView.ScaleType.CENTER);
                arrowView.setScaleX(0.6f);
                arrowView.setScaleY(0.6f);
                arrowView.setImageResource(R.drawable.arrow_more);
                ThemeBind.colorFilter(arrowView, Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider, PorterDuff.Mode.SRC_IN);
                todayTimeTextContainer.addView(arrowView, LayoutHelper.createFrameRelatively(20, 20, Gravity.CENTER_VERTICAL | Gravity.END));

                todayTimeTextContainer2.addView(todayTimeTextContainer, LayoutHelper.createLinearRelatively(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL));
                switchText = new ClickableAnimatedTextView(context);
                switchText.getDrawable().updateAll = true;
                switchText.setTextSize(dp(13));
                switchText.setPadding(dp(6), 0, dp(6), 0);
                switchText.setGravity(LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT);
                switchText.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(8), Theme.multAlpha(processColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText2, resourcesProvider)), .10f), Theme.multAlpha(processColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText2, resourcesProvider)), .22f)));
                switchText.setTextColor(processColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText2, resourcesProvider)));
                switchText.getDrawable().setScaleProperty(.6f);
                switchText.setVisibility(View.GONE);
                todayTimeTextContainer2.addView(switchText, LayoutHelper.createLinearRelatively(LayoutHelper.MATCH_PARENT, 17, Gravity.END, 0, 4, 20 - 2, 0));

                todayTimeContainer = new FrameLayout(context);
                todayTimeContainer.addView(todayTimeTextContainer2, LayoutHelper.createFrameRelatively(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.END | Gravity.BOTTOM, 0, 0, 0, 0));
                line.addView(todayTimeContainer, LayoutHelper.createFrameRelatively(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.END | Gravity.BOTTOM, 0, 0, 0, 12));

                addView(lines[i] = line, LayoutHelper.createFrameRelatively(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT, 18, 0, (18 + 10) - 20, 0));
            } else {
                LinearLayout line = new LinearLayout(context);
                line.setOrientation(HORIZONTAL);

                labelText[i] = new TextView(context);
                labelText[i].setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
                ThemeBind.textColor(labelText[i], Theme.key_windowBackgroundWhiteBlackText, resourcesProvider);
                labelText[i].setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);

                FrameLayout timeTextContainer = new FrameLayout(context);
                timeText[i] = new TextView[2];
                for (int a = 0; a < 2; ++a) {
                    timeText[i][a] = new TextView(context);
                    timeText[i][a].setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
                    ThemeBind.textColor(timeText[i][a], Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider);
                    timeText[i][a].setGravity(LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT);
                    timeTextContainer.addView(timeText[i][a], LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL));
                }

                if (LocaleController.isRTL) {
                    line.addView(timeTextContainer, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.MATCH_PARENT, Gravity.LEFT | Gravity.TOP));
                    line.addView(labelText[i], LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.RIGHT | Gravity.TOP));
                } else {
                    line.addView(labelText[i], LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.MATCH_PARENT, Gravity.LEFT | Gravity.TOP));
                    line.addView(timeTextContainer, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.RIGHT | Gravity.TOP));
                }

                addView(lines[i] = line, LayoutHelper.createLinearRelatively(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT, 18, i == 1 ? 1f : 11.66f, 18 + 10, i == 6 ? 16.66f : 0));
            }
        }

        setWillNotDraw(false);
    }

    /** Label-first card layout, while retaining the stock hours/timezone views and handlers. */
    public void setProfileV2Layout() {
        if (profileV2Layout) return;
        profileV2Layout = true;
        profileV2DividerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        // The V2 geometry below uses physical margins and mirrors them once.
        setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
        labelText[0].setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        textView.setLayoutParams(new FrameLayout.LayoutParams(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
        labelText[0].setLayoutParams(new FrameLayout.LayoutParams(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        todayTimeContainer.setLayoutParams(new FrameLayout.LayoutParams(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
        todayTimeTextContainer2.setLayoutParams(new FrameLayout.LayoutParams(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        todayTimeTextContainer.setLayoutParams(new LinearLayout.LayoutParams(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        switchText.setLayoutParams(new LinearLayout.LayoutParams(LayoutHelper.MATCH_PARENT, dp(17)));
        for (int i = 0; i < 7; i++) {
            final LinearLayout.LayoutParams lineParams = new LinearLayout.LayoutParams(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT);
            lines[i].setLayoutParams(lineParams);
            if (i > 0) {
                lines[i].setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
                labelText[i].setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
                labelText[i].setLayoutParams(new LinearLayout.LayoutParams(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
                ((View) timeText[i][0].getParent()).setLayoutParams(new LinearLayout.LayoutParams(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
            }
            for (TextView time : timeText[i]) {
                time.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
                time.setLayoutParams(new FrameLayout.LayoutParams(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
            }
        }
        for (TextView time : labelTimeText) {
            time.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
            time.setLayoutParams(new FrameLayout.LayoutParams(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        }
        arrowView.setLayoutParams(new FrameLayout.LayoutParams(dp(20), dp(20)));
        requestLayout();
    }

    private static int remainingHoursWidth(int width, int statusWidth, int gap) {
        return Math.max(1, width - statusWidth - gap);
    }

    private static boolean stackHours(int available, int statusWidth, int gap, int minimumTrailing) {
        return remainingHoursWidth(available, statusWidth, gap) < minimumTrailing;
    }

    private static int hoursTextHeight(TextView view, int width) {
        view.measure(MeasureSpec.makeMeasureSpec(Math.max(1, width), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        return view.getMeasuredHeight();
    }

    private static int hoursTextWidth(TextView view) {
        return Math.max(1, (int) Math.ceil(Layout.getDesiredWidth(view.getText(), view.getPaint())));
    }

    private static void frameAt(View view, int width, int height, int top, int gravity) {
        final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) view.getLayoutParams();
        lp.width = width;
        lp.height = height;
        lp.topMargin = top;
        lp.bottomMargin = lp.leftMargin = lp.rightMargin = 0;
        lp.gravity = Gravity.TOP | gravity;
    }

    private void measureProfileV2Hours(int width) {
        final boolean rtl = LocaleController.isRTL;
        final int leading = rtl ? Gravity.RIGHT : Gravity.LEFT;
        final int trailing = rtl ? Gravity.LEFT : Gravity.RIGHT;
        final int inset = dp(16), gap = dp(8), available = Math.max(1, width - inset * 2);
        final int arrowWidth = arrowView.getVisibility() == VISIBLE ? dp(20) : 0;
        final int statusWidth = Math.min(available, hoursTextWidth(textView));
        final int labelHeight = hoursTextHeight(labelText[0], available);
        final int statusTop = dp(11) + labelHeight + dp(3);
        final int statusHeight = hoursTextHeight(textView, statusWidth);
        final boolean switchVisible = switchText.getVisibility() == VISIBLE;
        // Narrow layouts can put the whole trailing block below the status,
        // rather than letting two independently aligned MATCH_PARENT views overlap.
        final CharSequence switchLabel = switchText.getText();
        final int switchWidth = switchVisible && switchLabel != null
                ? (int) Math.ceil(Layout.getDesiredWidth(switchLabel, switchText.getPaint()))
                    + switchText.getPaddingLeft() + switchText.getPaddingRight() : 0;
        final boolean stacked = stackHours(available, statusWidth, gap,
                Math.max(dp(80) + arrowWidth, switchWidth));
        final int todayWidth = stacked ? available : remainingHoursWidth(available, statusWidth, gap);
        final int todayTextWidth = Math.max(1, todayWidth - arrowWidth);
        final TextView[] activeTimes = expanded ? timeText[0] : labelTimeText;
        int todayHeight = arrowWidth;
        for (TextView time : activeTimes) todayHeight = Math.max(todayHeight, hoursTextHeight(time, todayTextWidth));
        final int todayTop = stacked ? statusTop + statusHeight + dp(4) : statusTop;
        final int switchHeight = switchVisible ? dp(17 + 4) : 0;
        final int headerHeight = Math.max(dp(64), Math.max(statusTop + statusHeight,
                todayTop + todayHeight + switchHeight) + dp(10));

        labelText[0].setGravity(leading);
        textView.setGravity(leading);
        frameAt(labelText[0], available, labelHeight, dp(11), leading);
        frameAt(textView, statusWidth, statusHeight, statusTop, leading);
        frameAt(todayTimeContainer, todayWidth, todayHeight + switchHeight, todayTop, trailing);
        frameAt(todayTimeTextContainer2, todayWidth, todayHeight + switchHeight, 0, trailing);
        todayTimeTextContainer2.setTranslationX(0);
        ((LinearLayout.LayoutParams) todayTimeTextContainer.getLayoutParams()).height = todayHeight;
        final LinearLayout.LayoutParams switchParams = (LinearLayout.LayoutParams) switchText.getLayoutParams();
        switchParams.height = dp(17);
        switchParams.topMargin = dp(4);
        switchText.setGravity(trailing);
        for (int i = 0; i < 2; i++) {
            timeText[0][i].setGravity(trailing);
            labelTimeText[i].setGravity(trailing);
            frameAt(timeText[0][i], todayTextWidth, todayHeight, 0, leading);
            frameAt(labelTimeText[i], todayTextWidth, todayHeight, 0, leading);
        }
        frameAt(arrowView, dp(20), dp(20), 0, trailing);
        final LinearLayout.LayoutParams headerParams = (LinearLayout.LayoutParams) lines[0].getLayoutParams();
        headerParams.setMargins(inset, 0, inset, 0);
        headerParams.height = headerHeight;

        for (int i = 1; i < 7; ++i) {
            final LinearLayout row = (LinearLayout) lines[i];
            row.setVisibility(expanded ? VISIBLE : GONE);
            if (!expanded) continue;
            final TextView title = labelText[i];
            final FrameLayout times = (FrameLayout) timeText[i][0].getParent();
            final int titleWidth = Math.min(hoursTextWidth(title), Math.max(1, available - gap - dp(80)));
            final int timeWidth = remainingHoursWidth(available, titleWidth, gap);
            int rowHeight = hoursTextHeight(title, titleWidth);
            for (TextView time : timeText[i]) {
                rowHeight = Math.max(rowHeight, hoursTextHeight(time, timeWidth));
                time.setGravity(trailing);
                frameAt(time, timeWidth, rowHeight, 0, trailing);
            }
            // Set both overlay heights after measuring both variants.
            for (TextView time : timeText[i]) ((FrameLayout.LayoutParams) time.getLayoutParams()).height = rowHeight;
            title.setGravity(leading);
            final LinearLayout.LayoutParams titleParams = (LinearLayout.LayoutParams) title.getLayoutParams();
            titleParams.width = titleWidth;
            titleParams.height = rowHeight;
            titleParams.setMargins(rtl ? gap : 0, 0, rtl ? 0 : gap, 0);
            final LinearLayout.LayoutParams timeParams = (LinearLayout.LayoutParams) times.getLayoutParams();
            timeParams.width = timeWidth;
            timeParams.height = rowHeight;
            if (row.getChildAt(0) != (rtl ? times : title)) {
                row.removeView(times);
                row.addView(times, rtl ? 0 : 1, timeParams);
            }
            final LinearLayout.LayoutParams rowParams = (LinearLayout.LayoutParams) row.getLayoutParams();
            rowParams.setMargins(inset, dp(8), inset, i == 6 ? dp(10) : 0);
            rowParams.height = rowHeight;
        }
    }

    protected int processColor(int color) {
        return color;
    }

    public void updateColors() {
        switchText.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(8), Theme.multAlpha(processColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText2, resourcesProvider)), .10f), Theme.multAlpha(processColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText2, resourcesProvider)), .22f)));
        switchText.setTextColor(processColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText2, resourcesProvider)));
    }

    public void setOnTimezoneSwitchClick(View.OnClickListener onClickListener) {
        if (switchText != null) {
            switchText.setOnClickListener(onClickListener);
        }
    }

    private boolean firstAfterAttach = true;
    private boolean needDivider;
    private boolean expanded;
    public void set(TL_account.TL_businessWorkHours value, boolean expanded, boolean showInMyTimezone, boolean divider) {
        this.expanded = expanded;
        this.needDivider = divider;

        if (value == null) {
            if (profileV2Layout) {
                this.expanded = false;
                textView.setText(null);
                for (int i = 0; i < 7; i++) {
                    labelText[i].setText(null);
                    for (TextView time : timeText[i]) time.setText(null);
                }
                for (TextView time : labelTimeText) time.setText(null);
                switchText.setVisibility(GONE);
                arrowView.setVisibility(GONE);
                requestLayout();
                invalidate();
            }
            return;
        }

        final boolean is24x7 = OpeningHoursActivity.is24x7(value);
        if (is24x7) {
            this.expanded = expanded = false;
        }
        arrowView.setVisibility(is24x7 ? View.GONE : View.VISIBLE);
        todayTimeTextContainer2.setTranslationX(profileV2Layout ? 0 : is24x7 ? dp(11) : 0);

        TimezonesController timezonesController = TimezonesController.getInstance(UserConfig.selectedAccount);
        TLRPC.TL_timezone timezone = timezonesController.findTimezone(value.timezone_id);

        Calendar calendar = Calendar.getInstance();
        int currentUtcOffset = calendar.getTimeZone().getOffset(System.currentTimeMillis()) / 1000;
        int valueUtcOffset = timezone == null ? 0 : timezone.utc_offset;
        int utcOffset = (currentUtcOffset - valueUtcOffset) / 60;
        switchText.setVisibility(utcOffset != 0 && !is24x7 ? View.VISIBLE : View.GONE);
        if (utcOffset == 0) showInMyTimezone = false;

        invalidate();

        if (firstAfterAttach) {
            labelTimeText[0].setAlpha(!expanded && !showInMyTimezone ? 1f : 0f);
            labelTimeText[1].setAlpha(!expanded && showInMyTimezone ? 1f : 0f);
            arrowView.setRotation(expanded ? 180 : 0);
        } else {
            labelTimeText[0].animate().alpha(!expanded && !showInMyTimezone ? 1f : 0f).setDuration(320).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
            labelTimeText[1].animate().alpha(!expanded && showInMyTimezone ? 1f : 0f).setDuration(320).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
            timeText[0][0].animate().alpha(expanded ? 1f : 0f).setDuration(320).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
            timeText[0][1].animate().alpha(expanded ? 1f : 0f).setDuration(320).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
            arrowView.animate().rotation(expanded ? 180 : 0).setDuration(320).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
        }
        for (int i = 0; i < timeText.length; ++i) {
            for (int a = 0; a < timeText[i].length; ++a) {
                float alpha = ((i == 0 ? expanded : true) && (a == 1) == showInMyTimezone) ? 1f : 0f;
                if (firstAfterAttach) {
                    timeText[i][a].setAlpha(alpha);
                } else {
                    timeText[i][a].animate().alpha(alpha).setDuration(320).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
                }
            }
        }
        if (switchText != null) {
            switchText.setText(getString(showInMyTimezone ? R.string.BusinessHoursProfileSwitchMy : R.string.BusinessHoursProfileSwitchLocal), !LocaleController.isRTL && !firstAfterAttach);
        }
        firstAfterAttach = false;

        ArrayList<TL_account.TL_businessWeeklyOpen> weekly_open = new ArrayList<>(value.weekly_open);
        ArrayList<OpeningHoursActivity.Period>[] localDays = OpeningHoursActivity.getDaysHours(weekly_open);

        int nowWeekday = (7 + calendar.get(Calendar.DAY_OF_WEEK) - 2) % 7;
        int nowHours = calendar.get(Calendar.HOUR_OF_DAY);
        int nowMinutes = calendar.get(Calendar.MINUTE);

        ArrayList<TL_account.TL_businessWeeklyOpen> adapted_weekly_open = OpeningHoursActivity.adaptWeeklyOpen(value.weekly_open, utcOffset);
        boolean open_now = false;
        int nowPeriodTime = nowMinutes + nowHours * 60 + nowWeekday * (24 * 60);
        for (int i = 0; i < adapted_weekly_open.size(); ++i) {
            TL_account.TL_businessWeeklyOpen weeklyPeriod = adapted_weekly_open.get(i);
            if (
                nowPeriodTime >= weeklyPeriod.start_minute && nowPeriodTime <= weeklyPeriod.end_minute ||
                nowPeriodTime + (7 * 24 * 60) >= weeklyPeriod.start_minute && nowPeriodTime + (7 * 24 * 60) <= weeklyPeriod.end_minute ||
                nowPeriodTime - (7 * 24 * 60) >= weeklyPeriod.start_minute && nowPeriodTime - (7 * 24 * 60) <= weeklyPeriod.end_minute
            ) {
                open_now = true;
                break;
            }
        }
        ArrayList<OpeningHoursActivity.Period>[] myDays = OpeningHoursActivity.getDaysHours(adapted_weekly_open);

        textView.setText(getString(open_now ? R.string.BusinessHoursProfileNowOpen : R.string.BusinessHoursProfileNowClosed));
        ThemeBind.textColor(textView, open_now ? Theme.key_avatar_nameInMessageGreen : Theme.key_text_RedRegular, resourcesProvider);

        int lastTodayLinesHeight = todayLinesHeight;
        int lastTodayLinesCount = todayLinesCount;
        todayLinesCount = 1;
        todayLinesHeight = 0;
        for (int a = 0; a < 2; ++a) {
            ArrayList<OpeningHoursActivity.Period>[] days = a == 0 ? localDays : myDays;
            for (int i = 0; i < 7; ++i) {
                int weekday = (nowWeekday + i) % 7;
                if (i == 0) {
                    labelText[i].setText(getString(R.string.BusinessHoursProfile));
                } else {
                    String dayName = DayOfWeek.values()[weekday].getDisplayName(TextStyle.FULL, LocaleController.getInstance().getCurrentLocale());
                    dayName = dayName.substring(0, 1).toUpperCase() + dayName.substring(1);
                    labelText[i].setText(dayName);

                    timeText[i][0].setVisibility(expanded ? View.VISIBLE : View.INVISIBLE);
                    timeText[i][1].setVisibility(expanded ? View.VISIBLE : View.INVISIBLE);
                    labelText[i].setVisibility(expanded ? View.VISIBLE : View.INVISIBLE);
                }
                for (int k = 0; k < (i == 0 ? 2 : 1); ++k) {
                    TextView textView = k == 0 ? timeText[i][a] : labelTimeText[a];
                    if (i == 0 && !open_now && k == 1) {
                        int opensPeriodTime = -1;
                        for (int j = 0; j < adapted_weekly_open.size(); ++j) {
                            TL_account.TL_businessWeeklyOpen weekly = adapted_weekly_open.get(j);
                            if (nowPeriodTime < weekly.start_minute) {
                                opensPeriodTime = weekly.start_minute;
                                break;
                            }
                        }
                        if (opensPeriodTime == -1 && !adapted_weekly_open.isEmpty()) {
                            opensPeriodTime = adapted_weekly_open.get(0).start_minute;
                        }
                        if (opensPeriodTime == -1) {
                            textView.setText(getString(R.string.BusinessHoursProfileClose));
                        } else {
                            int diff = opensPeriodTime < nowPeriodTime ? opensPeriodTime + (7 * 24 * 60 - nowPeriodTime) : opensPeriodTime - nowPeriodTime;
                            if (diff < 60) {
                                textView.setText(formatPluralString("BusinessHoursProfileOpensInMinutes", diff));
                            } else if (diff < 24 * 60) {
                                textView.setText(formatPluralString("BusinessHoursProfileOpensInHours", (int) Math.ceil(diff / 60f)));
                            } else {
                                textView.setText(formatPluralString("BusinessHoursProfileOpensInDays", (int) Math.ceil(diff / 60f / 24f)));
                            }
                        }
                    } else {
                        if (is24x7) {
                            textView.setText(getString(R.string.BusinessHoursProfileFullOpen));
                        } else if (days[weekday].isEmpty()) {
                            textView.setText(getString(R.string.BusinessHoursProfileClose));
                        } else if (OpeningHoursActivity.isFull(days[weekday])) {
                            textView.setText(getString(R.string.BusinessHoursProfileOpen));
                        } else {
                            StringBuilder sb = new StringBuilder();
                            for (int j = 0; j < days[weekday].size(); ++j) {
                                if (j > 0) sb.append("\n");
                                sb.append(days[weekday].get(j));
                            }
                            int linesCount = days[weekday].size();
                            textView.setText(sb);
                            if (i == 0) {
                                todayLinesCount = Math.max(todayLinesCount, linesCount);
                                todayLinesHeight = Math.max(todayLinesHeight, textView.getLineHeight() * linesCount);
                            }
                        }
                    }
                }
            }
        }

        if (profileV2Layout) {
            requestLayout();
            return;
        }
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) todayTimeContainer.getLayoutParams();
        lp.topMargin = dp(todayLinesCount > 2 || switchText.getVisibility() == View.VISIBLE ? 6 : 12);
        lp.bottomMargin = dp(todayLinesCount > 2 || switchText.getVisibility() == View.VISIBLE ? 6 : 12);
        lp.gravity = (todayLinesCount > 2 || switchText.getVisibility() == View.VISIBLE ? Gravity.CENTER_VERTICAL : Gravity.BOTTOM) | (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT);
        if (lastTodayLinesCount != todayLinesCount || lastTodayLinesHeight != todayLinesHeight) {
            requestLayout();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        if (needDivider) {
            Paint dividerPaint = Theme.getThemePaint(Theme.key_paint_divider, resourcesProvider);
            if (dividerPaint == null) dividerPaint = Theme.dividerPaint;
            if (profileV2Layout) {
                profileV2DividerPaint.set(dividerPaint);
                profileV2DividerPaint.setStyle(Paint.Style.FILL);
                profileV2DividerPaint.setAntiAlias(true);
                canvas.drawRect(dp(16), Math.max(0f, getMeasuredHeight() - AndroidUtilities.dpf2(.66f)),
                        getWidth() - dp(16), getMeasuredHeight(), profileV2DividerPaint);
            } else {
                canvas.drawRect(dp(LocaleController.isRTL ? 0 : 21.33f), getMeasuredHeight() - 1,
                        getWidth() - dp(LocaleController.isRTL ? 21.33f : 0), getMeasuredHeight(), dividerPaint);
            }
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (profileV2Layout) {
            measureProfileV2Hours(MeasureSpec.getSize(widthMeasureSpec));
            super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), heightMeasureSpec);
            return;
        }
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY),
            expanded ? heightMeasureSpec : MeasureSpec.makeMeasureSpec(Math.max(dp(60), todayLinesCount > 2 || switchText.getVisibility() == View.VISIBLE ? todayLinesHeight + dp(12 + 3) + dp(switchText.getVisibility() == View.VISIBLE ? 21 : 0) : 0) + (needDivider ? 1 : 0), MeasureSpec.EXACTLY)
        );
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (switchText != null && switchText.getVisibility() == View.VISIBLE) {
            final View parent = profileV2Layout ? todayTimeTextContainer2 : todayTimeTextContainer;
            final float x = event.getX() - lines[0].getX() - todayTimeContainer.getX() - parent.getX() - switchText.getX();
            final float y = event.getY() - lines[0].getY() - todayTimeContainer.getY() - parent.getY() - switchText.getY();
            return switchText.getClickBounds().contains((int) x, (int) y);
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        return super.dispatchTouchEvent(ev);
    }

    public static final class Factory extends UItem.UItemFactory<ProfileHoursCell> {
        static { setup(new Factory()); }

        @Override
        public ProfileHoursCell createView(Context context, RecyclerListView listView, int currentAccount, int classGuid, Theme.ResourcesProvider resourcesProvider) {
            return new ProfileHoursCell(context, resourcesProvider);
        }

        @Override
        public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
            final ProfileHoursCell cell = (ProfileHoursCell) view;
            cell.setId(item.id);
            cell.setOnTimezoneSwitchClick(item.clickCallback);
            cell.set(
                (TL_account.TL_businessWorkHours) item.object,
                item.locked, item.accent,
                divider
            );
        }

        public static UItem of(int id, TL_account.TL_businessWorkHours value, boolean expanded, boolean showInMyTimezone, View.OnClickListener onTimezoneClick) {
            final UItem item = UItem.ofFactory(Factory.class);
            item.id = id;
            item.object = value;
            item.locked = expanded;
            item.accent = showInMyTimezone;
            item.clickCallback = onTimezoneClick;
            return item;
        }

        @Override
        public boolean equals(UItem a, UItem b) {
            return a.id == b.id;
        }

        @Override
        public boolean contentsEquals(UItem a, UItem b) {
            return a.accent == b.accent && a.locked == b.locked;
        }
    }
}
