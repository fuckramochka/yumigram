import java.nio.file.*;
import java.util.*;
import java.lang.management.ManagementFactory;
import java.util.concurrent.*;

final class Bench {
    static final TranslitOracle oracle=new TranslitOracle();
    static final TranslitCached cached=new TranslitCached();
    static final TranslitMutable mutable=new TranslitMutable();
    static long checks;
    static volatile int sink;
    static void equal(String expected,String actual,String label){
        if(!Objects.equals(expected,actual))throw new AssertionError(label+" expected="+escaped(expected)+" actual="+escaped(actual));
        checks++;
    }
    static String escaped(String s){
        if(s==null)return "null";StringBuilder b=new StringBuilder();for(int i=0;i<s.length();i++)b.append(String.format("\\u%04x",(int)s.charAt(i)));return b.toString();
    }
    static String[] synthetic(int size,int seed){
        String[] base={"alpha beta", "sample file", "group 24", "preview 123", " user-name ", "reader 007", "test@example.invalid", "window panel",
            "тест повідомлення", "приєднатись до чату", "перевірка тексту", "звук музика", "поддержка кириллицы", "йо ё щ ъ ь",
            "über Größen", "façade déjà vu", "İstanbul İzmir", "áéíóú ñç", "ấu á ð ß", "𝕊 😀 ᶇ", "spaced  text"};
        String[] result=new String[size];Random random=new Random(seed);
        for(int i=0;i<size;i++){
            int kind=random.nextInt(100),j=kind<60?random.nextInt(8):kind<85?8+random.nextInt(6):14+random.nextInt(base.length-14);
            result[i]=base[j]+" "+Integer.toString(random.nextInt(100000));
        }
        return result;
    }
    static void initRace() throws Exception {
        String[] data=synthetic(200,51);String[] expected=new String[data.length];
        for(int i=0;i<data.length;i++)expected[i]=oracle.getTranslitString(data[i],true,false);
        ExecutorService pool=Executors.newFixedThreadPool(8);CountDownLatch gate=new CountDownLatch(1);
        var jobs=new ArrayList<Future<?>>();
        for(int t=0;t<8;t++)jobs.add(pool.submit(()->{try{gate.await();}catch(InterruptedException e){throw new RuntimeException(e);}
            for(int i=0;i<data.length;i++)if(!expected[i].equals(TranslitFast.getTranslitString(data[i],true,false)))throw new AssertionError("concurrency init");}));
        gate.countDown();for(var job:jobs)job.get();pool.shutdown();checks+=8L*data.length;
    }
    static void parity(){
        Locale old=Locale.getDefault();
        try{
            for(boolean ru:new boolean[]{false,true}){
                for(int c=0;c<=0xffff;c++){
                    String src=String.valueOf((char)c),exp=oracle.getTranslitString(src,ru,false);
                    equal(exp,TranslitFast.getTranslitString(src,ru,false),"default BMP "+Integer.toHexString(c));
                    equal(exp,cached.getTranslitString(src,ru,false),"cached BMP");
                    equal(exp,mutable.getTranslitString(src,ru,false),"mutable BMP");
                    equal(exp,TranslitNative.one(src,ru),"native BMP "+Integer.toHexString(c));
                }
                String[] test={null,""," ","i\u0307","\u0130","\u0131","\uD800","\uDC00","A\uD800B", "😀","ЩЁЪЬ", "Straße", "ᶇꜳїі", "a’я"};
                for(String s:test){String exp=oracle.getTranslitString(s,ru,false);equal(exp,TranslitFast.getTranslitString(s,ru,false),"edge");equal(exp,mutable.getTranslitString(s,ru,false),"mutable edge");equal(exp,TranslitNative.one(s,ru),"native edge");}
                Random r=new Random(7100+(ru?1:0));
                String[] random=new String[6000];
                for(int j=0;j<random.length;j++){
                    int n=r.nextInt(96);StringBuilder sb=new StringBuilder(n);
                    for(int k=0;k<n;k++)sb.append((char)r.nextInt(65536));
                    String s=sb.toString();random[j]=s;
                    String exp=oracle.getTranslitString(s,ru,false);
                    equal(exp,TranslitFast.getTranslitString(s,ru,false),"random Java");equal(exp,mutable.getTranslitString(s,ru,false),"mutable random");equal(exp,TranslitNative.one(s,ru),"random Rust");
                }
                String[] batch=TranslitNative.batch(random,ru);
                if(batch==null||batch.length!=random.length)throw new AssertionError("batch length");
                for(int j=0;j<random.length;j++)equal(oracle.getTranslitString(random[j],ru,false),batch[j],"batch random");
                String[] edges=TranslitNative.batch(test,ru); for(int j=0;j<test.length;j++)equal(oracle.getTranslitString(test[j],ru,false),edges[j],"batch null/edge");
            }
            for(Locale locale:new Locale[]{Locale.ROOT,Locale.US,Locale.GERMANY,Locale.forLanguageTag("tr-TR"),Locale.forLanguageTag("az-Latn-AZ"),Locale.forLanguageTag("lt-LT")}){
                Locale.setDefault(locale);
                for(boolean ru:new boolean[]{false,true}){
                    for(int c=0;c<=0xffff;c++){
                        String src=String.valueOf((char)c),exp=oracle.getTranslitString(src,ru,true);equal(exp,TranslitFast.getTranslitString(src,ru,true),"onlyEnglish BMP locale="+locale+" code="+Integer.toHexString(c));equal(exp,mutable.getTranslitString(src,ru,true),"mutable onlyEnglish");
                    }
                    String[] cases={null,""," ","İ","I","i\u0307","  İ  ","ÄŜ", "Àá", "̇", "’", "ї", "їі", "ЁЩ", "Щъ", "a-b", "0", "&", "😀", "\uD800"};
                    for(String s:cases){String exp=oracle.getTranslitString(s,ru,true);equal(exp,TranslitFast.getTranslitString(s,ru,true),"onlyEnglish locale edge");equal(exp,mutable.getTranslitString(s,ru,true),"mutable onlyEnglish edge");}
                    Random random=new Random(90412+locale.hashCode());
                    for(int i=0;i<1000;i++){
                        StringBuilder s=new StringBuilder();for(int k=0;k<random.nextInt(30);k++)s.append((char)random.nextInt(65536));
                        String exp=oracle.getTranslitString(s.toString(),ru,true);equal(exp,TranslitFast.getTranslitString(s.toString(),ru,true),"onlyEnglish locale random");equal(exp,mutable.getTranslitString(s.toString(),ru,true),"mutable onlyEnglish random");
                    }
                }
                System.out.println("locale "+locale+" cumulative assertions "+checks);
            }
        }finally{Locale.setDefault(old);}
    }
    @SuppressWarnings("unchecked")
    static HashMap<String,String> map(Object o,String name)throws Exception {
        var f=o.getClass().getDeclaredField(name);f.setAccessible(true);return (HashMap<String,String>)f.get(o);
    }
    static void assignMap(Object o,String name,HashMap<String,String> value)throws Exception {
        var f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,value);
    }
    static final class TrackingMap extends HashMap<String,String> {
        final List<Object> identities=new ArrayList<>();
        TrackingMap(Map<String,String> original){super(original);}
        @Override public String get(Object key){identities.add(key);return super.get(key);}
    }
    static void initRaceMutable() throws Exception {
        assignMap(mutable,"translitChars",new HashMap<>(map(oracle,"translitChars")));
        assignMap(mutable,"ruTranslitChars",new HashMap<>(map(oracle,"ruTranslitChars")));
        String[] data=synthetic(200,72); String[] expected=new String[data.length];
        for(int i=0;i<data.length;i++)expected[i]=oracle.getTranslitString(data[i],true,false);
        ExecutorService pool=Executors.newFixedThreadPool(8); CountDownLatch start=new CountDownLatch(1);
        var jobs=new ArrayList<Future<?>>();
        for(int t=0;t<8;t++)jobs.add(pool.submit(()->{try{start.await();}catch(InterruptedException e){throw new RuntimeException(e);}
            for(int i=0;i<data.length;i++)if(!expected[i].equals(mutable.getTranslitString(data[i],true,false)))throw new AssertionError("fixed key cache concurrent initialization");}));
        start.countDown(); for(var job:jobs)job.get(); pool.shutdown(); checks+=8L*data.length;
    }
    static void mutableMapParity()throws Exception{
        for(String input:new String[]{new String(""),new String("unmapped string")}){
            String x=oracle.getTranslitString(input,true,false),y=mutable.getTranslitString(input,true,false);
            equal(x,y,"unmapped reference content");
            if((x==input)!=(y==input))throw new AssertionError("unmapped input reference behavior");
            checks++;
        }
        for(Object p:new Object[]{oracle,mutable}){
            var c=map(p,"translitChars");var r=map(p,"ruTranslitChars");
            c.put("a","TEST");c.put("а","OVERRIDE");c.put("i\u0307","SPECIAL");c.put("\u4e00","CJK");r.put("а","RUSSIAN");
        }
        for(boolean ru:new boolean[]{false,true})for(boolean english:new boolean[]{false,true})for(String q:new String[]{"aаa", "İ", "一", "a一 а", "aaaa", null,""})
            equal(oracle.getTranslitString(q,ru,english),mutable.getTranslitString(q,ru,english),"live map updates");
        // Custom get() implementations must see original substring objects and call count.
        TrackingMap a=new TrackingMap(map(oracle,"translitChars"));
        TrackingMap b=new TrackingMap(map(mutable,"translitChars"));
        assignMap(oracle,"translitChars",a);assignMap(mutable,"translitChars",b);
        equal(oracle.getTranslitString("aaaa",true,false),mutable.getTranslitString("aaaa",true,false),"custom map fallback");
        if(a.identities.size()!=b.identities.size()||a.identities.size()!=4)throw new AssertionError("custom map lookup count");
        for(int i=1;i<a.identities.size();i++)if((a.identities.get(i)==a.identities.get(i-1))!=(b.identities.get(i)==b.identities.get(i-1)))throw new AssertionError("custom map object identity behavior");
        checks+=4;
    }
    static String[] call(int mode,String[] src){
        if(mode==3)return TranslitNative.batch(src,true);
        String[] out=new String[src.length];
        for(int i=0;i<src.length;i++)out[i]=switch(mode){
            case 0->oracle.getTranslitString(src[i],true,false);
            case 1->TranslitFast.getTranslitString(src[i],true,false);
            case 2->TranslitNative.one(src[i],true);
            case 4->cached.getTranslitString(src[i],true,false);
            case 5->mutable.getTranslitString(src[i],true,false);
            default->throw new AssertionError();
        };return out;
    }
    static long allocated(){return ((com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean()).getThreadAllocatedBytes(Thread.currentThread().threadId());}
    static double pct(long[] a,double p,int n){Arrays.sort(a);return a[(int)Math.ceil(a.length*p)-1]/1000.0/n;}
    static void benchmark(int rows,int samples){
        String[][] corpora=new String[8][];for(int i=0;i<corpora.length;i++)corpora[i]=synthetic(rows,150+i);
        for(int t=0;t<120;t++)for(int m=0;m<6;m++)sink+=call(m,corpora[t%8]).length;
        long[][] ns=new long[6][samples],alloc=new long[6][samples];Random rand=new Random(rows);
        for(int i=0;i<samples;i++){
            String[] corpus=corpora[rand.nextInt(8)];int shift=rand.nextInt(6);
            for(int j=0;j<6;j++){
                int mode=(j+shift)%6;long b=allocated(),t=System.nanoTime();String[] result=call(mode,corpus);
                ns[mode][i]=System.nanoTime()-t;alloc[mode][i]=allocated()-b;
                sink+=result[rows-1].length();
            }
        }
        String[] modes={"original","java_sparse","rust_JNI_single","rust_JNI_batch","java_cached_keys","java_mutable_lazy"};
        for(int i=0;i<6;i++){
            Arrays.sort(alloc[i]);double bytes=(double)alloc[i][samples/2]/rows;
            System.out.printf(Locale.ROOT,"rows=%d mode=%s median_us_per_row=%.3f p95_us_per_row=%.3f JVM_alloc_bytes_per_row=%.1f%n",rows,modes[i],pct(ns[i],.5,rows),pct(ns[i],.95,rows),bytes);
        }
    }
    public static void main(String[] args)throws Exception{
        System.load(Path.of("libtranslit.so").toAbsolutePath().toString());initRace();initRaceMutable();parity();
        if(Arrays.asList(args).contains("--bench")){benchmark(20,800);benchmark(1000,350);}
        mutableMapParity();
        System.out.println("TOTAL exact assertions="+checks+" sink="+sink);
    }
}
