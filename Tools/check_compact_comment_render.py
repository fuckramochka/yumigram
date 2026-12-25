#!/usr/bin/env python3
"""Exact compact comment draw subsequence, ImageReceiver radius copying and selected allocation sites; synthetic host only."""
from pathlib import Path
import subprocess, sys, tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
p=Path('TMessagesProj/src/main/java/org/telegram/ui/Cells/ChatMessageCell.java')
receiver=(root/'TMessagesProj/src/main/java/org/telegram/messenger/ImageReceiver.java').read_text();src=(root/p).read_text()
def cut(s,a,b):
    k=s.index(a);return s[k:s.index(b,k)]
chunk=cut(src,'    private CompactHeaderRow compactCommentRow;','    public void drawCommentLayout(')
helpers=cut(chunk,'    private int compactCommentTintColor;','    // compact mode:')
old=chunk.replace(helpers,'\n')
for a,b in [('        final PorterDuffColorFilter commentTint = getCompactCommentTint(color);\n',''),('        icon.setColorFilter(commentTint);','        icon.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));'),('                setCompactCommentAvatarRadius(commentAvatarImages[a], size / 2);','                commentAvatarImages[a].setRoundRadius(size / 2);'),('        arrow.setColorFilter(commentTint);','        arrow.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));')]:
    assert old.count(a)==1,a;old=old.replace(a,b)
if len(sys.argv)>2:
    original=(Path(sys.argv[2])/p).read_text();assert old==cut(original,'    private CompactHeaderRow compactCommentRow;','    public void drawCommentLayout('), 'inverse edits differ from exact production baseline'
