#!/usr/bin/env python3
"""Run exact native Stage input/lifecycle methods with real motion/gesture objects.
Android MotionEvent, parent, haptic and UI callbacks are synthetic behavioural stubs."""
import pathlib,subprocess,tempfile,os
root=pathlib.Path(__file__).resolve().parents[2]
source=root/'TMessagesProj/src/main/java/org/telegram/ui/Components/yumior'
v=(source/'YumiorDepthOrbitView.java').read_text()
# A baseline source can be replayed without checking it out or altering working files.
if os.environ.get('YUMIOR_STAGE_VIEW_REV'):
 v=subprocess.check_output(['git','show',os.environ['YUMIOR_STAGE_VIEW_REV']+':'+str((source/'YumiorDepthOrbitView.java').relative_to(root))],cwd=root,text=True)
def method(sig,s=v):
 i=s.index(sig); j=s.index('{',i)+1; d=1
 while d:
  d+=(s[j]=='{')-(s[j]=='}');j+=1
 return s[i:j]
stage=v[v.index('private final class Stage extends View'):]
names=['void setGeometry()', 'void wake()','private boolean canAnimate()','protected void onWindowVisibilityChanged(',
'protected void onVisibilityChanged(','protected void onDetachedFromWindow()','private void interceptParent(', 'void cancelGesture()',
'void releaseUpdateSpin()', 'void stopMotion()', 'void syncLayerLabels()', 'void prepareLayer(',
'private void applyDrag()','private float touchX(','private float touchY(','public boolean onTouchEvent(','public boolean performClick()']
# Transition helpers are included when present; exact Y2 extraction remains replayable.
names.extend(n for n in ['private float incomingScale(', 'private float incomingOffsetY(', 'private int hitIncoming('] if n in stage)
stage_methods='\n'.join(method(n,stage) for n in names)
outer_methods='\n'.join(method(n) for n in ['public void setHostActive(','public void setReducedMotion(','private void applyMotionPolicy()','private void acceptSelection(','private void dispatchAction(',
'public void setUpdateChecking(', 'public void finishUpdateCheck('])
snapshot=method('private static final class LayerSnapshot')
java=r'''
package org.telegram.ui.Components.yumior;
class MotionEvent {
 static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_MOVE=2,ACTION_CANCEL=3,ACTION_POINTER_DOWN=5,ACTION_POINTER_UP=6;
 final int action,id;final float x,y;final long when;
 MotionEvent(int action,int id,float x,float y,long when){this.action=action;this.id=id;this.x=x;this.y=y;this.when=when;}
 int getActionMasked(){return action;}
 int getPointerId(int index){return id;}
 int findPointerIndex(int p){return p==id?0:-1;}
 float getX(int i){return x;}
 float getY(int i){return y;}
 long getEventTime(){return when;}
}
class Rect {}
class Drawable {}
class ViewParent { boolean lock; void requestDisallowInterceptTouchEvent(boolean d){lock=d;} }
class HapticFeedbackConstants {static final int VIRTUAL_KEY=1;}
class View {
 final ViewParent parent=new ViewParent();
 static final int VISIBLE=0,GONE=8;
 boolean visibleRectResult=true;
 boolean getGlobalVisibleRect(Rect r){return visibleRectResult;}
 boolean enabled=true,shown=true,attached=true,focused=true;int visibility=VISIBLE;
 int clicks,haptics;
 ViewParent getParent(){return parent;}
 boolean isShown(){return shown;}boolean isEnabled(){return enabled;}
 boolean isAttachedToWindow(){return attached;} int getWindowVisibility(){return visibility;}
 boolean hasWindowFocus(){return focused;}
 void invalidate(){}
 boolean performHapticFeedback(int constant){haptics++;return true;}
 public boolean performClick(){clicks++;return true;}
 public boolean onTouchEvent(MotionEvent e){return false;}
 protected void onWindowVisibilityChanged(int vis){visibility=vis;}
 protected void onVisibilityChanged(View child,int vis){shown=vis==VISIBLE;}
 protected void onDetachedFromWindow(){attached=false;}
 float alpha=1f,translationY;
 void setAlpha(float a){alpha=a;}
 void setTranslationY(float y){translationY=y;} float getTranslationY(){return translationY;}
 int width=390,height=290;int getWidth(){return width;}int getHeight(){return height;}
 void setEnabled(boolean state){enabled=state;}
}
public final class StageInputAudit {
 private final class Item { final boolean canDetails;Item(boolean details){canDetails=details;}}
 private final Item[] items=new Item[7];
 private final boolean[] canToggle=new boolean[7];
 private YumiorOrbitPhysics physics=new YumiorOrbitPhysics(7,0);
 private boolean[] active=new boolean[7];
 private Drawable[] icons=new Drawable[7];
 private Runnable backAction;
 private final View back=new View(),title=new View(),subtitle=new View();
 private boolean preferenceReduced,systemReduced,hostActive=true;
 private long listGeneration;
 private int selected=0,toggles=0,details=0,selectionChanges=0,lastToggle=-1,lastDetails=-1;
 private interface Listener {void onSelected(int i);void onToggle(int i);void onDetails(int i);}
 private Listener listener=new Listener(){
  public void onSelected(int i){selectionChanges++;}
  public void onToggle(int i){toggles++;lastToggle=i;}
  public void onDetails(int i){details++;lastDetails=i;}
 };
 private final Stage stage=new Stage();
 StageInputAudit(){for(int i=0;i<items.length;i++){items[i]=new Item(true);canToggle[i]=true;} physics.resize(390,230,290);}
 boolean valid(int i){return i>=0&&i<items.length;}
 float inDp(float p){return p;}
 int dp(float p){return Math.round(p);}
 void refreshSelection(){}
 void performHapticFeedback(int c){}
 OUTER
 SNAPSHOT
 private final class Stage extends View{
  private static final float TOP_MARGIN_DP=52f, VERTICAL_RESERVE_DP=112f;
  private final YumiorOrbitGesture gesture=new YumiorOrbitGesture();
  private final YumiorOrbitMotion motion=new YumiorOrbitMotion();
  private LayerSnapshot outgoing;
  private boolean updateSpinOwned;
  private int[] order=new int[7];
  private final Rect visibleRect=new Rect();
  private long lastFrame;
  private boolean armedLast,spinOwned,swallowing;
  STAGE
 }
 private static int checks;
 static void yes(boolean pass,String why){checks++;if(!pass)throw new AssertionError(why);}
 static MotionEvent e(int type,int id,float x,float y,long t){return new MotionEvent(type,id,x,y+52,t);}
 private float x,y;
 void down(int item){
  if(item<0){x=195;y=-35;}else{x=physics.pose(item).x;y=physics.pose(item).y;}
  yes(stage.onTouchEvent(e(0,7,x,y,1000)),"DOWN consumed");
  yes(stage.gesture.isActive(),"owner acquired");
  if(item>=0)yes(stage.parent.lock,"bubble owns parent gesture");
  else yes(!stage.parent.lock,"blank allows parent vertical interception");
 }
 void move(float dx,float dy){yes(stage.onTouchEvent(e(2,7,x+dx,y+dy,1060)),"MOVE consumed");}
 void up(float dx,float dy){stage.onTouchEvent(e(1,7,x+dx,y+dy,1100));}
 void retired(String why){
  yes(!stage.gesture.isActive()&&!stage.parent.lock,why+" owner/parent retired");
  for(int i=0;i<7;i++)yes(!physics.pose(i).held,why+" body retired");
 }

 // Model the production incoming/outgoing draw transforms independently of the
 // touch implementation. Rendering itself is not executed on the host.
 void enter(boolean forward, int selected, int ticks) {
  stage.cancelGesture();
  stage.prepareLayer(forward,true);
  listGeneration++;
  this.selected=selected;
  physics=new YumiorOrbitPhysics(items.length,selected);
  physics.resize(390,230,290);
  physics.setReducedMotion(preferenceReduced||systemReduced);
  for(int n=0;n<ticks;n++)stage.motion.step(1f/120f);
 }
 float incomingScaleRef(){return .76f+.24f*stage.motion.layerProgress();}
 float incomingOffsetRef(){return -stage.motion.layerDirection()*30f*(1f-stage.motion.layerProgress());}
 int incomingAt(float x,float y) {
  float scale=incomingScaleRef();
  float cx=physics.centerX(),cy=physics.centerY();
  return physics.hit(cx+(x-cx)/scale,cy+(y-cy-incomingOffsetRef())/scale);
 }
 int outgoingAt(float x,float y){
  LayerSnapshot old=stage.outgoing;
  if(old==null)return -1;
  float p=stage.motion.layerProgress(),scale=old.scale*(1f-.24f*p);
  float offset=old.offsetY+stage.motion.layerDirection()*30f*p;
  float cx=old.physics.centerX(),cy=old.physics.centerY();
  return old.physics.hit(cx+(x-cx)/scale,cy+(y-cy-offset)/scale);
 }
 float[] renderCenter(int index){
  YumiorOrbitPhysics.Pose pose=physics.pose(index);
  float cx=physics.centerX(),cy=physics.centerY(),scale=incomingScaleRef();
  return new float[]{cx+(pose.x-cx)*scale,cy+(pose.y-cy)*scale+incomingOffsetRef()};
 }
 // Search for an actual geometric witness; never count a logical-center touch
 // as proof that inverse hit mapping is used.
 float[] witness(boolean incoming){
  for(float sy=-48;sy<238;sy+=2)for(float sx=2;sx<388;sx+=2) {
   int hit=incomingAt(sx,sy);
   if(incoming ? hit>=0 && physics.hit(sx,sy)!=hit : hit<0&&outgoingAt(sx,sy)>=0)
    return new float[]{sx,sy,hit};
  }
  throw new AssertionError("No geometric witness at progress "+stage.motion.layerProgress());
 }
 void rapidPull(float[] xy, int index, long when){
  final float previousProgress=stage.motion.layerProgress();
  final LayerSnapshot previousOutgoing=stage.outgoing;
  yes(stage.onTouchEvent(e(0,7,xy[0],xy[1],when)),"dominant visible incoming DOWN consumed before .92");
  yes(stage.gesture.item()==index&&stage.gesture.isActive()&&stage.parent.lock,
      "matched transformed incoming geometry");
  yes(stage.motion.isTransitioning()&&stage.outgoing==previousOutgoing
      &&stage.motion.layerProgress()==previousProgress,"valid DOWN preserves natural spring continuity");
  for(int n=0;n<5;n++)stage.motion.step(1f/120f);
  yes(stage.motion.layerProgress()>=previousProgress,"held input does not freeze layer spring");
  yes(stage.onTouchEvent(e(2,7,xy[0],xy[1]+80,when+45)),"rapid MOVE consumed");
  yes(toggles==0&&details==0,"rapid move must not commit");
  for(int n=0;n<4;n++)stage.motion.step(1f/120f);
  yes(stage.onTouchEvent(e(1,7,xy[0],xy[1]+80,when+80)),"rapid UP consumed");
  yes(toggles==1&&details==0&&lastToggle==index,"exactly one current-layer action");
  stage.onTouchEvent(e(1,7,xy[0],xy[1]+80,when+81));
  yes(toggles==1,"duplicate rapid release suppressed");
  retired("rapid release");
 }
 static void rapidRegression(){
  // 14, 19, 24 frames = approximately 117, 158, 200ms at 120Hz.
  for(boolean forward:new boolean[]{true,false})for(int ticks:new int[]{14,19,24}){
   StageInputAudit w=new StageInputAudit();w.enter(forward,3,ticks);
   float progress=w.stage.motion.layerProgress();
   yes(progress>w.stage.outgoing.alpha*(1-progress)&&progress<.92f,"rapid fixture before old gate");
   float[] xy=w.witness(true);int expected=(int)xy[2];
   w.rapidPull(xy,expected,1200+ticks*8);
  }
  for(boolean forward:new boolean[]{true,false}){
   StageInputAudit w=new StageInputAudit();w.enter(forward,3,19);
   float[] xy=w.witness(false);
   yes(!w.stage.onTouchEvent(e(0,7,xy[0],xy[1],1200)),"outgoing-only coordinate rejected");
   yes(!w.stage.gesture.isActive()&&!w.stage.parent.lock,"outgoing-only no owner");
   yes(w.stage.motion.isTransitioning()&&w.stage.outgoing!=null,"outgoing-only does not interrupt");
   w.stage.onTouchEvent(e(1,7,xy[0],xy[1]+80,1280));
   yes(w.toggles==0&&w.details==0,"outgoing-only release inert");
   // Blank DOWN remains available to RecyclerView's scrolling.
   yes(w.incomingAt(195,-45)<0,"blank fixture outside incoming hit areas");
   w.stage.onTouchEvent(e(0,7,195,-45,1300));
   yes(!w.stage.parent.lock,"blank transition DOWN must never block parent scrolling");
   w.stage.onTouchEvent(e(2,7,195,35,1360));w.stage.onTouchEvent(e(1,7,195,35,1380));
   yes(w.toggles==0&&w.details==0,"blank vertical drag no action");
   w=new StageInputAudit();w.enter(forward,3,3);
   xy=w.renderCenter(3);
   yes(w.stage.motion.layerProgress()<.5f&&w.incomingAt(xy[0],xy[1])>=0,"early incoming hit fixture");
   yes(!w.stage.onTouchEvent(e(0,7,xy[0],xy[1],1200)),"incoming before opacity dominance not actionable");
   for(int n=0;n<40;n++)w.stage.motion.step(1f/120f);
   w.stage.onTouchEvent(e(2,7,xy[0],xy[1]+80,1550));
   w.stage.onTouchEvent(e(1,7,xy[0],xy[1]+80,1580));
   yes(w.toggles==0&&w.details==0,"previously ignored DOWN cannot become live after threshold");
  }
  for(int retire=0;retire<6;retire++) {
   StageInputAudit w=new StageInputAudit();w.enter(true,3,19);
   float[] xy=w.witness(true);
   yes(w.stage.onTouchEvent(e(0,7,xy[0],xy[1],1200)),"rapid DOWN before retirement");
   w.stage.onTouchEvent(e(2,7,xy[0],xy[1]+80,1240));
   switch(retire){
    case 0:w.stage.onTouchEvent(e(3,7,xy[0],xy[1]+80,1250));break;
    case 1:w.stage.onTouchEvent(e(5,9,xy[0],xy[1]+80,1250));break;
    case 2:w.stage.onTouchEvent(e(6,7,xy[0],xy[1]+80,1250));break;
    case 3:w.stage.onTouchEvent(e(2,9,xy[0],xy[1]+80,1250));break;
    case 4:w.enter(false,5,19);break;
    case 5:w.setUpdateChecking(true);break;
   }
   w.stage.onTouchEvent(e(1,7,xy[0],xy[1]+80,1280));
   yes(w.toggles==0&&w.details==0,"retired rapid input inert "+retire);
   w.retired("rapid retire "+retire);
  }
  // Frame motion must never turn a stationary or sub-threshold screen-dp
  // pointer into a semantic drag; the intended displacement is screen-local.
  for(boolean forward:new boolean[]{true,false})for(int distance:new int[]{0,63,65}){
   StageInputAudit w=new StageInputAudit();w.enter(forward,3,14);
   float[] xy=w.witness(true);
   yes(w.stage.onTouchEvent(e(0,7,xy[0],xy[1],1200)),"threshold fixture captures visible incoming");
   for(int n=0;n<40;n++)w.stage.motion.step(1f/120f);
   w.stage.onTouchEvent(e(2,7,xy[0],xy[1]+distance,1530));
   w.stage.onTouchEvent(e(1,7,xy[0],xy[1]+distance,1560));
   yes(w.toggles==(distance>=64?1:0)&&w.details==0,"spring does not rescale semantic threshold "+distance);
   w.retired("threshold release");
  }
  // Early reversal inherits attenuated opacity. Dominance is relative to the
  // actually drawn retiring layer, not an unconditional 50% progress cutoff.
  StageInputAudit attenuated=new StageInputAudit();
  attenuated.enter(true,3,14);attenuated.enter(false,5,0);
  for(int n=0;n<30;n++){
   float p=attenuated.stage.motion.layerProgress();
   if(p>attenuated.stage.outgoing.alpha*(1-p))break;
   attenuated.stage.motion.step(1f/120f);
  }
  float p=attenuated.stage.motion.layerProgress();
  yes(p<.5f&&p>attenuated.stage.outgoing.alpha*(1-p),"attenuated reentry dominance fixture");
  float[] alphaWitness=attenuated.witness(true);
  attenuated.rapidPull(alphaWitness,(int)alphaWitness[2],1200);
  // Drive the real callback into another layer twice, rather than only
  // constructing an isolated transition state.
  StageInputAudit chain=new StageInputAudit();
  chain.listener=new Listener(){
   public void onSelected(int i){}
   public void onToggle(int i){chain.toggles++;chain.lastToggle=i;chain.enter(true,chain.toggles+2,0);}
   public void onDetails(int i){chain.details++;}
  };
  chain.down(0);chain.move(0,80);chain.up(0,80);
  yes(chain.toggles==1&&chain.stage.motion.isTransitioning(),"first release enters next layer");
  for(int n=0;n<14;n++)chain.stage.motion.step(1f/120f);
  float[] second=chain.witness(true);long next=1217;
  yes(chain.stage.onTouchEvent(e(0,7,second[0],second[1],next)),"second pull starts while first layer animates");
  int generation=(int)chain.listGeneration;
  chain.stage.onTouchEvent(e(2,7,second[0],second[1]+80,next+40));
  chain.stage.onTouchEvent(e(1,7,second[0],second[1]+80,next+75));
  yes(chain.toggles==2&&chain.lastToggle==(int)second[2]&&chain.listGeneration==generation+1,
      "two rapid releases dispatch exactly one action each into three successive layers");
  chain.stage.onTouchEvent(e(1,7,second[0],second[1]+80,next+76));
  yes(chain.toggles==2,"old release cannot enter a third layer twice");
  chain.retired("after chained navigation");
  StageInputAudit w=new StageInputAudit();w.enter(true,3,19);w.setUpdateChecking(true);
  float[] xy=w.witness(true);
  yes(!w.stage.onTouchEvent(e(0,7,xy[0],xy[1],1200)),"request rejects otherwise valid rapid touch");
  yes(w.toggles==0&&w.details==0&&!w.stage.gesture.isActive(),"checking has no rapid owner");
  w=new StageInputAudit();w.setReducedMotion(true);w.enter(true,3,0);
  yes(!w.stage.motion.isTransitioning()&&w.stage.outgoing==null,"reduced navigation no transition gate");
  w.down(3);w.move(0,80);w.up(0,80);yes(w.toggles==1,"reduced motion remains actionable");
 }
 public static void main(String... args){
  for(int item=0;item<7;item++)for(boolean up:new boolean[]{false,true}){
   StageInputAudit w=new StageInputAudit();
   w.down(item);w.move(0,up?-80:80);
   yes(w.toggles==0&&w.details==0,"MOVE not commit");
   w.up(0,up?-80:80);w.retired("ordinary release");
   // Check exact hit identity even if depth-overlapping bodies share a pixel.
   int hit=w.stage.gesture.item();
   yes((up?w.lastDetails:w.lastToggle)==hit,"DOWN identity bound to callback");
   yes(w.toggles==(up?0:1)&&w.details==(up?1:0),"exactly one callback");
   w.up(0,up?-80:80);yes(w.toggles+w.details==1,"duplicate UP suppressed");
  }
  for(int gate=0;gate<13;gate++){
   StageInputAudit w=new StageInputAudit();w.down(0);w.move(0,80);
   switch(gate){
    case 0:w.stage.onTouchEvent(e(3,7,w.x,w.y,1080));break;
    case 1:w.stage.onTouchEvent(e(5,9,w.x,w.y,1080));break;
    case 2:w.stage.onTouchEvent(e(6,7,w.x,w.y,1080));break;
    case 3:w.stage.onTouchEvent(e(2,9,w.x,w.y+80,1080));break;
    case 4:w.stage.onWindowVisibilityChanged(8);break;
    case 5:w.stage.onVisibilityChanged(w.stage,8);break;
    case 6:w.setHostActive(false);break;
    case 7:w.setReducedMotion(true);break;
    case 8:w.listGeneration++;w.stage.cancelGesture();break;
    case 9:w.stage.onTouchEvent(e(2,7,Float.NaN,w.y+80,1080));break;
    case 10:w.setUpdateChecking(true);break;
    case 11:w.stage.onDetachedFromWindow();break;
    case 12:w.stage.cancelGesture();w.stage.prepareLayer(true,true);break;
   }
   w.up(0,80);w.retired("retirement gate "+gate);
   yes(w.toggles==0&&w.details==0,"retired release never commits "+gate);
  }
  StageInputAudit w=new StageInputAudit();w.down(0);w.move(0,80);w.move(0,30);w.up(0,30);w.retired("retreated");yes(w.toggles==0,"retraction no toggle");
  w=new StageInputAudit();w.down(0);w.up(0,0);yes(w.toggles+w.details==0&&w.stage.clicks==1,"tap only selects");w.retired("tap");
  w=new StageInputAudit();w.down(0);w.move(80,0);w.up(80,0);yes(w.toggles+w.details==0,"spin no toggle");w.retired("spin");
  w=new StageInputAudit();w.down(-1);w.move(0,80);w.up(0,80);yes(w.toggles+w.details==0,"blank drag no toggle");w.retired("blank");
  w=new StageInputAudit();w.down(0);w.move(0,54);w.up(0,80);yes(w.toggles==1&&w.details==0,"final UP carries threshold");
  w=new StageInputAudit();w.setReducedMotion(true);yes(!w.stage.canAnimate(),"reduced motion no frame loop");w.down(0);w.move(0,80);w.up(0,80);yes(w.toggles==1,"reduced motion still usable");
  w=new StageInputAudit();w.stage.visibleRectResult=false;yes(!w.stage.canAnimate(),"clipped stage no frame loop");w.stage.visibleRectResult=true;yes(w.stage.canAnimate(),"visible stage can wake");
  w=new StageInputAudit();w.canToggle[0]=false;w.down(0);w.move(0,80);w.up(0,80);yes(w.toggles==0,"route-only cannot toggle");
  w=new StageInputAudit();final StageInputAudit target=w;w.listener=new Listener(){
   public void onSelected(int i){target.listGeneration++;}
   public void onToggle(int i){target.toggles++;}
   public void onDetails(int i){target.details++;}
  };w.down(1);w.move(0,80);w.up(0,80);yes(w.toggles==0,"onSelected replacement invalidates action");
  w=new StageInputAudit();w.items[0]=w.new Item(false);w.down(0);w.move(0,-80);w.up(0,-80);yes(w.details==0&&w.toggles==0,"up-disabled Profile/route cannot dispatch");w.retired("disabled up");
  w=new StageInputAudit();w.setUpdateChecking(true);
  yes(!w.stage.onTouchEvent(e(0,7,w.physics.pose(0).x,w.physics.pose(0).y,1000)),"checking rejects new gesture");
  w.dispatchAction(0,true);w.dispatchAction(1,false);
  yes(w.toggles==0&&w.details==0,"checking blocks direct accessible callbacks");
  w.stage.motion.step(.03f);w.finishUpdateCheck(false);
  yes(!w.stage.motion.isChecking()&&w.stage.motion.burstAmount()==0f,"actual no update clears checking and no burst");
  w.setUpdateChecking(true);w.finishUpdateCheck(true);
  yes(w.stage.motion.burstAmount()>0f,"true available visible result may burst");
  w.stage.onWindowVisibilityChanged(8);yes(!w.stage.motion.hasUpdateMotion(),"invisible stage retires update render state");
  w=new StageInputAudit();w.setReducedMotion(true);w.setUpdateChecking(true);w.finishUpdateCheck(true);
  yes(!w.stage.motion.hasUpdateMotion(),"reduced motion cannot produce burst");
  w=new StageInputAudit();
  w.stage.prepareLayer(true,true);
  yes(w.stage.motion.isTransitioning()&&w.stage.outgoing!=null,"real prepareLayer snapshots old geometry");
  yes(!w.stage.onTouchEvent(e(0,7,w.physics.pose(0).x,w.physics.pose(0).y,1000)),"early spring cannot hit moving layer");
  for(int i=0;i<120;i++)w.stage.motion.step(1f/120f);
  w.down(0);w.move(0,80);w.up(0,80);yes(w.toggles==1,"settled layer admits normal touch");
  // Replacement while both layers are visible keeps a bounded snapshot and no stale owner.
  w=new StageInputAudit();
  w.stage.prepareLayer(true,true);w.stage.motion.step(.03f);
  LayerSnapshot retire=w.stage.outgoing;
  w.stage.prepareLayer(false,true);
  yes(w.stage.outgoing==retire&&w.stage.motion.layerDirection()==-1,"early reversal carries dominant visible geometry");
  yes(w.stage.outgoing.alpha>0f&&w.stage.outgoing.alpha<=1f,"dominant snapshot opacity bounded");
  w.stage.syncLayerLabels();yes(w.title.alpha==1f&&w.subtitle.alpha==1f&&w.title.translationY>0f,"native label cue follows backward spring without reducing text contrast");
  w.setHostActive(false);yes(w.stage.outgoing==null&&!w.stage.motion.isTransitioning(),"host retirement releases outgoing layer");
  yes(w.title.alpha==1f&&w.subtitle.alpha==1f&&w.title.translationY==0f&&w.subtitle.translationY==0f,"retirement restores native label geometry");
  w=new StageInputAudit();w.stage.lastFrame=1234L;w.stage.wake();yes(w.stage.lastFrame==1234L,"visible wake preserves spring clock");
  w.stage.visibleRectResult=false;w.stage.wake();yes(w.stage.lastFrame==0L,"offscreen wake retires spring clock");
  w.stage.visibleRectResult=true;w.stage.width=320;w.stage.height=240;w.stage.lastFrame=1234L;w.stage.setGeometry();
  yes(w.stage.lastFrame==0L,"resizing resets old clock");
  w=new StageInputAudit();final StageInputAudit reentered=w;w.listener=new Listener(){
   public void onSelected(int i){reentered.items[i]=reentered.new Item(false);}
   public void onToggle(int i){reentered.toggles++;}
   public void onDetails(int i){reentered.details++;}
  };
  w.dispatchAction(1,false);yes(w.details==0,"same-layer rebind disallows newly-disabled details after selection");
  w=new StageInputAudit();final StageInputAudit started=w;w.listener=new Listener(){
   public void onSelected(int i){started.setUpdateChecking(true);}
   public void onToggle(int i){started.toggles++;}
   public void onDetails(int i){started.details++;}
  };
  w.dispatchAction(1,true);yes(w.toggles==0,"checking started during selection invalidates action");
  rapidRegression();
  System.out.println("PASS "+checks+" exact Stage input/lifecycle assertions (actual engine/gesture; synthetic MotionEvent, View/parent)");
 }
}
'''.replace('STAGE',stage_methods).replace('OUTER',outer_methods).replace('SNAPSHOT',snapshot)
engine=source/'YumiorOrbitPhysics.java';gesture=source/'YumiorOrbitGesture.java';motion=source/'YumiorOrbitMotion.java'
with tempfile.TemporaryDirectory() as d:
 p=pathlib.Path(d)/'StageInputAudit.java';p.write_text(java)
 subprocess.run([os.environ.get('JAVAC','javac'),'--release','17','-d',d,str(engine),str(gesture),str(motion),str(p)],check=True)
 subprocess.run([os.environ.get('JAVA','java'),'-cp',d,'org.telegram.ui.Components.yumior.StageInputAudit'],check=True)
