#!/usr/bin/env python3
"""Execute actual engine registration and gift registration/release lifecycle with synthetic drawables."""
from pathlib import Path
import re,sys,tempfile,subprocess
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
j=root/'TMessagesProj/src/main/java/org/telegram'
src=(j/'ui/Stars/ProfileGiftsView.java').read_text()
factory=(j/'ui/Components/blur3/BlurredBackgroundDrawableViewFactory.java').read_text()
engine=(j/'utils/glass/GlassEngine.java').read_text()
base=(j/'utils/glass/BaseFragmentSimpleGlass.java').read_text()
profile=(j/'ui/ProfileActivity.java').read_text()
assert 'factory.setGlassEngine(glassEngine);' in base and 'giftsView.setGlassFactory(glass.factory);' in profile
def block(s,at):
 a=s.index('{',at);i=a+1;d=1
 while d:
  d+=(s[i]=='{')-(s[i]=='}'); i+=1
 return s[a:i]
def method(s,needle):
 a=s.index(needle)
 return s[a:s.index('{',a)]+block(s,a)
setter=method(src,'public void setGlassFactory(')
factory_set=method(factory,'public void setGlassEngine(')
factory_get=method(factory,'public @Nullable GlassEngine getGlassEngine(') if 'public @Nullable GlassEngine getGlassEngine(' in factory else 'public GlassEngine getGlassEngine(){return engine;}'
register=method(engine,'public void registerDrawable(')
unregister=method(engine,'public void unregisterDrawable(')
factory_create=block(factory,factory.index('public BlurredBackgroundDrawable create(View view, BlurredBackgroundColorProvider provider, boolean multiwindow)'))
registration='if (engine != null && view != null) '+block(factory_create,factory_create.index('if (engine != null && view != null)'))
if 'private void ensureGlassDrawable(' in src:
 ensure=method(src,'private void ensureGlassDrawable(')
 release=method(src,'private void releaseGlassDrawable(')
else:
 legacy=src.index('if (glassDrawable == null) {')
 ensure='private void ensureGlassDrawable(float gsz){if (glassFactory != null) {if (glassDrawable == null) '+block(src,legacy)+'}}'
 release='private void releaseGlassDrawable(){}'
def gift_loop(method_name):
 m=block(src,src.index(method_name))
 a=m.index('for (Gift gift : gifts)')
 return m[a:m.index('{',a)]+block(m,a)
detach=gift_loop('protected void onDetachedFromWindow(')
clear=gift_loop('private void clearGifts(')
leaving='for (Gift gift : finishedLeavingGifts) '+block(src,src.index('for (Gift gift : finishedLeavingGifts)'))
update=block(src,src.index('public void update()'))
drop=method(src,'private void releaseProfileGiftDrawables(') if 'private void releaseProfileGiftDrawables(' in src else ''
if 'releaseProfileGiftDrawables(oldGift, true);' in update:
 rep='releaseProfileGiftDrawables(oldGift, true);'
elif 'releaseProfileGiftDrawables(oldGift);' in update:
 rep='releaseProfileGiftDrawables(oldGift);'
else:
 rep_at=update.index('if (oldGift.starGiftDrawable != null && oldGift.starGiftDrawableAttached)')
 rep='if (oldGift.starGiftDrawable != null && oldGift.starGiftDrawableAttached) '+block(update,rep_at)
 if 'oldGift.releaseGlassDrawable();' in update[:rep_at]:rep='oldGift.releaseGlassDrawable();\n'+rep
# Check exact live identity path, not a synthetic claim that equality allocates a new holder.
assert 'gifts.set(i, oldGift);' in update
if 'private void retireProfileGiftOwner()' in src: assert 'clearGifts();' in block(src,src.index('private void retireProfileGiftOwner()'))
# Only test copy's actual glass handle transfer (not unrelated animation fields).
copy_body=block(src,src.index('public void copy(Gift b)'))
if 'glassDrawableEngine = b.glassDrawableEngine;' in copy_body:
 at=copy_body.index('if (b != this)')
 copy='if (b != this) '+block(copy_body,at)
else:
 copy='glassDrawable = b.glassDrawable;'
# Exact declarations are included where present, but synthetic baseline stubs allow red behavior on missing release.
def field(name,default):
 m=re.search(r'private [^;\n]*\b'+name+r';',src)
 return m.group(0) if m else default
