#!/usr/bin/env python3
"""Actual browser menu registration/dismiss/listener methods with inert fake menu items; no web/network."""
from pathlib import Path
import subprocess,sys,tempfile,re
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
native=Path(sys.argv[2]).resolve() if len(sys.argv)>2 else root
j='TMessagesProj/src/main/java/org/telegram'
rel=j+'/ui/web/WebActionBar.java'
s=(root if root.is_file() else root/rel).read_text()
loader=(native/(j+'/ui/web/WebInstantView.java')).read_text()
itemoptions=(native/(j+'/ui/Components/ItemOptions.java')).read_text()
def method(text,sig):
 a=text.index(sig);i=text.index('{',a)+1;d=1
 while d:d+=(text[i]=='{')-(text[i]=='}');i+=1
 return text[a:i]
a='            if (menuType == ArticleViewer.PageLayout.TYPE_ARTICLE) {'
start=s.index(a)
if '            Runnable cancelInstantListener = null;\n'+a in s:start=s.index('            Runnable cancelInstantListener = null;\n'+a)
end=s.index('            isMenuShown = true;',start)+len('            isMenuShown = true;')
menu=s[start:end]
methods='\n'.join(method(loader,sig) for sig in ['public Runnable listen(Runnable whenUpdated)','private void notifyUpdate()'])
setter=method(itemoptions,'public ItemOptions setOnDismiss(Runnable dismissListener)')
dismiss=method(itemoptions,'public void dismiss() {\n        if (dontDismiss)')
assert 'this.dismissListener = dismissListener;' in setter
assert 'currentInstantLoader.currentUrl' in (native/(j+'/ui/ArticleViewer.java')).read_text()
attrs=lambda group: ' '.join('static final int '+k+'='+str(i+1)+';' for i,k in enumerate(sorted(set(re.findall('R\\.'+group+r'\.(\w+)',menu)))))
ids=' '.join('static final int '+k+'='+str(i+1)+';' for i,k in enumerate(sorted(set(re.findall(r'click.run\((\w+)\)',menu)))))
java='''import java.util.*;
public class InstantMenuFixture {
 static int checks;static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static class R {static class drawable{'''+attrs('drawable')+'''}static class string{'''+attrs('string')+'''}}
 static class ArticleViewer{static class PageLayout{static final int TYPE_ARTICLE=1,TYPE_WEB=2;}}
 static class BrowserHistory{static List<Integer> getHistory(){return List.of();}}
 static class ActionBarMenuSubItem{boolean enabled;float alpha;int updates,animations;void setEnabled(boolean b){enabled=b;updates++;}void setAlpha(float a){alpha=a;}boolean isEnabled(){return enabled;}ActionBarMenuSubItem animate(){animations++;return this;}ActionBarMenuSubItem alpha(float a){setAlpha(a);return this;}}
 static class CountingList extends ArrayList<Runnable>{int removals;boolean throwRemove;Runnable onRemove;@Override public boolean remove(Object item){removals++;if(onRemove!=null){Runnable r=onRemove;onRemove=null;r.run();}if(throwRemove)throw new IllegalStateException("synthetic failure");return super.remove(item);}}
 static class WebInstantView{static class Loader{boolean done;Object page;private final CountingList listeners=new CountingList();
  boolean isDone(){return done;}Object getWebPage(){return page;}
'''+methods+'''
  void loaded(){page=new Object();notifyUpdate();}
 }}
 static class MenuOverlay{void close(boolean b){}}
 static class Popup{void dismiss(){}}
 static class ItemOptions{Runnable dismissListener;boolean dontDismiss,menuOverlayShown;MenuOverlay menuOverlay;Popup actionBarPopupWindow;
  ActionBarMenuSubItem last,instantItem;boolean shown;void add(int icon,String label,Runnable click){last=new ActionBarMenuSubItem();if(icon==R.drawable.menu_instant_view)instantItem=last;}void addIf(boolean b,int i,String s,Runnable r){if(b)add(i,s,r);}void addGap(){}ActionBarMenuSubItem getLast(){return last;}void show(){shown=true;}
'''+setter+'\n'+dismiss+'''
 }
 static final int '''+'''dummy=0;
'''+ids+'''
 boolean isMenuShown,isLocal,isTonsite,hasForward;int menuType=ArticleViewer.PageLayout.TYPE_WEB;
 WebInstantView.Loader loader;WebInstantView.Loader getInstantViewLoader(){return loader;}String getString(int id){return "";}
 interface Click{Runnable run(int id);}
 ItemOptions show(){ItemOptions o=new ItemOptions();Click click=x->()->{};
'''+menu+'''
 return o;}
 public static void main(String[] args){
  InstantMenuFixture f=new InstantMenuFixture();f.loader=new WebInstantView.Loader();
  ArrayList<ActionBarMenuSubItem> old=new ArrayList<>();
  for(int i=0;i<200;i++){ItemOptions o=f.show();ok(f.isMenuShown&&o.shown&&o.instantItem!=null,"native menu shown with instant option");ok(f.loader.listeners.size()==1,"one current listener");ok(o.instantItem.enabled==(f.loader.page!=null),"native option state");f.loader.loaded();ok(o.instantItem.enabled&&o.instantItem.alpha==1&&o.instantItem.animations==1,"visible menu update exactly once");int removals=f.loader.listeners.removals;o.dismiss();ok(!f.isMenuShown&&f.loader.listeners.isEmpty()&&f.loader.listeners.removals==removals+1,"dismiss removes exact loader listener once and marks menu closed");o.dismiss();ok(f.loader.listeners.isEmpty()&&f.loader.listeners.removals==removals+1,"repeated fallback dismiss does not repeat cancellation");old.add(o.instantItem);}
  f.loader.loaded();for(var item:old)ok(item.animations==1,"closed menu items never receive later updates");
  ItemOptions a=f.show(),b=f.show();ok(f.loader.listeners.size()==2,"independent menus own independent listeners");a.dismiss();ok(f.loader.listeners.size()==1,"only first owner removed");int before=b.instantItem.animations;f.loader.loaded();ok(b.instantItem.animations==before+1&&a.instantItem.animations==0,"only remaining menu receives loader update");b.dismiss();ok(f.loader.listeners.isEmpty(),"both menus clean");
  ItemOptions stale=f.show();WebInstantView.Loader original=f.loader;f.loader=new WebInstantView.Loader();ItemOptions fresh=f.show();stale.dismiss();ok(original.listeners.isEmpty()&&f.loader.listeners.size()==1,"cancel attached to original loader even after replacement");fresh.dismiss();
  f.loader=new WebInstantView.Loader();ItemOptions reentrant=f.show();f.loader.listeners.onRemove=reentrant::dismiss;reentrant.dismiss();ok(!f.isMenuShown&&f.loader.listeners.isEmpty()&&f.loader.listeners.removals==1,"reentrant dismissal cannot cancel twice");
  f.loader=new WebInstantView.Loader();ItemOptions failed=f.show();f.loader.listeners.throwRemove=true;boolean throwsOnce=false;try{failed.dismiss();}catch(IllegalStateException expected){throwsOnce=true;}ok(throwsOnce&&!f.isMenuShown&&f.loader.listeners.removals==1,"synthetic cancellation error leaves menu status closed");failed.dismiss();ok(f.loader.listeners.removals==1,"failed cancellation not repeated");
  f.loader=null;ItemOptions no=f.show();ok(no.instantItem==null&&f.isMenuShown,"native no loader");no.dismiss();ok(!f.isMenuShown,"no-loader dismissal unchanged");
  f.loader=new WebInstantView.Loader();f.loader.done=true;ItemOptions unavailable=f.show();ok(unavailable.instantItem==null&&f.loader.listeners.isEmpty(),"completed absent page no listener");unavailable.dismiss();ok(!f.isMenuShown,"unavailable dismissal unchanged");
  f.menuType=ArticleViewer.PageLayout.TYPE_ARTICLE;ItemOptions article=f.show();ok(article.instantItem==null&&f.loader.listeners.isEmpty(),"ordinary article no instant listener");article.dismiss();ok(!f.isMenuShown,"ordinary article dismissal unchanged");
  System.out.println("PASS "+checks+" exact instant menu listener ownership/lifetime assertions");
 }
}
'''
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'InstantMenuFixture.java';f.write_text(java);subprocess.run(['java',str(f)],check=True)
