package app.launcherstation.mobile;

import android.content.SharedPreferences;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.security.*;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Local launcher gate. Never grants a device or external app permission. */
final class ProfileAccess {
    private final MainActivity a;
    private final SharedPreferences locks;
    private static int pending=-1;
    ProfileAccess(MainActivity activity){a=activity;locks=a.getSharedPreferences("station.locks",0);}
    boolean locked(int slot){return locks.contains("lock."+a.players.storage(slot));}
    boolean limited(){return locks.getBoolean("child."+a.players.storage(),false);}
    boolean restrict(MainActivity.Entry e){
        if(!limited()||e!=null&&a.flag("star.",e.id))return false;
        a.tip("Apenas jogos autorizados nos Favoritos.");return true;
    }
    void handoff(int slot){pending=a.players.storage(slot);}
    boolean justUnlocked(){boolean pass=pending==a.players.storage();pending=-1;return pass;}
    void guest(){
        if(a.switching)return;
        if(a.players.addGuest()){handoff(a.players.guest());a.switching=true;a.input.release();a.recreate();}
        else a.tip("Os cinco espaços de perfil estão ocupados.");
    }
    void endGuest(){
        new ConsoleMenu(a).options("Sair da sessão de convidado?",new String[]{"Continuar","Encerrar e limpar"},
            new int[]{R.drawable.ic_arrow,R.drawable.ic_power},i->{if(i==1)remove();});
    }
    static void erase(MainActivity a,int slot){
        Players u=a.players;
        if(u.count()<=1)return;
        int id=u.storage(slot);
        CatalogDownloads.erase(id);
        for(String s:new String[]{Players.library(id),"album."+id,"journal."+id,"social."+id})a.getSharedPreferences(s,0).edit().clear().apply();
        a.getSharedPreferences("station.locks",0).edit().remove("lock."+id).remove("child."+id).remove("delay."+id).remove("fails."+id).apply();
        SharedPreferences.Editor local=a.getSharedPreferences("household",0).edit().remove("last."+id).remove("share."+id);
        for(int i=0;i<u.count();i++){
            int j=u.storage(i);String pair=Math.min(j,id)+"."+Math.max(j,id);
            local.remove(pair).remove("messages."+pair).remove(pair+".unread."+id).remove(pair+".unread."+j);
        }
        local.apply();
        u.remove(slot);
        File dir=new File(a.getNoBackupFilesDir(),"psp-"+id);
        new Thread(()->{
            File[] files=dir.listFiles();
            if(files!=null)for(File f:files)if(f.isFile()&&!f.delete())android.util.Log.w("Station","Limpeza de disco pendente");
            if(dir.exists()&&!dir.delete())android.util.Log.w("Station","Diretório privado ainda ocupado");
        },"station-clean").start();
    }
    private void remove(){
        if(a.switching)return;
        if(a.getSharedPreferences("social."+a.players.storage(),0).getBoolean("active",false)){
            a.tip("Exclua primeiro a conta online em Amigos.");return;
        }
        a.switching=true;
        for(MainActivity.Entry e:a.all)a.art.erase(e.id);
        erase(a,a.players.active);a.recreate();
    }
    void delete(){
        if(a.players.count()==1){a.tip("Crie outro perfil antes de excluir este.");return;}
        require(a.players.active,()->new ConsoleMenu(a).options("Apagar perfil, histórico e cópias locais?",
            new String[]{"Cancelar","Excluir "+a.players.name(a.players.active)},new int[]{R.drawable.ic_arrow,R.drawable.ic_close},
            i->{if(i==1)remove();}));
    }
    void options(){
        int slot=a.players.active,id=a.players.storage();
        if(!locked(slot)){prompt(id,true,()->manage(id));return;}
        require(slot,()->manage(id));
    }
    private void manage(int id){
        new ConsoleMenu(a).options("Proteção deste perfil",
            new String[]{limited()?"Liberar todos os jogos":"Permitir só Favoritos e bloquear loja","Alterar PIN","Desativar PIN e restrições"},
            new int[]{R.drawable.ic_heart,R.drawable.ic_tune,R.drawable.ic_close},i->{
                if(i==0){locks.edit().putBoolean("child."+id,!limited()).apply();a.render();}
                else if(i==1)prompt(id,true,()->a.tip("PIN salvo."));
                else locks.edit().remove("child."+id).remove("lock."+id).apply();
            });
    }
    void require(int slot,Runnable granted){
        if(!locked(slot)){granted.run();return;}
        prompt(a.players.storage(slot),false,granted);
    }
    private void prompt(int id,boolean creating,Runnable granted){
        String name="lock."+id;
        ConsoleMenu m=new ConsoleMenu(a);
        m.heading(creating?"Criar PIN de 4 a 8 números":"Digite o PIN");
        EditText input=new EditText(a);input.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(8)});
        input.setSaveEnabled(false);input.setTextColor(0xffffffff);input.setGravity(Gravity.CENTER);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);input.setSingleLine();input.setHint("PIN");input.setHintTextColor(0xffb7cad9);
        input.setShowSoftInputOnFocus(false);m.body.addView(input,new LinearLayout.LayoutParams(-1,a.dp(42)));
        final char[][] first={null};
        for(int i=0;i<2;i++){
            LinearLayout row=new LinearLayout(a);m.body.addView(row);
            for(int j=0;j<5;j++){
                String digit=String.valueOf((1+i*5+j)%10);
                Button b=a.action(row,digit,false,()->input.append(digit));
                b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(0,0,0,0);b.setLayoutParams(new LinearLayout.LayoutParams(0,a.dp(40),1));
            }
        }
        LinearLayout row=new LinearLayout(a);m.body.addView(row);
        a.action(row,"Apagar",false,()->{if(input.length()>0)input.getText().delete(input.length()-1,input.length());});
        Button enter=a.action(row,"Confirmar",true,()->{});
        enter.setOnClickListener(v->{
            if(System.currentTimeMillis()<locks.getLong("delay."+id,0)){a.tip("Aguarde para tentar novamente.");return;}
            String value=input.getText().toString();input.setText("");
            if(!value.matches("[0-9]{4,8}")){a.tip("Use de 4 a 8 números.");return;}
            char[] code=value.toCharArray();
            if(creating&&first[0]==null){first[0]=code;input.setHint("Repita o PIN");return;}
            if(creating&&!Arrays.equals(first[0],code)){a.tip("Os números não coincidem.");Arrays.fill(code,' ');return;}
            enter.setEnabled(false);
            a.worker.execute(()->{
                try{
                    String token=locks.getString(name,"");
                    byte[] salt=new byte[16];
                    if(creating)new SecureRandom().nextBytes(salt);else salt=Base64.getDecoder().decode(token.split(":")[0]);
                    PBEKeySpec spec=new PBEKeySpec(code,salt,210000,256);
                    byte[] hash=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
                    spec.clearPassword();
                    boolean ok=creating||MessageDigest.isEqual(hash,Base64.getDecoder().decode(token.split(":")[1]));
                    String text=Base64.getEncoder().encodeToString(salt)+":"+Base64.getEncoder().encodeToString(hash);
                    a.runOnUiThread(()->{
                        if(!m.dialog.isShowing()||a.isDestroyed())return;
                        enter.setEnabled(true);
                        if(!ok){
                            int fails=locks.getInt("fails."+id,0)+1;
                            locks.edit().putInt("fails."+id,fails).putLong("delay."+id,System.currentTimeMillis()+(fails>=5?30000:900)).apply();
                            a.tone(a.errorSound);a.tip("PIN incorreto.");return;
                        }
                        locks.edit().putString(name,text).remove("fails."+id).remove("delay."+id).apply();
                        if(creating)a.players.auto(false);
                        m.dialog.dismiss();granted.run();
                    });
                }catch(Exception problem){a.runOnUiThread(()->{m.dialog.dismiss();a.tip("PIN indisponível.");});}
                finally{Arrays.fill(code,' ');if(first[0]!=null)Arrays.fill(first[0],' ');}
            });
        });
        m.dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        m.show(false);
    }
}
