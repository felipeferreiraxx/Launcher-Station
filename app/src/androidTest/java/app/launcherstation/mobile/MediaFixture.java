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
    final byte[] image=new byte[2048*32];
    volatile byte[] list;
    volatile boolean hold,waiting;
    final String sha;
    final byte[] poster;
    final AtomicInteger previews=new AtomicInteger();
    private static byte[] sample(boolean sunset){
        android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(144,80,android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c=new android.graphics.Canvas(b);
        android.graphics.Paint p=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        c.drawColor(sunset?0xff281755:0xff053257);
        p.setColor(sunset?0xffffce57:0xff9defff);c.drawCircle(sunset?93:48,35,24,p);
        for(int i=0;i<3;i++){
            android.graphics.Path m=new android.graphics.Path();m.moveTo(0,80);
            for(int j=0;j<=6;j++)m.lineTo(j*24,36+10*i+((j+i)%2)*13);
            m.lineTo(144,80);m.close();
            p.setColor((sunset?new int[]{0xfff58b4d,0xffb43a74,0xff461957}:new int[]{0xff1ab6c5,0xff236fab,0xff122344})[i]);c.drawPath(m,p);
        }
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);b.recycle();return out.toByteArray();
    }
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
        image[32768+80]=32;
        record(32768+156,"ROOT",17,true);record(17*2048,"PSP_GAME",18,true);
        record(17*2048+64,"UMD_DATA.BIN",19,false);write(19*2048,"LABS-12345");
        record(18*2048,"PARAM.SFO",20,false);record(18*2048+64,"SYSDIR",21,true);
        write(20*2048+1,"PSF");record(21*2048,"EBOOT.BIN",22,false);
        poster=sample(false);
        byte[] icon=sample(true);
        if(icon.length>image.length-23*2048)throw new IOException("PNG too large");
        record(18*2048+128,"ICON0.PNG;1",23,false);
        ByteBuffer.wrap(image).order(ByteOrder.LITTLE_ENDIAN).putInt(18*2048+128+10,icon.length);
        System.arraycopy(icon,0,image,23*2048,icon.length);
        StringBuilder hex=new StringBuilder();
        for(byte b:MessageDigest.getInstance("SHA-256").digest(image))
            hex.append(String.format(Locale.ROOT,"%02x",b&255));
        sha=hex.toString();
        JSONArray titles=new JSONArray();
        for(String id:new String[]{ID,CORRUPT}){
            titles.put(new JSONObject().put("platform","PSP").put("id",id).put("kind","iso")
                .put("cover",id.equals(ID)?"":CopyStream.hex(MessageDigestHolder.sha(poster)))
                .put("title",id.equals(ID)?TITLE:"Teste de corrupção").put("bytes",image.length).put("digest",sha));
        }
        list=new JSONObject().put("schema",1).put("games",titles).toString().getBytes(StandardCharsets.UTF_8);
    }
    static class MessageDigestHolder {
        static MessageDigest sha(byte[] data){MessageDigest h=CopyStream.sha256();h.update(data);return h;}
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
        byte[] body;
        boolean preview;
        final boolean partial;
        Response(URL u)throws IOException{
            super(u);String path=u.getPath();
            partial=path.equals("/download/"+ID);
            if(path.equals("/api/catalog"))body=list;
            else if(path.equals("/api/cover/"+CORRUPT))body=poster;
            else if(partial)body=Arrays.copyOfRange(image,START,image.length);
            else if(path.equals("/download/"+CORRUPT)){body=image.clone();body[123]^=1;}
            else throw new IOException("Unexpected endpoint");
        }
        public int getResponseCode()throws IOException{
            if(partial){
                if(("bytes=0-"+(image.length-1)).equals(getRequestProperty("Range"))){
                    preview=true;body=image;previews.incrementAndGet();return 206;
                }
                if(!("bytes="+START+"-").equals(getRequestProperty("Range")))throw new IOException("Missing range");
                ranges.incrementAndGet();return 206;
            }
            return 200;
        }
        public long getContentLengthLong(){return body.length;}
        public String getHeaderField(String h){
            return "Content-Range".equalsIgnoreCase(h)&&partial?"bytes "+(preview?0:START)+"-"+(image.length-1)+"/"+image.length:null;
        }
        public InputStream getInputStream()throws IOException{
            if(partial&&!preview&&hold){
                waiting=true;
                long end=android.os.SystemClock.elapsedRealtime()+90000;
                while(hold&&android.os.SystemClock.elapsedRealtime()<end)android.os.SystemClock.sleep(50);
                if(hold)throw new IOException("Test timed out with display on");
            }
            return new ByteArrayInputStream(body);
        }
        public void connect(){}
        public void disconnect(){}
        public boolean usingProxy(){return false;}
        public String getCipherSuite(){throw new UnsupportedOperationException();}
        public Certificate[] getLocalCertificates(){return null;}
        public Certificate[] getServerCertificates(){return null;}
    }
}
