package app.launcherstation.mobile;

import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.regex.*;

/** Read just the ISO9660 root and PS2 boot record, without unpacking a user image. */
final class Ps2Disc {
    private static final int SECTOR=2048;
    private static final Pattern BOOT=Pattern.compile("(?im)^\\s*BOOT2\\s*=\\s*cdrom0?:[\\\\/]+([^;\\r\\n]+)");
    private static void valid(boolean ok)throws IOException{if(!ok)throw new IOException("Disco de PS2 inválido");}
    private static ByteBuffer read(FileChannel src,long sector,int length)throws IOException{
        long offset=sector*SECTOR;
        valid(sector>0&&length>0&&length<=131072&&offset<=src.size()-length);
        ByteBuffer result=ByteBuffer.allocate(length).order(ByteOrder.LITTLE_ENDIAN);
        while(result.hasRemaining())valid(src.read(result,offset+result.position())>0);
        return result;
    }
    private static String text(ByteBuffer data,int start,int count){
        return new String(data.array(),start,count,StandardCharsets.US_ASCII);
    }
    static void validate(FileChannel src)throws IOException{boot(src);}
    static String boot(FileChannel src)throws IOException{
        valid(src.size()%SECTOR==0&&src.size()<=10L*1024*1024*1024);
        ByteBuffer p=read(src,16,SECTOR);
        valid(p.get(0)==1&&text(p,1,5).equals("CD001")&&p.get(6)==1&&p.getShort(128)==SECTOR);
        valid(p.getInt(80)>16&&p.getInt(80)<=src.size()/SECTOR&&p.get(156)>=34&&(p.get(181)&2)!=0);
        ByteBuffer root=read(src,p.getInt(158),p.getInt(166));
        for(int pos=0;pos<root.capacity();){
            int n=root.get(pos)&255;
            if(n==0){pos=(pos/SECTOR+1)*SECTOR;continue;}
            valid(n>=34&&pos+n<=root.capacity()&&pos%SECTOR+n<=SECTOR);
            int length=root.get(pos+32)&255;
            valid(length>0&&length<=n-33);
            String name=text(root,pos+33,length);
            if(name.equalsIgnoreCase("SYSTEM.CNF;1")||name.equalsIgnoreCase("SYSTEM.CNF")){
                int len=root.getInt(pos+10);
                valid(len<=16384&&(root.get(pos+25)&2)==0);
                String cfg=text(read(src,root.getInt(pos+2),len),0,len);
                Matcher match=BOOT.matcher(cfg);
                valid(match.find()&&!match.group(1).trim().isEmpty()&&!match.group(1).contains(".."));
                return match.group(1).trim();
            }
            pos+=n;
        }
        throw new IOException("SYSTEM.CNF ausente");
    }
}
