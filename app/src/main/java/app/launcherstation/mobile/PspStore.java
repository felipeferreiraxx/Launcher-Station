package app.launcherstation.mobile;

import android.content.*;
import android.net.Uri;
import static app.launcherstation.mobile.PspRules.*;

final class PspStore {
    static final int INSTALL=717;
    private final MainActivity a;
    PspStore(MainActivity a){this.a=a;}
    MainActivity.Entry emulator(){
        MainActivity.Entry free=a.byId(EMULATOR);
        return free!=null?free:a.byId(GOLD);
    }
    boolean linked(){return a.byId(GAME)!=null;}
    static Intent installIntent(String caller){
        return new Intent(Intent.ACTION_VIEW,Uri.parse(URL)).setPackage(PLAY)
            .putExtra("overlay",true).putExtra("callerId",caller);
    }
    void install(){
        try{a.startActivityForResult(installIntent(a.getPackageName()),INSTALL);}
        catch(ActivityNotFoundException|SecurityException unavailable){listing();}
    }
    void listing(){a.openStore(Uri.parse(LISTING));}
    void primary(){
        if(emulator()==null){install();return;}
        MainActivity.Entry game=a.byId(GAME);
        if(game==null)a.imports.psp();else a.launch(game);
    }
    void openEmulator(){
        MainActivity.Entry item=emulator();
        if(item==null)install();else a.launch(item);
    }
    void missing(){
        new ConsoleMenu(a).options("Este jogo precisa do PPSSPP",
            new String[]{"Instalar PPSSPP pelo Google Play","Cancelar"},
            new int[]{R.drawable.ic_bag,R.drawable.ic_reset},i->{if(i==0)install();});
    }
}
