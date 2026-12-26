package app.launcherstation.mobile;

import java.io.*;
import java.security.*;
import java.util.zip.*;

/** WebFest 1.2 is fetched from the author's site only after an explicit install request. */
final class WebFest {
    static final String ID="@file.psp.webfest";
    static final String TITLE="WebFest";
    static final String URL="https://jum.pdroms.de/PSP/Webfest_1.2_PSP.zip";
    static final int ARCHIVE=655075, SIZE=1163928;
    private static final String HASH="aa269ce0bf6e32289b39c8218d1c5e22095d26b50d7780d5e85f17920fdab130";
    private static final String BASE="WebFest 1.2 Install/webfest_1.2/";
    private static void require(boolean ok)throws IOException{if(!ok)throw new IOException("Pacote inválido");}
    static boolean accepted(int code,long size){return code==200&&(size==ARCHIVE||size==-1);}
    static boolean ready(File game){
        return new File(game,"EBOOT.PBP").length()==SIZE&&new File(game,"models").isDirectory()
            &&new File(game,"webs/00.web").isFile()&&new File(game,"webs/19.web").isFile();
    }
    static boolean safe(String s){
        return s.matches("(?:(?:models|webs)/)?[A-Za-z0-9_-]+[.][A-Za-z0-9]+");
    }
    static void install(InputStream input,File game,DemoPackage.Progress progress)throws IOException{
        // Only this small, pinned archive ever fits. No ZIP parsing before verification.
        byte[] bytes=new byte[ARCHIVE];
        for(int pos=0;pos<ARCHIVE;){
            int n=input.read(bytes,pos,Math.min(32768,ARCHIVE-pos));
            require(n>0);pos+=n;progress.received(pos);
        }
        require(input.read()==-1);
        byte[] hash;
        try{hash=MessageDigest.getInstance("SHA-256").digest(bytes);}
        catch(NoSuchAlgorithmException ex){throw new IOException(ex);}
        for(int i=0;i<hash.length;i++)
            require((hash[i]&255)==Integer.parseInt(HASH.substring(2*i,2*i+2),16));
        require(game.mkdir());
        byte[] buffer=new byte[16384];
        int files=0,total=0,levels=0;
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(bytes))){
            for(ZipEntry item;(item=zip.getNextEntry())!=null;){
                String path=item.getName();
                if(!path.startsWith(BASE)||item.isDirectory())continue;
                String name=path.substring(BASE.length());
                require(safe(name)&&++files<=64);
                File dst=new File(game,name);
                File parent=dst.getParentFile();
                require(parent.isDirectory()||parent.mkdir());
                require(dst.createNewFile());
                try(OutputStream out=new BufferedOutputStream(new FileOutputStream(dst))){
                    for(int count;(count=zip.read(buffer))!=-1;){
                        total+=count;require(total<=1249052);out.write(buffer,0,count);
                    }
                }
                if(name.matches("webs/[01][0-9][.]web"))levels++;
            }
        }
        require(files==64&&total==1249052&&levels==20&&ready(game));
    }
    // Only used for the private unique installation directory and its two data folders.
    static boolean remove(File game){
        if(!game.exists())return true;
        File[] files=game.listFiles();
        if(files==null)return false;
        for(File item:files){
            if(java.nio.file.Files.isSymbolicLink(item.toPath())){item.delete();continue;}
            if(item.getName().equals("webs")||item.getName().equals("models")){
                File[] parts=item.listFiles();
                if(parts!=null)for(File part:parts)part.delete();
            }
            item.delete();
        }
        return game.delete();
    }
}
