package app.launcherstation.mobile;
import java.util.*;
public final class SeatsTest {
 public static void main(String[] args){
  Random r=new Random(308);
  for(int i=0;i<10000;i++){
   Seats s=new Seats(); Map<Integer,String> devices=new TreeMap<>();
   String a="left",b=i%2==0?"right":"left";
   devices.put(0,a);devices.put(2,b);s.refresh(devices);
   if(!s.ready()||s.index(0)!=0||s.index(2)!=1||s.index(-1)!=-1)throw new AssertionError();
   if(i%3==0)s.swap();
   int p=r.nextInt(2),before=s.id[1-p];
   String old=devices.remove(s.id[p]);s.refresh(devices);
   if(s.ready()||s.index(before)!=1-p)throw new AssertionError();
   devices.put(13,old);s.refresh(devices);devices.put(15,"extra");s.refresh(devices);
   if(!s.ready()||s.index(15)!=-1||s.index(13)!=p)throw new AssertionError();
   int[] m=Seats.mapping();for(int n=0;n<32;n++)Seats.assign(m,r.nextInt(16),r.nextInt(16));
   int bits=0;for(int v:m)bits|=1<<v;if(bits!=65535)throw new AssertionError();
  }
  System.out.println("SEATS_PASS 10000");
 }
}