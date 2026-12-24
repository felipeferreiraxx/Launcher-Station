package app.launcherstation.mobile;

import android.graphics.Color;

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
    int section;
    Option binding;
    boolean testing;
    TextView feedback;
    TextView active;
    final int[] icons={R.drawable.ic_pad,R.drawable.ic_keyboard,R.drawable.ic_mouse,R.drawable.ic_volume,R.drawable.ic_display};

    AccessoryPanel(MainActivity host,String game,String title,int initial){
        super(host);
        this.host=host;
        this.game=game;this.title=title;
        prefs=host.controls;
        narrow=getResources().getConfiguration().screenWidthDp<540;
        setBackgroundColor(0xff06111e);
        ImageView sky=new ImageView(host);
        sky.setScaleType(ImageView.ScaleType.CENTER_CROP);
        sky.setImageResource(R.drawable.wave);
        sky.setAlpha(.26f);
        addView(sky,new LayoutParams(-1,-1));
        LinearLayout main=column();
        int side=px(narrow?12:30);
        main.setPadding(side,px(4),side,px(5));
        addView(main,new LayoutParams(-1,-1));
        LinearLayout top=new LinearLayout(host);
        top.setGravity(Gravity.CENTER_VERTICAL);main.addView(top,new LinearLayout.LayoutParams(-1,px(58)));
        ImageButton close=new ImageButton(host);
        close.setImageResource(R.drawable.ic_arrow);close.setContentDescription("Voltar");
        close.setSoundEffectsEnabled(false);
        close.setOnClickListener(v->{host.tone(host.click);previous();});
        host.focusStyle(close,0x1dffffff,0,24);
        top.addView(close,new LinearLayout.LayoutParams(px(37),px(37)));
        TextView name=host.label(top,"Configurações",narrow?19:24,Color.WHITE);
        name.setPadding(px(13),0,0,0);
        name.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        TextView note=host.label(top,game.isEmpty()?"Padrão do launcher":title,13,0xffd7e4f5);
        note.setMaxWidth(px(narrow?110:225));note.setSingleLine();
        ImageView avatar=new ImageView(host);
        avatar.setBackground(host.capsule(0xff0c192f,0,20));avatar.setClipToOutline(true);
        avatar.setImageResource(R.drawable.card8);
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
        body.setVerticalScrollBarEnabled(true);body.setScrollbarFadingEnabled(true);
        content=column();content.setPadding(px(narrow?3:20),0,px(7),px(4));body.addView(content);
        row.addView(body,new LinearLayout.LayoutParams(narrow?-1:0,narrow?0:-1,1));
        for(int i=0;i<(game.isEmpty()?5:3);i++){
            int index=i;
            entries[i]=host.action(tabs,SECTIONS[i],false,()->show(index));
            if(!narrow)entries[i].getLayoutParams().width=LayoutParams.MATCH_PARENT;
            entries[i].setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
            entries[i].setTextSize(narrow?13:15);
            entries[i].setMinHeight(px(44));entries[i].setMinimumHeight(px(44));
            entries[i].setPadding(px(14),0,px(8),0);
            entries[i].setCompoundDrawablesWithIntrinsicBounds(icons[i],0,0,0);
            entries[i].setCompoundDrawablePadding(px(12));
            entries[i].setOnFocusChangeListener((v,focused)->{
                if(focused&&section!=index){host.tone(host.move);show(index);}
            });
        }
        TextView saved=host.label(main,"Salvo neste dispositivo",12,0xffd5e6fc);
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
    private TextView text(String value){return host.label(content,value,13,0xffceddea);}
    private Button line(String value,Runnable click){
        Button b=host.action(content,value,false,click);
        b.getLayoutParams().width=LayoutParams.MATCH_PARENT;
        b.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        b.setPadding(px(14),px(10),px(14),px(10));
        b.setTextSize(14);b.setMinimumHeight(px(41));b.setMinHeight(px(41));
        host.focusStyle(b,0x18d3e7ff,0,22);
        return b;
    }
    void show(int group){
        if(group<0||group>=entries.length||entries[group]==null)return;
        section=group;binding=null;testing=false;feedback=null;
        content.removeAllViews();body.scrollTo(0,0);
        for(int i=0;i<entries.length;i++)if(entries[i]!=null)
            host.focusStyle(entries[i],group==i?0x52476180:0x00000000,group==i?0xccdbf2ff:0,9);
        LinearLayout heading=new LinearLayout(host);
        heading.setGravity(Gravity.CENTER_VERTICAL);content.addView(heading);
        TextView head=host.label(heading,SECTIONS[group],22,Color.WHITE);
        head.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        if(group<3){
            ImageView image=new ImageView(host);
            image.setImageResource(new int[]{R.drawable.pad,R.drawable.keyboard,R.drawable.mouse}[group]);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            // Match the light-on-dark product illustrations in the simulator.
            android.graphics.drawable.BitmapDrawable art=(android.graphics.drawable.BitmapDrawable)image.getDrawable().mutate();
            art.getPaint().setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SCREEN));
            heading.addView(image,new LinearLayout.LayoutParams(px(narrow?112:157),px(64)));
        }
        if(!game.isEmpty()&&!prefs.custom(game)){
            text("Este jogo usa os ajustes gerais do launcher.");
            line("Criar ajustes para este jogo",()->{prefs.setCustom(game,true);show(group);});
            return;
        }
        if(group==1)text("Selecione um atalho e pressione uma letra. W, A, S e D são reservadas.");
        if(group==0)text("Use o direcional ou o analógico para navegar.");
        if(group==2)text("A roda e o ponteiro controlam o seletor de jogos.");
        for(Option o:Option.values())if(o.group==group)addOption(o);
        if(group<3&&getResources().getConfiguration().screenWidthDp>=680){
            LinearLayout buttons=new LinearLayout(host);content.addView(buttons);
            tool(buttons,"Testar "+SECTIONS[group].toLowerCase(java.util.Locale.ROOT),R.drawable.ic_tune,()->beginTest());
            tool(buttons,"Restaurar padrão",R.drawable.ic_reset,()->{prefs.reset(game,group);show(group);});
        }else if(group<3)line("Testar "+SECTIONS[group].toLowerCase(java.util.Locale.ROOT),()->beginTest());
        if(group==3)line("Ouvir efeitos",()->{
            if(host.option(MUTE)>0||host.option(LEVEL)==0){host.tip("Ative o som e aumente o volume.");return;}
            int[] clips={host.move,host.click,host.openSound,host.backSound,host.starSound};
            for(int i=0;i<clips.length;i++){
                int clip=clips[i];
                postDelayed(()->{if(isAttachedToWindow()&&section==3) host.tone(clip);},450L*(i+1));
            }
        });
        if(group==4)line("Atualizar jogos",()->{host.closeSettings();host.scan();});
        if(group>=3||getResources().getConfiguration().screenWidthDp<680)line("Restaurar padrão",()->{prefs.reset(game,group);show(group);});
        if(!game.isEmpty())line("Usar ajustes gerais",()->{prefs.setCustom(game,false);show(group);});
        text("Ajustes locais do launcher. Configure os comandos da partida no próprio jogo.");
    }
    private void tool(LinearLayout buttons,String label,int icon,Runnable action){
        Button button=host.action(buttons,label,false,action);
        button.setTextSize(13);button.setMinHeight(px(37));button.setMinimumHeight(px(37));
        button.setPadding(px(12),px(4),px(14),px(4));
        android.graphics.drawable.Drawable symbol=host.getDrawable(icon);
        symbol.setBounds(0,0,px(17),px(17));
        button.setCompoundDrawables(symbol,null,null,null);button.setCompoundDrawablePadding(px(7));
        host.focusStyle(button,0x18d3e7ff,0,22);
    }
    void beginTest(){
        cancelBinding();testing=true;content.removeAllViews();
        text("Teste de "+SECTIONS[section]+". Use Voltar para encerrar.");
        feedback=host.label(content,"Aguardando entrada…",19,0xffa4e8ff);
        line("Encerrar teste",()->show(section)).requestFocus();
        body.scrollTo(0,0);
    }
    private void addOption(Option o){
        LinearLayout line=new LinearLayout(host);
        line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(px(8),0,px(9),0);
        int current=prefs.get(game,o);
        line.setMinimumHeight(px(39));
        TextView title=host.label(line,o.label,14,0xffedf4ff);
        title.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        title.setPadding(0,px(6),0,px(6));
        title.setMaxLines(2);
        line.setSoundEffectsEnabled(false);
        host.focusStyle(line,0,0,7);
        content.addView(line,new LinearLayout.LayoutParams(-1,-2));
        if(o.range()){
            SeekBar range=new SeekBar(host);range.setContentDescription(o.label);
            range.setMax((o.max()-o.min())/5);range.setProgress((current-o.min())/5);range.setKeyProgressIncrement(1);
            line.addView(range,new LinearLayout.LayoutParams(px(narrow?95:142),px(39)));
            TextView value=host.label(line,o.display(current),14,0xffd6ebff);
            value.setGravity(Gravity.END);value.setMinWidth(px(55));
            range.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onProgressChanged(SeekBar bar,int position,boolean byUser){
                    if(!byUser)return;
                    int result=position*5+o.min();prefs.put(game,o,result);value.setText(o.display(result));
                }
                public void onStartTrackingTouch(SeekBar bar){}
                public void onStopTrackingTouch(SeekBar bar){host.tone(host.click);}
            });
        }else{
            line.setFocusable(true);
            boolean flag=o.names.length==2;
            Switch toggle=new Switch(host);
            TextView value=host.label(line,o.display(current),14,0xffd3e3f5);
            if(flag){
                value.setVisibility(GONE);
                toggle.setChecked(current==1);toggle.setClickable(false);toggle.setFocusable(false);
                toggle.setSoundEffectsEnabled(false);toggle.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
                toggle.setThumbTintList(android.content.res.ColorStateList.valueOf(0xfff4faff));
                toggle.setTrackTintList(new android.content.res.ColorStateList(new int[][]{
                    {android.R.attr.state_checked},{}},new int[]{0xff4abbef,0x808196ac}));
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
                    binding=o;active=value;value.setText("Pressione uma letra");
                }else{
                    int next=(prefs.get(game,o)+1)%o.names.length;
                    prefs.put(game,o,next);value.setText(o.display(next));
                    if(flag)toggle.setChecked(next==1);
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
                if(KeyEvent.isGamepadButton(code)){cancelBinding();return true;}
                int val=Character.toUpperCase(key.getUnicodeChar());
                if(prefs.put(game,binding,val)){host.tone(host.click);cancelBinding();}
                else host.tip("Escolha outra letra livre. W, A, S e D são reservadas.");
            }
            return true;
        }
        if(testing && (section==1||section==0&&KeyEvent.isGamepadButton(code))){
            if(key.getAction()==KeyEvent.ACTION_DOWN){
                if(code==KeyEvent.KEYCODE_BUTTON_B)previous();
                else feedback.setText(KeyEvent.keyCodeToString(code).replace("KEYCODE_",""));
            }
            return true;
        }
        return false;
    }
    boolean motion(MotionEvent e){
        if(!testing)return false;
        if(section==0&&e.isFromSource(InputDevice.SOURCE_CLASS_JOYSTICK)){
            int x=host.option(STICK)==1?MotionEvent.AXIS_Z:MotionEvent.AXIS_X;
            int y=host.option(STICK)==1?MotionEvent.AXIS_RZ:MotionEvent.AXIS_Y;
            feedback.setText("X  "+Math.round(e.getAxisValue(x)*100)+"%     Y  "+Math.round(e.getAxisValue(y)*100)+"%");
            return true;
        }
        if(section==2&&e.isFromSource(InputDevice.SOURCE_MOUSE)){
            float wheel=e.getAxisValue(MotionEvent.AXIS_VSCROLL);
            feedback.setText(wheel!=0?(wheel>0?"Roda para cima":"Roda para baixo"):
                "X  "+Math.round(e.getX())+"    Y  "+Math.round(e.getY())+"    Botão  "+e.getButtonState());
            return e.getAction()==MotionEvent.ACTION_SCROLL;
        }
        return false;
    }
}
