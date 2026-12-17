package io.github.dezijer.chromaflow;
import android.app.Notification;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.MediaMetadata;
import android.media.session.*;
import android.os.*;
import android.service.notification.*;
import android.util.*;
import java.io.*;
import java.util.List;
public final class MediaListener extends NotificationListenerService {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private boolean connected;
    private String lastKey="";
    private int lastHash;
    private final Runnable tick=new Runnable(){public void run(){if(!connected)return;refresh();handler.postDelayed(this,1800);}};
    @Override public void onListenerConnected(){connected=true;handler.removeCallbacks(tick);handler.post(tick);}
    @Override public void onListenerDisconnected(){connected=false;handler.removeCallbacks(tick);}
    @Override public void onDestroy(){connected=false;handler.removeCallbacks(tick);super.onDestroy();}
    @Override public void onNotificationPosted(StatusBarNotification n){if(connected){handler.removeCallbacks(tick);handler.post(tick);}}
    @Override public void onNotificationRemoved(StatusBarNotification n){if(connected){handler.removeCallbacks(tick);handler.post(tick);}}
    static File artwork(Context c){return new File(c.getFilesDir(),"artwork.png");}
    private void refresh(){
        try{
            List<MediaController> sessions=getSystemService(MediaSessionManager.class).getActiveSessions(new ComponentName(this,MediaListener.class));
            MediaController chosen=null;
            for(MediaController c:sessions){PlaybackState p=c.getPlaybackState();if(c.getMetadata()==null)continue;if(p!=null&&(p.getState()==PlaybackState.STATE_PLAYING||p.getState()==PlaybackState.STATE_BUFFERING)){chosen=c;break;}if(chosen==null&&p!=null&&p.getState()==PlaybackState.STATE_PAUSED)chosen=c;}
            if(chosen==null)return;MediaMetadata m=chosen.getMetadata();if(m==null)return;
            String title=m.getString(MediaMetadata.METADATA_KEY_TITLE),artist=m.getString(MediaMetadata.METADATA_KEY_ARTIST);
            String key=chosen.getPackageName()+"|"+title+"|"+artist+"|"+m.getString(MediaMetadata.METADATA_KEY_MEDIA_ID);
            Bitmap b=m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if(b==null)b=m.getBitmap(MediaMetadata.METADATA_KEY_ART);
            if(b==null)b=m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
            if(b==null)for(StatusBarNotification n:getActiveNotifications()){
                if(!n.getPackageName().equals(chosen.getPackageName()))continue;
                Notification notification=n.getNotification();
                if(notification.extras==null||!notification.extras.containsKey(Notification.EXTRA_MEDIA_SESSION))continue;
                Icon icon=notification.getLargeIcon();if(icon!=null){Drawable d=icon.loadDrawable(this);if(d!=null){b=Bitmap.createBitmap(128,128,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);d.setBounds(0,0,128,128);d.draw(c);break;}}
            }
            if(b==null){
                File file=artwork(this);
                if(key.equals(lastKey)&&!file.exists())return;
                new AtomicFile(file).delete();
                lastKey=key;lastHash=0;
                publishTrack(title,artist);
                return;
            }
            Bitmap small=Bitmap.createBitmap(32,32,Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(small);canvas.drawColor(Color.BLACK);
            int side=Math.min(b.getWidth(),b.getHeight()),x=(b.getWidth()-side)/2,y=(b.getHeight()-side)/2;
            canvas.drawBitmap(b,new Rect(x,y,x+side,y+side),new Rect(0,0,32,32),new Paint(Paint.FILTER_BITMAP_FLAG));
            int hash=1;for(int i=0;i<32;i+=3)for(int j=0;j<32;j+=3)hash=31*hash+small.getPixel(i,j);
            if(key.equals(lastKey)&&hash==lastHash&&artwork(this).exists())return;
            AtomicFile f=new AtomicFile(artwork(this));FileOutputStream out=f.startWrite();
            try{if(!small.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("PNG encode failed");f.finishWrite(out);}catch(Exception e){f.failWrite(out);throw e;}
            lastKey=key;lastHash=hash;
            publishTrack(title,artist);
        }catch(Exception e){Log.w("ChromaFlow","Media artwork unavailable",e);}
    }
    private void publishTrack(String title,String artist){
        getSharedPreferences("flow",MODE_PRIVATE).edit().putString("track",(artist==null?"":artist+" — ")+(title==null?"Unknown track":title)).putLong("artVersion",System.currentTimeMillis()).apply();
    }
    static Bitmap load(Context c){try(FileInputStream in=new AtomicFile(artwork(c)).openRead()){return BitmapFactory.decodeStream(in);}catch(Exception ignored){return null;}}
}