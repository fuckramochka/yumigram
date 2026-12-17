package org.telegram.messenger.yumigram.style;

/** A picker-local draft; only the caller's explicit Apply action may commit it. */
public final class InterfaceStyleSelection {
    public enum Status { ACTIVE, AWAITING_APPLY, PREVIEW }

    private InterfaceStyle draft;

    public InterfaceStyle selected(InterfaceStyle active) {
        return draft == null ? active : draft;
    }

    public Status status(InterfaceStyle style, InterfaceStyle active) {
        if (style == active) return Status.ACTIVE;
        return style == draft ? Status.AWAITING_APPLY : Status.PREVIEW;
    }

    public boolean stage(InterfaceStyle style, InterfaceStyle active) {
        InterfaceStyle next = style == active ? null : style;
        if (draft == next) return false;
        draft = next;
        return true;
    }

    public boolean discard() {
        if (draft == null) return false;
        draft = null;
        return true;
    }

    public InterfaceStyle takeForApply(InterfaceStyle active) {
        InterfaceStyle next = draft == active ? null : draft;
        discard();
        return next;
    }
}
