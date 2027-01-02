package app.launcherstation.mobile;

import java.util.Locale;

/** Profiles are fixed for a session. Game logic, both inputs and audio stay active. */
enum Ps2Mode {
    ORIGINAL("Original",100,0),
    LIGHT("Leve",75,640),
    LOW("Mais leve",60,480),
    COMPAT("Estável",100,640),
    FAST("Rápido",75,480);

    final String label;
    final int percent,maxWidth;
    Ps2Mode(String s,int ratio,int limit){label=s;percent=ratio;maxWidth=limit;}
    static boolean g34(String name){
        String id=name==null?"":name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
        return id.contains("motog34");
    }
    static Ps2Mode forModel(String name){return g34(name)?FAST:ORIGINAL;}
    boolean compatibleGl(boolean vulkan){return (this==COMPAT||this==FAST)&&!vulkan;}
    int eeSetting(){return this==COMPAT?0:this==FAST?1:ordinal();}
    boolean allowsVulkan(){return this!=FAST;}
    boolean fast(boolean vulkan){return this==FAST&&!vulkan;}
    static long delta(long now,long prior,long mask){return (now-prior)&mask;}
    static String rate(long frames,long ms){
        if(ms<=0||frames<0||frames>1000000)return "–";
        long tenths=(10000L*frames+ms/2)/ms;
        return tenths/10+","+tenths%10;
    }
    int surfaceWidth(int w,int h,boolean phone){
        return this==COMPAT&&phone?LOW.width(w,h):width(w,h);
    }
    static String videoKey(boolean phone,String id){
        // Old builds flipped vk on any interruption, even low-memory exits.
        return (phone?"video313.vk.":"vk.")+id;
    }
    static String speedKey(boolean phone,String id){
        return (phone?"video314.speed.":"speed.")+id;
    }
    static Ps2Mode resolve(int index){
        return index==1?LIGHT:index==2?LOW:index==3?COMPAT:index==4?FAST:ORIGINAL;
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
