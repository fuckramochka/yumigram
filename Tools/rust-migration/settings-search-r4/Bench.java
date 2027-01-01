import java.nio.file.*;
import java.util.*;
import java.lang.management.ManagementFactory;

final class Bench {
    static long checks;
    static volatile long sink;
    static void eq(int[] expected,int[] actual,String msg){
        if(!Arrays.equals(expected,actual))throw new AssertionError(msg+" expected "+Arrays.toString(expected)+" actual "+Arrays.toString(actual));
        checks++;
    }
    static List<String> queries(int lang){
        var set=new LinkedHashSet<String>();
        Collections.addAll(set, "", " ", "  ", "settings", "find", "open", "and", "параметри", "налаштування",
            "музика", "музыка", "music", "му", "mu", "spotify", "профіль", "ПРОФИЛЬ", "profyl", "proifle",
            "профіль в2", "profile V2", "відео", "звук", "голос", "help", "апк", "apk", "ghjafqk", "рудз",
            "ъ", "ь", "’", "ї", "m", "]", "m ]", "п", "s", "update", "знайди оновлення", "не включить обновления",
            "disable stories", "поиск плагин", "ні", "öffne musik", "İ", "I", "ı", "İstanbul", "𝔸", "😀",
            "\uD800", "\uDC00", "\uD800x", "ΣΟΣ", "ß", "ñ", "e\u0301", " a\t b ", "foo𐐀bar");
        for(int i=0;i<Fixtures.KEYS.length;i++){
            set.add(Fixtures.KEYS[i]);set.add(Fixtures.TITLES[lang][i]);
            String[] words=Prepared.WORDS.split(Fixtures.ALIASES[i]+" "+Fixtures.TITLES[lang][i]);
            for(String w:words){
                if(w.length()>0){
                    set.add(w);set.add(w.substring(0,Math.min(2,w.length())));
                    if(w.length()>=4){set.add(w.substring(0,w.length()-1));set.add(w.substring(0,2)+w.charAt(3)+w.charAt(2)+w.substring(4));}
                }
            }
            for(String x:Oracle.conv(Fixtures.TITLES[lang][i].toLowerCase(Locale.ROOT)))set.add(x);
        }
        Random random=new Random(0x51a100+lang);
        String[] pool=set.toArray(String[]::new);
        for(int i=0;i<300;i++){
            String a=pool[random.nextInt(pool.length)],b=pool[random.nextInt(pool.length)];
            switch(random.nextInt(6)){
                case 0->set.add(a+" "+b);
                case 1->set.add(a+"  "+b);
                case 2->set.add(a+"-"+b);
                case 3->set.add(a.toUpperCase(Locale.ROOT));
                case 4->{if(!a.isEmpty())set.add(a.substring(0,a.length()/2)+(char)random.nextInt(65536)+a.substring(a.length()/2));}
                default->set.add(a+"’"+b);
            }
        }
        var list=new ArrayList<>(set);list.add(null);return list;
    }
    static int[] oracleOrder(String q){return Oracle.search(q).stream().mapToInt(e->e.title).toArray();}
    static void parity(int lang){
        Fixtures.use(lang,1);ExactCandidate.ENTRIES=Oracle.ENTRIES;var rows=Prepared.corpus();int[] encoded=Prepared.encode(rows);
        List<String> queries=queries(lang);
        for(String q:queries){
            var pq=new Prepared.Query(q);
            var actual=Prepared.scores(pq,rows);
            eq(oracleOrder(q), Prepared.order(actual), "Java order "+lang+" "+q);
            eq(Prepared.order(actual),ExactCandidate.search(q).stream().mapToInt(e->e.title).toArray(),"Actual production source extraction "+q);
            var lq=new ExactCandidate.Checker(q);
            eq(actual,Prepared.nativeScores(encoded,Prepared.encode(pq),rows.length),"Rust score "+lang+" "+q);
            String norm=q==null?"":q.trim().toLowerCase(Locale.ROOT);
            for(int i=0;i<rows.length;i++){
                var e=Oracle.ENTRIES.get(i);
                boolean a=Oracle.matches(q,e.keywords), b=Oracle.matches(q,Oracle.titles[e.title]);
                if(a!=Prepared.matches(pq,rows[i].keywords())||b!=Prepared.matches(pq,rows[i].rawTitle()))
                    throw new AssertionError("match mismatch "+lang+" "+i+" "+q+" "+a+" "+b);
                int expected=(e.key.equals(norm)||a||b)?(norm.isEmpty()?0:Oracle.score(norm,e)):-1;
                if(expected!=actual[i])throw new AssertionError("score mismatch "+lang+" "+i+" "+q+" "+expected+" "+actual[i]);
                if(a!=lq.matches(e.keywords)||b!=lq.matches(Oracle.titles[e.title]))throw new AssertionError("lazy match "+q);
                if(expected>=0&&!norm.isEmpty()&&expected!=lq.score(e))throw new AssertionError("lazy score "+q);
                checks+=6;
            }
        }
        if(Prepared.nativeScores(Arrays.copyOf(encoded,encoded.length-1),Prepared.encode(new Prepared.Query("music")),rows.length)!=null)
            throw new AssertionError("truncated corpus accepted");
        if(Prepared.nativeScores(encoded,new int[]{-1},rows.length)!=null)throw new AssertionError("invalid query accepted");
        if(Prepared.nativeScores(encoded,Prepared.encode(new Prepared.Query("music")),rows.length-1)!=null)throw new AssertionError("wrong row count accepted");
        checks+=3;
        System.out.println("parity "+Fixtures.LANGS[lang]+" queries="+queries.size()+" rows="+rows.length+" cumulative_checks="+checks+" packed_units="+encoded.length);
    }
    static int[] run(int mode,String q,Prepared.Row[] rows,int[] encoded){
        return switch(mode){
          case 0 -> oracleOrder(q);
          case 1 -> Prepared.order(Prepared.scores(new Prepared.Query(q),rows));
          case 2 -> Prepared.order(Prepared.nativeScores(encoded,Prepared.encode(new Prepared.Query(q)),rows.length));
          case 3 -> Prepared.order(Prepared.scores(new Prepared.Query(q),Prepared.corpus()));
          case 4 -> Prepared.order(Prepared.nativeScores(Prepared.encode(Prepared.corpus()),Prepared.encode(new Prepared.Query(q)),rows.length));
          case 5 -> ExactCandidate.search(q).stream().mapToInt(e->e.title).toArray();
          default -> throw new IllegalArgumentException();
        };
    }
    static long allocated(){
        var m=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        return m.getThreadAllocatedBytes(Thread.currentThread().threadId());
    }
    static long qtile(long[] a,double p){Arrays.sort(a);return a[(int)Math.ceil(a.length*p)-1];}
    static void bench(int repeat,int n){
        Fixtures.use(2,repeat);ExactCandidate.ENTRIES=Oracle.ENTRIES;var rows=Prepared.corpus();int[] encoded=Prepared.encode(rows);
        String[] q={"music","музика","профіль","знайди оновлення","добавити відео","автоматична перевірка оновлень",
            "еквалайзер","профль","confirm_voice_call","плагін","settings","відкрити плеєр","му","с","x","tiktok","download apk",
            "spotify","foo bar", "record voice", "dynamic color", "privacy settings", "тикток музика","tiktok music"};
        var rnd=new Random(0x42+repeat);
        for(int j=0;j<200;j++)for(int mode=0;mode<6;mode++)sink+=run(mode,q[j%q.length],rows,encoded).length;
        long[][] ns=new long[6][n], alloc=new long[6][n];
        for(int j=0;j<n;j++){
            String query=q[rnd.nextInt(q.length)];
            int first=rnd.nextInt(6);
            for(int k=0;k<6;k++){
                int mode=(first+k)%6;long b=allocated();long t=System.nanoTime();
                int[] out=run(mode,query,rows,encoded);
                ns[mode][j]=System.nanoTime()-t;alloc[mode][j]=allocated()-b;
                sink+=out.length;
            }
        }
        String[] names={"exact_oracle","java_cached","rust_JNI_cached","java_cold","rust_JNI_cold","production_exact_lazy"};
        for(int i=0;i<6;i++)
            System.out.printf(Locale.ROOT,"benchmark rows=%d mode=%s median_us=%.2f p95_us=%.2f alloc_median_bytes=%d%n",
                rows.length,names[i],qtile(ns[i],.5)/1000.,qtile(ns[i],.95)/1000.,qtile(alloc[i],.5));
    }
    public static void main(String[] args){
        System.load(Path.of("libsettings.so").toAbsolutePath().toString());
        for(int i=0;i<4;i++)parity(i);
        if (Arrays.asList(args).contains("--bench")) {bench(1,600);bench(10,300);bench(50,100);}
        System.out.println("TOTAL checks="+checks+" sink="+sink);
    }
}
