package app.launcherstation.mobile;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.util.*;
import static app.launcherstation.mobile.MainActivity.Entry;
import static app.launcherstation.mobile.InputRules.Option;
import static app.launcherstation.mobile.InputRules.Option.*;

final class Hub extends FrameLayout {
    static final int WHITE=0xfff6faff,SOFT=0xffbfd0e3;
    final String[] pages={"Visão geral","Continuar jogando","Troféus","Estatísticas","Temas","Capturas","Desempenho","TV e controles","Sistema","Downloads","Amigos","Notificações"};
    final int[] icons={R.drawable.ic_home,R.drawable.ic_play,R.drawable.ic_medal,R.drawable.ic_stats,R.drawable.ic_bag,R.drawable.ic_library,R.drawable.ic_power,R.drawable.ic_pad,R.drawable.ic_gear,R.drawable.ic_bag,R.drawable.ic_people,R.drawable.ic_medal};
    final MainActivity a;
    final Journal j;
    final ScrollView scroll,side;
    final LinearLayout content,nav;
    final TextView[] tabs=new TextView[pages.length];
    final float unit;
    int section,accent,revision;
    String game="";
    Runnable parent;
    private boolean loading;
    boolean allMedia;
    private final Runnable refresh=this::refreshMetrics;
    private void refreshMetrics(){if(a.hub==this&&section==6&&isShown()){if(a.hasWindowFocus())metrics();else postDelayed(refresh,10000);}}
    private final TextView heading;
    private TextView controllerStatus;
    void devices(){if(controllerStatus!=null&&section==7)controllerStatus.setText(a.input.devices(0));}
    private final View shade;
    Hub(MainActivity a){
        super(a);this.a=a;j=a.journal;
        int wd=getResources().getConfiguration().screenWidthDp;
        unit=Math.max(.56f,Math.min(wd/770f,getResources().getConfiguration().screenHeightDp/413f))*getResources().getDisplayMetrics().density;
        accent=a.ambience.accent;
        ImageView image=new ImageView(a);image.setImageResource(a.wallpaper());image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        addView(image,new LayoutParams(-1,-1));
        shade=new View(a);addView(shade,new LayoutParams(-1,-1));
        LinearLayout main=box(true);main.setPadding(px(37),px(14),px(39),px(18));addView(main,new LayoutParams(-1,-1));
        LinearLayout top=box(false);top.setGravity(Gravity.CENTER_VERTICAL);
        main.addView(top,new LinearLayout.LayoutParams(-1,px(55)));
        TextView exit=text("",14,WHITE,false);icon(exit,R.drawable.ic_arrow,20);
        exit.setPadding(px(10),0,0,0);press(exit,"Voltar",0x12ffffff,20,this::back);
        top.addView(exit,new LinearLayout.LayoutParams(px(40),px(40)));
        TextView title=text("Central",25,WHITE,false);title.setPadding(px(13),0,0,0);
        top.addView(title,new LinearLayout.LayoutParams(0,-1,1));
        top.addView(text(a.players.name(a.players.active),13,SOFT,false));
        ImageView pic=new ImageView(a);Portrait.show(pic,a.players.icon(a.players.active));pic.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable circle=new GradientDrawable();circle.setShape(GradientDrawable.OVAL);circle.setColor(0xff162334);
        pic.setBackground(circle);pic.setClipToOutline(true);
        LinearLayout.LayoutParams avatar=new LinearLayout.LayoutParams(px(30),px(30));avatar.leftMargin=px(11);top.addView(pic,avatar);
        LinearLayout panels=box(false);panels.setPadding(0,px(10),0,0);main.addView(panels,new LinearLayout.LayoutParams(-1,0,1));
        nav=box(true);side=new ScrollView(a);side.setVerticalScrollBarEnabled(false);side.addView(nav);
        panels.addView(side,new LinearLayout.LayoutParams(px(210),-1));
        for(int i=0;i<pages.length;i++){
            int id=i;TextView label=tabs[i]=text(pages[i],14,WHITE,false);icon(label,icons[i],18);
            label.setPadding(px(11),0,px(3),0);
            press(label,pages[i],0,9,()->show(id));slot(nav,label,39,2);
        }
        LinearLayout panel=box(true);panel.setPadding(px(26),0,0,0);panels.addView(panel,new LinearLayout.LayoutParams(0,-1,1));
        heading=text("",22,WHITE,false);panel.addView(heading,new LinearLayout.LayoutParams(-1,px(40)));
        content=box(true);scroll=new ScrollView(a);scroll.addView(content);scroll.setVerticalScrollBarEnabled(false);
        panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(a.option(REDUCE)==0){setAlpha(.35f);animate().alpha(1).setDuration(160).start();}
    }
    int px(float n){return Math.round(unit*n);}
    LinearLayout box(boolean vertical){LinearLayout l=new LinearLayout(a);if(vertical)l.setOrientation(LinearLayout.VERTICAL);return l;}
    TextView text(String s,float size,int color,boolean strong){
        TextView t=new TextView(a);t.setText(s);t.setTextColor(color);t.setTypeface(strong?a.bold:a.regular);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(size));t.setGravity(Gravity.CENTER_VERTICAL);return t;
    }
    void icon(TextView tv,int id,int size){
        Drawable mark=a.getDrawable(id).mutate();mark.setTint(tv.getCurrentTextColor());mark.setBounds(0,0,px(size),px(size));
        tv.setCompoundDrawables(mark,null,null,null);tv.setCompoundDrawablePadding(px(11));
    }
    void slot(LinearLayout root,View v,int height,int gap){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,height<0?-2:px(height));p.topMargin=px(gap);root.addView(v,p);
    }
    void press(View v,String label,int fill,int radius,Runnable action){
        a.focusStyle(v,fill,0,radius);v.setFocusable(true);v.setSoundEffectsEnabled(false);v.setContentDescription(label);
        v.setOnClickListener(b->{if(a.hub==this){a.tone(a.click);action.run();}});
    }
    TextView note(String msg){
        TextView t=text(msg,13,SOFT,false);t.setPadding(px(3),px(5),px(4),px(5));slot(content,t,-1,4);return t;
    }
    LinearLayout row(String title,String detail,int icon,Runnable action){
        LinearLayout card=box(false);card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(px(15),px(9),px(13),px(9));card.setMinimumHeight(px(48));
        if(action!=null)press(card,title,0x18d0e3ff,9,action);else a.focusStyle(card,0x10ffffff,0,9);
        if(icon!=0){
            ImageView im=new ImageView(a);im.setImageResource(icon);im.setColorFilter(accent);
            LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(px(22),px(22));ip.rightMargin=px(14);card.addView(im,ip);
        }
        LinearLayout stack=box(true);card.addView(stack,new LinearLayout.LayoutParams(0,-2,1));
        TextView name=text(title,15,WHITE,false);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);stack.addView(name);
        if(!detail.isEmpty())stack.addView(text(detail,12.5f,SOFT,false));
        if(action!=null){TextView chevron=text("  ›",22,SOFT,false);card.addView(chevron);}
        slot(content,card,-1,6);return card;
    }
    void gameRow(StationCatalog.Item item,String detail,Runnable action){
        LinearLayout card=row(item.title,detail,0,action);
        GameCover cover=new GameCover(a,new MainActivity.Entry(item.key,item.title,null),item);
        cover.setBackgroundColor(0xff0b1727);
        cover.setScaleType(ImageView.ScaleType.FIT_CENTER);
        cover.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams frame=new LinearLayout.LayoutParams(px(58),px(64));
        frame.rightMargin=px(14);card.addView(cover,0,frame);
    }
    void start(String name,Runnable back){
        controllerStatus=null;revision++;parent=back;heading.setText(name);heading.setMaxLines(1);heading.setEllipsize(TextUtils.TruncateAt.END);
        removeCallbacks(refresh);content.removeAllViews();scroll.scrollTo(0,0);
    }
    void back(){a.tone(a.backSound);if(parent!=null)parent.run();else a.closeCentral();}
    @Override protected void onDetachedFromWindow(){removeCallbacks(refresh);super.onDetachedFromWindow();}
    boolean key(KeyEvent event){
        int c=AccessoryInput.normalize(event.getKeyCode());boolean down=event.getAction()==KeyEvent.ACTION_DOWN;
        if(c==KeyEvent.KEYCODE_ESCAPE||c==KeyEvent.KEYCODE_BACK){
            if(!down)back();return true;
        }
        if(c==KeyEvent.KEYCODE_BUTTON_A||c==KeyEvent.KEYCODE_BUTTON_B){
            if(down&&event.getRepeatCount()==0){
                if((c==KeyEvent.KEYCODE_BUTTON_A)==(a.option(SWAP)==1))back();
                else if(findFocus()!=null)findFocus().performClick();
                else tabs[section].requestFocusFromTouch();
            }
            return true;
        }
        if(c==KeyEvent.KEYCODE_BUTTON_L1||c==KeyEvent.KEYCODE_BUTTON_R1){
            if(down&&event.getRepeatCount()==0)show(Math.floorMod(section+(c==KeyEvent.KEYCODE_BUTTON_L1?-1:1),pages.length));
            return true;
        }
        return false;
    }
    void loaded(){if(loading){loading=false;show(section);}}
    void show(int id){
        section=Math.max(0,Math.min(pages.length-1,id));accent=a.ambience.accent;
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{
            0xff080e19,0xd0060b15,0xd9000000|((accent>>3)&0x001f1f1f)}));
        for(int i=0;i<tabs.length;i++){
            tabs[i].setTextColor(section==i?accent:SOFT);icon(tabs[i],icons[i],18);
            a.focusStyle(tabs[i],i==section?0x25cce4ff:0,0,9);tabs[i].setSelected(i==section);
        }
        start(pages[section],null);tabs[section].requestFocus();
        post(()->{if(a.hub==this)side.smoothScrollTo(0,Math.max(0,tabs[section].getBottom()-side.getHeight()+px(4)));});
        loading=!a.loaded&&(section<2||section==3||section==5);
        if(loading){note("Buscando jogos…");return;}
        switch(section){
            case 0:overview();break;
            case 1:recent();break;
            case 2:trophies();break;
            case 3:stats();break;
            case 4:themes();break;
            case 5:a.album.show(this);break;
            case 6:metrics();break;
            case 7:console();break;
            case 8:a.room.system(this);break;
            case 9:if(a.access.limited())note("Downloads bloqueados pelo controle parental.");else a.room.catalog.show(this);break;
            case 10:if(a.players.isGuest()||a.access.limited())note("Amigos indisponíveis neste perfil.");else a.house.show(this);break;
            case 11:
                String messages=a.prefs.getString("inbox","").trim();
                if(messages.isEmpty())note("Nenhuma notificação nova.");
                else {
                    note(messages);row("Limpar notificações","Somente deste perfil",R.drawable.ic_close,()->{a.prefs.edit().remove("inbox").apply();show(11);});
                }
                row("Recados e convites","Amigos do aparelho",R.drawable.ic_people,()->show(10));
                break;
        }
    }
    void highlight(String[] labels,String[] values){
        LinearLayout group=box(false);slot(content,group,78,6);
        for(int i=0;i<labels.length;i++){
            LinearLayout cell=box(true);cell.setPadding(px(13),px(9),px(3),px(8));
            a.focusStyle(cell,0x1dc9e2ff,0,10);
            cell.addView(text(labels[i],12,SOFT,false));
            TextView value=text(values[i],21,accent,false);value.setSingleLine(true);
            value.setAutoSizeTextTypeUniformWithConfiguration(Math.max(1,px(11)),Math.max(2,px(23)),1,TypedValue.COMPLEX_UNIT_PX);
            cell.addView(value,new LinearLayout.LayoutParams(-1,0,1));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);if(i>0)p.leftMargin=px(7);group.addView(cell,p);
        }
    }
    void overview(){
        highlight(new String[]{"Jogos","Tempo estimado","Troféus"},new String[]{""+a.games.size(),PlayRules.time(j.total()),j.rank()+" / 4"});
        List<Entry> recent=j.list(true);
        if(recent.isEmpty())row("Comece pela biblioteca","Abra seu primeiro jogo para ver o histórico",R.drawable.ic_play,()->{a.closeCentral();a.tab(1);});
        else entry(recent.get(0),true);
        row("Personalize o menu","Temas, fundos, avatares e som",R.drawable.ic_bag,()->show(4));
        row("Downloads","Catálogo e transferências",R.drawable.ic_bag,()->show(9));
        row("Ajustar o controle","Teste os analógicos e a zona morta",R.drawable.ic_pad,()->show(7));
    }
    void entry(Entry e,boolean resume){
        String detail=resume?"Continuar jogando   ·   "+java.text.DateFormat.getDateTimeInstance(3,3).format(new Date(j.last(e.id))):
            j.visits(e.id)+" sessões   ·   ≈ "+PlayRules.time(j.time(e.id));
        row(e.title,detail,resume?R.drawable.ic_play:R.drawable.ic_stats,()->{
            Entry actual=a.byId(e.id);
            if(actual==null||!a.games.contains(actual)){a.tip("Jogo indisponível");show(section);return;}
            a.selected=e.id;a.page=0;a.closeCentral();a.launch(actual);
        });
    }
    void recent(){
        List<Entry> games=j.list(true);
        if(games.isEmpty())note(j.saving()?"Seus últimos jogos aparecerão aqui quando você voltar ao launcher.":"Histórico pausado em Estatísticas.");
        for(int i=0;i<Math.min(games.size(),12);i++)entry(games.get(i),true);
        if(!games.isEmpty())note("O jogo decide se retoma a partida ou volta ao início.");
    }
    void trophies(){
        int[] colors={0xfff2ae80,0xffccd6ec,0xffffd379,0xffa1f1ff};
        String[] names={"Bronze   ·   Primeira partida","Prata   ·   Mais uma rodada","Ouro   ·   Explorador","Platina   ·   Presença constante"};
        String[] detail={"Abra 1 jogo","Inicie 3 sessões","Jogue 2 títulos e some 30 minutos","Complete 10 sessões em pelo menos 3 dias e alcance o ouro"};
        note("Nível "+(1+j.xp()/250)+"    ·    "+j.xp()+" XP    ·    "+(250-j.xp()%250)+" XP para subir de nível");
        note("Conquistas do launcher   ·   "+(25*j.rank())+"%");
        for(int i=0;i<4;i++){
            boolean won=i<j.rank();LinearLayout cell=row(names[i],(won?"Conquistado   ·   ":"")+detail[i],R.drawable.ic_medal,null);
            ((ImageView)cell.getChildAt(0)).setColorFilter(won?colors[i]:0xff788294);
            cell.setFocusable(true);
        }
    }
    void stats(){
        highlight(new String[]{"Sessões","Dias ativos","Tempo estimado"},new String[]{""+j.count(),""+j.days(),PlayRules.time(j.total())});
        note("Últimos 7 dias   ·   Tempo entre sair e voltar ao launcher, até 8 h por sessão. Pode incluir pausas.");
        LinearLayout week=box(false);slot(content,week,86,3);
        LocalDate day=LocalDate.now();long peak=1;
        for(int i=0;i<7;i++)peak=Math.max(peak,j.daily(day.minusDays(i)));
        for(int i=6;i>=0;i--){
            LocalDate date=day.minusDays(i);long ms=j.daily(date);
            LinearLayout col=box(true);col.setGravity(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
            week.addView(col,new LinearLayout.LayoutParams(0,-1,1));
            col.addView(text(ms<60000?ms/1000+"s":ms/60000+"m",11,SOFT,false));
            View bar=new View(a);bar.setBackgroundColor(ms>0?accent:0x447ab0e0);
            col.addView(bar,new LinearLayout.LayoutParams(px(15),px(2+49f*ms/peak)));
            col.addView(text(new String[]{"seg","ter","qua","qui","sex","sáb","dom"}[date.getDayOfWeek().getValue()-1],12,SOFT,false));
        }
        row(j.saving()?"Pausar histórico":"Ativar histórico","Inclui sessões e troféus deste perfil",R.drawable.ic_stats,()->{j.toggle();show(3);});
        row("Limpar atividade","Histórico, tempo e troféus",R.drawable.ic_reset,()->{
            start("Limpar atividade?",()->show(3));note("Apenas os dados de atividade deste perfil serão apagados.");
            row("Manter dados","",R.drawable.ic_arrow,()->show(3));row("Apagar atividade","",R.drawable.ic_close,()->{j.clear();show(3);});
        });
        List<Entry> sorted=j.list(false);
        if(!sorted.isEmpty())note("Jogos mais jogados");
        for(int i=0;i<Math.min(30,sorted.size());i++)entry(sorted.get(i),false);
    }
    void setting(Option o,int ic){
        int v=a.option(o);row(o.label,o.display(v),ic,()->{
            a.controls.put("",o,(v+1)%(o.max()+1));a.score.sync();a.restyle();show(section);
            if(o==AUDIOSET)a.tone(a.tabSound);
        });
    }
    void themes(){
        note("Coleção gratuita   ·   Toque para alternar. Alterações salvas neste perfil.");
        LinearLayout palette=box(false);slot(content,palette,55,7);
        for(int i=0;i<4;i++){
            int index=i;TextView t=text(THEME.display(i),13,0xff0b1421,true);t.setGravity(Gravity.CENTER);
            GradientDrawable swatch=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xfff5ffff,Ambience.COLORS[i]});
            swatch.setCornerRadius(px(10));swatch.setStroke(px(2),i==a.option(THEME)?WHITE:0x00888888);
            press(t,"Aplicar "+THEME.display(i),0,9,()->{a.controls.put("",THEME,index);a.restyle();show(4);});
            t.setBackground(swatch);t.setOnFocusChangeListener((v,on)->{v.setAlpha(on?1:.86f);swatch.setStroke(px(on?3:1),on?0xff377294:WHITE);});
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);if(i>0)p.leftMargin=px(7);palette.addView(t,p);
        }
        setting(RENDER,R.drawable.ic_display);setting(SAVER,R.drawable.ic_power);setting(DUST,R.drawable.ic_tune);
        row("Clássico","Âmbar, ondas e som suave",R.drawable.ic_display,()->a.room.preset(this,2,3,1));
        row("Órbita","Nebulosa, noite e cristal",R.drawable.ic_display,()->a.room.preset(this,1,2,2));
        row("Horizonte","Polar e som original",R.drawable.ic_display,()->a.room.preset(this,0,0,0));
        setting(WALL,R.drawable.ic_display);setting(AUDIOSET,R.drawable.ic_volume);setting(MOTION,R.drawable.ic_tune);
        row("Avatares","Escolher na edição do perfil",R.drawable.ic_people,()->{a.closeCentral();a.showUsers(true,true,null);});
        note("Luz e partículas pausam com a economia de bateria ou ao reduzir animações.");
    }
    void console(){
        setting(TV,R.drawable.ic_display);setting(DOCK,R.drawable.ic_display);
        note("Aumenta as capas e os textos e reserva margens para a TV. Conecte a saída de vídeo ou use o DeX pelo Android.");
        LinearLayout item=row("Central de controles",a.input.devices(0),R.drawable.ic_pad,()->{a.closeCentral();a.settings();});
        controllerStatus=(TextView)((LinearLayout)item.getChildAt(1)).getChildAt(1);
        row("Testar e calibrar","Botões, gatilhos e desvio dos analógicos",R.drawable.ic_tune,()->{a.closeCentral();a.settings();a.panel.beginTest();});
        row("Teclado e mouse","Configurar atalhos e navegação",R.drawable.ic_keyboard,()->{a.closeCentral();a.openSettings("","",1);});
        note("Use L1 e R1 para trocar de seção e o direcional para navegar.");
    }
    String gb(long n){return String.format(Locale.getDefault(),"%.1f GB",n/1e9);}
    void metrics(){
        removeCallbacks(refresh);int pos=scroll.getScrollY();
        content.removeAllViews();
        ActivityManager.MemoryInfo mem=new ActivityManager.MemoryInfo();
        a.getSystemService(ActivityManager.class).getMemoryInfo(mem);
        StatFs disk=new StatFs(a.getFilesDir().getPath());
        Intent b=a.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int power=b==null?-1:b.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
        int scale=b==null?0:b.getIntExtra(BatteryManager.EXTRA_SCALE,0);
        int heat=b==null?-1000:b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,-1000);
        highlight(new String[]{"Bateria","Temp. bateria","RAM disponível"},new String[]{
            power<0||scale<1?"—":Math.round(100f*power/scale)+"%",
            heat<=-1000?"—":String.format(Locale.getDefault(),"%.1f °C",heat/10f),gb(mem.availMem)});
        row("Diagnóstico e armazenamento","Teste local e estado térmico",R.drawable.ic_tune,()->show(8));
        row("Memória RAM",gb(mem.availMem)+" disponíveis de "+gb(mem.totalMem),R.drawable.ic_stats,null);
        row("Armazenamento interno",gb(disk.getAvailableBytes())+" livres de "+gb(disk.getTotalBytes()),R.drawable.ic_library,null);
        note("Leitura do Android a cada 10 segundos. A temperatura é da bateria.");
        note(a.getSystemService(PowerManager.class).isPowerSaveMode()?"Economia de bateria ativa":"Economia de bateria desativada");
        scroll.post(()->scroll.scrollTo(0,pos));if(isAttachedToWindow())postDelayed(refresh,10000);
    }
}
