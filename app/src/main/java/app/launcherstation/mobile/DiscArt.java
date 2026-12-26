package app.launcherstation.mobile;

import android.graphics.*;

/** Original badges for the catalogue, profile tiles and panoramic backgrounds. */
final class DiscArt {
    private static Path polygon(float... p){
        Path path=new Path();path.moveTo(p[0],p[1]);
        for(int i=2;i<p.length;i+=2)path.lineTo(p[i],p[i+1]);
        path.close();return path;
    }
    static Bitmap draw(DiscCatalog game,int w,int h,boolean shelf){
        Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        int accent=game.color;
        float x=shelf?w*.845f:w==h?w*.5f:w*.74f,y=shelf?h*.66f:h*.48f;
        p.setShader(new RadialGradient(x,y,h*.97f,new int[]{accent,Color.rgb(Color.red(accent)/2,Color.green(accent)/3,Color.blue(accent)/2),0xff0b1427},null,Shader.TileMode.CLAMP));
        c.drawPaint(p);p.setShader(null);
        c.translate(x,y);float scale=h/(shelf?142f:126f);c.scale(scale,scale);
        c.save();c.rotate(-25);
        for(int i=-9;i<10;i++){
            p.setColor(i%3==0?0x35ffffff:0x10ffffff);
            c.drawRect(-116,i*11,115,i*11+(i%3==0?1:7),p);
        }
        c.restore();
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.6f);p.setColor(0x75ffffff);
        for(int r=39;r<80;r+=13)c.drawCircle(0,0,r,p);
        p.setStyle(Paint.Style.FILL);p.setColor(0xff10142a);
        c.drawCircle(0,2,33,p);p.setColor(0xfffafcff);
        switch(game){
            case RACING:
                c.skew(-.24f,0);
                for(int i=0;i<4;i++)for(int j=0;j<4;j++)if((i+j)%2==0)c.drawRect(i*10-20,j*9-18,i*10-10,j*9-9,p);
                break;
            case INFINITE:
                c.drawPath(polygon(6,-27,-20,6,-4,5,-8,27,20,-6,3,-5),p);break;
            case VOLLEY:
                c.drawCircle(0,0,22,p);p.setColor(0xff10142a);p.setStrokeWidth(2);p.setStyle(Paint.Style.STROKE);
                for(int i=0;i<3;i++){
                    Path line=new Path();line.moveTo(0,0);line.quadTo(12,-5,11,-20);
                    line.moveTo(-8,-4);line.quadTo(5,-11,3,-22);c.drawPath(line,p);c.rotate(120);
                }break;
            case ZOTH:
                c.drawOval(-20,-21,20,14,p);c.drawRect(-12,9,12,20,p);
                p.setColor(0xff10142a);for(int i:new int[]{-1,1}){
                    c.drawCircle(9*i,-3,6,p);c.drawRect(i*4-1,13,i*4+1,21,p);
                }break;
            case MAZINGER:
                c.drawPath(polygon(-24,-16,0,-6,24,-16,18,6,0,23,-18,6),p);
                p.setColor(accent);c.drawPath(polygon(-9,-22,9,-22,0,-12),p);
                p.setColor(0xff10142a);c.drawPath(polygon(-17,-5,0,3,17,-5,0,14),p);break;
            case SAILOR:
                c.drawCircle(-2,0,21,p);p.setColor(0xff10142a);c.drawCircle(5,-6,18,p);
                p.setColor(accent);c.drawPath(polygon(10,-19,13,-9,23,-6,13,-3,10,8,7,-3,-3,-6,7,-9),p);break;
        }
        return b;
    }
}
