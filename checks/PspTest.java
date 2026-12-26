package app.launcherstation.mobile;

import java.io.*;
import java.util.Random;
public final class PspTest {
    static int count;
    static void check(boolean ok){if(!ok)throw new AssertionError("PSP #"+count);count++;}
    static boolean valid(String name,byte[] bytes)throws IOException{
        return PspRules.format(name,new ByteArrayInputStream(bytes));
    }
    public static void main(String[] args)throws IOException{
        String title="God of War - Ghost of Sparta.ISO";
        byte[] iso=new byte[34816],cso=new byte[24];
        System.arraycopy(new byte[]{1,'C','D','0','0','1',1},0,iso,32768,7);
        System.arraycopy(new byte[]{'C','I','S','O'},0,cso,0,4);cso[17]=8;cso[20]=1;
        check(valid(title,iso));check(valid("Ghost_of_Sparta.CsO",cso));check(!valid(title,cso));
        check(!valid("demo.cso",iso));check(PspRules.named(title));check(!PspRules.named("Outro jogo.iso"));
        check(!PspRules.allowed(null));check(!PspRules.allowed("teste.apk.iso"));
        check(!PspRules.allowed("jogo.zip"));check(!PspRules.allowed("foo.chd"));
        check(PspRules.action(false).equals("Baixar da nuvem"));
        check(PspRules.action(true).equals("Jogar"));
        String id="21895783-094d-4997-8670-126f74b924a9";
        check(PspRules.privateCopy(PspRules.LOCAL+id+".iso"));
        check(PspRules.privateCopy(PspRules.LOCAL+id+".cso"));
        for(String invalid:new String[]{null,"","content://x","../"+id+".iso",PspRules.LOCAL+"../"+id+".iso",PspRules.LOCAL+id+".apk",PspRules.LOCAL+id+".iso/"})
            check(!PspRules.privateCopy(invalid));
        Random random=new Random(260011);
        for(int i=0;i<12000;i++){
            boolean disc=random.nextBoolean();byte[] data=disc?iso:cso;
            String name=disc?title:"teste.cso";
            int at=disc?32768+random.nextInt(7):random.nextInt(4);
            byte b=data[at];data[at]^=(byte)(1+random.nextInt(255));
            check(!valid(name,data));data[at]=b;
            int limit=random.nextInt(data.length);
            check(!PspRules.format(name,new ByteArrayInputStream(data,0,limit)));
        }
        System.out.println("Loja PSP • 12000 cenários, "+count+" verificações aprovadas");
    }
}
