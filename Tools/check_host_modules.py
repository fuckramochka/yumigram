#!/usr/bin/env python3
"""Offline badge/style/player smoke. Never calls GitHub or reads signing secrets."""
import base64
import contextlib
import importlib.util
import io
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
from types import SimpleNamespace
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "TMessagesProj"
JAVA = APP / "src/main/java"
ASSETS = APP / "src/main/assets/yumigram/badges"


def run(*args, **kwargs):
    return subprocess.run([str(a) for a in args], check=True, **kwargs)


def check(test, message):
    if not test:
        raise AssertionError(message)


JAVA_CHECK = r'''
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.telegram.messenger.MusicQueueOrder;
import org.telegram.messenger.yumigram.style.*;
import org.telegram.messenger.yumigram.tiktok.TikTokUrlParser;
import org.telegram.ui.music.*;

public class YumigramHostCheck {
    static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    public static void main(String[] args) {
        for (InterfaceStyle style : InterfaceStyle.values())
            check(InterfaceStyle.fromKey(style.key, InterfaceStyle.YUMI) == style, "style key");
        check(InterfaceStyle.fromKey("unknown", InterfaceStyle.YUMI) == InterfaceStyle.YUMI, "fallback");
        check(ShapeTokens.telegram().bubbleRadius == 17 && ShapeTokens.yumi().bubbleRadius > 17, "bubble shapes");
        check(ShapeTokens.md3().avatarRadius(26) == 13, "MD3 avatar geometry");
        check(InterfaceLayout.yumi().navigation == InterfaceLayout.Navigation.YUMI_DOCK, "Yumi dock");
        check(InterfaceLayout.md3().navigation != InterfaceLayout.glass().navigation, "distinct navigation");
        check(MotionTokens.md3().duration(100) == 120 && MotionTokens.glass().duration(100) == 110, "motion");
        for (PlayerMetrics metrics : List.of(PlayerMetrics.telegram(), PlayerMetrics.yumi(), PlayerMetrics.md3(), PlayerMetrics.glass())) {
            check(metrics.queueRowHeight > metrics.queueCoverSize, "art fits queue row");
            check(metrics.queueRowHeight > metrics.queueActionSize, "action fits queue row");
        }
        check(PlayerMetrics.glass().coverRadius > PlayerMetrics.telegram().coverRadius, "player geometry");

        var songs = new ArrayList<>(List.of("old", "playing", "end"));
        check(MusicQueueOrder.copy(MusicQueueOrder.copy(songs, false), false).equals(songs), "queue direction roundtrip");
        check(MusicQueueOrder.insertNext(songs, "playing", "OLD", s -> s.toLowerCase(Locale.ROOT)), "insert next");
        check(songs.equals(List.of("playing", "OLD", "end")), "duplicate wrapper consolidated");
        check(!MusicQueueOrder.insertNext(songs, "stale", "end", s -> s), "stale selection ignored");
        check("1:01:01".equals(MusicFormatUtils.formatClock(3661)), "elapsed time");
        check(MusicFormatUtils.formatAudioBadge("audio/flac", "track.flac", 8000000, 100).startsWith("FLAC"), "codec badge");

        var lyrics = LrcParser.parse("[00:10.00]<00:10.00>Hello <00:10.50>world\n[00:05]First\n[ar:Artist]");
        check(lyrics.size() == 2 && lyrics.get(0).ms == 5000, "sort timestamp and filter metadata");
        check("Hello world".equals(lyrics.get(1).text) && lyrics.get(1).words.size() == 2, "word timestamps");
        check(LrcParser.active(lyrics, 11000) == 1 && LrcParser.active(lyrics, 5000) == 0, "seek backwards");
        check(TikTokUrlParser.isMediaUrl("https://vm.tiktok.com/ZM6AbCdEf/"), "TikTok short link");
        check(!TikTokUrlParser.isMediaUrl("https://tiktok.com.example.org/@u/video/1234567890"), "host allowlist");
        List<Integer> photos = new ArrayList<>();
        for (int i = 0; i < 25; i++) photos.add(i);
        check(TikTokUrlParser.chunkForTelegramAlbums(photos, 10).stream().map(List::size).toList()
              .equals(List.of(10, 10, 5)), "carousel album limits");
        System.out.println("Host Java: 4 style profiles, player queue/time/lyrics, TikTok URL/album checks passed");
    }
}
'''

BADGE_CHECK = r'''
package com.exteragram.messenger.badges;

public class BadgeHostCheck {
    public static void main(String[] args) {
        var marks = BadgePaths.MARKS;
        if (marks.length != 3) throw new AssertionError("badge design count");
        var first = new java.util.HashSet<String>();
        for (var group : marks) {
            if (group.length < 3 || !first.add(group[0].path())) throw new AssertionError("distinct geometry");
            for (var part : group)
                if (!part.path().startsWith("M") || part.duration() <= 0 || part.start() < 0 ||
                    part.start() + part.duration() > 1000 || part.width() < 0)
                    throw new AssertionError("invalid path/timing");
        }
        System.out.println("Badge compiler: three distinct designs, deterministic output, invalid SVG rejected");
    }
}

// Substitute only the Android-side constructor; badge geometry is generated by the real production compiler.
class YumiBadgeDrawable {
    record Part(String path, int color, float width, int start, int duration, int dx, int dy, int angle) {}
}
'''


