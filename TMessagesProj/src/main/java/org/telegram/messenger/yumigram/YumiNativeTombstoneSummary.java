package org.telegram.messenger.yumigram;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Privacy-limited native crash summary. Does not open system traces itself.
 * Caller must explicitly elect to open a REASON_CRASH_NATIVE trace for its own
 * main process on API 31+. This class owns/closes the supplied stream.
 *
 * Wire field numbers pinned to AOSP debuggerd/proto/tombstone.proto:
 * https://android.googlesource.com/platform/system/core/+/de173eae2f54be6cb480b74acb2b5940e7cf4e95/debuggerd/proto/tombstone.proto
 *
 * One-pass, bounded streaming. Never emit user/process identifiers, raw paths,
 * memory/registers/absolute PC/SP, function names, logs, abort or other text.
 * Only static known module names, validated relative PC and build ID, and
 * validated numeric signal information from the selected crash thread.
 */
public final class YumiNativeTombstoneSummary {
    public static final int MAX_BYTES = 4 * 1024 * 1024;
    private static final int MAX_THREADS = 256;
    public static final int MAX_FRAMES = 20;
    private static final int MAX_PATH_BYTES = 512;
    private static final int MAX_BUILD_ID_BYTES = 128;
    private static final long MAX_REL_PC = 0xffffffffL;
    private static final String[] PACKAGED = {
            // Exact T8 ARM64 archive library basenames; do not infer unknown
            // dynamically installed plugin modules from their filenames.
            "libc++_shared.so", "libchaquopy_java.so", "libcrypto_chaquopy.so",
            "libcrypto_python.so", "libdatastore_shared_counter.so",
            "libextera_analyzer.so", "libextera_analyzer_loader.so", "libexterahook.so",
            "libggml-base.so", "libggml-cpu.so", "libggml.so", "liblanguage_id_l2c_jni.so",
            "libllama.so", "libllama_jni.so", "libpython3.11.so", "libpython3.so",
            "libshadowhook.so", "libshadowhook_nothing.so", "libsqlite3_chaquopy.so",
            "libsqlite3_python.so", "libssl_chaquopy.so", "libssl_python.so",
            "libtmessages.49.so", "libtwidget.so"
    };
    private static final String[] SYSTEM = {
            "libc.so", "libm.so", "libdl.so", "libart.so", "libartbase.so",
            "libandroid_runtime.so", "libnativehelper.so", "liblog.so",
            "libandroid.so", "libbinder.so", "libutils.so", "libbase.so",
            "libgui.so", "libui.so", "libEGL.so", "libGLESv2.so", "libvulkan.so",
            "libmediandk.so", "libstagefright.so", "libhwui.so", "libc++.so",
            "linker64", "linker"
    };

    public enum Status {
        AVAILABLE, NO_TRACE, NO_MATCHING_THREAD, UNAVAILABLE_ORDER,
        MALFORMED, TOO_LARGE, IO_ERROR
    }

    public static final class Frame {
        public final int index;
        public final String module;
        public final long relativePc;
        /** Validated lowercase hex ELF build ID. */
        public final String buildId;
        private Frame(int index, String module, long relativePc, String buildId) {
            this.index = index;
            this.module = module;
            this.relativePc = relativePc;
            this.buildId = buildId;
        }
    }

    public static final class Summary {
        public final Status status;
        public final Integer signalNumber;
        public final Integer signalCode;
        public final List<Frame> frames;
        public final boolean framesLimited;
        private Summary(Status status, Integer signalNumber, Integer signalCode,
                        List<Frame> frames, boolean framesLimited) {
            this.status = status;
            this.signalNumber = signalNumber;
            this.signalCode = signalCode;
            this.frames = Collections.unmodifiableList(new ArrayList<>(frames));
            this.framesLimited = framesLimited;
        }
    }

    private YumiNativeTombstoneSummary() {}

    public static Summary parse(InputStream stream) {
        if (stream == null) return empty(Status.NO_TRACE);
        try (InputStream input = stream) {
            return parseRoot(new Wire(input));
        } catch (Limit e) {
            return empty(Status.TOO_LARGE);
        } catch (Invalid e) {
            return empty(Status.MALFORMED);
        } catch (IOException | RuntimeException e) {
            // Never retain or log exception text originating from a raw trace.
            return empty(Status.IO_ERROR);
        }
    }

    private static Summary empty(Status status) {
        return new Summary(status, null, null, Collections.emptyList(), false);
    }

    private static final class Signal {
        Integer number, code;
    }

    private static final class ThreadSummary {
        final List<Frame> frames = new ArrayList<>();
        boolean limited;
    }

