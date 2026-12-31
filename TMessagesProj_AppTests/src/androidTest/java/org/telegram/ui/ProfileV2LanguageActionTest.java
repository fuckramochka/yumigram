package org.telegram.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tlgen.*;
import org.telegram.ui.Components.ProfileActionsView;

import java.lang.reflect.Method;
import java.util.concurrent.FutureTask;

import static org.junit.Assert.*;

/**
 * Opt-in signed-out QA: actual attached V2 action view, bundled language loader,
 * global reload notification, and recreated view. Does not create ProfileActivity
 * or impersonate an account. Synthetic peers are never inserted into controllers.
 */
public class ProfileV2LanguageActionTest {
    private static final String[] CODES = {"en", "uk", "ru", "de", "en"};
    private static final String[] MORE = {"More", "Ще", "Ещё", "Mehr", "More"};

    @Test
    public void retainedAndRecreatedActionsFollowBundledLanguageAndAvailability() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context target = instrumentation.getTargetContext();
        assertEquals("me.yumigram.app.web.pickerqa", target.getPackageName());
        LocaleController locale = LocaleController.getInstance();
        FutureTask<LocaleController.LocaleInfo> preflight = new FutureTask<>(() -> {
            assertEquals("No authenticated fixtures", 0, UserConfig.getActivatedAccountsCount());
            // Require the existing offline-only built-in guard before touching global language state.
            Method bundled = LocaleController.class.getDeclaredMethod("canApplyBundledLanguage", LocaleController.LocaleInfo.class);
            bundled.setAccessible(true);
            for (String code : CODES) {
                LocaleController.LocaleInfo info = locale.getLanguageFromDict(code);
                assertNotNull("Built-in locale " + code, info);
                assertEquals("Offline locale required: " + code, Boolean.TRUE, bundled.invoke(locale, info));
            }
            LocaleController.LocaleInfo initial = locale.getCurrentLocaleInfo();
            assertNotNull(initial);
            assertEquals("Initial locale must be restorable without network", Boolean.TRUE, bundled.invoke(locale, initial));
            return initial;
        });
        instrumentation.runOnMainSync(preflight);
        LocaleController.LocaleInfo initial = preflight.get();

        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(instrumentation)) {
            for (boolean calls : new boolean[]{false, true}) {
                FutureTask<Fixture> create = new FutureTask<>(() -> {
                    TLGen_User_user other = synthetic(false);
                    assertFalse(UserObject.isUserSelf(other));
                    Fixture retained = new Fixture(target, calls);
                    host.attach(retained.view);
                    return retained;
                });
                instrumentation.runOnMainSync(create);
                Fixture retained = create.get();
                instrumentation.waitForIdleSync();
                // Isolated host has no ProfileActivity. Its observer forwards the
                // real global broadcast to the actual production component.
                final int[] reloads = {0};
                NotificationCenter.NotificationCenterDelegate observer = (id, account, args) -> {
                    if (id == NotificationCenter.reloadInterface) {
                        reloads[0]++;
                        retained.view.refreshProfileV2Language();
                    }
                };
                instrumentation.runOnMainSync(() -> NotificationCenter.getGlobalInstance()
                        .addObserver(observer, NotificationCenter.reloadInterface));
                try {
                    for (int i = 0; i < CODES.length; i++) {
                        final String code = CODES[i], more = MORE[i];
                        final int previousReloads = reloads[0];
                        // init=true avoids ConnectionsManager.setLangCode; override=false
                        // avoids overwriting the install's persisted language.
                        instrumentation.runOnMainSync(() ->
                                locale.applyLanguage(locale.getLanguageFromDict(code), false, true, 0));
                        instrumentation.waitForIdleSync();
                        FutureTask<Fixture> verify = new FutureTask<>(() -> {
                            assertEquals(code, locale.getCurrentLocale().getLanguage());
                            assertTrue("Global language reload delivered", reloads[0] > previousReloads);
                            retained.verify(more, true);
                            Fixture recreated = new Fixture(target, calls);
                            host.attach(recreated.view);
                            return recreated;
                        });
                        instrumentation.runOnMainSync(verify);
                        Fixture recreated = verify.get();
                        instrumentation.waitForIdleSync();

                        FutureTask<Void> reopen = new FutureTask<>(() -> {
                            recreated.verify(more, true);
                            host.attach(retained.view);
                            retained.verify(more, false);
                            return null;
                        });
                        instrumentation.runOnMainSync(reopen);
                        reopen.get();
                        instrumentation.waitForIdleSync();
                    }
                    // Verify the same retained component follows the mute-state label.
                    instrumentation.runOnMainSync(() -> retained.view.setNotifications(false));
                    instrumentation.waitForIdleSync();
                    FutureTask<Void> mute = new FutureTask<>(() -> {
                        retained.verify("More", false);
                        retained.verifyLabel(ProfileActionsView.KEY_NOTIFICATION, LocaleController.getString(R.string.ProfileButtonUnmute));
                        return null;
                    });
                    instrumentation.runOnMainSync(mute);
                    mute.get();
                } finally {
                    instrumentation.runOnMainSync(() -> NotificationCenter.getGlobalInstance()
                            .removeObserver(observer, NotificationCenter.reloadInterface));
                }
            }
            // Self vs other classification is exercised on synthetic TL data only,
            // not on a signed-in ProfileActivity; own-profile action strip is
            // intentionally hidden by that Activity and requires its real route.
            assertTrue(UserObject.isUserSelf(synthetic(true)));
            assertFalse(UserObject.isUserSelf(synthetic(false)));
            assertEquals(0, UserConfig.getActivatedAccountsCount());
        } finally {
            instrumentation.runOnMainSync(() -> locale.applyLanguage(initial, false, true, 0));
            instrumentation.waitForIdleSync();
        }
    }

    private static TLGen_User_user synthetic(boolean self) {
        TLGen_User_user user = new TLGen_User_user();
        user.id = 987654321L;
        user.first_name = "Synthetic";
        user.last_name = "QA";
        user.self = self;
        return user;
    }

    private static final class Fixture {
        final ProfileActionsView view;
        final int width, height;
        final boolean calls;
        int clickCount, lastKey = -1;

        Fixture(Context context, boolean calls) {
            this.calls = calls;
            float density = context.getResources().getDisplayMetrics().density;
            width = (int) Math.ceil(360 * density);
            height = (int) Math.ceil(107 * density);
            view = new ProfileActionsView(context, height, true);
            view.mode = ProfileActionsView.MODE_USER;
            view.setOnActionClickListener((key, x, y) -> {
                clickCount++;
                lastKey = key;
            });
            view.beginApplyingActions();
            view.set(ProfileActionsView.KEY_MESSAGE, true);
            view.set(ProfileActionsView.KEY_CALL, calls);
            view.set(ProfileActionsView.KEY_VIDEO, calls);
            view.setNotifications(true);
            view.commitActions();
        }

        void verify(String more, boolean click) {
            view.clipHeight = -1f;
            view.updatePosition(0f, height);
            view.setAlpha(1f);
            view.setVisibility(View.VISIBLE);
            view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            view.layout(0, 0, width, height);
            Bitmap image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            try {
                view.draw(new Canvas(image));
            } finally {
                image.recycle();
            }
            AccessibilityNodeProvider provider = view.getAccessibilityNodeProvider();
            AccessibilityNodeInfo own = provider.createAccessibilityNodeInfo(AccessibilityNodeProvider.HOST_VIEW_ID);
            assertNotNull(own);
            try {
                assertEquals(calls ? 5 : 3, own.getChildCount());
            } finally {
                own.recycle();
            }
            verifyLabel(ProfileActionsView.KEY_MORE, more);
            verifyLabel(ProfileActionsView.KEY_MESSAGE, LocaleController.getString(R.string.ProfileActionsMessage));
            if (calls) {
                verifyLabel(ProfileActionsView.KEY_CALL, LocaleController.getString(R.string.ProfileActionsCall));
                verifyLabel(ProfileActionsView.KEY_VIDEO, LocaleController.getString(R.string.ProfileActionsVideo));
            } else {
                assertNull(provider.createAccessibilityNodeInfo(ProfileActionsView.KEY_CALL));
                assertNull(provider.createAccessibilityNodeInfo(ProfileActionsView.KEY_VIDEO));
            }

            if (click) {
                verifyLabel(ProfileActionsView.KEY_NOTIFICATION, LocaleController.getString(R.string.ProfileButtonMute));
                int before = clickCount;
                assertTrue(provider.performAction(ProfileActionsView.KEY_MORE,
                        AccessibilityNodeInfo.ACTION_CLICK, null));
                assertEquals(before + 1, clickCount);
                assertEquals(ProfileActionsView.KEY_MORE, lastKey);
            }
        }

        void verifyLabel(int key, String expected) {
            AccessibilityNodeInfo item = view.getAccessibilityNodeProvider().createAccessibilityNodeInfo(key);
            assertNotNull("Action " + key, item);
            try {
                assertEquals(expected, String.valueOf(item.getText()));
                assertTrue(item.isClickable() && item.isVisibleToUser());
                Rect bounds = new Rect();
                item.getBoundsInParent(bounds);
                assertTrue(!bounds.isEmpty() && bounds.left >= 0 && bounds.top >= 0
                        && bounds.right <= width && bounds.bottom <= height);
            } finally {
                item.recycle();
            }
        }
    }
}
