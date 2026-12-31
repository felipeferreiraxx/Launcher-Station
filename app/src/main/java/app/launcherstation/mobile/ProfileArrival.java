package app.launcherstation.mobile;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.graphics.*;
import android.view.View;
import android.view.animation.LinearInterpolator;
import static app.launcherstation.mobile.InputRules.Option.*;

/** Draw only the verified player's portrait. The game shelf lays out behind this view. */
@SuppressLint("ViewConstructor")
final class ProfileArrival extends View {
    private final MainActivity host;
    private final UserScreen picker;
    private final float[] source;
    private final String name;
    private final int accent,stars;
    private final Bitmap halo,portrait;
    private final float[] spark,drift;
    private final RectF bounds=new RectF();
    Runnable afterLogin;
    final ValueAnimator clock=ValueAnimator.ofFloat(0,1);
    private final ArrivalMotion pose=new ArrivalMotion();
    private final Paint line=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint face=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Paint title=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint light=new Paint(Paint.FILTER_BITMAP_FLAG);
    private boolean started;
    private long firstFrame,lastFrame,largestGap;
    private int frames;
    private final Runnable start=this::startClock;
    private final RectF circle=new RectF();
    private final Path tick=new Path();
    private float phase,unit;
    private boolean running,scheduled,done,sounded;
    private final Runnable timeout=this::finish;

