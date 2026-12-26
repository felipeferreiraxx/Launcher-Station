package app.launcherstation.mobile;
import java.io.*;
import java.util.Random;

public final class DiscTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        for(String code:new String[]{"UCUS98653","UCES00842"})check(PspDisc.key(code).equals(PspDisc.CHAINS));
        for(String code:new String[]{"UCUS98737","UCES01401","UCES01473"})check(PspDisc.key(code).equals(PspRules.GAME));
        check(!PspDisc.key("UCUS98713").equals(PspDisc.CHAINS));
        check(PspDisc.key("STAT00001").equals(PspDisc.TEST));
        check(!PspDisc.isDisc(PspRules.DEMO));
        File file=File.createTempFile("station-disc",".iso");
        try(RandomAccessFile f=new RandomAccessFile(file,"rw")){
            Random random=new Random(16);
            byte[] header=new byte[24];
            for(int i=0;i<2048;i++){
                f.setLength((i%50)*2048L);
                random.nextBytes(header);
                f.seek(0);f.write(header);
                if(i%2==1){f.seek(0);f.writeBytes("CISO");}
                try{
                    new PspDisc(f.getChannel(),i%2==1?"test.cso":"Ghost of Sparta.iso");
                    throw new AssertionError("invalid disc accepted");
                }catch(IOException expected){}
            }
        }finally{if(!file.delete())throw new IOException("temp");}
        System.out.println("PSP: 8 regras e 2048 imagens inválidas rejeitadas");
    }
}
