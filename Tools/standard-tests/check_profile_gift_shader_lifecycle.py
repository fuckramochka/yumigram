#!/usr/bin/env python3
"""Execute the production lazy gift-shader methods with counting API stand-ins.

This verifies Java resource ownership, not GPU/native allocation or rendering.
"""
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
source = (root / 'TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java').read_text()


def method(signature):
    start = source.index(signature)
    begin = source.index('{', start)
    level = 1
    end = begin + 1
    while level:
        level += (source[end] == '{') - (source[end] == '}')
        end += 1
    return source[start:end]


constructor = method('public ProfileGiftsView(Context context')
assert 'new RuntimeShader' not in constructor
assert source.count('new RuntimeShader(PROFILE_GIFT_DROP_SHADER)') == 1
assert 'if (alpha <= 0.0f)' in source[:source.index('final Object candidateShader')]
assert 'dropRadius > 0f ? getProfileGiftDropShader(canvas) : null' in source
assert method('protected void onDetachedFromWindow()').index('releaseProfileGiftDropShader();') < method('protected void onDetachedFromWindow()').index('super.onDetachedFromWindow();')
assert 'releaseProfileGiftDropShader();' in method('private void retireProfileGiftOwner()')
assert 'recycle(' not in method('private void releaseProfileGiftDropShader()')
assert source.count('profileGiftDropShaderFailed = false') == 0

java = r'''
public class GiftShaderLifecycleFixture {
    static class Build { static class VERSION { static int SDK_INT = 36; } }
    static class Canvas {
        final boolean hw;
        Canvas(boolean hw) { this.hw = hw; }
        boolean isHardwareAccelerated() { return hw; }
    }
    static class RuntimeShader {
        static int created;
        static boolean fail, fatal;
        RuntimeShader(String text) {
            created++;
            if (fatal) throw new OutOfMemoryError("simulated VM error");
            if (fail) throw new IllegalArgumentException("simulated driver rejection");
        }
    }
    static class Paint {
        RuntimeShader shader;
        boolean failSet;
        void setShader(RuntimeShader shader) {
            if (shader != null && failSet) throw new IllegalArgumentException("simulated setShader rejection");
            this.shader = shader;
        }
    }
    static final String PROFILE_GIFT_DROP_SHADER = "fixture";
    final Paint profileGiftDropPaint = new Paint();
    private Object profileGiftDropShader;
    private boolean profileGiftDropShaderFailed;
    boolean attached;
    boolean isAttachedToWindow() { return attached; }
'''+method('private Object getProfileGiftDropShader(Canvas canvas)')+'\n'+method('private void releaseProfileGiftDropShader()')+r'''
    static int checks;
    static void check(boolean condition, String name) {
        checks++;
        if (!condition) throw new AssertionError(name);
    }
    public static void main(String[] args) {
        Canvas hw = new Canvas(true), sw = new Canvas(false);
        GiftShaderLifecycleFixture f = new GiftShaderLifecycleFixture();
        check(RuntimeShader.created == 0, "initial view no compile");
        check(f.getProfileGiftDropShader(hw) == null && RuntimeShader.created == 0, "detached hardware no compile");
        f.attached = true;
        Build.VERSION.SDK_INT = 32;
        check(f.getProfileGiftDropShader(hw) == null && RuntimeShader.created == 0, "old SDK no compile");
        Build.VERSION.SDK_INT = 36;
        check(f.getProfileGiftDropShader(sw) == null && RuntimeShader.created == 0, "software Canvas no compile");
        Object first = f.getProfileGiftDropShader(hw);
        check(first != null && RuntimeShader.created == 1, "first hardware gift compile");
        check(f.profileGiftDropPaint.shader == first, "paint and shader exact owner");
        for (int i=0; i<200; i++) check(f.getProfileGiftDropShader(hw) == first, "reuse each draw");
        check(RuntimeShader.created == 1 && f.getProfileGiftDropShader(sw) == null, "software fallback leaves shared owner intact");
        f.attached = false;
        f.releaseProfileGiftDropShader();
        check(f.profileGiftDropPaint.shader == null && f.profileGiftDropShader == null, "detach references retired");
        f.releaseProfileGiftDropShader();
        check(f.getProfileGiftDropShader(hw) == null && RuntimeShader.created == 1, "late detached hardware draw cannot recreate");
        f.attached = true;
        check(f.getProfileGiftDropShader(hw) != first && RuntimeShader.created == 2, "reattach first visible draw reacquires");
        f.releaseProfileGiftDropShader();
        RuntimeShader.fail = true;
        check(f.getProfileGiftDropShader(hw) == null && RuntimeShader.created == 3 && f.profileGiftDropPaint.shader == null, "compile failure fallback");
        RuntimeShader.fail = false;
        f.releaseProfileGiftDropShader();
        check(f.getProfileGiftDropShader(hw) == null && RuntimeShader.created == 3, "no retries after failure even after retirement");
        GiftShaderLifecycleFixture g = new GiftShaderLifecycleFixture();
        g.attached = true;
        g.profileGiftDropPaint.failSet = true;
        check(g.getProfileGiftDropShader(hw) == null && g.profileGiftDropPaint.shader == null && g.profileGiftDropShader == null && g.profileGiftDropShaderFailed, "paint failure retires ownership");
        check(g.getProfileGiftDropShader(hw) == null && RuntimeShader.created == 4, "paint failure not retried");
        GiftShaderLifecycleFixture h = new GiftShaderLifecycleFixture();
        h.attached = true;
        RuntimeShader.fatal = true;
        try { h.getProfileGiftDropShader(hw); throw new AssertionError("VM error swallowed"); }
        catch (OutOfMemoryError expected) { checks++; }
        check(!h.profileGiftDropShaderFailed && h.profileGiftDropPaint.shader == null, "VM error not marked ordinary failure");
        System.out.println("PASS " + checks + " gift shader lifecycle assertions");
    }
}
'''
with tempfile.TemporaryDirectory(prefix='gift-shader-test-') as temp:
    path = Path(temp)
    (path/'GiftShaderLifecycleFixture.java').write_text(java)
    subprocess.run(['javac', str(path/'GiftShaderLifecycleFixture.java')], check=True)
    subprocess.run(['java', '-cp', temp, 'GiftShaderLifecycleFixture'], check=True)
