package app.launcherstation.mobile;

import android.graphics.*;

/** Original vector illustration for the arcade shelf. */
final class TunnelArt {
    static Bitmap draw(int w,int h,boolean square){
        Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        float unit=h/300f;
        c.scale(unit,unit);
        float width=w/unit;
        float cx=width*(square?.5f:.774f),cy=square?121:143;
        p.setShader(new LinearGradient(0,0,width,180,0xff071128,0xff37115d,Shader.TileMode.CLAMP));
        c.drawPaint(p);
        p.setShader(new RadialGradient(cx,cy,269,new int[]{0xff030a26,0xff11277b,0xff073e86,0x00082145},new float[]{0,.23f,.52f,1},Shader.TileMode.CLAMP));
        c.drawPaint(p);p.setShader(null);
        java.util.Random r=new java.util.Random(191);
        for(int i=0;i<210;i++){
            p.setColor(i%3==0?0xaabaddff:0x666b9dff);
            c.drawCircle(width*r.nextFloat(),300*r.nextFloat(),r.nextFloat()*1.6f,p);
        }
        c.save();c.translate(cx,cy);c.rotate(-12);c.scale(square?1:1.35f,1);
        p.setStyle(Paint.Style.STROKE);
        for(int i=0;i<14;i++){
            float rad=16*(float)Math.pow(1.276,i);
            c.rotate(3);
            Path ring=new Path();
            for(int j=0;j<12;j++){
                float x=(float)Math.cos(j*Math.PI/6),y=(float)Math.sin(j*Math.PI/6);
                if(j==0)ring.moveTo(x*rad,y*rad);else ring.lineTo(x*rad,y*rad);
                p.setStrokeWidth(1.15f);p.setColor(0x7762cbff);
                c.drawLine(rad*x,rad*y,rad*1.28f*(x-.052f*y),rad*1.28f*(y+.052f*x),p);
            }
            ring.close();p.setColor(i%4==0?0xffe178ff:0xb078eaff);
            p.setStrokeWidth(i%4==0?2:1);c.drawPath(ring,p);
        }
        c.restore();
        for(int i=0;i<3;i++){
            c.save();c.translate(cx+(i==0?-75:i==1?79:38),cy+(i==0?53:i==1?-73:25));
            c.rotate(i==0?52:i==1?225:-44);
            float s=i==0?1.32f:.69f;c.scale(s,s);
            Path ship=new Path();ship.moveTo(0,-24);ship.lineTo(20,16);ship.lineTo(0,8);ship.lineTo(-20,16);ship.close();
            p.setStyle(Paint.Style.FILL);p.setColor(i==0?0xff35f5ff:0xffff50a5);c.drawPath(ship,p);
            p.setStyle(Paint.Style.STROKE);p.setColor(0xffecfbff);p.setStrokeWidth(2);c.drawPath(ship,p);
            c.restore();
        }
        p.setStyle(Paint.Style.FILL);
        if(square){
            p.setShader(new LinearGradient(0,139,0,300,0x00091120,0xff030922,Shader.TileMode.CLAMP));
            c.drawRect(0,139,width,300,p);p.setShader(null);
            p.setColor(Color.WHITE);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(43);
            p.setTypeface(Typeface.DEFAULT_BOLD);c.drawText("WEBFEST",width/2,260,p);
        }else{
            p.setShader(new LinearGradient(0,0,width*.75f,0,new int[]{0xff080e27,0xeb0c1439,0x000c1439},new float[]{0,.48f,1},Shader.TileMode.CLAMP));
            c.drawRect(0,0,width,300,p);
        }
        return b;
    }
}
