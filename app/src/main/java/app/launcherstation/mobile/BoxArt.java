package app.launcherstation.mobile;

import android.graphics.Bitmap;
import java.io.*;
import java.util.Locale;
import javax.net.ssl.HttpsURLConnection;

/** Public box thumbnails by known edition only. No arbitrary search, URLs, or identifiers from the user. */
final class BoxArt {
    private static final String BT3_US="https://raw.githubusercontent.com/libretro-thumbnails/Sony_-_PlayStation_2/e7df9b34faeb77d48345e9f10f681436dc93c6b9/Named_Boxarts/Dragon%20Ball%20Z%20-%20Budokai%20Tenkaichi%203%20(USA)%20(En%2CJa).png";
    private static final String BT3_EU="https://raw.githubusercontent.com/libretro-thumbnails/Sony_-_PlayStation_2/e7df9b34faeb77d48345e9f10f681436dc93c6b9/Named_Boxarts/Dragon%20Ball%20Z%20-%20Budokai%20Tenkaichi%203%20(Europe%2C%20Australia)%20(En%2CFr%2CDe%2CEs%2CIt).png";
    private static final String B3="https://raw.githubusercontent.com/libretro-thumbnails/Sony_-_PlayStation_2/e7df9b34faeb77d48345e9f10f681436dc93c6b9/Named_Boxarts/Dragon%20Ball%20Z%20-%20Budokai%203%20(USA).png";
    private static final String IW="https://raw.githubusercontent.com/libretro-thumbnails/Sony_-_PlayStation_2/e7df9b34faeb77d48345e9f10f681436dc93c6b9/Named_Boxarts/Dragon%20Ball%20Z%20-%20Infinite%20World%20(USA).png";
    private static final String SHIN="https://raw.githubusercontent.com/libretro-thumbnails/Sony_-_PlayStation_Portable/1352decfbe8ec37b7b3f6f0b9bde2c38fdcf0217/Named_Boxarts/Dragon%20Ball%20Z%20-%20Shin%20Budokai%20(USA).png";
    static String url(StationCatalog.Item t){
        String label=t.title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
        if("PSP".equals(t.platform))
            return label.contains("shinbudokai")&&!label.contains("anotherroad")&&!label.contains("shinbudokai2")?SHIN:null;
        if(Tenkaichi.named(t.title)||t.size==Tenkaichi.USA.size||t.size==Tenkaichi.PAL.size)
            return t.size==Tenkaichi.PAL.size||label.contains("europe")||label.endsWith("pal")?BT3_EU:BT3_US;
        if(label.contains("infiniteworld"))return IW;
        return label.contains("budokai3")?B3:null;
    }
    static Bitmap fetch(StationCatalog.Item item)throws IOException{
        String address=url(item);if(address==null)return null;
        HttpsURLConnection c=StationCatalog.open(address);
        try{
            c.setConnectTimeout(3500);c.setReadTimeout(4500);
            if(c.getResponseCode()!=200||c.getContentLengthLong()>1048576)throw new IOException();
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] block=new byte[16384];
                for(int n;(n=in.read(block))!=-1;){
                    if(n==0||out.size()+n>1048576)throw new IOException();
                    out.write(block,0,n);
                }
                return CoverSource.decode(out.toByteArray(),false);
            }
        }finally{c.disconnect();}
    }
    private BoxArt(){}
}
