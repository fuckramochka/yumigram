    private static native int[] parseNative(String s,int only);
    private static volatile long sink;
    // An equally safe conservative plain-text fast path in Java acts as the control. No JNI
    // supported on application views; benchmark uses ordinary Strings.
    static ArrayList<EmojiSpanRange> javaFast(String s,int[] only) {
        boolean ordinary=false;
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(c==0xa9 || c==0xae || c>=0x203c && c<=0x3299 || c>=0xd83c && c<=0xd83e || c>=0xfe00 && c<=0xfe0f) return parseEmojis(s,only);
            if(c!=' ' && c!='\n' && c!='\t') ordinary=true;
        }
        if(ordinary) only[0]=0;
        return new ArrayList<>();
    }
    static ArrayList<EmojiSpanRange> nativePath(String s,int[] only) {
        int[] packed=parseNative(s,only[0]);
        if(packed==null) throw new AssertionError("null native response");
        only[0]=packed[0];
        ArrayList<EmojiSpanRange> list=new ArrayList<>(packed[1]);
        int p=2;
        for(int i=0;i<packed[1];i++){
            int start=packed[p++],end=packed[p++],len=packed[p++];
            char[] code=new char[len];
            for(int j=0;j<len;j++)code[j]=(char)packed[p++];
            list.add(new EmojiSpanRange(start,end,new String(code)));
        }
        if(p!=packed.length)throw new AssertionError("bad wire");
        return list;
    }
    static ArrayList<EmojiSpanRange> run(int mode,String s,int[] only){
        return switch(mode){case 0 -> parseEmojis(s,only);case 1 -> javaFast(s,only);case 2 -> nativePath(s,only);default->throw new Error();};
    }
    static long work(int mode,String[] corpus,int count) {
        long value=0;
        for(int iteration=0;iteration<count;iteration++){
            String s=corpus[iteration%corpus.length];
            int[] only={0};
            ArrayList<EmojiSpanRange> r=run(mode,s,only);
            value+=only[0]+r.size();
            for(EmojiSpanRange t:r) value+=t.start+t.end+t.code.length();
        }
        sink=value;
        return value;
    }
    static void bench(String label,String[] corpus,int count,int rounds) {
        for(String s:corpus){
            int[] a={5},b={5},c={5};
            String expected=format(run(0,s,a),a);
            if(!expected.equals(format(run(1,s,b),b))) throw new AssertionError("plain control mismatch");
            if(!expected.equals(format(run(2,s,c),c))) throw new AssertionError("JNI decode mismatch");
        }
        for(int j=0;j<4;j++)for(int m=0;m<3;m++)work(m,corpus,count);
        double[][] observations=new double[3][rounds];
        for(int j=0;j<rounds;j++){
            for(int step=0;step<3;step++){
                int mode=(step+j)%3;
                long start=System.nanoTime();
                work(mode,corpus,count);
                observations[mode][j]=(System.nanoTime()-start)/(double)count;
            }
        }
        String[] labels={"exact-java","java-plain-fast","rust-jni"};
        for(int m=0;m<3;m++){
            Arrays.sort(observations[m]);
            System.out.printf(Locale.ROOT,"%s %-15s median %.1f ns p95 %.1f ns (%d x %d calls)%n",label,labels[m],
                observations[m][rounds/2],observations[m][(int)Math.ceil(rounds*.95)-1],count,rounds);
        }
    }
    public static void main(String[] args) throws Exception {
        System.load(args[0]);
        if(args.length>1 && args[1].equals("--parity")){
            int checked=0;
            try(BufferedReader in=new BufferedReader(new InputStreamReader(System.in))){
                for(String row=in.readLine();row!=null;row=in.readLine()){
                    int sp=row.indexOf(' ');
                    String prefix=row.substring(0,sp);
                    if(prefix.equals("-")) continue; // benchmark bridge only accepts a counter
                    int v=Integer.parseInt(prefix);
                    int[] a={v},b={v},c={v};
                    String s=new String(hex(row.substring(sp+1)));
                    String expected=format(run(0,s,a),a);
                    if(!expected.equals(format(run(1,s,b),b)))throw new AssertionError("plain mismatch "+row);
                    if(!expected.equals(format(run(2,s,c),c)))throw new AssertionError("JNI mismatch "+row);
                    checked++;
                }
            }
            System.out.println("Exact Java/native JNI decode and Java plain-text control: "+checked+" cases");
            return;
        }
        bench("ascii-short",new String[]{"hello world", "a synthetic regular message", "00 # *", " \n\t"},65536,17);
        bench("mixed-short",new String[]{"Привіт! 🇺🇦","hello world","A 👩‍❤️‍💋‍👩 B","hello ☕", "00 # *", "مرحباً", "こんにちは"},32768,17);
        bench("emoji-heavy",new String[]{"👨‍👩‍👦🏽🇺🇦☕🫶👋🏼".repeat(8),"🧑‍🚒👽⭐️".repeat(16),"#️⃣ *️⃣ 0️⃣".repeat(10)},4096,17);
        bench("long-mixed",new String[]{"regular ASCII words ".repeat(200)+"😀","мова і текст ".repeat(200)+"⭐️","🧑🏽‍🚒 ".repeat(128)},2048,17);
        System.out.println("Host only; JNI included, physical rendering/device power excluded; checksum="+sink);
    }
