package app.launcherstation.mobile;

import java.util.Random;

public final class RailDragTest {
    private static int assertions;
    private static void check(boolean ok,String label){
        assertions++;
        if(!ok)throw new AssertionError(label+" #"+assertions);
    }
    public static void main(String[] args){
        RailDrag drag=new RailDrag();
        Random seed=new Random(20261229L);
        int cases=0;
        for(int stride:new int[]{61,73,98,117,146,175,195,234,293,350}){
            int slop=Math.max(4,stride/8);
            for(int i=0;i<10000;i++){
                int n=8+seed.nextInt(120),start=seed.nextInt(n);
                int at=Rail.scroll(start,stride),max=Rail.scroll(n-1,stride);
                int sign=(i%2==0)?1:-1;
                float length=seed.nextFloat()*stride*10;
                int frames=1+seed.nextInt(45);
                drag.begin(start,n,stride,at,0,0,slop);
                int previous=at;
                for(int j=1;j<=frames;j++){
                    drag.move(-sign*(slop+length*j/frames),1);
                    int current=drag.scroll();
                    check(current>=0&&current<=max,"limits");
                    check((current-previous)*sign>=0,"monotonic");
                    check(Math.abs(current-previous)<=Math.ceil(length/frames)+1,"continuous");
                    previous=current;
                }
                int nearest=Math.max(0,Math.min(n-1,Math.round(start+sign*length/stride)));
                check(drag.destination(0,50,false)==nearest,"nearest");
                int fast=drag.destination(sign*30*stride,50,false);
                check(fast>=0&&fast<n&&(fast-nearest)*sign>=0&&Math.abs(fast-nearest)<=2,"fling cap");
                check(drag.destination(sign*30*stride,50,true)==nearest,"reduced");
                drag.reject();
                check(drag.destination(sign*stride*30,50,false)==start,"cancel");
                cases++;
            }
            for(int d:new int[]{-1,1}){
                drag.begin(3,8,stride,2*stride,0,0,slop);
                drag.move(-d*slop,0);
                check(!drag.captured(),"tap");
                drag.move(-d*(slop+stride*.15f),0);
                check(drag.destination(d*stride*3,1,false)==3+d,"short flick");
                check(drag.destination(0,1,false)==3,"short pull");
                drag.move(d*(stride-slop),0);
                check(drag.destination(0,1,false)==3-d,"reverse");
            }
            drag.begin(4,8,stride,3*stride,0,0,slop);
            drag.move(slop+1,2*slop);drag.move(5*stride,0);
            check(!drag.active()&&drag.captured()&&drag.scroll()==3*stride,"vertical");
            drag.begin(7,8,stride,6*stride,0,0,slop);
            drag.move(-stride*2,0);drag.move(-stride,0);
            check(drag.destination(0,50,false)==6,"reverse from edge");
            drag.begin(5,8,stride,2*stride,0,0,slop);
            drag.move(-slop-1,0);
            check(drag.scroll()==2*stride+1,"interrupt running snap");
            check(RailDrag.duration(stride*10,stride)<=310,"duration cap");
        }
        System.out.println("Touch: "+cases+" generated swipes, "+assertions+" checks, seed 20261229");
    }
}
