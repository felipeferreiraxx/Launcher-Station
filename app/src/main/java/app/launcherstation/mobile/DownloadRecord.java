package app.launcherstation.mobile;

import java.io.*;
import java.util.zip.CRC32;

/** Private, per-profile receipt for one verified download. It never contains game data. */
final class DownloadRecord {
    private static final int MAGIC=0x53540101;
    private static final String SUFFIX=".station-v1";
    final int owner;
    final String key,doc,title,digest;
    final long size,when;
    final boolean bt3,pin,star,hidden;
    DownloadRecord(int profile,String id,String path,String label,String sha,long length,long time,
                   boolean tenkaichi,boolean pinned,boolean favorite,boolean hide)throws IOException{
        owner=profile; key=id; doc=path; title=label; digest=sha; size=length; when=time;
        bt3=tenkaichi; pin=pinned; star=favorite; hidden=hide;
        boolean ps2=key.startsWith("@file.ps2.iso.store.");
        if(profile<0||title==null||key==null||digest==null||!key.matches("@file[.](psp|ps2[.]iso)[.]store[.][0-9a-f]{32}")||
           !PspRules.privateCopy(doc)||doc.endsWith(".pbp")||ps2!=doc.endsWith(".ps2.iso")||
           !TransferRules.accepts(ps2?"PS2":"PSP",doc.endsWith(".cso")?"cso":"iso",size)||
           (bt3&&!ps2)||title.trim().isEmpty()||title.length()>160||title.matches("(?s).*[\\p{Cc}\\p{Cf}].*")||
           !digest.matches("[0-9a-f]{64}")||when<0)throw new IOException("Registro inválido");
    }
    static boolean catalogKey(String id){
        return id.startsWith("@file.psp.store.")||id.startsWith("@file.ps2.iso.store.");
    }
    private String name(){return doc.substring(PspRules.LOCAL.length());}
    File data(File folder){return new File(folder,name());}
    File index(File folder){return new File(folder,name()+SUFFIX);}
    static boolean receipt(String name){return name.endsWith(SUFFIX);}
    static void forget(File folder,String doc){
        if(PspRules.privateCopy(doc))new File(folder,doc.substring(PspRules.LOCAL.length())+SUFFIX).delete();
    }
    private static boolean ordinary(File f)throws IOException{
        return f.isFile()&&f.canRead()&&f.getCanonicalFile().equals(new File(f.getParentFile().getCanonicalFile(),f.getName()));
    }
    boolean present(File folder)throws IOException{
        File f=data(folder);
        return ordinary(f)&&f.length()==size;
    }
    boolean verified(File folder)throws IOException{
        return present(folder)&&digest.equals(TransferRules.digest(data(folder)));
    }
    void save(File folder)throws IOException{
        if(!folder.getName().equals("psp-"+owner))throw new IOException("Perfil diferente");
        ByteArrayOutputStream raw=new ByteArrayOutputStream();
        DataOutputStream out=new DataOutputStream(raw);
        out.writeInt(MAGIC);out.writeInt(owner);
        out.writeUTF(key);out.writeUTF(doc);out.writeUTF(title);out.writeUTF(digest);
        out.writeLong(size);out.writeLong(when);
        out.writeBoolean(bt3);out.writeBoolean(pin);out.writeBoolean(star);out.writeBoolean(hidden);
        byte[] body=raw.toByteArray();
        CRC32 check=new CRC32();check.update(body);
        File tmp=File.createTempFile("station-index-",".tmp",folder);
        try{
            try(FileOutputStream file=new FileOutputStream(tmp)){
                file.write(body);
                new DataOutputStream(file).writeInt((int)check.getValue());
                file.getFD().sync();
            }
            if(!tmp.renameTo(index(folder)))throw new IOException("Não foi possível gravar o índice");
        }finally{if(tmp.exists())tmp.delete();}
    }
    static DownloadRecord read(File side,int profile)throws IOException{
        if(!receipt(side.getName())||!side.getParentFile().getName().equals("psp-"+profile)||
           !ordinary(side)||side.length()<40||side.length()>2048)throw new IOException();
        byte[] raw=new byte[(int)side.length()];
        try(DataInputStream stream=new DataInputStream(new FileInputStream(side))){
            stream.readFully(raw);if(stream.read()!=-1)throw new IOException();
        }
        CRC32 check=new CRC32();check.update(raw,0,raw.length-4);
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(raw))){
            if(in.readInt()!=MAGIC||in.readInt()!=profile)throw new IOException();
            DownloadRecord r=new DownloadRecord(profile,in.readUTF(),in.readUTF(),in.readUTF(),in.readUTF(),
                in.readLong(),in.readLong(),in.readBoolean(),in.readBoolean(),in.readBoolean(),in.readBoolean());
            if(in.readInt()!=(int)check.getValue()||in.available()!=0||!r.index(side.getParentFile()).equals(side))
                throw new IOException();
            return r;
        }
    }
}
