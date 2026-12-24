#!/usr/bin/env python3
"""Exercise the production badge action guards of real row and title callers."""
from pathlib import Path
import re
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1]

FILES = (
    ("Cells/DialogCell.java", "hasVisibleYumigramNameBadge", "yumigramNameBadge"),
    ("Cells/ProfileSearchCell.java", "hasVisibleYumigramNameBadge", "yumigramNameBadge"),
    ("ActionBar/SimpleTextView.java", "hasVisibleYumigramBadge", "yumigramBadge"),
)


def read(path):
    path = "TMessagesProj/src/main/java/org/telegram/ui/" + path
    return (subprocess.check_output(["git", "show", f"{sys.argv[1]}:{path}"], cwd=ROOT, text=True)
            if len(sys.argv) > 1 else (ROOT / path).read_text())


def extract(src, method):
    cursor = src.index(method)
    first = src.index("{", cursor)
    depth = 1
    for pos in range(first + 1, len(src)):
        depth += (src[pos] == "{") - (src[pos] == "}")
        if depth == 0:
            return src[cursor:pos + 1]
    raise AssertionError(f"incomplete Java method: {method}")


def fixture(file, predicate, badge):
    src = read(file)
    invoke = extract(src, "public boolean performAccessibilityAction(")
    gate = (extract(src, f"private boolean {predicate}()") if f"private boolean {predicate}()" in src else "")
    # Run the actual registration condition plus action dispatch. Avoid unrelated
    # app/theme/strings state in the rest of onInitializeAccessibilityNodeInfo.
    node = extract(src, "public void onInitializeAccessibilityNodeInfo(")
    advertise = re.search(
        rf"if \(([^{{}}]+)\) \{{\s*{badge}\.addAccessibilityAction\(info, ([^;]+)\);", node)
    assert advertise, file
    # Profile Channel previews now also gate the native host on the viewed
    # account owner; extract the real predicate and retain both early guards.
    preview_owner = (extract(src, "private boolean isProfileChannelPreviewOwnerCurrent()")
                     if "private boolean isProfileChannelPreviewOwnerCurrent()" in src else "")
    owner_advertise = ""
    owner_cases = ""
    if preview_owner:
        assert "if (!isProfileChannelPreviewOwnerCurrent()) return false;" in invoke
        assert "if (!isProfileChannelPreviewOwnerCurrent()) {" in node
        owner_advertise = "if (!isProfileChannelPreviewOwnerCurrent()) return false;"
        owner_cases = """
          yumigramBadgeUser = user.id = 1;
          profileChannelAccountScoped = true;
          profileChannelPreviewOwner = 1;
          UserConfig.owner = 1;
          check(advertise() && performAccessibilityAction(1, null), "current profile preview badge");
          UserConfig.owner = 2;
          check(!advertise() && !performAccessibilityAction(1, null), "retired profile preview badge hidden");
          profileChannelAccountScoped = false;
          check(advertise() && performAccessibilityAction(1, null), "legacy badge unaffected");
        """
    return f"""
      final {badge}Owner runtime = new {badge}Owner();
      final class {badge}Owner extends Mock {{
        {gate}
        {preview_owner}
        {invoke.replace("super.performAccessibilityAction(action, arguments)", "false")}
        boolean advertise() {{
          Info info = new Info();
          {owner_advertise}
          if ({advertise[1]}) {{ {badge}.addAccessibilityAction(info, {advertise[2]}); }}
          return info.count == 1;
        }}
        void prove() {{
          check(!advertise() && !performAccessibilityAction(1, null), "bound but not drawn");
          yumigramBadgeBounds.visible = yumigramBadgeTap.visible = true;
          check(advertise() && performAccessibilityAction(1, null), "visible badge must stay reachable");
          yumigramBadgeBounds.visible = yumigramBadgeTap.visible = false;
          check(!advertise() && !performAccessibilityAction(1, null), "previous action cannot outlive width/rebind");
          yumigramBadgeBounds.visible = yumigramBadgeTap.visible = true;
          user.id = yumigramBadgeUser = 2;
          check(!advertise() && !performAccessibilityAction(1, null), "old badge cannot represent new owner");
          {owner_cases}
        }}
      }}
    """


base = """
public class BadgeVisibilityCheck {
  static void check(boolean result, String message) { if (!result) throw new AssertionError(message); }
  static class Bundle {}
  static class Info { int count; }
  static class User { long id = 1; }
  static class R { static class id { static int acc_action_chat_preview = 2; } }
  static class UI { void showChatPreview(Object cell) {} }
  static class Bounds { boolean visible; boolean isEmpty() {return !visible;} }
  static class Tap {
    boolean visible;
    boolean isDrawn(UserBadgeSpan badge) { return badge != null && visible; }
  }
  static class UserBadgeSpan {
    static boolean isBadgeAccessibilityAction(int action) { return action == 1; }
    boolean isCurrentFor(long owner) { return owner == 1; }
    boolean performBadgeAccessibilityAction(Object o, long id, int action) { return isCurrentFor(id); }
    void addAccessibilityAction(Info i, long owner) { if (isCurrentFor(owner)) i.count++; }
  }
  static class UserConfig {
    static long owner = 1;
    static UserConfig getInstance(int account) { return new UserConfig(); }
    long getClientUserId() { return owner; }
  }
  static class Mock {
    int currentAccount;
    boolean profileChannelAccountScoped;
    long profileChannelPreviewOwner;
    User user = new User();
    UI parentFragment;
    long yumigramBadgeUser = 1;
    UserBadgeSpan yumigramBadge = new UserBadgeSpan(), yumigramNameBadge = yumigramBadge;
    Bounds yumigramBadgeBounds = new Bounds();
    Tap yumigramBadgeTap = new Tap();
  }
  FIXTURE
  public static void main(String[] ignored) { new BadgeVisibilityCheck().runtime.prove(); }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    source = Path(tmp) / "BadgeVisibilityCheck.java"
    for file, predicate, badge in FILES:
        source.write_text(base.replace("FIXTURE", fixture(file, predicate, badge)), encoding="utf-8")
        subprocess.run(["java", str(source)], check=True)
        print(f"{file}: hidden, visible, stale geometry, rebind passed")
