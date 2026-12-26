package app.launcherstation.mobile;

import java.io.*;
import java.security.*;

final class MarsGame {
    static final String ID="@file.ps2.mars",TITLE="Mars Colony";
    static final String URL="https://raw.githubusercontent.com/thieffran88/Mars_Colony_Project_Red_PS2/dd71d29c8c5dda66e71059b3c3e9d30f49be6409/dist/MarsColony_ProjectRed_PS2.iso";
    static final String HASH="8782a9316d4a0a4221ba06dcd8756bc1ad6959a68596e8f723515ab9f4c46682";
    static final int SIZE=3303424;
    static boolean accepted(int code,long length){return code==200&&(length==SIZE||length==-1);}
    static void copy(InputStream in,OutputStream out,DemoPackage.Progress progress)throws IOException{
        copy(in,out,progress,SIZE,HASH);
    }
    static void copy(InputStream in,OutputStream out,DemoPackage.Progress progress,int size,String hash)throws IOException{
        MessageDigest sha;
        try{sha=MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException ex){throw new IOException(ex);}
        int pos=0;
        byte[] buf=new byte[32768];
        while(pos<size){
            int n=in.read(buf,0,Math.min(size-pos,buf.length));
            if(n<=0)throw new EOFException();
            sha.update(buf,0,n);out.write(buf,0,n);pos+=n;progress.received(pos);
        }
        if(in.read()!=-1)throw new IOException("Tamanho inesperado");
        byte[] digest=sha.digest();
        for(int i=0;i<digest.length;i++)
            if((digest[i]&255)!=Integer.parseInt(hash.substring(i*2,i*2+2),16))throw new IOException("Arquivo inválido");
    }
}
