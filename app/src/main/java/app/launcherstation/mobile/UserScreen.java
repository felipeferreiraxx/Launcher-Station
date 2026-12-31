package app.launcherstation.mobile;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Bundle;
import android.text.*;
import android.util.TypedValue;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import static app.launcherstation.mobile.InputRules.Option.*;

/** Console-style profile selection. All editable controls are native Android views. */
@SuppressLint("ViewConstructor")
final class UserScreen extends FrameLayout {
    private final MainActivity a;
    private final Players users;
    private final boolean canReturn;
    private final FrameLayout content;
    private final boolean motion;
    private static final int WHITE=0xfff6f6fa, GRAY=0xffd0d1d9;
    private int edit=-1,icon,focused,width,height;
    private float unit;
    private String draft="";
    private EditText name;
    private TextView error,submit,cancelButton;
    private ProfileKeys keys;
    private int cursor;
    private void openKeys(){
        if(keys!=null||name==null)return;
        hideKeyboard();a.input.release();content.setVisibility(INVISIBLE);
        keys=new ProfileKeys(a,this,name.getText().toString(),unit);
        addView(keys,new LayoutParams(-1,-1));
        if(motion){keys.setAlpha(.35f);keys.animate().alpha(1).setDuration(170).start();}
    }
    void closeKeys(String value){
        if(keys==null)return;
        a.input.release();removeView(keys);keys=null;content.setVisibility(VISIBLE);
        if(value!=null){
            name.setText(value);name.setSelection(name.length());
            submit.requestFocusFromTouch();a.tone(a.tabSound);
        }else{avatars[icon].requestFocusFromTouch();a.tone(a.backSound);}
    }
    private boolean editMove(int code,KeyEvent event){
        if(edit<0||name==null)return false;
        View focused=findFocus();
        if(code<KeyEvent.KEYCODE_DPAD_UP||code>KeyEvent.KEYCODE_DPAD_RIGHT)return false;
        if(focused==name&&(code==KeyEvent.KEYCODE_DPAD_LEFT||code==KeyEvent.KEYCODE_DPAD_RIGHT))return false;
        if(event.getAction()!=KeyEvent.ACTION_DOWN)return true;
        View target;
        if(focused==submit||focused==cancelButton){
            target=code==KeyEvent.KEYCODE_DPAD_UP?name:code==KeyEvent.KEYCODE_DPAD_RIGHT?submit:
                   code==KeyEvent.KEYCODE_DPAD_LEFT?cancelButton:focused;
        }else if(focused==name)target=code==KeyEvent.KEYCODE_DPAD_UP?avatars[icon]:submit;
        else{
            for(int i=0;i<avatars.length;i++)if(focused==avatars[i])cursor=i;
            if(code==KeyEvent.KEYCODE_DPAD_LEFT||code==KeyEvent.KEYCODE_DPAD_RIGHT)
                cursor=Math.floorMod(cursor+(code==KeyEvent.KEYCODE_DPAD_LEFT?-1:1),avatars.length);
            target=code==KeyEvent.KEYCODE_DPAD_DOWN?name:avatars[cursor];
        }
        if(target!=null&&target!=focused){target.requestFocusFromTouch();a.tone(a.move);}
        return true;
    }
    private final View[] avatars=new View[Players.ICONS];
    private final ImageView[] portraits=new ImageView[Players.MAX+1];
    private final View[] holders=new View[Players.MAX+1];
    private final ImageView[] controls=new ImageView[Players.MAX+1];