    ProfileArrival(MainActivity a,UserScreen picker,float[] source){
        super(a);
        host=a;this.picker=picker;this.source=source;
        name=a.players.name(a.players.active);
        accent=Ambience.COLORS[a.option(THEME)];
        stars=a.option(MOTION)==0?0:24*a.option(DUST);
        setContentDescription("Entrando como "+name);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        setFocusableInTouchMode(true);
        title.setTextAlign(Paint.Align.CENTER);title.setTypeface(a.regular);
        line.setStrokeCap(Paint.Cap.ROUND);line.setStrokeJoin(Paint.Join.ROUND);
        Bitmap image=picker==null?null:picker.selectedFace(a.players.active);
        portrait=ArrivalArt.round(image!=null?image:Portrait.bitmap(a,a.players.icon(a.players.active)));
        halo=ArrivalArt.glow(accent);
        spark=new float[stars*2];drift=new float[spark.length];
        for(int i=0;i<stars;i++){
            float angle=i*2.39996f,distance=86+(i*47%59)*225f/59f;
            drift[2*i]=1.8f*(float)Math.cos(angle);
            drift[2*i+1]=(float)Math.sin(angle);
            spark[2*i]=drift[2*i]*distance;
            spark[2*i+1]=drift[2*i+1]*distance;
        }
        tick.moveTo(-5,0);tick.lineTo(-1.5f,3.5f);tick.lineTo(5,-3.5f);
        clock.setDuration(ArrivalMotion.DURATION_MS);
        clock.setInterpolator(new LinearInterpolator());
        clock.addUpdateListener(anim->{
            phase=anim.getAnimatedFraction();
            if(picker!=null&&phase>=.17f&&picker.getVisibility()==VISIBLE)picker.setVisibility(INVISIBLE);
            // The menu is entirely occluded until the final fade.
            if(phase>=.61f&&host.menuLayer.getAlpha()==0f)host.menuLayer.setAlpha(1f);
            if(phase>=.16f)soundReady();
            if(phase>=1)finish();else invalidate();
        });
    }
    void soundReady(){
        if(!done&&!sounded&&phase>=.16f&&phase<.58f&&host.loginLoaded){
            sounded=true;host.tone(host.loginSound);
        }
    }
    static boolean canCache(View stage){
        // Keep the temporary layer below 10 MiB, including on external displays.
        return stage.isHardwareAccelerated()&&stage.getWidth()>0&&stage.getHeight()>0&&
                (long)stage.getWidth()*stage.getHeight()<=2_600_000L;
    }
    void begin(){
        if(done||running)return;
        running=true;
        requestFocusFromTouch();
        View stage=host.menuLayer;
        if(canCache(stage)&&stage.getLayerType()!=LAYER_TYPE_HARDWARE)
            stage.setLayerType(LAYER_TYPE_HARDWARE,null);
        // Android collects these callbacks before drawing the hierarchy.
        if(android.os.Build.VERSION.SDK_INT>=29&&isHardwareAccelerated())
            getViewTreeObserver().registerFrameCommitCallback(start);
        postDelayed(timeout,2600);
        invalidate();
    }
    private void startClock(){
        if(done||started||!isAttachedToWindow())return;
        started=true;removeCallbacks(start);
        removeCallbacks(timeout);
        if(host.option(REDUCE)!=0||!ValueAnimator.areAnimatorsEnabled()){finish();return;}
        host.menuLayer.setAlpha(0f);
        firstFrame=System.nanoTime();
        clock.start();
    }
    void finish(){
        if(done)return;
        done=true;removeCallbacks(timeout);removeCallbacks(start);clock.cancel();
        host.releaseMenu();
        if(started&&phase>=1f)android.util.Log.i("StationArrival","frames="+frames+
                " durationUs="+(System.nanoTime()-firstFrame)/1000+" maxDrawGapUs="+largestGap/1000);
        if(picker!=null)host.window.removeView(picker);
        host.endArrival(this);
    }
    @Override protected void onDetachedFromWindow(){
        removeCallbacks(timeout);removeCallbacks(start);clock.cancel();super.onDetachedFromWindow();
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
        unit=Math.max(.08f,Math.min(h/450f,w/756f));
    }
    private void glow(Canvas c,float x,float y,float rx,float ry,float strength){
        if(strength<=0)return;
        bounds.set(x-rx,y-ry,x+rx,y+ry);
        light.setAlpha((int)(255*strength));
        c.drawBitmap(halo,null,bounds,light);
    }
    private void orbit(Canvas c,float r,float sweep,float opacity){
        line.setStyle(Paint.Style.STROKE);line.setStrokeWidth(unit*1.55f);
        line.setColor(accent);line.setAlpha((int)(opacity*255));
        circle.set(-r,-r,r,r);
        c.drawArc(circle,-92+phase*165,sweep,false,line);
    }
    @Override protected void onDraw(Canvas c){
        // Queue after a real draw so first layout and texture upload cannot consume the entrance.
        if(running&&!scheduled){
            scheduled=true;
            // The first composite may have textures to upload. Start on its commit, not
            // before RenderThread has consumed it. Older Android uses the next vsync.
            if(android.os.Build.VERSION.SDK_INT>=29&&isHardwareAccelerated()){
                postDelayed(start,180);
            }else postOnAnimation(start);
        }
        if(started){
            long now=System.nanoTime();
            largestGap=Math.max(largestGap,now-(frames==0?firstFrame:lastFrame));
            lastFrame=now;frames++;
        }
        float w=getWidth(),h=getHeight(),u=unit,t=phase;
        View target=host.home.profileButton;
        boolean ready=target!=null&&target.getWidth()>0;
        float tx=ready?target.getX()+target.getWidth()*.5f:w*.85f;
        float ty=ready?target.getY()+target.getHeight()*.5f:u*27.5f;
        pose.frame(t,w,h,u,source,tx,ty,ready?target.getWidth()*.5f:u*12.5f);
        float veil=picker==null?1-ArrivalMotion.ease(.61f,.93f,t):pose.veil;
        c.drawARGB((int)(255*veil),4,10,22);
        float x=pose.x,y=pose.y,r=pose.r,lit=pose.veil;
        glow(c,x,y,u*385,u*275,.32f*lit);
        c.save();c.translate(x,y);
        if(stars!=0&&lit>0){
            c.save();c.rotate(t*12);
            line.setStyle(Paint.Style.FILL);
            for(int i=0;i<stars;i++){
                float z=(i*47%59)/59f;
                line.setColor(i%5==0?0xffffd9a1:accent);line.setAlpha((int)(lit*(180-115*z)));
                c.drawCircle((spark[2*i]+drift[2*i]*t*50)*u,(spark[2*i+1]+drift[2*i+1]*t*50)*u,u*(1.23f-z),line);
            }
            c.restore();
        }
        float settle=1-ArrivalMotion.ease(.62f,.89f,t);
        float flash=ArrivalMotion.ease(.46f,.55f,t)*(1-ArrivalMotion.ease(.55f,.79f,t));
        glow(c,0,0,r*2.1f,r*2.1f,lit*.48f+flash*.42f);
        orbit(c,r+u*(8+52*ArrivalMotion.ease(.49f,.86f,t)),360,.42f*flash);
        orbit(c,r+u*6,360,.21f*settle);
        orbit(c,r+u*6,360*ArrivalMotion.ease(0,.515f,t),settle);
        bounds.set(-r,-r,r,r);c.drawBitmap(portrait,null,bounds,face);
        line.setColor(Color.WHITE);line.setAlpha((int)(211*settle));line.setStrokeWidth(u*1.1f);
        c.drawCircle(0,0,r,line);
        if(pose.check>0){
            c.save();c.translate(.72f*r,.72f*r);c.scale(u*pose.check,u*pose.check);
            line.setStyle(Paint.Style.FILL);line.setColor(0xff071425);c.drawCircle(0,0,15,line);
            line.setColor(accent);c.drawCircle(0,0,13,line);
            line.setStyle(Paint.Style.STROKE);line.setStrokeWidth(2.45f);line.setColor(0xff071425);
            c.drawPath(tick,line);c.restore();
        }
        c.restore();
        if(pose.caption>0){
            float base=h*.5f+u*(68+10*(1-pose.caption));
            title.setColor(Color.WHITE);title.setTextSize(25*u);title.setAlpha((int)(pose.caption*255));
            c.drawText(name,w/2,base,title);
            title.setColor(accent);title.setTextSize(14*u);title.setAlpha((int)(pose.caption*245));
            c.drawText("Entrando…",w/2,base+26*u,title);
        }
    }
}