harness=r'''
import java.util.ArrayList;
class NonNull{} @interface Nullable{}
class GlassDrawable{}
class View{}
class BlurredBackgroundDrawable extends GlassDrawable{
 BlurredBackgroundDrawable setRadius(float r){return this;}
}
class ProfileButtonsGlass{static final Object NO_COLORS=new Object();}
class GlassEngine{
 static class ViewPositionState{
  final View view;final GlassDrawable drawable;boolean visible=true;
  ViewPositionState(View v,GlassDrawable d){view=v;drawable=d;}
 }
 final ArrayList<ViewPositionState> viewPositionStates=new ArrayList<>();
 boolean externalCapturePositionInvalidated;int removed;
 REGISTER
 UNREGISTER
 int size(){return viewPositionStates.size();}
 boolean has(GlassDrawable d){for(ViewPositionState s:viewPositionStates)if(s.drawable==d)return true;return false;}
}
class BlurredBackgroundDrawableViewFactory {
 GlassEngine engine;
 FACTORY_SET
 FACTORY_GET
 BlurredBackgroundDrawable create(View view,Object provider) {
  final BlurredBackgroundDrawable drawable=new BlurredBackgroundDrawable();
  REGISTRATION
  return drawable;
 }
}
class ProfileGiftsView extends View {
 final ArrayList<Gift> gifts=new ArrayList<>();
 private BlurredBackgroundDrawableViewFactory glassFactory;
 ENGINE_FIELD
 int invalidations;
 void invalidate(){invalidations++;}
 SETTER
 class Icon {int detaches;void onDetachedToWindow(){detaches++;}void disposeDetachedProfileGiftModel(){}}
 class Gift{
   private BlurredBackgroundDrawable glassDrawable;
   GIFT_ENGINE_FIELD
   StarGiftDrawableIconDummy starGiftDrawable=new StarGiftDrawableIconDummy();
   boolean starGiftDrawableAttached=true;
   ENSURE
   RELEASE
   void copy(Gift b){COPY}
 }
 class StarGiftDrawableIconDummy extends Icon{}
 DROP_HELPER
 void detach(){DETACH}
 void clear(){CLEAR gifts.clear();}
 void replace(Gift oldGift){REPLACE gifts.remove(oldGift);}
 void finish(Gift departing){ArrayList<Gift> finishedLeavingGifts=new ArrayList<>();finishedLeavingGifts.add(departing);LEAVING}
 Gift newGift(){Gift g=new Gift();gifts.add(g);g.ensureGlassDrawable(54);return g;}
 void ensure(Gift g){g.ensureGlassDrawable(54);}
}
class GiftGlassLifetimeCheck{
 static int checks;
 static void ok(boolean b,String msg){checks++;if(!b)throw new AssertionError(msg);}
 static BlurredBackgroundDrawableViewFactory factory(GlassEngine e){BlurredBackgroundDrawableViewFactory f=new BlurredBackgroundDrawableViewFactory();f.setGlassEngine(e);return f;}
 public static void main(String[] args){
  GlassEngine e=new GlassEngine(), next=new GlassEngine();
  BlurredBackgroundDrawableViewFactory f=factory(e),f2=factory(next),none=factory(null);
  ProfileGiftsView p=new ProfileGiftsView();
  p.setGlassFactory(f);
  GlassDrawable other=f.create(new View(),null); // unrelated view must survive all retirements
  ProfileGiftsView.Gift a=p.newGift();
  ok(e.size()==2,"both original registrations");
  p.setGlassFactory(f2);
  ok(e.size()==1&&e.has(other),"factory change unregisters ONLY the old gift");
  p.setGlassFactory(f);
  p.ensure(a);
  ok(e.size()==2,"new gift handle created lazily");
  p.setGlassFactory(f);
  p.ensure(a);
  ok(e.size()==2,"same factory and engine preserve identity/no duplicate registration");
  ProfileGiftsView.Gift b=p.newGift();
  ok(e.size()==3,"second gift registered");
  p.replace(b);
  ok(e.size()==2&&e.has(other),"changed gift identity releases replaced drawable");
  ProfileGiftsView.Gift c=p.newGift();
  ok(e.size()==3,"leaving retained before animation ends");
  p.finish(c);p.finish(c);
  ok(e.size()==2&&e.has(other),"finished leaving release once");
  p.detach();p.detach();
  ok(e.size()==1&&e.has(other),"detach and repeated detach release only own drawables");
  p.ensure(a);
  ok(e.size()==2,"reattach/reuse lazily registers current drawable");
  f.setGlassEngine(next);
  p.setGlassFactory(f);
  ok(e.size()==1&&next.size()==0,"same factory changed engine releases original registration");
  p.ensure(a);
  ok(next.size()==1&&e.size()==1,"new engine registration");
  ProfileGiftsView.Gift n=p.new Gift();
  n.copy(a);
  p.finish(a); // old object no longer owns currently transferred registration
  ok(next.size()==1,"copy transfer prevents stale release");
  p.gifts.add(n);p.clear();p.clear();
  ok(e.size()==1&&next.size()==0&&e.has(other),"clear and repeated clear release all own captures");
  p.setGlassFactory(none);ProfileGiftsView.Gift q=p.newGift();p.clear();
  ok(e.size()==1&&next.size()==0,"factory without registration no-op");
  for(int i=0;i<400;i++){
   p.setGlassFactory(f2);ProfileGiftsView.Gift t=p.newGift();p.finish(t);
   ok(next.size()==0&&e.size()==1,"repeated reconfiguration stable registrations");
  }
  ok(e.externalCapturePositionInvalidated&&next.externalCapturePositionInvalidated,"actual visible registration removal invalidates capture");
  System.out.println("PASS "+checks+" extracted gift lifetime/actual engine unregister/no unrelated release cases");
 }
}
'''.replace('@NonNull ','').replace('REGISTER',register.replace('@NonNull ','')).replace('UNREGISTER',unregister.replace('@NonNull ',''))
# Replace the longest placeholders first (UNREGISTER contains REGISTER).
harness=harness.replace('UN'+register.replace('@NonNull ',''),unregister.replace('@NonNull ','')) if 'UNpublic void registerDrawable' in harness else harness
harness=harness.replace('FACTORY_SET',factory_set).replace('FACTORY_GET',factory_get).replace('REGISTRATION',registration).replace('GIFT_ENGINE_FIELD',field('glassDrawableEngine','private GlassEngine glassDrawableEngine;')).replace('ENGINE_FIELD',field('glassFactoryEngine','private GlassEngine glassFactoryEngine;')).replace('SETTER',setter).replace('ENSURE',ensure).replace('RELEASE',release).replace('COPY',copy).replace('DROP_HELPER',drop).replace('DETACH',detach).replace('CLEAR',clear).replace('REPLACE',rep).replace('LEAVING',leaving)
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'GiftGlassLifetimeCheck.java';f.write_text(harness)
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',t,str(f)],check=True)
 subprocess.run(['java','-cp',t,'GiftGlassLifetimeCheck'],check=True)
