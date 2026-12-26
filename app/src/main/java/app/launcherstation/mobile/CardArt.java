package app.launcherstation.mobile;

import android.graphics.*;
import java.util.Random;

/** Independently drawn artwork. */
final class CardArt {
    static Bitmap draw(int w,int h,boolean square,boolean mars){
        Bitmap bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(bitmap);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        float width=w*300f/h;c.scale(h/300f,h/300f);
        float x=width*(square?.5f:.79f),y=square?128:164;
        p.setShader(new LinearGradient(0,0,width,190,mars?0xff140c2d:0xff061e32,mars?0xff873745:0xff076862,Shader.TileMode.CLAMP));c.drawPaint(p);
        p.setShader(null);
        Random r=new Random(401);
        for(int i=0;i<185;i++){
            p.setColor(i%3==0?0xb4fff7b6:0x66d8fbff);
            c.drawCircle(r.nextFloat()*width,r.nextFloat()*300,1.4f*r.nextFloat(),p);
        }
        c.translate(x,y);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);
        if(mars){
            c.save();c.rotate(-19);
            p.setColor(0xffffc6a1);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.3f);
            c.drawOval(-182,-42,182,42,p);c.drawOval(-207,-58,207,58,p);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(40,-65,170,new int[]{0xffffde85,0xfff56836,0xff9c2c36,0xff2c1236},null,Shader.TileMode.CLAMP));c.drawCircle(0,0,97,p);
            p.setShader(null);p.setColor(0x34ffcc89);
            for(int i=0;i<100;i++){
                float a=r.nextFloat()*144-72,b=r.nextFloat()*150-75;
                if(a*a+b*b<5400)c.drawOval(a-17,b-2,a+17,b+2,p);
            }
            p.setStyle(Paint.Style.STROKE);p.setColor(0xffffdcbc);c.drawArc(-182,-42,182,42,0,180,false,p);
            p.setStyle(Paint.Style.FILL);c.drawCircle(129,29,6,p);c.restore();
        }else{
            c.save();c.rotate(14);p.setTextSize(36);
            for(int i=0;i<4;i++){
                int a=(i%2)*87-84,b=(i/2)*87-84;
                p.setColor(new int[]{0xff39cebb,0xff3389ef,0xff1477a6,0xffff9159}[i]);
                c.drawRoundRect(a,b,a+79,b+79,13,13,p);
                p.setColor(0xfff9fcff);c.drawText(String.valueOf(1<<(i+1)),a+40,b+52,p);
            }
            c.restore();
        }
        if(square){
            p.setColor(Color.WHITE);p.setTextSize(41);c.drawText(mars?"MARS":"2048",0,142,p);
        }
        return bitmap;
    }
}
