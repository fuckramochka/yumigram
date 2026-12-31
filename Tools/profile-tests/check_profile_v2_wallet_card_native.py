#!/usr/bin/env python3
"""Source-extracted native wallet-pill eligibility; never queries an account or wallet."""
from pathlib import Path
import re
import subprocess
import sys
import tempfile

root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
java = root / "TMessagesProj/src/main/java/org/telegram"
source = (java / "ui/ProfileActivity.java").read_text()
chat = (java / "ui/Components/ChatAvatarContainer.java").read_text()


def block(text, signature):
    start = text.index(signature)
    i = text.index("{", start)
    depth = 1
    i += 1
    while depth:
        depth += (text[i] == "{") - (text[i] == "}")
        i += 1
    return text[start:i]


visibility = re.search(r"\bhasBalance\s*=\s*([^;]+);", source).group(0)
wallet_policy = block(source, "private boolean isProfileV2WalletCardCurrent()")
balance_click = block(source, "balanceView.setOnClickListener(v ->").split("{", 1)[1][:-1]
fit = re.search(r"\bfinal boolean hasPill\s*=\s*([^;]+);", chat).group(0)
assert "profileV2WalletAccount = currentAccount;" in block(source, "public boolean onFragmentCreate()")
assert "profileV2WalletOwner = getUserConfig().getClientUserId();" in block(source, "public boolean onFragmentCreate()")
assert "profileV2WalletOwner = 0;" in block(source, "public void onFragmentDestroy()")
assert "balanceView.setBalance(userInfo.wallet_card.totalBalance());" in source
assert "balanceView.setVisibility(hasBalance ? View.VISIBLE : View.GONE);" in source
assert "musicView.setTrailingView(balanceView);" in source
assert "avatarContainer2.addView(balanceView, LayoutHelper.createFrame(-1, -1));" in source
assert "ProfileWalletCardDialog(this, balanceView," in balance_click
assert "getMessagesController().getUser(userId), userInfo.wallet_card)" in balance_click
assert "wallet_card.balance" not in wallet_policy and "wallet_card.balance" not in visibility and "wallet_card.balance" not in fit
assert "dp(119) + dp(44) + dp(hasPill ? 40 : 0)" in chat

harness = r"""
class WalletCardNativeCheck {
    static final class Card { long balance; Card(long balance) { this.balance = balance; } }
    static final class Full {
        long id; Object saved_music; Card wallet_card;
        Full(long id, Card card) { this.id = id; this.wallet_card = card; }
    }
    static final class Config {
        long owner = 10L;
        long getClientUserId() { return owner; }
    }
    static final class Args {
        long peer;
        long getLong(String key, long fallback) { return "user_id".equals(key) ? peer : fallback; }
    }
    static final class Messages { Object getUser(long id) { return new Object(); } }
    static final class ProfileWalletCardDialog {
        Card card;
        ProfileWalletCardDialog(WalletCardNativeCheck f, Object v, Object u, Card c) { card = c; }
    }
    int currentAccount = 2, profileV2WalletAccount = 2;
    long profileV2WalletOwner = 10L, userId = 42L;
    boolean v2 = true, hasBalance, myProfile;
    Object imageUpdater, balanceView = new Object(), activity = new Object();
    Full userInfo;
    Config config = new Config();
    Messages messages = new Messages();
    int clicks;
    Card lastCard;
    Config getUserConfig() { return config; }
    Messages getMessagesController() { return messages; }
    Object getParentActivity() { return activity; }
    boolean isProfileV2User() { return v2; }
    void showDialog(ProfileWalletCardDialog d) { clicks++; lastCard = d.card; }
    POLICY
    boolean visible() { VISIBILITY return hasBalance; }
    void click(Object v) { CLICK }
    static boolean reserve(Full profileInfo, long peer) {
        Args args = new Args(); args.peer = peer;
        FIT
        return hasPill;
    }
    static int checks;
    static void check(boolean b, String why) { checks++; if (!b) throw new AssertionError(why); }
    public static void main(String[] args) {
        for (long amount: new long[]{0L, 1L, 9_999_999L, 99_999_999L, 100_000_000L, Long.MAX_VALUE}) {
            WalletCardNativeCheck x = new WalletCardNativeCheck();
            Card card = new Card(amount);
            x.userInfo = new Full(42L, card);
            check(x.visible(), "published card must be visible at amount " + amount);
            check(reserve(x.userInfo, 42L), "early photo fit reserves a real card at amount " + amount);
            x.click(x.balanceView);
            check(x.clicks == 1 && x.lastCard == card, "native dialog gets exact card object");
            x.click(new Object());
            check(x.clicks == 1, "retired view does not open another dialog");
            x.imageUpdater = new Object();
            check(!x.visible(), "settings/editor still suppresses profile pill");
            x.click(x.balanceView);
            check(x.clicks == 1, "editor cannot trigger stale profile card");
            x.myProfile = true;
            check(x.visible(), "own profile still shows published card");
            x.imageUpdater = null;
            x.myProfile = false;
            x.config.owner = 33L;
            check(!x.visible(), "reused account slot cannot display previous owner's public card");
            x.click(x.balanceView);
            check(x.clicks == 1, "retired account slot rejects stale tap");
            x.config.owner = 10L;
            x.currentAccount = 3;
            check(!x.visible(), "wrong account rejects retained card");
            x.click(x.balanceView);
            check(x.clicks == 1, "wrong-account tap rejected");
            x.currentAccount = 2;
            x.profileV2WalletOwner = 0L;
            check(!x.visible(), "destroyed owner rejects retained card");
            x.profileV2WalletOwner = 10L;
            x.userInfo.id = 77L;
            check(!x.visible(), "wrong peer's card not displayed");
            check(!reserve(x.userInfo, 42L), "wrong peer card does not affect photo fit");
            x.click(x.balanceView);
            check(x.clicks == 1, "wrong peer tap rejected");
            x.userInfo.saved_music = new Object();
            check(reserve(x.userInfo, 42L), "existing music fit unchanged");
            x.userInfo = new Full(42L, null);
            check(!x.visible() && !reserve(x.userInfo, 42L), "no card means no invented pill");
            x.click(x.balanceView);
            check(x.clicks == 1, "absent card cannot open wallet dialog");
            x.userInfo = null;
            check(!x.visible() && !reserve(null, 42L), "no UserFull means no wallet");
            // Legacy stock logic must not acquire the V2 owner/peer/amount guard.
            x.v2 = false; x.currentAccount = 99; x.profileV2WalletOwner = 0L;
            x.userInfo = new Full(77L, card);
            check(x.visible(), "legacy existing visibility unchanged");
            x.click(x.balanceView);
            check(x.clicks == 2 && x.lastCard == card, "legacy tap behavior unchanged");
            x.imageUpdater = new Object();
            check(!x.visible(), "legacy editor guard unchanged");
            x.userInfo = null;
            check(!x.visible(), "legacy missing card remains hidden");
        }
        System.out.println("Profile wallet native-card eligibility: " + checks + " synthetic assertions PASS");
    }
}
"""
harness = harness.replace("POLICY", wallet_policy).replace("VISIBILITY", visibility).replace("CLICK", balance_click).replace("FIT", fit)
with tempfile.TemporaryDirectory() as tmp:
    out = Path(tmp)
    path = out / "WalletCardNativeCheck.java"
    path.write_text(harness)
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", tmp, str(path)], check=True)
    subprocess.run(["java", "-cp", tmp, "WalletCardNativeCheck"], check=True)