    UserScreen(MainActivity host,boolean canReturn,boolean editNow,Bundle restore){
        super(host);a=host;users=a.players;this.canReturn=canReturn;
        motion=a.option(REDUCE)==0&&ValueAnimator.areAnimatorsEnabled();
        focused=users.active;setBackgroundColor(0xff080910);setClickable(true);
        // This screen consumes background touches, but only a real action may receive DPAD focus.
        setFocusable(false);setDescendantFocusability(FOCUS_AFTER_DESCENDANTS);
        ImageView background=new ImageView(a);background.setImageResource(R.drawable.orbit);background.setAlpha(.34f);
        background.setScaleType(ImageView.ScaleType.CENTER_CROP);addView(background,new LayoutParams(-1,-1));
        if(motion&&a.option(DUST)>0)addView(new Lights(a),new LayoutParams(-1,-1));
        content=new FrameLayout(a);addView(content,new LayoutParams(-1,-1));
        if(editNow){edit=users.active;icon=users.icon(edit);draft=users.name(edit);}
        if(restore!=null){
            edit=restore.getInt("editing",-1);
            if(edit<0||edit>users.count()||edit>=Players.MAX)edit=-1;
            draft=restore.getString("draft","");icon=restore.getInt("portrait",0);
        }
    }
    void save(Bundle out){
        out.putBoolean("picker",true);out.putBoolean("canReturn",canReturn);
        out.putInt("editing",edit);out.putString("draft",name!=null?name.getText().toString():draft);out.putInt("portrait",icon);
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        if(w<=0||h<=0)return;
        width=w;height=h;unit=Math.max(.08f,Math.min(h/450f,w/756f));
        if(keys!=null)return;
        if(name!=null)draft=name.getText().toString();
        post(()->{if(isAttachedToWindow()&&a.userScreen==this)drawPage();});
    }
    private int u(float value){return Math.round(value*unit);}
    private <T extends View> T place(T v,int cx,int cy,int w,int h){
        LayoutParams p=new LayoutParams(w,h);
        p.leftMargin=cx-w/2;p.topMargin=cy-h/2;
        content.addView(v,p);return v;
    }
    private GradientDrawable oval(int color,int line){
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(color);shape.setCornerRadius(u(100));
        if(line!=0)shape.setStroke(Math.max(1,u(1.65f)),line);
        return shape;
    }
    private TextView text(String value,float size,int color,int cx,int cy,int w,int h){
        TextView t=new TextView(a);t.setTypeface(a.regular);t.setTextColor(color);t.setText(value);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX,size*unit);t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);t.setEllipsize(TextUtils.TruncateAt.END);
        t.setIncludeFontPadding(false);t.setShadowLayer(u(4),0,1,0x80000000);
        return place(t,cx,cy,w,h);
    }
    private void action(View v,String label,int fill,Runnable onClick){
        v.setFocusable(true);v.setContentDescription(label);v.setSoundEffectsEnabled(false);
        int on=fill==WHITE?0xffc6e9ff:0x43ffffff;
        StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed},oval(on,WHITE));
        states.addState(new int[]{android.R.attr.state_focused},oval(on,WHITE));
        states.addState(new int[]{android.R.attr.state_hovered},oval(on,0));
        states.addState(new int[]{},oval(fill,0));v.setBackground(states);
        v.setOnClickListener(view->{a.tone(a.click);onClick.run();});
    }
    void reveal(){
        if(!motion||keys!=null)return;
        content.animate().cancel();content.setScaleX(1.05f);content.setScaleY(1.05f);content.setAlpha(.06f);
        content.animate().scaleX(1).scaleY(1).translationY(0).alpha(1).setDuration(430)
            .setInterpolator(new android.view.animation.DecelerateInterpolator(2)).start();
    }
    private void drawPage(){
        content.removeAllViews();name=null;error=null;
        if(edit<0)chooser();else editor();
        if(motion){
            content.animate().cancel();content.setTranslationY(u(9));content.setAlpha(.1f);
            content.animate().alpha(1f).scaleX(1).scaleY(1).translationY(0).setDuration(250).start();
        }
    }
    private void chooser(){
        int mid=width/2,center=height/2;
        text("S T A T I O N",10.5f,0xffbbdcff,mid,center-u(187),u(172),u(20)).setLetterSpacing(.18f);
        text("Quem está jogando?",31,WHITE,mid,center-u(151),width-u(44),u(42));
        text("Selecione um perfil para continuar",14,GRAY,mid,center-u(116),width-u(44),u(31));
        int first=users.count()<Players.MAX?-1:0;
        int count=users.count()-first;
        int stride=Math.min(u(154),(width-u(42))/count);
        int start=mid-(count-1)*stride/2;
        for(int id=first;id<users.count();id++){
            int ix=id+1,which=id,x=start+(id-first)*stride;
            String title=id<0?"Adicionar usuário":users.name(id)+(a.access.locked(id)?"  ·  PIN":"");
            FrameLayout group=new FrameLayout(a);group.setClipChildren(false);
            int side=u(106);
            place(group,x,center,side,side);
            holders[ix]=group;
            group.setContentDescription(title);group.setFocusable(true);group.setFocusedByDefault(id==users.active);group.setSoundEffectsEnabled(false);
            group.setOnClickListener(v->{
                if(a.userScreen!=this||a.switching)return;
                a.tone(a.click);
                if(which<0){
                    edit=users.count();draft="";icon=nextIcon();drawPage();
                }else a.enter(which);
            });
            group.setOnFocusChangeListener((v,has)->{if(has&&edit<0)highlight(which,true);});
            group.setOnHoverListener((v,event)->{
                if(event.getAction()==MotionEvent.ACTION_HOVER_ENTER&&edit<0)highlight(which,true);
                return false;
            });
            ImageView face=new ImageView(a);
            face.setBackground(oval(0x24ffffff,0));face.setClipToOutline(true);
            if(id<0){face.setImageResource(R.drawable.ic_add);face.setPadding(u(31),u(31),u(31),u(31));}
            else{face.setScaleType(ImageView.ScaleType.CENTER_CROP);Portrait.show(face,users.icon(id));}
            portraits[ix]=face;
            group.addView(face,new LayoutParams(u(95),u(95),Gravity.CENTER));
            ImageView pad=new ImageView(a);pad.setImageResource(R.drawable.ic_pad);
            controls[ix]=place(pad,x,center-u(77),u(22),u(22));
            TextView label=text(title,id<0?13.6f:15.1f,WHITE,x,center+u(80),stride-u(4),u(31));
            label.setOnClickListener(v->group.performClick());label.setFocusable(false);label.setSoundEffectsEnabled(false);
            label.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        TextView options=text("Editar perfil",13,WHITE,mid-u(77),center+u(124),u(140),u(38));
        action(options,"Editar perfil",0x10ffffff,()->{
            int selection=focused<0?users.active:focused;
            a.access.require(selection,()->{edit=selection;draft=users.name(edit);icon=users.icon(edit);drawPage();});
        });
        TextView guest=text("Convidado",13,WHITE,mid+u(77),center+u(124),u(140),u(38));
        action(guest,"Entrar como convidado",0x20ffffff,a.access::guest);
        ImageView exit=new ImageView(a);exit.setImageResource(canReturn?R.drawable.ic_arrow:R.drawable.ic_power);
        exit.setPadding(u(10),u(10),u(10),u(10));place(exit,mid,height-u(33),u(42),u(42));
        action(exit,canReturn?"Voltar":"Sair do launcher",0,this::back);
        if(a.option(TIPS)==1){
            TextView guide=text("Selecionar",12,WHITE,width-u(88),height-u(32),u(116),u(38));
            Drawable select=a.getDrawable(R.drawable.ic_check);select.setBounds(0,0,u(16),u(16));
            guide.setCompoundDrawables(select,null,null,null);guide.setCompoundDrawablePadding(u(6));
            guide.setPadding(u(16),0,u(16),0);
            action(guide,"Selecionar",0,()->holders[focused+1].performClick());
        }
        highlight(focused,false);
        holders[focused+1].requestFocusFromTouch();
    }
    // Normalized coordinates also survive the Activity recreation on a profile change.
    float[] portraitOrigin(int id){
        if(getHeight()==0||getWidth()==0)return null;
        View face=edit>=0&&avatars[icon]!=null ? ((FrameLayout)avatars[icon]).getChildAt(0) : portraits[id+1];
        if(face==null||!face.isAttachedToWindow()||face.getWidth()==0)return null;
        int[] offset=new int[2],point=new int[2];
        getLocationInWindow(offset);face.getLocationInWindow(point);
        float radius=face.getWidth()*.5f*face.getScaleX()*content.getScaleX();
        return new float[]{(point[0]-offset[0]+radius)/getWidth(),
                           (point[1]-offset[1]+radius)/getHeight(),radius/getHeight()};
    }
    boolean editing(){return edit>=0;}
    Bitmap selectedFace(int id){
        ImageView face=edit>=0&&avatars[icon]!=null?(ImageView)((FrameLayout)avatars[icon]).getChildAt(0):portraits[id+1];
        return face!=null&&face.getDrawable() instanceof BitmapDrawable?
                ((BitmapDrawable)face.getDrawable()).getBitmap():null;
    }
    void retire(int id){
        content.animate().cancel();
        // Freeze the independent seven-second picker animation before the hand-off.
        for(int i=0;i<getChildCount();i++)if(getChildAt(i) instanceof Lights)((Lights)getChildAt(i)).move.cancel();
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
        View picked=edit>=0?avatars[icon]:holders[id+1];
        if(picked!=null)picked.setVisibility(INVISIBLE);
    }
    private int nextIcon(){
        for(int candidate=1;candidate<Players.ICONS;candidate++){
            boolean used=false;for(int i=0;i<users.count();i++)if(users.icon(i)==candidate)used=true;
            if(!used)return candidate;
        }
        return 0;
    }
    private void highlight(int id,boolean animate){
        if(animate&&focused!=id)a.tone(a.move);
        focused=id;
        for(int i=0;i<holders.length;i++)if(holders[i]!=null){
            boolean selected=i==id+1;
            holders[i].setSelected(selected);holders[i].setBackground(selected?oval(0x283988ee,WHITE):null);
            controls[i].setVisibility(selected?VISIBLE:INVISIBLE);
            ImageView face=portraits[i];float scale=selected?1f:.84f;
            face.animate().cancel();
            if(animate&&motion)face.animate().scaleX(scale).scaleY(scale).setDuration(155).start();
            else{face.setScaleX(scale);face.setScaleY(scale);}
        }
    }
    private void editor(){
        boolean add=edit==users.count();
        int mid=width/2,cy=height/2;
        text(add?"Adicionar usuário":"Editar perfil",26,WHITE,mid,cy-u(173),width-u(44),u(39));
        text("Escolha o avatar. Use ↓ e confirme para abrir o teclado.",14,GRAY,mid,cy-u(137),width-u(50),u(30));
        String[] faces={"Piloto","Gato robô","Astronauta","Tigre","Dragão"};
        for(int i=0;i<Players.ICONS;i++){
            int choice=i;
            ImageView face=new ImageView(a);
            Portrait.show(face,i);face.setScaleType(ImageView.ScaleType.CENTER_CROP);
            face.setBackground(oval(0xff101216,0));face.setClipToOutline(true);
            FrameLayout holder=new FrameLayout(a);
            holder.addView(face,new LayoutParams(u(73),u(73),Gravity.CENTER));
            place(holder,mid+(i-2)*u(104),cy-u(64),u(85),u(85));
            action(holder,faces[i],0,()->{icon=choice;cursor=choice;markIcon();});
            holder.setOnFocusChangeListener((v,on)->{
                if(on)cursor=choice;
                v.setBackground(on?oval(0x55bde4ff,0xff86d9ff):null);
            });
            avatars[i]=holder;
        }
        markIcon();
        name=new EditText(a);name.setText(draft);name.setHint("Nome de usuário");name.setTextColor(WHITE);
        name.setContentDescription("Nome de usuário");name.setHintTextColor(0xbbe3e5ec);
        name.setGravity(Gravity.CENTER);name.setTypeface(a.regular);
        name.setSingleLine(true);name.setTextSize(TypedValue.COMPLEX_UNIT_PX,u(17));
        name.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_WORDS|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(48)});
        name.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        name.setOnEditorActionListener((v,which,k)->{if(which==EditorInfo.IME_ACTION_DONE){save();return true;}return false;});
        name.setSelection(name.getText().length());place(name,mid,cy+u(26),u(376),u(54));
        error=text("Até 16 caracteres",12.7f,GRAY,mid,cy+u(72),width-u(50),u(31));
        TextView message=error;
        name.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence text,int start,int count,int after){}
            public void onTextChanged(CharSequence text,int start,int before,int count){
                message.setText("Até 16 caracteres");message.setTextColor(GRAY);
            }
            public void afterTextChanged(Editable text){}
        });
        TextView cancel=text("Cancelar",14,WHITE,mid-u(88),cy+u(123),u(165),u(42));
        cancelButton=cancel;action(cancel,"Cancelar",0x20ffffff,this::back);
        String call=add?"Criar usuário":"Salvar";
        TextView create=text(call,14,0xff131720,mid+u(88),cy+u(123),u(165),u(42));submit=create;
        create.setShadowLayer(0,0,0,0);action(create,call,WHITE,this::save);
        text("Cada perfil tem seus próprios favoritos, capas e ajustes do launcher.",12.5f,GRAY,mid,cy+u(184),width-u(40),u(25));
        cursor=icon;avatars[icon].requestFocus();
    }
    private void markIcon(){
        for(int i=0;i<avatars.length;i++){
            avatars[i].setForeground(i==icon?oval(0x283988ee,WHITE):null);avatars[i].setSelected(i==icon);
        }
    }
    private void hideKeyboard(){
        InputMethodManager keyboard=a.getSystemService(InputMethodManager.class);
        if(keyboard!=null)keyboard.hideSoftInputFromWindow(getWindowToken(),0);
    }
    private void save(){
        if(name==null||a.userScreen!=this||a.switching)return;
        String message=users.save(edit,name.getText().toString(),icon);
        if(!message.isEmpty()){error.setText(message);error.setTextColor(0xffffc3b0);return;}
        hideKeyboard();a.enter(edit);
    }
    void back(){
        if(keys!=null){closeKeys(null);return;}
        if(edit>=0){hideKeyboard();edit=-1;focused=users.active;drawPage();}
        else if(canReturn)a.returnFromUsers();else a.finish();
    }
    boolean key(KeyEvent event){
        if(keys!=null)return keys.key(event);
        int code=AccessoryInput.normalize(event.getKeyCode());
        if(editMove(code,event))return true;
        if(edit>=0&&name!=null&&code==KeyEvent.KEYCODE_BUTTON_START){
            if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getRepeatCount()==0)openKeys();
            return true;
        }
        boolean pad=code==KeyEvent.KEYCODE_BUTTON_A||code==KeyEvent.KEYCODE_BUTTON_B;
        boolean ok=pad&&(code==KeyEvent.KEYCODE_BUTTON_A)!=(a.option(SWAP)==1);
        boolean cancel=code==KeyEvent.KEYCODE_ESCAPE||(pad&&!ok);
        boolean confirm=ok||code==KeyEvent.KEYCODE_DPAD_CENTER||code==KeyEvent.KEYCODE_ENTER||
            code==KeyEvent.KEYCODE_NUMPAD_ENTER||(code==KeyEvent.KEYCODE_SPACE&&edit<0);
        boolean left=code==KeyEvent.KEYCODE_DPAD_LEFT||code==KeyEvent.KEYCODE_A;
        boolean right=code==KeyEvent.KEYCODE_DPAD_RIGHT||code==KeyEvent.KEYCODE_D;
        boolean row=edit<0&&(left||right)&&(findFocus()==null||findFocus()==holders[focused+1]);
        if(!cancel&&!confirm&&!row)return false;
        if((edit<0&&holders[focused+1]==null)||(edit>=0&&name==null))return true;
        if(event.getAction()!=KeyEvent.ACTION_DOWN||event.getRepeatCount()>0)return true;
        if(cancel)back();
        else if(row){
            int first=users.count()==Players.MAX?0:-1;
            int pos=first+Math.floorMod(focused-first+(left?-1:1),users.count()-first);
            highlight(pos,true);holders[pos+1].requestFocus();
        }else if(name!=null&&name.hasFocus()){
            if(ok||code==KeyEvent.KEYCODE_DPAD_CENTER)openKeys();else save();
        }else{
            View focus=findFocus();
            if(focus!=null&&focus!=this&&focus.hasOnClickListeners())focus.performClick();
            else if(edit<0&&holders[focused+1]!=null)holders[focused+1].performClick();
        }
        return true;
    }
    /** Finite, low-count dust motion. No background timer, and no work after exit. */
    private static final class Lights extends View{
        final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
        final ValueAnimator move=ValueAnimator.ofFloat(0,1);
        float t;
        Lights(Context c){
            super(c);move.setDuration(7000);
            move.addUpdateListener(v->{t=(float)v.getAnimatedValue();invalidate();});
        }
        @Override protected void onAttachedToWindow(){super.onAttachedToWindow();move.start();}
        @Override protected void onDetachedFromWindow(){move.cancel();super.onDetachedFromWindow();}
        @Override protected void onDraw(Canvas c){
            float u=getHeight()/450f;
            for(int i=1;i<=64;i++){
                float x=getWidth()*(i*71%137)/137f,y=getHeight()*(.53f+.35f*(i*i%101)/101);
                brush.setColor(i%3==0?0xffffd291:0xfff7eada);
                brush.setAlpha((int)(100+78*Math.sin(i+t*5)));
                c.drawCircle(x+u*14*t,y-u*t*(i%6+1)*6,u*(.35f+i%6*.16f),brush);
            }
        }
    }
}
