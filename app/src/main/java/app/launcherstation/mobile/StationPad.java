package app.launcherstation.mobile;

import android.annotation.SuppressLint;
import android.content.Context;
import android.hardware.input.InputManager;
import android.view.InputDevice;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import static android.view.KeyEvent.*;

/** Screen controls shared by the two internal players. Coordinates are in 400-high landscape units. */
@SuppressLint({"ViewConstructor","ClickableViewAccessibility"})
public final class StationPad extends View {
    public enum Mode { PSP, PS2, RACE }
    public interface Sink {
        void buttons(int before, int after);
        default void stick(float x,float y) {}
    }
    private final Sink sink;
    private final Runnable leave;
    private final Mode mode;
    // Same order as Play!'s digital buttons, starting at 4. Bit 15 doubles as PSP fast-forward.
    private static final int[] PSP_KEYS = { KEYCODE_DPAD_UP,KEYCODE_DPAD_DOWN,KEYCODE_DPAD_LEFT,KEYCODE_DPAD_RIGHT,
        KEYCODE_BUTTON_SELECT,KEYCODE_BUTTON_START,KEYCODE_BUTTON_X,KEYCODE_BUTTON_Y,KEYCODE_BUTTON_B,KEYCODE_BUTTON_A,
        KEYCODE_BUTTON_L1,0,0,KEYCODE_BUTTON_R1,0,KEYCODE_BUTTON_R2 };
    public static int pspKey(int i){ return PSP_KEYS[i]; }
    private static final int[] ACCENT={0xffffaace,0xff76ffda,0xffff907e,0xff8ccbff};
    private static final String[] CAPS={"L1","L2","L3","R1","R2","R3"};
    private static final int WHITE=0xfff3f9ff, SKY=0xff9de5ff;
    private static final float[] POS_X={83,83,31,135,37,-37,-135,-83,-31,-83,32,89,144,-32,-89,-144};
    private static final float[] POS_Y={208,312,260,260,362,362,260,208,260,312,44,44,44,44,44,44};
    private static final int NO_ID=-1;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path petal=new Path(), triangle=new Path(), chevron=new Path(), eye=new Path();
    private final Shader glass=new LinearGradient(0,-23,0,23,0x8a283c54,0xa4071125,Shader.TileMode.CLAMP);
    private final Shader lit=new LinearGradient(0,-22,0,22,0xee438ad0,0xe0154781,Shader.TileMode.CLAMP);
    private final float[] x=new float[16],y=POS_Y.clone();
    private int visible,down,stickId=NO_ID,menuId=NO_ID,menuKey;
    private float unit,width,ax,ay;
    private boolean folded,hardware;
    private InputManager devices;
    private final InputManager.InputDeviceListener observer=new InputManager.InputDeviceListener(){
        public void onInputDeviceAdded(int id){refreshDevices();}
        public void onInputDeviceChanged(int id){refreshDevices();}
        public void onInputDeviceRemoved(int id){refreshDevices();}
    };
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        devices=getContext().getSystemService(InputManager.class);
        if(devices!=null)devices.registerInputDeviceListener(observer,getHandler());
        refreshDevices();
    }
    private void refreshDevices(){
        boolean connected=false;
        if(devices!=null)for(int id:devices.getInputDeviceIds()){
            InputDevice d=devices.getInputDevice(id);
            if(d!=null&&!d.isVirtual()&&PadRules.direct(d.getSources())){connected=true;break;}
        }
        physicalController(connected);
    }
    void physicalController(boolean connected){
        if(hardware==connected)return;
        clear();
        hardware=connected;
        if(!hardware)folded=false;
        setVisibility(hardware?INVISIBLE:VISIBLE);
        setImportantForAccessibility(hardware?IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS:IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }
    private final float stickX=83,stickY=317;

    public StationPad(Context context, Mode mode, Sink sink, Runnable leave){
        super(context);
        this.mode=mode;this.sink=sink;this.leave=leave;
        setFocusable(false);
        setContentDescription("Controle virtual de "+(mode==Mode.PSP?"PSP":"PS2"));
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));p.setTextAlign(Paint.Align.CENTER);
        // Tapered inner ends leave a cross-shaped gutter at the pivot.
        petal.moveTo(-19,-40);petal.quadTo(-19,-46,-12,-46);petal.lineTo(12,-46);
        petal.quadTo(19,-46,19,-40);petal.lineTo(19,-26);
        petal.quadTo(19,-22,16,-20);petal.lineTo(4,-9);petal.quadTo(0,-6,-4,-9);
        petal.lineTo(-16,-20);petal.quadTo(-19,-22,-19,-26);petal.close();
        triangle.moveTo(0,-11);triangle.lineTo(11,8);triangle.lineTo(-11,8);triangle.close();
        chevron.moveTo(-6,-27);chevron.lineTo(0,-33);chevron.lineTo(6,-27);
        eye.moveTo(-10,0);eye.quadTo(0,-12.5f,10,0);eye.quadTo(0,12.5f,-10,0);eye.close();
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        clear();
        unit=Math.min(h/400f,w/480f);
        if(unit<=0)return;
        width=w/unit;
        visible=mode==Mode.RACE ? (1<<2)|(1<<3)|(1<<9) : 0xffff;
        for(int i=0;i<16;i++)x[i]=POS_X[i]+(POS_X[i]<0?width:0);
        if(mode==Mode.PSP){
            visible=0;
            for(int i=0;i<16;i++)if(PSP_KEYS[i]!=0)visible|=1<<i;
            x[10]=58;x[13]=width-58;
            x[4]=width/2-48;x[5]=width/2+48;x[15]=width-148;
        }
        if(mode!=Mode.RACE){
            float cy=mode==Mode.PSP?166:260;
            x[2]=54;x[3]=112;
            y[0]=cy-29;y[1]=cy+29;y[2]=y[3]=cy;
        }
    }
    private void fill(int color){p.setStyle(Paint.Style.FILL);p.setColor(color);}
    private void line(int color,float stroke){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(stroke);p.setColor(color);}
    private void caption(Canvas c,String label,float size,float cx,float cy){
        p.setTextSize(size);c.drawText(label,cx,cy-(p.ascent()+p.descent())*.5f,p);
    }
    private boolean pressed(int i){return (down&(1<<i))!=0;}
    private void cap(Canvas c,float a,float b,float radius,boolean active){
        if(active){
            line(0x6a7edbff,3);c.drawRoundRect(-a-2,-b-2,a+2,b+2,radius+2,radius+2,p);
        }
        fill(WHITE);p.setShader(active?lit:glass);
        c.drawRoundRect(-a,-b,a,b,radius,radius,p);p.setShader(null);
        line(active?WHITE:0x95e2f3ff,active?1.6f:1.05f);c.drawRoundRect(-a,-b,a,b,radius,radius,p);
    }
    private void face(Canvas c,int which,boolean active){
        int accent=ACCENT[which];
        if(active){line((accent&0xffffff)|0x87000000,3);c.drawCircle(0,0,25,p);}
        cap(c,22,22,22,active);
        line(active?WHITE:accent,active?3.2f:2.6f);
        switch(which){
            case 0:c.drawRoundRect(-8.3f,-8.3f,8.3f,8.3f,1.3f,1.3f,p);break;
            case 1:c.drawPath(triangle,p);break;
            case 2:c.drawCircle(0,0,9.8f,p);break;
            case 3:c.drawLine(-7.5f,-7.5f,7.5f,7.5f,p);c.drawLine(-7.5f,7.5f,7.5f,-7.5f,p);break;
            default:break;
        }
    }
    private void direction(Canvas c,int i){
        boolean active=pressed(i);
        c.save();c.translate(83,y[2]);c.rotate(i==0?0:i==1?180:i==2?-90:90);
        fill(active?0xdf286fb2:0x990d1d34);c.drawPath(petal,p);
        line(active?SKY:0x99deefff,active?1.9f:1.1f);c.drawPath(petal,p);
        line(WHITE,2.6f);c.drawPath(chevron,p);c.restore();
    }
    private void stick(Canvas c){
        c.save();c.translate(stickX,stickY);
        fill(0x69091426);c.drawCircle(0,0,49,p);
        line(stickId<0?0x80dcefff:SKY,1.2f);c.drawCircle(0,0,49,p);
        for(int i=0;i<4;i++){c.drawLine(0,-45,0,-40,p);c.rotate(90);}
        c.translate(ax*25,ay*25);
        cap(c,24,24,24,stickId>=0);
        line(0x61e3f6ff,1);c.drawCircle(0,0,19,p);
        fill(0xbde1f6ff);c.drawCircle(0,0,3,p);c.restore();
    }
    private void toolbar(Canvas c){
        c.save();c.translate(width/2,28);
        if(!folded){
            cap(c,72,15,15,menuId>=0&&menuKey==1);
            line(0x60cce5ff,1);c.drawLine(27,-8,27,8,p);
            line(WHITE,1.9f);c.drawLine(-55,0,-50,-5,p);c.drawLine(-55,0,-50,5,p);
            fill(WHITE);caption(c,"Station",12,-15,0);c.translate(49,0);
        }else cap(c,21,15,15,false);
        line(menuKey==2?SKY:WHITE,1.5f);c.drawPath(eye,p);c.drawCircle(0,0,2.6f,p);
        if(!folded)c.drawLine(-8,-7,8,7,p);
        c.restore();
    }
    @Override protected void onDraw(Canvas c){
        if(hardware||unit<=0)return;
        c.save();c.scale(unit,unit);
        toolbar(c);
        if(!folded){
            if(mode==Mode.PSP)stick(c);
            for(int i=0;i<16;i++){
                if((visible&(1<<i))==0)continue;
                if(i<4&&mode!=Mode.RACE){direction(c,i);continue;}
                c.save();c.translate(x[i],y[i]);
                boolean active=pressed(i);
                if(i>=6&&i<=9)face(c,i-6,active);
                else if(i<4){
                    cap(c,24,22,11,active);c.rotate(i==2?-90:90);c.translate(0,30);
                    line(WHITE,2.6f);c.drawPath(chevron,p);
                }else if(i<=5){
                    cap(c,mode==Mode.PSP?35:29,13,13,active);
                    fill(WHITE);caption(c,i==4?"SELECT":"START",10.4f,0,0);
                }else if(i==15&&mode==Mode.PSP){
                    cap(c,22,16,16,active);line(WHITE,2);c.translate(-4,0);
                    for(int k=0;k<2;k++){c.drawLine(-3,-5,2,0,p);c.drawLine(2,0,-3,5,p);c.translate(8,0);}
                }else{
                    boolean psp=mode==Mode.PSP;
                    cap(c,psp?37:24,17,10,active);
                    fill(active?SKY:WHITE);caption(c,psp?(i==10?"L":"R"):CAPS[i-10],14,0,0);
                }
                c.restore();
            }
        }
        c.restore();
    }
    private int toolbarHit(float px,float py){
        float dx=px-width/2;
        if(Math.abs(py-28)>22)return 0;
        if(folded)return Math.abs(dx)<=26?2:0;
        return dx<-76||dx>76?0:dx<27?1:2;
    }
    private int hit(float px,float py){
        if(mode!=Mode.RACE){
            float dx=px-83,dy=py-y[2];
            float d=dx*dx+dy*dy;
            if(d<78*78){
                if(d<36)return 0;
                int bits=0;
                if(Math.abs(dx)>.43f*Math.abs(dy))bits|=dx<0?4:8;
                if(Math.abs(dy)>.43f*Math.abs(dx))bits|=dy<0?1:2;
                return bits;
            }
        }
        for(int i=mode==Mode.RACE?2:4;i<16;i++){
            if((visible&(1<<i))==0)continue;
            float dx=Math.abs(px-x[i]),dy=Math.abs(py-y[i]);
            if(i==4||i==5){
                if(dx<=(mode==Mode.PSP?40:33)&&dy<=24)return 1<<i;
            }else if(i>=10){
                if(dx<=(mode==Mode.PSP&&i!=15?42:26)&&dy<=26)return 1<<i;
            }else if(dx*dx+dy*dy<=26*26)return 1<<i;
        }
        return 0;
    }
    private void apply(int next,float sx,float sy){
        if(next!=down){sink.buttons(down,next);down=next;invalidate();}
        if(sx!=ax||sy!=ay){ax=sx;ay=sy;sink.stick(ax,ay);invalidate();}
    }
    public void clear(){
        menuId=stickId=NO_ID;menuKey=0;apply(0,0,0);invalidate();
    }
    @Override public void onWindowFocusChanged(boolean focus){
        if(!focus)clear();else refreshDevices();
        super.onWindowFocusChanged(focus);
    }
    @Override protected void onDetachedFromWindow(){
        if(devices!=null)devices.unregisterInputDeviceListener(observer);
        devices=null;clear();super.onDetachedFromWindow();
    }
    @Override public boolean performClick(){super.performClick();return true;}
    @Override public boolean onTouchEvent(MotionEvent e){
        if(hardware||unit<=0)return false;
        int a=e.getActionMasked(),index=e.getActionIndex();
        if(a==MotionEvent.ACTION_CANCEL){clear();return true;}
        boolean up=a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_POINTER_UP;
        if(a==MotionEvent.ACTION_DOWN||a==MotionEvent.ACTION_POINTER_DOWN){
            int id=e.getPointerId(index);
            float px=e.getX(index)/unit,py=e.getY(index)/unit;
            int menu=toolbarHit(px,py);
            if(menu!=0&&menuId<0){
                menuId=id;menuKey=menu;invalidate();
            }else if(!folded&&mode==Mode.PSP&&stickId<0&&Math.hypot(px-stickX,py-stickY)<=58){
                stickId=id;invalidate();
            }
        }
        if(up){
            int id=e.getPointerId(index);
            if(id==stickId){stickId=NO_ID;invalidate();}
            if(id==menuId){
                int item=toolbarHit(e.getX(index)/unit,e.getY(index)/unit);
                boolean clicked=item==menuKey;
                menuId=NO_ID;menuKey=0;invalidate();
                if(clicked){
                    clear();performClick();
                    if(item==1)leave.run();else folded=!folded;
                    return true;
                }
            }
        }
        if(folded)return true;
        int next=0;float sx=0,sy=0;
        for(int j=0;j<e.getPointerCount();j++){
            if(up&&j==index)continue;
            int id=e.getPointerId(j);
            if(id==menuId)continue;
            float px=e.getX(j)/unit,py=e.getY(j)/unit;
            if(id==stickId){
                float dx=px-stickX,dy=py-stickY;
                // Fractional positions from scaled MotionEvents must not deflect a straight stroke.
                if(Math.abs(dx)<.5f)dx=0f;
                if(Math.abs(dy)<.5f)dy=0f;
                float norm=Math.max(36f,(float)Math.hypot(dx,dy));
                sx=dx/norm;sy=dy/norm;
            }else next|=hit(px,py);
        }
        apply(next,sx,sy);return true;
    }
}
