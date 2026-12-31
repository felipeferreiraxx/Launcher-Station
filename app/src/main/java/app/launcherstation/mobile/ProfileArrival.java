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
    final ValueAnimator clock=ValueAnimator.ofFloat(0,1);
    private final ArrivalMotion pose=new ArrivalMotion();
    private final Paint line=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint face=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Paint title=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint light=new Paint(Paint.ANTI_ALIAS_FLAG);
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
        Bitmap image=Portrait.bitmap(a,a.players.icon(a.players.active));
        BitmapShader shader=new BitmapShader(image,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
        // A unit circle in the same center-crop as the picker and the top bar.
        Matrix crop=new Matrix();
        float size=2f/Math.min(image.getWidth(),image.getHeight());
        crop.setScale(size,size);crop.postTranslate(-image.getWidth()*size/2,-image.getHeight()*size/2);
        shader.setLocalMatrix(crop);face.setShader(shader);
        light.setShader(new RadialGradient(0,0,1,new int[]{accent,0x58000000|(accent&0xffffff),accent&0xffffff},
                new float[]{0,.38f,1},Shader.TileMode.CLAMP));
        tick.moveTo(-5,0);tick.lineTo(-1.5f,3.5f);tick.lineTo(5,-3.5f);
        clock.setDuration(ArrivalMotion.DURATION_MS);
        clock.setInterpolator(new LinearInterpolator());
        clock.addUpdateListener(anim->{
            phase=anim.getAnimatedFraction();
            if(picker!=null&&phase>=.17f&&picker.getVisibility()==VISIBLE)picker.setVisibility(INVISIBLE);
            if(phase>=.16f)soundReady();
            if(phase>=1)finish();else invalidate();
        });
    }
    void soundReady(){
        if(!done&&!sounded&&phase>=.16f&&phase<.58f&&host.loginLoaded){
            sounded=true;host.tone(host.loginSound);
        }
    }
    void begin(){
        if(done||running)return;
        running=true;
        requestFocusFromTouch();
        postDelayed(timeout,2600);
        invalidate();
    }
    private void startClock(){
        if(done||!isAttachedToWindow())return;
        removeCallbacks(timeout);
        if(host.option(REDUCE)!=0||!ValueAnimator.areAnimatorsEnabled()){finish();return;}
        clock.start();
    }
    void finish(){
        if(done)return;
        done=true;removeCallbacks(timeout);clock.cancel();
        if(picker!=null)host.window.removeView(picker);
        host.endArrival(this);
    }
    @Override protected void onDetachedFromWindow(){
        removeCallbacks(timeout);clock.cancel();super.onDetachedFromWindow();
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
        unit=Math.max(.08f,Math.min(h/450f,w/756f));
    }
    private void glow(Canvas c,float x,float y,float rx,float ry,float strength){
        if(strength<=0)return;
        c.save();c.translate(x,y);c.scale(rx,ry);light.setAlpha((int)(255*strength));
        c.drawCircle(0,0,1,light);c.restore();
    }
    private void orbit(Canvas c,float r,float sweep,float opacity){
        line.setStyle(Paint.Style.STROKE);line.setStrokeWidth(unit*1.55f);
        line.setColor(accent);line.setAlpha((int)(opacity*255));
        circle.set(-r,-r,r,r);
        c.drawArc(circle,-92+phase*165,sweep,false,line);
    }
    @Override protected void onDraw(Canvas c){
        // Queue after a real draw so first layout and texture upload cannot consume the entrance.
        if(running&&!scheduled){scheduled=true;post(this::startClock);}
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
        line.setStyle(Paint.Style.FILL);
        for(int i=0;i<stars;i++){
            float z=(i*47%59)/59f,angle=i*2.39996f+t*.21f;
            float stretch=u*(86+z*225+t*50);
            line.setColor(i%5==0?0xffffd9a1:accent);line.setAlpha((int)(lit*(180-115*z)));
            c.drawCircle((float)Math.cos(angle)*stretch*1.8f,(float)Math.sin(angle)*stretch,u*(1.23f-z),line);
        }
        float settle=1-ArrivalMotion.ease(.62f,.89f,t);
        float flash=ArrivalMotion.ease(.46f,.55f,t)*(1-ArrivalMotion.ease(.55f,.79f,t));
        glow(c,0,0,r*2.1f,r*2.1f,lit*.48f+flash*.42f);
        orbit(c,r+u*(8+52*ArrivalMotion.ease(.49f,.86f,t)),360,.42f*flash);
        orbit(c,r+u*6,360,.21f*settle);
        orbit(c,r+u*6,360*ArrivalMotion.ease(0,.515f,t),settle);
        c.save();c.scale(r,r);c.drawCircle(0,0,1,face);c.restore();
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
