package io.github.dezijer.chromaflow;
final class BeatDetector {
    private double baseline, previous, peak;
    private long lastBeat = -1000, lastTime = -1;
    private volatile long hitAt = -1000;
    private volatile float hitStrength;
    void accept(double value, long ms) {
        value = Math.max(0, value);
        double dt = lastTime < 0 ? 10 : Math.max(1, Math.min(200, ms - lastTime));
        lastTime = ms;
        double oldBase = baseline;
        peak = Math.max(value, peak * Math.exp(-dt / 1800));
        if (value > 0.004 && value > Math.max(oldBase * 1.55, 0.004)
                && value - previous > Math.max(peak * 0.06, 0.002)
                && ms - lastBeat >= 90) {
            hitStrength = (float)Math.min(1, 0.45 + (value-oldBase) / Math.max(peak, 0.004));
            hitAt = ms; lastBeat = ms;
        }
        baseline += (value-baseline) * (1-Math.exp(-dt / 240));
        previous = value;
    }
    float pulse(long ms) {
        long age = ms - hitAt;
        if (age < 0 || age > 480) return 0;
        return hitStrength * (float)Math.exp(-Math.max(0,age-28)/115.0);
    }
    static final class Pcm {
        private final double highAlpha, lowAlpha;
        private final int block;
        private double high,low,sum;
        private int count;
        Pcm(int rate) {
            highAlpha=1-Math.exp(-2*Math.PI*155/rate);
            lowAlpha=1-Math.exp(-2*Math.PI*30/rate);
            block=Math.max(1,rate/100);
        }
        void feed(short[] samples,int n,long ms,BeatDetector detector) {
            for(int i=0;i<n;i++) {
                double x=samples[i]/32768.0;
                high+=highAlpha*(x-high); low+=lowAlpha*(x-low);
                double band=high-low; sum+=band*band;
                if(++count==block){detector.accept(Math.sqrt(sum/count),ms);sum=0;count=0;}
            }
        }
    }
}