    private static final class Entry {
        int key;
        ThreadSummary accepted;
    }

    private static Summary parseRoot(Wire w) throws IOException {
        Integer crashTid = null;
        Signal signal = null;
        Set<Integer> seenKeys = new HashSet<>();
        ThreadSummary selected = null;
        while (true) {
            final int tag = w.tag(MAX_BYTES, true);
            if (tag == 0) break;
            final int field = tag >>> 3, type = tag & 7;
            if (field == 6) { // Tombstone.tid uint32
                require(type == 0 && crashTid == null);
                crashTid = positiveTid(w.varint(MAX_BYTES));
            } else if (field == 10) { // Tombstone.signal_info Signal
                require(type == 2 && signal == null);
                signal = parseSignal(w, w.messageEnd(MAX_BYTES));
            } else if (field == 16) { // Tombstone.threads map<uint32, Thread>
                require(type == 2);
                if (seenKeys.size() >= MAX_THREADS) throw new Limit();
                Entry entry = parseEntry(w, w.messageEnd(MAX_BYTES), crashTid);
                // Strict against duplicate map keys, including discarded entries.
                require(seenKeys.add(entry.key));
                if (entry.accepted != null) {
                    require(selected == null);
                    selected = entry.accepted;
                }
            } else {
                w.skipField(type, MAX_BYTES);
            }
        }
        if (crashTid == null || !seenKeys.contains(crashTid)) return empty(Status.NO_MATCHING_THREAD);
        // Protobuf fields may arrive out of order. If the matching thread
        // could not be identified before its value, fail closed. Decoding
        // nonmatching thread values or buffering raw bytes to replay is not
        // an acceptable way to support reordering.
        if (selected == null) return empty(Status.UNAVAILABLE_ORDER);
        return new Summary(Status.AVAILABLE, signal == null ? null : signal.number,
                signal == null ? null : signal.code, selected.frames, selected.limited);
    }

    private static Signal parseSignal(Wire w, int end) throws IOException {
        Signal signal = new Signal();
        while (w.position < end) {
            int tag = w.tag(end, false);
            int field = tag >>> 3, type = tag & 7;
            if (field == 1) { // Signal.number int32
                require(type == 0 && signal.number == null);
                long value = w.varint(end);
                require(value >= 1 && value <= 128);
                signal.number = (int) value;
            } else if (field == 3) { // Signal.code int32 (protobuf can sign-extend)
                require(type == 0 && signal.code == null);
                long value = w.varint(end);
                require(value >= -4096 && value <= 4096);
                signal.code = (int) value;
            } else {
                w.skipField(type, end);
            }
        }
        return signal;
    }

    private static Entry parseEntry(Wire w, int end, Integer knownTid) throws IOException {
        Integer key = null;
        boolean valueSeen = false;
        ThreadSummary accepted = null;
        while (w.position < end) {
            int tag = w.tag(end, false);
            int field = tag >>> 3, type = tag & 7;
            if (field == 1) { // map entry key
                require(type == 0 && key == null);
                key = positiveTid(w.varint(end));
            } else if (field == 2) { // map entry value
                require(type == 2 && !valueSeen);
                valueSeen = true;
                int valueEnd = w.messageEnd(end);
                if (knownTid != null && knownTid.equals(key)) {
                    accepted = parseThread(w, valueEnd, key);
                } else {
                    w.discard(valueEnd - w.position, valueEnd);
                }
            } else {
                w.skipField(type, end);
            }
        }
        require(key != null && valueSeen);
        Entry entry = new Entry();
        entry.key = key;
        entry.accepted = accepted;
        return entry;
    }

    private static ThreadSummary parseThread(Wire w, int end, int expectedKey) throws IOException {
        ThreadSummary thread = new ThreadSummary();
        boolean idSeen = false;
        int ordinal = 0;
        while (w.position < end) {
            int tag = w.tag(end, false);
            int field = tag >>> 3, type = tag & 7;
            if (field == 1) { // Thread.id, if encoded, must match map key
                require(type == 0 && !idSeen);
                idSeen = true;
                require(positiveTid(w.varint(end)) == expectedKey);
            } else if (field == 4) { // Thread.current_backtrace
                require(type == 2);
                int frameEnd = w.messageEnd(end);
                if (ordinal < MAX_FRAMES) {
                    Frame frame = parseFrame(w, frameEnd, ordinal);
                    if (frame != null) thread.frames.add(frame);
                    ordinal++;
                } else {
                    thread.limited = true;
                    w.discard(frameEnd - w.position, frameEnd);
                }
            } else {
                w.skipField(type, end);
            }
        }
        return thread;
    }

