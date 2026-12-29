package app.launcherstation.mobile;
import android.graphics.*;
import android.os.*;
import android.view.*;
import static app.launcherstation.mobile.InputRules.Option.*;

/** Light drifting across the selected cover. No persistent renderer or video decoder. */
final class Ambience extends View {
    final MainActivity a;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private Shader glow;
    private boolean awake;
    int accent;
    private final PowerManager power;
    static final int[] COLORS={0xff99ddff,0xffd4b4ff,0xffffcd94,0xff88f3d0};
    Ambience(MainActivity host){super(host);a=host;power=a.getSystemService(PowerManager.class);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    void refresh(){
        accent=COLORS[a.option(THEME)];
        glow=null;invalidate();
    }
    void awake(boolean value){awake=value;if(value)invalidate();}
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){glow=null;}
    @Override protected void onDraw(Canvas c){
        int w=getWidth(),h=getHeight();
        if(w<2||h<2)return;
        if(a.option(THEME)!=0)c.drawColor(0x18000000|(accent&0xffffff));
        if(!awake||!a.hasWindowFocus()||!a.atHome()||a.option(MOTION)==0||a.option(REDUCE)!=0||
            !android.animation.ValueAnimator.areAnimatorsEnabled()||power.isPowerSaveMode())return;
        // Do not ask the GPU for a second full-screen redraw while fingers are moving the rail.
        if(a.home!=null&&a.home.railBusy()){
            postInvalidateDelayed(150);
            return;
        }
        if(glow==null)glow=new RadialGradient(0,0,h*.62f,(accent&0xffffff)|0x27_000000,accent&0xffffff,Shader.TileMode.CLAMP);
        float t=SystemClock.uptimeMillis()/1000f;
        int seed=a.selected.hashCode()&255;
        c.save();c.translate(w*(.68f+.24f*(float)Math.sin(t*.18+seed)),h*.56f);
        p.setShader(glow);p.setAlpha(205);c.drawCircle(0,0,h*.62f,p);c.restore();
        p.setShader(null);p.setColor(accent);
        int limit=a.option(DUST)==0?0:a.option(DUST)==1?24:52;
        for(int i=1;i<=limit;i++){
            float z=(i%6+1)/6f;
            float f=(i*.371f+t*(.012f+z*.016f))%1f;
            float x=((i*71+seed)%127/127f+.018f*(float)Math.sin(t*.28+i))*w;
            p.setAlpha((int)(136*z*Math.sin(f*Math.PI)));
            c.drawCircle(x,h*(1-f),h*(.001f+.0023f*z),p);
        }
        if(a.option(RENDER)==2)postInvalidateOnAnimation();else postInvalidateDelayed(66);
    }
}
