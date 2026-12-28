package app.launcherstation.mobile;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import android.util.TypedValue;
import java.util.Locale;
import static android.view.KeyEvent.*;
import static app.launcherstation.mobile.InputRules.Option.*;

/** Controller text entry for local profiles, search dialogs and the hub. The OS keyboard remains available for touch. */
@android.annotation.SuppressLint("ViewConstructor")
final class ProfileKeys extends LinearLayout {
    private final MainActivity a;
    private final java.util.function.Consumer<String> finish;
    private final int limit;
    private final boolean profile;
    private final TextView preview,count;
    private final StringBuilder draft;
    private final TextView[][] keys=new TextView[5][];
    private final float unit;
    private int row=2,col=0,cursor;
    private boolean upper,accent,sensitive;
    private static final String[] BASIC={"1234567890","qwertyuiop","asdfghjklç","zxcvbnm-_."};
    private static final String[] ALT={"1234567890","áàãâéêíóôõ","úüçñèìòùäö","zxcvbnm-_."};
    private static final String[] ACTIONS={"Maiúsculas","Acentos","Espaço","Apagar","Concluir"};
    ProfileKeys(MainActivity a,UserScreen screen,String name,float scale){
        this(a,screen::closeKeys,"Nome de usuário",name,scale,16,true);
    }
    private ProfileKeys(MainActivity a,java.util.function.Consumer<String> done,String hint,String name,float scale,int max,boolean isName){
        super(a);this.a=a;finish=done;unit=scale;limit=max;profile=isName;
        setOrientation(VERTICAL);setGravity(Gravity.CENTER);setBackgroundColor(0xf707101f);setClickable(true);
        draft=new StringBuilder(name);cursor=draft.length();upper=profile&&name.isEmpty();
        LinearLayout heading=bar();
        put(heading,hint,21,388,38,Gravity.START|Gravity.CENTER_VERTICAL).setEllipsize(android.text.TextUtils.TruncateAt.END);
        count=put(heading,"",14,242,38,Gravity.END|Gravity.CENTER_VERTICAL);
        preview=put(bar(),"",22,630,47,Gravity.CENTER);
        preview.setEllipsize(android.text.TextUtils.TruncateAt.START);
        preview.setBackground(shape(0x163ecaff,0x6698ccff));
        for(int r=0;r<5;r++){
            LinearLayout line=bar();
            keys[r]=new TextView[r==4?5:10];
            for(int k=0;k<keys[r].length;k++){
                final int rr=r,cc=k;
                TextView t=keys[r][k]=put(line,"",r==4?14:18,r==4?126:63,44,Gravity.CENTER);
                t.setFocusable(true);t.setSoundEffectsEnabled(false);
                t.setOnClickListener(v->{select(rr,cc);press();});
                t.setOnFocusChangeListener((v,on)->{if(on)select(rr,cc);});
            }
        }
        put(bar(),"L1  Aa     R1  Á     L2/R2  Cursor     X  Apagar     Y  Espaço     Start  OK",13,630,30,Gravity.CENTER);
        TextView cancel=put(bar(),"Cancelar",14,154,35,Gravity.CENTER);
        cancel.setBackground(shape(0x1cffffff,0));cancel.setOnClickListener(v->finish.accept(null));
        labels();refresh();style(keys[row][col],true);
        post(()->{if(isAttachedToWindow())keys[row][col].requestFocusFromTouch();});
    }
    private static EditText field(View parent){
        if(!parent.isShown())return null;
        if(parent instanceof EditText&&parent.isEnabled())return (EditText)parent;
        if(parent instanceof ViewGroup){
            ViewGroup group=(ViewGroup)parent;
            for(int i=0;i<group.getChildCount();i++){
                EditText text=field(group.getChildAt(i));if(text!=null)return text;
            }
        }
        return null;
    }
    static boolean route(MainActivity a,FrameLayout layer,KeyEvent event){
        if(a.editor!=null)return a.editor.key(event);
        int code=AccessoryInput.normalize(event.getKeyCode());
        boolean start=code==KEYCODE_BUTTON_START;
        if(!start&&code!=KEYCODE_DPAD_CENTER&&code!=(a.option(SWAP)==1?KEYCODE_BUTTON_B:KEYCODE_BUTTON_A))return false;
        View focus=layer.findFocus();
        EditText t=focus instanceof EditText?(EditText)focus:start?field(layer):null;
        if(t==null||!t.isEnabled()||!t.isShown())return false;
        if(event.getAction()!=KeyEvent.ACTION_DOWN||event.getRepeatCount()!=0)return true;
        int max=128;
        for(android.text.InputFilter f:t.getFilters())if(f instanceof android.text.InputFilter.LengthFilter)
            max=((android.text.InputFilter.LengthFilter)f).getMax();
        android.view.inputmethod.InputMethodManager ime=a.getSystemService(android.view.inputmethod.InputMethodManager.class);
        if(ime!=null)ime.hideSoftInputFromWindow(t.getWindowToken(),0);
        a.input.release();
        float scale=Math.min(layer.getWidth()/708f,layer.getHeight()/412f);
        if(scale<=0)return true;
        ProfileKeys keys=new ProfileKeys(a,value->{
            ProfileKeys current=a.editor;
            if(current==null)return;
            a.editor=null;a.input.release();layer.removeView(current);
            if(!t.isAttachedToWindow())return;
            if(value!=null){t.setText(value);t.setSelection(t.length());}
            View next=value==null?null:t.focusSearch(FOCUS_DOWN);
            if(next==null||!next.requestFocusFromTouch())t.requestFocusFromTouch();
            a.tone(value==null?a.backSound:a.tabSound);
        },t.getHint()==null?"Digitar":t.getHint().toString(),t.getText().toString(),scale,max,false);
        keys.sensitive=t.getTransformationMethod() instanceof android.text.method.PasswordTransformationMethod;
        int variety=t.getInputType()&android.text.InputType.TYPE_MASK_VARIATION;
        keys.sensitive|=variety==android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD||
                variety==android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD||
                (t.getInputType()&android.text.InputType.TYPE_MASK_CLASS)==android.text.InputType.TYPE_CLASS_NUMBER&&variety==android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD;
        keys.refresh();
        a.editor=keys;layer.addView(keys,new FrameLayout.LayoutParams(-1,-1));
        return true;
    }
    @Override protected void onDetachedFromWindow(){
        if(a.editor==this){a.editor=null;a.input.release();}
        super.onDetachedFromWindow();
    }
    String value(){return draft.toString();}
    void cancel(){finish.accept(null);}
    private int px(float n){return Math.max(1,Math.round(n*unit));}
    private LinearLayout bar(){
        LinearLayout l=new LinearLayout(a);l.setGravity(Gravity.CENTER);
        addView(l,new LayoutParams(-2,-2));return l;
    }
    private TextView put(LinearLayout l,String s,int size,int w,int h,int gravity){
        TextView t=new TextView(a);t.setText(s);t.setTextColor(Color.WHITE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(size));t.setTypeface(a.regular);
        t.setSingleLine();t.setGravity(gravity);
        LayoutParams p=new LayoutParams(px(w)-2*px(2),px(h)-2*px(2));p.setMargins(px(2),px(2),px(2),px(2));l.addView(t,p);
        return t;
    }
    private GradientDrawable shape(int fill,int edge){
        GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(px(8));
        if(edge!=0)g.setStroke(px(1.4f),edge);return g;
    }
    private void style(TextView t,boolean on){
        t.setBackground(shape(on?0xffedfbff:t==keys[4][4]?0xff25669d:0x1dffffff,on?Color.WHITE:0));
        t.setTextColor(on?0xff071224:Color.WHITE);
    }
    private void labels(){
        for(int r=0;r<5;r++)for(int c=0;c<keys[r].length;c++){
            String s=r==4?ACTIONS[c]:String.valueOf((accent?ALT:BASIC)[r].charAt(c));
            if(!profile&&accent&&r==0)s=String.valueOf("!?@#$%&+,:".charAt(c));
            if(r!=4&&upper)s=s.toUpperCase(Locale.ROOT);
            if(r==4&&c==0&&upper)s="Minúsculas";
            if(r==4&&c==1&&accent)s="Letras";
            keys[r][c].setText(s);style(keys[r][c],r==row&&c==col);
        }
    }
    private void select(int r,int c){
        if(row==r&&col==c)return;
        style(keys[row][col],false);row=r;col=c;
        style(keys[row][col],true);a.tone(a.move);
    }
    private void move(int dx,int dy){
        int r=Math.floorMod(row+dy,keys.length);
        int c=Math.floorMod((col+dx)*keys[r].length/keys[row].length,keys[r].length);
        select(r,c);keys[r][c].requestFocusFromTouch();
    }
    private int length(){return draft.codePointCount(0,draft.length());}
    private void refresh(){
        String shown=sensitive?new String(new char[length()]).replace((char)0,'•'):draft.toString();
        int mark=sensitive?draft.codePointCount(0,cursor):cursor;
        preview.setText(shown.substring(0,mark)+"▏"+shown.substring(mark));count.setText(length()+" / "+limit);
        count.setTextColor(length()>=limit?0xffffd198:0xffacdfff);
    }
    private void append(String s){
        if(profile?length()<limit:draft.length()+s.length()<=limit){draft.insert(cursor,s);cursor+=s.length();if(upper&&!s.equals(" ")){upper=false;labels();}refresh();}
    }
    private void action(int index){
        if(index==0){upper=!upper;labels();}
        if(index==1){accent=!accent;labels();}
        if(index==2)append(" ");
        if(index==3&&cursor>0){int prev=draft.offsetByCodePoints(cursor,-1);draft.delete(prev,cursor);cursor=prev;refresh();}
        if(index==4){
            if(profile&&Players.normalize(draft.toString()).isEmpty()){count.setText("Digite um nome válido");return;}
            finish.accept(draft.toString());
        }
    }
    private void press(){
        a.tone(a.click);
        if(row==4)action(col);else append(keys[row][col].getText().toString());
    }
    boolean key(KeyEvent k){
        int c=AccessoryInput.normalize(k.getKeyCode());
        if(c==KEYCODE_VOLUME_DOWN||c==KEYCODE_VOLUME_UP||c==KEYCODE_VOLUME_MUTE)return false;
        if(c==KEYCODE_ESCAPE||c==KEYCODE_BACK){
            if(k.getAction()==KeyEvent.ACTION_UP&&!k.isCanceled())finish.accept(null);
            return true;
        }
        if(k.getAction()!=KeyEvent.ACTION_DOWN)return true;
        boolean repeat=k.getRepeatCount()!=0;
        if(c==KEYCODE_DPAD_LEFT)move(-1,0);
        else if(c==KEYCODE_DPAD_RIGHT)move(1,0);
        else if(c==KEYCODE_DPAD_UP)move(0,-1);
        else if(c==KEYCODE_DPAD_DOWN)move(0,1);
        else if(c==KEYCODE_DEL||c==KEYCODE_BUTTON_X)action(3);
        else if(c==KEYCODE_BUTTON_L2&&cursor>0){cursor=draft.offsetByCodePoints(cursor,-1);refresh();}
        else if(c==KEYCODE_BUTTON_R2&&cursor<draft.length()){cursor=draft.offsetByCodePoints(cursor,1);refresh();}
        else if(c==KEYCODE_MOVE_HOME){cursor=0;refresh();}
        else if(c==KEYCODE_MOVE_END){cursor=draft.length();refresh();}
        else if(c==KEYCODE_FORWARD_DEL&&cursor<draft.length()){draft.delete(cursor,draft.offsetByCodePoints(cursor,1));refresh();}
        else if(!repeat){
            boolean swap=a.option(SWAP)==1;
            if(c==(swap?KEYCODE_BUTTON_A:KEYCODE_BUTTON_B))finish.accept(null);
            else if(c==(swap?KEYCODE_BUTTON_B:KEYCODE_BUTTON_A)||c==KEYCODE_DPAD_CENTER)press();
            else if(c==KEYCODE_BUTTON_L1)action(0);
            else if(c==KEYCODE_BUTTON_R1)action(1);
            else if(c==KEYCODE_BUTTON_Y||c==KEYCODE_SPACE)action(2);
            else if(c==KEYCODE_BUTTON_START||c==KEYCODE_ENTER||c==KEYCODE_NUMPAD_ENTER)action(4);
            else if(Character.isLetterOrDigit(k.getUnicodeChar()))append(new String(Character.toChars(k.getUnicodeChar())));
        }
        return true;
    }
}
