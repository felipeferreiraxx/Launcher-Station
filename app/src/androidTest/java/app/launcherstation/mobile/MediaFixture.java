package app.launcherstation.mobile;

import java.io.*;
import java.net.*;
import javax.net.ssl.HttpsURLConnection;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.*;

/** Synthetic disc directory only. No playable program. Android test process only. */
final class MediaFixture {
    static final String HOST="catalog.invalid", TITLE="Teste de retomada";
    static final String ID="0123456789abcdef0123456789abcdef";
    static final String CORRUPT="123456789abcdef0123456789abcdef0";
    static final String KEY="@file.psp.store.";
    final AtomicInteger ranges=new AtomicInteger();
    final byte[] image=new byte[2048*24];
    volatile byte[] list;
    final String sha;
    static final int START=31007;
    void write(int pos,String text){
        byte[] b=text.getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(b,0,image,pos,b.length);
    }
    void record(int pos,String name,int block,boolean dir){
        ByteBuffer buf=ByteBuffer.wrap(image).order(ByteOrder.LITTLE_ENDIAN);
        buf.put(pos,(byte)64);buf.putInt(pos+2,block);buf.putInt(pos+10,2048);
        buf.put(pos+25,(byte)(dir?2:0));buf.put(pos+32,(byte)name.length());
        write(pos+33,name);
    }
    MediaFixture()throws Exception{
        image[32768]=1;write(32769,"CD001");image[32774]=1;
        image[32768+80]=24;
        record(32768+156,"ROOT",17,true);record(17*2048,"PSP_GAME",18,true);
        record(17*2048+64,"UMD_DATA.BIN",19,false);write(19*2048,"LABS-12345");
        record(18*2048,"PARAM.SFO",20,false);record(18*2048+64,"SYSDIR",21,true);
        write(20*2048+1,"PSF");record(21*2048,"EBOOT.BIN",22,false);
        StringBuilder hex=new StringBuilder();
        for(byte b:MessageDigest.getInstance("SHA-256").digest(image))
            hex.append(String.format(Locale.ROOT,"%02x",b&255));
        sha=hex.toString();
        JSONArray titles=new JSONArray();
        for(String id:new String[]{ID,CORRUPT}){
            titles.put(new JSONObject().put("platform","PSP").put("id",id).put("kind","iso")
                .put("title",id.equals(ID)?TITLE:"Teste de corrupção").put("bytes",image.length).put("digest",sha));
        }
        list=new JSONObject().put("schema",1).put("games",titles).toString().getBytes(StandardCharsets.UTF_8);
    }
    void install(){
        URL.setURLStreamHandlerFactory(scheme->"https".equals(scheme)?new URLStreamHandler(){
            @Override protected URLConnection openConnection(URL url)throws IOException{
                if(!HOST.equals(url.getHost()))throw new IOException("Unknown test host");
                return new Response(url);
            }
        }:null);
    }
    final class Response extends HttpsURLConnection {
        final byte[] body;
        final boolean partial;
        Response(URL u)throws IOException{
            super(u);String path=u.getPath();
            partial=path.equals("/download/"+ID);
            if(path.equals("/api/catalog"))body=list;
            else if(partial)body=Arrays.copyOfRange(image,START,image.length);
            else if(path.equals("/download/"+CORRUPT)){body=image.clone();body[123]^=1;}
            else throw new IOException("Unexpected endpoint");
        }
        public int getResponseCode()throws IOException{
            if(partial){
                if(!("bytes="+START+"-").equals(getRequestProperty("Range")))throw new IOException("Missing range");
                ranges.incrementAndGet();return 206;
            }
            return 200;
        }
        public long getContentLengthLong(){return body.length;}
        public String getHeaderField(String h){
            return "Content-Range".equalsIgnoreCase(h)&&partial?"bytes "+START+"-"+(image.length-1)+"/"+image.length:null;
        }
        public InputStream getInputStream(){return new ByteArrayInputStream(body);}
        public void connect(){}
        public void disconnect(){}
        public boolean usingProxy(){return false;}
        public String getCipherSuite(){throw new UnsupportedOperationException();}
        public Certificate[] getLocalCertificates(){return null;}
        public Certificate[] getServerCertificates(){return null;}
    }
}
