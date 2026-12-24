package app.launcherstation.mobile;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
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
    View active;

    AccessoryPanel(MainActivity host,String game,String title,int initial){
        super(host);
        this.host=host;
        this.game=game;this.title=title;
        prefs=host.controls;
        narrow=getResources().getConfiguration().screenWidthDp<560;
        setBackgroundColor(0xff06111e);
        ImageView sky=new ImageView(host);
        sky.setScaleType(ImageView.ScaleType.CENTER_CROP);
        sky.setImageResource(R.drawable.wave);
        sky.setAlpha(.26f);
        addView(sky,new LayoutParams(-1,-1));
        LinearLayout main=column();
        main.setPadding(px(narrow?12:24),px(8),px(narrow?12:24),px(8));
        addView(main,new LayoutParams(-1,-1));
        LinearLayout top=new LinearLayout(host);
        top.setGravity(Gravity.CENTER_VERTICAL);
        main.addView(top);
        host.action(top,"Voltar",false,host::closeSettings);
        TextView name=host.label(top,game.isEmpty()?"Configurações":title,narrow?20:26,Color.WHITE);
        name.setMaxLines(2);
        LinearLayout row=new LinearLayout(host);
        row.setOrientation(narrow?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        main.addView(row,new LinearLayout.LayoutParams(-1,0,1));
        if(narrow){
            HorizontalScrollView scroller=new HorizontalScrollView(host);scroller.setHorizontalScrollBarEnabled(false);
            tabs=new LinearLayout(host);scroller.addView(tabs);row.addView(scroller,new LinearLayout.LayoutParams(-1,-2));
        }else{
            ScrollView scroller=new ScrollView(host);
            tabs=column();scroller.addView(tabs);row.addView(scroller,new LinearLayout.LayoutParams(px(170),-1));
        }
        body=new ScrollView(host);
        content=column();body.addView(content);
        row.addView(body,new LinearLayout.LayoutParams(narrow?-1:0,narrow?0:-1,1));
        for(int i=0;i<(game.isEmpty()?5:3);i++){
            int index=i;
            entries[i]=host.action(tabs,SECTIONS[i],false,()->show(index));
            if(!narrow)entries[i].getLayoutParams().width=LayoutParams.MATCH_PARENT;
            entries[i].setOnFocusChangeListener((v,focused)->{
                if(focused&&section!=index){host.tone(host.move);show(index);}
            });
        }
        show(initial>=0&&initial<(game.isEmpty()?5:3)?initial:0);
        post(()->entries[section].requestFocus());
    }
    private int px(int v){return host.dp(v);}
    private LinearLayout column(){
        LinearLayout layout=new LinearLayout(host);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }
    private TextView text(String value){return host.label(content,value,15,0xffceddea);}
    private Button line(String value,Runnable click){
        Button b=host.action(content,value,false,click);
        b.getLayoutParams().width=LayoutParams.MATCH_PARENT;
        b.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        b.setPadding(px(14),px(10),px(14),px(10));
        host.focusStyle(b,0x222f5275,0,9);
        return b;
    }
    void show(int group){
        if(group<0||group>=entries.length||entries[group]==null)return;
        section=group;binding=null;testing=false;feedback=null;
        content.removeAllViews();body.scrollTo(0,0);
        for(int i=0;i<entries.length;i++)if(entries[i]!=null)
            host.focusStyle(entries[i],group==i?0x68597ca2:0x102e4352,0,10);
        LinearLayout heading=new LinearLayout(host);
        heading.setGravity(Gravity.CENTER_VERTICAL);content.addView(heading);
        TextView head=host.label(heading,SECTIONS[group],22,Color.WHITE);
        head.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        if(group<3){
            ImageView image=new ImageView(host);
            image.setImageResource(new int[]{R.drawable.pad,R.drawable.keyboard,R.drawable.mouse}[group]);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setBackground(new ColorDrawable(0xff030a14));
            heading.addView(image,new LinearLayout.LayoutParams(px(narrow?112:154),px(75)));
        }
        if(!game.isEmpty()&&!prefs.custom(game)){
            text("Este jogo usa os ajustes gerais do launcher.");
            line("Criar ajustes para este jogo",()->{prefs.setCustom(game,true);show(group);});
            return;
        }
        if(group==1)text("Selecione um atalho e pressione uma letra. W, A, S e D são reservadas.");
        if(group==0)text("Use o direcional ou o analógico para navegar.");
        if(group==2)text("A roda e o ponteiro controlam o seletor de jogos.");
        for(Option o:Option.values())if(o.group==group){
            if(o.range()){
                TextView value=text(o.label+"     "+o.display(prefs.get(game,o)));
                SeekBar range=new SeekBar(host);
                range.setContentDescription(o.label);
                range.setMax((o.max()-o.min())/5);range.setProgress((prefs.get(game,o)-o.min())/5);
                range.setKeyProgressIncrement(1);
                range.setMinimumHeight(px(44));
                range.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                    public void onProgressChanged(SeekBar bar,int position,boolean byUser){
                        if(!byUser)return;
                        int result=position*5+o.min();
                        prefs.put(game,o,result);
                        value.setText(o.label+"     "+o.display(result));
                    }
                    public void onStartTrackingTouch(SeekBar bar){}
                    public void onStopTrackingTouch(SeekBar bar){host.tone(host.click);}
                });
                content.addView(range,new LinearLayout.LayoutParams(-1,-2));
            }else{
                Button item=line(describe(o),()->{});
                item.setOnClickListener(v->{
                    host.tone(host.click);cancelBinding();
                    if(o.isKey()){
                        binding=o;active=item;
                        item.setText(o.label+"     •     Pressione uma tecla");
                    }else{
                        prefs.put(game,o,(prefs.get(game,o)+1)%o.names.length);
                        item.setText(describe(o));
                    }
                });
            }
        }
        if(group<3)line("Testar "+SECTIONS[group].toLowerCase(java.util.Locale.ROOT),()->beginTest());
        if(group==3)line("Ouvir efeitos",()->{
            if(host.option(MUTE)>0||host.option(LEVEL)==0){host.tip("Ative o som e aumente o volume.");return;}
            int[] clips={host.move,host.click,host.openSound,host.backSound,host.starSound};
            for(int i=0;i<clips.length;i++){
                int clip=clips[i];
                postDelayed(()->{if(isAttachedToWindow()&&section==3) host.tone(clip);},450L*(i+1));
            }
        });
        if(group==4)line("Atualizar jogos",()->{host.closeSettings();host.scan();});
        line("Restaurar padrão",()->{prefs.reset(game,group);show(group);});
        if(!game.isEmpty())line("Usar ajustes gerais",()->{prefs.setCustom(game,false);show(group);});
        text("Ajustes locais do launcher. Configure os comandos da partida no próprio jogo.");
    }
    void beginTest(){
        cancelBinding();testing=true;content.removeAllViews();
        text("Teste de "+SECTIONS[section]+". Use Voltar para encerrar.");
        feedback=host.label(content,"Aguardando entrada…",19,0xffa4e8ff);
        line("Encerrar teste",()->show(section)).requestFocus();
        body.scrollTo(0,0);
    }
    private void cancelBinding(){
        if(binding!=null&&active instanceof Button)((Button)active).setText(describe(binding));
        binding=null;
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
