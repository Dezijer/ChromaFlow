package io.github.dezijer.chromaflow;
import android.Manifest;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.view.*;
import android.os.*;
import android.service.wallpaper.WallpaperService;
import android.util.Log;
public final class FlowWallpaper extends WallpaperService {
    @Override public Engine onCreateEngine(){return new FlowEngine();}
    private final class FlowEngine extends Engine {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final SharedPreferences prefs=getSharedPreferences("flow",MODE_PRIVATE);
        private boolean visible,ready;private long version=Long.MIN_VALUE,lastCheck,fadeStart,lastFrame;
        private float time,energy;
        private Bitmap current=defaultArt(),previous=current;
        private OutputBeats output;private boolean audioAttempted;
        private Shader gpuShader;private BitmapShader oldInput,newInput;private Bitmap oldBound,newBound;private boolean gpuFailed;
        private final Choreographer.FrameCallback frame=t->draw();
        private final SharedPreferences.OnSharedPreferenceChangeListener listener=(p,k)->{if("beats".equals(k)||"audioMode".equals(k)){releaseAudio();audioAttempted=false;}if(visible)schedule(0);};
        @Override public void onCreate(SurfaceHolder h){super.onCreate(h);prefs.registerOnSharedPreferenceChangeListener(listener);}
        @Override public void onVisibilityChanged(boolean v){visible=v;if(v){lastFrame=0;schedule(0);}else{Choreographer.getInstance().removeFrameCallback(frame);releaseAudio();audioAttempted=false;}}
        @Override public void onSurfaceCreated(SurfaceHolder h){super.onSurfaceCreated(h);ready=true;if(visible)schedule(0);}
        @Override public void onSurfaceChanged(SurfaceHolder h,int format,int w,int height){super.onSurfaceChanged(h,format,w,height);ready=true;if(visible)schedule(0);}
        @Override public void onSurfaceDestroyed(SurfaceHolder h){ready=false;Choreographer.getInstance().removeFrameCallback(frame);releaseAudio();audioAttempted=false;super.onSurfaceDestroyed(h);}
        @Override public void onDestroy(){Choreographer.getInstance().removeFrameCallback(frame);releaseAudio();prefs.unregisterOnSharedPreferenceChangeListener(listener);super.onDestroy();}
        private void schedule(long delay){Choreographer.getInstance().removeFrameCallback(frame);if(ready&&visible)Choreographer.getInstance().postFrameCallbackDelayed(frame,delay);}
        private void releaseAudio(){if(output!=null){output.close();output=null;}energy=0;}
        private void audioSetup(){if(audioAttempted||!prefs.getBoolean("beats",false)||"pcm".equals(prefs.getString("audioMode","mix")))return;audioAttempted=true;if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)output=new OutputBeats();}
        private void draw(){
            if(!ready||!visible)return;
            long now=SystemClock.uptimeMillis();float dt=lastFrame==0?0:Math.min(.1f,(now-lastFrame)/1000f);lastFrame=now;
            time=(time+dt*(.12f+prefs.getInt("speed",45)/100f*.65f))%6283f;audioSetup();
            BeatDetector pcm=PlaybackCapture.detector;
            energy=!prefs.getBoolean("beats",false)?0:"pcm".equals(prefs.getString("audioMode","mix"))?(pcm==null?0:pcm.pulse(now)):(output==null?0:output.pulse(now));
            energy=Math.min(1,energy*prefs.getInt("sensitivity",100)/100f);
            if(now-lastCheck>450||version==Long.MIN_VALUE){lastCheck=now;long v=prefs.getLong("artVersion",0);if(v!=version){Bitmap b=MediaListener.load(FlowWallpaper.this);if(b!=null){previous=current;current=soften(b);fadeStart=now;}version=v;}}
            float mix=Math.min(1f,(now-fadeStart)/1700f);mix=mix*mix*(3-2*mix);float dim=prefs.getInt("dim",22)/100f;
            SurfaceHolder holder=getSurfaceHolder();Canvas c=null;
            try{
                try{c=holder.lockHardwareCanvas();}catch(Exception e){c=holder.lockCanvas();}
                if(c!=null){boolean gpu=false;if(Build.VERSION.SDK_INT>=33&&c.isHardwareAccelerated()&&!gpuFailed){try{if(gpuShader==null)gpuShader=Gpu.make();if(oldBound!=previous){oldBound=previous;oldInput=Gpu.input(previous);}if(newBound!=current){newBound=current;newInput=Gpu.input(current);}Gpu.render(gpuShader,c,paint,oldInput,newInput,mix,time,energy,dim);gpu=true;}catch(Exception e){gpuFailed=true;Log.w("ChromaFlow","Shader fallback",e);}}if(!gpu)fallback(c,mix,dim);}
            }catch(Exception e){Log.w("ChromaFlow","Wallpaper frame skipped",e);}finally{if(c!=null)try{holder.unlockCanvasAndPost(c);}catch(Exception ignored){}}
            schedule(prefs.getBoolean("smooth",true)?0:25);
        }
        private void fallback(Canvas c,float mix,float dim){
            paint.setShader(null);paint.setColor(Color.BLACK);paint.setAlpha(255);c.drawColor(Color.BLACK);
            float w=c.getWidth(),h=c.getHeight(),r=Math.max(w,h)*.72f;
            for(int i=0;i<6;i++){int x=(i%3)*10+5,y=(i/3)*20+5;int a=previous.getPixel(x,y),b=current.getPixel(x,y);int color=Color.rgb((int)((Color.red(a)*(1-mix)+Color.red(b)*mix)*(1-dim)),(int)((Color.green(a)*(1-mix)+Color.green(b)*mix)*(1-dim)),(int)((Color.blue(a)*(1-mix)+Color.blue(b)*mix)*(1-dim)));
                float cx=w*(.5f+.43f*(float)Math.sin(time*.6+i*2.1)),cy=h*(.5f+.48f*(float)Math.cos(time*.47+i*1.7));paint.setShader(new RadialGradient(cx,cy,r*(1+energy*.1f),new int[]{color,color&0x00ffffff},null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,paint);}
            paint.setShader(null);
        }
    }
    static Bitmap soften(Bitmap src){Bitmap tiny=Bitmap.createScaledBitmap(src,5,5,true);Bitmap out=Bitmap.createBitmap(32,32,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(out);c.drawBitmap(tiny,null,new Rect(0,0,32,32),new Paint(Paint.FILTER_BITMAP_FLAG));return out;}
    static Bitmap defaultArt(){Bitmap b=Bitmap.createBitmap(32,32,Bitmap.Config.ARGB_8888);int[] colors={0xff172d4c,0xff815a9d,0xffb87385,0xff2f7d86};for(int y=0;y<32;y++)for(int x=0;x<32;x++){float u=x/31f;int a=colors[y<16?0:2],d=colors[y<16?1:3];b.setPixel(x,y,Color.rgb((int)(Color.red(a)*(1-u)+Color.red(d)*u),(int)(Color.green(a)*(1-u)+Color.green(d)*u),(int)(Color.blue(a)*(1-u)+Color.blue(d)*u)));}return soften(b);}
    @android.annotation.TargetApi(33)
    static final class Gpu {
        static Shader make(){return new RuntimeShader("""
            uniform shader oldArt;
            uniform shader newArt;
            uniform float2 resolution;
            uniform float time;
            uniform float blend;
            uniform float beat;
            uniform float dim;
            half4 main(float2 pos) {
                float2 uv=pos/resolution;
                float2 p=uv;
                p.x+=0.21*sin(uv.y*5.1+time*0.85)+0.11*cos(uv.x*6.2-uv.y*3.4+time*0.53);
                p.y+=0.24*cos(uv.x*4.9-time*0.61)+0.12*sin(uv.y*5.6+uv.x*3.2+time*0.72);
                p+=beat*0.055*sin(float2(p.y,p.x)*8.0+time*1.7);
                p=clamp(p,0.03,0.97)*31.0;
                half3 col=mix(oldArt.eval(p).rgb,newArt.eval(p).rgb,half(blend));
                float vignette=1.0-0.19*length((uv-0.5)*1.4);
                col=col*half((1.0-dim)*vignette*(1.0+beat*0.12));
                return half4(clamp(col,0.0,1.0),1.0);
            }
            """);}
        static BitmapShader input(Bitmap bitmap){BitmapShader s=new BitmapShader(bitmap,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);s.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);return s;}
        static void render(Shader s,Canvas c,Paint p,BitmapShader a,BitmapShader b,float mix,float time,float energy,float dim){RuntimeShader shader=(RuntimeShader)s;shader.setInputShader("oldArt",a);shader.setInputShader("newArt",b);shader.setFloatUniform("resolution",c.getWidth(),c.getHeight());shader.setFloatUniform("time",time);shader.setFloatUniform("blend",mix);shader.setFloatUniform("beat",energy);shader.setFloatUniform("dim",dim);p.setAlpha(255);p.setShader(shader);c.drawRect(0,0,c.getWidth(),c.getHeight(),p);p.setShader(null);}
    }
}