a='        final int[] state = commentButtonPressed';b='        cx += size - dp(COMPACT_COMMENT_ARROW_INSET);'
old_draw=cut(old,a,b);new_draw=cut(chunk,a,b)
assert old_draw.count('new PorterDuffColorFilter(')==2 and new_draw.count('getCompactCommentTint(color)')==1
assert 'final int[] state = commentButtonPressed ? new int[]{android.R.attr.state_pressed, android.R.attr.state_enabled} : StateSet.NOTHING;' in old_draw and 'final int[] state = commentButtonPressed ? new int[]{android.R.attr.state_pressed, android.R.attr.state_enabled} : StateSet.NOTHING;' in new_draw
assert 'commentAvatarImages[a] = new ImageReceiver(this);' in src
radius_methods=cut(receiver,'    public void setRoundRadius(int value) {','    public void setRoundRadiusEnabled(boolean enabled) {')
assert radius_methods.index('roundRadius[a] = value[a];')<radius_methods.index('if (changed)')<radius_methods.index('updateDrawableRadius(currentImageDrawable)')
assert 'int[] r = getRoundRadius(true);' in receiver
# Count specifically old scalar array allocations and the new one-time scratch allocation.
radius_methods=radius_methods.replace('setRoundRadius(new int[]{value, value, value, value});','scalarArrays++; setRoundRadius(new int[]{value, value, value, value});')
helpers=helpers.replace('compactCommentAvatarRadii = new int[4];','scratchArrays++; compactCommentAvatarRadii = new int[4];')
h=r'''
import java.util.*;
class Check {
 static List<String> trace;static long filters,scalarArrays,scratchArrays,checks;
 static void record(String v){trace.add(v);}
 static class PorterDuff{enum Mode{SRC_IN}}
 static class PorterDuffColorFilter{final int color;final PorterDuff.Mode mode;PorterDuffColorFilter(int c, PorterDuff.Mode m){color=c;mode=m;filters++;}}
 static class Drawable{final String id;PorterDuffColorFilter tint;int alpha=255;int[] state=StateSet.NOTHING;Drawable(String id){this.id=id;}
 void setColorFilter(PorterDuffColorFilter f){tint=f;record(id+":tint:"+(f==null?"null":f.color+":"+f.mode));}void setBounds(int a,int b,int c,int d){record(id+":bounds:"+a+":"+b+":"+c+":"+d);}void setAlpha(int n){alpha=n;record(id+":alpha:"+n);}void draw(Canvas c){record(id+":draw:"+alpha+":"+(tint==null?"null":tint.color+":"+tint.mode));}int[] getState(){return state;}void setState(int[] s){state=s;record(id+":state:"+Arrays.toString(s));}void setBounds(Rect r){setBounds(r.a,r.b,r.c,r.d);}}
 static class Rect{int a=1,b=2,c=3,d=4;}static class Canvas{void drawCircle(float x,float y,float r,Paint p){record("circle:"+x+":"+y+":"+r+":"+p.color);}}
 static class Paint{int color;void setColor(int c){color=c;record("paint:color:"+c);}void setAlpha(int a){record("paint:alpha:"+a);}}
 static class Theme{static Drawable chat_commentDrawable=new Drawable("icon"),chat_commentArrowDrawable=new Drawable("arrow");static Paint chat_docBackPaint=new Paint();static int key_chat_compact_background=3;}
 static class android{static class R{static class attr{static int state_pressed=2,state_enabled=1;}}}
 static class StateSet{static final int[] NOTHING=new int[0];}
 static class Delegate{boolean shouldDrawThreadProgress(Check c,boolean b){return false;}}
 static class Message{boolean sent=true;boolean isSent(){return sent;}}
 static class Row{Drawable selector=new Drawable("selector");}static class Metrics{int contextIconGap=3;}
 static class ImageReceiver{final int id;final int[] roundRadius=new int[4];boolean isRoundRect;Drawable currentImageDrawable,currentMediaDrawable,currentThumbDrawable,staticThumbDrawable;Object imageShader,mediaShader;Runnable radiusCallback;boolean visible=true;
 ImageReceiver(int id){this.id=id;currentImageDrawable=new Drawable("image");currentMediaDrawable=new Drawable("media");currentThumbDrawable=new Drawable("thumb");staticThumbDrawable=new Drawable("static");}
 RADIUS_METHODS
 void updateDrawableRadius(Drawable d){record(id+":radius-update:"+d.id+":"+Arrays.toString(roundRadius));if(radiusCallback!=null){Runnable cb=radiusCallback;radiusCallback=null;cb.run();}}
 boolean hasImageSet(){return visible;}void setImageCoords(float x,float y,float w,float h){record(id+":coords:"+x+":"+y+":"+w+":"+h);}void draw(Canvas c){record(id+":avatar:"+Arrays.toString(roundRadius)+":"+isRoundRect);}
 }
 Row row=new Row();Rect commentButtonRect=new Rect();Delegate delegate=new Delegate();Message currentMessageObject=new Message();ImageReceiver[] commentAvatarImages={new ImageReceiver(0),new ImageReceiver(1),new ImageReceiver(2)};boolean[] commentAvatarImagesVisible={true,true,true};Paint compactHeaderTextPaint=new Paint();Object compactCommentLayout=new Object();boolean commentButtonPressed;
 static int COMPACT_COMMENT_ARROW_INSET=2;
 int getThemedColor(int k){return k*100;}Metrics compactHeaderMetrics(){return new Metrics();}float dp(float p){return p;}
 void drawCompactLoading(Canvas c,Row r,int color,boolean b){record("loading:"+color+":"+b);}void drawCompactHeaderLine(Canvas c,Object l,float x,float y){record("text:"+x+":"+y);}float getCompactHeaderLineWidth(Object l){return 17f;}
 HELPERS
 void oldDraw(Canvas canvas,int color,int size,int avatars){float x=8.5f,y=16.25f,avatarsWidth=avatars*size;int avatarStep=11;
 OLD
 }
 void newDraw(Canvas canvas,int color,int size,int avatars){float x=8.5f,y=16.25f,avatarsWidth=avatars*size;int avatarStep=11;
 NEW
 }
 static void check(boolean p,String why){checks++;if(!p)throw new AssertionError(why);}
 static List<String> run(Check cell,boolean candidate,int c,int size,int mask,boolean sent,boolean pressed){trace=new ArrayList<>();cell.currentMessageObject.sent=sent;cell.commentButtonPressed=pressed;for(int i=0;i<3;i++)cell.commentAvatarImagesVisible[i]=(mask&(1<<i))!=0;if(candidate)cell.newDraw(new Canvas(),c,size,Integer.bitCount(mask));else cell.oldDraw(new Canvas(),c,size,Integer.bitCount(mask));return trace;}
 static void verify(){Random r=new Random(8467);Check a=new Check(),b=new Check();int color=0;long of=0,nf=0,oa=0,na=0;
 for(int i=0;i<5000;i++){if(i%11==0)color=r.nextInt();int mask=r.nextInt(8),size=8+r.nextInt(52);boolean sent=r.nextBoolean(),pressed=r.nextBoolean();long x=filters,y=scalarArrays,z=scratchArrays;List<String> old=run(a,false,color,size,mask,sent,pressed);of+=filters-x;oa+=scalarArrays-y;x=filters;y=scalarArrays;z=scratchArrays;List<String> n=run(b,true,color,size,mask,sent,pressed);nf+=filters-x;na+=scalarArrays-y+scratchArrays-z;check(old.equals(n),"trace mismatch at "+i);for(int j=0;j<3;j++){check(Arrays.equals(a.commentAvatarImages[j].roundRadius,b.commentAvatarImages[j].roundRadius),"radius copy");check(a.commentAvatarImages[j].isRoundRect==b.commentAvatarImages[j].isRoundRect,"isRoundRect");}}
 System.out.printf(Locale.ROOT,"5000 changing color/theme/size/press/visibility draws: filters %,d→%,d; radius arrays %,d→%,d%n",of,nf,oa,na);
 for(int k=0;k<=3;k++){Check e=new Check();int mask=(1<<k)-1;run(e,true,0,24,mask,true,false);long f=filters,s=scalarArrays,t=scratchArrays;for(int i=0;i<1000;i++)run(e,true,0,24,mask,true,false);check(filters==f&&scalarArrays==s&&scratchArrays==t,"stable selected allocation");System.out.printf("%d avatars stable: %d targeted objects/draw -> 0 after warmup%n",k,2+k);}
 Check c=new Check();PorterDuffColorFilter first=c.getCompactCommentTint(0xff123456),second=c.getCompactCommentTint(0xff876543);check(first!=second&&first.color==0xff123456&&second.color==0xff876543,"outer retained local filter after nested tint change");check(c.getCompactCommentTint(0xff876543)==second,"exact tint reuse");
 trace=new ArrayList<>();ImageReceiver r0=c.commentAvatarImages[0],r1=c.commentAvatarImages[1],r2=c.commentAvatarImages[2];r0.radiusCallback=()->c.setCompactCommentAvatarRadius(r1,45);c.setCompactCommentAvatarRadius(r0,12);c.setCompactCommentAvatarRadius(r2,12);check(Arrays.equals(r0.roundRadius,new int[]{12,12,12,12}),"outer receiver retains copied values");check(Arrays.equals(r1.roundRadius,new int[]{45,45,45,45}),"nested recipient owns distinct values");check(Arrays.equals(r2.roundRadius,new int[]{12,12,12,12}),"scratch refilled for next receiver");
 System.out.println("PASS "+checks+" exact draw trace/receiver state/cache ownership/reentry checks");}
 public static void main(String[] a){verify();}
}
'''.replace('RADIUS_METHODS',radius_methods).replace('HELPERS',helpers).replace('OLD',old_draw).replace('NEW',new_draw)
with tempfile.TemporaryDirectory() as t:
    f=Path(t)/'Check.java';f.write_text(h)
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',t,str(f)],check=True)
    subprocess.run(['java','-cp',t,'Check'],check=True)
