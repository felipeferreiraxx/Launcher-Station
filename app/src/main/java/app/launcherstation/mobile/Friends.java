package app.launcherstation.mobile;

import android.content.*;
import android.os.*;
import android.security.keystore.*;
import android.text.*;
import android.util.Base64;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** The social client is opt-in. An Android Keystore key protects the device credential.
 * No network during discovery, no contacts access and no global profile search. */
final class Friends {
    private final MainActivity a;
    private final SharedPreferences db;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final String alias;
    private boolean busy,announced;
    private String issued="";
    private long until;
    Friends(MainActivity activity){
        a=activity;db=a.getSharedPreferences("social."+a.players.storage(),0);alias="ls.social."+a.players.storage();
    }
    void shutdown(){worker.shutdown();}
    private String host(){return db.getString("host",a.getString(R.string.community_host));}
    private static boolean valid(String host){
        return host.length()<190&&host.matches("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:[.][a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)*[.][a-z]{2,24}");
    }
    private static JSONObject json(String... pairs){
        JSONObject obj=new JSONObject();
        try{for(int i=0;i<pairs.length;i+=2)obj.put(pairs[i],pairs[i+1]);}catch(JSONException invalid){throw new IllegalArgumentException();}
        return obj;
    }
    private static String hex(byte[] bytes){
        StringBuilder sb=new StringBuilder();
        for(byte b:bytes)sb.append(Character.forDigit((b&255)>>4,16)).append(Character.forDigit(b&15,16));
        return sb.toString();
    }
    private String credential(boolean enroll,String domain)throws Exception{
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
        String value=db.getString("saved","");
        if(!store.containsAlias(alias)){
            if(!enroll||!value.isEmpty())throw new IOException();
            KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            gen.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            gen.generateKey();
        }
        Key key=store.getKey(alias,null);Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        byte[] label=domain.getBytes(StandardCharsets.UTF_8);
        if(!value.isEmpty()){
            byte[] iv=Base64.decode(db.getString("iv",""),Base64.NO_WRAP);
            c.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,iv));c.updateAAD(label);
            return hex(c.doFinal(Base64.decode(value,Base64.NO_WRAP)));
        }
        if(!enroll)throw new IOException();
        byte[] token=new byte[32];new SecureRandom().nextBytes(token);
        c.init(Cipher.ENCRYPT_MODE,key);c.updateAAD(label);
        String enc=Base64.encodeToString(c.doFinal(token),Base64.NO_WRAP);
        if(!db.edit().putString("host",domain).putString("iv",Base64.encodeToString(c.getIV(),Base64.NO_WRAP)).putString("saved",enc).commit())throw new IOException();
        return hex(token);
    }
    private static class Failure extends IOException {final int code;Failure(int n){code=n;}}
    private JSONObject call(JSONObject data)throws Exception{
        String domain=host();if(!valid(domain))throw new IOException();
        String token=credential("join".equals(data.optString("op")),domain);
        HttpsURLConnection c=(HttpsURLConnection)new URL("https://"+domain+"/v1").openConnection();
        try{
            c.setConnectTimeout(6000);c.setReadTimeout(7500);c.setUseCaches(false);c.setInstanceFollowRedirects(false);
            c.setRequestMethod("POST");c.setRequestProperty("Content-Type","application/json");c.setDoOutput(true);
            c.setRequestProperty("Authorization","Bearer "+token);
            byte[] body=data.toString().getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(body.length);
            try(OutputStream out=c.getOutputStream()){out.write(body);}
            int status=c.getResponseCode();if(status!=200)throw new Failure(status);
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[2048];int n;
                while((n=in.read(buffer))!=-1){if(n+out.size()>65536)throw new IOException();out.write(buffer,0,n);}
                return new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
            }
        }finally{c.disconnect();}
    }
    private void send(Hub h,JSONObject data,Consumer<JSONObject> result){
        if(busy){a.tip("Aguarde a solicitação anterior.");return;}
        busy=true;
        int view=h.revision;String op=data.optString("op");
        worker.execute(()->{
            try{
                JSONObject reply=call(data);
                if("join".equals(op))db.edit().putBoolean("active",true).apply();
                if("delete".equals(op))db.edit().clear().apply();
                a.runOnUiThread(()->{
                    busy=false;if(a.hub==h&&h.section==10&&view==h.revision&&!a.isDestroyed())result.accept(reply);
                });
            }catch(Exception failure){
                int code=failure instanceof Failure?((Failure)failure).code:0;
                a.runOnUiThread(()->{
                    busy=false;if(a.hub!=h||h.section!=10||view!=h.revision||a.isDestroyed())return;
                    a.tip(code==409?"Convite indisponível ou limite atingido.":code==429?"Muitas tentativas. Aguarde um minuto.":
                        code==404?"Contato indisponível. Atualize a lista.":code==401?"Perfil indisponível neste servidor.":
                        code==400?"Revise os dados digitados.":"Sem conexão com o serviço. Tente novamente.");
                    if(!db.getBoolean("active",false))page(h);
                });
            }
        });
    }
    boolean configured(){return valid(host());}
    EditText input(Hub h,String hint,int max){
        EditText t=new EditText(a);t.setSingleLine();t.setHint(hint);t.setContentDescription(hint);t.setTextColor(Hub.WHITE);t.setHintTextColor(Hub.SOFT);
        t.setTypeface(a.regular);t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,h.px(16));
        t.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});
        t.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI|android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        t.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);h.slot(h.content,t,48,6);return t;
    }
    void page(Hub h){
        h.start("Amigos online",()->h.show(10));
        if(!db.getBoolean("active",false)){
            if(!valid(host())){
                h.note("O serviço online ainda não foi ativado nesta instalação. A biblioteca continua disponível offline.");
                h.row("Configurar servidor","Para quem hospeda uma instância de confiança",R.drawable.ic_gear,()->{
                    h.start("Servidor de amigos",()->page(h));
                    h.note("Use apenas o endereço HTTPS fornecido pelo administrador. O serviço recebe nomes e mensagens.");
                    EditText server=input(h,"Nome do servidor, sem https://",189);
                    h.row("Usar este servidor","",R.drawable.ic_check,()->{
                        String domain=server.getText().toString().trim().toLowerCase(Locale.ROOT);
                        if(!valid(domain)){a.tip("Endereço inválido.");return;}
                        db.edit().putString("host",domain).apply();page(h);
                    });
                });
                return;
            }
            h.note("Opcional   ·   "+host());
            h.note("O serviço guarda apelido, amizades e as últimas 30 mensagens de cada conversa. Mensagens não têm criptografia de ponta a ponta. O perfil é deste aparelho e pode ser acessado por quem usar este perfil local.");
            EditText nick=input(h,"Escolha um apelido",16);
            nick.setText(a.players.name(a.players.active));
            h.row("Ativar perfil online","Sem e-mail. Mostrar o jogo começa desligado.",R.drawable.ic_people,()->{
                String name=Players.normalize(nick.getText().toString());
                if(name.isEmpty()){a.tip("Use um apelido de até 16 caracteres.");return;}
                send(h,json("op","join","name",name),o->list(h,o));
            });
            h.row("Cancelar configuração","Apagar a credencial local não ativada",R.drawable.ic_close,()->{if(!busy){db.edit().clear().apply();page(h);}});
            return;
        }
        base(h);send(h,json("op","list"),r->list(h,r));
    }
    private void base(Hub h){
        h.row("Atualizar amigos","Toque para buscar solicitações e jogos",R.drawable.ic_refresh,()->page(h));
        h.row("Gerar convite","Uso único   ·   Válido por 10 minutos",R.drawable.ic_add,()->send(h,json("op","invite"),r->{
            issued=r.optString("code","");until=SystemClock.elapsedRealtime()+600000;
            h.start("Seu convite",()->page(h));h.note(issued).setTextIsSelectable(true);
            h.note("Compartilhe com uma pessoa de confiança. Aceite a solicitação depois de confirmar o apelido.");
            h.row("Copiar código","O código vence em 10 minutos",R.drawable.ic_add,()->{
                if(SystemClock.elapsedRealtime()<until){
                    a.getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Convite",issued));a.tip("Código copiado");
                }else a.tip("Convite expirado.");
            });
        }));
        h.row("Inserir convite","Adicionar alguém pelo código",R.drawable.ic_people,()->{
            h.start("Adicionar amigo",()->page(h));EditText field=input(h,"Código de 16 caracteres",16);
            h.row("Enviar solicitação","Quem enviou o convite precisa aceitar",R.drawable.ic_check,()->send(h,
                json("op","request","code",field.getText().toString().trim().toLowerCase(Locale.ROOT)),r->page(h)));
        });
        boolean share=db.getBoolean("share",false);
        h.row(share?"Ocultar jogo":"Mostrar jogo aos amigos","Somente jogos instalados. O aviso expira ao voltar ou em até 2 h.",R.drawable.ic_pad,()->{
            db.edit().putBoolean("share",!share).apply();
            if(share)status("");page(h);
        });
        h.row("Excluir perfil online","Remover contatos e conversas neste serviço",R.drawable.ic_close,()->{
            h.start("Excluir perfil online?",()->page(h));h.note("A exclusão também remove suas mensagens para os contatos.");
            h.row("Manter perfil","",R.drawable.ic_arrow,()->page(h));
            h.row("Confirmar exclusão","Não é possível desfazer",R.drawable.ic_close,()->send(h,json("op","delete"),r->page(h)));
        });
    }
    private void list(Hub h,JSONObject r){
        h.start("Amigos   ·   "+r.optString("name",""),()->h.show(10));
        JSONArray friends=r.optJSONArray("friends");int n=friends==null?0:Math.min(24,friends.length());
        if(n==0)h.note("Sem contatos ainda. Gere ou insira um convite.");
        for(int i=0;i<n;i++){
            JSONObject f=friends.optJSONObject(i);if(f==null)continue;
            boolean accepted=f.optInt("accepted")==1,incoming=f.optInt("incoming")==1;
            String id=f.optString("id"),game=f.optString("game"),nick=f.optString("name");
            String label=accepted?(game.isEmpty()?"Conversar":"Jogando   ·   "+game):incoming?"Solicitação recebida":"Aguardando aceite";
            h.row(nick,label,R.drawable.ic_people,()->{
                if(accepted)send(h,json("op","read","room",id),o->chat(h,id,nick,o));
                else {
                    h.start(nick,()->page(h));
                    if(incoming)h.row("Aceitar amizade","",R.drawable.ic_check,()->send(h,json("op","accept","room",id),o->page(h)));
                    remove(h,id);
                }
            });
        }
        base(h);
    }
    private void remove(Hub h,String id){
        h.row("Remover contato","Desfaz o vínculo e apaga o histórico",R.drawable.ic_close,()->{
            h.start("Remover contato?",()->page(h));
            h.row("Cancelar","",R.drawable.ic_arrow,()->page(h));
            h.row("Confirmar remoção","",R.drawable.ic_close,()->send(h,json("op","remove","room",id),r->page(h)));
        });
    }
    private void chat(Hub h,String id,String nick,JSONObject o){
        h.start(nick,()->page(h));
        EditText input=input(h,"Mensagem",240);
        String nonce=UUID.randomUUID().toString().replace("-","");
        h.row("Enviar mensagem","",R.drawable.ic_check,()->{
            String body=input.getText().toString().trim();
            if(!body.isEmpty())send(h,json("op","send","body",body,"room",id,"nonce",nonce),r->chat(h,id,nick,r));
        });
        h.row("Atualizar conversa","Mensagens mais recentes primeiro",R.drawable.ic_refresh,
            ()->send(h,json("op","read","room",id),r->chat(h,id,nick,r)));
        JSONArray entries=o.optJSONArray("notes");
        if(entries!=null)for(int i=0;i<Math.min(30,entries.length());i++){
            JSONObject item=entries.optJSONObject(i);if(item!=null)h.note((item.optInt("mine")==1?"Você":nick)+"   ·   "+item.optString("body")).setFocusable(true);
        }
        remove(h,id);
    }
    private void status(String game){
        worker.execute(()->{try{call(json("op","status","game",game));}catch(Exception offline){/* status has a server-side TTL */}});
    }
    void playing(MainActivity.Entry e){
        if(e!=null&&e.component!=null&&db.getBoolean("active",false)&&db.getBoolean("share",false)){
            announced=true;status(e.title);
        }
    }
    void returned(){if(announced){announced=false;status("");}}
}
