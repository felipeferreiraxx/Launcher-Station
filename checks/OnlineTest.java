package app.launcherstation.mobile;
import java.io.*;
import java.util.*;

public final class OnlineTest {
    static int n;
    static void check(boolean ok){if(!ok)throw new AssertionError("Case "+n);n++;}
    static class Watch implements CopyStream.Observer {
        boolean pause;
        long last;
        public boolean paused(){return pause;}
        public void progress(long pos){check(pos>last);last=pos;}
    }
    public static void main(String[] args)throws Exception{
        for(int i=0;i<5000;i++){
            String id=CatalogIndex.index("Desafio Brasil Z - Órbita   "+i,"PSP");
            for(String query:new String[]{"dbz","brasil orbita","ÓRBITA","psp "+i,"DesafioBrasil","z orbita"})
                check(CatalogIndex.matches(id,CatalogIndex.clean(query).split(" ")));
            check(!CatalogIndex.matches(id,new String[]{"ps2"}));
        }
        check(CatalogIndex.nextDelay(true,0)==2000&&CatalogIndex.nextDelay(false,0)>2000);
        check(CatalogIndex.nextDelay(true,6)==60000);
        for(String header:new String[]{"[Control]","[CONTROL]  ","[control] ; saved"," [ Control ]","[Control] # touch"}){
            String ini="\ufeff"+header+"\r\nShowTouchControls=True\r\nShowTouchPause=True\r\nShowTouchCross = True\nTouchButtonOpacity = 65\nCustom=1\n[General]\nLanguage = pt_BR\n";
            for(int i=0;i<100;i++){
                String v=StationTouchConfig.apply(ini);
                check(v.contains("ShowTouchControls = False")&&v.contains("TouchButtonOpacity = 0")&&!v.contains("True"));
                check(v.contains("Custom=1")&&v.contains("Language = pt_BR")&&StationTouchConfig.apply(v).equals(v));
                ini=v;
            }
        }
        check(StationTouchConfig.apply("").contains("[Control]\nShowTouchControls = False"));
        byte[] image=new byte[4*1024*1024+103];new Random(306).nextBytes(image);
        String expected=CopyStream.hex(hash(image));
        File part=File.createTempFile("test306",".part");
        try{
            for(int prefix:new int[]{0,1,65535,65536,262144,image.length-1}){
                try(FileOutputStream out=new FileOutputStream(part)){out.write(image,0,prefix);}
                Watch w=new Watch();
                var sha=CopyStream.prefix(part,prefix,w);
                CopyStream.copy(new ByteArrayInputStream(image,prefix,image.length-prefix),part,prefix,image.length,sha,w);
                check(CopyStream.hex(sha).equals(expected)&&TransferRules.digest(part).equals(expected));
            }
            for(int len:new int[]{1,1024,2049}){
                try(RandomAccessFile truncate=new RandomAccessFile(part,"rw")){truncate.setLength(0);}
                try{CopyStream.copy(new ByteArrayInputStream(image,0,len),part,0,2048,CopyStream.sha256(),new Watch());throw new AssertionError();}
                catch(IOException ok){check(part.length()<=2048);}
            }
            Watch stop=new Watch();stop.pause=true;
            try{CopyStream.copy(new ByteArrayInputStream(image),part,0,image.length,CopyStream.sha256(),stop);throw new AssertionError();}
            catch(InterruptedIOException ok){check(part.length()==0);}
            byte[] bench=new byte[32*1024*1024];new Random(1).nextBytes(bench);
            for(int i=0;i<6;i++){
                long begin=System.nanoTime();
                if(i%2==0){
                    try(FileOutputStream out=new FileOutputStream(part)){
                        for(int j=0;j<bench.length;j+=65536)out.write(bench,j,65536);
                        out.getFD().sync();
                    }
                    expected=TransferRules.digest(part);
                }else{
                    if(!part.delete())throw new IOException();
                    var md=CopyStream.sha256();
                    CopyStream.copy(new ByteArrayInputStream(bench),part,0,bench.length,md,new Watch());
                    check(CopyStream.hex(md).equals(expected));
                }
                System.out.println("32 MiB synthetic write + SHA256 "+(i%2==0?"reread":"stream")+" ms "+(System.nanoTime()-begin)/1000000);
            }
        }finally{part.delete();}
        System.out.println("ONLINE_OK "+n);
    }
    static java.security.MessageDigest hash(byte[] b){var md=CopyStream.sha256();md.update(b);return md;}
}
