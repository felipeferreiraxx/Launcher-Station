package app.launcherstation.mobile;

/** Geometry tests only. Number of samples does not measure device frame rate. */
public final class ArrivalTest {
    private static void require(boolean ok){if(!ok)throw new AssertionError();}
    private static void near(float a,float b){require(Math.abs(a-b)<.002f);}
    public static void main(String[] args){
        ArrivalMotion m=new ArrivalMotion();
        int frames=0;
        for(int[] size:new int[][]{{854,480},{1280,720},{2400,1080},{1920,1200},{3840,2160},{720,720}}){
            float w=size[0],h=size[1],u=Math.min(w/756,h/450);
            for(int slot=-1;slot<5;slot++)for(boolean tv:new boolean[]{false,true}){
                float[] origin=slot<0?null:new float[]{.5f+(slot-2)*.19f,.50f,47.5f*u/h};
                float tx=w*(tv?.931f:.946f)-86.5f*u,ty=27.5f*u,r=12.5f*u;
                float last=0;
                for(int i=0;i<=1000;i++){
                    float t=i/1000f;
                    m.frame(t,w,h,u,origin,tx,ty,r);
                    require(m.land>=last&&m.land<=1);
                    last=m.land;
                    require(m.r>0&&m.x>=m.r&&m.x+m.r<=w&&m.y>=m.r&&m.y+m.r<=h);
                    require(m.veil>=0&&m.veil<=1&&m.caption>=0&&m.caption<=1&&m.check>=0&&m.check<=1);
                    if(i==0&&origin!=null){near(m.x,origin[0]*w);near(m.y,origin[1]*h);near(m.r,origin[2]*h);}
                    if(i>=350&&i<=610){near(m.x,w/2);near(m.y,h/2-u*33);near(m.caption,1);near(m.veil,1);}
                    if(i==600)near(m.check,1);
                    frames++;
                }
                near(m.x,tx);near(m.y,ty);near(m.r,r);
                near(m.check,0);near(m.veil,0);near(m.caption,0);
            }
        }
        System.out.println("Entrada de perfil • "+frames+" amostras de posição, escala e opacidade");
    }
}
