package org.telegram.ui;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.view.View;
import android.widget.FrameLayout;

/** Real test-window attachment, without entering an authenticated application Activity. */
final class AttachedInterfaceTestHost implements AutoCloseable {
    private final Instrumentation instrumentation;
    private final Activity activity;
    private FrameLayout container;

    private AttachedInterfaceTestHost(Instrumentation instrumentation, Activity activity) {
        this.instrumentation = instrumentation;
        this.activity = activity;
    }

    static AttachedInterfaceTestHost launch(Instrumentation instrumentation) {
        Intent intent = new Intent().setClassName(instrumentation.getTargetContext().getPackageName(),
                "org.telegram.ui.InterfaceQaActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Activity activity = instrumentation.startActivitySync(intent);
        AttachedInterfaceTestHost host = new AttachedInterfaceTestHost(instrumentation, activity);
        try {
            instrumentation.runOnMainSync(() -> {
                host.container = new FrameLayout(activity);
                activity.setContentView(host.container);
            });
            instrumentation.waitForIdleSync();
            if (!host.container.isAttachedToWindow()) {
                throw new AssertionError("The isolated test Activity has no attached content window");
            }
            return host;
        } catch (RuntimeException | Error failure) {
            host.close();
            throw failure;
        }
    }

    /** Called on the main thread before measuring or querying the view's accessibility node. */
    void attach(View view) {
        container.removeAllViews();
        container.addView(view, new FrameLayout.LayoutParams(-1, -1));
        if (!view.isAttachedToWindow()) throw new AssertionError("Test view is not attached");
    }

    @Override
    public void close() {
        instrumentation.runOnMainSync(activity::finish);
        instrumentation.waitForIdleSync();
    }
}
