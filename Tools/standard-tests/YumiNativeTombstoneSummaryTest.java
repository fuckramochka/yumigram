import org.telegram.messenger.yumigram.YumiNativeTombstoneSummary;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static java.util.Arrays.copyOf;

public final class YumiNativeTombstoneSummaryTest {
    private static int checks;
    private static final String GOOD_ID = "ABCDEF0123456789";
    private static final String APP = "/data/app/~~synthetic/me.yumigram.app.web-synthetic/base.apk!lib/arm64-v8a/libtmessages.49.so";
    private static final String SYSTEM = "/apex/com.android.runtime/lib64/bionic/libc.so";
    private static final String PRIVATE = "/data/user/0/SYNTHETIC_PRIVATE_PATH/plugin.so";

    private static void check(boolean ok, String why) {
        checks++;
        if (!ok) throw new AssertionError(why);
    }

    private static byte[] cat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) out.writeBytes(part);
        return out.toByteArray();
    }
    private static byte[] var(long value) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        do {
            int b = (int)(value & 0x7f);
            value >>>= 7;
            out.write(b | (value != 0 ? 0x80 : 0));
        } while (value != 0);
        return out.toByteArray();
    }
    private static byte[] v(int field, long value) {
        return cat(var((long) field << 3), var(value));
    }
    private static byte[] m(int field, byte[] value) {
        return cat(var(((long) field << 3) | 2), var(value.length), value);
    }
    private static byte[] t(int field, String value) {
        return m(field, value.getBytes(StandardCharsets.UTF_8));
    }
    private static byte[] frame(String path, long rel, String id) {
        return cat(v(1, rel), t(6, path), t(8, id),
                v(2, 0x123456789L), v(3, 0xabcdef), t(4, "SYNTHETIC_FUNCTION_PRIVATE"));
    }
    private static byte[] map(int key, byte[] thread) {
        return m(16, cat(v(1, key), m(2, thread)));
    }
    private static byte[] thread(int id, byte[]... frames) {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        data.writeBytes(v(1, id));
        data.writeBytes(t(2, "SYNTHETIC_THREAD_PRIVATE"));
        data.writeBytes(m(3, new byte[]{1,2,3,4})); // forbidden register data
        data.writeBytes(m(5, "SYNTHETIC_MEMORY_PRIVATE".getBytes(StandardCharsets.UTF_8)));
        for (byte[] f: frames) data.writeBytes(m(4, f));
        return data.toByteArray();
    }
    private static byte[] root(int tid, byte[]... chunks) {
        return cat(v(6, tid), cat(chunks), m(10, cat(v(1, 11), v(3, -6),
                t(2,"SYNTHETIC_SIGNAL_PRIVATE"))));
    }
    private static YumiNativeTombstoneSummary.Summary parse(byte[] bytes) {
        return YumiNativeTombstoneSummary.parse(new ByteArrayInputStream(bytes));
    }
    private static void status(byte[] bytes, YumiNativeTombstoneSummary.Status status, String why) {
        var result = parse(bytes);
        check(result.status == status, why + ": " + result.status);
        if (status != YumiNativeTombstoneSummary.Status.AVAILABLE) {
            check(result.frames.isEmpty() && result.signalNumber == null && result.signalCode == null,
                    "failure never emits partial metadata: " + why);
        }
    }

    public static void main(String[] ignored) throws Exception {
        var S = YumiNativeTombstoneSummary.Status.AVAILABLE;
        var malformed = YumiNativeTombstoneSummary.Status.MALFORMED;
        var order = YumiNativeTombstoneSummary.Status.UNAVAILABLE_ORDER;
        var limit = YumiNativeTombstoneSummary.Status.TOO_LARGE;
        var missing = YumiNativeTombstoneSummary.Status.NO_MATCHING_THREAD;
        // Nonmatching thread value deliberately isn't valid protobuf: it must
        // be skipped without decoding any private internals.
        byte[] validThread = thread(123, frame(APP, 0x12345, GOOD_ID),
                frame(PRIVATE, 0x88, GOOD_ID), frame(SYSTEM, 0x456, "00aabbcc"),
                frame(APP, -1, GOOD_ID), frame(APP, 0x1_0000_0000L, GOOD_ID),
                frame(APP, 88, "PRIVATE_NOT_ELF_HEX"), frame(APP, 42, "abcdef1"),
                cat(t(6, APP),t(8, GOOD_ID)), // omitted rel_pc is not invented
                frame("/data/user/0/SYNTHETIC/libtmessages.49.so", 0x88, GOOD_ID));
        byte[] valid = root(123, map(456,new byte[]{(byte)0xff}),
                t(14,"SYNTHETIC_ABORT_PRIVATE"), m(18,new byte[]{1,2,3}),
                m(17,new byte[]{4,5,6}), m(19,new byte[]{7,8,9}),
                map(123,validThread), v(29, 0x123456789L),
                cat(var((30L<<3)|5), new byte[4]),
                cat(var((31L<<3)|1), new byte[8]));
        var value = parse(valid);
        check(value.status == S && value.frames.size() == 2, "exact crash thread only, known modules only");
        check(value.signalNumber == 11 && value.signalCode == -6, "validated signal numeric fields");
        var a = value.frames.get(0); var b = value.frames.get(1);
        check(a.index == 0 && a.module.equals("libtmessages.49.so") && a.relativePc == 0x12345
                && a.buildId.equals("abcdef0123456789"),"known installed APK relative frame");
        check(b.index == 2 && b.module.equals("libc.so") && b.relativePc == 0x456
                && b.buildId.equals("00aabbcc"),"known system frame and original ordinal");
        check(!value.framesLimited, "small frame list");
        try {
            value.frames.clear();
            throw new AssertionError("mutable frame result");
        } catch (UnsupportedOperationException expected) { checks++; }
        // Public output schema cannot contain raw payload strings, ids or paths.
        check(Set.of("status","signalNumber","signalCode","frames","framesLimited").equals(
                Set.of(Arrays.stream(value.getClass().getFields()).map(f -> f.getName()).toArray(String[]::new))),
                "summary public fields allowlist");
        check(Set.of("index","module","relativePc","buildId").equals(
                Set.of(Arrays.stream(a.getClass().getFields()).map(f -> f.getName()).toArray(String[]::new))),
                "frame public fields allowlist");

        status(cat(map(123,validThread),v(6,123)), order,"tid after exact map fails closed");
        status(root(123,m(16,cat(m(2,validThread),v(1,123)))), order,
                "matching map value before key fails closed");
        status(cat(map(456,new byte[]{(byte)0xff}),v(6,123),map(123,validThread)),S,
                "nonmatching map before tid can be skipped safely");
        status(cat(v(6,123),map(456,new byte[]{(byte)0xff})),missing,"no exact crash map");
        status(map(123,validThread),missing,"missing root crash tid never guessed");
        status(root(123,map(123,validThread),map(123,validThread)),malformed,"duplicate map key");
        status(root(123,map(456,new byte[0]),map(456,new byte[0]),map(123,validThread)),malformed,
                "duplicate ignored map identity");
        status(root(123,v(6,123),map(123,validThread)),malformed,"duplicate explicit tid");
        status(root(123,map(123,thread(999,frame(APP,7,GOOD_ID)))),malformed,
                "map key/thread id mismatch");
        status(root(123, m(16,cat(v(1,123),v(1,123),m(2,validThread)))),malformed,"duplicate entry key");
        status(root(123, m(16,cat(v(1,123),m(2,validThread),m(2,validThread)))),malformed,"duplicate entry value");
        status(root(123, m(16,v(1,123))),malformed,"map without thread value");
        status(root(123,map(123,validThread),m(10,v(1,11))),malformed,"duplicate signal message");
        status(root(123,map(123,thread(123,cat(v(1,1),v(1,2),t(6,APP),t(8,GOOD_ID))))),malformed,
                "duplicate relative PC");
        status(root(123,map(123,thread(123,cat(v(1,1),t(6,APP),t(6,SYSTEM),t(8,GOOD_ID))))),malformed,
                "duplicate file name");
        status(root(123,map(123,thread(123,cat(v(1,1),t(6,APP),t(8,GOOD_ID),t(8,GOOD_ID))))),malformed,
                "duplicate build id");
        status(root(123,map(123,cat(v(1,123),v(1,123)))),malformed,"duplicate thread id");
        status(cat(v(6,123),map(123,validThread),m(10,cat(v(1,11),v(1,11)))),malformed,
                "duplicate signal number");
        status(cat(v(6,123),map(123,validThread),m(10,v(3,9999999))),malformed,"invalid signal code");
        status(cat(v(6,123),map(123,validThread),m(10,v(1,0))),malformed,"invalid signal number");
        status(cat(v(6,-1),map(123,validThread)),malformed,"out-of-range tid");
        status(new byte[]{(byte)0x80},malformed,"truncated varint");
        status(new byte[]{(byte)0x80,0},malformed,"noncanonical zero tag");
        status(new byte[]{0},malformed,"zero tag");
        status(cat(valid,new byte[]{(byte)(8|3)}),malformed,"unsupported group wire rejected");
        status(cat(valid,new byte[]{(byte)(8|7)}),malformed,"unknown wire type rejected");
        status(cat(valid,var(0xfffffffffL)),malformed,"oversized tag");
        status(cat(valid,var((31L<<3)|2),var(8),new byte[7]),malformed,
                "truncated skipped payload cannot pass via skip beyond EOF");
        status(cat(valid,var((31L<<3)|2),var(YumiNativeTombstoneSummary.MAX_BYTES + 1)),limit,"oversized declared field");
        status(copyOf(valid,valid.length-1),malformed,"truncation inside final signal");
        byte[] overActual = cat(valid, m(30,new byte[YumiNativeTombstoneSummary.MAX_BYTES]));
        status(overActual,limit,"hard input byte budget");
        ByteArrayOutputStream many = new ByteArrayOutputStream();
        many.writeBytes(v(6,9999));
        for(int i=1;i<=257;i++) many.writeBytes(map(i,new byte[0]));
        status(many.toByteArray(),limit,"hard thread entry bound");
        byte[][] frames = new byte[24][];
        for(int i=0;i<frames.length;i++) frames[i]=frame(APP,i,GOOD_ID);
        value=parse(root(123,map(123,thread(123,frames))));
        check(value.status==S&&value.frames.size()==20&&value.framesLimited,"hard top-frame cap");
        check(value.frames.get(19).relativePc==19&&value.frames.get(19).index==19,"exact first 20 frame order");
        value=parse(root(123,map(123,thread(123,
                frame("/data/app/other.app-random/base.apk!lib/arm64-v8a/libtmessages.49.so",8,GOOD_ID),
                frame("/data/user/0/synthetic/libc.so",9,GOOD_ID),
                frame("/system/lib64/libc.so extra text",10,GOOD_ID),
                frame("/vendor/lib64/libc.so",11,GOOD_ID),
                frame("/data/app/~~random/me.yumigram.app.web-S/lib/arm64/libpython3.11.so",12,GOOD_ID),
                frame("libllama.so",13,GOOD_ID),
                frame("/apex/com.android.art/lib64/libart.so",14,GOOD_ID),
                frame("a".repeat(513),15,GOOD_ID),
                frame(APP,16,"a".repeat(130)),
                frame(APP,17,"a".repeat(8))))));
        check(value.status==S && value.frames.size()==4, "strict module/path/build ID allowlist");
        check(value.frames.get(0).module.equals("libpython3.11.so")&&value.frames.get(0).relativePc==12,
                "known extracted native library");
        check(value.frames.get(1).module.equals("libllama.so")&&value.frames.get(2).module.equals("libart.so"),
                "known bare/system module");
        check(value.frames.get(3).buildId.equals("aaaaaaaa"),"validated minimal even hex build-id");
        // InputStream implementations may deliver short/occasionally zero reads.
        class OddStream extends ByteArrayInputStream {
            boolean zero, closed;
            OddStream(byte[] b){super(b);}
            @Override public synchronized int read(byte[] b,int off,int len){
                if(!zero){zero=true;return 0;}
                zero=false;return super.read(b,off,Math.min(len,3));
            }
            @Override public void close(){closed=true;}
        }
        OddStream odd=new OddStream(valid);
        value=YumiNativeTombstoneSummary.parse(odd);
        check(value.status==S&&value.frames.size()==2&&odd.closed,"short/zero reads + owned close");
        OddStream broken=new OddStream(copyOf(valid,valid.length-1));
        check(YumiNativeTombstoneSummary.parse(broken).status==malformed&&broken.closed,
                "close even on malformed stream");
        InputStream failure=new InputStream(){
            @Override public int read() throws IOException {throw new IOException("SYNTHETIC_PRIVATE_EXCEPTION");}
        };
        check(YumiNativeTombstoneSummary.parse(failure).status==YumiNativeTombstoneSummary.Status.IO_ERROR,
                "IO error text never output");
        check(YumiNativeTombstoneSummary.parse(null).status==YumiNativeTombstoneSummary.Status.NO_TRACE,
                "evicted/no trace valid empty state");
        System.out.println(checks+" bounded native tombstone parser assertions passed; synthetic input only");
    }
}
