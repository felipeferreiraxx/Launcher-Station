package app.launcherstation.mobile;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
import static app.launcherstation.mobile.Rail.Tool;

/** Small vector tiles. Curves and gradients are specified in a 100-unit square. */
@android.annotation.SuppressLint("ViewConstructor")
final class StationTile extends View {
    private final Drawable symbol;
    private final Tool type;
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Shader wash,light;
    private final Path gleam=new Path();
    private final Path arc=new Path();
    private final Matrix rotation=new Matrix();
    StationTile(MainActivity h,Tool type){
        super(h);this.type=type;
        int id,start,end,shine;
        switch(type){
            case STORE: id=R.drawable.ic_bag;start=0xff019ce7;end=0xff0061b5;shine=0x604dcfff;break;
            case WELCOME:id=R.drawable.ic_brand;start=0xff1533bc;end=0xff030f2e;shine=0xaa41baff;break;
            case LIBRARY:id=R.drawable.ic_library;start=0xff4b5361;end=0xff151821;shine=0x3194c2de;break;
            case FAVORITES:id=R.drawable.ic_heart_on;start=0xffbd3f75;end=0xff41183a;shine=0x80ff9968;break;
            case ADD:id=R.drawable.ic_add;start=0xff3066be;end=0xff102c64;shine=0x904db4ff;break;
            case ACCESSORIES:id=R.drawable.ic_pad;start=0xff475168;end=0xff090d1e;shine=0x556b7a9a;break;
            case SOUND:id=R.drawable.ic_volume;start=0xff6c57d0;end=0xff241442;shine=0x779ba8ff;break;
            default:id=R.drawable.ic_search;start=0xff148292;end=0xff102738;shine=0x7052e0ed;
        }
        symbol=h.getDrawable(id).mutate();
        int pad=type==Tool.WELCOME?21:type==Tool.ACCESSORIES?19:25;
        int vertical=type==Tool.WELCOME?pad+4:pad;
        symbol.setBounds(pad,vertical,100-pad,100-vertical);
        if(type!=Tool.WELCOME)symbol.setTint(0xfff5fbff);
        wash=new LinearGradient(28,0,70,110,start,end,Shader.TileMode.CLAMP);
        light=new RadialGradient(18,-4,82,shine,shine&0xffffff,Shader.TileMode.CLAMP);
        gleam.moveTo(0,75);gleam.cubicTo(32,96,81,38,100,42);gleam.lineTo(100,105);gleam.lineTo(0,105);gleam.close();
        arc.addOval(-16,9,116,91,Path.Direction.CW);rotation.setRotate(-32,50,50);arc.transform(rotation);
    }
    @Override protected void onDraw(Canvas c){
        c.save();c.scale(getWidth()*.01f,getHeight()*.01f);
        ink.setStyle(Paint.Style.FILL);ink.setShader(wash);ink.setAlpha(255);c.drawRect(0,0,100,100,ink);
        ink.setShader(light);c.drawRect(0,0,100,100,ink);
        ink.setShader(null);ink.setColor(0x16000c34);
        c.drawPath(gleam,ink);
        if(type==Tool.WELCOME){
            ink.setStyle(Paint.Style.STROKE);
            for(int i=0;i<9;i++){
                c.save();c.rotate(i*3,50,50);ink.setColor((72-i*7)<<24|0x77ceff);
                ink.setStrokeWidth(.8f);c.drawPath(arc,ink);c.restore();
            }
            ink.setStyle(Paint.Style.FILL);
            for(int i=0;i<51;i++){
                ink.setColor(((37*i%173)+48)<<24|0xbcdeff);
                c.drawCircle(i*43%101,i*i*17%103,.4f+(i%4)*.15f,ink);
            }
        }else if(type==Tool.STORE){
            ink.setColor(0x22ffffff);c.drawCircle(30,113,45,ink);
        }
        symbol.draw(c);c.restore();
    }
}
