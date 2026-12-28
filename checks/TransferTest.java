package app.launcherstation.mobile;
import java.nio.file.*;
import java.util.*;
import static app.launcherstation.mobile.TransferRules.*;
public final class TransferTest{
    static int assertions;
    static void expect(boolean ok){if(!ok)throw new AssertionError("case "+assertions);assertions++;}
    public static void main(String[] args) throws Exception{
        for(String v:new String[]{"http://games.example","https://a.invalid/x","https://foo.invalid#bar","https://foo.invalid:8080","https://test@example.invalid","https://-a.invalid","https://127.0.0.1","https://x..example","file:///abc","https://host.invalid?url=",""})expect(!origin(v));
        expect(origin("https://media.example.org"));
        expect(accepts("PSP","iso",1L<<31));expect(!accepts("PSP","iso",(1L<<31)+1));
        expect(accepts("PS2","iso",5L<<30));expect(!accepts("PS2","iso",(5L<<30)+1));
        expect(!accepts("PS2","cso",123));expect(!accepts("PSP","apk",123));
        expect(!accepts("PSP","iso",-1));expect(!accepts("PSP","iso",12));
        Random r=new Random(20261228L);
        for(int i=0;i<20000;i++){
            long total=128+Math.floorMod(r.nextLong(),(5L<<30)-128);
            long p=1+Math.floorMod(r.nextLong(),total-1);
            String header="bytes "+p+"-"+(total-1)+"/"+total;
            expect(response(200,0,total,total,null));
            expect(response(206,p,total-p,total,header));
            expect(!response(200,p,total-p,total,header));
            expect(!response(206,p,total-p,total,"bytes 0-"+(total-1)+"/"+total));
            expect(!response(206,p,total-p-1,total,header));
            expect(!response(206,p,total-p+1,total,header));
            expect(!response(206,total,0,total,header));
            expect(!response(302,0,total,total,null));
        }
        Path path=Files.createTempFile("station-range",".test");
        try{
            Files.writeString(path,"abc");
            expect(digest(path.toFile()).equals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"));
        }finally{Files.deleteIfExists(path);}
        System.out.println("Transferências: "+assertions+" verificações de regras, semente 20261228");
    }
}
