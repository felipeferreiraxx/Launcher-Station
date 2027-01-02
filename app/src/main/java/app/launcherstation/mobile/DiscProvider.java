package app.launcherstation.mobile;

import android.content.*;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.*;
import android.os.storage.StorageManager;
import android.provider.OpenableColumns;
import android.system.ErrnoException;
import android.system.OsConstants;
import java.io.*;
import java.util.UUID;

/** Only the running private PS2 process can mount this read-only, seekable disc. */
public final class DiscProvider extends ContentProvider {
    private static volatile Session current;
    private static Handler io;
    static final class Session {
        final Uri uri;
        final PieceReader reader;
        final Runnable error;
        Session(Context ctx,PieceReader reader,Runnable error){
            this.reader=reader;this.error=error;
            uri=new Uri.Builder().scheme("content").authority(ctx.getPackageName()+".station.disc")
                .appendPath(UUID.randomUUID().toString()).appendPath("game.iso").build();
        }
        void close(){
            reader.stop();
            if(current==this)current=null;
        }
    }
    static Session attach(Context c,PieceReader reader,Runnable error){
        Session s=new Session(c,reader,error);
        current=s;return s;
    }
    private static Session resolve(Uri u){
        Session s=current;
        return s!=null&&s.uri.equals(u)&&Binder.getCallingUid()==android.os.Process.myUid()?s:null;
    }
    private static synchronized Handler handler(){
        if(io==null){
            HandlerThread worker=new HandlerThread("Station-Disc");
            worker.start();io=new Handler(worker.getLooper());
        }
        return io;
    }
    @Override public boolean onCreate(){return true;}
    @Override public String getType(Uri u){return resolve(u)!=null?"application/octet-stream":null;}
    @Override public Cursor query(Uri u,String[] projection,String filter,String[] args,String order){
        String[] fields=projection!=null?projection:new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
        MatrixCursor cursor=new MatrixCursor(fields);
        Session s=resolve(u);
        if(s!=null){
            MatrixCursor.RowBuilder row=cursor.newRow();
            for(String field:fields){
                if(OpenableColumns.DISPLAY_NAME.equals(field))row.add("game.iso");
                else if(OpenableColumns.SIZE.equals(field))row.add(s.reader.length());
                else row.add(null);
            }
        }
        return cursor;
    }
    @Override public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
        Session s=resolve(u);
        if(s==null||!"r".equals(mode)||getContext()==null)throw new FileNotFoundException();
        try{
            return getContext().getSystemService(StorageManager.class).openProxyFileDescriptor(
                ParcelFileDescriptor.MODE_READ_ONLY,new ProxyFileDescriptorCallback(){
                    @Override public long onGetSize(){return s.reader.length();}
                    @Override public int onRead(long offset,int n,byte[] bytes)throws ErrnoException{
                        if(s!=current)throw new ErrnoException("read",OsConstants.EBADF);
                        try{return s.reader.read(offset,n,bytes);}
                        catch(IOException|RuntimeException e){
                            if(s==current)s.error.run();
                            throw new ErrnoException("read",OsConstants.EIO,e);
                        }
                    }
                    @Override public void onRelease(){/* The VM may open the same URI again. */}
                },handler());
        }catch(IOException|RuntimeException e){throw new FileNotFoundException("Não foi possível abrir o disco por partes.");}
    }
    @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    @Override public int update(Uri u,ContentValues v,String w,String[] args){throw new UnsupportedOperationException();}
    @Override public int delete(Uri u,String w,String[] args){throw new UnsupportedOperationException();}
}
