package app.launcherstation.mobile;

import java.io.*;
import java.net.*;
import java.security.*;
import java.util.concurrent.*;
import javax.net.ssl.SSLException;

/**
 * Bounded parallel reads with reusable buffers, one ordered writer. No holes or temporary second ISO.
 * File length is always the resume offset, including after a process restart.
 */
final class RangeTransfer {
    interface Origin { HttpURLConnection open() throws IOException; }
    static final int MIB=1<<20;
    private final File file;
    private final long size;
    private final Origin source;
    private final CopyStream.Observer observer;
    private final MessageDigest sha=CopyStream.sha256();
    private final MessageDigest revision;
    private long pos;
    private final int window,lanes;
    private final byte[] block=new byte[256*1024];
    private volatile boolean stopping;

    RangeTransfer(File file,long size,Origin source,CopyStream.Observer observer,boolean disc,int window)throws IOException{
        this(file,size,source,observer,disc,window,2);
    }
    RangeTransfer(File file,long size,Origin source,CopyStream.Observer observer,boolean disc,int window,int lanes)throws IOException{
        if(lanes<1||lanes>4)throw new IOException("Invalid concurrency");
        this.lanes=lanes;
        if(size<=0||size>5368709120L||window<0||window>8*MIB||file.length()>size)throw new IOException("Invalid range");
        this.file=file;this.size=size;this.source=source;this.observer=observer;this.window=window;
        // SHA-1 is a disc revision identifier. Catalog integrity always requires SHA-256.
        try{revision=disc?MessageDigest.getInstance("SHA-1"):null;}
        catch(NoSuchAlgorithmException ex){throw new IOException(ex);}
    }
    private void check()throws InterruptedIOException{
        if(stopping||Thread.currentThread().isInterrupted()||observer.paused())throw new InterruptedIOException();
    }
    private void digest(byte[] data,int count){
        sha.update(data,0,count);
        if(revision!=null)revision.update(data,0,count);
        pos+=count;
    }
    private void previous()throws IOException{
        long saved=file.length();
        if(saved==0)return;
        try(InputStream in=new FileInputStream(file)){
            for(int n;(n=in.read(block))!=-1;){
                check();if(n==0||n>saved-pos)throw new EOFException();
                digest(block,n);
            }
            if(saved!=pos)throw new EOFException();
        }
    }
    String revision(){return revision==null?"":CopyStream.hex(revision);}
    private void append(OutputStream out,byte[] data,int count)throws IOException{
        check();
        if(count<=0||count>size-pos)throw new ProtocolException("Excesso de dados");
        out.write(data,0,count);
        digest(data,count);
        observer.progress(pos);
    }
    static boolean exact(int status,long first,long count,long total,long length,String contentRange){
        return status==206&&first>=0&&first<total&&count>0&&count<=total-first&&count==length
            &&("bytes "+first+"-"+(first+count-1)+"/"+total).equals(contentRange);
    }
    private int range(long first,byte[] buffer,int n)throws IOException{
        check();
        HttpURLConnection c=source.open();
        try{
            c.setRequestProperty("Range","bytes="+first+"-"+(first+n-1));
            if(!exact(c.getResponseCode(),first,n,size,c.getContentLengthLong(),c.getHeaderField("Content-Range")))
                throw new ProtocolException("Intervalo recusado");
            try(InputStream in=c.getInputStream()){
                int offset=0;
                while(offset<n){
                    check();
                    int read=in.read(buffer,offset,n-offset);
                    if(read<=0)throw new EOFException();
                    offset+=read;
                }
                if(in.read()!=-1)throw new ProtocolException("Intervalo longo");
            }
        }finally{c.disconnect();}
        return n;
    }
    private void parallel(OutputStream out)throws IOException{
        byte[][] buffers=new byte[lanes][window];
        ExecutorService pool=Executors.newFixedThreadPool(lanes);
        java.util.ArrayDeque<Future<Integer>> pending=new java.util.ArrayDeque<>();
        try{
            long next=pos;
            int slot=0,issued=0;
            while(pos<size){
                check();
                while(next<size&&pending.size()<lanes){
                    // Return first verified ranges quickly on slower mobile links, then amortize RTT.
                    int request=issued++<lanes?Math.min(window,512*1024):window;
                    long first=next;
                    int count=(int)Math.min(request,size-first);
                    next+=count;
                    byte[] dst=buffers[(slot+pending.size())%lanes];
                    pending.add(pool.submit(()->range(first,dst,count)));
                }
                int count=pending.remove().get();
                append(out,buffers[slot],count);
                slot=(slot+1)%lanes;
            }
        }catch(InterruptedException e){
            Thread.currentThread().interrupt();throw new InterruptedIOException();
        }catch(ExecutionException e){
            if(e.getCause() instanceof IOException)throw (IOException)e.getCause();
            throw new IOException(e.getCause());
        }finally{
            stopping=true;
            pool.shutdownNow();
            try{
                if(!pool.awaitTermination(26,TimeUnit.SECONDS))throw new InterruptedIOException("Worker timeout");
            }catch(InterruptedException ex){Thread.currentThread().interrupt();throw new InterruptedIOException();}
            stopping=false;
        }
    }
    private void single(OutputStream out)throws IOException{
        HttpURLConnection c=source.open();
        try{
            if(pos>0)c.setRequestProperty("Range","bytes="+pos+"-");
            if(!TransferRules.response(c.getResponseCode(),pos,c.getContentLengthLong(),size,c.getHeaderField("Content-Range")))
                throw new ProtocolException("Resposta inválida");
            try(InputStream in=c.getInputStream()){
                for(int n;(n=in.read(block))!=-1;)append(out,block,n);
                if(pos!=size)throw new EOFException();
            }
        }finally{c.disconnect();}
    }
    String receive(Runnable onFallback)throws IOException{
        previous();
        check();
        if(pos!=file.length())throw new IOException("Arquivo alterado");
        if(pos==size)return CopyStream.hex(sha);
        try(FileOutputStream f=new FileOutputStream(file,true);
            BufferedOutputStream out=new BufferedOutputStream(f,block.length)){
            if(window>0&&size-pos>=2L*window){
                try{parallel(out);}
                catch(SSLException e){throw e;}
                catch(IOException e){
                    check();
                    out.flush();
                    if(file.length()!=pos)throw new IOException("Posição incorreta",e);
                    onFallback.run();
                }
            }
            if(pos<size)single(out);
            out.flush();f.getFD().sync();
        }
        check();
        if(file.length()!=size)throw new EOFException();
        return CopyStream.hex(sha);
    }
}
