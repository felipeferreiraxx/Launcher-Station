package app.launcherstation.mobile;

import android.content.ComponentName;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.LinearLayout;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import org.junit.Test;
import org.junit.After;
import org.robolectric.android.controller.ActivityController;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import static android.view.MotionEvent.*;
import static org.junit.Assert.*;

/** JVM tests. All timestamps and app entries are synthetic. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk={29,32,33,34,35})
@LooperMode(LooperMode.Mode.PAUSED)
public class TouchRailTest {
    private ActivityController<MainActivity> owner;
    private MainActivity activity;
    private RailView rail;
    private int x,y,step,slop,events,gestures;
    private long start;
    private enum Path { ONE, TWO, SHORT, VERTICAL, REVERSE, CANCEL }

    private void tick(int ms){
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }
    private int selected(){
        int index=-1;
        for(int i=0;i<activity.home.covers.size();i++){
            if(activity.home.covers.get(i).isSelected()){
                assertEquals("multiple selections",-1,index);
                index=i;
            }
        }
        assertTrue("no selection",index>=0);
        return index;
    }
    private void dispatch(MotionEvent event){
        try{
            assertTrue("unhandled action "+event.getAction(),activity.dispatchTouchEvent(event));
            events++;
        }finally{event.recycle();}
    }
    private void touch(int ms,int action,int dx,int dy){
        MotionEvent event=MotionEvent.obtain(start,start+ms,action,x-dx,y-dy,0);
        event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        dispatch(event);
    }
    private void begin(){
        View card=activity.home.covers.get(selected());
        int[] point=new int[2];
        card.getLocationInWindow(point);
        x=point[0]+card.getWidth()/2;
        y=point[1]+card.getHeight()/2;
        start=SystemClock.uptimeMillis()-380;
        touch(0,ACTION_DOWN,0,0);
        gestures++;
    }
    private void checkEnd(int goal){
        tick(425);
        assertTrue("left home",activity.atHome());
        assertEquals("target #"+gestures,goal,selected());
        assertEquals("scroll",Rail.scroll(goal,step),rail.getScrollX());
        assertTrue("ring "+goal,activity.home.railSettled());
    }
    private int inward(){return selected()<activity.home.covers.size()/2?1:-1;}
    private void path(Path mode,int direction){
        int at=selected();
        begin();
        int last=rail.getScrollX();
        int move=direction*(slop+(mode==Path.TWO?2*step:mode==Path.SHORT?step/6:step));
        int dy=0;
        if(mode==Path.VERTICAL){dy=slop*3;move=1;}
        for(int j=1;j<=8;j++){
            int n=mode==Path.REVERSE?2*Math.min(j,8-j):j;
            touch(j*25,ACTION_MOVE,move*n/8,dy*n/8);
            int now=rail.getScrollX();
            if(mode!=Path.REVERSE)assertTrue("wrong direction",(now-last)*direction>=0);
            assertTrue("jump",Math.abs(now-last)<=Math.abs(move)/4+1);
            last=now;
        }
        // Hold the final position so stale velocity cannot add another card.
        if(mode==Path.REVERSE)move=0;
        touch(330,ACTION_MOVE,move,dy);
        touch(350,mode==Path.CANCEL?ACTION_CANCEL:ACTION_UP,move,dy);
        int delta=mode==Path.ONE?1:mode==Path.TWO?2:0;
        checkEnd(Math.min(activity.home.covers.size()-1,Math.max(0,at+direction*delta)));
    }
    private void twoFingers(){
        int at=selected();
        begin();
        touch(30,ACTION_MOVE,step,0);
        PointerProperties[] pp={new PointerProperties(),new PointerProperties()};
        PointerCoords[] pc={new PointerCoords(),new PointerCoords()};
        for(int i=0;i<2;i++){
            pp[i].id=i;pp[i].toolType=TOOL_TYPE_FINGER;
            pc[i].x=x-step+i*70;pc[i].y=y;
        }
        for(int action:new int[]{ACTION_POINTER_DOWN,ACTION_POINTER_UP}){
            dispatch(MotionEvent.obtain(start,start+45,action|(1<<ACTION_POINTER_INDEX_SHIFT),
                2,pp,pc,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0));
        }
        touch(75,ACTION_UP,step,0);
        checkEnd(at);
    }
    private void interruptAndTap(boolean reduced){
        int at=selected();
        begin();
        touch(15,ACTION_MOVE,step/3+slop,0);
        touch(35,ACTION_UP,step/2+slop+1,0);
        int dest=selected();
        assertTrue(dest>at&&dest<=at+2);
        if(!reduced){
            assertTrue("expected a running snap",rail.moving());
            tick(32);
            int frozen=rail.getScrollX();
            begin();
            tick(80);
            assertEquals(frozen,rail.getScrollX());
            touch(115,ACTION_CANCEL,0,0);
        }
        checkEnd(dest);
        final int[] clicks={0};
        activity.home.covers.get(dest).setOnClickListener(v->clicks[0]++);
        begin();
        touch(80,ACTION_UP,1,0);
        tick(160);
        assertEquals(1,clicks[0]);
        checkEnd(dest);
        for(int j=0;j<8;j++){
            int direction=inward(),base=selected();
            begin();
            touch(12,ACTION_MOVE,direction*(slop+step/4),0);
            touch(25,ACTION_UP,direction*(slop+step/3),0);
            int expected=selected();
            if(reduced)assertEquals(base,expected);
            else assertTrue("flick",direction*(expected-base)>=1&&direction*(expected-base)<=2);
            checkEnd(expected);
        }
        assertEquals("unintended click",1,clicks[0]);
    }
    private void suite(int count){
        owner=Robolectric.buildActivity(MainActivity.class).create(new Bundle()).start().resume().visible();
        activity=owner.get();
        tick(800);
        activity.loaded=true;
        activity.games.clear();
        for(int i=0;i<count;i++){
            String name="local.synthetic.fixture"+i;
            MainActivity.Entry entry=new MainActivity.Entry(name,"Test "+i,new ComponentName(name,name+".Game"));
            activity.games.add(entry);
            activity.all.add(entry);
        }
        activity.selected=count==0?"":activity.games.get(1).id;
        activity.home.refresh();
        tick(800);
        assertTrue(activity.atHome());
        assertTrue(activity.home.railSettled());
        for(int tv=0;tv<2;tv++)for(int reduce=0;reduce<2;reduce++){
            activity.controls.put("",InputRules.Option.TV,tv);
            activity.controls.put("",InputRules.Option.REDUCE,reduce);
            activity.home.refresh();
            tick(500);
            assertEquals(Rail.size(count),activity.home.covers.size());
            View first=activity.home.covers.get(0);
            rail=(RailView)first.getParent().getParent();
            slop=ViewConfiguration.get(activity).getScaledTouchSlop();
            step=first.getWidth()+((LinearLayout.LayoutParams)first.getLayoutParams()).rightMargin;
            for(int k=0;k<2;k++)for(Path mode:Path.values())path(mode,inward());
            twoFingers();
            for(int dir:new int[]{1,-1})for(int j=0;j<(count==0?5:15);j++)path(Path.TWO,dir);
            for(int j=0;j<3;j++)path(Path.ONE,1);
            interruptAndTap(reduce!=0);
        }
        System.out.printf("PASS sdk=%d %dx%d games=%d gestures=%d events=%d%n",Build.VERSION.SDK_INT,
            activity.home.getWidth(),activity.home.getHeight(),count,gestures,events);
    }
    @Test @Config(qualifiers="w800dp-h360dp-land-xxhdpi")
    public void packageRefreshDuringDrag(){
        owner=Robolectric.buildActivity(MainActivity.class).create(new Bundle()).start().resume().visible();
        activity=owner.get();
        tick(800);
        activity.loaded=true;
        activity.all.clear();
        activity.games.clear();
        activity.selected="";
        activity.home.refresh();
        tick(800);
        View first=activity.home.covers.get(0);
        rail=(RailView)first.getParent().getParent();
        step=first.getWidth()+((LinearLayout.LayoutParams)first.getLayoutParams()).rightMargin;
        slop=ViewConfiguration.get(activity).getScaledTouchSlop();
        int ticket=++activity.revision;
        begin();
        touch(40,ACTION_MOVE,slop+step,0);
        ArrayList<MainActivity.Entry> entries=new ArrayList<>();
        String id="local.synthetic.newgame";
        entries.add(new MainActivity.Entry(id,"New",new ComponentName(id,id+".Main")));
        HashSet<String> games=new HashSet<>();
        games.add(id);
        activity.applyScan(ticket,entries,games,false,true,false);
        tick(160);
        assertTrue("old track detached during drag",rail.isAttachedToWindow());
        assertTrue("model changed during drag",activity.games.isEmpty());
        touch(220,ACTION_UP,slop+step,0);
        tick(800);
        assertEquals(1,activity.games.size());
        assertEquals(Rail.Tool.LIBRARY,activity.home.selectedTool());
        assertTrue(activity.home.railSettled());
        View card=activity.home.covers.get(2);
        MainActivity.Entry original=activity.games.get(0);
        entries.set(0,new MainActivity.Entry(id,"New",new ComponentName(id,id+".Main")));
        activity.applyScan(++activity.revision,entries,games,false,true,false);
        assertSame(original,activity.current());
        assertSame(card,activity.home.covers.get(2));
        activity.applyScan(ticket,new ArrayList<>(),new HashSet<>(),false,true,false);
        assertSame("obsolete ticket",original,activity.current());
        // A full rescan must preserve the shortcut even when the game still exists.
        activity.applyScan(++activity.revision,entries,games,false,false,false);
        tick(800);
        assertEquals(Rail.Tool.LIBRARY,activity.home.selectedTool());
        assertTrue(activity.home.railSettled());
        // An explicit import, by contrast, selects the newly requested game.
        String added="local.synthetic.imported";
        entries.add(new MainActivity.Entry(added,"Added",new ComponentName(added,added+".Main")));
        games.add(added);
        activity.selected=added;
        activity.applyScan(++activity.revision,entries,games,false,false,false);
        tick(800);
        assertEquals(added,activity.current().id);
        assertEquals(Rail.position(activity.games.indexOf(activity.current())),selected());
        assertTrue(activity.home.railSettled());
    }
    @After public void closeActivity(){
        if(owner!=null)owner.pause().stop().destroy();
    }
    @Test @Config(qualifiers="w800dp-h360dp-land-xxhdpi")
    public void emptyLibrary(){suite(0);}
    @Test @Config(qualifiers="w854dp-h480dp-land-hdpi")
    public void eighteenGames(){suite(18);}
}
