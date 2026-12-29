package app.launcherstation.mobile;

/** One drag in rail coordinates. Velocities are in pixels/second, positive towards later cards. */
final class RailDrag {
    private int stride, last, slop, origin;
    private float downX, downY, anchor, position;
    private boolean dragging, rejected;

    void begin(int selected,int size,int step,int scroll,float x,float y,int threshold){
        origin=selected;last=size-1;stride=step;slop=threshold;
        // Store and Welcome share scroll zero, but remain separate stops.
        anchor=position=selected==0?0:1+scroll/(float)stride;
        downX=x;downY=y;dragging=false;rejected=false;
    }
    void reject(){rejected=true;}
    boolean captured(){return dragging||rejected;}
    boolean active(){return dragging&&!rejected;}
    void move(float x,float y){
        if(rejected)return;
        float dx=downX-x,dy=downY-y;
        if(!dragging){
            if(Math.max(Math.abs(dx),Math.abs(dy))<=slop)return;
            if(Math.abs(dx)<=Math.abs(dy)){reject();return;}
            dragging=true;
            downX-=Math.copySign(slop,dx);
            dx=downX-x;
        }
        float raw=anchor+dx/stride;
        position=Math.max(0,Math.min(last,raw));
        // Reverse immediately after hitting an edge, without unwinding overshoot.
        if(position!=raw){anchor=position;downX=x;}
    }
    float position(){return position;}
    int scroll(){return Math.round(Math.max(0,position-1)*stride);}
    int destination(float velocity,int minFling,boolean reduced){
        if(!active())return origin;
        float speed=velocity/stride;
        float extra=0;
        if(!reduced&&Math.abs(velocity)>=minFling&&Math.abs(speed)>=1.5f){
            extra=Math.copySign(Math.min(1.5f,Math.max(.5f,Math.abs(speed)*.085f)),speed);
        }
        float target=position+extra;
        int stop=extra<0?(int)Math.ceil(target-.5f):Math.round(target);
        return Math.max(0,Math.min(last,stop));
    }
    static int duration(int distance,int stride){
        return Math.min(310,115+Math.round(95f*Math.abs(distance)/stride));
    }
}
