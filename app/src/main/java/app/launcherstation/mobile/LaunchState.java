package app.launcherstation.mobile;

/**
 * Main thread only. Each launch owns a fresh ticket, even for the same game.
 * The animation and document check can finish in either order.
 */
final class LaunchState {
    private Object active;
    private boolean elapsed,ready,sent;
    static int duration(int choice,boolean reduced,boolean animators){
        if(reduced||!animators||choice==0)return 0;
        return choice==2?2600:1450;
    }
    Object begin(boolean animated){
        if(busy())return null;
        active=new Object();elapsed=!animated;ready=false;sent=false;
        return active;
    }
    boolean busy(){return active!=null;}
    boolean owns(Object ticket){return busy()&&ticket==active;}
    boolean waiting(){return busy()&&!sent;}
    boolean launched(){return busy()&&sent;}
    void finishIntro(Object ticket){if(owns(ticket))elapsed=true;}
    void prepared(Object ticket){if(owns(ticket))ready=true;}
    boolean claim(Object ticket){
        if(!owns(ticket)||!elapsed||!ready||sent)return false;
        sent=true;return true;
    }
    void reset(){active=null;ready=elapsed=sent=false;}
}
