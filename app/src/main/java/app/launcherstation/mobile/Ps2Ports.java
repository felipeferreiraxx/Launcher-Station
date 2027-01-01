package app.launcherstation.mobile;

/** Play! exposes 4 axes + 16 digital controls for each patched virtual port. */
final class Ps2Ports {
    private Ps2Ports(){}
    static int port(Seats seats,int device,boolean duo){
        int p=seats.index(device);
        return p==1&&!duo?-1:p;
    }
    static int axis(int port,int index){
        if(port<0||port>1||index<0||index>=4)throw new IllegalArgumentException();
        return port*20+index;
    }
    static int button(int port,int index){
        if(port<0||port>1||index<0||index>=16)throw new IllegalArgumentException();
        return port*20+4+index;
    }
    static float value(float v){return !Float.isFinite(v)||Math.abs(v)<=.16f?0f:Math.max(-1f,Math.min(1f,v));}
    static int mask(int[] map,int raw){
        int result=0;
        for(int i=0;i<16;i++)if((raw&(1<<i))!=0)result|=1<<map[i];
        return result;
    }
}