    private static Frame parseFrame(Wire w, int end, int ordinal) throws IOException {
        Long relPc = null;
        String module = null, buildId = null;
        boolean moduleSeen = false, buildSeen = false;
        while (w.position < end) {
            int tag = w.tag(end, false);
            int field = tag >>> 3, type = tag & 7;
            if (field == 1) { // BacktraceFrame.rel_pc: never use absolute pc/sp
                require(type == 0 && relPc == null);
                long value = w.varint(end);
                relPc = value; // range validated before publishing
            } else if (field == 6) { // file_name: consume <=512 bytes, no raw string retained/output
                require(type == 2 && !moduleSeen);
                moduleSeen = true;
                int pathEnd = w.messageEnd(end);
                int length = pathEnd - w.position;
                if (length > MAX_PATH_BYTES) {
                    w.discard(length, pathEnd);
                } else {
                    byte[] path = w.bytes(length, pathEnd);
                    try { module = knownModule(path); }
                    finally { Arrays.fill(path, (byte) 0); }
                }
            } else if (field == 8) { // build_id, only strict validated hex
                require(type == 2 && !buildSeen);
                buildSeen = true;
                int idEnd = w.messageEnd(end);
                int length = idEnd - w.position;
                if (length > MAX_BUILD_ID_BYTES) {
                    w.discard(length, idEnd);
                } else {
                    byte[] id = w.bytes(length, idEnd);
                    try { buildId = validatedBuildId(id); }
                    finally { Arrays.fill(id, (byte) 0); }
                }
            } else {
                w.skipField(type, end);
            }
        }
        // No synthetic relative PC, unknown binary identity, or arbitrary
        // filename. Missing protobuf-default zero is not emitted as a real PC.
        if (module == null || buildId == null || relPc == null || relPc < 0 || relPc > MAX_REL_PC) return null;
        return new Frame(ordinal, module, relPc, buildId);
    }

    private static String validatedBuildId(byte[] bytes) {
        if (bytes.length < 8 || bytes.length > MAX_BUILD_ID_BYTES || (bytes.length & 1) != 0) return null;
        for (byte raw : bytes) {
            int b = raw & 255;
            if (!(b >= '0' && b <= '9' || b >= 'a' && b <= 'f' || b >= 'A' && b <= 'F')) return null;
        }
        char[] out = new char[bytes.length];
        for (int i = 0; i < bytes.length; i++) {
            int b = bytes[i] & 255;
            out[i] = (char) (b >= 'A' && b <= 'F' ? b + ('a' - 'A') : b);
        }
        try { return new String(out); }
        finally { Arrays.fill(out, '\0'); }
    }

    private static String knownModule(byte[] raw) {
        if (raw.length == 0) return null;
        for (byte value : raw) {
            int c = value & 255;
            if (c < 0x21 || c > 0x7e) return null; // reject control/whitespace/free-text paths
        }
        // Never construct a String from raw file_name. The return value is
        // literally a compiled constant from the known module allowlist.
        for (String name : PACKAGED) {
            if (equalsAscii(raw, name)) return name;
            if (ownedApkModule(raw, "/base.apk!lib/arm64-v8a/" + name)
                    || ownedApkModule(raw, "/base.apk!/lib/arm64-v8a/" + name)
                    || ownedApkModule(raw, "/lib/arm64/" + name)) return name;
        }
        for (String name : SYSTEM) {
            if (equalsAscii(raw, name)
                    || equalsAscii(raw, "/system/lib64/" + name)
                    || equalsAscii(raw, "/system/lib/" + name)
                    || equalsAscii(raw, "/system/bin/" + name)
                    || equalsAscii(raw, "/apex/com.android.runtime/lib64/bionic/" + name)
                    || equalsAscii(raw, "/apex/com.android.runtime/lib/bionic/" + name)
                    || equalsAscii(raw, "/apex/com.android.runtime/bin/" + name)
                    || equalsAscii(raw, "/apex/com.android.art/lib64/" + name)
                    || equalsAscii(raw, "/apex/com.android.art/lib/" + name)) return name;
        }
        return null;
    }

    private static boolean ownedApkModule(byte[] raw, String suffix) {
        if (!atAscii(raw, 0, "/data/app/")) return false;
        int suffixAt = raw.length - suffix.length();
        if (suffixAt < 0 || !atAscii(raw, suffixAt, suffix)) return false;
        for (String prefix : new String[]{"/me.yumigram.app.web-", "/me.yumigram.app-"}) {
            for (int i = "/data/app".length(); i + prefix.length() < suffixAt; i++) {
                if (!atAscii(raw, i, prefix)) continue;
                boolean good = true;
                for (int j = i + prefix.length(); j < suffixAt; j++) {
                    int c = raw[j] & 255;
                    if (!(c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z' || c >= '0' && c <= '9'
                            || c == '-' || c == '_' || c == '=' || c == '~')) {
                        good = false;
                        break;
                    }
                }
                if (good) return true;
            }
        }
        return false;
    }

