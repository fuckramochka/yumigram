final class IndexFast {
    static int first(final String origin, final String searchStr) {
        if (searchStr.isEmpty() || origin.isEmpty()) return origin.indexOf(searchStr);
        int m=searchStr.length(), n=origin.length(), last=n-m;
        if(last<0)return -1;
        char first=Character.toLowerCase(searchStr.charAt(0));
        for(int i=0;i<=last;i++){
            if(Character.toLowerCase(origin.charAt(i))!=first)continue;
            int j=1;
            while(j<m && Character.toLowerCase(origin.charAt(i+j))==Character.toLowerCase(searchStr.charAt(j)))j++;
            if(j==m)return i;
        }
        return -1;
    }
    static char lower(char c){
        if(c<128)return c>='A'&&c<='Z'?(char)(c+32):c;
        return Character.toLowerCase(c);
    }
    static int asciiFirst(final String origin, final String searchStr) {
        if (searchStr.isEmpty() || origin.isEmpty()) return origin.indexOf(searchStr);
        int m=searchStr.length(), n=origin.length(), last=n-m;
        if(last<0)return -1;
        char first=lower(searchStr.charAt(0));
        for(int i=0;i<=last;i++){
            if(lower(origin.charAt(i))!=first)continue;
            int j=1;
            while(j<m && lower(origin.charAt(i+j))==lower(searchStr.charAt(j)))j++;
            if(j==m)return i;
        }
        return -1;
    }
    static int bounded(final String origin, final String searchStr) {
        if (searchStr.isEmpty() || origin.isEmpty()) return origin.indexOf(searchStr);
        int m=searchStr.length(), n=origin.length(), last=n-m;
        if(last<0)return -1;
        // For short labels/needles the direct filter does not allocate.
        if(m<16||n<128)return first(origin,searchStr);
        char[] folded=new char[m];int[] skip=new int[m];
        for(int i=0;i<m;i++)folded[i]=Character.toLowerCase(searchStr.charAt(i));
        for(int i=1,j=0;i<m;i++){
            char c=folded[i];
            while(j>0&&c!=folded[j])j=skip[j-1];
            if(c==folded[j])j++;
            skip[i]=j;
        }
        for(int i=0,j=0;i<n;i++){
            char c=Character.toLowerCase(origin.charAt(i));
            while(j>0&&c!=folded[j])j=skip[j-1];
            if(c==folded[j])j++;
            if(j==m)return i-m+1;
        }
        return -1;
    }
    // Switch only after observed repeated-prefix work; ordinary short/early
    // matches stay on nonallocating exact ASCII/Character fast path.
    static int adaptive(final String origin, final String searchStr) {
        if (searchStr.isEmpty() || origin.isEmpty()) return origin.indexOf(searchStr);
        int m=searchStr.length(), n=origin.length(), last=n-m;
        if(last<0)return -1;
        char first=lower(searchStr.charAt(0));
        boolean mayBound=m>=16&&m<=8192&&n>=128;
        long repeated=0;
        for(int i=0;i<=last;i++){
            if(lower(origin.charAt(i))!=first)continue;
            int j=1;
            while(j<m&&lower(origin.charAt(i+j))==lower(searchStr.charAt(j)))j++;
            if(j==m)return i;
            if(mayBound&&(repeated+=j)>n)return kmpFrom(origin,searchStr,i+1);
        }
        return -1;
    }
    private static int kmpFrom(String origin,String search,int start){
        int m=search.length(),n=origin.length();
        char[] folded=new char[m];int[] skip=new int[m];
        for(int i=0;i<m;i++)folded[i]=lower(search.charAt(i));
        for(int i=1,j=0;i<m;i++){
            char c=folded[i];while(j>0&&c!=folded[j])j=skip[j-1];
            if(c==folded[j])j++;skip[i]=j;
        }
        for(int i=start,j=0;i<n;i++){
            char c=lower(origin.charAt(i));while(j>0&&c!=folded[j])j=skip[j-1];
            if(c==folded[j])j++;if(j==m)return i-m+1;
        }
        return -1;
    }
    static char[] fold(String s){char[] x=s.toCharArray();for(int i=0;i<x.length;i++)x[i]=Character.toLowerCase(x[i]);return x;}
    static int nativeFull(String origin,String search){
        if(search.isEmpty()||origin.isEmpty())return origin.indexOf(search);
        return IndexNative.indexOf(fold(origin),fold(search));
    }
}
