package app.launcherstation.mobile;

import java.io.*;
import java.net.URI;
import java.nio.channels.FileChannel;
import java.util.Locale;

/** Public, version-specific file references. No disc data, accounts or signed URLs. */
enum DiscCatalog {
    RACING("Dragon Ball Racing","Corrida · v0.02",0xfffc854c,"goldenpsp.itch.io/dragon-ball-racing-ps2",4014461,16001374,13225984,"53c2dadf6531e4be52b4890a4757ddcf","ATHA_000.01"),
    INFINITE("Dragon Ball Z: Infinite World","Luta · sua ISO",0xff53b9ff,"",0,0,0,"",""),
    VOLLEY("Giraffes Volleyball","Esporte",0xff42dbc3,"nazdev32.itch.io/gvc2016-psp",2128800,8150415,116260864,"3206c1e59531b9db4d5ee4fd634bb446-3","GVCS99999"),
    ZOTH("Zoth","Sobrevivência",0xffc4e576,"megadrivermaniax.itch.io/zoth-zombie-invasion",709738,2516977,11122688,"b31cd79a905585c272e98550b95db1c2","SCUS_793.11"),
    MAZINGER("Mazinger Z","Arcade",0xffff666b,"megadrivermaniax.itch.io/mazinger-z-for-ps2",709766,2517104,22689792,"edfdd17940a4b1ffe2b13cb32f4e0277","SCUS_793.11"),
    SAILOR("Sailor Moon RevengeX","Ação · v3",0xffe790ff,"megadrivermaniax.itch.io/sailor-moon-revengex",1346598,5118938,19466240,"7d1efb60b53865504b4e6b1c2d1b8dc2","SCUS_793.11");
    final String title,genre,page,etag,code,id;
    final int game,upload,size,color;
    final boolean psp;
    DiscCatalog(String title,String genre,int color,String page,int game,int upload,int size,String tag,String code){
        this.title=title;this.genre=genre;this.color=color;this.game=game;this.upload=upload;this.size=size;
        this.page=page.isEmpty()?"":"https://"+page;etag="\""+tag+"\"";this.code=code;
        psp=code.equals("GVCS99999");
        id=psp?"@file.psp."+code:"@file.ps2.iso."+name().toLowerCase(Locale.ROOT);
    }
    static DiscCatalog byId(String id){
        for(DiscCatalog g:values())if(g.id.equals(id))return g;
        return null;
    }
    static DiscCatalog ps2(String boot,long length){
        switch(boot.toUpperCase(Locale.ROOT)){
            case "SLUS_218.42":case "SLES_553.47":case "SLPS_259.05":return INFINITE;
        }
        for(DiscCatalog d:values())if(!d.psp&&d.size>0&&d.size==length&&d.code.equalsIgnoreCase(boot))return d;
        return null;
    }
    boolean accepts(URI uri){
        return upload>0&&"https".equals(uri.getScheme())&&uri.getRawUserInfo()==null&&uri.getPort()==-1
          &&"itchio-mirror.cb031a832f44726753d6267436f3b414.r2.cloudflarestorage.com".equals(uri.getRawAuthority())
          &&("/upload2/game/"+game+"/"+upload).equals(uri.getRawPath())&&uri.getRawFragment()==null
          &&uri.getRawQuery()!=null&&!uri.getRawQuery().isEmpty();
    }
    boolean response(int status,long length,String tag){
        return upload>0&&status==200&&(length==-1||length==size)&&etag.equals(tag);
    }
    void verify(File file)throws IOException{
        if(size<=0||file.length()!=size)throw new IOException();
        try(FileInputStream in=new FileInputStream(file)){
            FileChannel src=in.getChannel();
            if(psp?!code.equals(new PspDisc(src,"GVC2016.iso").code):ps2(Ps2Disc.boot(src),src.size())!=this)
                throw new IOException();
        }
    }
    void transfer(InputStream in,File stage,DemoPackage.Progress progress)throws IOException{
        if(upload==0)throw new IOException();
        try(FileOutputStream out=new FileOutputStream(stage)){
            byte[] b=new byte[65536];
            for(int bytes=0;bytes<size;){
                int n=in.read(b,0,Math.min(size-bytes,b.length));
                if(n<=0)throw new EOFException();
                out.write(b,0,n);bytes+=n;progress.received(bytes);
            }
            if(in.read()!=-1)throw new IOException();
            out.getFD().sync();
        }
        verify(stage);
        if(this==RACING)try(FileInputStream input=new FileInputStream(stage)){
            AthenaDisc.check(input);
        }
    }
}
