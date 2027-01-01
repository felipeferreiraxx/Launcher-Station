package app.launcherstation.mobile;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;

/** Synthetic, sparse ISO metadata. No game files. A matching name, BOOT2 and size
 * must never be enough to pass the original-disc check. */
public final class Bt3DiscTest {
    private static final int BLOCK=2048;
    private static ByteBuffer block(){return ByteBuffer.allocate(BLOCK).order(ByteOrder.LITTLE_ENDIAN);}
    private static void test(Tenkaichi t)throws Exception{
        File f=File.createTempFile("station-empty-",".iso");
        try(RandomAccessFile disk=new RandomAccessFile(f,"rw")){
            disk.setLength(t.size);
            ByteBuffer p=block();
            p.put((byte)1).put("CD001".getBytes(StandardCharsets.US_ASCII)).put((byte)1);
            p.putInt(80,(int)(t.size/BLOCK)).putShort(128,(short)BLOCK);
            p.put(156,(byte)34).putInt(158,18).putInt(166,BLOCK).put(181,(byte)2);
            disk.seek(16*BLOCK);disk.write(p.array());
            byte[] cfg=("BOOT2 = cdrom0:\\"+t.boot+";1\r\n").getBytes(StandardCharsets.US_ASCII);
            byte[] name="SYSTEM.CNF;1".getBytes(StandardCharsets.US_ASCII);
            ByteBuffer dir=block();
            dir.put(0,(byte)46).putInt(2,19).putInt(10,cfg.length).put(32,(byte)name.length);
            dir.position(33);dir.put(name);
            disk.seek(18*BLOCK);disk.write(dir.array());disk.write(cfg);
            if(Tenkaichi.identify(Ps2Disc.boot(disk.getChannel()))!=t)throw new AssertionError("identification");
            long[] seen={0};
            try{t.verify(f,v->seen[0]=v);throw new AssertionError("invalid disc accepted");}
            catch(IOException expected){if(seen[0]!=t.size)throw new AssertionError("incomplete fingerprint",expected);}
            System.out.println(t+" correctly rejected after "+seen[0]+" synthetic bytes");
        }finally{if(!f.delete())throw new IOException("cleanup");}
    }
    public static void main(String[] args)throws Exception{for(Tenkaichi t:Tenkaichi.values())test(t);}
}
