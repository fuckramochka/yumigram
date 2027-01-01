package org.telegram.ui;

import java.util.Arrays;
import java.util.List;

import org.telegram.messenger.yumigram.style.InterfaceStyle;

/** Account-scoped UI navigation/selection only, never persisted setting state. */
final class YumiDepthOrbitSession {
    /** Stable identities: the additional Interface settings route is not a style. */
    enum Node {
        FUNCTIONS, VISUAL, OTHER,
        PLUGINS, AI, CHAT_BEHAVIOR, TIKTOK, PRIVACY, NOTIFICATIONS,
        PROFILE, INTERFACES, PLAYER, THEME, REDUCED_MOTION, BADGES,
        UPDATE, DIAGNOSTICS, ABOUT, DEVELOPER, DATA, HISTORY,
        STANDARD(InterfaceStyle.STANDARD_TELEGRAM), PIXEL(InterfaceStyle.MD3_PIXEL),
        GLASS(InterfaceStyle.LIQUID_GLASS_IOS), YUMI(InterfaceStyle.YUMI), INTERFACE_SETTINGS,
        BACKUP, RESET;

        private final InterfaceStyle style;
        Node() { this(null); }
        Node(InterfaceStyle style) { this.style = style; }
        InterfaceStyle style() { return style; }

        Scope childScope() {
            return switch (this) {
                case FUNCTIONS -> Scope.FUNCTIONS;
                case VISUAL -> Scope.VISUAL;
                case OTHER -> Scope.OTHER;
                case INTERFACES -> Scope.STYLES;
                case DATA -> Scope.DATA;
                default -> null;
            };
        }
    }

    enum Scope {
        ROOT(Node.FUNCTIONS, Node.VISUAL, Node.OTHER),
        FUNCTIONS(Node.PLUGINS, Node.AI, Node.CHAT_BEHAVIOR, Node.TIKTOK, Node.PRIVACY, Node.NOTIFICATIONS),
        VISUAL(Node.PROFILE, Node.INTERFACES, Node.PLAYER, Node.THEME, Node.REDUCED_MOTION, Node.BADGES),
        OTHER(Node.UPDATE, Node.DIAGNOSTICS, Node.ABOUT, Node.DEVELOPER, Node.DATA, Node.HISTORY),
        STYLES(Node.STANDARD, Node.PIXEL, Node.GLASS, Node.YUMI, Node.INTERFACE_SETTINGS),
        DATA(Node.BACKUP, Node.RESET);

        private final List<Node> nodes;
        Scope(Node... nodes) { this.nodes = List.of(nodes); }
        List<Node> nodes() { return nodes; }

        Scope parent() {
            return switch (this) {
                case ROOT -> null;
                case FUNCTIONS, VISUAL, OTHER -> ROOT;
                case STYLES -> VISUAL;
                case DATA -> OTHER;
            };
        }

        int depth() { return parent() == null ? 0 : parent().depth() + 1; }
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
    private final Node[] selections = new Node[Scope.values().length];
    private boolean stylesVisited;

    void bindOwner(int nextAccount, long nextOwner, InterfaceStyle actual) {
        if (account != nextAccount || accountOwner != nextOwner) {
            account = nextAccount;
            accountOwner = nextOwner;
            scope = Scope.ROOT;
            Arrays.fill(selections, null);
            stylesVisited = false;
        }
        if (!stylesVisited) selections[Scope.STYLES.ordinal()] = styleNode(actual);
    }

    private static Node styleNode(InterfaceStyle actual) {
        for (Node node : Scope.STYLES.nodes()) if (node.style() != null && node.style() == actual) return node;
        return Node.STANDARD;
    }

    static int indexOf(InterfaceStyle style) {
        return Scope.STYLES.nodes().indexOf(styleNode(style));
    }

    Scope scope() { return scope; }
    int depth() { return scope.depth(); }
    int selectedIndex() {
        Node selected = selections[scope.ordinal()];
        return selected == null ? 0 : Math.max(0, scope.nodes().indexOf(selected));
    }

    void select(int index, int count) {
        if (index >= 0 && index < count && index < scope.nodes().size()) {
            selections[scope.ordinal()] = scope.nodes().get(index);
        }
    }

    boolean openScope(Scope next, InterfaceStyle actual) {
        if (next == null || next.parent() != scope) return false;
        if (next == Scope.STYLES && !stylesVisited) {
            selections[next.ordinal()] = styleNode(actual);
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
        if (scope != Scope.STYLES || index < 0 || index >= scope.nodes().size()) return actual;
        InterfaceStyle candidate = scope.nodes().get(index).style();
        if (candidate == null) return actual;
        return candidate == actual ? InterfaceStyle.STANDARD_TELEGRAM : candidate;
    }
}
