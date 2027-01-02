package app.launcherstation.mobile;

import java.io.*;
import java.net.*;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.*;

public class SpeedTest {
    static int tests;
    static void check(boolean v){if(!v)throw new AssertionError("case "+tests);tests++;}
    private static final int W=128*1024;
    static final class Watch implements CopyStream.Observer{
        boolean pauseAfterFirst;
        volatile boolean paused;
        long last;
        public boolean paused(){return paused;}
        public void progress(long count){
            check(count>last);last=count;if(pauseAfterFirst)paused=true;
        }
    }
    static class Remote implements RangeTransfer.Origin {
        final byte[] data;
        int pattern;
        final AtomicInteger readers=new AtomicInteger(),high=new AtomicInteger();
        final CountDownLatch firstPair;
        Remote(byte[] d,int p){this(d,p,2);}
        Remote(byte[] d,int p,int count){data=d;pattern=p;firstPair=new CountDownLatch(count); }
        public HttpURLConnection open()throws IOException{
            return new HttpURLConnection(new URL("https://example.invalid/test")){
                int lo,hi,code;
                boolean chunk;
                public void connect(){}
                public boolean usingProxy(){return false;}
                public void disconnect(){}
                public int getResponseCode(){
                    String header=getRequestProperty("Range");
                    hi=data.length-1;
                    if(header==null)return code=200;
                    String[] bits=header.substring(6).split("-");
                    lo=Integer.parseInt(bits[0]);
                    chunk=bits.length==2;
                    if(chunk){
                        hi=Integer.parseInt(bits[1]);
                        if(pattern==1)return code=200;
                        if(pattern==5)return code=429;
                    }
                    return code=206;
                }
                public long getContentLengthLong(){return hi-lo+1;}
                public String getHeaderField(String key){
                    if(chunk&&pattern==2&&lo>=W)return "bytes 0-1/2";
                    return "bytes "+lo+"-"+hi+"/"+data.length;
                }
                public InputStream getInputStream()throws IOException{
                    int concurrent=readers.incrementAndGet();
                    high.accumulateAndGet(concurrent,Math::max);
                    try{
                        if(pattern==6)Thread.sleep(60L*(hi-lo+1)/W);
                        if(chunk&&pattern==0){
                            firstPair.countDown();
                            if(!firstPair.await(1500,TimeUnit.MILLISECONDS))throw new IOException("no overlap");
                            if(lo==0)Thread.sleep(18);
                        }
                    }catch(InterruptedException e){throw new InterruptedIOException();}
                    finally{readers.decrementAndGet();}
                    if(chunk&&pattern==3&&lo>=2*W)return new ByteArrayInputStream(new byte[5]);
                    if(pattern==4)throw new javax.net.ssl.SSLException("reject");
                    return new ByteArrayInputStream(data,lo,hi-lo+1);
                }
            };
        }
    }
    public static void main(String[] args)throws Exception{
        check(Ps2Mode.forModel("moto g34 5G")==Ps2Mode.FAST);
        check(Ps2Mode.resolve(4)==Ps2Mode.FAST&&Ps2Mode.resolve(4).percent==75);
        check(Ps2Mode.FAST.eeSetting()==1&&Ps2Mode.COMPAT.eeSetting()==0&&Ps2Mode.LOW.eeSetting()==2);
        check(Ps2Mode.FAST.fast(false)&&!Ps2Mode.FAST.fast(true)&&!Ps2Mode.FAST.allowsVulkan());
        check(Ps2Mode.FAST.compatibleGl(false)&&Ps2Mode.FAST.surfaceWidth(1600,720,true)==480);
        check(Ps2Mode.rate(6,3000).equals("2,0")&&Ps2Mode.rate(1,3000).equals("0,3"));
        check(Ps2Mode.rate(179,3000).equals("59,7")&&Ps2Mode.rate(0,3000).equals("0,0"));
        check(Ps2Mode.delta(1,0xffffffffL,0xffffffffL)==2);
        check(Ps2Mode.delta(1,0x7fffffffL,0x7fffffffL)==2);
        check(Ps2Mode.delta((502L<<32)+12,(500L<<32)+10,0xffffffffL)==2);
        check(Ps2Mode.resolve(3).percent==100&&Ps2Mode.resolve(3).width(1600,720)==640);
        check(Ps2Mode.COMPAT.readback(true)&&Ps2Mode.COMPAT.readback(false));
        check(Ps2Mode.forModel("Moto G32")==Ps2Mode.ORIGINAL);
        check(Ps2Mode.g34("motorola moto g34 5G")&&Ps2Mode.g34("MOTO-G34")&&!Ps2Mode.g34(null));
        check(Ps2Mode.COMPAT.surfaceWidth(1600,720,true)==480);
        check(Ps2Mode.COMPAT.surfaceWidth(1600,720,false)==640);
        check(Ps2Mode.COMPAT.compatibleGl(false)&&!Ps2Mode.COMPAT.compatibleGl(true));
        check(!Ps2Mode.LIGHT.compatibleGl(false)&&!Ps2Mode.LOW.compatibleGl(false));
        check(Ps2Mode.videoKey(false,"a").equals("vk.a")&&!Ps2Mode.videoKey(true,"a").equals("vk.a"));
        check(Ps2Mode.speedKey(false,"a").equals("speed.a")&&!Ps2Mode.speedKey(true,"a").equals("speed.a"));
        check(Ps2Mode.forModel(null)==Ps2Mode.ORIGINAL);
        check(Ps2Mode.resolve(-1)==Ps2Mode.ORIGINAL);
        check(Ps2Mode.LIGHT.width(1600,720)==640);
        check(Ps2Mode.LOW.width(1600,720)==480);
        check(Ps2Mode.ORIGINAL.width(1600,720)==960);
        check(Ps2Mode.hz(124,2000)==62&&Ps2Mode.hz(-1,2)==0);
        Random gen=new Random(21678);
        for(int j=0;j<20000;j++){
            int w=4+gen.nextInt(4000),h=4+gen.nextInt(4000);
            for(Ps2Mode m:Ps2Mode.values()){
                int width=m.width(w,h);
                check(width<=w&&width%4==0&&width*3/4<=h&&width>0);
            }
            long total=3020816384L+gen.nextInt(1000000000);
            long start=Math.floorMod(gen.nextLong(),total),len=Math.min(W,total-start);
            String range="bytes "+start+"-"+(start+len-1)+"/"+total;
            check(RangeTransfer.exact(206,start,len,total,len,range));
            check(!RangeTransfer.exact(200,start,len,total,len,range));
            check(!RangeTransfer.exact(206,start,len,total,len+1,range));
            check(!RangeTransfer.exact(206,start,len,total,len,range+"0"));
        }
        byte[] data=new byte[11*W+11];gen.nextBytes(data);
        String sha=CopyStream.hex(hash(data,"SHA-256")),legacy=CopyStream.hex(hash(data,"SHA-1"));
        File part=File.createTempFile("station309",".partial");
        try{
            for(int lanes:new int[]{2,4})for(int pattern:new int[]{0,1,2,3,5}){
                for(int pre:new int[]{0,51,W+1,2*W,data.length-1,data.length}){
                    Files.write(part.toPath(),Arrays.copyOf(data,pre));
                    Remote remote=new Remote(data,pattern,lanes);
                    RangeTransfer t=new RangeTransfer(part,data.length,remote,new Watch(),true,W,lanes);
                    AtomicInteger fallback=new AtomicInteger();
                    check(t.receive(fallback::incrementAndGet).equals(sha));
                    check(t.revision().equals(legacy));
                    check(Arrays.equals(data,Files.readAllBytes(part.toPath())));
                    if(pre==0){
                        if(pattern==0)check(remote.high.get()==lanes&&fallback.get()==0);
                        else check(fallback.get()==1);
                    }
                }
            }
            // Deterministic independent per-request transport delay. Not a benchmark of any real server.
            for(int lanes:new int[]{1,2,4}){
                Files.write(part.toPath(),new byte[0]);
                long start=System.nanoTime();
                Remote limited=new Remote(data,6,lanes);
                RangeTransfer t=new RangeTransfer(part,data.length,limited,new Watch(),true,lanes==1?0:W,lanes);
                check(t.receive(()->{throw new AssertionError();}).equals(sha)&&sha.equals(TransferRules.digest(part)));
                System.out.println("STATION_SIMULATED per_stream_delay lanes="+lanes+" ms="+((System.nanoTime()-start)/1000000));
            }
            byte[] large=new byte[9*RangeTransfer.MIB+71];gen.nextBytes(large);
            Files.write(part.toPath(),Arrays.copyOf(large,129));
            Remote batch=new Remote(large,0,4);
            RangeTransfer ramp=new RangeTransfer(part,large.length,batch,new Watch(),false,2*RangeTransfer.MIB,4);
            check(ramp.receive(()->{throw new AssertionError();}).equals(CopyStream.hex(hash(large,"SHA-256"))));
            check(batch.high.get()==4&&Arrays.equals(large,Files.readAllBytes(part.toPath())));
            Files.write(part.toPath(),new byte[0]);Watch stopped=new Watch();stopped.pauseAfterFirst=true;
            try{new RangeTransfer(part,data.length,new Remote(data,0),stopped,true,W).receive(()->{});throw new AssertionError();}
            catch(InterruptedIOException expected){check(part.length()==W);}
            check(Arrays.equals(Files.readAllBytes(part.toPath()),Arrays.copyOf(data,W)));
            try{new RangeTransfer(part,data.length,new Remote(data,4),new Watch(),true,W).receive(()->{throw new AssertionError();});throw new AssertionError();}
            catch(javax.net.ssl.SSLException expected){check(part.length()==W);}
            check(new RangeTransfer(part,data.length,new Remote(data,0),new Watch(),true,W).receive(()->{}).equals(sha));
        }finally{Files.deleteIfExists(part.toPath());}
        System.out.println("STATION_310_TRANSFER_PASS checks="+tests+" concurrent=2,4 HTTP429 pause resume fallback tls double-digest");
    }
    static MessageDigest hash(byte[] data,String name)throws Exception{
        MessageDigest md=MessageDigest.getInstance(name);md.update(data);return md;
    }
}
