package org.telegram.ui;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.Components.YumiWheelPickerDialog;
import org.telegram.ui.Components.yumior.YumiorControls;
import org.telegram.ui.Components.yumior.YumiorTokens;

import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

/** Signed-out actual wheel layout and native radio state. Never Apply an option or show a real modal. */
public class YumiorNativeWheelControlsTest {
    private static final int CHECKED = android.R.attr.state_checked;
    @Test
    public void realWheelRtlLargeTextAndInactiveApply() throws Exception {
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        assertEquals("Use disposable QA target","me.yumigram.app.web.pickerqa",inst.getTargetContext().getPackageName());
        try(AttachedInterfaceTestHost host=AttachedInterfaceTestHost.launch(inst)) {
            FutureTask<Void> task=new FutureTask<>(()->{
                Activity activity=(Activity)field(AttachedInterfaceTestHost.class,"activity").get(host);
                boolean previous=LocaleController.isRTL;
                try {
                    for(boolean rtl:new boolean[]{false,true}){
                        LocaleController.isRTL=rtl;
                        Configuration config=new Configuration(activity.getResources().getConfiguration());
                        config.fontScale=2f;
                        config.screenWidthDp=320;
                        config.screenHeightDp=240;
                        config.setLayoutDirection(rtl?new java.util.Locale("ar"):java.util.Locale.ENGLISH);
                        ContextThemeWrapper context=new ContextThemeWrapper(activity, android.R.style.Theme_Material_Light_NoActionBar);
                        context.applyOverrideConfiguration(config);
                        YumiorControls provider=new YumiorControls(null);
                        verifyWheel(host,context,provider,rtl);
                    }
                }finally{LocaleController.isRTL=previous;}
                return null;
            });
            inst.runOnMainSync(task);
            task.get();
        }
    }

    private static void verifyWheel(AttachedInterfaceTestHost host,Context context,YumiorControls provider,
                                    boolean rtl) throws Exception {
        AtomicInteger applied=new AtomicInteger();
        List<String> labels=List.of("A long first synthetic model name which must wrap on a small display",
                "A different long model name with no truncation");
        YumiWheelPickerDialog wheel=new YumiWheelPickerDialog(context,"Synthetic models",labels,0,provider,
                (index,value)->applied.incrementAndGet());
        ScrollView scroll=(ScrollView)field(BottomSheet.class,"customView").get(wheel);
        host.attach(scroll);
        measure(scroll,context);
        LinearLayout root=(LinearLayout)scroll.getChildAt(0);
        LinearLayout choices=(LinearLayout)root.getChildAt(1);
        TextView apply=(TextView)root.getChildAt(2);
        assertEquals(2,choices.getChildCount());
        RadioButton first=(RadioButton)choices.getChildAt(0);
        RadioButton second=(RadioButton)choices.getChildAt(1);
        nativeRadio(first,rtl,true,labels.get(0));
        nativeRadio(second,rtl,false,labels.get(1));
        assertTrue("Long label wraps",first.getLineCount()>1);
        assertEquals(first.length(),first.getLayout().getLineEnd(first.getLayout().getLineCount()-1));
        assertTrue(second.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK,null));
        nativeRadio(first,rtl,false,labels.get(0));
        nativeRadio(second,rtl,true,labels.get(1));
        buttonRole(apply,true);
        assertEquals("Local staged option only, no external callback",0,applied.get());

        YumiWheelPickerDialog empty=new YumiWheelPickerDialog(context,"Synthetic empty",
                List.of(),0,provider,(index,value)->applied.incrementAndGet());
        ScrollView emptyScroll=(ScrollView)field(BottomSheet.class,"customView").get(empty);
        host.attach(emptyScroll);
        measure(emptyScroll,context);
        LinearLayout emptyRoot=(LinearLayout)emptyScroll.getChildAt(0);
        TextView disabled=(TextView)emptyRoot.getChildAt(2);
        buttonRole(disabled,false);
        YumiorTokens tokens=provider.getTokens();
        Drawable background=disabled.getBackground();
        background.setBounds(0,0,disabled.getWidth(),disabled.getHeight());
        Bitmap b=Bitmap.createBitmap(disabled.getWidth(),disabled.getHeight(),Bitmap.Config.ARGB_8888);
        try{
            background.draw(new Canvas(b));
            assertEquals("Inactive Apply uses real neutral backing",tokens.rowSurface,
                    b.getPixel(b.getWidth()/2,b.getHeight()/2));
            assertTrue(YumiorTokens.contrast(disabled.getCurrentTextColor(),tokens.rowSurface)>=4.5);
        }finally{b.recycle();}
        assertEquals(0,applied.get());
        host.attach(new View(context));
    }

    private static void nativeRadio(RadioButton row,boolean rtl,boolean checked,CharSequence label){
        Drawable marker=rtl?row.getCompoundDrawables()[2]:row.getButtonDrawable();
        assertNotNull("Actual native radio mark exists",marker);
        if(rtl){
            assertNull("No misleading left radio mark",row.getButtonDrawable());
            assertNull(row.getCompoundDrawables()[0]);
            assertTrue("Physical right compound mark reserves its real width",
                    row.getCompoundPaddingRight()>row.getPaddingRight());
        }else{
            assertNull(row.getCompoundDrawables()[2]);
            assertTrue(row.getCompoundPaddingLeft()>row.getPaddingLeft());
        }
        assertEquals(checked,row.isChecked());
        boolean markerChecked=false;
        for(int state:marker.getState())if(state==CHECKED)markerChecked=true;
        assertEquals("Same native checked state reaches moved original drawable",checked,markerChecked);
        AccessibilityNodeInfo info=row.createAccessibilityNodeInfo();
        try{
            assertEquals("android.widget.RadioButton",info.getClassName().toString());
            assertTrue(info.isCheckable());
            assertEquals(checked,info.isChecked());
            assertEquals(label.toString(),info.getText().toString());
        }finally{info.recycle();}
    }

    private static void buttonRole(TextView button,boolean enabled){
        AccessibilityNodeInfo info=button.createAccessibilityNodeInfo();
        try{assertEquals("android.widget.Button",info.getClassName().toString());assertEquals(enabled,info.isEnabled());}
        finally{info.recycle();}
    }
    private static void measure(View view,Context context){
        float d=context.getResources().getDisplayMetrics().density;
        view.measure(View.MeasureSpec.makeMeasureSpec(Math.round(320*d),View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(Math.round(240*d),View.MeasureSpec.AT_MOST));
        view.layout(0,0,view.getMeasuredWidth(),view.getMeasuredHeight());
        assertTrue(view.isAttachedToWindow());
    }
    private static Field field(Class<?> type,String name)throws NoSuchFieldException{
        Field f=type.getDeclaredField(name);f.setAccessible(true);return f;
    }
}
