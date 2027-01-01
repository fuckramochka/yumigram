package org.telegram.messenger;

/** Primitive stable merge sort control: same snapshot and revalidation costs
 * as JNI, without boxing an Integer for every dialog or using native code. */
final class JavaDialogSortControl {
    static int[] project(long[] keys,boolean filter){
        int n=keys.length/2;
        int[] order=new int[n], scratch=new int[n];
        for(int i=0;i<n;i++)order[i]=i;
        for(int width=1;width<n;width*=2){
            for(int start=0;start<n;start+=2*width){
                int mid=Math.min(start+width,n),end=Math.min(start+2*width,n);
                if(mid==end || DialogSortRustBridge.compare(keys,order[mid-1],order[mid],filter)<=0){
                    System.arraycopy(order,start,scratch,start,end-start);
                    continue;
                }
                int a=start,b=mid,p=start;
                while(a<mid&&b<end){
                    if(DialogSortRustBridge.compare(keys,order[a],order[b],filter)<=0)scratch[p++]=order[a++];
                    else scratch[p++]=order[b++];
                }
                if(a<mid)System.arraycopy(order,a,scratch,p,mid-a);
                else if(b<end)System.arraycopy(order,b,scratch,p,end-b);
            }
            int[] temp=order;order=scratch;scratch=temp;
        }
        return order;
    }
}
