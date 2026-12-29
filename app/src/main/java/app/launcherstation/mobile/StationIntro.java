package app.launcherstation.mobile;
import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.*;
import android.view.animation.LinearInterpolator;

/** A single native render pass. The clock starts after the first visible frame. */
@android.annotation.SuppressLint("ViewConstructor")
final class StationIntro extends View {
    private final MainActivity a;
    private final Drawable emblem;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint title=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ValueAnimator time=ValueAnimator.ofFloat(0f,1f);
    private final int particles;
    private final float[] cloud=new float[168*4];
    private final RectF arc=new RectF();
    private Shader sky,bloom,flare,edge;
    private float phase;
    private boolean started,done;
    private int stream;
    private final Runnable timeout=this::finish;
    StationIntro(MainActivity host){
        super(host);a=host;
        setClickable(true);setContentDescription("Abertura do Launcher Station. Toque para pular.");
        setOnClickListener(v->finish());setBackgroundColor(0xff030710);
        emblem=host.getDrawable(R.drawable.ic_brand).mutate();emblem.setTint(0xfff7fbff);
        title.setTextAlign(Paint.Align.CENTER);title.setColor(Color.WHITE);title.setTypeface(host.regular);
        title.setLetterSpacing(.42f);title.setTextSize(22f);
        for(int i=0;i<cloud.length;i+=4){
            int n=i/4+1;
            cloud[i]=(float)Math.cos(n*2.39996);
            cloud[i+1]=(float)Math.sin(n*2.39996);
            cloud[i+2]=.07f+(n*73%169)/169f;
            cloud[i+3]=.24f+(n*37%97)/120f;
        }
        particles=a.option(InputRules.Option.DUST)==0?0:a.option(InputRules.Option.DUST)==1?448:cloud.length;
        time.setInterpolator(new LinearInterpolator());time.setDuration(a.option(InputRules.Option.INTRO)==2?1050:3080);
        time.addUpdateListener(t->{
            phase=t.getAnimatedFraction();
            if(phase>.75f)setAlpha(1-smooth(.75f,1f,phase));
            if(phase>=1)finish();else invalidate();
        });
    }
    private static float smooth(float from,float to,float v){
        float t=Math.max(0,Math.min(1,(v-from)/(to-from)));return t*t*(3-2*t);
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
        if(h<1||w<1)return;
        sky=new RadialGradient(w*.49f,h*.55f,h*1.12f,new int[]{0xff19385d,0xff0b1731,0xff030711,0xff010309},null,Shader.TileMode.CLAMP);
        bloom=new RadialGradient(0,0,h*.54f,new int[]{0x9ad6f0ff,0x7566bdff,0x374780dd,0x001152bb},new float[]{0,.14f,.43f,1},Shader.TileMode.CLAMP);
        flare=new RadialGradient(0,0,h*.22f,new int[]{0xfffffff0,0x98ffe9ce,0x00ffbd72},new float[]{0,.18f,1},Shader.TileMode.CLAMP);
        edge=new LinearGradient(-w*.6f,0,w*.6f,0,new int[]{0x00204099,0x3382ceff,0xffe4fbff,0x4973baff,0x003f58bb},null,Shader.TileMode.CLAMP);
    }
    private void light(Canvas c,Shader s,float x,float y,float wx,float wy,float opacity){
        c.save();c.translate(x,y);c.scale(wx,wy);p.setShader(s);p.setAlpha((int)(255*opacity));
        float r=getHeight()*.55f;c.drawRect(-r,-r,r,r,p);c.restore();p.setShader(null);
    }
    @Override protected void onDraw(Canvas c){
        if(!started&&!done){started=true;post(()->{
            if(done||!isAttachedToWindow())return;
            time.start();a.startChime();postDelayed(timeout,3800);
        });}
        if(sky==null)return;
        float w=getWidth(),h=getHeight(),t=phase,unit=h/450f;
        float wake=smooth(0,.28f,t),rise=smooth(.04f,.66f,t),open=smooth(.17f,.57f,t);
        float peak=1-Math.min(1,Math.abs(t-.38f)*4);
        p.setStyle(Paint.Style.FILL);p.setShader(sky);p.setAlpha((int)(255*wake));c.drawPaint(p);p.setShader(null);
        c.translate(w*.5f,h*.5f);
        float horizon=h*(.02f+rise*.21f);
        light(c,bloom,0,horizon,1.8f,.32f+open*.67f,wake*.79f);
        float lens=w*(.72f-rise*1.44f);
        light(c,flare,lens,horizon,.84f,.36f,peak*.88f);
        p.setStyle(Paint.Style.STROKE);p.setShader(edge);
        for(int i=0;i<14;i++){
            float y=horizon+i*unit*(1+rise*3.2f);
            arc.set(-w*.93f,y,w*.93f,y+h*(.87f+rise*.72f));
            p.setStrokeWidth(unit*(i==0?1.05f:.58f));p.setAlpha((int)(wake*(i==0?200:55-i*3)));
            c.drawArc(arc,205,130,false,p);
        }
        p.setStyle(Paint.Style.FILL);p.setShader(null);
        for(int j=0;j<particles;j+=4){
            float z=cloud[j+3],distance=cloud[j+2]*(.40f+t*1.12f);
            float x=cloud[j]*distance*w*.67f,y=cloud[j+1]*distance*h*.72f;
            y=horizon*(1-rise)+y*(.15f+rise*.85f)-t*t*h*z*.13f;
            if(Math.abs(x)<h*.27f&&Math.abs(y)<h*.16f&&open>.3f)continue;
            p.setColor(j%12==0?0xffffd394:0xffc4ebff);p.setAlpha((int)(wake*z*(165+50*peak)));
            c.drawCircle(x,y,unit*(.36f+z*z*1.72f),p);
        }
        light(c,flare,0,-h*.031f,3.3f,.041f,peak*.84f);
        c.scale(unit,unit);
        float scale=.46f+open*.54f+t*.035f;
        c.save();c.scale(scale,scale);emblem.setBounds(-52,-79,52,25);
        emblem.setAlpha((int)(255*smooth(.19f,.37f,t)));emblem.draw(c);c.restore();
        float label=smooth(.29f,.54f,t);title.setAlpha((int)(label*255));
        c.drawText("STATION",0,61+(1-label)*10,title);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.2f);p.setColor(0xffb5ddff);
        p.setAlpha((int)(124*open*(1-smooth(.57f,.85f,t))));
        float r=62+rise*24;
        arc.set(-r,-27-r,r,-27+r);
        c.drawArc(arc,360*t,155*rise,false,p);c.drawArc(arc,180+360*t,155*rise,false,p);
    }
    void start(){invalidate();}
    void soundReady(){
        if(!done&&started&&phase<.18f&&stream==0&&a.option(InputRules.Option.LAUNCH)==1&&a.option(InputRules.Option.MUTE)==0){
            float level=InputRules.volume(a.option(InputRules.Option.LEVEL),a.option(InputRules.Option.BOOT_GAIN),1f);
            if(level>0)stream=a.sounds.play(a.bootSound,level,level,2,0,1f);
        }
    }
    void finish(){
        if(done)return;
        done=true;removeCallbacks(timeout);time.cancel();
        if(stream!=0&&(phase<.9f||a.option(InputRules.Option.INTRO)==2))a.sounds.stop(stream);
        if(getParent() instanceof ViewGroup)((ViewGroup)getParent()).removeView(this);
        a.opened(this);
    }
    @Override protected void onDetachedFromWindow(){
        removeCallbacks(timeout);time.cancel();super.onDetachedFromWindow();
    }
}
