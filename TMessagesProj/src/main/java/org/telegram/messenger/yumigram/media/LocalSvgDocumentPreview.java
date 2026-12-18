package org.telegram.messenger.yumigram.media;

import android.app.Activity;
import android.graphics.Bitmap;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructStat;
import android.widget.ImageView;
import java.io.InputStream;
import java.io.IOException;
import java.io.FileDescriptor;
import java.util.concurrent.atomic.AtomicBoolean;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;

public final class LocalSvgDocumentPreview {
    private static final AtomicBoolean IN_FLIGHT = new AtomicBoolean();
    private LocalSvgDocumentPreview() {}

    private static boolean owns(Activity activity, BaseFragment fragment, int account, long owner) {
        return owner > 0 && activity != null && !activity.isFinishing() && !activity.isDestroyed()
                && fragment != null && fragment.getParentActivity() == activity
                && fragment.getParentLayout() != null && fragment.getParentLayout().getLastFragment() == fragment
                && fragment.getCurrentAccount() == account && UserConfig.selectedAccount == account
                && UserConfig.getInstance(account).getClientUserId() == owner;
    }

    public static void show(MessageObject message, Activity activity, BaseFragment fragment) {
        int account=message.currentAccount;
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) return;
        long owner=UserConfig.getInstance(account).getClientUserId();
        if (!owns(activity, fragment, account, owner) || !IN_FLIGHT.compareAndSet(false,true)) return;
        final TLRPC.Message attachment=message.messageOwner;
        final TLRPC.Document document=message.getDocument();
        if (!eligible(message, attachment, document)) {
            IN_FLIGHT.set(false);
            finish(activity, fragment, account, owner, null);
            return;
        }
        final long dialogId=message.getDialogId(), documentId=document.id;
        final int messageId=message.getId();
        final String basename=FileLoader.getAttachFileName(document);
        boolean accepted=Utilities.globalQueue.postRunnable(() -> {
            Bitmap pixels=null;
            FileDescriptor fd=null;
            try {
                // Do not call getPathToMessage: upstream may honor document.localPath,
                // or consult selectedAccount's file DB rather than the caller's instance.
                // Only probe the exact document filename in the trusted managed media roots.
                if (UserConfig.getInstance(account).getClientUserId() == owner) {
                  if (!LocalSvgBytes.safeBasename(basename)) throw new IOException();
                  for (int type : new int[]{FileLoader.MEDIA_DIR_DOCUMENT,FileLoader.MEDIA_DIR_CACHE}) {
                    java.io.File directory=FileLoader.checkDirectory(type);
                    if (directory==null) continue;
                    java.io.File root=directory.getCanonicalFile();
                    if (!root.isAbsolute() || root.getParentFile()==null) continue;
                    java.io.File local=new java.io.File(root,basename);
                    if (!local.equals(local.getCanonicalFile()) || !local.isFile()) continue;
                    fd=Os.open(local.getPath(), OsConstants.O_RDONLY | OsConstants.O_NOFOLLOW
                            | OsConstants.O_NONBLOCK | OsConstants.O_CLOEXEC, 0);
                    StructStat stat=Os.fstat(fd);
                    if (!sameFile(stat,Os.lstat(local.getPath()))) throw new IOException();
                    if (OsConstants.S_ISREG(stat.st_mode) && stat.st_size > 0 && stat.st_size <= StaticSvgGate.MAX_BYTES) {
                        FileDescriptor input=fd;
                        byte[] bytes=LocalSvgBytes.read(new InputStream() {
                            @Override public int read() throws IOException {
                                byte[] one=new byte[1];
                                return read(one,0,1)<0 ? -1 : one[0]&255;
                            }
                            @Override public int read(byte[] b,int offset,int count) throws IOException {
                                try {
                                    int n=Os.read(input,b,offset,count);
                                    return n==0 ? -1 : n;
                                } catch (Exception e) { throw new IOException(e); }
                            }
                        });
                        if (bytes != null && bytes.length == stat.st_size
                                && sameFile(stat,Os.fstat(fd)) && sameFile(stat,Os.lstat(local.getPath()))
                                && local.equals(local.getCanonicalFile())) pixels=StaticSvgCanvas.render(bytes,512,512);
                    }
                    break;
                  }
                }
            } catch (Exception unsupported) {
                // Missing, changing or unsupported input stays internal and is never dispatched.
            } finally {
                if (fd!=null) try { Os.close(fd); } catch (Exception ignored) {}
                Bitmap result=pixels;
                AndroidUtilities.runOnUIThread(() -> {
                    IN_FLIGHT.set(false);
                    TLRPC.Document current=message.getDocument();
                    if (message.messageOwner != attachment || message.getDialogId() != dialogId
                            || message.getId() != messageId || current != document || current.id != documentId
                            || !eligible(message, attachment, current)) {
                        if (result != null) result.recycle();
                        return;
                    }
                    finish(activity, fragment, account, owner, result);
                });
            }
        });
        if (!accepted) {
            IN_FLIGHT.set(false);
            finish(activity, fragment, account, owner, null);
        }
    }

    private static boolean eligible(MessageObject message, TLRPC.Message attachment, TLRPC.Document document) {
        if (attachment == null || document == null || document.id == 0 || document.key != null
                || !android.text.TextUtils.isEmpty(document.localPath) || message.getId() <= 0
                || message.preview || message.isEphemeral() || message.isSecretMedia() || message.isImportedForward()) {
            return false;
        }
        TLRPC.MessageMedia media=MessageObject.getMedia(attachment);
        return media instanceof TLRPC.TL_messageMediaDocument && media.ttl_seconds == 0 && attachment.ttl == 0;
    }

    private static boolean sameFile(StructStat a, StructStat b) {
        return OsConstants.S_ISREG(a.st_mode) && OsConstants.S_ISREG(b.st_mode)
                && a.st_dev==b.st_dev && a.st_ino==b.st_ino && a.st_mode==b.st_mode
                && a.st_size==b.st_size && a.st_mtime==b.st_mtime && a.st_ctime==b.st_ctime
                && a.st_nlink==1 && b.st_nlink==1;
    }

    private static void finish(Activity activity, BaseFragment fragment, int account, long owner, Bitmap bitmap) {
        if (!owns(activity, fragment, account, owner)) {
            if (bitmap != null) bitmap.recycle();
            return;
        }
        AlertDialog.Builder builder=new AlertDialog.Builder(activity,fragment.getResourceProvider());
        if (bitmap == null) {
            builder.setMessage(LocaleController.getString(R.string.UnsupportedAttachment));
        } else {
            ImageView image=new ImageView(activity);
            image.setImageBitmap(bitmap);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setContentDescription("SVG");
            builder.setView(image,AndroidUtilities.dp(256));
        }
        builder.setPositiveButton(LocaleController.getString(R.string.OK),null);
        fragment.showDialog(builder.create());
    }
}
