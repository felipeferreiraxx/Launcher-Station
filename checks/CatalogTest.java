package app.launcherstation.mobile;
import java.io.*;
import java.net.URI;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public final class CatalogTest {
    static int tests;
    static void ok(boolean v){if(!v)throw new AssertionError("teste "+tests);tests++;}
    static void bootRecord(File file,String name)throws IOException{
        ByteBuffer buf=ByteBuffer.allocate(2048*20).order(ByteOrder.LITTLE_ENDIAN);
        int p=16*2048,r=17*2048;
        buf.position(p);buf.put((byte)1).put("CD001".getBytes(StandardCharsets.US_ASCII)).put((byte)1);
        buf.putShort(p+128,(short)2048).putInt(p+80,20).put(p+156,(byte)34).put(p+181,(byte)2)
           .putInt(p+158,17).putInt(p+166,2048);
        byte[] cfg=("BOOT2 = cdrom0:\\"+name+";1\r\nVER = 1.00").getBytes(StandardCharsets.US_ASCII);
        buf.put(r,(byte)46).putInt(r+2,18).putInt(r+10,cfg.length).put(r+32,(byte)12);
        buf.position(r+33);buf.put("SYSTEM.CNF;1".getBytes(StandardCharsets.US_ASCII));
        buf.position(18*2048);buf.put(cfg);
        try(FileOutputStream out=new FileOutputStream(file)){out.write(buf.array());}
    }
    public static void main(String[] args)throws Exception{
        File f=File.createTempFile("catalog-", ".test");
        Set<String> ids=new HashSet<>();
        try{
            for(String serial:new String[]{"SLUS_218.42","SLES_553.47","slps_259.05","SCUS_793.11","SLUS_218.43","SLUS_218.42.exe"}){
                bootRecord(f,serial);
                try(FileInputStream in=new FileInputStream(f)){
                    String parsed=Ps2Disc.boot(in.getChannel());
                    ok(parsed.equals(serial));
                    ok((DiscCatalog.ps2(parsed,f.length())==DiscCatalog.INFINITE)==(serial.equals("SLUS_218.42")||serial.equals("SLES_553.47")||serial.equals("slps_259.05")));
                }
            }
            for(DiscCatalog g:DiscCatalog.values()){
                ok(ids.add(g.id));ok(DiscCatalog.byId(g.id)==g);
                if(g==DiscCatalog.INFINITE){ok(g.page.isEmpty()&&!g.response(200,0,g.etag));continue;}
                if(!g.psp)ok(DiscCatalog.ps2(g.code,g.size)==g);
                String mirror="itchio-mirror.cb031a832f44726753d6267436f3b414.r2.cloudflarestorage.com";
                String path="/upload2/game/"+g.game+"/"+g.upload+"?a=b";
                ok(g.accepts(URI.create("https://"+mirror+path)));
                for(String bad:new String[]{"http://"+mirror,"https://"+mirror+".invalid","https://"+mirror+"@invalid.test","https://a@"+mirror,"https://"+mirror+":80","https://"+mirror+"/../fake"})
                    ok(!g.accepts(URI.create(bad+path)));
                for(int i=100;i<=599;i++){
                    ok(g.response(i,g.size,g.etag)==(i==200));
                    ok(g.response(i,-1,g.etag)==(i==200));
                    ok(!g.response(i,g.size-1,g.etag));
                    ok(!g.response(i,g.size+1,g.etag));
                    ok(!g.response(i,g.size,null));
                    ok(!g.response(i,g.size,"bad"));
                }
                String html="<meta name=\"csrf_token\" value=\"abc\"><a data-upload_id=\""+g.upload+"\">";
                ok(ItchSource.token(html,g.upload).equals("abc"));
                try{ItchSource.token(html,g.upload+1);throw new AssertionError();}catch(IOException good){tests++;}
                for(boolean cancel:new boolean[]{true,false}){
                    try{g.transfer(new ByteArrayInputStream(new byte[128]),f,n->{if(cancel)throw new InterruptedIOException();});throw new AssertionError();}
                    catch(InterruptedIOException e){ok(cancel);}
                    catch(EOFException e){ok(!cancel);}
                }
                if(args.length==1){
                    File src=new File(args[0],g.upload+".stub");
                    try(FileInputStream in=new FileInputStream(src)){g.transfer(in,f,n->{});}
                    ok(f.length()==g.size);
                    for(DiscCatalog other:DiscCatalog.values())if(other!=g){
                        try{other.verify(f);throw new AssertionError();}catch(IOException good){tests++;}
                    }
                }
            }
        }finally{if(!f.delete())throw new IOException();}
        System.out.println("Catálogo: "+tests+" verificações aprovadas");
    }
}
