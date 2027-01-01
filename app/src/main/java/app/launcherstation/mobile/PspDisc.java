package app.launcherstation.mobile;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.zip.*;

/** Bounded PSP disc identification. Never execute or extract a path from an image. */
final class PspDisc {
    static final String CHAINS="@file.psp.chains";
    static final String TEST="@file.psp.STAT00001";
    static boolean isDisc(String id){return id.startsWith("@file.psp.")&&!id.equals(PspRules.DEMO);}
    final String code,id,title;
    private static final int BLOCK=2048;
    interface Reader {byte[] read(long offset,int count)throws IOException;}
    private final Reader reader;
    private final long[] gameDir;
    private final long size,blocks;
    private final boolean cso;
    private final int shift;
    private static void valid(boolean ok)throws IOException{if(!ok)throw new IOException("Imagem de PSP inválida");}
    private static long le(byte[] b,int p){
        return (b[p]&255L)|((b[p+1]&255L)<<8)|((b[p+2]&255L)<<16)|((b[p+3]&255L)<<24);
    }
    private static String str(byte[] b,int p,int n){return new String(b,p,n,StandardCharsets.US_ASCII);}
    private byte[] range(long offset,int n)throws IOException{
        valid(offset>=0&&n>0&&n<=65536&&offset<=size-n);
        byte[] data=reader.read(offset,n);
        valid(data!=null&&data.length==n);
        return data;
    }
    private static byte[] local(FileChannel file,long offset,int n)throws IOException{
        ByteBuffer b=ByteBuffer.allocate(n);
        while(b.hasRemaining())if(file.read(b,offset+b.position())<=0)throw new EOFException();
        return b.array();
    }
    private byte[] sector(long n)throws IOException{
        valid(n>=0&&n<blocks);
        if(!cso)return range(n*BLOCK,BLOCK);
        byte[] pair=range(24+n*4,8);
        long entry=le(pair,0),start=(entry&0x7fffffffL)<<shift,end=(le(pair,4)&0x7fffffffL)<<shift;
        valid(start>=24+(blocks+1)*4&&end>start&&end<=size&&end-start<=65536);
        if(entry>=0x80000000L){valid(end-start>=BLOCK);return range(start,BLOCK);}
        Inflater z=new Inflater(true);
        try{
            z.setInput(range(start,(int)(end-start)));
            byte[] out=new byte[BLOCK+1];
            valid(z.inflate(out)==BLOCK&&z.finished());
            return out;
        }catch(DataFormatException e){throw new IOException(e);}finally{z.end();}
    }
    private long[] record(byte[] b,int p,boolean folder)throws IOException{
        valid(((b[p+25]&2)!=0)==folder);
        long start=le(b,p+2),length=le(b,p+10);
        valid(start>0&&length>0&&start*BLOCK+length<=blocks*BLOCK);
        return new long[]{start,length};
    }
    private long[] find(long[] dir,String target,boolean folder)throws IOException{
        valid(dir[1]<=131072);
        for(int d=0;d<dir[1];d+=BLOCK){
            byte[] b=sector(dir[0]+d/BLOCK);
            int end=(int)Math.min(BLOCK,dir[1]-d);
            for(int p=0;p<end;){
                int len=b[p]&255;
                if(len==0)break;
                valid(len>=34&&p+len<=end);
                int n=b[p+32]&255;valid(n>0&&n<=len-33);
                String name=str(b,p+33,n);
                if(name.equals(target)||name.equals(target+";1"))return record(b,p,folder);
                p+=len;
            }
        }
        throw new IOException("Arquivo ausente na imagem");
    }
    byte[] artwork(boolean wide)throws IOException{
        long[] image=find(gameDir,wide?"PIC1.PNG":"ICON0.PNG",false);
        valid(image[1]>=24&&image[1]<=(wide?2*1024*1024:512*1024));
        int length=(int)image[1];
        byte[] data=new byte[length];
        for(int pos=0;pos<length;pos+=BLOCK){
            byte[] block=sector(image[0]+pos/BLOCK);
            System.arraycopy(block,0,data,pos,Math.min(BLOCK,length-pos));
        }
        valid(le(data,0)==0x474e5089L&&le(data,4)==0x0a1a0a0dL);
        return data;
    }
    static String key(String code){
        switch(code){
            case "UCUS98653":case "UCES00842":return CHAINS;
            case "UCUS98737":case "UCES01401":case "UCES01473":return PspRules.GAME;
            default:return "@file.psp."+code;
        }
    }
    PspDisc(FileChannel source,String name)throws IOException{
        this((pos,n)->local(source,pos,n),source.size(),name);
    }
    PspDisc(Reader reader,long length,String name)throws IOException{
        this.reader=reader;size=length;valid(size>=24&&size<=2147483648L&&PspRules.allowed(name));
        cso=name.trim().toLowerCase(Locale.ROOT).endsWith(".cso");
        if(cso){
            byte[] h=range(0,24);
            valid(str(h,0,4).equals("CISO")&&(le(h,4)==24||le(h,4)==0)&&le(h,12)==0
                &&le(h,16)==BLOCK&&h[20]==1&&le(h,8)%BLOCK==0);
            blocks=le(h,8)/BLOCK;shift=h[21]&255;
            valid(shift<=15&&blocks<=1048576&&24+4*(blocks+1)<=size);
            long last=(le(range(24+blocks*4,4),0)&0x7fffffffL)<<shift;
            valid(last<=size&&last>=24+4*(blocks+1));
        }else{valid(size%BLOCK==0);blocks=size/BLOCK;shift=0;}
        byte[] pvd=sector(16);
        valid(pvd[0]==1&&str(pvd,1,5).equals("CD001")&&pvd[6]==1&&le(pvd,80)<=blocks);
        long[] root=record(pvd,156,true),game=find(root,"PSP_GAME",true);
        gameDir=game;
        long[] sfo=find(game,"PARAM.SFO",false);
        valid(sfo[1]>=20&&le(sector(sfo[0]),0)==0x46535000L);
        find(find(game,"SYSDIR",true),"EBOOT.BIN",false);
        long[] umd=find(root,"UMD_DATA.BIN",false);
        valid(umd[1]>=10);
        code=str(sector(umd[0]),0,10).replace("-","").replace("|","").trim();
        valid(code.matches("[A-Z]{4}[0-9]{5}"));
        id=key(code);
        title=id.equals(CHAINS)?PspRules.DEMO_NAME:id.equals(PspRules.GAME)?PspRules.TITLE:
            id.equals(TEST)?"Station • Teste de controle":code.equals("UCUS98713")?PspRules.DEMO_TITLE:
            ImportRules.title(name)+" • "+code;
    }
}
