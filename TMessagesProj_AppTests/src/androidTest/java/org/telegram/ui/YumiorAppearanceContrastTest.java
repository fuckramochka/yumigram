package org.telegram.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.FutureTask;

import static org.junit.Assert.*;

/** Real Android color/drawable acceptance of scoped appearance controls, no account or preference writes. */
public class YumiorAppearanceContrastTest {
    @Test
    public void tintedActualPreviewTitleAndTransparentOutline() throws Exception {
        Instrumentation inst = InstrumentationRegistry.getInstrumentation();
        Context context = inst.getTargetContext();
        assertEquals("me.yumigram.app.web.pickerqa", context.getPackageName());
        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(inst)) {
            FutureTask<Void> task = new FutureTask<>(() -> {
                ClassLoader loader = context.getClassLoader();
                Class<?> theme = loader.loadClass("org.telegram.ui.ActionBar.Theme");
                Class<?> providerType = loader.loadClass("org.telegram.ui.ActionBar.Theme$ResourcesProvider");
                int primary = theme.getField("key_windowBackgroundWhiteBlackText").getInt(null);
                int secondary = theme.getField("key_windowBackgroundWhiteGrayText").getInt(null);
                int accent = theme.getField("key_windowBackgroundWhiteBlueText").getInt(null);
                Object provider = Proxy.newProxyInstance(loader, new Class<?>[]{providerType}, (self, method, args) -> {
                    switch (method.getName()) {
                        case "getColor":
                        case "getColorOrDefault":
                        case "getCurrentColor":
                            int key = (Integer) args[0];
                            return key == primary || key == secondary ? 0xff767676 : key == accent ? 0xff000000 : 0xffffffff;
                        case "isDark":
                        case "isCompactMode":
                        case "hasGradientService": return false;
                        case "getPaint": return new android.graphics.Paint();
                        case "equals": return self == args[0];
                        case "hashCode": return System.identityHashCode(self);
                        case "toString": return "Synthetic threshold palette";
                        default: return null;
                    }
                });
                Class<?> activity = loader.loadClass("org.telegram.ui.YumiInterfaceSettingsActivity");
                Object fragment = activity.getConstructor().newInstance();
                activity.getMethod("setResourceProvider", providerType).invoke(fragment, provider);
                Class<?> interfaceStyle = loader.loadClass("org.telegram.messenger.yumigram.style.InterfaceStyle");
                Object[] variants = interfaceStyle.getEnumConstants();
                Object yumi = null;
                int yumiIndex = -1;
                for (int i=0;i<variants.length;i++) {
                    if ("YUMI".equals(((Enum<?>) variants[i]).name())) { yumi=variants[i]; yumiIndex=i; }
                }
                assertNotNull(yumi);
                Method factory = activity.getDeclaredMethod("createVariantPreview", Context.class, interfaceStyle, interfaceStyle, int.class);
                factory.setAccessible(true);
                HorizontalScrollView carousel = (HorizontalScrollView) factory.invoke(fragment, context, yumi, yumi, 352);
                host.attach(carousel);
                float density = context.getResources().getDisplayMetrics().density;
                carousel.measure(View.MeasureSpec.makeMeasureSpec(Math.round(412*density), View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(Math.round(366*density), View.MeasureSpec.EXACTLY));
                carousel.layout(0,0,carousel.getMeasuredWidth(),carousel.getMeasuredHeight());
                LinearLayout row = (LinearLayout) carousel.getChildAt(0);
                LinearLayout card = (LinearLayout) row.getChildAt(yumiIndex);
                TextView name = (TextView) card.getChildAt(0);
                assertTrue(name.isAttachedToWindow());
                int cardFill = ((GradientDrawable) card.getBackground()).getColor().getDefaultColor();
                assertEquals(255, cardFill >>> 24);
                Class<?> tokens = loader.loadClass("org.telegram.ui.Components.yumior.YumiorTokens");
                Method contrast = tokens.getMethod("contrast", int.class, int.class);
                // This actual themed YUMI card reproduces the low-contrast
                // state; the title now uses the card's actual tinted fill.
                assertTrue((Double) contrast.invoke(null, 0xff767676, cardFill) < 4.5);
                assertTrue((Double) contrast.invoke(null, name.getCurrentTextColor(), cardFill) >= 4.5);

                Class<?> style = loader.loadClass("org.telegram.ui.Components.yumior.YumiorStyle");
                Drawable feedback = (Drawable) style.getMethod("outlineFeedback", int.class, int.class, float.class)
                        .invoke(null, 0xffeeeeee, 0xff767676, 14f);
                int w=Math.round(200*density), h=Math.round(56*density);
                feedback.setBounds(0,0,w,h);
                int focused=renderOutline(feedback, w,h,new int[]{android.R.attr.state_enabled,android.R.attr.state_focused});
                int pressed=renderOutline(feedback,w,h,new int[]{android.R.attr.state_enabled,android.R.attr.state_pressed});
                int idle=renderOutline(feedback,w,h,new int[]{android.R.attr.state_enabled});
                int disabled=renderOutline(feedback,w,h,new int[]{android.R.attr.state_focused});
                assertTrue(focused>0 && pressed>focused);
                assertEquals(0,idle);
                assertEquals(0,disabled);
                return null;
            });
            inst.runOnMainSync(task);
            task.get();
        }
    }

    private static int renderOutline(Drawable drawable,int width,int height,int[] state) {
        drawable.setState(state);
        Bitmap bitmap = Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        try {
            drawable.draw(new Canvas(bitmap));
            assertEquals("Overlay must never tint a label",0,bitmap.getPixel(width/2,height/2)>>>24);
            int[] pixels = new int[width*height];
            bitmap.getPixels(pixels,0,width,0,0,width,height);
            int painted=0;
            for(int p:pixels) if((p>>>24)>0) painted++;
            return painted;
        } finally {
            bitmap.recycle();
        }
    }
}
