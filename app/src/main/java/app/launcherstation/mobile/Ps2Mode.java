package app.launcherstation.mobile;

import java.util.Locale;

/** Profiles are fixed for a session. Game logic, both inputs and audio stay active. */
enum Ps2Mode {
    ORIGINAL("Original",100,0),
    LIGHT("Leve",75,640),
    LOW("Mais leve",60,480),
    COMPAT("Estável",100,640);

    final String label;
    final int percent,maxWidth;
    Ps2Mode(String s,int ratio,int limit){label=s;percent=ratio;maxWidth=limit;}
    static Ps2Mode forModel(String name){
        String id=name==null?"":name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
        return id.contains("motog34")?COMPAT:ORIGINAL;
    }
    static Ps2Mode resolve(int index){
        return index==1?LIGHT:index==2?LOW:index==3?COMPAT:ORIGINAL;
    }
    int width(int w,int h){
        int cap=maxWidth==0?w:Math.min(w,maxWidth);
        return 4*Math.min(cap/4,h/3);
    }
    boolean readback(boolean vulkan){return this!=LOW||!vulkan;}
    static int hz(int frames,long ms){
        if(frames<0||ms<=0)return 0;
        return (int)Math.min(999,(1000L*frames+ms/2)/ms);
    }
}
