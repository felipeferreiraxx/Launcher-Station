package app.launcherstation.mobile;

import android.annotation.SuppressLint;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;

/** A short full-bleed handoff. Artwork reuses the home bitmap, never a screen capture. */
@SuppressLint("ViewConstructor")
final class LaunchScreen extends FrameLayout {
    private final MainActivity host;
    private final int duration;
    private final ImageView image;
    private final TextView title,status,cancel;
    private final Atmosphere layer;
    private long start=-1;
    private Runnable firstFrame;
    private boolean artwork;
    private float scale;
    private int boxWidth,boxHeight;
    LaunchScreen(MainActivity h,MainActivity.Entry game,int ms,Bitmap bitmap){
        super(h);host=h;duration=ms;
        setBackgroundColor(0xff04070c);setClickable(true);setSoundEffectsEnabled(false);
        image=new ImageView(h);image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if(bitmap==null)image.setImageResource(R.drawable.horizon);
        else{image.setImageBitmap(bitmap);artwork=true;}
        addView(image,new LayoutParams(-1,-1));
        layer=new Atmosphere(h);
        addView(layer,new LayoutParams(-1,-1));
        title=caption(game.title,0xffffffff);title.setLetterSpacing(-.023f);
        title.setTypeface(h.bold);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
        title.setGravity(Gravity.START|Gravity.BOTTOM);title.setIncludeFontPadding(false);
        status=caption(game.component==null?"Abrindo arquivo":"Iniciando",0xfff3f6ff);
        status.setLetterSpacing(.035f);status.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        status.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        cancel=caption("Cancelar",0xffebeff7);cancel.setGravity(Gravity.CENTER);
        cancel.setSoundEffectsEnabled(false);cancel.setFocusable(true);
        cancel.setOnClickListener(v->host.launcher.cancel());
        setContentDescription("Iniciando "+game.title);
    }
    void afterFirstFrame(Runnable callback){firstFrame=callback;}
    @Override protected void dispatchDraw(Canvas canvas){
        if(start<0)start=SystemClock.uptimeMillis();
        super.dispatchDraw(canvas);
        if(firstFrame!=null){
            Runnable callback=firstFrame;firstFrame=null;callback.run();
        }
    }
    void supply(Bitmap picture){
        if(artwork||picture==null)return;
        artwork=true;image.setImageBitmap(picture);
        if(duration>0){image.setAlpha(.25f);image.animate().alpha(1).setDuration(165).start();}
    }
    void opening(){
        cancel.setEnabled(false);cancel.setVisibility(INVISIBLE);
        layer.frozen=true;
    }
    private TextView caption(String value,int color){
        TextView v=new TextView(host);v.setText(value);v.setTextColor(color);v.setTypeface(host.regular);
        v.setShadowLayer(8,0,2,0xb6000000);addView(v,new LayoutParams(-2,-2));return v;
    }
    private int px(float n){return Math.round(n*scale);}
    private void setBox(View v,int x,int y,int w,int h){
        LayoutParams p=(LayoutParams)v.getLayoutParams();p.leftMargin=x;p.topMargin=y;
        p.width=w;p.height=h;
    }
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        int w=MeasureSpec.getSize(widthSpec),h=MeasureSpec.getSize(heightSpec);
        // Children must already have their final bounds on the first text layout pass.
        if(w>0&&h>0&&(w!=boxWidth||h!=boxHeight)){
            boxWidth=w;boxHeight=h;
            arrange(w,h);
        }
        super.onMeasure(widthSpec,heightSpec);
    }
    private void arrange(int w,int h){
        scale=Math.max(.08f,Math.min(w/756f,h/450f));
        int edge=Math.max(px(46),Math.round(.086f*w)),y=h/2;
        title.setAutoSizeTextTypeUniformWithConfiguration(Math.max(1,px(15)),px(44),1,TypedValue.COMPLEX_UNIT_PX);
        setBox(title,edge-px(2),y-px(73),Math.round(.54f*w),px(106));
        status.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(14));
        setBox(status,edge+px(34),y+px(47),px(275),px(30));
        cancel.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(12.6f));
        setBox(cancel,w-edge-px(99),h-px(63),px(111),px(42));
        Drawable back=host.getDrawable(R.drawable.ic_arrow).mutate();
        back.setBounds(0,0,px(16),px(16));cancel.setCompoundDrawables(back,null,null,null);
        cancel.setPadding(px(9),0,px(8),0);cancel.setCompoundDrawablePadding(px(5));
        host.focusStyle(cancel,0x10060912,0,26);
    }
    @Override protected void onDetachedFromWindow(){
        firstFrame=null;image.animate().cancel();image.setImageDrawable(null);
        super.onDetachedFromWindow();
    }
    private final class Atmosphere extends View{
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private Shader bottom,side,shine;
        private boolean frozen;
        Atmosphere(MainActivity a){super(a);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onSizeChanged(int w,int h,int ow,int oh){
            if(w<=0||h<=0)return;
            bottom=new LinearGradient(0,h*.58f,0,h,0x00000109,0xcd03050a,Shader.TileMode.CLAMP);
            side=new LinearGradient(0,0,w*.72f,0,new int[]{0xbf040610,0x7803050a,0x00050914},
                new float[]{0,.52f,1},Shader.TileMode.CLAMP);
            shine=new LinearGradient(0,0,px(66),0,new int[]{0x00b1deff,0xffffffff,0x00b1deff},null,Shader.TileMode.CLAMP);
        }
        @Override protected void onDraw(Canvas c){
            int w=getWidth(),h=getHeight();
            if(w<1||h<1)return;
            float ms=SystemClock.uptimeMillis()-start;
            boolean motion=duration>0;
            float t=motion?Math.min(1f,ms/duration):1f;
            float enter=motion?Math.max(0f,Math.min(1f,(ms-70)/355f)):1f;
            float ease=1-(1-enter)*(1-enter)*(1-enter);
            if(!frozen&&motion){
                float zoom=1+.055f*(1-(1-t)*(1-t));
                image.setScaleX(zoom);image.setScaleY(zoom);
                title.setAlpha(.67f+.33f*ease);title.setTranslationY(px(10)*(1-ease));
                status.setAlpha(.68f+.32f*enter);cancel.setAlpha(.68f+.32f*enter);
            }
            paint.setStyle(Paint.Style.FILL);paint.setAlpha(255);
            paint.setShader(side);c.drawRect(0,0,w,h,paint);
            paint.setShader(bottom);c.drawRect(0,0,w,h,paint);paint.setShader(null);
            if(motion){
                // A brief scattering of backlit motes follows the camera push.
                for(int i=1;i<=46;i++){
                    float x=(i*61%103)*w/103f,y=(.18f+(i*i%113)/148f)*h;
                    float z=(i%5+1)*.2f;
                    paint.setColor(i%4==0?0xffffe8bb:0xffd2efff);
                    paint.setAlpha((int)(112*z*Math.sin(t*Math.PI)));
                    c.drawCircle(x+(x-w*.5f)*.12f*z*t,y-px(24)*z*t,Math.max(.4f,scale*(.28f+z)),paint);
                }
            }
            int edge=Math.max(px(46),Math.round(.086f*w)),y=h/2+px(62);
            for(int i=0;i<3;i++){
                float pulse=motion?.5f+.5f*(float)Math.cos(ms*.009f-i*1.65f):1f;
                paint.setColor(0xffe5f6ff);paint.setAlpha((int)((98+157*pulse)*(.68f+.32f*enter)));
                c.drawCircle(edge+px(3+i*8),y,scale*(1.65f+pulse*.85f),paint);
            }
            if(motion&&t<1){
                c.save();c.translate(edge+px(225)*t-px(66),h/2f+px(40));
                paint.setShader(shine);paint.setAlpha((int)(170*Math.sin(t*Math.PI)));
                c.drawRect(0,0,px(66),Math.max(1,scale),paint);paint.setShader(null);c.restore();
            }
            if(motion&&!frozen)postInvalidateOnAnimation();
        }
    }
}
