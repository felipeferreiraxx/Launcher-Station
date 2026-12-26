package app.launcherstation.mobile;

import java.io.*;
import java.security.*;
import java.util.zip.CRC32;

/** The single versioned demo uses one uncompressed EBOOT.PBP. Never trust a ZIP path. */
final class DemoPackage {
    static final String URL="https://data.playdreamcreate.com/god-of-war-chains-of-olympus_US.zip";
    static final String ETAG="\"8840bbb0070ddb9fbe9dde99b9090892-33\"";
    static final int SIZE=169451184, ARCHIVE=169451774;
    static final long CHECKSUM=0xe7013564L;
    // SHA-256 of the ZIP local entries plus PARAM.SFO, and of the full central directory.
    static final String HEADER="b7a36d6d774a3c63525beb5fd48fa9cff1f067550025b3d1427f3ae012e57059";
    static final String FOOTER="d7c0157ff7287fe9458e4d993b162e49e1d7206543657e76c2fa5491cdb30581";
    static final class Invalid extends IOException {}
    interface Progress { void received(int count) throws IOException; }
    static boolean accepted(int code,long size,String etag){
        return code==200&&(size==ARCHIVE||size==-1)&&ETAG.equals(etag);
    }
    static void check(byte[] block,String expected)throws IOException{
        byte[] hash;
        try{hash=MessageDigest.getInstance("SHA-256").digest(block);}
        catch(NoSuchAlgorithmException e){throw new IOException(e);}
        for(int i=0;i<hash.length;i++){
            if((hash[i]&255)!=Integer.parseInt(expected.substring(i*2,i*2+2),16))throw new Invalid();
        }
    }
    static void install(InputStream source,OutputStream dest,Progress tick)throws IOException{
        DataInputStream in=new DataInputStream(source);
        byte[] metadata=new byte[692];
        in.readFully(metadata);
        check(metadata,HEADER);
        CRC32 crc=new CRC32();
        dest.write(metadata,180,512);
        crc.update(metadata,180,512);
        copy(in,dest,crc,512,SIZE,CHECKSUM,tick);
        byte[] directory=new byte[410];
        in.readFully(directory);
        check(directory,FOOTER);
        if(in.read()!=-1)throw new Invalid();
    }
    static void copy(InputStream in,OutputStream dest,CRC32 crc,int done,int total,
                     long expected,Progress tick)throws IOException{
        byte[] buffer=new byte[65536];
        while(done<total){
            tick.received(done);
            int read=in.read(buffer,0,Math.min(buffer.length,total-done));
            if(read<=0)throw new EOFException();
            dest.write(buffer,0,read);crc.update(buffer,0,read);done+=read;
        }
        if(crc.getValue()!=expected)throw new Invalid();
        tick.received(done);
    }
}
