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

/** Local, single-user application. All package discovery stays on the device. */
public final class MainActivity extends Activity {
    private static final int WHITE=0xfff6faff, MUTED=0xffc6d8eb, ICE=0xff98e6ff;
    private static final String[] profiles={"Toque", "Controle", "Teclado", "Mouse"};
    static final class Entry {
        final String id, title;
        final ComponentName component;
        final int theme;
        Entry(String pkg,String name,ComponentName c){id=pkg;title=name;component=c;theme=-1;}
        Entry(int t){id=t==1?"@nitro":t==3?"@lume":t==0?PairPanel.ID:"@pairs."+t;title=StationHome.NAMES[t];component=null;theme=t;}
    }
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final List<Entry> all=new ArrayList<>(), games=new ArrayList<>();
    final GameArt art=new GameArt(this);
    final GameImports imports=new GameImports(this);
    final ExecutorService images=Executors.newSingleThreadExecutor();
    StationIntro intro;
    int bootSound,tabSound,catalogFilter;
    View dim;
    SharedPreferences prefs;
    SoundPool sounds;
    int click,move,page,revision,openSound,backSound,starSound;
    final AccessoryInput input=new AccessoryInput(this);
    LibraryWatch watch;
    ArcadePanel arcade;
    AccessoryPanel panel;
    PairPanel pairs;
    Runnable releaseBack;
    private static final List<Entry> THEMES=new ArrayList<>();
    static { for(int i:new int[]{0,1,3,2,4,5,6,7})THEMES.add(new Entry(i)); }
    Typeface regular,bold;
    int libraryFilter;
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
        if(panel!=null||pairs!=null||arcade!=null||page!=0){
            if(releaseBack==null)releaseBack=NewBack.listen(this);
        }else if(releaseBack!=null){releaseBack.run();releaseBack=null;}
    }
    ControlPrefs controls;
    
    volatile int screen;
    boolean loaded,scanFailed;
    String selected="";
    
    FrameLayout window;
    Dialog dialog;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("library", MODE_PRIVATE);
        controls=new ControlPrefs(prefs);
        selected=prefs.getString("last","");
        if(state!=null){selected=state.getString("selected",""); page=state.getInt("page");}
        sounds=new SoundPool.Builder().setMaxStreams(3).setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build()).build();
        click=sounds.load(this,R.raw.confirm,1); move=sounds.load(this,R.raw.move,1);
        openSound=sounds.load(this,R.raw.panel,1);
        backSound=sounds.load(this,R.raw.back,1);
        starSound=sounds.load(this,R.raw.favorite,1);
        tabSound=sounds.load(this,R.raw.tab,1);
        boolean splash=state==null&&option(INTRO)==1&&option(REDUCE)==0&&android.animation.ValueAnimator.areAnimatorsEnabled();
        sounds.setOnLoadCompleteListener((pool,id,status)->{
            if(id==bootSound&&status==0&&splash&&intro!=null&&intro.isAttachedToWindow()&&
                !isDestroyed()&&option(LAUNCH)==1)tone(id);
        });
        bootSound=sounds.load(this,R.raw.startup,1);
        regular=getResources().getFont(R.font.dm_regular);bold=getResources().getFont(R.font.dm_bold);
        window=new FrameLayout(this);
        window.setBackgroundColor(0xff060d19);
        backdrop=new ImageView(this);fade=new ImageView(this);
        for(ImageView v:new ImageView[]{backdrop,fade}){
            v.setScaleType(ImageView.ScaleType.CENTER_CROP);
            window.addView(v,new FrameLayout.LayoutParams(-1,-1));
        }
        window.addView(new StationHome.Shade(this),new FrameLayout.LayoutParams(-1,-1));
        dim=new View(this);window.addView(dim,new FrameLayout.LayoutParams(-1,-1));
        home=new StationHome(this);
        window.addView(home,new FrameLayout.LayoutParams(-1,-1));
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
        all.addAll(THEMES);for(Entry t:THEMES)classified.add(t.id);
        if(selected.isEmpty())selected=PairPanel.ID;
        if(byId(selected)!=null)filter();
        if(current()!=null)changeScene(current(),false);
        else backdrop.setImageResource(R.drawable.wave);
        if(state!=null){imports.target=state.getString("target","");imports.mode=state.getInt("mode");}
        if(state!=null){
            if(state.containsKey("arcade")&&current()!=null)openArcade(current(),state.getIntArray("arcade"));
            else if(state.containsKey("pairs"))openPairs(state.getIntArray("pairs"));
            else if(state.containsKey("panel"))openSettings(state.getString("panel",""),
                state.getString("title",""),state.getInt("section"));
        }
        render();
        if(splash){
            intro=new StationIntro(this);
            window.addView(intro,new FrameLayout.LayoutParams(-1,-1));intro.start();
        }
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);imports.result(request,result,data);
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
        if(focus)immersive();
        else{input.release();if(arcade!=null)arcade.pause();}
    }
    @Override protected void onStart(){super.onStart();watch.start();input.start();}
    @Override protected void onPause(){
        input.release();if(arcade!=null)arcade.pause();super.onPause();
    }
    @Override protected void onStop(){watch.stop();input.stop();super.onStop();}
    @Override protected void onResume(){super.onResume();input.release();immersive();scan();}
    boolean atHome(){return panel==null&&pairs==null&&arcade==null&&page==0&&(dialog==null||!dialog.isShowing());}
    void changeScene(Entry item,boolean animate){
        Entry e=item==null?THEMES.get(0):item;
        if(lastScene.equals(e.id))return;
        int ticket=++sceneTicket;
        lastScene=e.id;
        Bitmap cached=scenery.get(e.id);
        if(cached!=null){displayScene(cached,animate);return;}
        worker.execute(()->{
            if(sceneTicket!=ticket)return;
            Bitmap picture;
            try{
                picture=e.theme>=0?BitmapFactory.decodeResource(getResources(),StationHome.SCENES[e.theme]):art.load(e,true);
                if(picture==null)return;
            }catch(RuntimeException|OutOfMemoryError ex){return;}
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
            fade.animate().alpha(0f).setDuration(360).withEndAction(()->fade.setImageDrawable(null)).start();
        }else{fade.setAlpha(0f);fade.setImageDrawable(null);}
        backdrop.setImageBitmap(art);
    }
    void loadCover(Entry e,ImageView image){
        Bitmap cached=art.covers.get(e.id);
        if(cached!=null){image.setImageBitmap(cached);return;}
        int ticket=screen;
        image.setImageResource(R.drawable.ic_pad);
        images.execute(()->{
            if(ticket!=screen)return;
            try{
                Bitmap picture=art.load(e,false);
                runOnUiThread(()->{
                    if(ticket==screen&&!isDestroyed()){
                        art.covers.put(e.id,picture);image.setImageBitmap(picture);
                    }
                });
            }catch(RuntimeException|OutOfMemoryError ignored){}
        });
    }
    @Override public void onTrimMemory(int level){
        super.onTrimMemory(level);
        if(level>=TRIM_MEMORY_RUNNING_LOW){scenery.evictAll();art.covers.evictAll();}
    }
    @Override protected void onSaveInstanceState(Bundle out){
        out.putString("target",imports.target);out.putInt("mode",imports.mode);
        out.putString("selected",selected); out.putInt("page",page);
        if(arcade!=null)out.putIntArray("arcade",arcade.save());
        if(pairs!=null)out.putIntArray("pairs",pairs.round.save());
        if(panel!=null){
            out.putString("panel",panel.game);out.putString("title",panel.title);out.putInt("section",panel.section);
        }
        super.onSaveInstanceState(out);
    }
    @Override protected void onDestroy(){
        if(dialog!=null)dialog.dismiss();
        if(releaseBack!=null){releaseBack.run();releaseBack=null;}
        revision++; screen++; sceneTicket++; images.shutdownNow();worker.shutdownNow(); sounds.release(); super.onDestroy();
    }
    void scan(){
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
                        if(!label.isEmpty()) name=label.substring(0,Math.min(label.length(),80));
                    } catch(RuntimeException ignored) { /* Package disappeared during scan. */ }
                    results.add(new Entry(a.packageName,name,new ComponentName(a.packageName,a.name)));
                    if(a.applicationInfo.category==ApplicationInfo.CATEGORY_GAME ||
                      (a.applicationInfo.flags & ApplicationInfo.FLAG_IS_GAME)!=0) found.add(a.packageName);
                }
                results.sort(Comparator.comparing(e->e.title,String.CASE_INSENSITIVE_ORDER));
            } catch (RuntimeException ex){error=true;}
            imports.collect(results);
            results.addAll(THEMES);for(Entry t:THEMES)found.add(t.id);
            boolean failed=error;
            runOnUiThread(()->{
                if(ticket!=revision || isDestroyed())return;
                loaded=true; scanFailed=failed;
                if(!failed){classified.clear(); classified.addAll(found);all.clear(); all.addAll(results);}
                filter(); render();
            });
        });
    }
    final Set<String> classified=new HashSet<>();
    void filter(){
        games.clear();
        for(Entry e:all) if((e.theme<0||e.theme==1||e.theme==3||controls.get("",DEMO)==1)&&include(e.id,getPackageName(),classified.contains(e.id),
            flag("add.",e.id),flag("hide.",e.id))) games.add(e);
        if(!loaded&&byId(selected)==null)return;
        if(loaded&&selected.equals(PairPanel.ID)&&!prefs.contains("last")&&!games.isEmpty())selected=games.get(0).id;
        if(current()==null && !games.isEmpty()) selected=games.get(0).id;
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
        return controls.get(panel!=null?panel.game:page!=2&&!games.isEmpty()?selected:"",key);
    }
    void tone(int id){
        if(option(MUTE)==1 || ((id==move||id==tabSound) && option(NAV)==0))return;
        float v=option(LEVEL)*(id==move?.0056f:.0076f);
        if(v>0)sounds.play(id,v,v,1,0,1);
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
    void render(){
        screen++;updateBack();dim.setBackgroundColor(new int[]{0,0x32000717,0x66000717}[option(DIM)]);
        home.refresh();
    }
    void select(Entry e){
        if(!games.contains(e))return;
        boolean changed=!selected.equals(e.id);
        if(changed){tone(move);prefs.edit().putString("last",e.id).apply();}
        selected=e.id;
        home.updateSelection(changed);
    }
    void favorite(Entry e){
        tone(starSound);prefs.edit().putBoolean("star."+e.id,!flag("star.",e.id)).apply();
        if(page==0)home.updateSelection(false);else render();
    }
    int profile(Entry e){return Math.max(0,Math.min(3,prefs.getInt("input."+e.id,0)));}
    String profileName(Entry e){return profiles[profile(e)];}
    void profileDialog(Entry e){
        new ConsoleMenu(this).options("Acessório preferido",profiles,
            new int[]{R.drawable.ic_phone,R.drawable.ic_pad,R.drawable.ic_keyboard,R.drawable.ic_mouse},
            i->{prefs.edit().putInt("input."+e.id,i).apply();render();tip(profiles[i]+" selecionado");});
    }
    void gameOptions(Entry e){
        if(e.theme<0){
            boolean file=e.component==null;
            new ConsoleMenu(this).options(e.title,new String[]{"Capa e fundo","Configurar acessórios",
                "Acessório preferido · "+profileName(e),flag("star.",e.id)?"Desfavoritar":"Favoritar",
                file?"Remover atalho":"Ocultar da biblioteca"},
                new int[]{R.drawable.ic_display,R.drawable.ic_gear,R.drawable.ic_pad,R.drawable.ic_heart,R.drawable.ic_close},i->{
                    if(i==0)imports.design(e);
                    else if(i==1)showSettings(e.id,e.title);
                    else if(i==2)profileDialog(e);
                    else if(i==3)favorite(e);
                    else if(file)imports.remove(e);
                    else{prefs.edit().putBoolean("hide."+e.id,true).apply();filter();render();tip("Restaure em Adicionar jogo");}
                });
            return;
        }
        new ConsoleMenu(this).options(e.title,new String[]{"Configurar acessórios","Acessório preferido · "+profileName(e),
            flag("star.",e.id)?"Desfavoritar":"Favoritar","Ocultar da biblioteca"},
            new int[]{R.drawable.ic_gear,R.drawable.ic_pad,R.drawable.ic_heart,R.drawable.ic_close},i->{
                if(i==0)showSettings(e.id,e.title);
                else if(i==1)profileDialog(e);
                else if(i==2)favorite(e);
                else{prefs.edit().putBoolean("hide."+e.id,true).apply();filter();render();tip("Restaure em Adicionar jogo");}
            });
    }
    void scores(Entry e){
        int wins=prefs.getInt("wins."+e.id,0);
        new ConsoleMenu(this).options("Conquistas · "+wins+" vitórias",new String[]{"Primeira vitória","Três vitórias","Cinco vitórias"},
            new int[]{wins>=1?R.drawable.ic_check:R.drawable.ic_trophy,wins>=3?R.drawable.ic_check:R.drawable.ic_trophy,
            wins>=5?R.drawable.ic_check:R.drawable.ic_trophy},i->tip("Conclua "+new int[]{1,3,5}[i]+" partida(s) em "+e.title));
    }
    void profileMenu(){
        int stars=0,installed=0;
        for(Entry e:games){if(flag("star.",e.id))stars++;if(e.component!=null)installed++;}
        new ConsoleMenu(this).options("Perfil local",new String[]{"Jogos do aparelho  ·  "+installed,
            "Favoritos  ·  "+stars,"Restaurar jogos incluídos","Configurações"},
            new int[]{R.drawable.ic_phone,R.drawable.ic_heart,R.drawable.ic_refresh,R.drawable.ic_gear},i->{
                if(i<2){libraryFilter=i==0?2:1;tab(1);}else if(i==2)restoreThemes();else settings();
            });
    }
    void restoreThemes(){
        SharedPreferences.Editor edit=prefs.edit();
        for(Entry e:THEMES)edit.remove("hide."+e.id);
        controls.put("",DEMO,1);edit.putString("last",PairPanel.ID).apply();selected=PairPanel.ID;tab(0);tip("Jogos restaurados");
    }
    void quick(){new ConsoleMenu(this).quick();}
    void tab(int target){
        int nextPage=Math.floorMod(target,3);
        if(page!=nextPage)tone(tabSound);
        page=nextPage;filter();render();
    }
    void choose(){imports.addMenu();}
    void lookup(boolean add){new ConsoleMenu(this).lookup(add);}
    void toggleSound(){
        boolean muted=option(MUTE)==1||option(LEVEL)==0;
        controls.put("",MUTE,muted?0:1);
        if(muted&&option(LEVEL)==0)controls.put("",LEVEL,65);
        if(muted)tone(click);
        render();
    }
    void settings(){showSettings("","");}
    void showSettings(String game,String title){
        if(panel!=null||pairs!=null||arcade!=null)return;
        tone(openSound);
        openSettings(game,title,0);
    }
    void openSettings(String game,String title,int section){
        input.release();panel=new AccessoryPanel(this,game,title,section);
        updateBack();
        home.setVisibility(View.GONE);
        window.addView(panel,new FrameLayout.LayoutParams(-1,-1));
        if(option(REDUCE)==0){panel.setAlpha(.2f);panel.animate().alpha(1f).setDuration(180).start();}
    }
    void closeSettings(){
        if(panel==null)return;
        window.removeView(panel);panel=null;input.release();
        home.setVisibility(View.VISIBLE);
        filter();tone(backSound);render();
    }
    void openArcade(Entry e,int[] state){
        if(panel!=null||pairs!=null||arcade!=null)return;
        input.release();home.setVisibility(View.GONE);
        arcade=new ArcadePanel(this,e.theme,state);
        window.addView(arcade,new FrameLayout.LayoutParams(-1,-1));
        arcade.requestFocus();updateBack();
    }
    void closeArcade(){
        input.release();arcade.pause();window.removeView(arcade);arcade=null;
        home.setVisibility(View.VISIBLE);tone(backSound);render();
    }
    void openPairs(int[] state){
        if(panel!=null||pairs!=null||arcade!=null)return;
        home.setVisibility(View.GONE);
        pairs=new PairPanel(this,state);
        window.addView(pairs,new FrameLayout.LayoutParams(-1,-1));
        updateBack();
    }
    void closePairs(){
        if(pairs==null)return;
        window.removeView(pairs);pairs=null;input.release();
        home.setVisibility(View.VISIBLE);tone(backSound);render();
    }
    // Legacy fallback. From API 33, updateBack() registers NewBack only on internal screens.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed(){navigateBack();}
    void navigateBack(){
        if(arcade!=null)closeArcade();
        else if(pairs!=null)closePairs();
        else if(panel!=null)panel.previous();
        else if(page!=0)tab(0);
        else super.onBackPressed();
    }
    void launch(Entry e){
        if(e==null)return;
        if(e.theme<0&&e.component==null){imports.launch(e);return;}
        if(e.theme>=0){
            prefs.edit().putString("last",e.id).apply();
            selected=e.id;
            if(e.theme==1||e.theme==3)openArcade(e,null);else openPairs(null);
            return;
        }
        try{
            startActivity(Intent.makeMainActivity(e.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|
                Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
            prefs.edit().putString("last",e.id).apply();
        } catch (RuntimeException ex){tip("Jogo indisponível. Atualizando lista.");scan();}
    }
    void store(String id){
        Uri uri=Uri.parse(playUrl(id));
        try{startActivity(new Intent(Intent.ACTION_VIEW,uri).setPackage("com.android.vending"));}
        catch(ActivityNotFoundException|SecurityException ex){
            try{startActivity(new Intent(Intent.ACTION_VIEW,uri));}
            catch(ActivityNotFoundException|SecurityException ignored){tip("Google Play indisponível.");}
        }
    }
    boolean step(int delta){
        if(page!=0||games.isEmpty())return false;
        select(games.get(next(games.indexOf(current()),delta,games.size())));return true;
    }
    boolean arrows(int code){
        if(atHome()&&home.focusedOnGames()){
            if(code==KeyEvent.KEYCODE_DPAD_LEFT&&step(-1))return true;
            if(code==KeyEvent.KEYCODE_DPAD_RIGHT&&step(1))return true;
        }
        return false;
    }
    void sendDirection(int code){
        if(dialog!=null&&dialog.isShowing()){
            Dialog d=dialog;
            d.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code));
            d.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,code));return;
        }
        if(arrows(code))return;
        super.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code));
        super.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,code));
    }
    @Override public boolean dispatchKeyEvent(KeyEvent k){
        if(intro!=null&&intro.isAttachedToWindow()&&k.getAction()==KeyEvent.ACTION_DOWN)intro.finish();
        return input.key(k)||super.dispatchKeyEvent(k);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(panel!=null&&e.isFromSource(InputDevice.SOURCE_MOUSE))panel.motion(e);
        return super.dispatchTouchEvent(e);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e){
        return input.motion(e)||super.dispatchGenericMotionEvent(e);
    }
}
