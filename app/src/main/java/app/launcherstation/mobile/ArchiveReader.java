package app.launcherstation.mobile;

import android.app.Service;
import android.content.Intent;
import android.os.*;
import java.io.*;
import java.nio.channels.FileChannel;
import java.util.Locale;
import net.sf.sevenzipjbinding.*;
import net.sf.sevenzipjbinding.simple.*;

/** Isolated process. It gets a read-only descriptor and a one-way pipe, never a destination path. */
public final class ArchiveReader extends Service {
    static final int OPEN=IBinder.FIRST_CALL_TRANSACTION;
    static final long MAX=5L*1024*1024*1024;
    static final String PROTOCOL="app.launcherstation.archive.1";
    @Override public IBinder onBind(Intent i){return channel;}
    private final Binder channel=new Binder(){
        protected boolean onTransact(int code,Parcel request,Parcel reply,int flags)throws RemoteException{
            if(code!=OPEN)return super.onTransact(code,request,reply,flags);
            request.enforceInterface(PROTOCOL);
            ParcelFileDescriptor src=ParcelFileDescriptor.CREATOR.createFromParcel(request),sink=ParcelFileDescriptor.CREATOR.createFromParcel(request);
            String password=request.readString();
            new Thread(()->read(src,sink,password),"Station-extract").start();
            reply.writeNoException();return true;
        }
    };
    private void read(ParcelFileDescriptor src,ParcelFileDescriptor sink,String password){
        try(FileInputStream file=new ParcelFileDescriptor.AutoCloseInputStream(src)){
            FileChannel ch=file.getChannel();
            byte[] header=new byte[8];new DataInputStream(file).readFully(header);
            if(header[0]!=82||header[1]!=97||header[2]!=114||header[3]!=33||header[4]!=26||header[5]!=7||header[6]<0||header[6]>1)
                throw new IOException();
            ch.position(0);
            IInStream stream=new IInStream(){
                public int read(byte[] data)throws SevenZipException{
                    try{return Math.max(0,file.read(data));}catch(IOException ex){throw new SevenZipException(ex);}
                }
                public long seek(long offset,int origin)throws SevenZipException{
                    try{
                        long pos=Math.addExact(offset,origin==SEEK_SET?0:origin==SEEK_CUR?ch.position():ch.size());
                        if(pos<0||pos>ch.size())throw new IOException();
                        ch.position(pos);return pos;
                    }catch(Exception e){throw new SevenZipException(e);}
                }
                public void close(){}
            };
            ArchiveFormat fmt=header[6]==1?ArchiveFormat.RAR5:ArchiveFormat.RAR;
            try(IInArchive archive=SevenZip.openInArchive(fmt,stream,password)){
                if(archive.getNumberOfItems()>128)throw new IOException();
                ISimpleInArchiveItem disc=null;
                for(ISimpleInArchiveItem item:archive.getSimpleInterface().getArchiveItems()){
                    String name=item.getPath();
                    if(item.isFolder()||name==null||!name.toLowerCase(Locale.ROOT).endsWith(".iso"))continue;
                    if(disc!=null)throw new IOException();
                    disc=item;
                }
                if(disc==null||disc.getSize()==null)throw new IOException();
                long length=disc.getSize();
                if(length<32768||length>MAX||length%2048!=0)throw new IOException();
                OutputStream output=new ParcelFileDescriptor.AutoCloseOutputStream(sink);
                long[] bytes={0};
                ExtractOperationResult result=disc.extractSlow(block->{
                    bytes[0]+=block.length;
                    if(bytes[0]>length)throw new SevenZipException("Limite");
                    try{output.write(block);return block.length;}
                    catch(IOException ex){throw new SevenZipException(ex);}
                },password);
                if(result!=ExtractOperationResult.OK||bytes[0]!=length)throw new IOException();
                output.flush();
            }
            sink.close();
        }catch(Exception|LinkageError|OutOfMemoryError e){
            android.util.Log.w("Station","Arquivo recusado: "+e.getClass().getSimpleName());
            try{sink.closeWithError("Arquivo inválido ou senha incorreta");}catch(IOException ignored){}
        }
    }
}
