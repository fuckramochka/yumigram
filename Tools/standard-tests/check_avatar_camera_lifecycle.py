#!/usr/bin/env python3
"""Actual native avatar camera lifecycle against fake permission/controller/UI only."""
from pathlib import Path
import os, subprocess, tempfile, sys
root=Path(__file__).resolve().parents[2]
src=Path(sys.argv[1]) if len(sys.argv)>1 else root/'TMessagesProj/src/main/java/org/telegram/ui/Components/ChatAttachAlertPhotoLayout.java'
up=Path(sys.argv[2]) if len(sys.argv)>2 else root/'TMessagesProj/src/main/java/org/telegram/ui/Components/ImageUpdater.java'
java_root=Path(sys.argv[3]) if len(sys.argv)>3 else root/'TMessagesProj/src/main/java/org/telegram'
p=src.read_text();u=up.read_text()
def block(s,m):
 i=s.index(m);e=s.index('{',i)+1;depth=1
 while depth:depth+=(s[e]=='{')-(s[e]=='}');e+=1
 return s[i:e]
methods='\n'.join(block(p,m) for m in ['private boolean isImageUpdaterAvatarPicker()', 'private boolean canUseVisibleAvatarCamera()', 'private boolean hasCurrentAvatarCameraPermission(', 'public void checkCameraPermissionResult(', 'private void checkCamera(boolean request, boolean allowAvatarCamera)', 'private void resumeCameraPreview(boolean request)', 'private void resumeAvatarCameraAfterShown('] if m in p)
methods+='\n'+'\n'.join(block(p,m) for m in ['public void checkCamera(boolean request)', 'public void pauseCamera(boolean', 'public void onOpenAnimationEnd()', 'public void onShow(ChatAttachAlert.AttachAlertLayout previousLayout)', 'public void onShown()', 'public void onHide()', 'public void onDestroy()', 'private void pauseCameraPreview()', 'public void onResume()', 'private void resumeCameraPreview()', 'private void openCameraByClick()'])
callback=block(u,'public void onRequestPermissionsResultFragment(')
# Actual source routing, independent of fake permission/hardware implementation.
assert 'chatAttachAlert.setAvatarPicker' in block(u,'private void createChatAttachView()')
assert 'chatAttachAlert.setImageUpdater(this);' in block(u,'private void createChatAttachView()')
assert 'imageUpdater.onRequestPermissionsResultFragment(requestCode, permissions, grantResults)' in block((java_root/'ui/ProfileActivity.java').read_text(),'public void onRequestPermissionsResultFragment(')
assert 'new String[]{Manifest.permission.CAMERA}, 18' in block(p,'private void openCameraWithPermissionCheck()')
assert 'else if (id == NotificationCenter.cameraInitied) {\n            checkCamera(false);' in p
controller=(java_root/'messenger/camera/CameraController.java').read_text()
assert 'if (loadingCameras || cameraInitied)' in controller
assert controller.index('cameraInitied = true;') < controller.index('postNotificationName(NotificationCenter.cameraInitied)')
closed=block((java_root/'ui/PhotoViewer.java').read_text(),'private void onPhotoClosed(')
assert closed.index('isVisible = false;') < closed.index('placeProvider.onClose();')
alert_source=(java_root/'ui/Components/ChatAttachAlert.java').read_text()
assert 'photoLayout.pauseCamera(!allowDrawContent || sent);' in block(alert_source,'public void setAllowDrawContent(boolean value)')
assert 'nextAttachLayout.onShown();\n            currentAttachLayout = nextAttachLayout;' in alert_source
assert alert_source.index('currentAttachLayout = layoutToSet;') < alert_source.index('layoutToSet.onShown();')
utils=(java_root/'messenger/AndroidUtilities.java').read_text()
assert 'runOnUIThread(runnable, 0);' in block(utils,'public static void runOnUIThread(Runnable runnable)')
assert 'ApplicationLoader.applicationHandler.post(runnable);' in block(utils,'public static void runOnUIThread(Runnable runnable, long delay)')
assert 'session.destroy();' in block(controller,'public void close(final CameraSession session, final CountDownLatch countDownLatch, final Runnable beforeDestroyRunnable, final Runnable afterDestroyRunnable)')
assert 'initied = false;' in block((java_root/'messenger/camera/CameraSession.java').read_text(),'public void destroy()')
assert 'camera1Session.isInitied()' in block((java_root/'messenger/camera/CameraSessionWrapper.java').read_text(),'public boolean isInitiated()')
code='''public class AvatarCameraLifecycleTest {
 static final int VISIBLE=0,GONE=8;
 static class Manifest {static class permission {static String CAMERA="CAMERA",READ_EXTERNAL_STORAGE="STORAGE";}}
 static class PackageManager {static final int PERMISSION_GRANTED=0;}
 static class Build {static class VERSION {static int SDK_INT=36;}}
 static class SharedConfig {static boolean inappCamera=true,hasCameraCache=false;}
 static class Activity {int permission=0,requests,lastRequest;int checkSelfPermission(String p){return permission;}void requestPermissions(String[] p,int code){requests++;lastRequest=code;}}
 static class BaseFragment {Activity a=new Activity();Activity getParentActivity(){return a;}}
 static class ProfileActivity extends BaseFragment{}
 static class ChatActivity extends BaseFragment{}
 static class LaunchActivity {static BaseFragment getLastFragment(){return null;}}
 static class CameraController {
  static final CameraController singleton=new CameraController();int initCalls,initWork,previews,stops;boolean ready,loading;
  static CameraController getInstance(){return singleton;}
  void initCamera(Runnable r){initCalls++;if(loading||ready)return;loading=true;initWork++;}
  boolean isCameraInitied(){return ready;}
  void startPreview(Object s){previews++;}void stopPreview(Object s){stops++;}
  void reset(){initCalls=initWork=previews=stops=0;ready=loading=false;}
 }
 static class AndroidUtilities {static java.util.ArrayList<Runnable> pending=new java.util.ArrayList<>();static void runOnUIThread(Runnable r){pending.add(r);}static void flush(){while(!pending.isEmpty())pending.remove(0).run();}}
 static class NotificationCenter {static int cameraInitied,albumsDidLoad;static NotificationCenter getGlobalInstance(){return new NotificationCenter();}void removeObserver(Object o,int id){}}
 static class Adapter {int changes;Runnable onNotify;void notifyDataSetChanged(){changes++;if(onNotify!=null){Runnable r=onNotify;onNotify=null;r.run();}}}
 static class Drawable {int alpha=255;int getAlpha(){return alpha;}}
 static class CameraSessionWrapper {Object object=new Object();boolean initiated;boolean isInitiated(){return initiated;}Object getObject(){return object;}}
 static class CameraView {static boolean allowed=true;static boolean isCameraAllowed(){return allowed;}CameraSessionWrapper session=new CameraSessionWrapper();boolean isFrontface(){return true;}void setVisibility(int v){}Object getCameraSessionObject(){return session==null?null:session.getObject();}CameraSessionWrapper getCameraSession(){return session;}}
 static class PhotoViewer {static final PhotoViewer singleton=new PhotoViewer();boolean visible;static PhotoViewer getInstance(){return singleton;}boolean isVisible(){return visible;}}
 static class FileLog {static void e(Exception e){throw new AssertionError(e);}}
 static class Delegate {int externalCalls;void didPressedButton(int button,boolean b,boolean notify,int schedule,int repeat,int effect,boolean caption,boolean force,int pay){if(button!=0)throw new AssertionError();externalCalls++;}}
 static class ChatAttachAlert {static class AttachAlertLayout {int getCurrentItemTop(){return 0;}int getListTopPadding(){return 0;}}}
 static class ChatAttachAlertPhotoLayoutPreview extends ChatAttachAlert.AttachAlertLayout{}
 static class ViewPropertyAnimator {ViewPropertyAnimator alpha(float a){return this;}ViewPropertyAnimator setDuration(long d){return this;}ViewPropertyAnimator setInterpolator(Object i){return this;}ViewPropertyAnimator withEndAction(Runnable r){return this;}void start(){}void cancel(){}}
 static class Widget {void setVisibility(int v){}void setAlpha(float a){}ViewPropertyAnimator animate(){return new ViewPropertyAnimator();}}
 static class CubicBezierInterpolator {static Object EASE_BOTH=new Object();}
 static class ActionBar {void setTitle(String s){}}
 static class LayoutManager {void scrollToPositionWithOffset(int p,int o){}}
 static class View{}
 static class PhotoAttachCameraCell extends View{}
 static class CameraDecoration{void updateBitmap(){}}
 static class GridView {int getChildCount(){return 0;}View getChildAt(int i){return null;}void scrollBy(int x,int y){}void post(Runnable r){r.run();}}
 static class Alert {
   boolean destroyed,showing=true,dismissed,paused,sent;int avatarPicker=1;Object parentImageUpdater=new Object();BaseFragment baseFragment=new ProfileActivity();PhotoLayout layout;Object current;Drawable back=new Drawable();Delegate delegate=new Delegate();ActionBar actionBar=new ActionBar();
   boolean isShowing(){return showing;}boolean isDismissed(){return dismissed;}Drawable getBackDrawable(){return back;}PhotoLayout getPhotoLayout(){return layout;}Object getCurrentAttachLayout(){return current;}boolean isCaptionAbove(){return false;}
 }
 static class PhotoLayout extends ChatAttachAlert.AttachAlertLayout {
  Alert parentAlert=new Alert();boolean needCamera=true,deviceHasGoodCamera,noCameraPermissions,cameraOpened,isHidden,mediaEnabled=true,attached=true,shown=true,checkCameraWhenShown;int windowVisibility=VISIBLE;Adapter adapter=new Adapter();CameraView cameraView;Boolean isCameraFrontfaceBeforeEnteringEditMode;long avatarCameraShowGeneration;int shows,unreadyShows,storage,hides,openCalls;CameraDecoration cameraViewItemDecoration=new CameraDecoration();void saveLastCameraBitmap(){}Widget dropDownContainer=new Widget(),dropDown=new Widget();ViewPropertyAnimator headerAnimator;LayoutManager layoutManager=new LayoutManager();GridView gridView=new GridView();void clearSelectedPhotos(){}void checkCameraViewPosition(){}int dp(int v){return v;}
  PhotoLayout(){parentAlert.layout=this;parentAlert.current=this;}
  boolean isAttachedToWindow(){return attached;}boolean isShown(){return shown;}int getWindowVisibility(){return windowVisibility;}
  void showCamera(){shows++;if(!CameraController.singleton.ready)unreadyShows++;if(cameraView==null)cameraView=new CameraView();}
  void hideCamera(boolean x){hides++;cameraView=null;}
  void checkStorage(){storage++;}void openCamera(boolean animated){openCalls++;}
  '''+methods+'''
 }
 static class BasePermissionsActivity {static final int REQUEST_CODE_EXTERNAL_STORAGE=4;static final int REQUEST_CODE_OPEN_CAMERA=20;}
 static class ImageUpdater {Alert chatAttachAlert;ImageUpdater(Alert a){chatAttachAlert=a;} '''+callback+''' }
 static int checks;
 static void ok(boolean value,String why){checks++;if(!value)throw new AssertionError(why);}
 static PhotoLayout fresh(){AndroidUtilities.pending.clear();CameraController.singleton.reset();SharedConfig.hasCameraCache=false;SharedConfig.inappCamera=true;Build.VERSION.SDK_INT=36;PhotoViewer.singleton.visible=false;CameraView.allowed=true;return new PhotoLayout();}
 static void ready(PhotoLayout p){CameraController.singleton.ready=true;CameraController.singleton.loading=false;p.checkCamera(false);}
 static void noStart(PhotoLayout p,String why){ok(CameraController.singleton.initWork==0&&p.shows==0&&p.unreadyShows==0&&p.parentAlert.baseFragment.a.requests==0,why);}
 static void freshGranted(){
  PhotoLayout p=fresh();p.onOpenAnimationEnd();ok(CameraController.singleton.initWork==1,"fresh visible avatar initialises with previously granted permission");ok(p.shows==0&&p.cameraView==null,"no preview until ready");ok(p.parentAlert.baseFragment.a.requests==0,"no extra permission prompt");
  p.onResume();p.onShown();ok(CameraController.singleton.initWork==1,"native loading dedup");ready(p);ok(p.shows==1&&p.deviceHasGoodCamera&&p.unreadyShows==0,"ready callback opens valid preview");
  p.pauseCamera(true);ok(p.hides==1&&p.cameraView==null&&Boolean.TRUE.equals(p.isCameraFrontfaceBeforeEnteringEditMode),"old pause/front preservation");p.pauseCamera(false);ok(p.shows==2&&p.unreadyShows==0,"known-ready visible resume");
 }
 static void permissions(){
  PhotoLayout p=fresh();p.parentAlert.baseFragment.a.permission=-1;p.onOpenAnimationEnd();ok(p.noCameraPermissions,"denied permission state");noStart(p,"denied open no prompt");
  ImageUpdater u=new ImageUpdater(p.parentAlert);u.onRequestPermissionsResultFragment(18,new String[]{"CAMERA"},new int[]{-1});u.onRequestPermissionsResultFragment(18,new String[]{},new int[]{});u.onRequestPermissionsResultFragment(18,null,null);noStart(p,"denied/empty grant18 no activation");ok(p.storage==0,"18 camera only no storage");
  p.parentAlert.baseFragment.a.permission=0;u.onRequestPermissionsResultFragment(18,new String[]{},new int[]{});noStart(p,"canceled result does not use inconsistent granted state");
  u.onRequestPermissionsResultFragment(18,new String[]{"CAMERA"},new int[]{0});ok(CameraController.singleton.initWork==1&&p.shows==0&&p.storage==0,"actual CAMERA grant18 initializes, no premature preview or storage");ready(p);ok(p.shows==1,"grant18 ready lifecycle");
  p=fresh();u=new ImageUpdater(p.parentAlert);u.onRequestPermissionsResultFragment(17,new String[]{"STORAGE","CAMERA"},new int[]{-1,0});ok(CameraController.singleton.initWork==1&&p.storage==1,"17 handles CAMERA by permission identity and preserves storage");
  p=fresh();u=new ImageUpdater(p.parentAlert);u.onRequestPermissionsResultFragment(17,new String[]{"STORAGE","CAMERA"},new int[]{0,-1});noStart(p,"storage grant not camera grant");ok(p.storage==1,"17 denial still checks storage");
  p=fresh();u=new ImageUpdater(p.parentAlert);u.onRequestPermissionsResultFragment(17,new String[]{},new int[]{});noStart(p,"17 canceled result no activation");ok(p.storage==1,"17 canceled storage path unchanged");
  p=fresh();u=new ImageUpdater(p.parentAlert);u.onRequestPermissionsResultFragment(BasePermissionsActivity.REQUEST_CODE_EXTERNAL_STORAGE,new String[]{"STORAGE"},new int[]{0});noStart(p,"external storage callback not camera");ok(p.storage==1,"external storage preserved");
  p=fresh();u=new ImageUpdater(p.parentAlert);u.onRequestPermissionsResultFragment(BasePermissionsActivity.REQUEST_CODE_OPEN_CAMERA,new String[]{"CAMERA"},new int[]{0});u.onRequestPermissionsResultFragment(19,new String[]{"CAMERA"},new int[]{0});noStart(p,"external camera permission codes are not new in-app route");ok(p.storage==0,"external camera callbacks do not touch storage");
 }
 static void hidden(){
  for(int mode=0;mode<13;mode++){
   PhotoLayout p=fresh();switch(mode){case 0:p.attached=false;break;case 1:p.shown=false;break;case 2:p.windowVisibility=GONE;break;case 3:p.parentAlert.current=new Object();break;case 4:p.parentAlert.showing=false;break;case 5:p.parentAlert.dismissed=true;break;case 6:p.parentAlert.paused=true;break;case 7:p.parentAlert.destroyed=true;break;case 8:p.isHidden=true;break;case 9:p.mediaEnabled=false;break;case 10:PhotoViewer.singleton.visible=true;break;case 11:CameraView.allowed=false;break;case 12:p.parentAlert.back.alpha=0;break;}
   p.onOpenAnimationEnd();new ImageUpdater(p.parentAlert).onRequestPermissionsResultFragment(18,new String[]{"CAMERA"},new int[]{0});p.pauseCamera(false);noStart(p,"hidden state no init or preview: "+mode);
  }
  PhotoLayout p=fresh();p.parentAlert.sent=true;p.onOpenAnimationEnd();p.pauseCamera(false);noStart(p,"submitted owner no restart");
  p=fresh();p.onOpenAnimationEnd();p.parentAlert.dismissed=true;ready(p);ok(p.shows==0,"ready callback after dismiss no preview");
  p=fresh();p.onOpenAnimationEnd();p.isHidden=true;ready(p);ok(p.shows==0,"ready callback while hidden no preview");p.onShown();ok(p.shows==1,"shown reentry resumes ready camera");
  p=fresh();PhotoViewer.singleton.visible=true;p.pauseCamera(false);noStart(p,"PhotoViewer overlay no unready camera on fade");PhotoViewer.singleton.visible=false;p.resumeCameraPreview();ok(CameraController.singleton.initWork==1&&p.shows==0,"actual provider close resumes fresh init, no preview before ready");ready(p);ok(p.shows==1&&p.unreadyShows==0,"ready after viewer close");
  p=fresh();p.onOpenAnimationEnd();p.parentAlert.baseFragment.a.permission=-1;ready(p);ok(!p.deviceHasGoodCamera&&p.shows==0,"permission revoked before ready suppresses preview");
  p=fresh();p.onOpenAnimationEnd();final PhotoLayout reentrant=p;p.adapter.onNotify=()->reentrant.parentAlert.current=new Object();ready(p);ok(p.shows==0,"owner changes in native adapter refresh before ready preview");
  p=fresh();p.onOpenAnimationEnd();final PhotoLayout revoked=p;p.adapter.onNotify=()->revoked.parentAlert.baseFragment.a.permission=-1;ready(p);ok(p.shows==0,"permission changes in native adapter refresh before ready preview");
  p=fresh();p.onOpenAnimationEnd();final PhotoLayout newFragment=p;p.adapter.onNotify=()->newFragment.parentAlert.baseFragment=new ProfileActivity();ready(p);ok(p.shows==0,"fragment replaced in adapter refresh before preview");
  p=fresh();p.onOpenAnimationEnd();final PhotoLayout newActivity=p;p.adapter.onNotify=()->newActivity.parentAlert.baseFragment.a=new Activity();ready(p);ok(p.shows==0,"activity replaced in adapter refresh before preview");
 }
 static PhotoLayout retained(){PhotoLayout p=fresh();p.onOpenAnimationEnd();ready(p);p.cameraView.session.initiated=true;CameraController.singleton.previews=0;return p;}
 static void retainedPreview(){
  PhotoLayout p=retained();p.isHidden=true;p.onShow(null);ok(CameraController.singleton.previews==0,"avatar pre-onShown does not start hidden preview");p.onShown();ok(CameraController.singleton.previews==1,"visible avatar onShown restarts retained session once");
  p=retained();p.checkCameraWhenShown=true;p.isHidden=true;p.onShow(null);p.onShown();ok(CameraController.singleton.previews==1&&p.parentAlert.baseFragment.a.requests==0,"existing onShown check flag keeps one retained restart");
  p=retained();p.resumeCameraPreview();ok(CameraController.singleton.previews==1,"visible PhotoViewer provider close restarts same initiated session");
  for(int mode=0;mode<9;mode++){
    p=retained();switch(mode){case 0:p.isHidden=true;break;case 1:p.parentAlert.dismissed=true;break;case 2:p.parentAlert.current=new Object();break;case 3:p.parentAlert.baseFragment.a.permission=-1;break;case 4:p.cameraView.session.initiated=false;break;case 5:p.cameraView.session=null;break;case 6:PhotoViewer.singleton.visible=true;break;case 7:SharedConfig.inappCamera=false;break;case 8:p.needCamera=false;break;}
    p.resumeCameraPreview();ok(CameraController.singleton.previews==0,"retained hidden, destroyed, denied or unavailable session no restart "+mode);
  }
  p=fresh();CameraController.singleton.ready=true;p.onShow(null);p.onShown();ok(p.cameraView!=null&&CameraController.singleton.previews==0,"new view handles native init without duplicate restart");
  p=retained();p.deviceHasGoodCamera=false;final PhotoLayout changedView=p;p.adapter.onNotify=()->{changedView.cameraView=new CameraView();changedView.cameraView.session.initiated=true;};p.resumeCameraPreview();ok(CameraController.singleton.previews==0,"changed view during ready refresh cannot restart");
  p=retained();p.deviceHasGoodCamera=false;final PhotoLayout changedSession=p;p.adapter.onNotify=()->{changedSession.cameraView.session=new CameraSessionWrapper();changedSession.cameraView.session.initiated=true;};p.resumeCameraPreview();ok(CameraController.singleton.previews==0,"changed session during ready refresh cannot restart");
  p=retained();p.deviceHasGoodCamera=false;final PhotoLayout lostPermission=p;p.adapter.onNotify=()->lostPermission.parentAlert.baseFragment.a.permission=-1;p.resumeCameraPreview();ok(CameraController.singleton.previews==0,"permission lost during refresh prevents retained restart");
  p=fresh();p.parentAlert.avatarPicker=0;p.parentAlert.parentImageUpdater=null;p.parentAlert.baseFragment=new ChatActivity();CameraController.singleton.ready=true;p.cameraView=new CameraView();p.cameraView.session.initiated=true;p.onShow(null);p.onShown();ok(CameraController.singleton.previews==1,"legacy onShow starts once and onShown does not duplicate");
 }
 static void handoff(){
  PhotoLayout p=retained();p.isHidden=true;p.parentAlert.current=new Object();p.checkCameraWhenShown=true;p.onShow(null);p.onShown();
  ok(AndroidUtilities.pending.size()==1&&CameraController.singleton.previews==0&&!p.checkCameraWhenShown,"animated onShown before owner assignment queues once and consumes native flag");
  p.parentAlert.current=p;AndroidUtilities.flush();ok(CameraController.singleton.previews==1,"animated actual owner assigned then UI turn restarts same session once");
  p=fresh();p.parentAlert.current=new Object();p.checkCameraWhenShown=true;p.onShow(null);p.onShown();ok(CameraController.singleton.initWork==0&&AndroidUtilities.pending.size()==1,"fresh animated not prematurely initialized");p.parentAlert.current=p;AndroidUtilities.flush();ok(CameraController.singleton.initWork==1&&p.shows==0&&p.parentAlert.baseFragment.a.requests==0,"cold animated initializes once only after assignment and existing grant");
  p=retained();p.parentAlert.current=new Object();p.onShown();p.onHide();p.parentAlert.current=p;p.onShow(null);p.onShown();ok(CameraController.singleton.previews==1,"new direct visible show resumes once");AndroidUtilities.flush();ok(CameraController.singleton.previews==1,"stale hide/re-show ABA callback rejected");
  p=retained();p.parentAlert.current=new Object();p.onShown();p.onHide();p.parentAlert.current=p;AndroidUtilities.flush();ok(CameraController.singleton.previews==0,"abandoned handoff hidden even if owner later assigned");
  p=retained();p.parentAlert.current=new Object();p.onShown();AndroidUtilities.flush();ok(CameraController.singleton.previews==0,"owner never assigned no restart");
  p=retained();p.parentAlert.current=new Object();p.checkCameraWhenShown=true;p.onShown();p.onShown();ok(AndroidUtilities.pending.size()==2,"two posted distinct generations");p.parentAlert.current=p;AndroidUtilities.flush();ok(CameraController.singleton.previews==1,"same layout repeated handoff last generation only");
  p=retained();p.parentAlert.current=new Object();p.onShown();p.onDestroy();p.parentAlert.current=p;AndroidUtilities.flush();ok(CameraController.singleton.previews==0,"destroy invalidates pending avatar handoff");
  p=retained();p.parentAlert.current=new Object();p.checkCameraWhenShown=true;p.onShown();p.parentAlert.current=p;p.parentAlert.baseFragment.a.permission=-1;AndroidUtilities.flush();ok(CameraController.singleton.previews==0&&p.parentAlert.baseFragment.a.requests==0,"denied during deferred request flag no restart or permission prompt");
  p=fresh();p.parentAlert.baseFragment.a.permission=-1;p.checkCameraWhenShown=true;p.onShown();noStart(p,"direct shown request flag denied no automatic prompt");
 }
 static void legacy(){
  PhotoLayout p=fresh();p.parentAlert.avatarPicker=0;p.parentAlert.parentImageUpdater=null;p.parentAlert.baseFragment=new ChatActivity();p.onOpenAnimationEnd();ok(CameraController.singleton.initWork==1,"native chat request=true still initializes");
  p=fresh();p.parentAlert.parentImageUpdater=null;p.onOpenAnimationEnd();noStart(p,"other photo/sticker picker avatar flag not ImageUpdater");
  p=fresh();SharedConfig.inappCamera=false;p.onOpenAnimationEnd();p.pauseCamera(false);noStart(p,"external camera mode no in-app preview/init");p.openCameraByClick();ok(p.parentAlert.delegate.externalCalls==1&&p.openCalls==0,"unchanged native external camera delegate");
  p=fresh();Build.VERSION.SDK_INT=22;p.onOpenAnimationEnd();ok(CameraController.singleton.initWork==1&&p.parentAlert.baseFragment.a.requests==0,"pre-runtime native permission visible avatar");ready(p);ok(p.shows==1,"pre-runtime ready preview unchanged");
  p=fresh();p.needCamera=false;p.onOpenAnimationEnd();p.pauseCamera(false);noStart(p,"camera not needed no new work");
 }
 public static void main(String[] args){freshGranted();permissions();hidden();retainedPreview();handoff();legacy();System.out.println("PASS "+checks+" actual native avatar camera permission/visibility/ready lifecycle assertions");}
}
'''
with tempfile.TemporaryDirectory(prefix='avatar-camera-lifecycle-') as d:
 p=Path(d)/'AvatarCameraLifecycleTest.java';p.write_text(code);subprocess.run([os.environ.get('JAVAC','javac'),str(p)],check=True);subprocess.run(['java','-cp',d,'AvatarCameraLifecycleTest'],check=True)
