package app.launcherstation.mobile;
import android.graphics.*;
import android.view.View;

/** Original dusk landscape, drawn once per size. No network artwork. */
@android.annotation.SuppressLint("ViewConstructor")
final class PspLandscape extends View {
    private Bitmap art;
    PspLandscape(MainActivity host){super(host);}
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        if(w>0&&h>0)art=drawScene(Math.min(w,1500),Math.min(h,640),false);
    }
    @Override protected void onDraw(Canvas c){
        if(art==null)return;
        c.scale(getWidth()/(float)art.getWidth(),getHeight()/(float)art.getHeight());
        c.drawBitmap(art,0,0,null);
    }
    static Bitmap drawScene(int w,int h,boolean square){return drawScene(w,h,square,false);}
    static Bitmap drawScene(int w,int h,boolean square,boolean demo){return drawScene(w,h,square,demo?"OLYMPUS • DEMO":"GHOST OF SPARTA");}
    static Bitmap drawScene(int w,int h,boolean square,String subtitle){
        Bitmap out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(out);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        float k=h/300f;c.scale(k,k);float right=w/k;
        float x=right-(square?155:Math.min(207,right*.23f));
        p.setShader(new LinearGradient(0,0,0,300,new int[]{0xff250d21,0xffa03334,0xfff5a059,0xff531a24},new float[]{0,.37f,.69f,1},Shader.TileMode.CLAMP));c.drawPaint(p);
        p.setShader(new RadialGradient(x,128,152,new int[]{0xfffff7cb,0xfffeb75f,0x00ee3031},null,Shader.TileMode.CLAMP));
        c.drawCircle(x,128,152,p);p.setShader(null);
        p.setColor(0xffffe6aa);c.drawCircle(x,128,79,p);
        java.util.Random r=new java.util.Random(69);
        for(int i=0;i<44;i++){
            float y=r.nextFloat()*161,z=x+r.nextFloat()*580-300;
            p.setColor(i%2==0?0x28ffaf64:0x37290023);c.drawOval(z,y,z+25+r.nextFloat()*175,y+1+r.nextFloat()*5,p);
        }
        for(int i=0;i<3;i++){
            p.setColor(new int[]{0xffb14937,0xff692132,0xff340f20}[i]);Path b=new Path();b.moveTo(0,300);
            for(int u=0;u<=right+7;u+=7)b.lineTo(u,177+i*26+(float)Math.cos((u-x)/48+i)*23-r.nextInt(13));
            b.lineTo(right,300);b.close();c.drawPath(b,p);
        }
        c.translate(x,0);
        p.setColor(0xff230f19);Path cliff=new Path();cliff.moveTo(-207,300);
        for(int i=-207;i<=203;i+=5)cliff.lineTo(i,195+Math.max(0,Math.abs(i)-80)*.72f+r.nextInt(10));
        cliff.lineTo(204,300);cliff.close();c.drawPath(cliff,p);
        for(int i=0;i<4;i++)c.drawRect(-75-i*6,179+i*6,75+i*6,185+i*6,p);
        for(int i=0;i<7;i++){
            int pos=i*22-66;
            c.drawRect(pos-5,107,pos+5,180,p);c.drawRect(pos-7,108,pos+7,115,p);c.drawRect(pos-7,174,pos+7,180,p);
            p.setColor(0xff693029);c.drawRect(pos-4,116,pos-2,174,p);p.setColor(0xff230f19);
        }
        c.drawRect(-78,99,78,110,p);
        Path roof=new Path();roof.moveTo(-85,99);roof.lineTo(0,70);roof.lineTo(85,99);roof.close();c.drawPath(roof,p);
        p.setColor(0xff903929);c.drawRect(-75,101,75,103,p);
        p.setColor(0xff170c18);
        for(int q:new int[]{-1,1}){
            c.save();c.scale(q,1);c.rotate(q*3,137,270);c.drawRect(118,-8,146,274,p);
            for(int i=0;i<5;i++)c.drawRect(117-i*3,229+i*10,147+i*3,239+i*10,p);
            p.setColor(0xff491621);c.drawRect(119,0,123,229,p);p.setColor(0xff170c18);c.restore();
        }
        c.translate(-x,0);
        if(!square){
            p.setShader(new LinearGradient(0,0,right,0,new int[]{0xff130f1a,0xfa23101f,0x00a62221},new float[]{0,.33f,.76f},Shader.TileMode.CLAMP));c.drawPaint(p);
        }
        p.setShader(new LinearGradient(0,176,0,300,0x00170919,0xff0c0914,Shader.TileMode.CLAMP));c.drawPaint(p);p.setShader(null);
        for(int i=0;i<64;i++){p.setColor(0xbef6ac62);c.drawCircle(x+r.nextFloat()*500-250,180+r.nextFloat()*120,.3f+r.nextFloat(),p);}
        if(square){p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(30);p.setColor(0xffffebc1);
            c.drawText("GOD OF WAR",150,247,p);p.setTextSize(14);p.setLetterSpacing(.18f);c.drawText(subtitle,150,272,p);}
        return out;
    }
}
