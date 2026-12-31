package app.launcherstation.mobile;

import java.io.*;
import java.security.*;
import java.util.Locale;

final class TransferRules {
    static boolean origin(String s){
        if("https://16.59.246.64".equals(s))return true;
        return s!=null&&s.length()<262&&s.matches("https://(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}");
    }
    static boolean accepts(String platform,String kind,long bytes){
        if(bytes<24)return false;
        return "PSP".equals(platform)&&("iso".equals(kind)||"cso".equals(kind))&&bytes<=2147483648L||
            "PS2".equals(platform)&&"iso".equals(kind)&&bytes<=5368709120L;
    }
    static boolean response(int status,long offset,long length,long total,String range){
        if(offset<0||offset>=total||total>5368709120L||length!=total-offset)return false;
        return offset==0?status==200:status==206&&("bytes "+offset+"-"+(total-1)+"/"+total).equals(range);
    }
    static String digest(File file)throws IOException{
        try(InputStream in=new BufferedInputStream(new FileInputStream(file))){
            MessageDigest sha=MessageDigest.getInstance("SHA-256");byte[] block=new byte[65536];
            for(int n;(n=in.read(block))!=-1;){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                sha.update(block,0,n);
            }
            StringBuilder value=new StringBuilder();
            for(byte b:sha.digest())value.append(String.format(Locale.ROOT,"%02x",b&255));
            return value.toString();
        }catch(NoSuchAlgorithmException ex){throw new IOException(ex);}
    }
}
