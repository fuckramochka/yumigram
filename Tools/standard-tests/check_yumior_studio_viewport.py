#!/usr/bin/env python3
"""Exercise actual Studio sizing arithmetic plus source integration (not Android runtime)."""
from pathlib import Path
import subprocess
import sys
import tempfile

root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
src=root/'TMessagesProj/src/main/java/org/telegram/ui'
activity=(src/'YumiInterfaceSettingsActivity.java').read_text()
layout=(src/'YumiorStudioLayout.java').read_text()
assert 'new YumiorStudioLayout(context, root, pageScroll, AndroidUtilities.dp(48))' in activity
assert 'return new StudioContent(viewport, cancel, select, previewingActive);' in activity
assert 'root.addView(pageScroll, LayoutHelper.createLinear(-1, LayoutHelper.WRAP_CONTENT));' in activity
assert 'child.measure(childWidthSpec(contentWidth, params), ViewGroup.getChildMeasureSpec(unbounded,' in layout
assert 'fixedHeight += (long) child.getMeasuredHeight() + params.topMargin + params.bottomMargin;' in layout
assert 'boolean nextOuter = needsOuterScroll(bounded, offered, fixedHeight, minimumSampleHeight);' in layout
assert 'page.measure(childWidthSpec(contentWidth, body), sampleSpec);' in layout
assert 'body.height = sampleHeight(bounded, nextOuter, mode == MeasureSpec.EXACTLY,' in layout
assert 'body.weight = 0f;' in layout
assert 'setVerticalScrollBarEnabled(outerScroll);' in layout
assert 'page.setVerticalScrollBarEnabled(!outerScroll && pageScrollbar);' in layout
assert 'return outerScroll && super.onInterceptTouchEvent(event);' in layout
assert 'return outerScroll && super.onTouchEvent(event);' in layout
assert 'if (page.getScrollY() != 0) page.scrollTo(0, 0);' in layout
assert 'if (getScrollY() != 0)' in layout
assert 'setLayoutParams(' not in layout and 'post(' not in layout and 'removeView' not in layout

# Extract actual production branch logic, then adversarially vary physical
# viewport, intrinsic chrome and actual intrinsic native body measurements.
def block(needle):
    start=layout.index(needle); pos=layout.index('{',start); depth=1; end=pos+1
    while depth:
        depth+=(layout[end]=='{')-(layout[end]=='}');end+=1
    return layout[start:end]
with tempfile.TemporaryDirectory() as path:
    p=Path(path); test=p/'Test.java'
    test.write_text('''public class Test {
'''+block('static boolean needsOuterScroll(')+'\n'+block('static int sampleHeight(')+'''
 static int checks;
 static void check(boolean v){checks++;if(!v)throw new AssertionError("studio layout "+checks);}
 public static void main(String[] args){
  // Reachable short split-pane 2x chrome, no room for the preview.
  check(needsOuterScroll(true,160,172,48));
  check(sampleHeight(true,true,false,0,420,48)==420);
  // Previous normal phone and landscape retain a fixed action footer.
  check(!needsOuterScroll(true,600,172,48));
  check(!needsOuterScroll(true,296,172,48));
  for(int size=0;size<=720;size+=4) for(int fixed=0;fixed<=420;fixed+=7)
   for(int m:new int[]{48,100,400,1800}) for(boolean exact:new boolean[]{false,true}) {
    int available=Math.max(0,size-fixed);
    boolean outer=needsOuterScroll(true,size,fixed,48);
    int measured=outer?m:Math.min(m,available);
    int sample=sampleHeight(true,outer,exact,available,measured,48);
    check(outer==(size-fixed<48));
    if(outer){
      check(sample==Math.max(48,m));
      check((long)fixed+sample>size);
    }else{
      check(sample>=48&&sample<=available);
      check((long)fixed+sample<=size);
      check(sample==(exact?available:Math.max(48,Math.min(available,m))));
    }
   }
  check(!needsOuterScroll(false,0,100000,48));
  check(sampleHeight(false,false,false,0,800,48)==800);
  check(needsOuterScroll(true,Integer.MAX_VALUE,Long.MAX_VALUE,48));
  System.out.println("PASS "+checks+" Studio fixed/outer scroll geometry cases (actual extracted decisions)");
 }
}''')
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',str(p),str(test)],check=True)
    subprocess.run(['java','-cp',str(p),'Test'],check=True)
