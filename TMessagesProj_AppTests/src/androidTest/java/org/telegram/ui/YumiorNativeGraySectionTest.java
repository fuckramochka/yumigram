package org.telegram.ui;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.Cells.GraySectionCell;
import org.telegram.ui.Components.yumior.YumiorControls;
import org.telegram.ui.Components.yumior.YumiorTokens;

import java.lang.reflect.Field;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

/** Actual attached native section header, synthetic callbacks only; no settings/account writes. */
public class YumiorNativeGraySectionTest {
    @Test
    public void titleOnlyLargeTextRtlAndRetiredResetChild() throws Exception {
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        assertEquals("Use disposable QA target","me.yumigram.app.web.pickerqa",inst.getTargetContext().getPackageName());
        try(AttachedInterfaceTestHost host=AttachedInterfaceTestHost.launch(inst)){
            FutureTask<Void> task=new FutureTask<>(()->{
                Activity activity=(Activity)field(AttachedInterfaceTestHost.class,"activity").get(host);
                Configuration configuration=new Configuration(activity.getResources().getConfiguration());
                configuration.fontScale=2f;
                configuration.screenWidthDp=320;
                configuration.screenHeightDp=500;
                ContextThemeWrapper context=new ContextThemeWrapper(activity,android.R.style.Theme_Material_Light_NoActionBar);
                context.applyOverrideConfiguration(configuration);
                boolean previous=LocaleController.isRTL;
                try{
                    LocaleController.isRTL=false;
                    YumiorControls provider=new YumiorControls(null);
                    GraySectionCell section=new GraySectionCell(context,28,provider);
                    section.setNoBackground(true);
                    String title="Інтерфейс та оформлення, додаткові налаштування";
                    String reset="Abschnitt zurücksetzen";
                    section.setText(title);
                    host.attach(section);
                    measure(section,context,320);
                    TextView text=section.getTextView();
                    assertTrue("Real long title at 2x font wraps",text.getLineCount()>1);
                    assertTrue("Title-only section grows beyond previous fixed height",section.getHeight()>px(context,48));
                    verifyFullLabel(text,title);
                    assertEquals(View.GONE,((View)field(GraySectionCell.class,"rightTextView").get(section)).getVisibility());
                    LocaleController.isRTL=true;
                    measure(section,context,320);
                    assertEquals(Gravity.RIGHT,text.getGravity()&Gravity.HORIZONTAL_GRAVITY_MASK);
                    assertEquals(View.TEXT_DIRECTION_FIRST_STRONG_RTL,text.getTextDirection());
                    verifyFullLabel(text,title);

                    AtomicInteger aClicks=new AtomicInteger(),bClicks=new AtomicInteger();
                    // Mirrors SelectionAdapter onChildAttachedToWindow:
                    // section headings are disabled, their Reset child is not.
                    section.setEnabled(false);
                    section.setTideResetAction(title,reset,"A",v->aClicks.incrementAndGet());
                    View a=(View)field(GraySectionCell.class,"tideResetAction").get(section);
                    measure(section,context,320);
                    verifyFullLabel(text,title);
                    verifyFullLabel((TextView)a,reset);
                    assertTrue(a.getRight()<=text.getLeft());
                    assertTrue(a.getWidth()>=px(context,48)&&a.getHeight()>=px(context,48));
                    verifyResetFeedback((TextView)a,provider.getTokens());
                    AccessibilityNodeInfo node=a.createAccessibilityNodeInfo();
                    try{assertEquals("android.widget.Button",node.getClassName().toString());assertTrue(node.isClickable());}
                    finally{node.recycle();}
                    section.setTideResetAction(title,reset,new String("A"),v->aClicks.incrementAndGet());
                    assertSame(a,field(GraySectionCell.class,"tideResetAction").get(section));
                    section.setTideResetAction(title,reset,"B",v->bClicks.incrementAndGet());
                    View b=(View)field(GraySectionCell.class,"tideResetAction").get(section);
                    assertNotSame(a,b);
                    assertFalse(a.isAttachedToWindow());
                    assertFalse(a.isEnabled());
                    a.performClick(); // Old child cannot dispatch even via a postponed performClick.
                    assertEquals(0,aClicks.get());
                    assertEquals(0,bClicks.get());
                    measure(section,context,320);
                    assertFalse(section.isEnabled());
                    assertTrue(b.isEnabled());
                    assertTrue(b.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK,null));
                    assertEquals("Enabled Reset works despite disabled heading",1,bClicks.get());
                    b.setEnabled(false);
                    b.performClick(); // Even programmatic click cannot invoke a disabled action.
                    assertEquals(1,bClicks.get());
                    b.setEnabled(true);

                    // Extremely narrow viewport must stack, rather than create a tiny target.
                    measure(section,context,145);
                    verifyFullLabel(text,title);
                    verifyFullLabel((TextView)b,reset);
                    assertTrue(b.getTop()>=text.getBottom());
                    assertTrue(b.getHeight()>=px(context,48)&&b.getWidth()>=px(context,48));
                    LocaleController.isRTL=false;
                    measure(section,context,412);
                    assertTrue(b.getLeft()>=text.getRight());
                    section.setText(title);
                    assertNull(field(GraySectionCell.class,"tideResetAction").get(section));
                    b.performClick();
                    assertEquals(1,bClicks.get());
                    measure(section,context,320);
                    verifyFullLabel(text,title);
                    assertEquals(Gravity.LEFT,text.getGravity()&Gravity.HORIZONTAL_GRAVITY_MASK);
                    assertEquals(View.GONE,((View)field(GraySectionCell.class,"rightTextView").get(section)).getVisibility());

                    GraySectionCell stock=new GraySectionCell(context,28,null);
                    stock.setText("Synthetic stock heading");
                    host.attach(stock);
                    measure(stock,context,320);
                    assertEquals(px(context,32),stock.getHeight());
                }finally{LocaleController.isRTL=previous;}
                return null;
            });
            inst.runOnMainSync(task);task.get();
        }
    }

    private static void verifyResetFeedback(TextView action,YumiorTokens tokens){
        Drawable outline=action.getForeground();
        assertNotNull(outline);
        int E=android.R.attr.state_enabled,F=android.R.attr.state_focused,P=android.R.attr.state_pressed;
        int idle=outlinePixels(action,outline,new int[]{E},tokens.sectionSurface);
        int focus=outlinePixels(action,outline,new int[]{E,F},tokens.sectionSurface);
        int pressed=outlinePixels(action,outline,new int[]{E,P},tokens.sectionSurface);
        int inactive=outlinePixels(action,outline,new int[]{P},tokens.sectionSurface);
        outline.setState(action.getDrawableState());
        assertEquals(0,idle);
        assertTrue("Focus and press visible without tinting under the label",focus>0&&pressed>focus);
        assertEquals(0,inactive);
        assertTrue(YumiorTokens.contrast(action.getCurrentTextColor(),tokens.sectionSurface)>=4.5);
    }

    private static int outlinePixels(TextView action,Drawable outline,int[] state,int surface){
        int w=action.getWidth(),h=action.getHeight();
        outline.setBounds(0,0,w,h);
        outline.setState(state);
        Bitmap bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        try{
            bitmap.eraseColor(surface);
            outline.draw(new Canvas(bitmap));
            assertEquals("Pressed/focused foreground cannot tint the text backing",surface,bitmap.getPixel(w/2,h/2));
            int count=0;
            for(int x=w/3;x<2*w/3;x++)for(int y=0;y<h;y++){
                int pixel=bitmap.getPixel(x,y);
                if(pixel!=surface&&YumiorTokens.contrast(pixel,surface)>=3)count++;
            }
            return count;
        }finally{bitmap.recycle();}
    }

    private static void verifyFullLabel(TextView view,CharSequence expected){
        assertNotNull(view.getLayout());
        assertEquals(expected.length(),view.getLayout().getLineEnd(view.getLayout().getLineCount()-1));
        for(int i=0;i<view.getLayout().getLineCount();i++)assertEquals(0,view.getLayout().getEllipsisCount(i));
        assertTrue("Actual text layout fits its non-clipped height",view.getLayout().getHeight()
                <=view.getHeight()-view.getCompoundPaddingTop()-view.getCompoundPaddingBottom());
    }
    private static int px(Context context,int dp){return (int)Math.ceil(context.getResources().getDisplayMetrics().density*dp);}
    private static void measure(View view,Context context,int widthDp){
        view.measure(View.MeasureSpec.makeMeasureSpec(px(context,widthDp),View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        view.layout(0,0,view.getMeasuredWidth(),view.getMeasuredHeight());
        assertTrue(view.isAttachedToWindow());
    }
    private static Field field(Class<?> type,String name)throws Exception{Field f=type.getDeclaredField(name);f.setAccessible(true);return f;}
}
