package app.launcherstation.mobile;

import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.util.LruCache;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.util.UUID;
import static app.launcherstation.mobile.MainActivity.Entry;

/** Worker thread only for decoding and I/O. The bitmap cache is bounded by bytes. */
final class GameArt {
    private final MainActivity host;
    GameArt(MainActivity a){host=a;}
    final LruCache<String,Bitmap> covers=new LruCache<String,Bitmap>(4*1024*1024){
        @Override protected int sizeOf(String key,Bitmap value){return value.getAllocationByteCount();}
    };
    private File path(String id,boolean wide){
        String key=UUID.nameUUIDFromBytes(Players.artKey(host.players.storage(),id).getBytes(StandardCharsets.UTF_8)).toString();
        return new File(host.getFilesDir(),key+(wide?"-wall.webp":"-cover.webp"));
    }
    // Automatic art is separate from the user's photo and is never used as its replacement on disk.
    private String autoId(String id){return "catalog-auto."+id;}
    Bitmap savedCover(String id,String version){
        if(version!=null&&!version.equals(host.prefs.getString("art.version."+id,"")))return null;
        return local(autoId(id),false);
    }
    void remember(StationCatalog.Item item,Bitmap image)throws IOException{
        write(autoId(item.key),fit(image,420),false);
        host.prefs.edit().putString("art.version."+item.key,item.sha+item.cover).apply();
    }
    void erase(String id){
        for(boolean b:new boolean[]{true,false})new android.util.AtomicFile(path(id,b)).delete();
        covers.remove(id);
    }
    void save(String id,Uri uri,int mode) throws IOException {
        File temp=File.createTempFile("picked",".img",host.getCacheDir());
        try {
            try(InputStream in=host.getContentResolver().openInputStream(uri);
                OutputStream out=new FileOutputStream(temp)){
                if(in==null)throw new IOException();
                int total=0,read;
                byte[] block=new byte[16384];
                while((read=in.read(block))!=-1){
                    if((total+=read)>ImportRules.MAX_BYTES)throw new IOException();
                    out.write(block,0,read);
                }
            }
            boolean wide=mode!=1;
            BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;
            BitmapFactory.decodeFile(temp.getPath(),opt);
            int step=ImportRules.sample(opt.outWidth,opt.outHeight,wide);
            if(step==0||!("image/jpeg".equals(opt.outMimeType)||"image/png".equals(opt.outMimeType)||
                    "image/webp".equals(opt.outMimeType)))throw new IOException();
            int rotation=0;
            if("image/jpeg".equals(opt.outMimeType)){
                int orientation=new android.media.ExifInterface(temp.getPath()).getAttributeInt("Orientation",1);
                rotation=orientation==6?90:orientation==8?270:orientation==3?180:0;
            }
            opt.inJustDecodeBounds=false;opt.inSampleSize=step;
            Bitmap picture=BitmapFactory.decodeFile(temp.getPath(),opt);
            if(picture==null)throw new IOException();
            if(rotation!=0){
                Matrix mat=new Matrix();mat.postRotate(rotation);
                picture=Bitmap.createBitmap(picture,0,0,picture.getWidth(),picture.getHeight(),mat,true);
            }
            if(mode!=1)write(id,fit(picture,1440),true);
            if(mode!=2)write(id,fit(picture,420),false);
            covers.remove(id);
        }finally{if(!temp.delete())temp.deleteOnExit();}
    }
    private static Bitmap fit(Bitmap b,int size){
        float ratio=(float)size/Math.max(b.getWidth(),b.getHeight());
        if(ratio>=1)return b;
        return Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*ratio)),
            Math.max(1,Math.round(b.getHeight()*ratio)),true);
    }
    private void write(String id,Bitmap b,boolean wide) throws IOException {
        android.util.AtomicFile f=new android.util.AtomicFile(path(id,wide));
        FileOutputStream stream=f.startWrite();
        try{
            if(!b.compress(Bitmap.CompressFormat.WEBP,85,stream))throw new IOException();
            f.finishWrite(stream);
        }catch(IOException|RuntimeException ex){f.failWrite(stream);throw ex;}
    }
    Bitmap local(String id,boolean wide){
        File f=path(id,wide);
        if(!f.isFile())return null;
        try(InputStream input=new android.util.AtomicFile(f).openRead()){
            return BitmapFactory.decodeStream(input);
        }catch(IOException e){return null;}
    }
    Bitmap embedded(String id,boolean wide)throws IOException{
        if(!PspDisc.isDisc(id))return null;
        String doc=host.prefs.getString("doc."+id,"");
        if(PspRules.privateCopy(doc)&&!doc.endsWith(".pbp")){
            File dir=new File(host.getNoBackupFilesDir(),"psp-"+host.players.storage());
            try(FileInputStream in=new FileInputStream(new File(dir,doc.substring(PspRules.LOCAL.length())))){
                return CoverSource.decodeDisc(new PspDisc(in.getChannel(),doc.endsWith(".cso")?"game.cso":"game.iso"),wide);
            }
        }
        if(!doc.startsWith("content://"))return null;
        try(android.content.res.AssetFileDescriptor fd=host.getContentResolver().openAssetFileDescriptor(Uri.parse(doc),"r")){
            if(fd==null||fd.getStartOffset()!=0)return null;
            try(FileInputStream in=fd.createInputStream()){
                java.nio.channels.FileChannel channel=in.getChannel();
                ByteBuffer header=ByteBuffer.allocate(4);
                if(channel.read(header,0)!=4)return null;
                return CoverSource.decodeDisc(new PspDisc(channel,header.getInt(0)==0x4349534f?"game.cso":"game.iso"),wide);
            }
        }
    }
    Bitmap load(Entry e,boolean wide){
        Bitmap result=local(e.id,wide);
        if(result!=null)return wide?result:fit(result,300);
        if(MainActivity.downloaded(e.id)){
            Bitmap cached=savedCover(e.id,null);
            if(cached!=null)return wide?poster(e.id,cached,true):fit(cached,320);
        }
        if(PspDisc.isDisc(e.id)){
            try{
                Bitmap embedded=embedded(e.id,wide);
                if(embedded!=null)return embedded;
            }catch(IOException|RuntimeException ignored){}
        }
        DiscCatalog disc=DiscCatalog.byId(e.id);
        if(disc!=null)return DiscArt.draw(disc,wide?1280:384,wide?640:384,false);
        if(MarsGame.ID.equals(e.id)||PuzzleGame.ID.equals(e.id))
            return CardArt.draw(wide?1280:384,wide?640:384,!wide,MarsGame.ID.equals(e.id));
        if(WebFest.ID.equals(e.id))return wide?TunnelArt.draw(1280,640,false):TunnelArt.draw(384,384,true);
        if(PspDisc.CHAINS.equals(e.id))return wide?PspLandscape.drawScene(1280,640,false,"CHAINS OF OLYMPUS"):PspLandscape.drawScene(384,384,true,"CHAINS OF OLYMPUS");
        if(PspRules.DEMO.equals(e.id))return wide?PspLandscape.drawScene(1280,640,false,true):PspLandscape.drawScene(384,384,true,true);
        if(PspRules.GAME.equals(e.id))return wide?PspLandscape.drawScene(1280,640,false):PspLandscape.drawScene(384,384,true);
        PackageManager pm=host.getPackageManager();
        Bitmap mark=null;
        if(e.component!=null){
            try{
                ActivityInfo a=pm.getActivityInfo(e.component,0);
                Drawable banner=a.loadBanner(pm);
                if(banner==null)banner=a.applicationInfo.loadBanner(pm);
                Drawable logo=a.loadLogo(pm);
                if(logo==null)logo=a.applicationInfo.loadLogo(pm);
                if(!wide&&logo!=null&&logo.getIntrinsicHeight()>0&&logo.getIntrinsicWidth()<1.4f*logo.getIntrinsicHeight())
                    return bitmap(logo,320);
                if(banner!=null)return bitmap(banner,wide?1440:384);
                if(logo!=null&&!wide)return bitmap(logo,360);
                mark=bitmap(logo!=null?logo:a.loadIcon(pm),320);
            }catch(PackageManager.NameNotFoundException|RuntimeException ignored){}
        }
        if(mark==null)mark=bitmap(host.getDrawable(R.drawable.ic_pad),256);
        return poster(e.id,mark,wide);
    }
    private static Bitmap bitmap(Drawable source,int longest){
        if(source instanceof BitmapDrawable){
            Bitmap b=((BitmapDrawable)source).getBitmap();
            if(b!=null)return fit(b.getConfig()==Bitmap.Config.HARDWARE?b.copy(Bitmap.Config.ARGB_8888,false):b,longest);
        }
        int w=Math.max(1,source.getIntrinsicWidth()),h=Math.max(1,source.getIntrinsicHeight());
        float scale=longest/(float)Math.max(w,h);
        Bitmap out=Bitmap.createBitmap(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)),Bitmap.Config.ARGB_8888);
        Drawable d=source.mutate();d.setBounds(0,0,out.getWidth(),out.getHeight());d.draw(new Canvas(out));
        return out;
    }
    /** A local visual fallback, generated from the app's own icon and palette. */
    private Bitmap poster(String id,Bitmap icon,boolean wide){
        int w=wide?1080:256,h=wide?540:256;
        Bitmap out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(out);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        float best=.16f,hue=id.startsWith("@file.")?201:Math.floorMod(id.hashCode(),360);
        float[] hsv=new float[3];
        for(int x=1;x<16;x++)for(int y=1;y<16;y++){
            int color=icon.getPixel(icon.getWidth()*x/16,icon.getHeight()*y/16);
            Color.colorToHSV(color,hsv);
            float score=hsv[1]*hsv[2]*Color.alpha(color)/255f;
            if(score>best){best=score;hue=hsv[0];}
        }
        float cx=wide?w*.73f:w*.5f,cy=wide?h*.53f:h*.48f;
        int top=Color.HSVToColor(new float[]{hue,.74f,.92f});
        int mid=Color.HSVToColor(new float[]{(hue+22)%360,.78f,.34f});
        paint.setShader(new RadialGradient(cx,cy,h*.93f,new int[]{top,mid,0xff040b19},null,Shader.TileMode.CLAMP));
        canvas.drawRect(0,0,w,h,paint);paint.setShader(null);
        if(wide){
            Drawable light=host.getDrawable(R.drawable.wave).mutate();
            light.setBounds(0,0,w,h);light.setAlpha(85);light.draw(canvas);
        }
        paint.setStyle(Paint.Style.STROKE);
        for(int i=0;i<7;i++){
            paint.setStrokeWidth(i==0?2:1);paint.setColor((i==0?0x57:0x24)<<24|0x00d7ecff);
            canvas.drawCircle(cx,cy,h*(.321f+i*.065f),paint);
        }
        paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);
        float factor=h*(wide?.41f:.68f)/Math.max(icon.getHeight(),icon.getWidth());
        float dx=icon.getWidth()*factor*.5f,dy=icon.getHeight()*factor*.5f;
        canvas.drawBitmap(icon,null,new RectF(cx-dx,cy-dy,cx+dx,cy+dy),paint);
        return out;
    }
}
