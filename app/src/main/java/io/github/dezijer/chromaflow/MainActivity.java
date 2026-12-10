package io.github.dezijer.chromaflow;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.os.*;
import android.media.projection.MediaProjectionManager;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
public final class MainActivity extends Activity {
    private SharedPreferences prefs;private TextView status,track,audioStatus;private Switch beats;private ImageView art;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Runnable audioTick=new Runnable(){public void run(){if(audioStatus!=null){String mode=prefs.getString("audioMode","mix");audioStatus.setText(!prefs.getBoolean("beats",false)?"Beat response disabled":"pcm".equals(mode)?PlaybackCapture.status:"Output mix selected · active when wallpaper is visible");}ui.postDelayed(this,400);}};
    private final SharedPreferences.OnSharedPreferenceChangeListener changed=(p,k)->{if("artVersion".equals(k)||"track".equals(k))refresh();};
    private static final int TEXT=0xffeeefef,MUTED=0xffa9b0b5,ACCENT=0xffb9e4d3;
    private int dp(float x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
    @Override public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("flow",MODE_PRIVATE);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(0xff111214);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(24),dp(24),dp(24),dp(24));scroll.addView(root);setContentView(scroll);
        scroll.setOnApplyWindowInsetsListener((v,insets)->{root.setPadding(dp(24),dp(24)+insets.getSystemWindowInsetTop(),dp(24),dp(24)+insets.getSystemWindowInsetBottom());return insets;});
        TextView title=label("ChromaFlow",32,TEXT);title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);root.addView(title);root.addView(label("Music in motion.",15,MUTED));gap(root,24);
        art=new ImageView(this);art.setScaleType(ImageView.ScaleType.FIT_XY);root.addView(art,new LinearLayout.LayoutParams(-1,dp(146)));
        gap(root,10);track=label("",15,TEXT);root.addView(track);status=label("",13,MUTED);root.addView(status);gap(root,18);
        Button permission=button("Allow music access");permission.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));root.addView(permission);
        Button apply=button("Preview & set wallpaper");apply.setOnClickListener(v->{Intent i=new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);i.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,new ComponentName(this,FlowWallpaper.class));try{startActivity(i);}catch(Exception e){Toast.makeText(this,"Open your device's live wallpaper picker.",Toast.LENGTH_LONG).show();}});root.addView(apply);gap(root,24);
        root.addView(label("Motion",20,TEXT));slider(root,"Speed","speed",45,100);slider(root,"Darkness","dim",22,65);
        Switch smooth=new Switch(this);smooth.setText("Display-synced animation · low latency");smooth.setTextColor(TEXT);smooth.setChecked(prefs.getBoolean("smooth",true));smooth.setOnCheckedChangeListener((v,c)->prefs.edit().putBoolean("smooth",c).apply());root.addView(smooth);gap(root,20);
        root.addView(label("Audio response",20,TEXT));beats=new Switch(this);beats.setText("React to internal audio");beats.setTextColor(TEXT);beats.setChecked(prefs.getBoolean("beats",false));beats.setOnCheckedChangeListener((v,c)->{if(c&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},10);}else{prefs.edit().putBoolean("beats",c).apply();if(!c)stopService(new Intent(this,PlaybackCapture.class));}});root.addView(beats);
        slider(root,"Beat intensity","sensitivity",100,200);
        Button mix=button("System output · no capture session");mix.setOnClickListener(v->{stopService(new Intent(this,PlaybackCapture.class));prefs.edit().putString("audioMode","mix").apply();beats.setChecked(true);});root.addView(mix);
        Button pcm=button("Start direct PCM capture (Android 10+)");pcm.setEnabled(Build.VERSION.SDK_INT>=29);pcm.setOnClickListener(v->{if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},11);}else startPcmConsent();});root.addView(pcm);
        Button stop=button("Stop PCM capture");stop.setOnClickListener(v->{stopService(new Intent(this,PlaybackCapture.class));prefs.edit().putString("audioMode","mix").apply();});root.addView(stop);audioStatus=label("",13,MUTED);root.addView(audioStatus);
        root.addView(label("Both modes use internal playback only. PCM requires Android capture consent and a foreground service; players may disallow capture. No microphone, saved audio or network access.",13,MUTED));gap(root,20);
        root.addView(label("Artwork is read locally from active music sessions. Notification access identifies media playback; artwork stays on the device.",13,MUTED));refresh();
    }
    private TextView label(String text,int size,int color){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);return t;}
    private Button button(String text){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextColor(ACCENT);return b;}
    private void gap(LinearLayout l,int height){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(height)));}
    private void slider(LinearLayout l,String name,String key,int def,int max){TextView t=label(name+"  "+prefs.getInt(key,def)+"%",14,MUTED);l.addView(t);SeekBar s=new SeekBar(this);s.setMax(max);s.setProgress(prefs.getInt(key,def));l.addView(s);s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int value,boolean user){t.setText(name+"  "+value+"%");if(user)prefs.edit().putInt(key,value).apply();}});}
    private void refresh(){if(status==null)return;NotificationManager n=getSystemService(NotificationManager.class);ComponentName component=new ComponentName(this,MediaListener.class);boolean enabled=false;if(Build.VERSION.SDK_INT>=27){enabled=n.isNotificationListenerAccessGranted(component);}else{String list=Settings.Secure.getString(getContentResolver(),"enabled_notification_listeners");if(list!=null)for(String item:list.split(":")){if(component.equals(ComponentName.unflattenFromString(item))){enabled=true;break;}}}status.setText(enabled?"Music access enabled":"Music access required");track.setText(prefs.getString("track","Play a song to get started"));Bitmap b=MediaListener.load(this);art.setImageBitmap(b==null?FlowWallpaper.defaultArt():FlowWallpaper.soften(b));}
    @Override protected void onResume(){super.onResume();prefs.registerOnSharedPreferenceChangeListener(changed);refresh();ui.removeCallbacks(audioTick);ui.post(audioTick);}
    @Override protected void onPause(){ui.removeCallbacks(audioTick);prefs.unregisterOnSharedPreferenceChangeListener(changed);super.onPause();}
    private void startPcmConsent(){if(Build.VERSION.SDK_INT>=29)startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(),12);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==12&&result==RESULT_OK&&data!=null){prefs.edit().putString("audioMode","pcm").putBoolean("beats",true).apply();beats.setChecked(true);try{startForegroundService(new Intent(this,PlaybackCapture.class).putExtra("projection",data));}catch(Exception e){PlaybackCapture.status="PCM service could not start: "+e.getClass().getSimpleName();}}}
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==11&&results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)startPcmConsent();if(request==10){boolean granted=results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED;prefs.edit().putBoolean("beats",granted&&beats.isChecked()).apply();if(!granted)beats.setChecked(false);}}
}