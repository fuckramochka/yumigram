package org.telegram.ui.Components;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/** A legacy DEX may provide getTitle()Ljava/lang/String; without the newer CharSequence bridge. */
final class LegacyUniversalFragmentTitle {
    private LegacyUniversalFragmentTitle() {}

    static CharSequence resolve(Object fragment, Class<?> base, CharSequence fallback) {
        // Never reflect into the base itself: its concrete CharSequence method is this fallback.
        for (Class<?> type = fragment.getClass(); type != null && type != base; type = type.getSuperclass()) {
            try {
                for (Method method : type.getDeclaredMethods()) {
                    int mods = method.getModifiers();
                    if (!method.getName().equals("getTitle") || method.getParameterTypes().length != 0
                            || method.getReturnType() != String.class || Modifier.isStatic(mods)
                            || Modifier.isAbstract(mods) || Modifier.isPrivate(mods)) {
                        continue;
                    }
                    method.setAccessible(true);
                    Object title = method.invoke(fragment);
                    return title == null ? fallback : (String) title;
                }
            } catch (InvocationTargetException e) {
                Throwable cause = e.getCause();
                if (cause instanceof VirtualMachineError) throw (VirtualMachineError) cause;
                if (cause instanceof ThreadDeath) throw (ThreadDeath) cause;
                return fallback;
            } catch (ReflectiveOperationException | SecurityException | LinkageError e) {
                // A missing plugin dependency must not crash the settings header.
                return fallback;
            }
        }
        return fallback;
    }
}
