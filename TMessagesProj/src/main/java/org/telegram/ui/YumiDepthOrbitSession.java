package org.telegram.ui;

import org.telegram.messenger.yumigram.style.InterfaceStyle;

/** UI selection only; never the source of truth for persisted settings. */
final class YumiDepthOrbitSession {
    static final InterfaceStyle[] STYLES = {
            InterfaceStyle.STANDARD_TELEGRAM,
            InterfaceStyle.MD3_PIXEL,
            InterfaceStyle.LIQUID_GLASS_IOS,
            InterfaceStyle.YUMI
    };
    private int account = -1;
    private long accountOwner;
    private InterfaceStyle lastCustom = InterfaceStyle.YUMI;
    private int rootIndex;
    private int styleIndex;
    private boolean stylesOpen;

    void bindOwner(int nextAccount, long nextOwner, InterfaceStyle actual) {
        if (account != nextAccount || accountOwner != nextOwner) {
            account = nextAccount;
            accountOwner = nextOwner;
            lastCustom = InterfaceStyle.YUMI;
            stylesOpen = false;
            rootIndex = 0;
            styleIndex = 0;
        }
        observe(actual);
    }

    void observe(InterfaceStyle actual) {
        if (actual != null && actual != InterfaceStyle.STANDARD_TELEGRAM) lastCustom = actual;
    }

    static int indexOf(InterfaceStyle style) {
        for (int i = 0; i < STYLES.length; i++) if (STYLES[i] == style) return i;
        return 0;
    }

    boolean stylesOpen() { return stylesOpen; }
    int selectedIndex() { return stylesOpen ? styleIndex : rootIndex; }

    void select(int index, int rootCount) {
        if (stylesOpen) {
            if (index >= 0 && index < STYLES.length) styleIndex = index;
        } else if (index >= 0 && index < rootCount) rootIndex = index;
    }

    void openStyles(InterfaceStyle actual) {
        observe(actual);
        styleIndex = indexOf(actual);
        stylesOpen = true;
    }

    void closeStyles() { stylesOpen = false; }

    InterfaceStyle rootToggleTarget(InterfaceStyle actual) {
        observe(actual);
        return actual == InterfaceStyle.STANDARD_TELEGRAM
                ? lastCustom : InterfaceStyle.STANDARD_TELEGRAM;
    }

    InterfaceStyle nestedToggleTarget(int index, InterfaceStyle actual) {
        if (index < 0 || index >= STYLES.length) return actual;
        observe(actual);
        InterfaceStyle candidate = STYLES[index];
        if (candidate == actual) return InterfaceStyle.STANDARD_TELEGRAM;
        return candidate;
    }
}
