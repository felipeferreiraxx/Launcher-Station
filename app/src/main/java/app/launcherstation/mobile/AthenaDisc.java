package app.launcherstation.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.security.*;

/**
 * Read an allowlisted Athena disc in memory. Never execute a script on the basis
 * of its filename, reported length or BOOT2. No files from the disc are unpacked.
 */
final class AthenaDisc {
    static final String SHA="6a869458d9035e0f07d2154bef0c4b5f89d26ac156de3204d420adfd90ab1805";
    static final int SIZE=13225984;
    final Map<String,byte[]> entries=new HashMap<>();
    private static int word(byte[] b,int i){
        return (b[i]&255)|((b[i+1]&255)<<8)|((b[i+2]&255)<<16)|(b[i+3]<<24);
    }
    private static String name(String path){return path.toLowerCase(Locale.ROOT).replace(";1","");}
    static void check(InputStream in)throws IOException{
        try{
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            byte[] block=new byte[65536];
            int total=0;
            for(int n;(n=in.read(block))!=-1;){
                if(n==0||n>SIZE-total)throw new IOException();
                total+=n;digest.update(block,0,n);
            }
            if(total!=SIZE)throw new IOException();
            byte[] hash=digest.digest();
            for(int i=0;i<32;i++)if((hash[i]&255)!=Integer.parseInt(SHA.substring(2*i,2*i+2),16))throw new IOException();
        }catch(NoSuchAlgorithmException e){throw new IOException(e);}
    }
    AthenaDisc(InputStream in)throws IOException{
        byte[] data=new byte[SIZE];
        new DataInputStream(in).readFully(data);
        if(in.read()!=-1)throw new IOException();
        try{
            byte[] hash=MessageDigest.getInstance("SHA-256").digest(data);
            for(int i=0;i<32;i++)if((hash[i]&255)!=Integer.parseInt(SHA.substring(2*i,2*i+2),16))throw new IOException();
        }catch(NoSuchAlgorithmException e){throw new IOException(e);}
        readDir(data,32768+156,"",0);
    }
    private void readDir(byte[] b,int record,String path,int depth)throws IOException{
        if(depth>2)throw new IOException();
        int start=word(b,record+2)*2048,end=start+word(b,record+10);
        for(int p=start;p<end;){
            int n=b[p]&255;if(n==0){p=(p/2048+1)*2048;continue;}
            if(n<34||p+n>end)throw new IOException();
            if((b[p+33]&255)>1){
                String key=path+name(new String(b,p+33,b[p+32]&255,StandardCharsets.US_ASCII));
                if((b[p+25]&2)!=0)readDir(b,p,key+"/",depth+1);
                else if(key.matches(".*[.](png|obj|mtl|ini|js)")){
                    int offset=word(b,p+2)*2048;
                    entries.put(key,Arrays.copyOfRange(b,offset,offset+word(b,p+10)));
                }
            }
            p+=n;
        }
    }
    String text(String key){return new String(entries.get(name(key)),StandardCharsets.UTF_8);}
    // Adapt the float suffix, vector addition and blocking flip of the console dialect.
    static String translate(String body){
        return body.replaceAll("(?m)^import [^\\n]*","").replace("export class ","class ")
            .replaceAll("(?<=\\d)f\\b","")
            .replaceAll("(this\\.\\w+) = (this\\.\\w+) \\+ (this\\.\\w+);","$1 = plus($2,$3);")
            .replaceAll("function (\\w+)\\(\\) \\{(?=[^{}]*while\\s*\\(true\\))","function* $1() {")
            .replace("Screen.flip();","yield 0;");
    }
    String module(){
        String entry=text("athena.ini").split("default_script\\s*=\\s*\"")[1].split("\"")[0];
        String body=text(entry).trim();
        int i=body.lastIndexOf('\n');
        return translate(text("kart.js")+"\n"+body.substring(0,i))+"\nconst task="+body.substring(i+1);
    }
}
