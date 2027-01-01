package org.telegram.ui;

import java.util.Arrays;

import org.telegram.messenger.yumigram.style.InterfaceStyle;

/** Account-scoped UI navigation/selection only, never persisted setting state. */
final class YumiDepthOrbitSession {
    enum Scope {
        ROOT, FUNCTIONS, VISUAL, OTHER, STYLES;

        Scope parent() {
            return switch (this) {
                case ROOT -> null;
                case FUNCTIONS, VISUAL, OTHER -> ROOT;
                case STYLES -> VISUAL;
            };
        }

        int depth() { return this == ROOT ? 0 : this == STYLES ? 2 : 1; }
    }

    static final InterfaceStyle[] STYLES = {
            InterfaceStyle.STANDARD_TELEGRAM,
            InterfaceStyle.MD3_PIXEL,
            InterfaceStyle.LIQUID_GLASS_IOS,
            InterfaceStyle.YUMI
    };

    private int account = -1;
    private long accountOwner;
    private Scope scope = Scope.ROOT;
    private final int[] selections = new int[Scope.values().length];
    private boolean stylesVisited;

    void bindOwner(int nextAccount, long nextOwner, InterfaceStyle actual) {
        if (account != nextAccount || accountOwner != nextOwner) {
            account = nextAccount;
            accountOwner = nextOwner;
            scope = Scope.ROOT;
            Arrays.fill(selections, 0);
            stylesVisited = false;
        }
        if (!stylesVisited) selections[Scope.STYLES.ordinal()] = indexOf(actual);
    }

    static int indexOf(InterfaceStyle style) {
        for (int i = 0; i < STYLES.length; i++) if (STYLES[i] == style) return i;
        return 0;
    }

    Scope scope() { return scope; }
    int depth() { return scope.depth(); }
    int selectedIndex() { return selections[scope.ordinal()]; }

    void select(int index, int count) {
        if (index >= 0 && index < count) selections[scope.ordinal()] = index;
    }

    boolean openScope(Scope next, InterfaceStyle actual) {
        if (next == null || next.parent() != scope) return false;
        if (next == Scope.STYLES && !stylesVisited) {
            selections[next.ordinal()] = indexOf(actual);
            stylesVisited = true;
        }
        scope = next;
        return true;
    }

    boolean closeScope() {
        Scope parent = scope.parent();
        if (parent == null) return false;
        scope = parent;
        return true;
    }

    InterfaceStyle nestedToggleTarget(int index, InterfaceStyle actual) {
        if (scope != Scope.STYLES || index < 0 || index >= STYLES.length) return actual;
        InterfaceStyle candidate = STYLES[index];
        return candidate == actual ? InterfaceStyle.STANDARD_TELEGRAM : candidate;
    }
}
