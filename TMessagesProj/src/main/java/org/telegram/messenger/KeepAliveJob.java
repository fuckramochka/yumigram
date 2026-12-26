/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.messenger;

import android.content.Intent;

import org.telegram.messenger.support.JobIntentService;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;

public class KeepAliveJob extends JobIntentService {

    private static final String EXTRA_ADMISSION = "org.telegram.messenger.keep_alive_admission";
    private static CountDownLatch countDownLatch;
    // Unique reservation, not a boolean shared by every queued Intent. A
    // delayed/re-delivered work item must never claim a later push's job.
    private static String pendingAdmission;
    private static final Object sync = new Object();

    public static void startJob() {
        Utilities.globalQueue.postRunnable(() -> {
            final String admission;
            synchronized (sync) {
                if (pendingAdmission != null || countDownLatch != null) {
                    return;
                }
                admission = UUID.randomUUID().toString();
                pendingAdmission = admission;
            }
            boolean admitted = false;
            try {
                if (BuildVars.LOGS_ENABLED) {
                    FileLog.d("starting keep-alive job");
                }
                admitted = enqueueWorkChecked(ApplicationLoader.applicationContext,
                        KeepAliveJob.class, 1000, new Intent().putExtra(EXTRA_ADMISSION, admission));
            } catch (Exception ignore) {
                // The platform can reject service/job admission. Never leave
                // a rejected reservation blocking the next genuine push.
            } finally {
                if (!admitted) {
                    synchronized (sync) {
                        // If work actually entered concurrently (for example
                        // a scheduler result was lost), it owns its existing
                        // latch and existing timeout. Otherwise retire only
                        // this exact failed pending reservation.
                        if (admission.equals(pendingAdmission) && countDownLatch == null) {
                            pendingAdmission = null;
                        }
                    }
                    if (BuildVars.LOGS_ENABLED) {
                        FileLog.d("keep-alive job admission failed");
                    }
                }
            }
        });
    }

    private static void finishJobInternal() {
        synchronized (sync) {
            if (countDownLatch != null) {
                if (BuildVars.LOGS_ENABLED) {
                    FileLog.d("finish keep-alive job");
                }
                countDownLatch.countDown();
            }
            if (pendingAdmission != null) {
                if (BuildVars.LOGS_ENABLED) {
                    FileLog.d("finish queued keep-alive job");
                }
                pendingAdmission = null;
            }
        }
    }

    public static void finishJob() {
        Utilities.globalQueue.postRunnable(KeepAliveJob::finishJobInternal);
    }

    @Override
    protected void onHandleWork(Intent intent) {
        final String admission = intent.getStringExtra(EXTRA_ADMISSION);
        final CountDownLatch latch;
        synchronized (sync) {
            if (admission == null || !admission.equals(pendingAdmission) || countDownLatch != null) {
                return;
            }
            latch = new CountDownLatch(1);
            countDownLatch = latch;
        }
        // Bind the existing 60s timeout to this specific work. A delayed
        // callback from a retired job may not finish a newer admission.
        final Runnable finishByTimeout = () -> {
            synchronized (sync) {
                if (countDownLatch == latch) {
                    finishJobInternal();
                }
            }
        };
        boolean interrupted = false;
        try {
            if (BuildVars.LOGS_ENABLED) {
                FileLog.d("started keep-alive job");
            }
            // If the existing timeout cannot be posted, don't enter an
            // unbounded await. The next real push is free to try again.
            if (Utilities.globalQueue.postRunnable(finishByTimeout, 60 * 1000)) {
                latch.await();
            }
        } catch (InterruptedException e) {
            // Defer restoring the flag until the queued timeout is removed;
            // DispatchQueue itself waits on a latch during cancellation.
            interrupted = true;
        } catch (RuntimeException e) {
            if (BuildVars.LOGS_ENABLED) {
                FileLog.d("keep-alive timeout queue failed");
            }
        } finally {
            try {
                Utilities.globalQueue.cancelRunnable(finishByTimeout);
            } finally {
                synchronized (sync) {
                    if (countDownLatch == latch) {
                        countDownLatch = null;
                        if (admission.equals(pendingAdmission)) {
                            pendingAdmission = null;
                        }
                    }
                }
                try {
                    if (BuildVars.LOGS_ENABLED) {
                        FileLog.d("ended keep-alive job");
                    }
                } finally {
                    if (interrupted) Thread.currentThread().interrupt();
                }
            }
        }
    }

}
