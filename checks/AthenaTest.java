package app.launcherstation.mobile;
import java.io.*;

public final class AthenaTest {
    private static void reject(InputStream in)throws Exception{
        try{new AthenaDisc(in);throw new AssertionError("accepted invalid disc");}
        catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        if(AthenaDisc.SIZE!=DiscCatalog.RACING.size||!AthenaDisc.SHA.matches("[0-9a-f]{64}"))throw new AssertionError();
        byte[] fake=new byte[AthenaDisc.SIZE+1];
        for(int len:new int[]{0,1,32768,AthenaDisc.SIZE-1,AthenaDisc.SIZE,AthenaDisc.SIZE+1})
            reject(new ByteArrayInputStream(fake,0,len));
        fake[4096]=1;
        reject(new ByteArrayInputStream(fake,0,AthenaDisc.SIZE));
        try{AthenaDisc.check(new ByteArrayInputStream(fake,0,AthenaDisc.SIZE));throw new AssertionError();}
        catch(IOException good){}
        System.out.println("Athena • 8 imagens incorretas recusadas");
    }
}
