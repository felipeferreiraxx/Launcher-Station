package app.launcherstation.mobile;

/** One clock for the portrait, the confirmation and the reveal. Coordinates are in pixels. */
final class ArrivalMotion {
    static final int DURATION_MS=1480;
    float x,y,r,veil,caption,check,land,lift;

    static float ease(float a,float b,float t){
        float f=Math.max(0,Math.min(1,(t-a)/(b-a)));
        return f*f*(3-2*f);
    }
    private static float mix(float a,float b,float f){return a+(b-a)*f;}

    void frame(float t,float w,float h,float u,float[] source,float right,float top,float radius){
        lift=ease(0,.31f,t);
        land=ease(.635f,1,t);
        veil=ease(0,.17f,t)*(1-ease(.61f,.93f,t));
        caption=ease(.14f,.34f,t)*(1-ease(.615f,.775f,t));
        check=ease(.495f,.585f,t)*(1-ease(.64f,.75f,t));
        float cx=w*.5f,cy=h*.5f-u*33;
        float startX=source==null?cx:source[0]*w;
        float startY=source==null?cy+18*u:source[1]*h;
        float startR=source==null?u*34:source[2]*h;
        x=mix(mix(startX,cx,lift),right,land);
        y=mix(mix(startY,cy,lift),top,land)-u*96*land*(1-land);
        r=mix(mix(startR,u*60,lift)+u*2*check,radius,land);
    }
}
