package app.launcherstation.mobile;
import java.io.*;
import java.security.*;
import java.util.Locale;

/** SHA-256 runs as bytes arrive. On resume only the previous prefix is reread. */
final class CopyStream {
    interface Observer {
        boolean paused();
        void progress(long position);
    }
    static MessageDigest sha256(){
        try{return MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    static String hex(MessageDigest digest){
        StringBuilder out=new StringBuilder(64);
        for(byte b:digest.digest())out.append(String.format(Locale.ROOT,"%02x",b&255));
        return out.toString();
    }
    static MessageDigest prefix(File file,long offset,Observer observer)throws IOException{
        if(file.length()!=offset)throw new IOException("Tamanho da parte mudou");
        MessageDigest digest=sha256();
        if(offset==0)return digest;
        byte[] block=new byte[262144];
        try(InputStream in=new FileInputStream(file)){
            long count=0;
            for(int n;(n=in.read(block))!=-1;){
                if(observer.paused())throw new InterruptedIOException();
                digest.update(block,0,n);count+=n;
            }
            if(count!=offset)throw new EOFException();
        }
        return digest;
    }
    static void copy(InputStream in,File part,long offset,long size,MessageDigest digest,Observer observer)throws IOException{
        if(offset<0||offset>=size||part.length()!=offset)throw new IOException("Posição inválida");
        byte[] block=new byte[262144];
        try(FileOutputStream file=new FileOutputStream(part,offset>0);
            BufferedOutputStream out=new BufferedOutputStream(file,262144)){
            long pos=offset;
            for(int n;(n=in.read(block))!=-1;){
                if(observer.paused())throw new InterruptedIOException();
                if(n>size-pos)throw new IOException("Resposta maior do que o esperado");
                out.write(block,0,n);digest.update(block,0,n);
                pos+=n;observer.progress(pos);
            }
            if(pos!=size)throw new EOFException("Resposta incompleta");
            out.flush();file.getFD().sync();
        }
    }
}