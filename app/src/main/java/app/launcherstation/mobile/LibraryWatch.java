package app.launcherstation.mobile;

import android.content.pm.LauncherApps;
import android.os.Process;
import android.os.UserHandle;

/** Only the current profile is queried, even on phones with work profiles. */
final class LibraryWatch extends LauncherApps.Callback {
    private final MainActivity host;
    private final LauncherApps apps;
    private final Runnable refresh;
    private boolean active,visibleChange;
    LibraryWatch(MainActivity h){
        host=h;apps=h.getSystemService(LauncherApps.class);
        refresh=()->{
            if(active&&!host.isDestroyed())host.scanPackages(visibleChange);
            visibleChange=false;
        };
    }
    void start(){
        if(apps==null||active)return;
        try{apps.registerCallback(this);active=true;}
        catch(RuntimeException ignored){/* onResume and manual refresh still work */}
    }
    void stop(){
        host.window.removeCallbacks(refresh);
        visibleChange=false;
        if(!active)return;
        active=false;
        try{apps.unregisterCallback(this);}catch(RuntimeException ignored){}
    }
    private void changed(UserHandle user,String... ids){
        if(!active||!Process.myUserHandle().equals(user))return;
        for(String id:ids){
            for(MainActivity.Entry e:host.games)if(id.equals(e.id)){visibleChange=true;break;}
            host.art.covers.remove(id);host.scenery.remove(id);
            if(host.lastScene.equals(id))host.changeScene(null,false);
        }
        host.window.removeCallbacks(refresh);
        host.window.postDelayed(refresh,320);
    }
    @Override public void onPackageAdded(String id,UserHandle user){changed(user,id);}
    @Override public void onPackageRemoved(String id,UserHandle user){changed(user,id);}
    @Override public void onPackageChanged(String id,UserHandle user){changed(user,id);}
    @Override public void onPackagesAvailable(String[] ids,UserHandle user,boolean replacing){changed(user,ids);}
    @Override public void onPackagesUnavailable(String[] ids,UserHandle user,boolean replacing){changed(user,ids);}
}
