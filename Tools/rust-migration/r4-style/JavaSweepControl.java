package org.telegram.messenger;
import java.util.*;

/** Java algorithm control with same packed boundary/identity contract. */
final class JavaSweepControl {
    static int[] project(int[] rows){
        int n=rows.length/4;
        int[] out=new int[4002];out[0]=0x53545931;
        if(n==0)return Arrays.copyOf(out,2);
        long[] ends=new long[n];
        for(int i=0;i<n;i++)ends[i]=((long)rows[4*i+1]<<32)|i;
        Arrays.sort(ends);
        PriorityQueue<Integer> urls=new PriorityQueue<>((a,b)->{
            int c=Integer.compare(rows[4*b],rows[4*a]);return c!=0?c:Integer.compare(a,b);
        });
        int[] counts=new int[32];
        int mask=0,active=0,si=0,ei=0,prev=rows[0],count=0;
        while(si<n||ei<n){
            int pos=Math.min(si<n?rows[4*si]:Integer.MAX_VALUE,ei<n?(int)(ends[ei]>>>32):Integer.MAX_VALUE);
            if(pos>prev&&active!=0){
                while(!urls.isEmpty()&&rows[4*urls.peek()+1]<=prev)urls.poll();
                int owner=urls.isEmpty()?-1:rows[4*urls.peek()+3];
                int p=2+4*(count-1);
                if(count>0&&out[p+1]==prev&&out[p+2]==mask&&out[p+3]==owner){out[p+1]=pos;}
                else{
                    if(count==1000)return Arrays.copyOf(out,2);
                    p=2+4*count++;
                    out[p]=prev;out[p+1]=pos;out[p+2]=mask;out[p+3]=owner;
                }
            }
            while(ei<n&&(int)(ends[ei]>>>32)==pos){
                int i=(int)ends[ei++],f=rows[4*i+2];
                active--;
                while(f!=0){int b=Integer.numberOfTrailingZeros(f);f&=f-1;if(--counts[b]==0)mask&=~(1<<b);}
            }
            while(si<n&&rows[4*si]==pos){
                int f=rows[4*si+2];active++;
                while(f!=0){int b=Integer.numberOfTrailingZeros(f);f&=f-1;counts[b]++;mask|=1<<b;}
                if(rows[4*si+3]>=0)urls.add(si);
                si++;
            }
            prev=pos;
        }
        out[1]=count;return Arrays.copyOf(out,2+4*count);
    }
}
