package app.launcherstation.mobile;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import javax.net.ssl.HttpsURLConnection;

/** Small, strictly bounded reads of visible artwork only. Never follow a URL supplied by a title. */
final class CoverSource implements PspDisc.Reader {
    static final java.util.concurrent.ExecutorService WORKER=java.util.concurrent.Executors.newSingleThreadExecutor();
    private final StationCatalog catalog;
    private final StationCatalog.Item item;
    private final BooleanSupplier cancelled;
    private int remaining=12;
    private final HashMap<Long,byte[]> pages=new HashMap<>();
    private static final int PAGE=65536;
    CoverSource(StationCatalog catalog,StationCatalog.Item item,BooleanSupplier cancelled){
        this.catalog=catalog;this.item=item;this.cancelled=cancelled;
    }
    static Bitmap decode(byte[] bytes,boolean wide)throws IOException{
        BitmapFactory.Options opt=new BitmapFactory.Options();
        opt.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,opt);
        int step=ImportRules.sample(opt.outWidth,opt.outHeight,wide);
        if(step==0||!("image/png".equals(opt.outMimeType)||"image/jpeg".equals(opt.outMimeType)||"image/webp".equals(opt.outMimeType))||opt.outWidth>2048||opt.outHeight>2048)throw new IOException();
        opt.inSampleSize=step;opt.inJustDecodeBounds=false;
        Bitmap result=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opt);
        if(result==null)throw new IOException();
        return result;
    }
    static Bitmap decodeDisc(PspDisc disc,boolean wide)throws IOException{
        try{return decode(disc.artwork(wide),wide);}
        catch(IOException first){return decode(disc.artwork(!wide),wide);}
    }
    Bitmap fetch()throws IOException{
        if(!item.cover.isEmpty()){
            byte[] data=request(-1,0);
            if(!item.cover.equals(CopyStream.hex(hash(data))))throw new IOException();
            return decode(data,false);
        }
        return disc();
    }
    Bitmap disc()throws IOException{
        if(!item.platform.equals("PSP"))return null;
        return decodeDisc(new PspDisc(this,item.size,"game."+item.kind),false);
    }
    private static java.security.MessageDigest hash(byte[] bytes){
        java.security.MessageDigest hash=CopyStream.sha256();hash.update(bytes);return hash;
    }
    @Override public byte[] read(long offset,int n)throws IOException{
        if(cancelled.getAsBoolean())throw new InterruptedIOException();
        byte[] bytes=new byte[n];
        for(int pos=0;pos<n;){
            long at=offset+pos,base=at-at%PAGE;
            byte[] page=pages.get(base);
            if(page==null){
                page=request(base,(int)Math.min(PAGE,item.size-base));pages.put(base,page);
            }
            int within=(int)(at-base),len=Math.min(n-pos,page.length-within);
            if(len<=0)throw new EOFException();
            System.arraycopy(page,within,bytes,pos,len);pos+=len;
        }
        return bytes;
    }
    private byte[] request(long base,int count)throws IOException{
        if(--remaining<0||cancelled.getAsBoolean())throw new InterruptedIOException();
        boolean separate=base<0;
        HttpsURLConnection c=catalog.coverSource(item,separate);
        try{
            c.setConnectTimeout(3500);c.setReadTimeout(4500);
            long end=base+count-1;
            if(!separate)c.setRequestProperty("Range","bytes="+base+"-"+end);
            int code=c.getResponseCode();
            long size=c.getContentLengthLong();
            if(separate){
                if(code!=200||size<24||size>1048576)throw new IOException();
                count=(int)size;
            }else if(code!=206||size!=count||!("bytes "+base+"-"+end+"/"+item.size).equals(c.getHeaderField("Content-Range")))throw new IOException();
            try(DataInputStream in=new DataInputStream(c.getInputStream())){
                byte[] result=new byte[count];in.readFully(result);return result;
            }
        }finally{
            c.disconnect();
            // Keep previews below the shared per-address request limit.
            try{Thread.sleep(180);}catch(InterruptedException e){Thread.currentThread().interrupt();}
        }
    }
}
