package org.telegram.ui.Business;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.WebFile;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.LoadingDrawable;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

import java.util.Locale;

public class ProfileLocationCell extends LinearLayout implements Theme.Colorable {

    private final Theme.ResourcesProvider resourcesProvider;
    private final LoadingDrawable thumbDrawable;
    private boolean profileV2Layout, profileV2HasMap, profileV2Rtl;
    private Paint profileV2DividerPaint;
    private float profileV2Density;

    @Override
    public void updateColors() {
        try {
            if (profileV2Layout && textView1 != null && textView2 != null) {
                textView1.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
                textView2.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider));
            }
            if (thumbDrawable != null) {
                final int color = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider);
                thumbDrawable.setColors(
                    Theme.multAlpha(color, .05f),
                    Theme.multAlpha(color, .15f),
                    Theme.multAlpha(color, .1f),
                    Theme.multAlpha(color, .3f)
                );
                invalidate();
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }
    private final ImageReceiver imageReceiver = new ImageReceiver(this);

    private final TextView textView1, textView2;

    public ProfileLocationCell(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;

        setOrientation(VERTICAL);

        thumbDrawable = new LoadingDrawable();
        final int color = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider);
        thumbDrawable.setColors(
            Theme.multAlpha(color, .05f),
            Theme.multAlpha(color, .15f),
            Theme.multAlpha(color, .1f),
            Theme.multAlpha(color, .3f)
        );
        thumbDrawable.setRadiiDp(4);
        thumbDrawable.strokePaint.setStrokeWidth(dp(1));

        imageReceiver.setRoundRadius(dp(4));

        textView1 = new TextView(context);
        textView1.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        ThemeBind.textColor(textView1, Theme.key_windowBackgroundWhiteBlackText, resourcesProvider);
        textView1.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        addView(textView1, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.FILL_HORIZONTAL | Gravity.TOP, LocaleController.isRTL ? 70 : 18, 10, LocaleController.isRTL ? 18 : 70, 4));

        textView2 = new TextView(context);
        textView2.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        ThemeBind.textColor(textView2, Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider);
        textView2.setText(LocaleController.getString(R.string.BusinessProfileLocation));
        textView2.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        addView(textView2, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.FILL_HORIZONTAL | Gravity.TOP, LocaleController.isRTL ? 70 : 18, 0, LocaleController.isRTL ? 18 : 70, 8));

        setWillNotDraw(false);
    }

    @Override
    protected boolean verifyDrawable(@NonNull Drawable who) {
        return who == thumbDrawable || super.verifyDrawable(who);
    }

    /** Profile V2 information-card presentation; ordinary settings/location rows stay unchanged. */
    public void setProfileV2Layout() {
        if (profileV2Layout) return;
        profileV2Layout = true;
        profileV2DividerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        // The iOS card places the small location label before the full address.
        final LinearLayout.LayoutParams labelParams = (LinearLayout.LayoutParams) textView2.getLayoutParams();
        removeView(textView2);
        addView(textView2, 0, labelParams);
        textView1.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
        textView2.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        setMinimumHeight(dp(64));
        applyProfileV2Geometry();
        updateColors();
    }

    private static boolean hasProfileV2Map(TLRPC.TL_businessLocation value) {
        return value != null && value.geo_point != null && !(value.geo_point instanceof TLRPC.TL_geoPointEmpty);
    }

    private static int profileV2TrailingInsetDp(boolean hasMap) {
        // Keep the stock 44dp map thumbnail and a safe 8dp gap.
        return hasMap ? 16 + 44 + 8 : 16;
    }

    private void applyProfileV2Geometry() {
        profileV2Rtl = LocaleController.isRTL;
        profileV2Density = AndroidUtilities.density;
        final int leading = dp(16), trailing = dp(profileV2TrailingInsetDp(profileV2HasMap));
        final int gravity = profileV2Rtl ? Gravity.RIGHT : Gravity.LEFT;
        textView1.setGravity(gravity);
        textView2.setGravity(gravity);
        final LinearLayout.LayoutParams title = (LinearLayout.LayoutParams) textView2.getLayoutParams();
        final LinearLayout.LayoutParams address = (LinearLayout.LayoutParams) textView1.getLayoutParams();
        title.setMargins(profileV2Rtl ? trailing : leading, dp(11),
                profileV2Rtl ? leading : trailing, 0);
        address.setMargins(profileV2Rtl ? trailing : leading, dp(3),
                profileV2Rtl ? leading : trailing, dp(10));
        textView2.setLayoutParams(title);
        textView1.setLayoutParams(address);
    }

    private boolean needDivider;
    public void set(TLRPC.TL_businessLocation value, boolean divider) {
        if (profileV2Layout) {
            final boolean hasMap = hasProfileV2Map(value);
            if (profileV2HasMap != hasMap || profileV2Rtl != LocaleController.isRTL
                    || profileV2Density != AndroidUtilities.density) {
                profileV2HasMap = hasMap;
                applyProfileV2Geometry();
            }
            textView2.setText(LocaleController.getString(R.string.BusinessProfileLocation));
            if (value == null) {
                textView1.setText(null);
                imageReceiver.setImageBitmap((Drawable) null);
            }
        }
        if (value != null) {
            textView1.setText(value.address);
            if (profileV2Layout ? profileV2HasMap : value.geo_point != null) {
                final int scale = Math.min(2, (int) Math.ceil(AndroidUtilities.density));
                imageReceiver.setImage(ImageLocation.getForWebFile(WebFile.createWithGeoPoint(value.geo_point, dp(44), dp(44), 15, scale)), "44_44", thumbDrawable, 0, null, null, 0);
            } else {
                imageReceiver.setImageBitmap((Drawable) null);
            }
        }

        needDivider = divider;
        setPadding(0, 0, 0, profileV2Layout ? 0 : needDivider ? 1 : 0);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!profileV2Layout || profileV2HasMap) {
            imageReceiver.setImageCoords(
                LocaleController.isRTL ? dp(16) : getWidth() - dp(44 + 16),
                dp(profileV2Layout ? 11 : 8),
                dp(44), dp(44)
            );
            imageReceiver.draw(canvas);
        }

        super.onDraw(canvas);

        if (needDivider) {
            Paint dividerPaint = Theme.getThemePaint(Theme.key_paint_divider, resourcesProvider);
            if (dividerPaint == null) dividerPaint = Theme.dividerPaint;
            if (profileV2Layout) {
                // Match the inner 0.66dp card separator without touching shared Paint.
                profileV2DividerPaint.setColor(dividerPaint.getColor());
                canvas.drawRect(dp(16), getMeasuredHeight() - AndroidUtilities.dpf2(.66f),
                        getWidth() - dp(16), getMeasuredHeight(), profileV2DividerPaint);
            } else {
                canvas.drawRect(dp(LocaleController.isRTL ? 0 : 21.33f), getMeasuredHeight() - 1,
                        getWidth() - dp(LocaleController.isRTL ? 21.33f : 0), getMeasuredHeight(), dividerPaint);
            }
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (profileV2Layout && (profileV2Rtl != LocaleController.isRTL
                || profileV2Density != AndroidUtilities.density)) {
            applyProfileV2Geometry();
        }
        super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), heightMeasureSpec);
    }

    public static void openLocation(Activity activity, TLRPC.TL_businessLocation location) {
        if (activity == null || location == null) return;
        if (location.geo_point != null && !(location.geo_point instanceof TLRPC.TL_geoPointEmpty)) {
            try {
                String uri = String.format(Locale.ENGLISH, "geo:%f,%f", location.geo_point.lat, location.geo_point._long);
                if (!TextUtils.isEmpty(location.address)) {
                    uri += "?q=" + location.address;
                }
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
                activity.startActivity(intent);
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
    }


    public static final class Factory extends UItem.UItemFactory<ProfileLocationCell> {
        static { setup(new Factory()); }

        @Override
        public ProfileLocationCell createView(Context context, RecyclerListView listView, int currentAccount, int classGuid, Theme.ResourcesProvider resourcesProvider) {
            return new ProfileLocationCell(context, resourcesProvider);
        }

        @Override
        public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
            view.setId(item.id);
            ((ProfileLocationCell) view).set((TLRPC.TL_businessLocation) item.object, divider);
        }

        public static UItem of(int id, TLRPC.TL_businessLocation value) {
            final UItem item = UItem.ofFactory(ProfileLocationCell.Factory.class);
            item.id = id;
            item.object = value;
            return item;
        }
    }

}
