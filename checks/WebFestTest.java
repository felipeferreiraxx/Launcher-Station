package app.launcherstation.mobile;

import java.io.*;
import java.nio.file.Files;
import java.util.Arrays;

public final class WebFestTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args)throws IOException{
        for(int code=100;code<600;code++){
            check(WebFest.accepted(code,WebFest.ARCHIVE)==(code==200));
            check(WebFest.accepted(code,-1)==(code==200));
            check(!WebFest.accepted(code,WebFest.ARCHIVE+1));
            check(!WebFest.accepted(code,WebFest.ARCHIVE-1));
        }
        for(String path:new String[]{"/absolute","../game","other/1.web","models/../1.web",
                "models/.","webs/../../EBOOT.PBP","webs\\test.txt","webs//a.web","webs/./x.web"})
            check(!WebFest.safe(path));
        for(String path:new String[]{"webs/01.web","models/triangle.obj","EBOOT.PBP"})check(WebFest.safe(path));
        File temp=Files.createTempDirectory("wf").toFile(),dir=new File(temp,"staging");
        try{
            byte[] data=args.length==0?new byte[WebFest.ARCHIVE]:Files.readAllBytes(new File(args[0]).toPath());
            for(int i=0;i<42;i++){
                byte[] sample=Arrays.copyOf(data,i==0?10:i==1?data.length+1:data.length);
                if(i>=2)sample[(i-2)*15209]^=1;
                try{
                    boolean cancel=i==41;
                    WebFest.install(new ByteArrayInputStream(sample),dir,n->{if(cancel)throw new InterruptedIOException();});
                    throw new AssertionError("corrupt or cancelled archive accepted");
                }catch(IOException expected){check(!dir.exists());}
            }
            if(args.length>0){
                int[] last={0};
                WebFest.install(new ByteArrayInputStream(data),dir,n->{check(n>last[0]);last[0]=n;});
                check(last[0]==WebFest.ARCHIVE&&WebFest.ready(dir));
                check(new File(dir,"webs/00.web").delete()&&!WebFest.ready(dir));
                System.out.println("WebFest 1.2 instalado, níveis e remoção validados");
            }
        }finally{check(WebFest.remove(dir)&&temp.delete());}
        System.out.println("WebFest: 2000 respostas HTTP, 12 caminhos e 42 falhas de instalação verificados");
    }
}
