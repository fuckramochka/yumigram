package org.telegram.ui;

import android.animation.ObjectAnimator;
import android.app.Instrumentation;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

/** Attached actual Switch retirement/reuse. Only synthetic checked states; no settings/account mutation. */
public class YumiorNativeSwitchLifecycleTest {
    @Test
    public void detachSettlesCheckedStateAndRetiresOnlyPlainMotion() throws Exception {
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        Context context=inst.getTargetContext();
        assertEquals("Use isolated QA target","me.yumigram.app.web.pickerqa",context.getPackageName());
        try(AttachedInterfaceTestHost host=AttachedInterfaceTestHost.launch(inst)) {
            FutureTask<Void> task=new FutureTask<>(()->{
                ClassLoader loader=context.getClassLoader();
                Class<?> cls=loader.loadClass("org.telegram.ui.Components.Switch");
                Class<?> provider=loader.loadClass("org.telegram.ui.ActionBar.Theme$ResourcesProvider");
                Class<?> theme=loader.loadClass("org.telegram.ui.ActionBar.Theme");
                Object controls=loader.loadClass("org.telegram.ui.Components.yumior.YumiorControls")
                        .getConstructor(provider).newInstance(new Object[]{null});
                View plain=(View)cls.getConstructor(Context.class,provider).newInstance(context,controls);
                cls.getMethod("setColors",int.class,int.class,int.class,int.class).invoke(plain,
                        theme.getField("key_switchTrack").getInt(null),
                        theme.getField("key_switchTrackChecked").getInt(null),
                        theme.getField("key_switchTrackBlueThumb").getInt(null),
                        theme.getField("key_switchTrackBlueThumbChecked").getInt(null));
                Method checked=cls.getMethod("setChecked",boolean.class,boolean.class);
                Method readChecked=cls.getMethod("isChecked");
                Method progress=cls.getMethod("getProgress");
                Field animation=field(cls,"checkAnimator");
                Field rawProgress=field(cls,"progress");
                Field drawRipple=field(cls,"drawRipple");
                Field ripple=field(cls,"rippleDrawable");
                Class<?> listener=loader.loadClass("org.telegram.ui.Components.Switch$OnCheckedChangeListener");
                AtomicInteger events=new AtomicInteger();
                cls.getMethod("setOnCheckedChangeListener",listener).invoke(plain,
                        Proxy.newProxyInstance(loader,new Class<?>[]{listener},(proxy,method,args)->{
                            if(method.getName().equals("onCheckedChanged"))events.incrementAndGet();
                            return null;
                        }));
                host.attach(plain);
                checked.invoke(plain,true,true);
                ObjectAnimator first=(ObjectAnimator)animation.get(plain);
                checked.invoke(plain,false,true);
                if(first!=null)assertFalse("Prior animation canceled on rapid reversal",first.isStarted());
                assertEquals(2,events.get());
                ObjectAnimator off=activeTransition(plain,animation,rawProgress,.33f,0f);
                cls.getMethod("setDrawRipple",boolean.class).invoke(plain,true);
                host.attach(new View(context));
                assertFalse(plain.isAttachedToWindow());
                assertFalse(off.isStarted());
                assertNull(animation.get(plain));
                assertEquals(0f,(Float)progress.invoke(plain),0f);
                assertFalse((Boolean)readChecked.invoke(plain));
                assertFalse(drawRipple.getBoolean(plain));
                Drawable oldRipple=(Drawable)ripple.get(plain);
                assertNotNull(oldRipple);
                for(int state:oldRipple.getState())assertNotEquals(android.R.attr.state_pressed,state);
                assertEquals(2,events.get());

                host.attach(plain);
                checked.invoke(plain,false,true);
                assertEquals("Same checked state on reuse does not dispatch",2,events.get());
                checked.invoke(plain,true,true);
                ObjectAnimator on=activeTransition(plain,animation,rawProgress,.57f,1f);
                host.attach(new View(context));
                assertFalse(on.isStarted());
                assertNull(animation.get(plain));
                assertTrue((Boolean)readChecked.invoke(plain));
                assertEquals(1f,(Float)progress.invoke(plain),0f);
                assertEquals("Detach never mutates the logical setting",3,events.get());

                // Stock controls retain their original animation detach behavior.
                View stock=(View)cls.getConstructor(Context.class,provider).newInstance(context,null);
                host.attach(stock);
                checked.invoke(stock,true,true);
                ObjectAnimator legacy=activeTransition(stock,animation,rawProgress,.43f,1f);
                try {
                    host.attach(new View(context));
                    assertSame("No stock lifecycle mutation",legacy,animation.get(stock));
                    assertTrue(legacy.isStarted());
                } finally {legacy.cancel();}
                return null;
            });
            inst.runOnMainSync(task);
            task.get();
        }
    }

    private static ObjectAnimator activeTransition(View view,Field animation,Field rawProgress,float from,float to)throws Exception{
        ObjectAnimator current=(ObjectAnimator)animation.get(view);
        if(current==null){
            // If this isolated device has reduced motion/animators disabled,
            // create a synthetic in-flight Android animator to exercise detach
            // cleanup deterministically without changing its system settings.
            current=ObjectAnimator.ofFloat(view,"progress",from,to);
            current.setDuration(10000);
            current.start();
            animation.set(view,current);
        }
        rawProgress.setFloat(view,from);
        assertTrue(current.isStarted());
        return current;
    }

    private static Field field(Class<?> type,String key)throws Exception{
        Field f=type.getDeclaredField(key);f.setAccessible(true);return f;
    }
}