def compile_and_run(work):
    style = JAVA / "org/telegram/messenger/yumigram/style"
    specs = ["InterfaceStyle", "InterfaceLayout", "ShapeTokens", "MotionTokens", "PlayerMetrics"]
    music = JAVA / "org/telegram/ui/music"
    manuals = [style / f"{name}.java" for name in specs] + [
        music / f"{name}.java" for name in ["MusicFormatUtils", "LrcParser"]
    ] + [
        JAVA / "org/telegram/messenger/MusicQueueOrder.java",
        JAVA / "org/telegram/messenger/yumigram/tiktok/TikTokUrlParser.java",
    ]
    java_test = work / "YumigramHostCheck.java"
    java_test.write_text(JAVA_CHECK)
    badge_test = work / "BadgeHostCheck.java"
    badge_test.write_text(BADGE_CHECK)
    generated = Path("com/exteragram/messenger/badges/BadgePaths.java")
    compiler = APP / "tools/BadgeCompiler.java"
    out1, out2 = work / "first", work / "second"
    run("java", compiler, ASSETS, out1)
    run("java", compiler, ASSETS, out2)
    check((out1 / generated).read_bytes() == (out2 / generated).read_bytes(), "nondeterministic badge generation")
    invalid = work / "invalid"
    shutil.copytree(ASSETS, invalid)
    source = invalid / "yumi-frame.svg"
    text = source.read_text()
    first_path = next(line for line in text.splitlines() if "<path " in line)
    source.write_text(text.replace("</svg>", first_path + "\n</svg>"))
    rejected = subprocess.run(["java", str(compiler), str(invalid), str(work / "reject")],
                              capture_output=True, check=False, timeout=20)
    check(rejected.returncode != 0 and not (work / "reject" / generated).exists(), "invalid SVG accepted")
    compiled = work / "classes"
    run("java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", compiled, java_test,
        badge_test, out1 / generated, *manuals)
    run("java", "-cp", compiled, "YumigramHostCheck")
    run("java", "-cp", compiled, "com.exteragram.messenger.badges.BadgeHostCheck")


def check_registry(work):
    # Any production GH request is intercepted in-process. Cryptography uses only
    # an ephemeral test key, not environment configuration or a remote identity.
    spec = importlib.util.spec_from_file_location("badge_publish", ROOT / "Tools/publish_badges.py")
    api = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(api)
    key = work / "offline.pem"
    run("openssl", "genpkey", "-algorithm", "EC", "-pkeyopt", "ec_paramgen_curve:P-256", "-out", key)
    store = {"body": None, "sha": None, "writes": 0, "conflict": False}
    encode = base64.b64encode
    decode = base64.b64decode

    def envelope():
        return json.loads(decode(store["body"]))

    def payload():
        return json.loads(decode(envelope()["payload"]))

    def signed(data):
        msg = encode(json.dumps(data, sort_keys=True, separators=(",", ":")).encode())
        signature = subprocess.check_output(["openssl", "dgst", "-sha256", "-sign", str(key)], input=api.PREFIX + msg)
        return encode(json.dumps({"payload": msg.decode(), "signature": encode(signature).decode()}).encode()).decode()

    def done(code=0, stdout=b"", stderr=b""):
        return subprocess.CompletedProcess([], code, stdout, stderr)

    def transport(command, **kwargs):
        if command[0] == "openssl":
            return subprocess.run(command, capture_output=True, **kwargs)
        check(command[:2] == ["gh", "api"], "unexpected operation")
        if len(command) == 3:
            check(command[-1] == f"{api.FILE}?ref={api.BRANCH}", "unexpected GH read")
            if store["body"] is None:
                return done(1, stderr=b"HTTP 404")
            return done(stdout=json.dumps({"content": store["body"], "sha": store["sha"]}).encode())
        check(command == ["gh", "api", "-X", "PUT", api.FILE, "--input", "-"], "unexpected GH write")
        body = json.loads(kwargs["input"])
        check(body["branch"] == api.BRANCH and body.get("sha") == store["sha"], "lost compare-and-swap")
        if store["conflict"]:
            store["conflict"] = False
            current = payload()
            current["assignments"]["77"] = 3
            current["revision"] += 1
            store.update(body=signed(current), sha="concurrent")
            return done(1, stderr=b"HTTP 409")
        store.update(body=body["content"], sha=f"local-{store['writes']}", writes=store["writes"] + 1)
        return done()

    def call(action, user="3001", badge=2):
        api.publish(SimpleNamespace(action=action, user_id=user, badge=badge), key)

    with patch.object(api, "run", transport), patch.object(api.time, "sleep"), contextlib.redirect_stdout(io.StringIO()):
        call("grant")
        check(payload() == {"version": 1, "revision": 0, "assignments": {"3001": 2}}, "initial grant")
        call("grant")
        call("revoke", "4002")
        check(store["writes"] == 1, "no-op action wrote a revision")
        store["conflict"] = True
        call("grant", "4002", 1)
        check(payload()["assignments"] == {"3001": 2, "4002": 1, "77": 3}, "concurrent edit lost")
        check(payload()["revision"] == 2 and store["writes"] == 2, "unexpected revision")
        call("revoke", "3001")
        check(payload()["assignments"] == {"4002": 1, "77": 3}, "revoke was not applied")
        forged = envelope()
        data = payload()
        data["assignments"]["88"] = 3
        forged["payload"] = encode(json.dumps(data).encode()).decode()
        store["body"] = encode(json.dumps(forged).encode()).decode()
        try:
            call("grant")
        except RuntimeError as exc:
            check("signature verification failed" in str(exc), "wrong failure reason")
        else:
            raise AssertionError("tampered registry was accepted")
        check(store["writes"] == 3, "tampered registry was written")
    print("Badge registry: signed grant/revoke, no-op, concurrent merge, tamper rejection passed (offline)")


if __name__ == "__main__":
    sys.dont_write_bytecode = True
    with tempfile.TemporaryDirectory(prefix="yumigram-host-") as directory:
        work = Path(directory)
        compile_and_run(work)
        check_registry(work)
