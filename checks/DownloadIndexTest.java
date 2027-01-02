package app.launcherstation.mobile;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

public class DownloadIndexTest {
    static int checks;
    static void ok(boolean v){if(!v)throw new AssertionError("case "+checks);checks++;}
    interface Attempt{void run()throws IOException;}
    static void invalid(Attempt op){try{op.run();throw new AssertionError("accepted "+checks);}catch(IOException expected){checks++;}}
    static DownloadIndex run(File dir,int profile,ProfileTest.Fake p){
        DownloadIndex index=new DownloadIndex(dir,profile);index.scan(p.getAll());return index;
    }
    public static void main(String[] args)throws Exception{
        File root=new File(args[0],"psp-7"),other=new File(args[0],"psp-2");
        ok(root.mkdir()&&other.mkdir());
        ProfileTest.Fake p=new ProfileTest.Fake();
        String key="@file.ps2.iso.store."+"a".repeat(32);
        String doc=PspRules.LOCAL+UUID.randomUUID()+".ps2.iso";
        File game=new File(root,doc.substring(PspRules.LOCAL.length()));
        File partial=new File(root,"download.part");
        byte[] bytes=new byte[9107];new Random(313L).nextBytes(bytes);Files.write(partial.toPath(),bytes);
        String digest=TransferRules.digest(partial);
        DownloadRecord rec=new DownloadRecord(7,key,doc,"Exemplo ç 🕹",digest,bytes.length,4567,true,true,false,false);
        rec.save(root);
        ok(run(root,7,p).merge(p)==0);
        ok(!game.exists()&&partial.length()==bytes.length);
        ok(partial.renameTo(game));
        Object inode=Files.getAttribute(game.toPath(),"unix:ino");
        ok(run(root,7,p).merge(p)==1);
        ok(rec.title.equals(p.data.get("label."+key))&&p.getBoolean("bt3."+key,false)&&p.getBoolean("pin."+key,false));
        ok(doc.equals(p.data.get("doc."+key))&&p.data.get("downloaded."+key).equals(4567L));
        ok(run(root,7,p).merge(p)==0);
        ok(inode.equals(Files.getAttribute(game.toPath(),"unix:ino")));
        ok(rec.index(root).delete());
        ok(run(root,7,p).merge(p)==0&&rec.index(root).length()<2048);
        p.data.remove("doc."+key);p.data.put("label."+key,"Meu nome");p.data.put("hide."+key,true);
        ok(run(root,7,p).merge(p)==1);
        ok(p.getBoolean("hide."+key,false)&&p.getString("label."+key,"").equals("Meu nome"));
        p.data.clear();
        Files.copy(game.toPath(),rec.data(other).toPath());
        Files.copy(rec.index(root).toPath(),rec.index(other).toPath());
        ok(run(other,2,p).merge(p)==0);invalid(()->rec.save(other));
        bytes[0]^=1;Files.write(game.toPath(),bytes);
        ok(run(root,7,p).merge(p)==0);
        Files.write(game.toPath(),new byte[100]);
        ok(run(root,7,p).merge(p)==0);
        Files.copy(rec.data(other).toPath(),game.toPath(),REPLACE_EXISTING);
        p.data.put("download.digest."+key,"f".repeat(64));ok(run(root,7,p).merge(p)==0);
        p.data.clear();DownloadIndex repair=run(root,7,p);
        p.data.put("doc."+key,"content://chosen");ok(repair.merge(p)==0);
        p.data.clear();
        DownloadRecord second=new DownloadRecord(7,key,PspRules.LOCAL+UUID.randomUUID()+".ps2.iso",
            "Duplicado",digest,bytes.length,4568,false,false,false,false);
        second.save(root);Files.copy(game.toPath(),second.data(root).toPath());
        ok(run(root,7,p).merge(p)==0);
        DownloadRecord.forget(root,second.doc);ok(!second.index(root).exists());
        byte[] data=Files.readAllBytes(rec.index(root).toPath());
        for(int i=0;i<data.length;i++){
            data[i]^=1;Files.write(rec.index(root).toPath(),data);
            invalid(()->DownloadRecord.read(rec.index(root),7));data[i]^=1;
        }
        for(int i=0;i<data.length;i+=7){
            Files.write(rec.index(root).toPath(),Arrays.copyOf(data,i));invalid(()->DownloadRecord.read(rec.index(root),7));
        }
        rec.save(root);repair=run(root,7,p);
        DownloadRecord.forget(root,doc);ok(repair.merge(p)==0&&game.exists());
        ok(run(root,7,p).merge(p)==0);
        for(int i=0;i<1500;i++){
            String ext=(i%3==0?".ps2.iso":i%3==1?".iso":".cso");
            String id=(i%3==0?"@file.ps2.iso.store.":"@file.psp.store.")+String.format(Locale.ROOT,"%032x",i);
            String path=PspRules.LOCAL+UUID.randomUUID()+ext;
            long size=i%3==0?3020816384L:2147483648L;
            DownloadRecord r=new DownloadRecord(7,id,path,"Jogo "+i,digest,size,1,false,false,false,false);
            ok(r.data(root).getParentFile().equals(root));
            invalid(()->new DownloadRecord(7,id,"../"+path,"Jogo",digest,size,1,false,false,false,false));
            invalid(()->new DownloadRecord(7,id,path+".part","Jogo",digest,size,1,false,false,false,false));
            invalid(()->new DownloadRecord(7,id,path,"Jogo",digest,5368709121L,1,false,false,false,false));
            invalid(()->new DownloadRecord(7,id,path,"Jogo",digest.substring(1),size,1,false,false,false,false));
        }
        System.out.println("STATION_313_INDEX_OK cases="+checks+" duplicate=blocked profile=isolated interrupted=restored");
    }
}
