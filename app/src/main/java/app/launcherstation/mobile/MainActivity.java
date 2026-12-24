package app.launcherstation.mobile;

import android.app.Activity;
import android.app.AlertDialog;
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
    private static final class Entry {
        final String id, title;
        final ComponentName component;
        Entry(String pkg,String name,ComponentName c){ id=pkg; title=name; component=c; }
    }
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final List<Entry> all=new ArrayList<>(), games=new ArrayList<>();
    final Map<String,Drawable> icons=new HashMap<>();
    SharedPreferences prefs;
    SoundPool sounds;
    int click,move,page,revision,openSound,backSound,starSound;
    long lastWheel,lastArrow,lastAxis;
    int heldDirection;
    AccessoryPanel panel;
    PairPanel pairs;
    Runnable releaseBack;
    private static final Entry BUILTIN=new Entry(PairPanel.ID,PairPanel.NAME,null);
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
        if(panel!=null||pairs!=null||page!=0){
            if(releaseBack==null)releaseBack=NewBack.listen(this);
        }else if(releaseBack!=null){releaseBack.run();releaseBack=null;}
    }
    ControlPrefs controls;
    ScrollView scroll;
    volatile int screen;
    boolean loaded,scanFailed;
    String selected="";
    LinearLayout root;
    FrameLayout window;
    AlertDialog dialog;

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
        window=new FrameLayout(this);
        ImageView art=new ImageView(this);
        art.setImageResource(R.drawable.cosmos);
        art.setScaleType(ImageView.ScaleType.MATRIX);
        art.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int w=r-l,h=b-t;
            if(w<=0||h<=0)return;
            int iw=art.getDrawable().getIntrinsicWidth(),ih=art.getDrawable().getIntrinsicHeight();
            float scale=Math.max((float)w/iw,(float)h/ih);
            Matrix matrix=new Matrix();
            matrix.setScale(scale,scale);
            matrix.postTranslate((w-iw*scale)*.85f,(h-ih*scale)*.5f);
            art.setImageMatrix(matrix);
        });
        window.addView(art,new FrameLayout.LayoutParams(-1,-1));
        scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xbb020910,0x55031323,0xf5020913}));
        root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(root,new ScrollView.LayoutParams(-1,-2));
        window.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
        window.setOnApplyWindowInsetsListener((v,insets)->{
            v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),
                         insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(window);
        all.add(BUILTIN);classified.add(BUILTIN.id);
        if(state!=null){
            if(state.containsKey("pairs"))openPairs(state.getIntArray("pairs"));
            else if(state.containsKey("panel"))openSettings(state.getString("panel",""),
                state.getString("title",""),state.getInt("section"));
        }
        render();
    }
    @Override protected void onResume(){ super.onResume(); heldDirection=0; scan(); }
    @Override protected void onSaveInstanceState(Bundle out){
        out.putString("selected",selected); out.putInt("page",page);
        if(pairs!=null)out.putIntArray("pairs",pairs.round.save());
        if(panel!=null){
            out.putString("panel",panel.game);out.putString("title",panel.title);out.putInt("section",panel.section);
        }
        super.onSaveInstanceState(out);
    }
    @Override protected void onDestroy(){
        if(dialog!=null)dialog.dismiss();
        if(releaseBack!=null){releaseBack.run();releaseBack=null;}
        revision++; screen++; worker.shutdownNow(); sounds.release(); super.onDestroy();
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
            results.add(BUILTIN);found.add(BUILTIN.id);
            boolean failed=error;
            runOnUiThread(()->{
                if(ticket!=revision || isDestroyed())return;
                loaded=true; scanFailed=failed;
                if(!failed){classified.clear(); classified.addAll(found);all.clear(); all.addAll(results); icons.clear();}
                filter(); render();
            });
        });
    }
    final Set<String> classified=new HashSet<>();
    void filter(){
        games.clear();
        for(Entry e:all) if(include(e.id,getPackageName(),classified.contains(e.id),
            flag("add.",e.id),flag("hide.",e.id)) && (page!=1||flag("star.",e.id))) games.add(e);
        if(current()==null && !games.isEmpty()) selected=games.get(0).id;
    }
    Entry current(){for(Entry e:games)if(e.id.equals(selected))return e;return null;}
    boolean flag(String prefix,String id){return prefs.getBoolean(prefix+id,false);}
    int option(InputRules.Option key){
        return controls.get(panel!=null?panel.game:page!=2&&!games.isEmpty()?selected:"",key);
    }
    void tone(int id){
        if(option(MUTE)==1 || (id==move && option(NAV)==0))return;
        float v=option(LEVEL)*(id==move?.0056f:.0076f);
        if(v>0)sounds.play(id,v,v,1,0,1);
    }
    void tip(String text){Toast.makeText(this,text,Toast.LENGTH_SHORT).show();}
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    TextView label(LinearLayout parent,String text,int size,int color){
        TextView v=new TextView(this);
        v.setText(text); v.setTextSize(size); v.setTextColor(color);
        v.setShadowLayer(7,0,2,0xff000000); v.setPadding(dp(6),dp(4),dp(6),dp(4));
        parent.addView(v); return v;
    }
    LinearLayout row(){
        HorizontalScrollView sc=new HorizontalScrollView(this);
        sc.setHorizontalScrollBarEnabled(false); sc.setFocusable(false);
        LinearLayout line=new LinearLayout(this); line.setGravity(Gravity.CENTER_VERTICAL);
        sc.addView(line); root.addView(sc,new LinearLayout.LayoutParams(-1,-2)); return line;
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
        b.setAllCaps(false); b.setText(name); b.setTextSize(15);
        b.setTextColor(active?0xff09162a:WHITE);b.setPadding(dp(16),0,dp(16),0);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(dp(48));
        focusStyle(b,active?WHITE:0xd219293f,0,28);
        b.setSoundEffectsEnabled(false);
        b.setOnClickListener(v->{ tone(click);onClick.run(); });
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);
        p.setMargins(dp(4),dp(4),dp(4),dp(4));parent.addView(b,p); return b;
    }
    void render(){
        updateBack();
        int frame=++screen;
        root.removeAllViews();
        int width=getResources().getConfiguration().screenWidthDp;
        int pad=dp(width<500?10:26); root.setPadding(pad,dp(8),pad,dp(14));
        LinearLayout top=row();
        TextView brand=label(top,"STATION  ",width<500?17:20,WHITE);
        brand.setLetterSpacing(.12f);brand.setTypeface(Typeface.DEFAULT_BOLD);
        action(top,"Ajustes",false,this::settings);
        action(top,"Adicionar",false,this::choose);
        LinearLayout nav=width>=810?top:row();
        String[] tabs={"Jogos","Favoritos","Explorar"};
        for(int i=0;i<tabs.length;i++){
            int tab=i;Button tabBtn=action(nav,tabs[i],false,()->tab(tab));
            tabBtn.setTextSize(width<500?16:19);tabBtn.setTextColor(tab==page?WHITE:MUTED);
            tabBtn.setTypeface(Typeface.DEFAULT,tab==page?Typeface.BOLD:Typeface.NORMAL);
            focusStyle(tabBtn,tab==page?0x25d9f3ff:0,0,12);
        }
        if(page==2){
            label(root,"Jogos para Android",24,WHITE);
            label(root,"A instalação é feita pelo Google Play.",15,MUTED);
            for(String[] item: CATALOG){
                LinearLayout line=row();
                Entry installed=null; for(Entry e:all)if(e.id.equals(item[1]))installed=e;
                Entry match=installed;
                action(line,match==null?"Ver na loja":"Jogar",true,()->{
                    if(match!=null) launch(match); else store(item[1]);
                });
                label(line,item[0]+"  ·  "+item[2],16,WHITE);
            }
            return;
        }
        if(scanFailed)action(row(),"Tentar atualizar a lista",false,this::scan);
        if(games.isEmpty()){
            label(root,!loaded?"Buscando jogos…":page==1?"Nenhum favorito":"Sua biblioteca",26,WHITE);
            label(root,!loaded?"Lendo apenas apps visíveis neste aparelho.":page==1?
                "Escolha um jogo e toque em Favoritar.":"Adicione um jogo instalado ou descubra títulos no Google Play.",16,MUTED);
            action(row(),page==1?"Ver jogos":"Explorar",true,()->tab(page==1?0:2));
            return;
        }
        LinearLayout rail=row();
        for(Entry e:games){
            ImageButton tile=new ImageButton(this); boolean chosen=e.id.equals(selected);
            int side=dp((width<500?60:72)+(chosen?26:0));
            tile.setSoundEffectsEnabled(false);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(side,side);
            p.setMargins(dp(5),dp(14),dp(5),dp(10));rail.addView(tile,p);
            tile.setContentDescription(e.title);tile.setScaleType(ImageView.ScaleType.FIT_CENTER);
            tile.setPadding(dp(9),dp(9),dp(9),dp(9));
            focusStyle(tile,0xca101c2f,chosen?WHITE:0,15);
            tile.setElevation(dp(chosen?9:3));
            if(chosen&&option(REDUCE)==0){
                tile.setScaleX(.88f);tile.setScaleY(.88f);
                tile.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
            }
            tile.setOnHoverListener((v,event)->{
                if(event.getAction()==MotionEvent.ACTION_HOVER_ENTER&&event.isFromSource(InputDevice.SOURCE_MOUSE)
                   &&option(HOVER)==1&&!chosen) v.postDelayed(()->{
                       if(frame==screen&&panel==null&&pairs==null&&v.isHovered())select(e);
                   },240);
                return false;
            });
            if(e==BUILTIN){
                tile.setPadding(dp(5),dp(5),dp(5),dp(5));
                tile.setImageResource(R.drawable.card0);
            }else if(icons.containsKey(e.id))tile.setImageDrawable(icons.get(e.id));
            else worker.execute(()->{
                if(frame!=screen)return;
                try{
                    Drawable icon=getPackageManager().getActivityIcon(e.component);
                    runOnUiThread(()->{if(frame==screen){icons.put(e.id,icon);tile.setImageDrawable(icon);}});
                }catch(PackageManager.NameNotFoundException|RuntimeException ignored){}
            });
            tile.setOnClickListener(v->{if(chosen){tone(openSound);launch(e);}else select(e);});
            tile.setOnLongClickListener(v->{gameOptions(e);return true;});
            tile.setOnContextClickListener(v->{
                if(option(RIGHT)==2)return false;
                if(option(RIGHT)==0)gameOptions(e);else quick();
                return true;
            });
            if(chosen)tile.post(()->{
                if(frame!=screen||panel!=null||pairs!=null)return;
                ((HorizontalScrollView)rail.getParent()).scrollTo(Math.max(0,tile.getLeft()-dp(10)),0);
                tile.requestFocus();
            });
        }
        Entry e=current(); if(e==null)return;
        Space gap=new Space(this);
        root.addView(gap,new LinearLayout.LayoutParams(-1,0,1f));
        label(root,(e==BUILTIN?"JOGO INCLUÍDO":"ANDROID")+"    /    "+profiles[profile(e)]+(controls.custom(e.id)?"    /    Personalizado":""),13,ICE);
        TextView title=label(root,e.title,width<500?30:40,WHITE);
        title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout actions=row();
        action(actions,"▶    Jogar",true,()->launch(e)).setMinWidth(dp(140));
        action(actions,"•••",false,()->gameOptions(e)).setContentDescription("Opções do jogo");
        action(actions,flag("star.",e.id)?"Desfavoritar":"Favoritar",false,()->favorite(e));
        action(actions,"Menu rápido",false,this::quick);
        if(option(TIPS)==1)label(root,"Setas para navegar    ·    Enter para jogar    ·    "+
            (char)option(MENU)+" para o menu rápido",13,MUTED);
    }
    void favorite(Entry e){
        tone(starSound);
        prefs.edit().putBoolean("star."+e.id,!flag("star.",e.id)).apply();filter();render();
    }
    void gameOptions(Entry e){
        tone(openSound);
        dialog=new AlertDialog.Builder(this).setTitle(e.title)
            .setItems(new String[]{"Configurar acessórios","Acessório preferido","Ocultar da biblioteca"},(d,n)->{
                if(n==0)showSettings(e.id,e.title);
                if(n==1)profileDialog(e);
                if(n==2){
                    prefs.edit().putBoolean("hide."+e.id,true).apply();
                    filter();render();tip("Restaure em Adicionar");
                }
            }).setNegativeButton("Voltar",null).show();
    }
    void quick(){
        tone(openSound);
        dialog=new AlertDialog.Builder(this).setTitle("Menu rápido")
            .setItems(new String[]{"Jogos","Favoritos","Explorar","Acessórios","Som","Atualizar jogos"},(d,n)->{
                if(n<3)tab(n);
                else if(n==5)scan();
                else if(n==4){tone(openSound);openSettings("","",3);}else settings();
            }).setNegativeButton("Voltar",null).show();
    }
    int profile(Entry e){return Math.max(0,Math.min(3,prefs.getInt("input."+e.id,0)));}
    void profileDialog(Entry e){
        dialog=new AlertDialog.Builder(this).setTitle("Acessório preferido • "+e.title)
            .setSingleChoiceItems(profiles,profile(e),(d,i)->{
                prefs.edit().putInt("input."+e.id,i).apply();d.dismiss();render();
                tip("Preferência local. Configure os botões no próprio jogo.");
            }).setNegativeButton("Voltar",null).show();
    }
    void tab(int target){page=Math.floorMod(target,3);filter();render();}
    void select(Entry e){
        tone(move);selected=e.id;render();
        if(option(REDUCE)==0){root.setAlpha(.84f);root.animate().alpha(1f).setDuration(150).start();}
    }
    void choose(){
        if(all.isEmpty()){tip("Nenhum aplicativo visível. Atualize em Ajustes.");return;}
        List<Entry> snapshot=new ArrayList<>(all);
        String[] labels=new String[snapshot.size()];
        for(int i=0;i<labels.length;i++){Entry e=snapshot.get(i); labels[i]=e.title+"\n"+(e==BUILTIN?"Incluído no launcher":e.id);}
        dialog=new AlertDialog.Builder(this).setTitle("Adicionar à biblioteca")
            .setItems(labels,(d,i)->{
                selected=snapshot.get(i).id;
                prefs.edit().putBoolean("add."+selected,true).remove("hide."+selected).apply();tab(0);
            }).setNegativeButton("Cancelar",null).show();
    }
    void settings(){showSettings("","");}
    void showSettings(String game,String title){
        if(panel!=null||pairs!=null)return;
        tone(openSound);
        openSettings(game,title,0);
    }
    void openSettings(String game,String title,int section){
        panel=new AccessoryPanel(this,game,title,section);
        updateBack();
        scroll.setVisibility(View.GONE);
        window.addView(panel,new FrameLayout.LayoutParams(-1,-1));
    }
    void closeSettings(){
        if(panel==null)return;
        window.removeView(panel);panel=null;heldDirection=0;
        scroll.setVisibility(View.VISIBLE);
        tone(backSound);render();
    }
    void openPairs(int[] state){
        if(panel!=null||pairs!=null)return;
        scroll.setVisibility(View.GONE);
        pairs=new PairPanel(this,state);
        window.addView(pairs,new FrameLayout.LayoutParams(-1,-1));
        updateBack();
    }
    void closePairs(){
        if(pairs==null)return;
        window.removeView(pairs);pairs=null;heldDirection=0;
        scroll.setVisibility(View.VISIBLE);tone(backSound);render();
    }
    // Legacy fallback. From API 33, updateBack() registers NewBack only on internal screens.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed(){navigateBack();}
    void navigateBack(){
        if(pairs!=null)closePairs();
        else if(panel!=null)panel.previous();
        else if(page!=0)tab(0);
        else super.onBackPressed();
    }
    void launch(Entry e){
        if(e==BUILTIN){
            prefs.edit().putString("last",e.id).apply();
            openPairs(null);return;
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
        if(page==2||games.isEmpty())return false;
        select(games.get(next(games.indexOf(current()),delta,games.size())));return true;
    }
    boolean arrows(int code){
        if(pairs==null&&panel==null&&(getCurrentFocus() instanceof ImageButton||getCurrentFocus()==null)){
            if(code==KeyEvent.KEYCODE_DPAD_LEFT&&step(-1))return true;
            if(code==KeyEvent.KEYCODE_DPAD_RIGHT&&step(1))return true;
        }
        return false;
    }
    void sendDirection(int code){
        if(arrows(code))return;
        super.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code));
        super.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,code));
    }
    @Override public boolean dispatchKeyEvent(KeyEvent k){
        if(panel!=null&&panel.handle(k))return true;
        int code=k.getKeyCode();
        if(pairs!=null&&code==KeyEvent.KEYCODE_ESCAPE){
            if(k.getAction()==KeyEvent.ACTION_UP)closePairs();
            return true;
        }
        if(code==KeyEvent.KEYCODE_BUTTON_A||code==KeyEvent.KEYCODE_BUTTON_B){
            if(k.getAction()==KeyEvent.ACTION_DOWN&&k.getRepeatCount()==0){
                if((code==KeyEvent.KEYCODE_BUTTON_A)!=(option(SWAP)==1)){
                    View v=getCurrentFocus();
                    if(v!=null)v.performClick();
                    else if(pairs==null&&panel==null&&page!=2&&current()!=null)launch(current());
                }else if(pairs!=null)closePairs();
                else if(panel!=null)panel.previous();
                else if(page!=0)tab(0);
                else finish();
            }
            return true;
        }
        if(k.getAction()!=KeyEvent.ACTION_DOWN)return super.dispatchKeyEvent(k);
        if(code==KeyEvent.KEYCODE_BUTTON_L1||code==KeyEvent.KEYCODE_BUTTON_R1){
            if(pairs==null&&option(SHOULDERS)==1&&k.getRepeatCount()==0){
                int delta=code==KeyEvent.KEYCODE_BUTTON_L1?-1:1;
                if(panel!=null)panel.show(Math.floorMod(panel.section+delta,panel.game.isEmpty()?5:3));
                else tab(page+delta);
            }
            return true;
        }
        int ch=Character.toUpperCase(k.getUnicodeChar());
        boolean plain=!k.isCtrlPressed()&&!k.isAltPressed()&&!k.isMetaPressed();
        if(pairs==null&&panel==null&&k.getRepeatCount()==0&&plain){
            Entry e=page!=2?current():null;
            if(ch==option(MENU)||code==KeyEvent.KEYCODE_BUTTON_START){quick();return true;}
            if(ch==option(ADD)){choose();return true;}
            if(e!=null){
                if(ch==option(PLAY)){tone(openSound);launch(e);return true;}
                if(ch==option(FAVORITE)||code==KeyEvent.KEYCODE_BUTTON_Y){favorite(e);return true;}
                if(code==KeyEvent.KEYCODE_BUTTON_X){gameOptions(e);return true;}
            }
        }
        int arrow=code;
        if(plain&&option(WASD)==1){
            if(ch=='A')arrow=KeyEvent.KEYCODE_DPAD_LEFT;
            if(ch=='D')arrow=KeyEvent.KEYCODE_DPAD_RIGHT;
            if(ch=='W')arrow=KeyEvent.KEYCODE_DPAD_UP;
            if(ch=='S')arrow=KeyEvent.KEYCODE_DPAD_DOWN;
        }
        if(arrow>=KeyEvent.KEYCODE_DPAD_UP&&arrow<=KeyEvent.KEYCODE_DPAD_RIGHT){
            long now=SystemClock.uptimeMillis();
            boolean pad=k.isFromSource(InputDevice.SOURCE_GAMEPAD)||k.isFromSource(InputDevice.SOURCE_DPAD);
            if(k.getRepeatCount()>0&&now-lastArrow<InputRules.interval(option(pad?REPEAT:KEY_SPEED)))return true;
            lastArrow=now;
            if(code!=arrow){sendDirection(arrow);return true;}
            if(arrows(arrow))return true;
        }
        return super.dispatchKeyEvent(k);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent m){
        if(panel!=null&&panel.motion(m))return true;
        if(m.isFromSource(InputDevice.SOURCE_CLASS_JOYSTICK)){
            int dir=InputRules.direction(m.getAxisValue(MotionEvent.AXIS_HAT_X),m.getAxisValue(MotionEvent.AXIS_HAT_Y),35);
            int stick=option(STICK);
            if(dir==0&&stick!=2)dir=InputRules.direction(m.getAxisValue(stick==0?MotionEvent.AXIS_X:MotionEvent.AXIS_Z),
                m.getAxisValue(stick==0?MotionEvent.AXIS_Y:MotionEvent.AXIS_RZ),option(ZONE));
            long now=SystemClock.uptimeMillis();
            if(dir!=0&&(dir!=heldDirection||now-lastAxis>=InputRules.interval(option(REPEAT)))){
                lastAxis=now;
                sendDirection(dir==-1?KeyEvent.KEYCODE_DPAD_LEFT:dir==1?KeyEvent.KEYCODE_DPAD_RIGHT:
                    dir==-2?KeyEvent.KEYCODE_DPAD_UP:KeyEvent.KEYCODE_DPAD_DOWN);
            }
            heldDirection=dir;return true;
        }
        if(pairs==null&&panel==null&&m.isFromSource(InputDevice.SOURCE_MOUSE)&&m.getAction()==MotionEvent.ACTION_SCROLL&&
           page!=2&&!games.isEmpty()&&option(WHEEL)==1){
            int delta=InputRules.wheel(m.getAxisValue(MotionEvent.AXIS_VSCROLL),option(REVERSE)==1);
            long now=SystemClock.uptimeMillis();
            if(delta!=0&&now-lastWheel>=InputRules.interval(option(WHEEL_SPEED))){
                lastWheel=now;step(delta);
            }
            return true;
        }
        return super.dispatchGenericMotionEvent(m);
    }
}
