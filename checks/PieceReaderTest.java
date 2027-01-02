package app.launcherstation.mobile;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
public final class PieceReaderTest {
    static final long SIZE=3020816384L;
    static final String SHA="b".repeat(64);
    static int assertions;
    static void check(boolean ok){assertions++;if(!ok)throw new AssertionError(assertions);}
    static byte value(long x){return (byte)(x^(x>>>11)^(x>>>21)^(x>>>30));}
    static class Endpoint implements PieceReader.Source,PieceReader.Signal {
        int scenario,attempts,reads,prompts,retries;long network,hits;boolean resume=true;
        public void show(long used,long reused,boolean wait){network=used;hits=reused;}
        public boolean allow(boolean budget,long used){if(budget)prompts++;else retries++;return resume;}
        PieceReader session(Path path,int profile)throws IOException{
            PieceReader result=new PieceReader(path.toFile(),profile,SHA,SIZE,this,this);
            result.begin();return result;
        }
        public HttpURLConnection open()throws IOException{
            return new HttpURLConnection(new URL("https://test.invalid")){
                long first,last;
                public int getResponseCode(){
                    String[] range=getRequestProperty("Range").substring(6).split("-");
                    first=Long.parseLong(range[0]);last=Long.parseLong(range[1]);
                    if(getRequestMethod().equals("HEAD"))return 206;
                    check("\"station\"".equals(getRequestProperty("If-Range")));
                    check(last-first<PieceReader.PART);attempts++;
                    if(scenario==5&&attempts<=2||scenario==6)return 503;
                    return scenario==1?200:206;
                }
                public String getHeaderField(String k){
                    boolean get=getRequestMethod().equals("GET");
                    if(k.equals("ETag"))return get&&scenario==2?"\"stale\"":"\"station\"";
                    if(k.equals("Content-Range"))return "bytes "+(first+(get&&scenario==3?1:0))+"-"+last+"/"+SIZE;
                    if(k.equals("Content-Encoding")&&get&&scenario==4)return "gzip";
                    return null;
                }
                public long getContentLengthLong(){return last-first+1;}
                public InputStream getInputStream(){
                    reads++;byte[] body=new byte[(int)(last-first+1)];
                    for(int i=0;i<body.length;i++)body[i]=value(first+i);
                    return new ByteArrayInputStream(body,0,scenario==7?128:body.length);
                }
                public void connect(){}public void disconnect(){}public boolean usingProxy(){return false;}
            };
        }
    }
    static void probe(PieceReader r,long offset,int n)throws IOException{
        byte[] output=new byte[n];
        int count=r.read(offset,n,output);check(count==Math.min(Math.max(0,SIZE-offset),n));
        for(int i=0;i<count;i++)check(output[i]==value(offset+i));
    }
    public static void main(String[] args)throws Exception{
        Path tmp=Path.of(args[0]);Endpoint good=new Endpoint();
        PieceReader a=good.session(tmp,0);
        probe(a,0,400);probe(a,PieceReader.PART-4L,20);probe(a,((long)Integer.MAX_VALUE)-40,100);
        probe(a,SIZE-51,200);probe(a,SIZE,64);
        int reads=good.reads;check(reads==5);
        a.stop();
        try{probe(a,0,10);throw new AssertionError();}catch(IOException expected){}
        probe(good.session(tmp,0),0,20);check(good.reads==reads&&good.hits>0&&good.network==0);
        File[] damaged=tmp.resolve("station-parts-v1").toFile().listFiles((dir,k)->k.endsWith("-0.part"));
        check(damaged!=null&&damaged.length==1);
        try(RandomAccessFile f=new RandomAccessFile(damaged[0],"rw")){f.seek(42);f.write(179);}
        probe(good.session(tmp,0),0,20);check(good.reads==reads+1);
        probe(good.session(tmp,1),0,20);check(good.reads==reads+2);
        for(int bad:new int[]{1,2,3,4,6,7}){
            Endpoint e=new Endpoint();e.scenario=bad;e.resume=false;
            try{probe(e.session(tmp,10+bad),100,64);throw new AssertionError();}
            catch(IOException expected){check(bad==7||e.reads==0);}
        }
        Endpoint down=new Endpoint();down.scenario=5;probe(down.session(tmp,99),128,88);
        check(down.retries==1&&down.reads==1);
        Endpoint cap=new Endpoint();cap.resume=false;
        PieceReader limited=cap.session(tmp,92);
        for(int i=0;i<PieceReader.BUDGET/PieceReader.PART;i++)probe(limited,(long)i*PieceReader.PART,1);
        try{probe(limited,PieceReader.BUDGET,1);throw new AssertionError();}
        catch(IOException expected){check(cap.network==PieceReader.BUDGET&&cap.prompts==1);}
        cap.resume=true;probe(limited,PieceReader.BUDGET,1);check(cap.prompts==2);
        System.out.println("STATION_PART_TEST_OK checks="+assertions+" offset64 cache_corruption consent offline recovery profile_isolation");
    }
}
