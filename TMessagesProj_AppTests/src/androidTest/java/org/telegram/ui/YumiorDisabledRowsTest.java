package org.telegram.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.concurrent.FutureTask;

import static org.junit.Assert.*;

/** Actual native grouped row label colors, theme refresh and enabled-state recycling; isolated fixture data only. */
public class YumiorDisabledRowsTest {
    @Test
    public void disabledSolidInkAndCurrentRoleRestoredAfterThemeAndFlatRebind() throws Exception {
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        Context context=inst.getTargetContext();
        assertEquals("me.yumigram.app.web.pickerqa",context.getPackageName());
        try (AttachedInterfaceTestHost host=AttachedInterfaceTestHost.launch(inst)) {
            FutureTask<Void> task=new FutureTask<>(()->{
                ClassLoader loader=context.getClassLoader();
                Class<?> theme=loader.loadClass("org.telegram.ui.ActionBar.Theme");
                Class<?> provider=loader.loadClass("org.telegram.ui.ActionBar.Theme$ResourcesProvider");
                Class<?> tokensType=loader.loadClass("org.telegram.ui.Components.yumior.YumiorTokens");
                Class<?> bridgeType=loader.loadClass("org.telegram.ui.Components.yumior.YumiorControls");
                int primary=theme.getField("key_windowBackgroundWhiteBlackText").getInt(null);
                int secondary=theme.getField("key_windowBackgroundWhiteGrayText").getInt(null);
                int accent=theme.getField("key_windowBackgroundWhiteBlueText").getInt(null);
                int red=theme.getField("key_text_RedRegular").getInt(null);
                int redBold=theme.getField("key_text_RedBold").getInt(null);
                int icon=theme.getField("key_windowBackgroundWhiteGrayIcon").getInt(null);
                int accent4=theme.getField("key_windowBackgroundWhiteBlueText4").getInt(null);
                boolean[] dark={false};
                Object base=Proxy.newProxyInstance(loader,new Class<?>[]{provider},(self,method,args)->{
                    switch(method.getName()){
                        case "getColor":
                        case "getCurrentColor":
                        case "getColorOrDefault":
                            int key=(Integer)args[0];
                            int ink=dark[0]?0xff999999:0xff767676;
                            return key==primary||key==secondary?ink:key==accent?(dark[0]?0xff55eeaa:0xff5555aa)
                                    :key==red?(dark[0]?0xffff8888:0xffaa3333):dark[0]?0xff101010:0xffffffff;
                        case "isDark":return dark[0];
                        case "isCompactMode":
                        case "hasGradientService":return false;
                        case "getPaint":return new android.graphics.Paint();
                        case "equals":return self==args[0];
                        case "hashCode":return System.identityHashCode(self);
                        case "toString":return "Synthetic disabled-row palette";
                        default:return null;
                    }
                });
                Object bridge=bridgeType.getConstructor(provider).newInstance(base);
                Method getTokens=bridgeType.getMethod("getTokens");
                Method refresh=bridgeType.getMethod("refresh");
                Method contrast=tokensType.getMethod("contrast",int.class,int.class);
                Method updateTree=loader.loadClass("org.telegram.ui.ActionBar.ThemeBind").getMethod("updateTree",View.class,boolean.class);

                for (int kind=0;kind<3;kind++) {
                    dark[0]=false;refresh.invoke(bridge);
                    Class<?> type=loader.loadClass("org.telegram.ui.Cells."+new String[]{"TextCell","TextCheckCell","DialogRadioCell"}[kind]);
                    ViewGroup row=(ViewGroup)(kind==0
                            ?type.getConstructor(Context.class,provider).newInstance(context,bridge)
                            :kind==1?type.getConstructor(Context.class,int.class,boolean.class,provider).newInstance(context,21,false,bridge)
                            :type.getConstructor(Context.class,boolean.class,provider).newInstance(context,false,bridge));
                    type.getMethod("setTideGroupedRow",boolean.class).invoke(row,true);
                    if(kind==0){
                        type.getMethod("setTextAndValue",CharSequence.class,CharSequence.class,boolean.class)
                                .invoke(row,"Apply appearance","Current value",false);
                        type.getMethod("setColors",int.class,int.class).invoke(row,icon,accent4);
                    }else if(kind==1){
                        type.getMethod("setTextAndValueAndCheck",String.class,String.class,boolean.class,boolean.class,boolean.class)
                                .invoke(row,"Enable option","Current value",true,true,false);
                    }else{
                        type.getMethod("setScalableText",boolean.class).invoke(row,true);
                        type.getMethod("setTextAndValue",CharSequence.class,CharSequence.class,boolean.class,boolean.class)
                                .invoke(row,"Choose option","Current value",true,false);
                    }
                    row.setClickable(true);
                    row.setFocusable(true);
                    host.attach(row);
                    measure(row);
                    int enabledRole=kind==0?accent4:primary;
                    View title=(View)field(row,"textView");
                    View value=(View)field(row,"valueTextView");
                    assertEquals(bridgeType.getMethod("getColor",int.class).invoke(bridge,enabledRole),textColor(title));
                    setEnabled(row,kind,false);
                    Object light=getTokens.invoke(bridge);
                    verifyDisabled(row,title,value,light,tokensType,contrast);
                    // Drawing must not reintroduce a fractional disabled value alpha.
                    Bitmap bitmap=Bitmap.createBitmap(row.getWidth(),row.getHeight(),Bitmap.Config.ARGB_8888);
                    try{row.draw(new Canvas(bitmap));}finally{bitmap.recycle();}
                    assertEquals(1f,value.getAlpha(),0f);

                    // Live theme refresh while disabled, without writing preferences.
                    dark[0]=true;refresh.invoke(bridge);updateTree.invoke(null,row,false);
                    Object night=getTokens.invoke(bridge);
                    verifyDisabled(row,title,value,night,tokensType,contrast);

                    setEnabled(row,kind,true);
                    assertTrue(row.isEnabled());
                    assertEquals(1f,title.getAlpha(),0f);
                    assertEquals(bridgeType.getMethod("getColor",int.class).invoke(bridge,enabledRole),textColor(title));
                    if(kind==0){
                        type.getMethod("setColors",int.class,int.class).invoke(row,icon,redBold);
                        updateTree.invoke(null,row,false);
                        assertEquals(bridgeType.getMethod("getColor",int.class).invoke(bridge,redBold),textColor(title));
                    }
                    // The real grouped->flat path reuses the native control.
                    setEnabled(row,kind,false);
                    type.getMethod("setTideGroupedRow",boolean.class).invoke(row,false);
                    setEnabled(row,kind,true);
                    if(kind!=0){
                        View indicator=(View)field(row,kind==1?"checkBox":"radioButton");
                        assertTrue("flat enabled row retained obsolete child disabled state",indicator.isEnabled());
                    }
                    assertTrue(row.isEnabled());
                    assertEquals(1f,title.getAlpha(),0f);
                    assertEquals(bridgeType.getMethod("getColor",int.class).invoke(bridge,kind==0?redBold:enabledRole),textColor(title));
                }
                return null;
            });
            inst.runOnMainSync(task);
            task.get();
        }
    }

