package app.launcherstation.mobile;

import java.io.*;
import java.security.*;
import java.util.Locale;

/** Identify original discs by SYSTEM.CNF and compare to published Redump metadata.
 * The legacy SHA-1 identifies a revision. It is not a security signature. */
enum Tenkaichi {
    USA("SLUS_216.78",3020816384L,"a1c4d21c154da8b1d4b15055907edb0abb055e63"),
    PAL("SLES_549.45",3199631360L,"3d930092355680258fc58d2e6b23e8797bfaf948");

    static final String PREFIX="@file.ps2.iso.bt3.";
    static final String TITLE="Dragon Ball Z: Budokai Tenkaichi 3";
    final String boot,sha1;
    final long size;
    Tenkaichi(String boot,long size,String sha1){this.boot=boot;this.size=size;this.sha1=sha1;}
    String id(){return PREFIX+name();}
    String label(){return TITLE+" ("+name()+")";}
    static Tenkaichi identify(String boot){
        for(Tenkaichi t:values())if(t.boot.equalsIgnoreCase(boot))return t;
        return null;
    }
    static Tenkaichi fromId(String id){
        for(Tenkaichi t:values())if(t.id().equals(id))return t;
        return null;
    }
    static boolean named(String label){
        String s=label.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
        return s.contains("tenkaichi3")||s.startsWith("dbzbt3")||s.equals("bt3");
    }
    interface Progress { void update(long read)throws IOException; }
    void verify(File file,Progress progress)throws IOException{
        if(file.length()!=size)throw new IOException("Tamanho diferente da edição original.");
        try(FileInputStream in=new FileInputStream(file)){
            if(identify(Ps2Disc.boot(in.getChannel()))!=this)throw new IOException("Disco diferente.");
            in.getChannel().position(0);
            if(!sha1.equals(fingerprint(in,progress)))throw new IOException("Conteúdo diferente da edição original.");
        }
    }
    static String fingerprint(InputStream in,Progress progress)throws IOException{
        try{
            MessageDigest md=MessageDigest.getInstance("SHA-1");
            byte[] block=new byte[262144];long total=0;
            for(int n;(n=in.read(block))!=-1;){
                if(n==0)throw new EOFException();
                md.update(block,0,n);total+=n;progress.update(total);
            }
            StringBuilder hex=new StringBuilder();
            for(byte b:md.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));
            return hex.toString();
        }catch(NoSuchAlgorithmException e){throw new IOException(e);}
    }
}
