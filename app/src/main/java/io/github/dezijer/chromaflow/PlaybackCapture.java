package io.github.dezijer.chromaflow;
import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import android.util.Log;
@android.annotation.TargetApi(29)
public final class PlaybackCapture extends Service {
    static final String STOP="io.github.dezijer.chromaflow.STOP_CAPTURE";
    static volatile String status="PCM capture inactive";
    static volatile BeatDetector detector;
    private MediaProjection projection;
    private volatile AudioRecord recorder;
    private volatile boolean running;
    private Thread reader;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final MediaProjection.Callback callback=new MediaProjection.Callback(){@Override public void onStop(){stopSelf();}};
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent==null||STOP.equals(intent.getAction())||Build.VERSION.SDK_INT<29){stopSelf();return START_NOT_STICKY;}
        if(running)return START_NOT_STICKY;
        try{
            NotificationManager nm=getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel("playback","System audio capture",NotificationManager.IMPORTANCE_LOW));
            PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,PlaybackCapture.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            Notification n=new Notification.Builder(this,"playback").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("ChromaFlow · internal audio").setContentText("Analyzing music locally; no audio saved").setOngoing(true).addAction(new Notification.Action.Builder(null,"Stop",stop).build()).build();
            startForeground(14,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            Intent data=intent.getParcelableExtra("projection");
            projection=getSystemService(MediaProjectionManager.class).getMediaProjection(Activity.RESULT_OK,data);
            if(projection==null)throw new IllegalStateException("Projection declined");
            projection.registerCallback(callback,main);
            AudioPlaybackCaptureConfiguration cfg=new AudioPlaybackCaptureConfiguration.Builder(projection).addMatchingUsage(AudioAttributes.USAGE_MEDIA).addMatchingUsage(AudioAttributes.USAGE_GAME).build();
            int rate=48000;
            int min=AudioRecord.getMinBufferSize(rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
            if(min<=0)throw new IllegalStateException("Unsupported PCM format");
            recorder=new AudioRecord.Builder().setAudioPlaybackCaptureConfig(cfg).setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build()).setBufferSizeInBytes(Math.max(min,1920)).build();
            if(recorder.getState()!=AudioRecord.STATE_INITIALIZED)throw new IllegalStateException("AudioRecord initialization failed");
            recorder.startRecording();
            if(recorder.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException("Playback capture failed");
            running=true; BeatDetector d=new BeatDetector();detector=d;status="PCM playback capture active";
            final AudioRecord r=recorder;
            reader=new Thread(()->read(r,d,rate),"ChromaFlow-pcm");reader.start();
        }catch(Exception e){status="PCM capture failed: "+e.getClass().getSimpleName();Log.w("ChromaFlow",status,e);stopSelf();}
        return START_NOT_STICKY;
    }
    private void read(AudioRecord r,BeatDetector d,int rate){
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
        short[] buf=new short[rate/100];BeatDetector.Pcm pcm=new BeatDetector.Pcm(rate);
        try{while(running){int n=r.read(buf,0,buf.length,AudioRecord.READ_BLOCKING);if(n<0)throw new IllegalStateException("PCM read error "+n);if(n>0)pcm.feed(buf,n,SystemClock.uptimeMillis(),d);}}
        catch(Exception e){if(running){Log.w("ChromaFlow","PCM read failed",e);main.post(this::stopSelf);}}
    }
    @Override public void onDestroy(){
        running=false;detector=null;
        AudioRecord r=recorder;recorder=null;
        if(r!=null){try{r.stop();}catch(Exception ignored){}try{if(reader!=null)reader.join(250);}catch(InterruptedException ignored){}r.release();}
        if(projection!=null){projection.unregisterCallback(callback);projection.stop();projection=null;}
        if(!status.startsWith("PCM capture failed"))status="PCM capture inactive";
        super.onDestroy();
    }
}