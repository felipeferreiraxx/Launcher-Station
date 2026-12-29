package app.launcherstation.mobile;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;

import android.view.*;
import android.widget.*;
import static app.launcherstation.mobile.InputRules.*;
import static app.launcherstation.mobile.InputRules.Option.*;

/** A full-window panel above the library. No additional permissions or input services. */
final class AccessoryPanel extends FrameLayout {
    final MainActivity host;
    final ControlPrefs prefs;
    final String game,title;
    final LinearLayout tabs,content;
    final ScrollView body;
    final Button[] entries=new Button[SECTIONS.length];
    final boolean narrow;
    int section,preview;
    Option binding;
    boolean testing;
    TextView feedback;
    TextView active,connected;
    private TextView usb,axes;
    private PadMapping map;
    private int lastDevice=-1;
    private long lastPaint;
    private String lastKey="";
    void disconnected(int id){
        if(!testing||section!=0)return;
        if(map!=null&&map.sourceId()==id){show(0);host.tip("Controle alterado. Refaça o mapeamento.");return;}
        if(id==owner||id==lastDevice){
            resetReading();
            feedback.setText("Conexão alterada. Pressione um botão.");
        }
    }
    private final Runnable exitOnHold=()->{
        if(testing&&section==0&&isAttachedToWindow()&&hasWindowFocus()&&map==null)previous();
    };
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);if(!focus)removeCallbacks(exitOnHold);
    }
    private void resetReading(){
        removeCallbacks(exitOnHold);
        removeCallbacks(sample);owner=-1;lastDevice=-1;lastKey="";read=false;lastMovement=0;resting=0;lastPaint=0;
        if(calibration!=null)calibration.setText("Mova os dois analógicos e solte por 1,5 s.");
        if(axes!=null)axes.setText("Esquerdo  —     Direito  —     L2  —     R2  —");
    }
    @Override protected void onDetachedFromWindow(){removeCallbacks(exitOnHold);removeCallbacks(sample);super.onDetachedFromWindow();}
    void devices(){
        if(connected!=null&&section<3)connected.setText(host.input.devices(section));
        if(usb!=null&&testing&&section==0)usb.setText(UsbStatus.inspect(host));
    }
    private void status(){
        connected=host.label(content,"",12,0xffc7dfff);
        connected.setSingleLine(true);connected.setEllipsize(android.text.TextUtils.TruncateAt.END);
        devices();
    }
    private void bluetooth(){
        try{host.startActivity(new android.content.Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS));}
        catch(RuntimeException unavailable){host.tip("Abra o Bluetooth nos ajustes do Android.");}
    }
    final int[] icons={R.drawable.ic_pad,R.drawable.ic_keyboard,R.drawable.ic_mouse,R.drawable.ic_volume,R.drawable.ic_display};

    AccessoryPanel(MainActivity host,String game,String title,int initial){
        super(host);
        this.host=host;
        this.game=game;this.title=title;
        prefs=host.controls;
        narrow=getResources().getConfiguration().screenWidthDp<540;
        setBackgroundColor(0xff0a0b0e);
        ImageView sky=new ImageView(host);
        sky.setScaleType(ImageView.ScaleType.CENTER_CROP);
        sky.setImageResource(R.drawable.ambient);
        sky.setAlpha(.33f);
        addView(sky,new LayoutParams(-1,-1));
        View mist=new View(host);
        mist.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0x92403b3b,0xd012131b,0xe408090c}));
        addView(mist,new LayoutParams(-1,-1));
        LinearLayout main=column();
        int height=getResources().getConfiguration().screenHeightDp;
        boolean compact=height<370;
        int side=px(narrow?12:compact?24:37);
        main.setPadding(side,px(9),side,px(7));
        addView(main,new LayoutParams(-1,-1));
        LinearLayout top=new LinearLayout(host);
        top.setGravity(Gravity.CENTER_VERTICAL);main.addView(top,new LinearLayout.LayoutParams(-1,px(compact?48:64)));
        ImageButton close=new ImageButton(host);
        close.setImageResource(R.drawable.ic_arrow);close.setContentDescription("Voltar");
        close.setSoundEffectsEnabled(false);
        close.setOnClickListener(v->{host.tone(host.click);previous();});
        host.focusStyle(close,0x0affffff,0,24);
        top.addView(close,new LinearLayout.LayoutParams(px(37),px(37)));
        TextView name=host.label(top,"Configurações",narrow?20:compact?22:26,Color.WHITE);
        name.setPadding(px(13),0,0,0);
        name.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        TextView note=host.label(top,game.isEmpty()?host.players.name(host.players.active):title,13,0xffd7e4f5);
        note.setPadding(px(12),0,px(12),0);note.setMaxWidth(px(narrow?110:225));note.setSingleLine();
        ImageView avatar=new ImageView(host);
        avatar.setBackground(host.capsule(0xff0c192f,0,20));avatar.setClipToOutline(true);
        Portrait.show(avatar,host.players.icon(host.players.active));
        top.addView(avatar,new LinearLayout.LayoutParams(px(30),px(30)));
        LinearLayout row=new LinearLayout(host);
        row.setOrientation(narrow?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        main.addView(row,new LinearLayout.LayoutParams(-1,0,1));
        if(narrow){
            HorizontalScrollView scroller=new HorizontalScrollView(host);scroller.setHorizontalScrollBarEnabled(false);
            tabs=new LinearLayout(host);scroller.addView(tabs);row.addView(scroller,new LinearLayout.LayoutParams(-1,-2));
        }else{
            ScrollView scroller=new ScrollView(host);
            tabs=column();scroller.addView(tabs);row.addView(scroller,new LinearLayout.LayoutParams(px(Math.min(263,getResources().getConfiguration().screenWidthDp*27/100)),-1));
        }
        body=new ScrollView(host);
        body.setClipToOutline(true);
        GradientDrawable panel=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0x0dffffff,0x09ffffff,0x03ffffff});
        panel.setCornerRadius(px(4));
        body.setBackground(panel);
        body.setVerticalScrollBarEnabled(true);body.setScrollbarFadingEnabled(true);
        content=column();content.setPadding(px(narrow?5:13),px(6),px(12),px(5));body.addView(content);
        LinearLayout.LayoutParams area=new LinearLayout.LayoutParams(narrow?-1:0,narrow?0:-1,1);
        area.leftMargin=px(narrow?0:16);row.addView(body,area);
        for(int i=0;i<(game.isEmpty()?5:3);i++){
            int index=i;
            if(!narrow&&(i==0||i==3)&&getResources().getConfiguration().screenHeightDp>=384){
                TextView sectionTitle=host.label(tabs,i==0?"ACESSÓRIOS":"PREFERÊNCIAS",10,0xffbfbfc8);
                sectionTitle.setLetterSpacing(.16f);sectionTitle.setTypeface(host.bold);
                sectionTitle.setPadding(px(13),px(i==0?9:16),0,px(5));
            }
            entries[i]=host.action(tabs,SECTIONS[i],false,()->show(index));
            if(!narrow)entries[i].getLayoutParams().width=LayoutParams.MATCH_PARENT;
            entries[i].setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
            entries[i].setTextSize(narrow?12:15);entries[i].setMaxLines(2);
            int tabHeight=compact?40:44;
            entries[i].setMinHeight(px(tabHeight));entries[i].setMinimumHeight(px(tabHeight));
            if(compact)((LinearLayout.LayoutParams)entries[i].getLayoutParams()).setMargins(px(3),px(1),px(3),px(1));
            entries[i].setPadding(px(14),0,px(8),0);
            entries[i].setCompoundDrawablesWithIntrinsicBounds(icons[i],0,0,0);
            entries[i].setCompoundDrawablePadding(px(12));
            entries[i].setOnFocusChangeListener((v,focused)->{
                if(focused&&section!=index){host.tone(host.move);show(index);}
            });
        }
        TextView saved=host.label(main,"Alterações salvas neste aparelho",11,0xffb6b9c1);
        if(compact)saved.setPadding(px(3),px(2),0,0);
        saved.setCompoundDrawablePadding(px(5));saved.setGravity(Gravity.CENTER_VERTICAL);
        android.graphics.drawable.Drawable mark=host.getDrawable(R.drawable.ic_check);
        mark.setBounds(0,0,px(15),px(15));saved.setCompoundDrawables(mark,null,null,null);
        show(initial>=0&&initial<(game.isEmpty()?5:3)?initial:0);
        post(()->entries[section].requestFocus());
    }
    private int px(int v){return host.dp(v);}
    private LinearLayout column(){
        LinearLayout layout=new LinearLayout(host);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }
    private TextView text(String value){return host.label(content,value,13,0xffc9cbd0);}
    private Button line(String value,Runnable click){
        Button b=host.action(content,value,false,click);
        b.getLayoutParams().width=LayoutParams.MATCH_PARENT;
        b.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        b.setPadding(px(14),px(10),px(14),px(10));
        b.setTextSize(14);b.setMinimumHeight(px(41));b.setMinHeight(px(41));
        host.focusStyle(b,0x17ffffff,0,5);
        return b;
    }
    void show(int group){
        if(group<0||group>=entries.length||entries[group]==null)return;
        removeCallbacks(exitOnHold);removeCallbacks(sample);map=null;usb=null;axes=null;calibration=null;
        host.input.release();connected=null;preview++;section=group;binding=null;testing=false;feedback=null;
        content.removeAllViews();body.scrollTo(0,0);
        for(int i=0;i<entries.length;i++)if(entries[i]!=null){
            boolean selected=i==group;
            Button tab=entries[i];
            int color=selected?0xffffffff:0xffd2d3db;
            android.graphics.drawable.Drawable symbol=host.getDrawable(icons[i]).mutate();symbol.setTint(color);
            symbol.setBounds(0,0,px(21),px(21));tab.setCompoundDrawables(symbol,null,null,null);
            tab.setTextColor(color);tab.setTypeface(host.regular);
            host.focusStyle(tab,selected?0x1dffffff:0,selected?0xefffffff:0,4);
        }
        LinearLayout heading=new LinearLayout(host);
        heading.setGravity(Gravity.CENTER_VERTICAL);content.addView(heading);
        LinearLayout words=column();heading.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        TextView head=host.label(words,SECTIONS[group],22,Color.WHITE);head.setTypeface(host.regular);
        head.setPadding(px(7),px(5),0,0);
        String[] desc={"Aumente a zona morta se o cursor se mover sozinho.",
            "Toque em um atalho e pressione a nova tecla.",
            "Escolha como navegar entre as capas.",
            "Ajuste os sons do menu e da abertura.",
            "Personalize o início e os jogos visíveis."};
        TextView help=host.label(words,desc[group],12,0xffc6c7ce);
        help.setPadding(px(7),px(3),0,px(8));
        if(host.option(REDUCE)==0&&isAttachedToWindow()){
            content.animate().cancel();content.setAlpha(.5f);content.setTranslationX(px(8));
            content.animate().alpha(1f).translationX(0).setDuration(140).start();
        }
        if(group<3){
            ImageView image=new ImageView(host);
            image.setImageResource(new int[]{R.drawable.pad,R.drawable.keyboard,R.drawable.mouse}[group]);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            // Match the light-on-dark product illustrations in the simulator.
            android.graphics.drawable.BitmapDrawable art=(android.graphics.drawable.BitmapDrawable)image.getDrawable().mutate();
            art.getPaint().setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SCREEN));
            heading.addView(image,new LinearLayout.LayoutParams(px(narrow?73:127),px(62)));
        }
        else{
            ImageView symbol=new ImageView(host);symbol.setImageResource(icons[group]);
            symbol.setColorFilter(0xff98d9ff);heading.addView(symbol,new LinearLayout.LayoutParams(px(62),px(34)));
        }
        View split=new View(host);split.setBackgroundColor(0x44b8dfff);content.addView(split,new LinearLayout.LayoutParams(-1,1));
        if(!game.isEmpty()&&!prefs.custom(game)){
            text("Este jogo usa os ajustes gerais do launcher.");
            line("Criar ajustes para este jogo",()->{prefs.setCustom(game,true);show(group);});
            return;
        }
        if(group<3)status();
        if(group<3&&getResources().getConfiguration().screenWidthDp>=680){
            LinearLayout buttons=new LinearLayout(host);content.addView(buttons);
            tool(buttons,"Testar "+SECTIONS[group].toLowerCase(java.util.Locale.ROOT),R.drawable.ic_tune,()->beginTest());
            tool(buttons,"Restaurar padrão",R.drawable.ic_reset,()->restore(group));
        }else if(group<3)line("Testar "+SECTIONS[group].toLowerCase(java.util.Locale.ROOT),()->beginTest());
        if(group==0){
            line("Mapear botões",this::beginMap);
            line("Mapear X, Y, L1, R1, L2, R2, Start, Select, L3 e R3",()->beginMap(true));
        }
        if(group==4){
            line("Sistema, desempenho e armazenamento",()->{host.closeSettings();host.central(8);});
            line("Temas e tela de descanso",()->{host.closeSettings();host.central(4);});
            line("Ver abertura",host::previewIntro);
            text(host.scanFailed?"Falha ao buscar aplicativos. Tente atualizar.":"Jogos instalados na biblioteca  ·  "+host.installedCount());
            line("Atualizar jogos",()->{host.closeSettings();host.scan();});
            line("Adicionar jogo que não apareceu",()->{host.closeSettings();host.lookup(true);});
            line("Explorar arquivos",()->{host.closeSettings();host.imports.browse();});
        }
        for(Option o:Option.values())if(o.group==group)addOption(o);
        if(group<3)line("Abrir Bluetooth do Android",this::bluetooth);
        if(group==3)line("Ouvir efeitos",()->{
            if(host.option(MUTE)>0||host.option(LEVEL)==0){host.tip("Ative o som e aumente o volume.");return;}
            int[] clips={host.move,host.click,host.openSound,host.backSound,host.starSound,host.tabSound,host.loginSound,host.alertSound,host.errorSound,host.downloadSound,host.exitSound,host.bootSound,host.gameSound};
            int token=++preview;
            for(int i=0;i<clips.length;i++){
                int clip=clips[i];
                postDelayed(()->{if(token==preview&&isAttachedToWindow()&&section==3&&host.hasWindowFocus())host.tone(clip);},450L*(i+1)+(i==7?950:0));
            }
        });

        if(group>=3||getResources().getConfiguration().screenWidthDp<680)line("Restaurar padrão",()->restore(group));
        if(!game.isEmpty())line("Usar ajustes gerais",()->{prefs.setCustom(game,false);PadMapping.reset(host.prefs,game);show(group);});
        if(group<3)text("Jogos externos usam os próprios comandos. Para conexão com fio, use uma porta USB compatível com dados.");
    }
    private void restore(int group){
        prefs.reset(game,group);host.score.sync();if(group==0)PadMapping.reset(host.prefs,game);show(group);
    }
    private void beginMap(){beginMap(false);}
    private void beginMap(boolean extra){
        host.input.release();cancelBinding();removeCallbacks(exitOnHold);removeCallbacks(sample);map=new PadMapping(host,game,extra);
        testing=true;usb=null;axes=null;calibration=null;content.removeAllViews();status();
        feedback=host.label(content,map.prompt(),17,0xffa4e8ff);
        text(extra?"Pule os botões que já funcionam e os gatilhos que só enviam movimento.":"Use o mesmo controle. Para o direcional por eixo, pule as setas.");
        text("Este grupo é salvo no último passo. Voltar cancela.");
        line("Pular este botão",()->{map.skip();nextButton();});
        line("Cancelar",()->show(0));
        body.scrollTo(0,0);
    }
    private void nextButton(){
        if(map.done()){
            boolean valid=!map.name().isEmpty();
            if(valid)map.save();
            show(0);host.tip(valid?"Botões salvos neste perfil.":"Nenhum botão alterado.");
        }else feedback.setText(map.prompt());
    }
    private void tool(LinearLayout buttons,String label,int icon,Runnable action){
        Button button=host.action(buttons,label,false,action);
        button.setTextSize(13);button.setMinHeight(px(37));button.setMinimumHeight(px(37));
        button.setPadding(px(12),px(4),px(14),px(4));
        android.graphics.drawable.Drawable symbol=host.getDrawable(icon);
        symbol.setBounds(0,0,px(17),px(17));
        button.setCompoundDrawables(symbol,null,null,null);button.setCompoundDrawablePadding(px(7));
        host.focusStyle(button,0x17ffffff,0,5);
    }
    private int owner=-1;
    private float resting;
    private TextView calibration;
    private long lastMovement;
    private boolean read;
    private final Runnable sample=()->{
        if(!testing||section!=0||calibration==null||!isAttachedToWindow())return;
        long delta=android.os.SystemClock.uptimeMillis()-lastMovement;
        if(delta<1500){schedule(1500-delta);return;}
        int suggested=PlayRules.recommend(resting);
        calibration.setText(suggested<0?"Solte os analógicos e tente de novo.":"Desvio em repouso   "+Math.round(resting*100)+"%    ·    Zona sugerida   "+suggested+"%"+(resting>=.12f?"    ·    Possível drift":""));
    };
    private void schedule(long delay){removeCallbacks(sample);postDelayed(sample,delay);}
    private void applyZone(){
        if(!read||android.os.SystemClock.uptimeMillis()-lastMovement<1500){host.tip("Mova os analógicos e aguarde 1,5 s em repouso.");return;}
        int value=PlayRules.recommend(resting);
        if(value<0||android.view.InputDevice.getDevice(owner)==null){host.tip("Reconecte o controle e solte os analógicos.");return;}
        if(prefs.put(game,ZONE,value)){host.tip("Zona morta ajustada para "+value+"%");show(section);}
    }
    void beginTest(){
        host.input.release();cancelBinding();testing=true;map=null;content.removeAllViews();status();
        if(section==0){
            usb=host.label(content,UsbStatus.inspect(host),12,0xffc8d9ed);
            feedback=host.label(content,"Aguardando entrada…   ·   Aperte um botão",16,0xffa4e8ff);
            feedback.setMaxLines(2);feedback.setEllipsize(android.text.TextUtils.TruncateAt.END);
            axes=host.label(content,"",13,0xfff2f5ff);
            calibration=host.label(content,"",12,0xffc8e1ff);resetReading();
            LinearLayout buttons=new LinearLayout(host);content.addView(buttons);
            tool(buttons,"Atualizar USB",R.drawable.ic_refresh,()->{devices();host.tip("Leitura do Android atualizada.");});
            tool(buttons,"Encerrar teste",R.drawable.ic_close,()->show(section));
            line("Aplicar zona sugerida",this::applyZone);
            line("Mapear botões",this::beginMap);
            text("Segure B ou Círculo por 1 s para sair. Se aparecer uma tecla, use Mapear botões. Se nada chegar, confira o pareamento ou conecte sem o hub. O jogo lê os comandos diretamente pelo Android.");
            line("Abrir Bluetooth do Android",this::bluetooth);
        }else{
            text("Teste de "+SECTIONS[section]+". Use Voltar para encerrar.");
            feedback=host.label(content,"Aguardando entrada…",19,0xffa4e8ff);
            line("Encerrar teste",()->show(section)).requestFocus();
        }
        body.scrollTo(0,0);
    }
    private void addOption(Option o){
        LinearLayout line=new LinearLayout(host);
        line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(px(8),0,px(9),0);
        int current=prefs.get(game,o);
        View separator=new View(host);separator.setBackgroundColor(0x20ffffff);
        content.addView(separator,new LinearLayout.LayoutParams(-1,Math.max(1,px(1))));
        line.setMinimumHeight(px(43));
        TextView title=host.label(line,o.label,14,0xfff3f3f6);
        title.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        title.setPadding(0,px(6),0,px(6));
        title.setMaxLines(2);
        line.setSoundEffectsEnabled(false);
        host.focusStyle(line,0,0,4);
        content.addView(line,new LinearLayout.LayoutParams(-1,-2));
        if(o.range()){
            SeekBar range=new SeekBar(host);range.setContentDescription(o.label);
            range.setThumbTintList(android.content.res.ColorStateList.valueOf(0xfff3f5f9));
            range.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffe7e8eb));
            range.setMax((o.max()-o.min())/5);range.setProgress((current-o.min())/5);range.setKeyProgressIncrement(1);
            line.addView(range,new LinearLayout.LayoutParams(px(narrow?95:142),px(39)));
            TextView value=host.label(line,o.display(current),14,0xffe4e7f2);
            value.setGravity(Gravity.END);value.setMinWidth(px(55));
            range.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onProgressChanged(SeekBar bar,int position,boolean byUser){
                    if(!byUser)return;
                    int result=position*5+o.min();prefs.put(game,o,result);value.setText(o.display(result));if(o==MUSIC)host.score.sync();
                }
                public void onStartTrackingTouch(SeekBar bar){}
                public void onStopTrackingTouch(SeekBar bar){host.tone(host.click);}
            });
        }else{
            line.setFocusable(true);
            boolean flag=o.names.length==2;
            Switch toggle=new Switch(host);
            TextView value=host.label(line,o.display(current),14,0xffc9cbd5);
            if(flag){
                value.setVisibility(GONE);
                toggle.setChecked(current==1);toggle.setClickable(false);toggle.setFocusable(false);
                toggle.setSoundEffectsEnabled(false);toggle.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
                toggle.setThumbTintList(new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{0xfff4f7ff,0xffa5a8b2}));
                toggle.setTrackTintList(new android.content.res.ColorStateList(new int[][]{
                    {android.R.attr.state_checked},{}},new int[]{0xff527eca,0x99676a75}));
                line.addView(toggle);
            }else if(o.isKey()){
                value.setBackground(host.capsule(0x103c556e,0x719cb9d3,7));value.setMinWidth(px(34));
                value.setGravity(Gravity.CENTER);
            }else{
                value.setCompoundDrawablesWithIntrinsicBounds(0,0,R.drawable.ic_chevron,0);
                value.setCompoundDrawablePadding(px(3));
            }
            line.setContentDescription(describe(o));
            line.setOnClickListener(v->{
                host.tone(host.click);cancelBinding();
                if(o.isKey()){
                    binding=o;active=value;value.setText("Letra ou número");
                }else{
                    int next=(prefs.get(game,o)+1)%o.names.length;
                    prefs.put(game,o,next);value.setText(o.display(next));if(o==MUTE||o==RATE||o==RENDER)host.score.sync();
                    if(flag)toggle.setChecked(next==1);
                    if(o==REDUCE&&next==1){content.animate().cancel();content.setAlpha(1f);content.setTranslationX(0);}
                    line.setContentDescription(describe(o));
                }
            });
        }
        View divider=new View(host);divider.setBackgroundColor(0x22e8f4ff);
        content.addView(divider,new LinearLayout.LayoutParams(-1,1));
    }
    private void cancelBinding(){
        if(binding!=null&&active!=null){
            active.setText(binding.display(prefs.get(game,binding)));
            ((View)active.getParent()).setContentDescription(describe(binding));
        }
        binding=null;active=null;
    }
    private String describe(Option option){return option.label+"     ·     "+option.display(prefs.get(game,option));}
    void previous(){
        if(testing)show(section);
        else if(binding!=null)cancelBinding();
        else host.closeSettings();
    }
    boolean handle(KeyEvent key){
        int code=key.getKeyCode();
        if(code==KeyEvent.KEYCODE_BACK||code==KeyEvent.KEYCODE_ESCAPE){
            if(key.getAction()==KeyEvent.ACTION_UP)previous();
            return true;
        }
        if(binding!=null){
            if(key.getAction()==KeyEvent.ACTION_DOWN && key.getRepeatCount()==0){
                if(key.isAltPressed()||key.isCtrlPressed()||key.isMetaPressed()||KeyEvent.isGamepadButton(code)){cancelBinding();return true;}
                int val=Character.toUpperCase(key.getUnicodeChar());
                if(prefs.put(game,binding,val)){host.tone(host.click);cancelBinding();}
                else host.tip("Use uma letra ou número livre. W, A, S e D são reservadas.");
            }
            return true;
        }
        if(testing&&section==0){
            if(!PadMapping.allowed(code)&&!key.isFromSource(InputDevice.SOURCE_GAMEPAD)
                &&!key.isFromSource(InputDevice.SOURCE_DPAD))return false;
            if(code==KeyEvent.KEYCODE_VOLUME_UP||code==KeyEvent.KEYCODE_VOLUME_DOWN||code==KeyEvent.KEYCODE_VOLUME_MUTE)return false;
            if(key.getAction()==KeyEvent.ACTION_UP&&AccessoryInput.normalize(code)==KeyEvent.KEYCODE_BUTTON_B)removeCallbacks(exitOnHold);
            if(key.getAction()==KeyEvent.ACTION_DOWN&&key.getRepeatCount()==0){
                if(map!=null){
                    if(map.accept(code,PadMapping.id(key),key.getDeviceId()))nextButton();
                    else host.tip("Use outro botão livre do mesmo controle.");
                }else{
                    if(lastDevice!=key.getDeviceId())resetReading();
                    lastDevice=key.getDeviceId();
                    String raw=KeyEvent.keyCodeToString(code).replace("KEYCODE_","");
                    int normal=AccessoryInput.normalize(code);
                    String which=KeyEvent.isGamepadButton(code)?"Botão":code>=KeyEvent.KEYCODE_DPAD_UP&&code<=KeyEvent.KEYCODE_DPAD_CENTER?"Direcional":"Tecla";
                    lastKey=which+" recebido   ·   "+raw+(normal==code?"":"   →   "+KeyEvent.keyCodeToString(normal).replace("KEYCODE_",""));
                    if(which.equals("Tecla"))lastKey="Tecla recebida   ·   "+raw+"   ·   Use Mapear botões";
                    if(normal==KeyEvent.KEYCODE_BUTTON_B){
                        lastKey+="   ·   Segure 1 s para sair";removeCallbacks(exitOnHold);postDelayed(exitOnHold,1000);
                    }
                    feedback.setText(lastKey);
                }
            }
            return true;
        }
        if(testing&&section==1){
            if(key.getAction()==KeyEvent.ACTION_DOWN)feedback.setText(KeyEvent.keyCodeToString(code).replace("KEYCODE_",""));
            return true;
        }
        return false;
    }
    private static int percent(float f){return Math.round(f*100);}
    boolean motion(MotionEvent e){
        if(!testing)return false;
        if(section==0&&AccessoryInput.padMotion(e)){
            if(map!=null)return true;
            if(e.getActionMasked()==MotionEvent.ACTION_CANCEL){resetReading();feedback.setText("Comando cancelado.");return true;}
            if(e.getActionMasked()!=MotionEvent.ACTION_MOVE)return false;
            if(lastDevice!=e.getDeviceId())resetReading();
            lastDevice=owner=e.getDeviceId();
            float lx=AccessoryInput.axis(e,false,false),ly=AccessoryInput.axis(e,false,true);
            float rx=AccessoryInput.axis(e,true,false),ry=AccessoryInput.axis(e,true,true);
            int left=percent(AccessoryInput.pressure(e,0)),right=percent(AccessoryInput.pressure(e,1));
            int hx=Math.round(e.getAxisValue(MotionEvent.AXIS_HAT_X)),hy=Math.round(e.getAxisValue(MotionEvent.AXIS_HAT_Y));
            float peak=Math.max(Math.max(Math.abs(lx),Math.abs(ly)),Math.max(Math.abs(rx),Math.abs(ry)));
            long now=android.os.SystemClock.uptimeMillis();
            if((read||peak>0)&&(Math.abs(resting-peak)>.03f||!read)){
                read=true;lastMovement=now;resting=peak;
                calibration.setText("Solte os analógicos para medir o desvio…");
                schedule(1500);
            }
            if(now-lastPaint>=32||peak==0||hx!=0||hy!=0){
                lastPaint=now;
                if(lastKey.isEmpty())feedback.setText("Movimento recebido   ·   Android");
                axes.setText("Esquerdo  "+percent(lx)+" / "+percent(ly)+"%      Direito  "+percent(rx)+" / "+percent(ry)+
                    "%\nL2  "+left+"%      R2  "+right+"%      Direcional  "+hx+" / "+hy);
            }
            return true;
        }
        if(section==2&&e.isFromSource(InputDevice.SOURCE_MOUSE)){
            float wheel=e.getAxisValue(MotionEvent.AXIS_VSCROLL),side=e.getAxisValue(MotionEvent.AXIS_HSCROLL);
            int b=e.getButtonState()|e.getActionButton();
            String name=(b&MotionEvent.BUTTON_PRIMARY)!=0?"Esquerdo":(b&MotionEvent.BUTTON_SECONDARY)!=0?"Direito":
                (b&MotionEvent.BUTTON_TERTIARY)!=0?"Meio":(b&MotionEvent.BUTTON_BACK)!=0?"Lateral anterior":
                (b&MotionEvent.BUTTON_FORWARD)!=0?"Lateral seguinte":"Ponteiro";
            if(e.getActionMasked()!=MotionEvent.ACTION_UP&&e.getActionMasked()!=MotionEvent.ACTION_BUTTON_RELEASE)
                feedback.setText(wheel!=0?(wheel>0?"Roda para cima":"Roda para baixo"):side!=0?(side>0?"Roda para a direita":"Roda para a esquerda"):
                    name+"     X  "+Math.round(e.getX())+"    Y  "+Math.round(e.getY()));
            return e.getActionMasked()==MotionEvent.ACTION_SCROLL||e.getActionMasked()==MotionEvent.ACTION_BUTTON_PRESS&&b!=MotionEvent.BUTTON_PRIMARY;
        }
        return false;
    }
}