    private static boolean equalsAscii(byte[] raw, String text) {
        return raw.length == text.length() && atAscii(raw, 0, text);
    }

    private static boolean atAscii(byte[] raw, int index, String text) {
        if (index < 0 || index > raw.length - text.length()) return false;
        for (int i = 0; i < text.length(); i++) {
            if ((raw[index + i] & 255) != text.charAt(i)) return false;
        }
        return true;
    }

    private static int positiveTid(long n) throws Invalid {
        require(n > 0 && n <= Integer.MAX_VALUE);
        return (int) n;
    }

    private static void require(boolean b) throws Invalid {
        if (!b) throw new Invalid();
    }
    private static final class Invalid extends IOException {}
    private static final class Limit extends IOException {}

    /** Bounded wire reader: no recursive generic parser or unbounded field allocation. */
    private static final class Wire {
        final InputStream input;
        int position;
        // Only a small scratch block to consume/check EOF of skipped bytes.
        // No skipped field is constructed as a message/string/retained byte
        // array. Wipe this block after every read, including exceptions.
        final byte[] discardScratch = new byte[4096];
        Wire(InputStream input) { this.input = input; }

        int tag(int end, boolean root) throws IOException {
            if (position == end) {
                if (root) throw new Limit(); // don't read beyond the hard budget
                return 0;
            }
            int first = next(end, root);
            if (first == -1) return 0;
            long value = varintFrom(first, end);
            require(value > 0 && value <= 0xffffffffL);
            int tag = (int) value;
            int field = tag >>> 3, type = tag & 7;
            require(field > 0 && (type == 0 || type == 1 || type == 2 || type == 5));
            return tag;
        }

        int next(int end, boolean allowEof) throws IOException {
            if (position >= MAX_BYTES) throw new Limit();
            require(position < end);
            int value = input.read();
            if (value < 0) {
                if (allowEof) return -1;
                throw new Invalid();
            }
            position++;
            return value;
        }

        long varint(int end) throws IOException { return varintFrom(next(end, false), end); }

        long varintFrom(int first, int end) throws IOException {
            long result = 0;
            int value = first;
            for (int i = 0; i < 10; i++) {
                if (i != 0) value = next(end, false);
                if (i == 9 && (value & 0xfe) != 0) throw new Invalid();
                result |= (long) (value & 0x7f) << (7 * i);
                if ((value & 0x80) == 0) {
                    // Reject noncanonical long encodings rather than silently
                    // accepting malformed/ambiguous identity keys.
                    require(i == 0 || value != 0);
                    return result;
                }
            }
            throw new Invalid();
        }

        int messageEnd(int parentEnd) throws IOException {
            long length = varint(parentEnd);
            require(length >= 0);
            if (length > MAX_BYTES - position) throw new Limit();
            require(length <= parentEnd - position);
            return position + (int) length;
        }

        byte[] bytes(int count, int end) throws IOException {
            require(count >= 0 && count <= end - position);
            byte[] bytes = new byte[count];
            try {
                readFully(bytes, count, end);
                return bytes;
            } catch (IOException | RuntimeException e) {
                Arrays.fill(bytes, (byte) 0);
                throw e;
            }
        }

        void readFully(byte[] buffer, int count, int end) throws IOException {
            require(count >= 0 && count <= buffer.length && count <= end - position);
            int offset = 0;
            while (offset < count) {
                int n = input.read(buffer, offset, count - offset);
                if (n < 0) throw new Invalid();
                if (n == 0) {
                    buffer[offset++] = (byte) next(end, false);
                } else {
                    require(n <= count - offset);
                    position += n;
                    offset += n;
                }
            }
        }

        void discard(int count, int end) throws IOException {
            require(count >= 0 && count <= end - position);
            while (count > 0) {
                int n = Math.min(count, discardScratch.length);
                try { readFully(discardScratch, n, end); }
                finally { Arrays.fill(discardScratch, (byte) 0); }
                count -= n;
            }
        }

        void skipField(int type, int end) throws IOException {
            switch (type) {
                case 0: varint(end); return;
                case 1: discard(8, end); return;
                case 2:
                    int fieldEnd = messageEnd(end);
                    discard(fieldEnd - position, fieldEnd);
                    return;
                case 5: discard(4, end); return;
                default: throw new Invalid();
            }
        }
    }
}
