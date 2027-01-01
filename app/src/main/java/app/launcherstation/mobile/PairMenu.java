package app.launcherstation.mobile;
import android.app.*;
import android.view.*;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import static android.view.ViewGroup.LayoutParams.*;
import java.util.Locale;

final class PairMenu {
    static boolean psp(MainActivity.Entry e){return e.component==null&&PspDisc.isDisc(e.id);}
    static boolean ps2(MainActivity.Entry e){return e.component==null&&e.id.startsWith("@file.ps2.")&&!DiscCatalog.RACING.id.equals(e.id);}
    static boolean supports(MainActivity.Entry e){return psp(e)||ps2(e);}
    static boolean known(String title){
        String s=title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
        return Tenkaichi.named(title)||s.contains("shinbudokai")||s.contains("dragonballzbudokai")||s.contains("dragonballzinfiniteworld");
    }
    static String badge(MainActivity h,MainActivity.Entry e){
        return h.prefs.getBoolean("duo."+e.id,supports(e)&&known(e.title))?(psp(e)?"2P · Ad hoc":"2P · Local"):"";
    }
    final MainActivity h;
    final MainActivity.Entry e;
    final PadPair pads;
    final Dialog dialog;
    final LinearLayout body;
    final TextView[] names=new TextView[2];
    final Button launch;
    PairCheck check;
    void test(){
        body.removeAllViews();edit=-1;selected=-1;title("Teste dos controles    /    PS2");
        info("Use os dois controles juntos. Cada lado mostra os comandos da sua porta.");
        check=new PairCheck(this);body.addView(check,MATCH_PARENT,dp(164));
        Button back=btn("Concluir teste",this::main);body.addView(back,MATCH_PARENT,dp(42));
    }
    int edit=-1;
    int selected=-1;
    final Button[] mapping=new Button[16];
    int dp(int i){return h.dp(i);}
    TextView label(String s,int size,int color){
        TextView t=new TextView(h);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        t.setMaxLines(1);t.setEllipsize(android.text.TextUtils.TruncateAt.END);t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }
    Button btn(String title,Runnable run){
        Button b=new Button(h);b.setText(title);b.setTextSize(13);b.setAllCaps(false);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setMaxLines(1);b.setPadding(dp(4),0,dp(4),0);
        b.setOnClickListener(v->run.run());return b;
    }
    void add(LinearLayout l,View t,int height){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(height),1);p.setMargins(dp(3),0,dp(3),0);l.addView(t,p);
    }
    LinearLayout row(){LinearLayout l=new LinearLayout(h);body.addView(l,MATCH_PARENT,WRAP_CONTENT);return l;}
    void info(String s){TextView t=label(s,13,0xffbfd4ec);t.setSingleLine(false);t.setMaxLines(4);t.setPadding(0,dp(4),0,dp(5));body.addView(t);}
    PairMenu(MainActivity host,MainActivity.Entry entry){
        h=host;e=entry;
        pads=new PadPair(h,null,this::update);pads.load(h.prefs);
        dialog=new Dialog(h,android.R.style.Theme_Material_Dialog_NoActionBar){
            @Override public boolean dispatchKeyEvent(KeyEvent k){
                if(check!=null){
                    if(k.getKeyCode()==KeyEvent.KEYCODE_BACK||k.getKeyCode()==KeyEvent.KEYCODE_ESCAPE){
                        if(k.getAction()==KeyEvent.ACTION_UP)main();return true;
                    }
                    if(check.button(k))return true;
                }
                if(selected>=0&&k.getKeyCode()==KeyEvent.KEYCODE_BACK){selected=-1;refresh();return true;}
                int button=PadPair.button(k.getKeyCode());
                if(selected>=0&&button>=0){
                    if(k.getAction()==KeyEvent.ACTION_UP&&pads.seats.index(k.getDeviceId())==edit){
                        Seats.assign(pads.map[edit],button,selected);selected=-1;pads.save(h.prefs);refresh();
                    }
                    return true;
                }
                return super.dispatchKeyEvent(k);
            }
            @Override public boolean dispatchGenericMotionEvent(MotionEvent event){
                return check!=null&&check.motion(event)||super.dispatchGenericMotionEvent(event);
            }
        };
        launch=btn(psp(e)?"Iniciar dois PSP":"Jogar em dupla",()->play(true));
        body=new LinearLayout(h);body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(18),dp(14),dp(18),dp(12));
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff183753,0xff0a1528});
        bg.setCornerRadius(dp(18));body.setBackground(bg);
        ScrollView scroll=new ScrollView(h);scroll.addView(body);dialog.setContentView(scroll);
        dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        dialog.setOnDismissListener(d->{pads.stop();if(h.dialog==dialog)h.dialog=null;h.input.release();});
    }
    void show(){
        if(h.access.restrict(e))return;
        h.dialog=dialog;main();pads.start();dialog.show();h.immersive(dialog.getWindow());
        dialog.getWindow().setLayout(Math.min(dp(570),h.getResources().getDisplayMetrics().widthPixels-dp(28)),WRAP_CONTENT);
    }
    void title(String s){
        TextView t=label(s,19,0xffeaf7ff);t.setTypeface(Typeface.DEFAULT_BOLD);body.addView(t);
    }
    void main(){
        check=null;
        if(launch.getParent() instanceof ViewGroup)((ViewGroup)launch.getParent()).removeView(launch);
        body.removeAllViews();edit=selected=-1;title("Dois jogadores   •   "+e.title);
        if(psp(e)&&!PairBuild.PSP&&h.getPackageName().endsWith(".bt3"))info("Este piloto é para PS2. PSP disponível em modo solo.");
        else if(ps2(e)&&!PairBuild.PS2)info("Esta compilação não possui a segunda porta de PS2. Use o piloto com suporte a dois controles.");
        else if(ps2(e)&&Tenkaichi.named(e.title)){
            info("No jogo, abra Duel → 1P VS 2P → Single Battle. Cada jogador usa seu próprio controle.");
            if(h.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_VERSION,0x00400000)){
                CheckBox vk=new CheckBox(h);vk.setText("Usar Vulkan");vk.setChecked(h.prefs.getBoolean("vk."+e.id,true));
                vk.setOnCheckedChangeListener((v,b)->h.prefs.edit().putBoolean("vk."+e.id,b).apply());body.addView(vk);
            }
        }else info(psp(e)?"PSP experimental  ·  Abra Network Battle nas duas telas. Crie uma sala em J1 e entre com J2. Use a mesma versão nos dois lados.":"PS2  ·  Selecione o modo para dois jogadores dentro do jogo.");
        for(int i=0;i<2;i++){
            int p=i;LinearLayout l=row();names[p]=label("",14,0xff91eaff);l.addView(names[p],new LinearLayout.LayoutParams(0,dp(43),1));
            l.addView(btn("Botões J"+(p+1),()->editor(p)),dp(112),dp(43));
        }
        LinearLayout line=row();
        add(line,btn("Trocar lados",()->{pads.seats.swap();update();}),44);
        add(line,btn("Jogar solo",()->play(false)),44);add(line,launch,44);
        CheckBox badge=new CheckBox(h);badge.setText("Mostrar selo 2P na biblioteca");badge.setTextSize(13);
        badge.setChecked(!badge(h,e).isEmpty());badge.setOnCheckedChangeListener((v,b)->{h.prefs.edit().putBoolean("duo."+e.id,b).apply();h.render();});
        LinearLayout footer=row();
        add(footer,badge,42);if(ps2(e))add(footer,btn("Testar controles",this::test),42);
        update();
    }
    void update(){
        if(check!=null){check.release();return;}
        if(edit>=0)return;
        for(int i=0;i<2;i++)if(names[i]!=null)names[i].setText("J"+(i+1)+"     "+pads.name(i)+(pads.seats.id[i]>=0?"  #"+pads.seats.id[i]:""));
        launch.setEnabled(pads.seats.ready()&&enabled());
    }
    void editor(int p){
        edit=p;body.removeAllViews();title("Botões do jogador "+(p+1));
        info("Escolha uma ação e pressione o botão desejado no controle J"+(p+1)+". Os dois comandos trocam de lugar.");
        LinearLayout l=null;
        for(int i=0;i<16;i++){
            if(i%4==0)l=row();
            int j=i;mapping[i]=btn("",()->{selected=j;refresh();});add(l,mapping[i],42);
        }
        l=row();add(l,btn("Restaurar",()->{pads.map[p]=Seats.mapping();pads.save(h.prefs);selected=-1;refresh();}),43);
        add(l,btn("Concluir",this::main),43);refresh();
    }
    void refresh(){
        for(int i=0;i<16;i++)mapping[pads.map[edit][i]].setText(selected==pads.map[edit][i]?"Pressione…":PadPair.labels[pads.map[edit][i]]+"  ←  "+PadPair.labels[i]);
    }
    private boolean enabled(){
        if(ps2(e))return PairBuild.PS2;
        return PairBuild.PSP||!h.getPackageName().endsWith(".bt3");
    }
    void play(boolean pair){
        if(pair&&(!pads.seats.ready()||!enabled()))return;
        dialog.dismiss();
        h.window.postDelayed(new Runnable(){
            int retries=25;
            @Override public void run(){
                if(h.isFinishing()||h.isDestroyed()||h.byId(e.id)==null||h.userScreen!=null||h.switching)return;
                if(!h.hasWindowFocus()){if(retries-->0)h.window.postDelayed(this,75);return;}
                if(!h.access.restrict(e))h.launcher.start(e,pair?pads:null);
            }
        },180);
    }
}