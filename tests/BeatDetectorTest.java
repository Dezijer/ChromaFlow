package io.github.dezijer.chromaflow;
public final class BeatDetectorTest {
    public static void main(String[] args){
        BeatDetector d=new BeatDetector();BeatDetector.Pcm p=new BeatDetector.Pcm(48000);
        short[] samples=new short[480];
        for(int i=0;i<100;i++)p.feed(samples,samples.length,i*10L,d);
        if(d.pulse(990)!=0)throw new AssertionError("Silence triggered a beat");
        for(int i=0;i<samples.length;i++)samples[i]=(short)(18000*Math.sin(2*Math.PI*80*i/48000));
        p.feed(samples,samples.length,1000,d);
        if(d.pulse(1000)<0.4)throw new AssertionError("No first-block response");
        if(d.pulse(1000)!=d.pulse(1020))throw new AssertionError("Attack must be immediate");
        if(d.pulse(1200)>=d.pulse(1000))throw new AssertionError("Release must decay");
        if(d.pulse(1500)!=0)throw new AssertionError("Stale pulse");
        BeatDetector quiet=new BeatDetector();for(int i=0;i<100;i++)quiet.accept(0.001,i*10L);
        if(quiet.pulse(990)!=0)throw new AssertionError("Noise floor triggered");
        System.out.println("PASS: silence, first 10 ms bass block, immediate attack, release, stale pulse and noise floor");
    }
}