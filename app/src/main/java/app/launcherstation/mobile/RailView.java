package app.launcherstation.mobile;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.HorizontalScrollView;

/** Keep taps on the child views. Once intercepted, only this view drives scrollX. */
@SuppressLint("ViewConstructor")
final class RailView extends HorizontalScrollView {
    interface Host {
        int selection();
        int count();
        boolean reduced();
        void settle(int index);
        void preview(float at);
        void resetPreview();
    }
    private final Host host;
    private final int stride,slop,minFling,maxFling;
    private final RailDrag drag=new RailDrag();
    private VelocityTracker velocity;
    private ValueAnimator snap;
    private int pointer;
    private long lastTravel;
    private float lastX;
    private boolean tracking,interrupted;

    RailView(MainActivity activity,int step,Host host){
        super(activity);
        this.host=host;stride=step;
        ViewConfiguration config=ViewConfiguration.get(activity);
        slop=config.getScaledTouchSlop();
        minFling=config.getScaledMinimumFlingVelocity();
        maxFling=config.getScaledMaximumFlingVelocity();
        setSmoothScrollingEnabled(false);
    }
    private void stopSnap(){
        if(snap!=null){snap.cancel();snap=null;}
    }
    private void release(){
        if(velocity!=null){velocity.recycle();velocity=null;}
        tracking=false;
    }
    void dispose(){stopSnap();release();}
    @Override protected void onDetachedFromWindow(){dispose();super.onDetachedFromWindow();}
    boolean moving(){return tracking||(snap!=null&&snap.isRunning());}
    void align(int index,boolean animate){
        if(tracking)return;
        stopSnap();
        int goal=Rail.scroll(index,stride),from=getScrollX();
        if(goal==from)return;
        if(!animate||host.reduced()){scrollTo(goal,0);return;}
        snap=ValueAnimator.ofInt(from,goal);
        snap.setDuration(RailDrag.duration(goal-from,stride));
        snap.setInterpolator(new DecelerateInterpolator(1.5f));
        snap.addUpdateListener(v->scrollTo((int)v.getAnimatedValue(),0));
        snap.start();
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent event){
        return tracking&&(interrupted||drag.captured());
    }
    // Gaps between cards have no click action. Child views own click and long-click.
    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent event){return true;}
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN&&host.selection()>=0){
            interrupted=snap!=null&&snap.isRunning();
            dispose();
            tracking=true;
            pointer=event.getPointerId(0);
            velocity=VelocityTracker.obtain();
            lastTravel=event.getEventTime();lastX=event.getX();
            drag.begin(host.selection(),host.count(),stride,getScrollX(),event.getX(),event.getY(),slop);
        }
        if(!tracking)return super.dispatchTouchEvent(event);
        velocity.addMovement(event);
        int p=event.findPointerIndex(pointer);
        if(p<0||action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_CANCEL)drag.reject();
        else if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP){
            // A pause before release should stop momentum even with a stale velocity estimate.
            if(Math.abs(event.getX(p)-lastX)>=Math.max(1,slop/8)){
                lastTravel=event.getEventTime();lastX=event.getX(p);
            }
            drag.move(event.getX(p),event.getY(p));
            if(drag.active()){
                scrollTo(drag.scroll(),0);
                if(!host.reduced())host.preview(drag.position());
            }
        }
        boolean handled=super.dispatchTouchEvent(event);
        if(tracking&&(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP)){
            boolean commit=drag.active();
            boolean coast=commit&&event.getEventTime()-lastTravel<80;
            if(coast)velocity.computeCurrentVelocity(1000,maxFling);
            int index=commit?drag.destination(coast?-velocity.getXVelocity(pointer):0,minFling,host.reduced()):host.selection();
            release();
            if(commit&&index!=host.selection())host.settle(index);
            else if(host.selection()>=0){host.resetPreview();align(host.selection(),true);}
        }
        return handled;
    }
}
