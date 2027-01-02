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
    static boolean performance(MainActivity h,MainActivity.Entry e){
        return PairBuild.PS2&&ps2(e)&&(e.id.startsWith(StationCatalog.PARTS)||Tenkaichi.fromId(e.id)!=null||Tenkaichi.named(e.title)||h.prefs.getBoolean("bt3."+e.id,false));
    }
    static boolean g34(){return Ps2Mode.g34(android.os.Build.MODEL);}
    static Ps2Mode mode(MainActivity h,MainActivity.Entry e){
        Ps2Mode initial=e.id.startsWith(StationCatalog.PARTS)?Ps2Mode.COMPAT:Ps2Mode.forModel(android.os.Build.MODEL);
        return performance(h,e)?Ps2Mode.resolve(h.prefs.getInt(Ps2Mode.speedKey(g34(),e.id),initial.ordinal())):Ps2Mode.ORIGINAL;
    }
    static boolean vulkan(MainActivity h,MainActivity.Entry e){
        return mode(h,e).allowsVulkan() && (performance(h,e)||Tenkaichi.named(e.title)) && h.prefs.getBoolean(Ps2Mode.videoKey(g34(),e.id),!g34())
                && h.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_VERSION,0x00400000);
    }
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
    private final StationCatalog.Item remote;
    PairMenu(MainActivity host,MainActivity.Entry entry){this(host,entry,null);}
    PairMenu(MainActivity host,MainActivity.Entry entry,StationCatalog.Item online){
        h=host;e=entry;remote=online;
        pads=new PadPair(h,null,this::update);pads.load(h.prefs);
        dialog=new Dialog(h,android.R.style.Theme_Material_Dialog_NoActionBar){
            @Override public boolean dispatchKeyEvent(KeyEvent k){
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
    private final Button[] modes=new Button[Ps2Mode.values().length];
    private TextView explanation;
    private CheckBox driver;
    private boolean syncingDriver;
    void chooseMode(Ps2Mode mode){
        h.prefs.edit().putInt(Ps2Mode.speedKey(g34(),e.id),mode.ordinal()).apply();
        showMode(mode);
    }
    private void showMode(Ps2Mode mode){
        for(Ps2Mode p:Ps2Mode.values()){
            Button b=modes[p.ordinal()];
            boolean chosen=p==mode;
            b.setSelected(chosen);
            b.setText((chosen?"✓  ":"")+p.label);
            b.setTextColor(chosen?0xff062037:0xffe3f3ff);
            android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();
            bg.setCornerRadius(dp(11));
            bg.setColor(chosen?0xff78def7:0xff1c344e);
            bg.setStroke(dp(1),b.isFocused()?0xffffffff:0xff386282);
            b.setBackground(bg);
        }
        if(driver!=null){
            syncingDriver=true;
            driver.setEnabled(mode.allowsVulkan());
            driver.setChecked(mode.allowsVulkan()&&vulkan(h,e));
            syncingDriver=false;
        }
        explanation.setText(mode==Ps2Mode.FAST?"OpenGL direto · metade da resolução interna em cada eixo. Pode omitir quadros em cenas pesadas. Use Estável se a imagem falhar.":
                mode==Ps2Mode.ORIGINAL?"Tela cheia em 4:3 e ritmo original do PS2. Use se houver falhas no jogo.":
                mode==Ps2Mode.COMPAT?(g34()?"Moto G34 · 480 × 360. Desmarque Vulkan para usar OpenGL compatível e saída direta.":"Até 640 × 480. Com Vulkan desmarcado, usa OpenGL compatível e saída direta."):
                mode==Ps2Mode.LIGHT?"Até 640 × 480, com o processador emulado a 75%.":
                "Até 480 × 360, com o processador emulado a 60%. Se a partida fechar, use Estável.");
    }
    private void profiles(){
        LinearLayout bar=row();
        for(Ps2Mode p:Ps2Mode.values()){
            Button b=btn(p.label,()->chooseMode(p));
            b.setTextSize(12);
            modes[p.ordinal()]=b;
            b.setOnFocusChangeListener((v,focus)->{
                if(v.getBackground() instanceof GradientDrawable)
                    ((GradientDrawable)v.getBackground()).setStroke(dp(focus?2:1),focus?0xffffffff:0xff386282);
            });
            add(bar,b,41);
        }
        explanation=label("",12,0xffc3d8f1);
        explanation.setSingleLine(false);explanation.setMaxLines(3);explanation.setPadding(dp(4),dp(5),dp(4),dp(4));
        body.addView(explanation);showMode(mode(h,e));
        LinearLayout tools=row();
        if(h.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_VERSION,0x00400000)){
            CheckBox vk=new CheckBox(h);driver=vk;vk.setText("Usar Vulkan");vk.setChecked(vulkan(h,e));vk.setEnabled(mode(h,e).allowsVulkan());
            vk.setOnCheckedChangeListener((v,b)->{if(!syncingDriver&&v.isEnabled())h.prefs.edit().putBoolean(Ps2Mode.videoKey(g34(),e.id),b).apply();});add(tools,vk,40);
        }
        CheckBox meter=new CheckBox(h);meter.setText("Mostrar desempenho");meter.setTextSize(13);
        meter.setChecked(h.prefs.getBoolean("meter."+e.id,true));
        meter.setOnCheckedChangeListener((v,b)->h.prefs.edit().putBoolean("meter."+e.id,b).apply());add(tools,meter,40);
        LinearLayout play=row();
        add(play,btn("Jogar solo",()->play(false)),46);add(play,launch,46);
    }
    void main(){
        if(launch.getParent() instanceof ViewGroup)((ViewGroup)launch.getParent()).removeView(launch);
        body.removeAllViews();edit=selected=-1;boolean tune=performance(h,e);
        title(remote!=null?"Jogar por partes    •    Desempenho":tune?"Tenkaichi 3    •    Desempenho":"Dois jogadores   •   "+e.title);
        if(psp(e)&&!PairBuild.PSP&&h.getPackageName().endsWith(".bt3"))info("Este piloto é para PS2. PSP disponível em modo solo.");
        else if(ps2(e)&&!PairBuild.PS2)info("Esta compilação não possui a segunda porta de PS2. Use o piloto com suporte a dois controles.");
        else if(tune){
            String last=h.prefs.getString("ps2.issue."+e.id,"");
            if(!last.isEmpty()&&(!g34()||h.prefs.contains(Ps2Mode.speedKey(true,e.id))))info(last);
            profiles();
            info("Para jogar em dupla, conecte os controles e escolha Duel → 1P VS 2P → Single Battle.");
        }else info(psp(e)?"PSP experimental  ·  Abra Network Battle nas duas telas. Crie uma sala em J1 e entre com J2. Use a mesma versão nos dois lados.":"PS2  ·  Selecione o modo para dois jogadores dentro do jogo.");
        for(int i=0;i<2;i++){
            int p=i;LinearLayout l=row();names[p]=label("",14,0xff91eaff);l.addView(names[p],new LinearLayout.LayoutParams(0,dp(43),1));
            l.addView(btn("Botões J"+(p+1),()->editor(p)),dp(112),dp(43));
        }
        LinearLayout line=row();
        add(line,btn("Trocar lados",()->{pads.seats.swap();update();}),44);
        if(!tune){add(line,btn("Jogar solo",()->play(false)),44);add(line,launch,44);}
        CheckBox badge=new CheckBox(h);badge.setText("Mostrar selo 2P na biblioteca");badge.setTextSize(13);
        badge.setChecked(!badge(h,e).isEmpty());badge.setOnCheckedChangeListener((v,b)->{h.prefs.edit().putBoolean("duo."+e.id,b).apply();h.render();});
        body.addView(badge);
        update();
    }
    void update(){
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
        dialog.dismiss();h.window.postDelayed(()->{
            if(!h.hasWindowFocus()||h.isFinishing()||h.access.restrict(e))return;
            if(remote!=null){
                if(!h.room.catalog.playable(remote)){h.tip("O catálogo mudou. Selecione o jogo outra vez.");return;}
                h.launcher.start(e,pair?pads:null,remote);
            }else if(h.byId(e.id)!=null)h.launcher.start(e,pair?pads:null);
        },180);
    }
}