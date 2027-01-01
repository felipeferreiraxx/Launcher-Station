package app.launcherstation.mobile;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import java.io.FileOutputStream;

/** Exercises the actual Android View with a recording sink and a local backdrop, no disc. */
final class StationPadLab implements StationPad.Sink {
    private int mask,exits;
    private float x,y,scale;
    private StationPad pad;
    private void check(boolean ok,String what){
        if(!ok)throw new AssertionError(what+" mask="+mask+" stick="+x+","+y);
    }
    @Override public void buttons(int before,int after){check(before==mask,"previous");mask=after;}
    @Override public void stick(float x,float y){this.x=x;this.y=y;}
    private void event(int action,float... xy){
        int count=xy.length/2;
        MotionEvent.PointerProperties[] props=new MotionEvent.PointerProperties[count];
        MotionEvent.PointerCoords[] coords=new MotionEvent.PointerCoords[count];
        for(int i=0;i<count;i++){
            props[i]=new MotionEvent.PointerProperties();
            props[i].id=i+3;props[i].toolType=MotionEvent.TOOL_TYPE_FINGER;
            coords[i]=new MotionEvent.PointerCoords();
            coords[i].x=xy[i*2]*scale;coords[i].y=xy[i*2+1]*scale;
        }
        MotionEvent e=MotionEvent.obtain(1,2,action,count,props,coords,0,0,1,1,1,0,0,0);
        try{check(pad.dispatchTouchEvent(e),"event");}finally{e.recycle();}
    }
    private void capture(Context context,String name){
        Bitmap out=Bitmap.createBitmap(pad.getWidth(),pad.getHeight(),Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(out);
        c.drawColor(0xff142038);
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inScaled=false;
        Bitmap art=BitmapFactory.decodeResource(context.getResources(),R.drawable.horizon,opts);
        if(art!=null){
            c.drawBitmap(art,null,new Rect(0,0,c.getWidth(),c.getHeight()),null);
            art.recycle();
        }
        int mid=out.getPixel(out.getWidth()/2,out.getHeight()/2);
        pad.draw(c);
        check(mid==out.getPixel(out.getWidth()/2,out.getHeight()/2),"covered center");
        try(FileOutputStream stream=context.openFileOutput(name+".png",0)){
            check(out.compress(Bitmap.CompressFormat.PNG,100,stream),"png");
        }catch(java.io.IOException e){throw new AssertionError(e);}
        // A small preview of this synthetic test only, for checking the view in CI.
        if(android.os.Build.VERSION.SDK_INT==29){
            try(FileOutputStream stream=context.openFileOutput(name+".jpg",0)){
                check(out.compress(Bitmap.CompressFormat.JPEG,92,stream),"preview");
            }catch(java.io.IOException e){throw new AssertionError(e);}
        }
        out.recycle();
    }
    void run(Context context){
        int[] keys={19,20,21,22,109,108,99,100,97,96,102,0,0,103,0,105};
        for(int i=0;i<16;i++)check(StationPad.pspKey(i)==keys[i],"map "+i);
        for(int[] size:new int[][]{{640,360},{1280,720},{2400,1080},{1024,768}}){
            scale=size[1]/400f;
            float w=size[0]/scale;
            for(StationPad.Mode m:StationPad.Mode.values()){
                boolean psp=m==StationPad.Mode.PSP,race=m==StationPad.Mode.RACE;
                pad=new StationPad(context,m,this,()->exits++);
                pad.layout(0,0,size[0],size[1]);
                float[] xs={83,83,31,135,psp?w/2-48:37,psp?w/2+48:w-37,w-135,w-83,w-31,w-83,
                    psp?58:32,89,144,psp?w-58:w-32,w-89,psp?w-148:w-144};
                float[] ys={208,312,260,260,362,362,260,208,260,312,44,44,44,44,44,44};
                if(psp){ys[0]=137;ys[1]=195;ys[2]=ys[3]=166;}
                for(int i=0;i<16;i++){
                    if(psp&&keys[i]==0)continue;
                    event(0,xs[i],ys[i]);
                    check(mask==(race&&i!=2&&i!=3&&i!=9?0:1<<i),"tap "+m+" "+i);
                    event(1,xs[i],ys[i]);check(mask==0,"release");
                }
                if(!race){
                    event(0,62,ys[2]-22);check(mask==5,"diagonal");
                    event(2,104,ys[2]+22);check(mask==10,"slide");
                    event(3,0,0);check(mask==0,"cancel");
                }
                if(psp){
                    event(0,83,317);check(x==0&&y==0,"center");
                    event(2,83.1f,265);check(x==0&&y==-1,"vertical");
                    event(2,97,300);check(x>0&&y<0&&x*x+y*y<1,"partial diagonal");
                    event(2,170,317);check(x==1&&y==0&&mask==0,"axis");
                }
                else event(0,31,260);
                event(261,psp?170:31,psp?317:260,w-83,312);
                check(mask==(psp?512:516),"two pointers");
                if(size[0]==1280)capture(context,"pad-"+m);
                event(262,psp?170:31,psp?317:260,w-83,312);
                check(mask==(psp?0:4),"pointer up");
                pad.onWindowFocusChanged(false);check(mask==0&&x==0&&y==0,"focus lost");
                event(0,w/2+49,28);event(1,w/2+49,28);
                event(0,w-83,312);check(mask==0,"folded");event(1,w-83,312);
                event(0,w/2,28);event(1,w/2,28);
                event(0,w-83,312);check(mask==512,"visible");pad.clear();
                for(int round=0;round<100;round++){
                    event(0,w-83,312);check(mask==512,"pre-connect");
                    pad.physicalController(true);
                    check(mask==0&&x==0&&y==0&&pad.getVisibility()==android.view.View.INVISIBLE,"hidden and released");
                    MotionEvent tap=MotionEvent.obtain(1,2,0,(w-83)*scale,312*scale,0);
                    check(!pad.onTouchEvent(tap)&&mask==0,"no ghost touch");tap.recycle();
                    pad.physicalController(true);
                    pad.physicalController(false);
                    check(pad.getVisibility()==android.view.View.VISIBLE,"restored");
                }
                int before=exits;
                event(0,w/2-10,28);event(1,w/2-10,28);check(exits==before+1,"exit");
            }
        }
    }
}
