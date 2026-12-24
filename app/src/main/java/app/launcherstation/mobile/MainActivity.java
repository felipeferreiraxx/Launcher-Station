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
    int click,move,page,revision;
    volatile int screen;
    boolean loaded, axisActive, scanFailed;
    String selected="";
    LinearLayout root;
    FrameLayout window;
    AlertDialog dialog;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("library", MODE_PRIVATE);
        selected=prefs.getString("last","");
        if(state!=null){selected=state.getString("selected",""); page=state.getInt("page");}
        sounds=new SoundPool.Builder().setMaxStreams(3).setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build()).build();
        click=sounds.load(this,R.raw.confirm,1); move=sounds.load(this,R.raw.move,1);
        window=new FrameLayout(this);
        ImageView art=new ImageView(this);
        art.setImageResource(R.drawable.cosmos);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        window.addView(art,new FrameLayout.LayoutParams(-1,-1));
        ScrollView scroll=new ScrollView(this);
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
        render();
    }
    @Override protected void onResume(){ super.onResume(); axisActive=false; scan(); }
    @Override protected void onSaveInstanceState(Bundle out){
        out.putString("selected",selected); out.putInt("page",page); super.onSaveInstanceState(out);
    }
    @Override protected void onDestroy(){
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
    void tone(int id){ if(!prefs.getBoolean("mute",false))sounds.play(id,.38f,.38f,1,0,1); }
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
        int frame=++screen;
        root.removeAllViews();
        int width=getResources().getConfiguration().screenWidthDp;
        int pad=dp(width<500?14:32); root.setPadding(pad,dp(14),pad,dp(18));
        LinearLayout top=row();
        TextView brand=label(top,"STATION   ",20,WHITE);
        brand.setLetterSpacing(.12f);brand.setTypeface(Typeface.DEFAULT_BOLD);
        action(top,"Ajustes",false,this::settings);
        action(top,"Adicionar",false,this::choose);
        LinearLayout nav=row();
        String[] tabs={"Jogos","Favoritos","Explorar"};
        for(int i=0;i<tabs.length;i++){
            int tab=i;action(nav,tabs[i],page==i,()->tab(tab));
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
            int side=dp(width<500?78:94);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(side,side);
            p.setMargins(dp(5),dp(14),dp(5),dp(10));rail.addView(tile,p);
            tile.setContentDescription(e.title);tile.setScaleType(ImageView.ScaleType.FIT_CENTER);
            tile.setPadding(dp(9),dp(9),dp(9),dp(9));
            focusStyle(tile,0xca101c2f,chosen?WHITE:0,18);
            if(icons.containsKey(e.id))tile.setImageDrawable(icons.get(e.id));
            else worker.execute(()->{
                if(frame!=screen)return;
                try{
                    Drawable icon=getPackageManager().getActivityIcon(e.component);
                    runOnUiThread(()->{if(frame==screen){icons.put(e.id,icon);tile.setImageDrawable(icon);}});
                }catch(PackageManager.NameNotFoundException|RuntimeException ignored){}
            });
            tile.setOnClickListener(v->{if(chosen)launch(e);else select(e);});
            if(chosen)tile.post(()->{
                if(frame!=screen)return;
                ((HorizontalScrollView)rail.getParent()).scrollTo(Math.max(0,tile.getLeft()-dp(10)),0);
                tile.requestFocus();
            });
        }
        Entry e=current(); if(e==null)return;
        label(root,"ANDROID    /    "+profiles[profile(e)],13,ICE);
        TextView title=label(root,e.title,width<500?30:40,WHITE);
        title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout actions=row();
        action(actions,"Jogar",true,()->launch(e));
        action(actions,flag("star.",e.id)?"Desfavoritar":"Favoritar",false,()->{
            prefs.edit().putBoolean("star."+e.id,!flag("star.",e.id)).apply();filter();render();
        });
        action(actions,"Perfil",false,()->profileDialog(e));
        action(actions,"Ocultar",false,()->{
            prefs.edit().putBoolean("hide."+e.id,true).apply();filter();render();tip("Restaure em Adicionar");
        });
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
        if(!prefs.getBoolean("reduce",false)){root.setAlpha(.84f);root.animate().alpha(1f).setDuration(150).start();}
    }
    void choose(){
        if(all.isEmpty()){tip("Nenhum aplicativo visível. Atualize em Ajustes.");return;}
        List<Entry> snapshot=new ArrayList<>(all);
        String[] labels=new String[snapshot.size()];
        for(int i=0;i<labels.length;i++){Entry e=snapshot.get(i); labels[i]=e.title+"\n"+e.id;}
        dialog=new AlertDialog.Builder(this).setTitle("Adicionar à biblioteca")
            .setItems(labels,(d,i)->{
                selected=snapshot.get(i).id;
                prefs.edit().putBoolean("add."+selected,true).remove("hide."+selected).apply();tab(0);
            }).setNegativeButton("Cancelar",null).show();
    }
    void settings(){
        String[] keys={"mute","reduce","swap","dead","reverse","wasd"};
        boolean[] checked=new boolean[keys.length];
        for(int i=0;i<keys.length;i++)checked[i]=prefs.getBoolean(keys[i],false);
        dialog=new AlertDialog.Builder(this).setTitle("Ajustes do launcher")
            .setMultiChoiceItems(new String[]{"Silenciar efeitos","Reduzir animações","Trocar A e B",
                "Maior zona morta do analógico","Inverter roda do mouse","Teclas A e D para navegar"},
                checked,(d,i,val)->prefs.edit().putBoolean(keys[i],val).apply())
            .setPositiveButton("Pronto",null).setNeutralButton("Atualizar jogos",(d,i)->scan()).show();
    }
    void launch(Entry e){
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
    @Override public boolean dispatchKeyEvent(KeyEvent k){
        int code=k.getKeyCode();
        if(code==KeyEvent.KEYCODE_BUTTON_A||code==KeyEvent.KEYCODE_BUTTON_B){
            boolean accept=(code==KeyEvent.KEYCODE_BUTTON_A)!=prefs.getBoolean("swap",false);
            if(k.getAction()==KeyEvent.ACTION_DOWN && k.getRepeatCount()==0){
                if(accept){View v=getCurrentFocus();if(v!=null)v.performClick();else if(page!=2 && current()!=null)launch(current());}
                else if(page!=0)tab(0);else finish();
            }
            return true;
        }
        if(k.getAction()==KeyEvent.ACTION_DOWN){
            if(code==KeyEvent.KEYCODE_BUTTON_L1||code==KeyEvent.KEYCODE_BUTTON_R1){
                tab(page+(code==KeyEvent.KEYCODE_BUTTON_L1?-1:1));return true;
            }
            boolean letters=prefs.getBoolean("wasd",false);
            if(getCurrentFocus() instanceof ImageButton || getCurrentFocus()==null || letters &&
                    (code==KeyEvent.KEYCODE_A||code==KeyEvent.KEYCODE_D)){
                if((code==KeyEvent.KEYCODE_DPAD_LEFT||letters&&code==KeyEvent.KEYCODE_A)&&step(-1))return true;
                if((code==KeyEvent.KEYCODE_DPAD_RIGHT||letters&&code==KeyEvent.KEYCODE_D)&&step(1))return true;
            }
        }
        return super.dispatchKeyEvent(k);
    }
    @Override public boolean onGenericMotionEvent(MotionEvent m){
        if(m.isFromSource(InputDevice.SOURCE_CLASS_JOYSTICK)){
            boolean high=prefs.getBoolean("dead",false);
            int x=axis(m.getAxisValue(MotionEvent.AXIS_HAT_X),high);
            if(x==0)x=axis(m.getAxisValue(MotionEvent.AXIS_X),high);
            int y=axis(m.getAxisValue(MotionEvent.AXIS_HAT_Y),high);
            if(y==0)y=axis(m.getAxisValue(MotionEvent.AXIS_Y),high);
            if(!axisActive && (x!=0||y!=0)){
                int key=x!=0?(x>0?KeyEvent.KEYCODE_DPAD_RIGHT:KeyEvent.KEYCODE_DPAD_LEFT):
                    (y>0?KeyEvent.KEYCODE_DPAD_DOWN:KeyEvent.KEYCODE_DPAD_UP);
                dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,key));
                dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,key));
            }
            axisActive=x!=0||y!=0;return true;
        }
        return super.onGenericMotionEvent(m);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent m){
        if(m.isFromSource(InputDevice.SOURCE_MOUSE)&&m.getAction()==MotionEvent.ACTION_SCROLL){
            float d=m.getAxisValue(MotionEvent.AXIS_VSCROLL);
            if(d!=0 && step((d<0?1:-1)*(prefs.getBoolean("reverse",false)?-1:1)))return true;
        }
        return super.dispatchGenericMotionEvent(m);
    }
}
