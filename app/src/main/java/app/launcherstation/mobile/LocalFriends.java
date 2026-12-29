package app.launcherstation.mobile;

import android.content.SharedPreferences;
import android.widget.EditText;
import org.json.*;
import java.util.Date;

/** Shared-device mailbox. Profiles are not Android security boundaries. */
final class LocalFriends {
    private final MainActivity a;
    private final SharedPreferences db;
    private final int self;
    LocalFriends(MainActivity a){
        this.a=a;self=a.players.storage();
        db=a.getSharedPreferences("household",0);
    }
    private String pair(int id){return Math.min(self,id)+"."+Math.max(self,id);}
    private boolean sharing(){return db.getBoolean("share."+self,false);}
    void played(MainActivity.Entry game){
        if(sharing()&&game!=null&&game.component!=null)db.edit().putString("last."+self,game.title).apply();
    }
    void show(Hub h){
        h.start("Amigos",null);
        h.note("Neste aparelho   ·   Convites e recados entre perfis locais. Qualquer pessoa que abra um desses perfis pode ler a conversa.");
        if(a.players.count()<2)h.row("Adicionar outro perfil","Escolha Adicionar usuário na próxima tela",R.drawable.ic_add,()->{a.closeCentral();a.showUsers(true,false,null);});
        for(int i=0;i<a.players.count();i++)if(a.players.storage(i)!=self){
            final int id=a.players.storage(i);
            String pair=pair(id);
            int state=db.getInt(pair,-1);
            String last=db.getString("last."+id,"");
            String detail=state==-1?"Convidar para amizade":state==self?"Convite enviado":state>=0?"Responder ao convite":
                db.getBoolean(pair+".unread."+self,false)?"Novo recado":last.isEmpty()?"Ver conversa":"Último jogo   ·   "+last;
            h.row(a.players.name(i),detail,R.drawable.ic_people,()->open(h,id));
        }
        h.row(sharing()?"Ocultar meu último jogo":"Compartilhar meu último jogo","Apenas com amigos deste aparelho, a partir da próxima partida",R.drawable.ic_pad,()->{
            db.edit().putBoolean("share."+self,!sharing()).remove("last."+self).apply();show(h);
        });
        if(!a.players.isGuest())h.row("Amigos online",a.friends.configured()?"Abrir serviço online":"Serviço não ativado",R.drawable.ic_people,()->a.friends.page(h));
    }
    private String display(int other){
        for(int i=0;i<a.players.count();i++)if(a.players.storage(i)==other)return a.players.name(i);
        return "Perfil removido";
    }
    private void open(Hub h,int other){
        String key=pair(other);int state=db.getInt(key,-1);
        h.start(display(other),()->show(h));
        if(state==-1){
            h.row("Enviar convite local","O outro perfil precisa aceitar",R.drawable.ic_people,()->{
                db.edit().putInt(key,self).apply();show(h);
            });return;
        }
        if(state>=0){
            if(state!=self)h.row("Aceitar convite","",R.drawable.ic_check,()->{db.edit().putInt(key,-2).apply();open(h,other);});
            h.row(state==self?"Cancelar convite":"Recusar convite","",R.drawable.ic_close,()->{db.edit().remove(key).apply();show(h);});return;
        }
        db.edit().remove(key+".unread."+self).apply();
        EditText field=a.friends.input(h,"Escreva um recado",240);
        JSONArray items;
        try{items=new JSONArray(db.getString("messages."+key,"[]"));}catch(JSONException invalid){items=new JSONArray();}
        final JSONArray notes=items;
        h.row("Enviar recado","As últimas 30 mensagens ficam neste dispositivo",R.drawable.ic_check,()->{
            String body=field.getText().toString().replaceAll("[\\p{Cc}\\p{Cf}]","").trim();
            if(body.isEmpty()){a.tip("Escreva uma mensagem.");return;}
            if(db.getInt(key,-1)!=-2){show(h);return;}
            notes.put(new JSONArray().put(self).put(body).put(System.currentTimeMillis()));
            while(notes.length()>30)notes.remove(0);
            db.edit().putString("messages."+key,notes.toString()).putBoolean(key+".unread."+other,true).apply();
            open(h,other);
        });
        for(int i=notes.length()-1;i>=0;i--){
            JSONArray note=notes.optJSONArray(i);if(note==null)continue;
            String sender=note.optInt(0)==self?"Você":display(other);
            h.note(sender+"   ·   "+java.text.DateFormat.getDateTimeInstance(3,3).format(new Date(note.optLong(2)))+"\n"+note.optString(1)).setFocusable(true);
        }
        h.row("Desfazer amizade","",R.drawable.ic_close,()->{
            h.start("Desfazer amizade?",()->open(h,other));
            h.row("Manter amizade","",R.drawable.ic_arrow,()->open(h,other));
            h.row("Remover e apagar recados","A conversa será removida para os dois perfis",R.drawable.ic_close,()->{
                db.edit().remove(key).remove("messages."+key).remove(key+".unread."+self).remove(key+".unread."+other).apply();
                show(h);
            });
        });
    }
}
