package app.launcherstation.mobile;
import java.io.*;
import java.util.Random;
import java.util.zip.CRC32;

public final class DemoTest {
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("Demo #"+checks);checks++;}
    static boolean copy(byte[] b,int count,int limit,long expected,boolean cancel) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try{
            DemoPackage.copy(new ByteArrayInputStream(b,0,count),out,new CRC32(),0,limit,expected,
                n->{if(cancel)throw new InterruptedIOException();});
            return out.size()==limit;
        }catch(EOFException|DemoPackage.Invalid|InterruptedIOException ex){return false;}
    }
    public static void main(String[] args)throws Exception{
        check(DemoPackage.URL.startsWith("https://data.playdreamcreate.com/"));
        check(DemoPackage.accepted(200,DemoPackage.ARCHIVE,DemoPackage.ETAG));
        check(DemoPackage.accepted(200,-1,DemoPackage.ETAG));
        check(!DemoPackage.accepted(200,DemoPackage.ARCHIVE,null));
        check(!DemoPackage.accepted(200,DemoPackage.ARCHIVE,"unexpected"));
        check(!DemoPackage.accepted(206,DemoPackage.ARCHIVE,DemoPackage.ETAG));
        check(DemoPackage.SIZE+180+410==DemoPackage.ARCHIVE);
        check(PspRules.privateCopy(PspRules.LOCAL+"90dce2ee-889d-4045-b54c-630a6635bf13.pbp"));
        check(!PspRules.privateCopy(PspRules.LOCAL+"../EBOOT.PBP"));
        check(!PspRules.allowed("EBOOT.PBP"));
        Random r=new Random(13015);
        for(int i=0;i<4000;i++){
            byte[] b=new byte[1+r.nextInt(2500)];r.nextBytes(b);
            CRC32 crc=new CRC32();crc.update(b);
            check(copy(b,b.length,b.length,crc.getValue(),false));
            check(!copy(b,r.nextInt(b.length),b.length,crc.getValue(),false));
            check(!copy(b,b.length,b.length,crc.getValue(),true));
            b[r.nextInt(b.length)]^=1;
            check(!copy(b,b.length,b.length,crc.getValue(),false));
            check(!DemoPackage.accepted(200,b.length,DemoPackage.ETAG));
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            try{
                DemoPackage.install(new ByteArrayInputStream(b),out,n->{});
                throw new AssertionError("Unexpected archive");
            }catch(EOFException|DemoPackage.Invalid ex){check(out.size()==0);}
        }
        System.out.println("Instalação da demo • 4000 cenários, "+checks+" verificações aprovadas");
    }
}
