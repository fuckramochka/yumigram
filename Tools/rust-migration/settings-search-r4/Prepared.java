import java.util.*;
import java.util.regex.Pattern;

final class Prepared {
    static final Pattern WORDS=Pattern.compile("[^\\p{L}\\p{N}]+");
    record Word(String raw, String tr) {}
    static Word[] words(String s, boolean query) {
        return Arrays.stream(WORDS.split(s)).filter(x->!query || (x.length()>2&&!Oracle.stop(x)))
            .map(x->new Word(x,Oracle.tr(x))).toArray(Word[]::new);
    }
    record Text(String raw, String tr, Word[] words) {
        static Text raw(String normalized) {
            return new Text(normalized,Oracle.tr(normalized),Prepared.words(normalized,false));
        }
        static Text of(String value) {
            return raw(value==null?"":value.toLowerCase(Locale.ROOT));
        }
    }
    record Layout(String raw,String tr,boolean different,boolean valid) {}
    record Query(String raw,String tr,boolean valid, int shortcut,Layout[] layouts,Word[] words) {
        Query(String input) { this(input==null?"":input.trim().toLowerCase(Locale.ROOT),0); }
        private Query(String normalized,int ignored) {
            this(normalized,Oracle.tr(normalized),Oracle.valid(normalized,Oracle.tr(normalized)),
                normalized.isEmpty()?1:!normalized.contains(" ")&&Oracle.stop(normalized)?(Oracle.generic(normalized)?1:-1):0,
                Arrays.stream(Oracle.conv(normalized)).map(x->{
                    String tx=Oracle.tr(x); boolean different=!x.equals(normalized);
                    return new Layout(x,tx,different,different && !tx.trim().isEmpty() && Oracle.valid(x,tx));
                }).toArray(Layout[]::new),Prepared.words(normalized,true));
        }
    }
    record Row(String key,Text keywords,Text rawTitle,String scoreTitle,String scoreTitleTr,Text terms) {
        Row(Oracle.Entry e,String title) {
            this(e.key, Text.of(e.keywords),Text.of(title),
                title.trim().toLowerCase(Locale.ROOT),
                Oracle.tr(title.trim().toLowerCase(Locale.ROOT)),
                Text.of(e.keywords+" "+title.trim().toLowerCase(Locale.ROOT)));
        }
    }
    static Row[] corpus() {
        Row[] result=new Row[Oracle.ENTRIES.size()];
        for(int i=0;i<result.length;i++) {
            var entry=Oracle.ENTRIES.get(i);
            result[i]=new Row(entry,Oracle.titles[entry.title]);
        }
        return result;
    }
    static boolean keyboard(Query q,Text terms,String title) {
        for(Layout l:q.layouts) if(l.different&&!l.tr.trim().isEmpty() &&
            (title.equals(l.raw)||title.startsWith(l.raw)||terms.raw.contains(l.raw)||l.valid&&terms.tr.contains(l.tr))) return true;
        return false;
    }
    static boolean matches(Query q,Text terms) {
        if(q.shortcut!=0)return q.shortcut>0;
        if(keyboard(q,terms,terms.raw))return true;
        if(q.raw.length()<=2){
            for(Word w:terms.words){
                if(w.raw.equals(q.raw))return true;
                for(Layout l:q.layouts)if(l.different&&w.raw.equals(l.raw))return true;
                if(q.raw.length()==2&&!q.tr.isEmpty()&&w.tr.startsWith(q.tr))return true;
            }
            return false;
        }
        if(terms.raw.contains(q.raw)||q.valid&&terms.tr.contains(q.tr))return true;
        for(Word qw:q.words) {
            boolean found=false;
            for(Word w:terms.words){
                if(w.raw.contains(qw.raw) ||
                  Math.min(w.raw.length(),qw.raw.length())>=4&&(w.raw.startsWith(qw.raw)||qw.raw.startsWith(w.raw)) ||
                  !qw.tr.isEmpty()&&w.tr.contains(qw.tr) ||
                  Math.min(w.tr.length(),qw.tr.length())>=4&&(w.tr.startsWith(qw.tr)||qw.tr.startsWith(w.tr)) ||
                  qw.raw.length()>=4&&w.raw.length()>=4&&Oracle.edit(qw.raw,w.raw) ||
                  qw.tr.length()>=4&&w.tr.length()>=4&&Oracle.edit(qw.tr,w.tr)) {found=true;break;}
            }
            if(!found)return false;
        }
        return q.words.length!=0;
    }
    static int score(Query q,Row r) {
        if(r.key.equals(q.raw))return 100;
        String title=r.scoreTitle;
        if(title.equals(q.raw))return 95;
        if(r.key.startsWith(q.raw))return 90;
        if(title.startsWith(q.raw))return 85;
        if(title.contains(q.raw))return 80;
        if(keyboard(q,r.terms,title))return 78;
        if(!q.tr.isEmpty()&&r.scoreTitleTr.startsWith(q.tr))return 75;
        if(!q.tr.isEmpty()&&r.scoreTitleTr.contains(q.tr))return 70;
        int total=0,count=0;
        for(Word qw:q.words) {
            int best=0;
            for(Word w:r.terms.words) {
                if(w.raw.isEmpty())continue;
                if(w.raw.equals(qw.raw))best=Math.max(best,90);
                else if(w.raw.startsWith(qw.raw)||qw.raw.startsWith(w.raw))best=Math.max(best,80);
                else if(w.raw.contains(qw.raw))best=Math.max(best,70);
                if(!qw.tr.isEmpty()&&w.tr.equals(qw.tr))best=Math.max(best,68);
                else if(!qw.tr.isEmpty()&&w.tr.contains(qw.tr))best=Math.max(best,62);
                if(qw.raw.length()>=4&&w.raw.length()>=4&&Oracle.edit(qw.raw,w.raw))best=Math.max(best,55);
                if(qw.tr.length()>=4&&w.tr.length()>=4&&Oracle.edit(qw.tr,w.tr))best=Math.max(best,52);
            }
            if(best>0){total+=best;count++;}
        }
        return count==0?0:total/count;
    }
    static int[] scores(Query q,Row[] rows) {
        int[] ss=new int[rows.length];
        for(int i=0;i<rows.length;i++) {
            var r=rows[i];
            ss[i]=r.key.equals(q.raw)||matches(q,r.keywords)||matches(q,r.rawTitle)?(q.raw.isEmpty()?0:score(q,r)):-1;
        }
        return ss;
    }
    static int[] order(int[] scores) {
        var result=new ArrayList<Integer>();
        for(int i=0;i<scores.length;i++)if(scores[i]>=0)result.add(i);
        result.sort((a,b)->Integer.compare(scores[b],scores[a]));
        return result.stream().mapToInt(Integer::intValue).toArray();
    }
    static class Wire {
        int[] a=new int[256]; int n;
        void i(int x){if(n==a.length)a=Arrays.copyOf(a,n*2);a[n++]=x;}
        void s(String s){i(s.length());for(int j=0;j<s.length();j++)i(s.charAt(j));}
        void word(Word w){s(w.raw);s(w.tr);}
        void words(Word[] ws){i(ws.length);for(Word w:ws)word(w);}
        void text(Text t){s(t.raw);s(t.tr);words(t.words);}
        int[] finish(){return Arrays.copyOf(a,n);}
    }
    static int[] encode(Query q) {
        var w=new Wire();
        w.s(q.raw);w.s(q.tr);w.i(q.valid?1:0);w.i(q.shortcut);
        for(Layout l:q.layouts){w.s(l.raw);w.s(l.tr);w.i(l.different?1:0);w.i(l.valid?1:0);w.i(l.tr.trim().isEmpty()?0:1);}
        w.words(q.words);
        return w.finish();
    }
    static int[] encode(Row[] rows) {
        var w=new Wire();w.i(rows.length);
        for(Row r:rows){w.s(r.key);w.text(r.keywords);w.text(r.rawTitle);w.s(r.scoreTitle);w.s(r.scoreTitleTr);w.text(r.terms);}
        return w.finish();
    }
    static native int[] nativeScores(int[] corpus,int[] query,int rows);
}
