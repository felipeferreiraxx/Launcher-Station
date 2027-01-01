package app.launcherstation.mobile;
import android.graphics.*;
import android.view.*;
import java.util.Arrays;

final class PairCheck extends View {
    final PadPair pads;
    final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    final int[] keys={0,0},hat={0,0};
    final float[] x={0,0},y={0,0};
    PairCheck(PairMenu menu){super(menu.h);pads=menu.pads;setContentDescription("Teste dos controles J1 e J2");}
    void release(){Arrays.fill(keys,0);Arrays.fill(hat,0);Arrays.fill(x,0);Arrays.fill(y,0);invalidate();}
    boolean button(KeyEvent k){
        int seat=pads.seats.index(k.getDeviceId()),b=PadPair.button(k.getKeyCode());if(seat<0||b<0)return false;
        if(k.getAction()==KeyEvent.ACTION_DOWN)keys[seat]|=1<<b;else keys[seat]&=~(1<<b);
        invalidate();return true;
    }
    boolean motion(MotionEvent e){
        int p=pads.seats.index(e.getDeviceId());if(p<0||!e.isFromSource(InputDevice.SOURCE_JOYSTICK))return false;
        x[p]=PadPair.axis(e,0);y[p]=PadPair.axis(e,1);hat[p]=PadPair.hat(e);invalidate();return true;
    }
    void label(Canvas c,String s,float x,float y,float size,int color){
        pen.setTextSize(size);pen.setColor(color);pen.setTextAlign(Paint.Align.CENTER);pen.setTypeface(Typeface.DEFAULT_BOLD);
        c.drawText(s,x,y,pen);
    }
    void rect(Canvas c,int x,int y,int w,int h,int radius,int color){
        pen.setColor(color);c.drawRoundRect(x,y,x+w,y+h,radius,radius,pen);
    }
    int output(int p){return pads.mask(p,keys[p]|hat[p]);}
    static final int[] px={46,46,23,69,104,152,185,208,231,208,20,65,99,185,230,157};
    static final int[] py={69,113,91,91,71,71,91,69,91,113,44,44,112,44,44,112};
    static final String[] icons={"↑","↓","←","→","Select","Start","□","△","○","×","L1","L2","L3","R1","R2","R3"};
    @Override protected void onDraw(Canvas c){
        c.save();c.scale(getWidth()/520f,getHeight()/164f);
        for(int p=0;p<2;p++){
            c.save();c.translate(p*264,0);
            int accent=p==0?0xff72e7ff:0xffc5a3ff;
            int mask=output(p);boolean connected=pads.seats.id[p]>=0;
            rect(c,0,0,256,162,14,0xff091628);
            label(c,"J"+(p+1)+"   /   "+(connected?"Porta "+(p+1):"Desconectado"),128,23,14,connected?accent:0xffffa769);
            for(int i=0;i<16;i++){
                boolean on=(mask&(1<<i))!=0;int w=i>=4&&i<6?44:i==10||i==11||i==13||i==14?34:22;
                rect(c,px[i]-w/2,py[i]-10,w,20,7,on?accent:0xff253950);
                label(c,icons[i],px[i],py[i]+4,w>22?10:13,on?0xff0b1521:0xffe1edfc);
            }
            pen.setColor(0xff293e57);c.drawCircle(128,109,15,pen);pen.setColor(accent);c.drawCircle(128+x[p]*10,109+y[p]*10,5,pen);
            StringBuilder out=new StringBuilder();
            for(int i=0;i<16&&out.length()<23;i++)if((mask&(1<<i))!=0)out.append(icons[i]).append("  ");
            label(c,!connected?"Reconecte o controle":out.length()==0?"Aguardando comando":out.toString(),128,149,12,accent);
            c.restore();
        }
        c.restore();
    }
}