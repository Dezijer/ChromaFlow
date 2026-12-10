package io.github.dezijer.chromaflow;
import android.media.audiofx.Visualizer;
import android.os.SystemClock;
import android.util.Log;
final class OutputBeats implements AutoCloseable {
    private final BeatDetector detector=new BeatDetector();
    private volatile boolean running=true;
    private final Thread worker;
    volatile String status="Opening system output…";
    OutputBeats(){worker=new Thread(this::loop,"ChromaFlow-output");worker.start();}
    float pulse(long now){return detector.pulse(now);}
    private void loop(){
        Visualizer v=null;
        try {
            v=new Visualizer(0);
            int[] range=Visualizer.getCaptureSizeRange();
            int size=Math.min(range[1],Math.max(range[0],1024));
            if(v.setCaptureSize(size)!=Visualizer.SUCCESS)throw new IllegalStateException("Capture size rejected");
            v.setScalingMode(Visualizer.SCALING_MODE_AS_PLAYED);
            if(v.setEnabled(true)!=Visualizer.SUCCESS)throw new IllegalStateException("Output mix not available");
            byte[] fft=new byte[size];status="System output active";int errors=0;
            while(running){
                long start=SystemClock.uptimeMillis();
                if(v.getFft(fft)==Visualizer.SUCCESS){
                    errors=0;double hz=v.getSamplingRate()/1000.0/size;double power=0;int bins=0;
                    if(hz>0)for(int k=1;k<size/2;k++){double f=k*hz;if(f>180)break;if(f<30)continue;double re=fft[k*2],im=fft[k*2+1];power+=re*re+im*im;bins++;}
                    detector.accept(bins==0?0:Math.sqrt(power/bins)/128.0,start);
                }else if(++errors>=25)throw new IllegalStateException("Output read failed");
                SystemClock.sleep(Math.max(1,10-(SystemClock.uptimeMillis()-start)));
            }
        }catch(Exception e){status="System output unavailable; try PCM capture";Log.w("ChromaFlow",status,e);}
        finally{if(v!=null){try{v.release();}catch(Exception ignored){}}}
    }
    public void close(){running=false;worker.interrupt();}
}