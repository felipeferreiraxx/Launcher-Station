package app.launcherstation.mobile;
import java.io.*;
import java.util.*;

public final class StoreGamesTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static void invalid(byte[] data,int size,String hash,boolean cancel)throws Exception{
        try{
            MarsGame.copy(new ByteArrayInputStream(data),new ByteArrayOutputStream(),n->{
                if(cancel)throw new InterruptedIOException();
            },size,hash);
            throw new AssertionError("arquivo incorreto aceito");
        }catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        check(PspRules.privateCopy("station:psp/812143b3-9c78-48f8-931f-a2bf88dc9250.ps2.iso"));
        check(!PspRules.privateCopy("station:psp/../../data.ps2.iso"));
        for(int status=100;status<600;status++){
            check(MarsGame.accepted(status,MarsGame.SIZE)==(status==200));
            check(MarsGame.accepted(status,-1)==(status==200));
            check(!MarsGame.accepted(status,MarsGame.SIZE+1));
            check(!MarsGame.accepted(status,MarsGame.SIZE-1));
        }
        File file=File.createTempFile("station-ps2-",".iso");
        try(RandomAccessFile f=new RandomAccessFile(file,"rw")){
            Random r=new Random(17);
            byte[] p=new byte[2048];
            for(int i=0;i<1024;i++){
                r.nextBytes(p);
                if(i%2==0)System.arraycopy(new byte[]{1,67,68,48,48,49,1},0,p,0,7);
                f.seek(32768);f.write(p);
                try{Ps2Disc.validate(f.getChannel());throw new AssertionError("ISO inválida aceita");}
                catch(IOException expected){}
            }
        }finally{check(file.delete());}
        for(int i=0;i<2;i++){
            String hash=i==0?MarsGame.HASH:PuzzleGame.HASH;
            int size=i==0?MarsGame.SIZE:PuzzleGame.SIZE;
            byte[] bytes=args.length==2?java.nio.file.Files.readAllBytes(new File(args[i]).toPath()):new byte[size];
            if(args.length==2){
                if(i==0)try(FileInputStream f=new FileInputStream(args[0])){Ps2Disc.validate(f.getChannel());}
                ByteArrayOutputStream result=new ByteArrayOutputStream();
                MarsGame.copy(new ByteArrayInputStream(bytes),result,n->{},size,hash);
                check(Arrays.equals(bytes,result.toByteArray()));
            }
            invalid(bytes,size,hash,true);
            invalid(Arrays.copyOf(bytes,size-1),size,hash,false);
            invalid(Arrays.copyOf(bytes,size+1),size,hash,false);
            bytes[size/2]^=1;
            invalid(bytes,size,hash,false);
        }
        System.out.println("PS2 e PSP: 2.000 respostas HTTP, 1.024 discos inválidos e 8 falhas de download verificadas");
    }
}
