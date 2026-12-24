package app.launcherstation.mobile;

import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.animation.*;
import android.graphics.drawable.Drawable;

/** A single skippable native animation. No looping work after it detaches. */
@android.annotation.SuppressLint("ViewConstructor")
final class StationIntro extends View {
    final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Drawable badge;
    final Typeface font;
    final ValueAnimator animator=ValueAnimator.ofFloat(0,1);
    Shader glow;
    float phase;
    StationIntro(MainActivity a){
        super(a);badge=a.getDrawable(R.drawable.ic_brand);font=a.bold;
        setBackgroundColor(0xff040b18);setContentDescription("Launcher Station. Toque para pular.");
        setOnClickListener(v->finish());
        animator.setDuration(1350);
        animator.setInterpolator(new android.view.animation.LinearInterpolator());
        animator.addUpdateListener(value->{
            phase=value.getAnimatedFraction();
            if(phase>.72f)setAlpha(Math.max(0,(1-phase)/.28f));
            invalidate();
            if(phase>=.9999f)finish();
        });
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        if(w*h>0)glow=new RadialGradient(w*.5f,h*.47f,h*.96f,new int[]{0xff194b79,0xff081d3c,0xff040916},null,Shader.TileMode.CLAMP);
    }
    @Override protected void onDraw(Canvas c){
        int w=getWidth(),h=getHeight();float u=h/450f;
        ink.setShader(glow);c.drawPaint(ink);ink.setShader(null);
        c.translate(w*.5f,h*.48f);c.scale(u,u);
        float ease=1-.38f*(float)Math.pow(1-Math.min(1,phase*1.8f),3);
        for(int i=1;i<=72;i++){
            double angle=i*2.39996;
            float radius=(32+(i*31)%442)*(.45f+phase*.9f);
            ink.setColor(i%3==0?0xfffafcff:0xff8ad7ff);ink.setAlpha((int)(160*(1-phase)));
            c.drawCircle((float)Math.cos(angle)*radius*1.5f,(float)Math.sin(angle)*radius,(.55f+i%3*.43f),ink);
        }
        ink.setColor(0xffb1e4ff);ink.setStrokeWidth(1.2f);ink.setAlpha((int)(180*ease));
        c.drawLine(-120*ease,43,120*ease,43,ink);
        c.save();c.scale(.68f+.32f*ease,.68f+.32f*ease);
        badge.setBounds(-51,-65,51,37);badge.setAlpha((int)(155+100*ease));badge.draw(c);c.restore();
        ink.setColor(Color.WHITE);ink.setTextAlign(Paint.Align.CENTER);ink.setTextSize(15);ink.setTypeface(font);
        ink.setLetterSpacing(.24f);ink.setAlpha((int)(155+100*ease));
        c.drawText("LAUNCHER STATION",0,76-6*ease,ink);
    }
    void start(){post(()->{if(isAttachedToWindow()){animator.start();postDelayed(close,1900);}});}
    private final Runnable close=this::finish;
    void finish(){
        animator.cancel();removeCallbacks(close);
        if(getParent() instanceof ViewGroup)((ViewGroup)getParent()).removeView(this);
    }
    @Override protected void onDetachedFromWindow(){
        animator.cancel();removeCallbacks(close);super.onDetachedFromWindow();
    }
}
