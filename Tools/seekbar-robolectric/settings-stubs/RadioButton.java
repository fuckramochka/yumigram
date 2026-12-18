package org.telegram.ui.Components;

import android.content.Context;
import android.view.View;

/** Use the real label layout; the decorative radio mark needs only its bounds. */
public class RadioButton extends View {
    private boolean checked;

    public RadioButton(Context context) { super(context); }
    public void setSize(int size) {}
    public void setChecked(boolean checked, boolean animated) { this.checked = checked; }
    public boolean isChecked() { return checked; }
}
