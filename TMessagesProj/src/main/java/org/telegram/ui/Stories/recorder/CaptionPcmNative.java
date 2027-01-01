package org.telegram.ui.Stories.recorder;

import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.Arrays;

/** Optional per-decoder PCM box filter. Codec, stream, position and pending
 * ownership remain in StoryCaptions.AudioDecoder; this helper operates on one
 * complete, currently borrowed direct codec buffer synchronously. */
final class CaptionPcmNative {
    private static final int MIN_FRAMES=512;
    private static final int MAX_INPUT=262144, MAX_OUTPUT=65536;
    private static final int UNKNOWN=0, AVAILABLE=1, UNAVAILABLE=2;
    private int capability;
    private final double[] returnedPos=new double[1];
    private float[] resultPending;

    private static native boolean nativeAvailable();
    private static native int nativeConvert(ShortBuffer input,int inputLen,boolean swap,int rate,int ch,double pos,
            float[] out,int off,int room,float[] pending,int pendingOff,double[] resultPos,int budget);

    private boolean available() {
        if(capability==UNKNOWN) {
            try { capability=nativeAvailable()?AVAILABLE:UNAVAILABLE; }
            catch(UnsatisfiedLinkError unavailable) { capability=UNAVAILABLE; }
        }
        return capability==AVAILABLE;
    }

    int tryConvert(ShortBuffer samples,int rate,int ch,double pos,float[] out,int off,int room,float[] pending,int pendingLen) {
        resultPending=null;
        if(samples==null||!samples.isDirect()||samples.position()!=0||samples.remaining()>MAX_INPUT
                ||rate<8000||rate>384000||ch<1||ch>8||!Double.isFinite(pos)||pos<0||pos>128||out==null||pending==null
                ||off<0||room<0||off>out.length-room||pendingLen<0||pendingLen>pending.length||out==pending)return -1;
        int frames=samples.remaining()/ch;
        if(frames<MIN_FRAMES)return -1;
        double estimate=Math.ceil(Math.max(0,frames-pos)/(rate/16000.0));
        // Two samples of conservative room cover repeated f64 addition error
        // at these bounded frame counts and sample rates. Actual written count
        // comes from the original iterative phase arithmetic in Rust.
        if(estimate>MAX_OUTPUT-2)return -1;
        int budget=(int)estimate+2;
        int overflow=Math.max(0,budget-room);
        if(pendingLen>MAX_OUTPUT-overflow||!available())return -1;
        int needed=pendingLen+overflow;
        float[] target=pending;
        if(needed>target.length) {
            // Do not allocate solely because of the two-sample safety slack.
            if(estimate-2<=room+(double)pending.length-pendingLen)return -1;
            int capacity=Math.max(2048,target.length*2);
            while(capacity<needed)capacity*=2;
            try { target=Arrays.copyOf(target,capacity); }
            catch(OutOfMemoryError unavailable) { return -1; } // Optional allocation: original Java owns fallback.
        }
        int written;
        try {
            written=nativeConvert(samples,samples.remaining(),samples.order()!=ByteOrder.nativeOrder(),rate,ch,pos,
                out,off,room,target,pendingLen,returnedPos,budget);
        } catch(UnsatisfiedLinkError unavailable) {
            capability=UNAVAILABLE;
            return -1;
        }
        if(written<0||written>budget)return -1;
        resultPending=target;
        return written;
    }

    float[] takePending() {
        float[] result=resultPending;
        resultPending=null;
        return result;
    }

    double position() { return returnedPos[0]; }
}