    private static void setEnabled(View row,int kind,boolean enabled)throws Exception{
        if(kind==1) row.getClass().getMethod("setEnabled",boolean.class,ArrayList.class).invoke(row,enabled,null);
        else row.getClass().getMethod("setEnabled",boolean.class,boolean.class).invoke(row,enabled,false);
    }

    private static void measure(View row){
        int width=Math.round(320*row.getResources().getDisplayMetrics().density);
        row.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        row.layout(0,0,row.getMeasuredWidth(),row.getMeasuredHeight());
        assertTrue(row.isAttachedToWindow());
    }

    private static Object field(Object row,String name)throws Exception{
        Field f=row.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(row);
    }

    private static int textColor(View v)throws Exception{
        return v instanceof TextView?((TextView)v).getCurrentTextColor():(Integer)v.getClass().getMethod("getTextColor").invoke(v);
    }

    private static void verifyDisabled(View row,View title,View value,Object palette,Class<?> tokens,Method contrast)throws Exception{
        int ink=tokens.getField("disabledInk").getInt(palette);
        int surface=tokens.getField("sectionSurface").getInt(palette);
        assertFalse(row.isEnabled());
        assertEquals(1f,title.getAlpha(),0f);
        assertEquals(1f,value.getAlpha(),0f);
        assertEquals(ink,textColor(title));
        assertEquals(ink,textColor(value));
        assertTrue((Double)contrast.invoke(null,textColor(title),surface)>=4.5);
        assertTrue((Double)contrast.invoke(null,textColor(value),surface)>=4.5);
        AccessibilityNodeInfo node=row.createAccessibilityNodeInfo();
        try{
            assertFalse(node.isEnabled());
            assertFalse(node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK));
        }finally{node.recycle();}
    }
}
