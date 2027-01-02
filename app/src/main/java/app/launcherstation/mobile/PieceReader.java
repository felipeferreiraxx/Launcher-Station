package app.launcherstation.mobile;

import java.io.*;
import java.net.HttpURLConnection;
import java.security.*;
import java.util.*;

/** Read-only, random access. A 200 response must never turn into a full download. */
final class PieceReader {
    static final int PART=512*1024, BUDGET=256*1024*1024;
    static final long SPACE=128L*1024*1024;
    static final int FILES=1024;
    interface Source { HttpURLConnection open() throws IOException; }
    interface Signal {
        boolean allow(boolean budget,long used);
        void show(long used,long reused,boolean waiting);
    }
    static final class Changed extends IOException {
        Changed(){super("O servidor mudou ou não oferece leitura por partes.");}
    }
    private final long size;
    private final File root;
    private final String name;
    private String revision;
    private final Source source;
    private final Signal signal;
    private volatile boolean closed;
    private volatile HttpURLConnection pending;
    private String etag;
    private long used,reused,limit=BUDGET;
    private final LinkedHashMap<String,File> files=new LinkedHashMap<>(128,0.75f,true);
    private final LinkedHashMap<Integer,byte[]> ram=new LinkedHashMap<>(8,0.75f,true);
    private static byte[] digest(byte[] data){
        try{return MessageDigest.getInstance("SHA-256").digest(data);}
        catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    PieceReader(File dir,int profile,String sha,long bytes,Source factory,Signal state)throws IOException{
        if(profile<0||!sha.matches("[a-f0-9]{64}")||bytes<2048||bytes>5368709120L||bytes%2048!=0)throw new IOException();
        root=new File(dir,"station-parts-v1");
        name=profile+"-"+sha+"-";size=bytes;source=factory;signal=state;
        if(root.isDirectory()){
            File[] prior=root.listFiles();
            if(prior!=null){
                Arrays.sort(prior,Comparator.comparingLong(File::lastModified));
                for(File f:prior)if(f.isFile()&&f.getName().matches("[0-9]+-[a-f0-9]{64}-[0-9]+\\.part")){
                    files.put(f.getName(),f);
                }
                trim(FILES);
            }
        }
    }
    private void trim(int max){
        while(files.size()>max){
            Iterator<File> it=files.values().iterator();File f=it.next();it.remove();
            if(f.isFile())f.delete();
        }
    }
    private void check()throws IOException{
        if(closed||Thread.currentThread().isInterrupted())throw new InterruptedIOException();
    }
    long length(){return size;}
    void stop(){closed=true;}
    void disconnect(){HttpURLConnection c=pending;if(c!=null)c.disconnect();}
    private HttpURLConnection request(long pos,int n,boolean head)throws IOException{
        check();HttpURLConnection c=source.open();pending=c;
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(6000);c.setReadTimeout(9000);
        c.setUseCaches(false);c.setRequestMethod(head?"HEAD":"GET");
        c.setRequestProperty("Accept-Encoding","identity");
        c.setRequestProperty("Range","bytes="+pos+"-"+(pos+n-1));
        if(!head)c.setRequestProperty("If-Range",etag);
        check();
        int status=c.getResponseCode();
        if(status==408||status==429||status>=500)throw new IOException("Servidor ocupado");
        String tag=c.getHeaderField("ETag"),encoding=c.getHeaderField("Content-Encoding");
        if(!RangeTransfer.exact(status,pos,n,size,c.getContentLengthLong(),c.getHeaderField("Content-Range"))||
            (encoding!=null&&!"identity".equalsIgnoreCase(encoding))||tag==null||!tag.matches("\"[!-~]{1,160}\"")||
            (!head&&!tag.equals(etag)))throw new Changed();
        if(head){
            etag=tag;
            StringBuilder part=new StringBuilder();
            for(byte b:digest((name+tag).getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                part.append(String.format(Locale.ROOT,"%02x",b&255));
            revision=name.substring(0,name.indexOf('-')+1)+part+"-";
        }
        return c;
    }
    private void done(){
        HttpURLConnection c=pending;pending=null;
        if(c!=null)c.disconnect();
        signal.show(used,reused,false);
    }
    void begin()throws IOException{
        for(int attempt=0;;attempt++){
            signal.show(used,reused,true);
            try{request(0,1,true);return;}
            catch(Changed e){throw e;}
            catch(IOException e){check();if(attempt>=1&&!signal.allow(false,used))throw e;}
            finally{done();}
        }
    }
    private byte[] fetch(long pos,int n)throws IOException{
        for(int attempt=0;;attempt++){
            check();
            if(used+n>limit){
                if(!signal.allow(true,used))throw new InterruptedIOException();
                limit=used+BUDGET;
            }
            signal.show(used,reused,true);
            try{
                HttpURLConnection c=request(pos,n,false);
                byte[] bytes=new byte[n];int offset=0;
                try(InputStream input=c.getInputStream()){
                    while(offset<n){
                        check();
                        int count=input.read(bytes,offset,n-offset);
                        if(count<=0)throw new EOFException();
                        offset+=count;used+=count;
                    }
                }
                return bytes;
            }catch(Changed e){throw e;}
            catch(IOException e){
                check();if(attempt>=1&&!signal.allow(false,used))throw e;
            }finally{done();}
        }
    }
    private byte[] restore(String key,int n){
        File f=files.get(key);
        if(f==null||f.length()!=n+32L)return null;
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(f)))){
            byte[] expected=new byte[32],data=new byte[n];
            in.readFully(expected);in.readFully(data);
            if(MessageDigest.isEqual(digest(data),expected)){f.setLastModified(System.currentTimeMillis());return data;}
        }catch(IOException ignored){}
        return null;
    }
    private void save(String key,byte[] data){
        if(!root.isDirectory()&&!root.mkdirs())return;
        if(root.getUsableSpace()<SPACE+data.length)return;
        trim(FILES-1);
        File temp=new File(root,"next.tmp"),out=new File(root,key);
        try{
            try(FileOutputStream s=new FileOutputStream(temp)){
                s.write(digest(data));s.write(data);
            }
            if(temp.renameTo(out))files.put(key,out);
        }catch(IOException ignored){/* Keep playing from memory on a full disk. */}
        finally{if(temp.exists())temp.delete();}
    }
    private byte[] block(int index)throws IOException{
        byte[] cached=ram.get(index);if(cached!=null)return cached;
        long pos=(long)index*PART;
        int n=(int)Math.min(PART,size-pos);
        String key=revision+index+".part";
        byte[] data=restore(key,n);
        if(data==null){
            data=fetch(pos,n);check();save(key,data);
        }else{reused+=n;signal.show(used,reused,false);}
        if(ram.size()>=6)ram.remove(ram.keySet().iterator().next());
        ram.put(index,data);return data;
    }
    synchronized int read(long offset,int n,byte[] out)throws IOException{
        check();
        if(etag==null||offset<0||n<0||n>out.length)throw new IOException();
        if(offset>=size||n==0)return 0;
        int wanted=(int)Math.min(size-offset,n),sent=0;
        while(sent<wanted){
            check();long next=offset+sent;
            byte[] b=block((int)(next/PART));
            int begin=(int)(next%PART),count=Math.min(wanted-sent,b.length-begin);
            System.arraycopy(b,begin,out,sent,count);sent+=count;
        }
        return sent;
    }
}
