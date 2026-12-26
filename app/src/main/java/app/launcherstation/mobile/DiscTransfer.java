package app.launcherstation.mobile;

import android.content.*;
import android.os.*;
import java.io.*;
import java.util.concurrent.*;

final class DiscTransfer {
    interface Progress{void update(long size)throws IOException;}
    static long copy(InputStream in,File file,long limit,Progress progress)throws IOException{
        byte[] b=new byte[131072];long size=0;
        try(FileOutputStream out=new FileOutputStream(file)){
            for(int n;(n=in.read(b))>=0;){
                size+=n;if(n==0||size>limit)throw new IOException();
                out.write(b,0,n);progress.update(size);
            }
            out.getFD().sync();
        }
        return size;
    }
    static void unpack(Context ctx,File input,File output,String password,CancellationSignal signal,Progress callback)throws Exception{
        BlockingQueue<IBinder> queue=new ArrayBlockingQueue<>(1);
        ServiceConnection conn=new ServiceConnection(){
            public void onServiceConnected(ComponentName n,IBinder binder){queue.offer(binder);}
            public void onServiceDisconnected(ComponentName n){}
        };
        if(!ctx.bindService(new Intent(ctx,ArchiveReader.class),conn,Context.BIND_AUTO_CREATE))throw new IOException();
        try{
            IBinder binder=queue.poll(25,TimeUnit.SECONDS);
            if(binder==null)throw new IOException();
            signal.throwIfCanceled();
            ParcelFileDescriptor[] pipe=ParcelFileDescriptor.createReliablePipe();
            try(InputStream in=new ParcelFileDescriptor.AutoCloseInputStream(pipe[0])){
                try(ParcelFileDescriptor write=pipe[1];ParcelFileDescriptor src=ParcelFileDescriptor.open(input,ParcelFileDescriptor.MODE_READ_ONLY)){
                    Parcel request=Parcel.obtain(),reply=Parcel.obtain();
                    try{
                        request.writeInterfaceToken(ArchiveReader.PROTOCOL);
                        src.writeToParcel(request,0);// Transfer ownership. Closing our own copy normally signals false success
                        // to the reader before the isolated worker verifies the archive CRC.
                        write.writeToParcel(request,Parcelable.PARCELABLE_WRITE_RETURN_VALUE);
                        request.writeString(password);
                        if(!binder.transact(ArchiveReader.OPEN,request,reply,0))throw new IOException();
                        reply.readException();
                    }finally{request.recycle();reply.recycle();}
                }
                signal.setOnCancelListener(()->{try{in.close();}catch(IOException ignored){}});
                try{
                    copy(in,output,Math.min(ArchiveReader.MAX,output.getParentFile().getUsableSpace()-67108864),callback);
                    signal.throwIfCanceled();
                    pipe[0].checkError();
                }finally{signal.setOnCancelListener(null);}
            }
        }finally{ctx.unbindService(conn);}
    }
    static boolean infinite(File image)throws IOException{
        try(FileInputStream in=new FileInputStream(image)){
            return DiscCatalog.ps2(Ps2Disc.boot(in.getChannel()),image.length())==DiscCatalog.INFINITE;
        }
    }
}
