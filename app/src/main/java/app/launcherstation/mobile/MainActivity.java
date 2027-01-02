package app.launcherstation.mobile;

import android.app.Activity;
import android.app.Dialog;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import static app.launcherstation.mobile.LibraryRules.*;
import static app.launcherstation.mobile.InputRules.Option.*;

/** Local profiles. All package discovery stays on the device. */
public final class MainActivity extends Activity {
    private static final int WHITE=0xfff6faff, MUTED=0xffc6d8eb, ICE=0xfff5f7fb;
    private static final String[] profiles={"Toque", "Controle", "Teclado", "Mouse"};
    static final class Entry {
        final String id, title;
        final ComponentName component;
        Entry(String pkg,String name,ComponentName c){id=pkg;title=name;component=c;}
    }
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final List<Entry> all=new ArrayList<>(), games=new ArrayList<>();
    final GameArt art=new GameArt(this);
    final GameImports imports=new GameImports(this);
    final PspStore psp=new PspStore(this);
    final ExecutorService images=Executors.newSingleThreadExecutor();
    StationIntro intro;
    private boolean chimeLoaded;
    boolean loginLoaded;
    ProfileArrival arrival;
    private float[] nextOrigin;
    private int skipped=-1;
    void startChime(){if(chimeLoaded&&intro!=null)intro.soundReady();}
    void previewIntro(){
        if(intro!=null)return;
        if(!android.animation.ValueAnimator.areAnimatorsEnabled()){tip("As animações estão desligadas no Android.");return;}
        input.release();
        intro=new StationIntro(this);window.addView(intro,new FrameLayout.LayoutParams(-1,-1));intro.start();
    }
    void opened(StationIntro source){
        if(intro!=source)return;
        intro=null;
        if(userScreen!=null){
            userScreen.reveal();
            UserScreen owner=userScreen;
            owner.postDelayed(()->prepareMenu(owner),520);
        }
        if(arrival!=null)arrival.begin();
        ambience.invalidate();
    }
    final GameLauncher launcher=new GameLauncher(this);
    int bootSound,tabSound,catalogFilter,gameSound;
    Journal journal;
    Hub hub;
    Ambience ambience;
    LivingRoom room;
    Album album;
    View dim,shade;
    private void revealHome(boolean visible){
        int status=visible?View.VISIBLE:View.INVISIBLE;
        backdrop.setVisibility(status);fade.setVisibility(status);shade.setVisibility(status);
        dim.setVisibility(status);ambience.setVisibility(status);
        home.setVisibility(visible?View.VISIBLE:View.GONE);
    }
    int wallpaper(){return new int[]{R.drawable.orbit,R.drawable.horizon,R.drawable.ambient,R.drawable.wave}[option(WALL)];}
    float soundRate(){return option(AUDIOSET)==1?.82f:option(AUDIOSET)==2?1.18f:1f;}
    void central(int section){
        if(hub!=null||userScreen!=null||panel!=null||launcher.busy())return;
        input.release();tone(openSound);
        hub=new Hub(this);revealHome(false);window.addView(hub,new FrameLayout.LayoutParams(-1,-1));
        hub.show(section);updateBack();
    }
    void closeCentral(){
        if(hub==null)return;
        input.release();window.removeView(hub);hub=null;revealHome(true);
        render();ambience.invalidate();
    }
    SharedPreferences prefs;
    Players players;
    Friends friends;
    LocalFriends house;
    ProfileAccess access;
    Soundscape score;
    int loginSound,alertSound,downloadSound,errorSound,exitSound;
    void notifyLocal(String message){
        prefs.edit().putString("inbox",message+"\n"+shortInbox()).apply();
    }
    private String shortInbox(){
        String old=prefs.getString("inbox","");
        int end=0;
        for(int i=0;i<8;i++){end=old.indexOf('\n',end);if(end<0)return old;end++;}
        return old.substring(0,end);
    }
    UserScreen userScreen;
    boolean switching;
    SoundPool sounds;
    int click,move,page,revision,openSound,backSound,starSound;
    final AccessoryInput input=new AccessoryInput(this);
    LibraryWatch watch;
    AccessoryPanel panel;
    Runnable releaseBack;
    Typeface regular,bold;
    int libraryFilter,folder;
    static final String[] SHELVES={"Todos os jogos","Para jogar","Multijogador","Campanha","Concluídos"};
    void folderMenu(Entry e){
        String[] labels=SHELVES.clone();if(e!=null)labels[0]="Remover da pasta";
        new ConsoleMenu(this).options(e==null?"Minhas pastas":"Mover para a pasta",labels,
            new int[]{R.drawable.ic_library,R.drawable.ic_play,R.drawable.ic_people,R.drawable.ic_pad,R.drawable.ic_check},i->{
                if(e==null){folder=i;libraryFilter=0;}
                else{prefs.edit().putInt("folder."+e.id,i).apply();tip(i==0?"Jogo sem pasta":"Salvo em "+SHELVES[i]);}
                render();
            });
    }
    boolean padMode,keyMode;
    StationHome home;
    ImageView backdrop,fade;
    String lastScene=""; volatile int sceneTicket;
    final android.util.LruCache<String,Bitmap> scenery=new android.util.LruCache<>(2);
    @android.annotation.TargetApi(33)
    private static final class NewBack {
        static Runnable listen(MainActivity activity){
            android.window.OnBackInvokedDispatcher d=activity.getOnBackInvokedDispatcher();
            android.window.OnBackInvokedCallback cb=activity::navigateBack;
            d.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,cb);
            return ()->d.unregisterOnBackInvokedCallback(cb);
        }
    }
    void updateBack(){
        if(Build.VERSION.SDK_INT<33)return;
        if(hub!=null||launcher.busy()||userScreen!=null||arrival!=null||panel!=null||page!=0){
            if(releaseBack==null)releaseBack=NewBack.listen(this);
        }else if(releaseBack!=null){releaseBack.run();releaseBack=null;}
    }
    ControlPrefs controls;
    
    boolean loaded,scanFailed;
    String selected="";
    
    FrameLayout window,menuLayer;
    ProfileKeys editor;
    Dialog dialog;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        players=new Players(getSharedPreferences("players",MODE_PRIVATE));
        if(state==null&&players.isGuest()){
            ProfileAccess.erase(this,players.active);players=new Players(getSharedPreferences("players",0));
        }
        prefs=getSharedPreferences(Players.library(players.storage()),MODE_PRIVATE);
        access=new ProfileAccess(this);friends=new Friends(this);house=new LocalFriends(this);
        boolean changed=state!=null&&state.getInt("player",0)!=players.storage();
        float[] origin=changed?state.getFloatArray("entryOrigin"):null;
        if(changed)state=new Bundle();
        controls=new ControlPrefs(prefs);
        controls.retireBuiltins();journal=new Journal(this);album=new Album(this);room=new LivingRoom(this);
        selected=prefs.getString("last","");
        if(state!=null){selected=state.getString("selected",""); page=Math.max(0,Math.min(2,state.getInt("page")));
            folder=Math.max(0,Math.min(SHELVES.length-1,state.getInt("folder")));
            libraryFilter=Math.max(0,Math.min(4,state.getInt("libraryFilter")));
            catalogFilter=Math.max(0,Math.min(6,state.getInt("catalogFilter")));}
        sounds=new SoundPool.Builder().setMaxStreams(3).setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build()).build();
        click=sounds.load(this,R.raw.confirm,1); move=sounds.load(this,R.raw.move,1);
        openSound=sounds.load(this,R.raw.panel,1);
        backSound=sounds.load(this,R.raw.back,1);
        starSound=sounds.load(this,R.raw.favorite,1);
        tabSound=sounds.load(this,R.raw.tab,1);
        boolean splash=state==null&&option(INTRO)!=0&&option(REDUCE)==0&&android.animation.ValueAnimator.areAnimatorsEnabled();
        sounds.setOnLoadCompleteListener((pool,id,status)->{
            if(status!=0||isDestroyed())return;
            if(id==bootSound){chimeLoaded=true;startChime();}
            if(id==loginSound){loginLoaded=true;if(arrival!=null)arrival.soundReady();}
        });
        gameSound=sounds.load(this,R.raw.game_start,1);
        bootSound=sounds.load(this,R.raw.startup,1);
        loginSound=sounds.load(this,R.raw.signin,1);alertSound=sounds.load(this,R.raw.notice,1);
        downloadSound=sounds.load(this,R.raw.complete,1);errorSound=sounds.load(this,R.raw.error,1);exitSound=sounds.load(this,R.raw.sleep,1);
        score=new Soundscape(this);
        regular=getResources().getFont(R.font.dm_regular);bold=getResources().getFont(R.font.dm_bold);
        window=new FrameLayout(this);
        window.setBackgroundColor(0xff060d19);
        // Keep the scene and the game shelf in a single compositing layer during sign-in.
        menuLayer=new FrameLayout(this);
        window.addView(menuLayer,new FrameLayout.LayoutParams(-1,-1));
        backdrop=new ImageView(this);fade=new ImageView(this);
        for(ImageView v:new ImageView[]{backdrop,fade}){
            v.setScaleType(ImageView.ScaleType.CENTER_CROP);
            menuLayer.addView(v,new FrameLayout.LayoutParams(-1,-1));
        }
        shade=new StationHome.Shade(this);menuLayer.addView(shade,new FrameLayout.LayoutParams(-1,-1));
        dim=new View(this);menuLayer.addView(dim,new FrameLayout.LayoutParams(-1,-1));
        ambience=new Ambience(this);menuLayer.addView(ambience,new FrameLayout.LayoutParams(-1,-1));
        home=new StationHome(this);
        menuLayer.addView(home,new FrameLayout.LayoutParams(-1,-1));
        window.setOnApplyWindowInsetsListener((view,insets)->{
            if(Build.VERSION.SDK_INT>=28){
                android.view.DisplayCutout cut=insets.getDisplayCutout();
                int l=cut==null?0:cut.getSafeInsetLeft(),r=cut==null?0:cut.getSafeInsetRight();
                int pad=Math.max(0,Math.max(l,r)-dp(24));
                home.setPadding(pad,0,pad,0);
            }
            return insets;
        });
        setContentView(window);
        watch=new LibraryWatch(this);
        immersive();
        backdrop.setImageResource(wallpaper());
        if(state!=null){album.target=state.getString("albumTarget","");imports.target=state.getString("target","");imports.mode=state.getInt("mode");}
        if(state!=null){
            if(state.containsKey("panel"))openSettings(state.getString("panel",""),
                state.getString("title",""),state.getInt("section"));
            if(panel!=null&&panel.section==0&&state.getBoolean("padTest"))panel.beginTest();
        }
        render();
        boolean authorized=access.justUnlocked();
        if(!authorized&&access.locked(players.active)){
            if(panel!=null)closeSettings();
            showUsers(false,false,null);
        }else if(state==null&&!players.auto())showUsers(false,false,null);
        else if(state!=null&&state.getBoolean("picker")&&panel==null)showUsers(state.getBoolean("canReturn"),false,state);
        if(state!=null&&state.containsKey("central")&&panel==null&&userScreen==null)central(state.getInt("central"));
        // Only a verified hand-off or a cold automatic login is a new session.
        if(userScreen==null&&(authorized||(state==null&&players.auto())))arrive(null,origin,splash);
        if(splash)previewIntro();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        switch(request){
            case GameImports.EXPORT:imports.exportResult(result,data);break;
            case GameLauncher.PS2_RESULT:launcher.returnedPs2(result,data);break;
            case PspStore.CLOUD:psp.result(result,data);break;
            case Album.PICK:album.result(result,data);break;
            case GameImports.PS2:case GameImports.PSP:case GameImports.ART:case GameImports.GAME:
                imports.result(request,result,data);break;
            default:break;
        }
    }
    private void immersive(){immersive(getWindow());}
    void immersive(Window window){
        window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        if(Build.VERSION.SDK_INT>=30){
            WindowInsetsController c=window.getInsetsController();
            if(c!=null){c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);c.hide(WindowInsets.Type.systemBars());}
        }
    }
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(focus){immersive();if(ambience!=null)ambience.invalidate();}
        else{input.release();launcher.lostFocus();}
    }
    @Override protected void onStart(){super.onStart();watch.start();input.start();}
    @Override protected void onPause(){
        if(arrival!=null)arrival.finish();
        if(intro!=null)intro.finish();
        if(editor!=null)editor.cancel();
        score.pause();room.pause();skipped=-1;ambience.awake(false);launcher.pause();input.release();super.onPause();
    }
    @Override protected void onStop(){launcher.stop();watch.stop();input.stop();super.onStop();}
    @Override protected void onResume(){super.onResume();input.release();input.refresh();immersive();launcher.resume();journal.returned();friends.returned();room.resume();score.resume();ambience.awake(true);scan();}
    boolean atHome(){return hub==null&&!launcher.busy()&&userScreen==null&&!switching&&panel==null&&page==0&&(dialog==null||!dialog.isShowing());}
    void changeScene(Entry item,boolean animate){
        if(option(WALL)!=0)item=null;
        if(item==null){
            if(!lastScene.isEmpty()){
                sceneTicket++;lastScene="";fade.animate().cancel();fade.setImageDrawable(null);
                backdrop.setImageResource(wallpaper());
            }
            return;
        }
        Entry e=item;
        if(lastScene.equals(e.id))return;
        int ticket=++sceneTicket;
        lastScene=e.id;
        Bitmap cached=scenery.get(e.id);
        if(cached!=null){displayScene(cached,animate);return;}
        worker.execute(()->{
            if(sceneTicket!=ticket)return;
            Bitmap picture;
            try{
                picture=art.load(e,true);
                if(picture==null)throw new IllegalArgumentException();
            }catch(RuntimeException|OutOfMemoryError ex){
                runOnUiThread(()->{if(!isDestroyed()&&sceneTicket==ticket)changeScene(null,false);});return;
            }
            runOnUiThread(()->{
                if(isDestroyed()||sceneTicket!=ticket)return;
                scenery.put(e.id,picture);displayScene(picture,animate);
            });
        });
    }
    private void displayScene(Bitmap art,boolean animate){
        fade.animate().cancel();
        if(animate&&backdrop.getDrawable()!=null){
            fade.setImageDrawable(backdrop.getDrawable());fade.setAlpha(1f);
            fade.animate().alpha(0f).setDuration(295).withEndAction(()->fade.setImageDrawable(null)).start();
        }else{fade.setAlpha(0f);fade.setImageDrawable(null);}
        backdrop.setImageBitmap(art);
    }
    @Override public void onTrimMemory(int level){
        super.onTrimMemory(level);
        if(level>=TRIM_MEMORY_RUNNING_LOW){scenery.evictAll();art.covers.evictAll();}
    }
    @Override protected void onSaveInstanceState(Bundle out){
        if(hub!=null)out.putInt("central",hub.section);
        out.putString("albumTarget",album.target);
        out.putInt("player",players.storage());
        if(nextOrigin!=null)out.putFloatArray("entryOrigin",nextOrigin);
        if(userScreen!=null&&!switching)userScreen.save(out);
        out.putString("target",imports.target);out.putInt("mode",imports.mode);
        out.putString("selected",selected); out.putInt("page",page);
        out.putInt("folder",folder);out.putInt("libraryFilter",libraryFilter);out.putInt("catalogFilter",catalogFilter);
        if(panel!=null){
            out.putBoolean("padTest",panel.testing&&panel.section==0);
            out.putString("panel",panel.game);out.putString("title",panel.title);out.putInt("section",panel.section);
        }
        super.onSaveInstanceState(out);
    }
    @Override protected void onDestroy(){
        imports.own.cancel();psp.cancel();
        launcher.stop();room.catalog.stop();room.pause();
        if(dialog!=null)dialog.dismiss();
        if(releaseBack!=null){releaseBack.run();releaseBack=null;}
        input.release();revision++;sceneTicket++; score.release();friends.shutdown();images.shutdownNow();worker.shutdownNow(); sounds.release(); super.onDestroy();
    }
    void scan(){scan(false,false);}
    void scanPackages(boolean visibleChange){scan(true,visibleChange);}
    private void scan(boolean packages,boolean visibleChange){
        final int ticket=++revision;
        worker.execute(()->{
            List<Entry> results=new ArrayList<>();
            Set<String> seen=new HashSet<>(), found=new HashSet<>();
            PackageManager pm=getPackageManager();
            boolean error=false;
            try {
                Intent probe=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                for(ResolveInfo item:pm.queryIntentActivities(probe,0)){
                    ActivityInfo a=item.activityInfo;
                    if(a==null || !a.enabled || !a.exported || !a.applicationInfo.enabled ||
                       getPackageName().equals(a.packageName) || !seen.add(a.packageName)) continue;
                    String name=a.packageName;
                    try {
                        String label=String.valueOf(item.loadLabel(pm)).replaceAll("[\\p{Cc}\\p{Cf}]"," ").trim();
                        if(!label.isEmpty()) name=ImportRules.shorten(label);
                    } catch(RuntimeException ignored) { /* Package disappeared during scan. */ }
                    results.add(new Entry(a.packageName,name,new ComponentName(a.packageName,a.name)));
                    if(a.applicationInfo.category==ApplicationInfo.CATEGORY_GAME ||
                      (a.applicationInfo.flags & ApplicationInfo.FLAG_IS_GAME)!=0) found.add(a.packageName);
                }
                results.sort(Comparator.comparing(e->e.title,String.CASE_INSENSITIVE_ORDER));
            } catch (RuntimeException ex){error=true;}
            try{imports.collect(results);}catch(RuntimeException ex){error=true;}
            boolean failed=error;
            runOnUiThread(()->applyScan(ticket,results,found,failed,packages,visibleChange));
        });
    }
    void applyScan(int ticket,List<Entry> results,Set<String> found,boolean failed,
                   boolean packages,boolean visibleChange){
        if(ticket!=revision||isDestroyed())return;
        // Replacing the attached scroll view sends ACTION_CANCEL to a live drag.
        // Defer the model and the view together, and discard superseded scans.
        if(arrival!=null&&loaded){
            // Coalesce package notifications. The first library load may still fill an empty shelf.
            arrival.afterLogin=()->applyScan(ticket,results,found,failed,packages,visibleChange);
            return;
        }
        if(atHome()&&home.railBusy()){
            window.postDelayed(()->applyScan(ticket,results,found,failed,packages,visibleChange),64);
            return;
        }
        // Resume and manual refresh can finish after a swipe, just like a package callback.
        boolean showing=loaded&&atHome()&&home.hasRail();
        Rail.Tool shortcut=showing?home.shortcutForScan():null;
        boolean keep=packages&&showing&&!visibleChange&&!failed&&!scanFailed;
        List<Entry> before=keep?new ArrayList<>(games):null;
        loaded=true;scanFailed=failed;
        if(!failed){
            if(keep){
                // The play button and artwork callbacks refer to the original Entry.
                Map<String,Entry> visible=new HashMap<>();
                for(Entry e:before)visible.put(e.id,e);
                for(int i=0;i<results.size();i++){
                    Entry item=results.get(i),old=visible.get(item.id);
                    if(old!=null&&old.title.equals(item.title)&&Objects.equals(old.component,item.component))
                        results.set(i,old);
                }
            }
            classified.clear();classified.addAll(found);
            all.clear();all.addAll(results);
        }
        filter();
        if(keep&&games.equals(before))return;
        render(shortcut);
        if(hub!=null)hub.loaded();
    }
    final Set<String> classified=new HashSet<>();
    static boolean downloaded(String id){
        return id.startsWith("@file.psp.store.")||id.startsWith("@file.ps2.iso.store.");
    }
    void filter(){
        games.clear();
        boolean kept=false;
        for(Entry e:all){
            if(!include(e.id,getPackageName(),classified.contains(e.id),flag("add.",e.id),flag("hide.",e.id)))continue;
            games.add(e);
            if(e.id.equals(selected))kept=true;
        }
        if(!loaded)return;
        if(journal.saving())games.sort(Comparator.comparingLong((Entry e)->journal.last(e.id)).reversed());
        // Keep pinned games first. Downloads form one stable block with the newest first.
        games.sort(Comparator.comparingInt((Entry e)->flag("pin.",e.id)?0:downloaded(e.id)?1:2)
            .thenComparingLong(e->downloaded(e.id)?-prefs.getLong("downloaded."+e.id,0):0)
            .thenComparing(e->downloaded(e.id)?e.title:"",String.CASE_INSENSITIVE_ORDER));
        String old=selected;
        selected=resolve(old,kept,games.isEmpty()?"":games.get(0).id);
        if(!old.equals(selected)&&!scanFailed&&prefs.contains("last")){
            SharedPreferences.Editor edit=prefs.edit();
            if(selected.isEmpty())edit.remove("last");else edit.putString("last",selected);
            edit.apply();
        }
        if(games.isEmpty()||byId(lastScene)==null)changeScene(null,false);
    }
    int installedCount(){
        int n=0;
        for(Entry e:games)if(e.component!=null)n++;
        return n;
    }
    Entry byId(String id){for(Entry e:all)if(e.id.equals(id))return e;return null;}
    Entry current(){for(Entry e:games)if(e.id.equals(selected))return e;return null;}
    boolean flag(String prefix,String id){return prefs.getBoolean(prefix+id,false);}
    int option(InputRules.Option key){
        if(room!=null){
            if(key==TV&&room.dock&&controls.get("",DOCK)==1)return 1;
            if(key==REDUCE&&room.economy())return 1;
        }
        return controls.get(panel!=null?panel.game:page!=2&&!games.isEmpty()?selected:"",key);
    }
    private long lastMove;
    void tone(int id){
        if(id==move){
            long now=SystemClock.uptimeMillis();
            if(now-lastMove<54)return;
            lastMove=now;
        }
        if(option(MUTE)==1 || ((id==move||id==tabSound) && option(NAV)==0))return;
        int gain=id==gameSound?option(GAME_GAIN):id==starSound?option(AWARD_GAIN):id==bootSound?option(BOOT_GAIN):100;
        float v=InputRules.volume(option(LEVEL),gain,id==move?.56f:id==bootSound?1f:.76f);
        if(v>0)sounds.play(id,v,v,1,0,soundRate());
    }
    void tip(String text){Toast.makeText(this,text,Toast.LENGTH_SHORT).show();}
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    TextView label(LinearLayout parent,String text,int size,int color){
        TextView v=new TextView(this);
        v.setTypeface(regular);v.setText(text); v.setTextSize(size); v.setTextColor(color);
        v.setShadowLayer(7,0,2,0xff000000); v.setPadding(dp(6),dp(4),dp(6),dp(4));
        parent.addView(v); return v;
    }
    Drawable capsule(int fill,int border,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(dp(radius));
        g.setStroke(dp(2),border);return g;
    }
    void focusStyle(View b,int fill,int border,int radius){
        StateListDrawable bg=new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_focused},capsule(fill,ICE,radius));
        bg.addState(new int[]{android.R.attr.state_pressed},capsule(fill,WHITE,radius));
        bg.addState(new int[]{android.R.attr.state_hovered},capsule(0x19ffffff,0x96ffffff,radius));
        bg.addState(new int[]{},capsule(fill,border,radius));b.setBackground(bg);
    }
    Button action(LinearLayout parent,String name,boolean active,Runnable onClick){
        Button b=new Button(this);
        b.setTypeface(regular);b.setAllCaps(false); b.setText(name); b.setTextSize(15);
        b.setTextColor(active?0xff09162a:WHITE);b.setPadding(dp(16),0,dp(16),0);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(dp(48));
        focusStyle(b,active?WHITE:0xd219293f,0,28);
        b.setSoundEffectsEnabled(false);
        b.setOnClickListener(v->{ tone(click);onClick.run(); });
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);
        p.setMargins(dp(4),dp(4),dp(4),dp(4));parent.addView(b,p); return b;
    }
    void render(){render(null);}
    private void render(Rail.Tool shortcut){
        updateBack();ambience.refresh();dim.setBackgroundColor(new int[]{0,0x32000717,0x66000717}[option(DIM)]);
        home.refresh(shortcut);
    }
    void restyle(){
        sceneTicket++;lastScene="";fade.animate().cancel();fade.setImageDrawable(null);
        backdrop.setImageResource(wallpaper());render();
    }
    void select(Entry e){
        if(!games.contains(e))return;
        boolean changed=!selected.equals(e.id)||home.onTool();
        if(changed){tone(move);prefs.edit().putString("last",e.id).apply();}
        selected=e.id;
        home.updateSelection(changed);
    }
    void favorite(Entry e){
        if(access.limited()){access.require(players.active,()->saveFavorite(e));return;}
        saveFavorite(e);
    }
    private void saveFavorite(Entry e){
        tone(starSound);prefs.edit().putBoolean("star."+e.id,!flag("star.",e.id)).apply();
        if(page==0)home.updateSelection(false);else render();
    }
    int profile(Entry e){return Math.max(0,Math.min(3,prefs.getInt("input."+e.id,0)));}
    String profileName(Entry e){return profiles[profile(e)];}
    void profileDialog(Entry e){
        new ConsoleMenu(this).options("Acessório preferido",profiles,
            new int[]{R.drawable.ic_phone,R.drawable.ic_pad,R.drawable.ic_keyboard,R.drawable.ic_mouse},
            i->{prefs.edit().putInt("input."+e.id,i).apply();render();tip(profiles[i]+" preferido. O jogo usa os próprios comandos.");});
    }
    void gameOptions(Entry e){
        if(access.restrict(e))return;
        boolean file=e.component==null;
        boolean offline=file&&PspRules.privateCopy(prefs.getString("doc."+e.id,""));
        String[] items={"Capa e fundo","Configurar acessórios",
                "Acessório preferido · "+profileName(e),flag("star.",e.id)?"Desfavoritar":"Favoritar",
                "Organizar em pasta",offline?"Remover cópia baixada":file?"Remover atalho":"Ocultar da biblioteca",PairMenu.supports(e)?"Dois jogadores":"Selo 2P na biblioteca"};
        int[] icons={R.drawable.ic_display,R.drawable.ic_gear,R.drawable.ic_pad,R.drawable.ic_heart,R.drawable.ic_library,R.drawable.ic_close,R.drawable.ic_pad};
        if(offline&&downloaded(e.id)&&!access.limited()){
            items=Arrays.copyOf(items,8);items[7]="Salvar cópia no celular";
            icons=Arrays.copyOf(icons,8);icons[7]=R.drawable.ic_download;
        }
        new ConsoleMenu(this).options(e.title,items,icons,i->{
                    if(i==7){imports.export(e);return;}
                    if(i==6){if(PairMenu.supports(e))new PairMenu(this,e).show();else{boolean mark=PairMenu.badge(this,e).isEmpty();prefs.edit().putBoolean("duo."+e.id,mark).apply();render();tip(mark?"Marcado como 2P. O jogo externo controla os jogadores.":"Selo removido");}return;}
                    if(i==0)imports.design(e);
                    else if(i==1)showSettings(e.id,e.title);
                    else if(i==2)profileDialog(e);
                    else if(i==3)favorite(e);
                    else if(i==4)folderMenu(e);
                    else if(offline)new ConsoleMenu(this).options("Apagar só a cópia da Station?",
                        new String[]{"Cancelar","Apagar cópia offline"},new int[]{R.drawable.ic_close,R.drawable.ic_library},
                        choice->{if(choice==1)imports.remove(e);});
                    else if(file)imports.remove(e);
                    else{prefs.edit().putBoolean("hide."+e.id,true).apply();filter();render();tip("Restaure em Adicionar jogo");}
                });
    }
    boolean usedByAnotherPlayer(String id,String uri){
        for(int i=0;i<players.count();i++)if(album.store(i).getAll().containsValue(uri))return true;
        for(int i=0;i<players.count();i++){
            for(Map.Entry<String,?> f:getSharedPreferences(Players.library(players.storage(i)),MODE_PRIVATE).getAll().entrySet())
                if(f.getKey().startsWith("doc.")&&uri.equals(f.getValue())&&
                    (i!=players.active||!f.getKey().equals("doc."+id)))return true;
        }
        return false;
    }
    private boolean preparedMenu;
    private void prepareMenu(UserScreen owner){
        if(userScreen!=owner||!owner.isAttachedToWindow()||!owner.isOpaque()||
                intro!=null||!loaded||!home.hasRail()||owner.editing()||preparedMenu||
                access.locked(players.active)||!ProfileArrival.canCache(menuLayer)||
                option(REDUCE)!=0||!android.animation.ValueAnimator.areAnimatorsEnabled())return;
        // One natural render behind the opaque chooser. No synchronous buildLayer, no
        // bitmap of the user's library and no input/accessibility path into the shelf.
        preparedMenu=true;
        menuLayer.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        menuLayer.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        if(home.profileButton!=null)home.profileButton.setAlpha(0f);
        menuLayer.setLayerType(View.LAYER_TYPE_HARDWARE,null);
        revealHome(true);
        Runnable hide=()->{
            if(userScreen==owner&&preparedMenu)menuLayer.setAlpha(0f);
        };
        if(Build.VERSION.SDK_INT>=29)menuLayer.getViewTreeObserver().registerFrameCommitCallback(hide);
        else menuLayer.postOnAnimation(()->menuLayer.postOnAnimation(hide));
    }
    void releaseMenu(){
        menuLayer.setAlpha(1f);
        if(menuLayer.getLayerType()==View.LAYER_TYPE_HARDWARE)menuLayer.setLayerType(View.LAYER_TYPE_NONE,null);
        if(!preparedMenu)return;
        preparedMenu=false;
        menuLayer.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        menuLayer.setDescendantFocusability(ViewGroup.FOCUS_BEFORE_DESCENDANTS);
    }
    void showUsers(boolean back,boolean edit,Bundle state){
        if(switching||userScreen!=null||panel!=null)return;
        if(back&&players.isGuest()){access.endGuest();return;}
        input.release();
        revealHome(false);
        // Lay out the shelf while the opaque picker is visible. Keep it inaccessible.
        home.setVisibility(View.INVISIBLE);
        userScreen=new UserScreen(this,back,edit,state);
        window.addView(userScreen,new FrameLayout.LayoutParams(-1,-1));
        UserScreen owner=userScreen;
        owner.postDelayed(()->prepareMenu(owner),600);
        updateBack();
    }
    void enter(int id){
        if(userScreen==null||switching)return;
        access.require(id,()->enterVerified(id));
    }
    void returnFromUsers(){
        if(switching||userScreen==null)return;
        access.require(players.active,()->{
            if(switching||userScreen==null)return;
            input.release();window.removeView(userScreen);userScreen=null;releaseMenu();
            revealHome(true);render();home.finishArrival();
        });
    }
    private void enterVerified(int id){
        if(switching||userScreen==null||!players.activate(id))return;
        input.release();
        float[] origin=userScreen.portraitOrigin(id);
        if(id!=players.active){
            nextOrigin=origin;access.handoff(id);switching=true;
            recreate();return;
        }
        UserScreen picker=userScreen;userScreen=null;
        revealHome(true);
        arrive(picker,origin,false);
        if(!home.hasRail()||picker.editing())render();
        else{
            home.profileButton.setAlpha(arrival==null?1f:0f);
            updateBack();
            if(arrival==null){home.finishArrival();ambience.invalidate();}
        }
    }
    private void arrive(UserScreen picker,float[] origin,boolean waitForIntro){
        if(option(REDUCE)!=0||!android.animation.ValueAnimator.areAnimatorsEnabled()){
            releaseMenu();
            if(picker!=null)window.removeView(picker);
            if(loginLoaded)tone(loginSound);
            return;
        }
        switching=true;
        if(picker!=null)picker.retire(players.active);
        home.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        arrival=new ProfileArrival(this,picker,origin);
        window.addView(arrival,new FrameLayout.LayoutParams(-1,-1));
        updateBack();
        if(!waitForIntro)arrival.begin();
    }
    void endArrival(ProfileArrival source){
        if(arrival!=source)return;
        window.removeView(source);arrival=null;switching=false;
        home.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        home.finishArrival();updateBack();ambience.invalidate();
        if(source.afterLogin!=null)window.postOnAnimation(source.afterLogin);
    }
    void profileMenu(){
        if(players.isGuest()){access.endGuest();return;}
        new ConsoleMenu(this).options(players.name(players.active),new String[]{"Trocar usuário","Editar perfil",
            players.auto()?"Desativar entrada automática":"Ativar entrada automática","Favoritos","Arquivos importados","Configurações","PIN e controle parental","Excluir este perfil"},
            new int[]{R.drawable.ic_home,R.drawable.ic_tune,R.drawable.ic_power,R.drawable.ic_heart,R.drawable.ic_library,R.drawable.ic_gear,R.drawable.ic_tune,R.drawable.ic_close},i->{
                if(i<2)showUsers(true,i==1,null);
                else if(i==2){if(access.locked(players.active)){tip("Desative o PIN primeiro.");return;}players.auto(!players.auto());tip(players.auto()?"Entrada automática ativada":"Escolha o usuário ao iniciar");}
                else if(i<5){libraryFilter=i==3?1:3;tab(1);}
                else if(i==5)settings();
                else if(i==6)access.options();else access.delete();
            });
    }
    void quick(){new ConsoleMenu(this).quick();}
    void tab(int target){
        int nextPage=Math.floorMod(target,3);
        if(nextPage==2&&access.limited()){tip("Loja bloqueada neste perfil.");return;}
        if(page!=nextPage){tone(tabSound);folder=0;}
        page=nextPage;if(page!=0)room.catalog.entered();filter();render();
    }
    void choose(){if(access.limited()){tip("Importação bloqueada neste perfil.");return;}imports.addMenu();}
    void lookup(boolean add){if(add&&access.limited()){tip("Importação bloqueada.");return;}new ConsoleMenu(this).lookup(add);}
    void toggleSound(){
        boolean muted=option(MUTE)==1||option(LEVEL)==0;
        controls.put("",MUTE,muted?0:1);
        if(muted&&option(LEVEL)==0)controls.put("",LEVEL,65);
        score.sync();if(muted)tone(click);
        render();
    }
    void settings(){showSettings("","");}
    void showSettings(String game,String title){
        if(panel!=null)return;
        tone(openSound);
        openSettings(game,title,0);
    }
    void openSettings(String game,String title,int section){
        input.release();panel=new AccessoryPanel(this,game,title,section);
        updateBack();
        revealHome(false);
        window.addView(panel,new FrameLayout.LayoutParams(-1,-1));
        if(option(REDUCE)==0){panel.setAlpha(.2f);panel.animate().alpha(1f).setDuration(180).start();}
    }
    void closeSettings(){
        if(panel==null)return;
        window.removeView(panel);panel=null;input.release();
        revealHome(true);
        filter();tone(backSound);restyle();
    }
    // Legacy fallback. From API 33, updateBack() registers NewBack only on internal screens.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed(){navigateBack();}
    void navigateBack(){
        if(editor!=null)editor.cancel();
        else if(intro!=null)intro.finish();
        else if(arrival!=null)arrival.finish();
        else if(switching)return;
        else if(hub!=null)hub.back();
        else if(launcher.busy())launcher.cancel();
        else if(userScreen!=null)userScreen.back();
        else if(panel!=null)panel.previous();
        else if(page!=0)tab(0);
        else super.onBackPressed();
    }
    void launch(Entry e){
        if(access.restrict(e))return;
        if(PairMenu.performance(this,e)||(PairMenu.supports(e)&&PadPair.live().size()>=2)){new PairMenu(this,e).show();return;}
        launcher.start(e);
    }
    void store(String id){
        if(access.limited()){tip("Loja bloqueada neste perfil.");return;}
        Uri uri=Uri.parse(playUrl(id));
        if(id.equals("com.shatteredpixel.shatteredpixeldungeon")){
            new ConsoleMenu(this).options("Shattered Pixel Dungeon",new String[]{"Google Play","GitHub • Versões oficiais"},
                new int[]{R.drawable.ic_bag,R.drawable.ic_library},i->{
                    if(i==0)openStore(uri);
                    else try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/00-Evan/shattered-pixel-dungeon/releases/latest")));}
                    catch(RuntimeException fail){tip("Abra o GitHub em um navegador.");}
                });return;
        }
        openStore(uri);
    }
    void openStore(Uri uri){
        if(access.limited()){tip("Loja bloqueada.");return;}
        try{startActivity(new Intent(Intent.ACTION_VIEW,uri).setPackage("com.android.vending"));}
        catch(ActivityNotFoundException|SecurityException ex){
            try{startActivity(new Intent(Intent.ACTION_VIEW,uri));}
            catch(ActivityNotFoundException|SecurityException ignored){tip("Google Play indisponível.");}
        }
    }
    @Override public void onUserInteraction(){super.onUserInteraction();if(room!=null)room.interact();}
    boolean step(int delta){
        if(!atHome())return false;
        return home.advance(delta);
    }
    boolean arrows(int code){
        if(atHome()&&home.focusedOnGames()){
            if(code==KeyEvent.KEYCODE_DPAD_LEFT&&step(-1))return true;
            if(code==KeyEvent.KEYCODE_DPAD_RIGHT&&step(1))return true;
        }
        return false;
    }
    // Events generated from axes never go through ViewRootImpl's focus fallback.
    // Move focus inside the visible window when a child did not handle the key.
    void sendDirection(int code){
        Dialog d=dialog!=null&&dialog.isShowing()?dialog:null;
        KeyEvent press=new KeyEvent(KeyEvent.ACTION_DOWN,code);
        if(editor!=null){editor.key(press);return;}
        if(d==null){
            if(userScreen!=null&&userScreen.key(press))return;
            if(arrows(code))return;
        }
        View root=d==null?getWindow().getDecorView():d.getWindow().getDecorView();
        View current=root.findFocus();
        boolean used=d==null?super.dispatchKeyEvent(press):d.dispatchKeyEvent(press);
        KeyEvent up=new KeyEvent(KeyEvent.ACTION_UP,code);
        if(d==null)super.dispatchKeyEvent(up);else d.dispatchKeyEvent(up);
        if(code==KeyEvent.KEYCODE_DPAD_CENTER||used||root.findFocus()!=current)return;
        int dir=code==KeyEvent.KEYCODE_DPAD_LEFT?View.FOCUS_LEFT:code==KeyEvent.KEYCODE_DPAD_RIGHT?
            View.FOCUS_RIGHT:code==KeyEvent.KEYCODE_DPAD_UP?View.FOCUS_UP:View.FOCUS_DOWN;
        View next=current==null?null:current.focusSearch(dir);
        if(current==null){
            if(d==null&&panel!=null)next=panel.entries[panel.section];
            else if(d==null&&hub!=null)next=hub.tabs[hub.section];
            else if(root instanceof ViewGroup)next=FocusFinder.getInstance().findNextFocus((ViewGroup)root,null,View.FOCUS_FORWARD);
        }
        if(next!=null&&next!=current&&next.isShown()&&next.isEnabled())next.requestFocusFromTouch();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent k){
        if(room!=null&&room.key(k))return true;
        k=PadMapping.translate(this,k,getCurrentFocus());
        if(k.getKeyCode()==skipped){
            if(k.getAction()==KeyEvent.ACTION_UP){skipped=-1;return true;}
            if(k.getRepeatCount()!=0)return true;
            skipped=-1;
        }
        if(intro!=null){
            int code=k.getKeyCode();
            if(code==KeyEvent.KEYCODE_VOLUME_UP||code==KeyEvent.KEYCODE_VOLUME_DOWN||code==KeyEvent.KEYCODE_VOLUME_MUTE)return super.dispatchKeyEvent(k);
            if(k.getAction()==KeyEvent.ACTION_DOWN){skipped=code;intro.finish();}
            return true;
        }
        if(switching){
            int code=k.getKeyCode();
            if(code==KeyEvent.KEYCODE_VOLUME_UP||code==KeyEvent.KEYCODE_VOLUME_DOWN||code==KeyEvent.KEYCODE_VOLUME_MUTE)
                return super.dispatchKeyEvent(k);
            if(arrival!=null&&k.getAction()==KeyEvent.ACTION_DOWN&&k.getRepeatCount()==0&&
               (code==KeyEvent.KEYCODE_BACK||code==KeyEvent.KEYCODE_ESCAPE)){
                skipped=code;arrival.finish();
            }
            return true;
        }
        if(launcher.busy())return launcher.key(k)||super.dispatchKeyEvent(k);
        if(editor!=null)return editor.key(k)||super.dispatchKeyEvent(k);
        if(hub!=null)return ProfileKeys.route(this,window,k)||hub.key(k)||super.dispatchKeyEvent(k);
        if(userScreen!=null)return userScreen.key(k)||super.dispatchKeyEvent(k);
        return input.key(k)||super.dispatchKeyEvent(k);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(room!=null&&room.touch(e))return true;
        if(switching&&intro==null)return true;
        if(panel!=null&&e.isFromSource(InputDevice.SOURCE_MOUSE))panel.motion(e);
        return super.dispatchTouchEvent(e);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e){
        if(room!=null&&room.motion(e))return true;
        if(launcher.busy()||switching||intro!=null)return true;
        if(hub!=null&&!AccessoryInput.padMotion(e))return super.dispatchGenericMotionEvent(e);
        return input.motion(e)||super.dispatchGenericMotionEvent(e);
    }
}
