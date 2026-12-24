package app.launcherstation.mobile;

import android.animation.*;
import android.annotation.SuppressLint;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.*;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.util.*;
import static app.launcherstation.mobile.MainActivity.Entry;
import static app.launcherstation.mobile.InputRules.Option.*;

/** The landscape layout uses a 450-unit short edge. All hit targets are Android views. */
@SuppressLint("ViewConstructor")
final class StationHome extends FrameLayout {
    static final int WHITE=0xfff9fbff, PALE=0xffd6e1ee, SKY=0xfface7ff, INK=0xff07101f;
    static final String[] NAMES={"Orbital Eclipse","Nitro Shift","Vento Rubro","Lume","Street Rush","Altitude","Ilhas do Céu","Volt Runner"};
    static final String[] SHORT={"ORBITAL","NITRO","VENTO","LUME","RUSH","ALTITUDE","ILHAS","VOLT"};
    static final String[] TAG={"Ficção científica","Corrida","Samurai","Fantasia","Basquete","Montanha","Exploração","Ação"};
    static final String[] DESC={"Encontre os quatro pares de cartas e complete a missão no espaço.",
        "Desvie dos carros e colete energia nas ruas da cidade.",
        "Descubra os pares escondidos no vale das cerejeiras.",
        "Acenda todas as luzes da floresta em 16 desafios.",
        "Memorize as cartas e marque pontos na quadra.",
        "Revele os quatro pares para conquistar o cume.",
        "Encontre os pares espalhados pelas ilhas flutuantes.",
        "Complete o desafio de memória na cidade dos robôs."};
    static final int[] COVERS={R.drawable.card0,R.drawable.card1,R.drawable.card2,R.drawable.card3,
        R.drawable.card4,R.drawable.card5,R.drawable.card6,R.drawable.card7};
    static final int[] SCENES={R.drawable.cosmos,R.drawable.bg1,R.drawable.bg2,R.drawable.bg3,
        R.drawable.bg4,R.drawable.bg5,R.drawable.bg6,R.drawable.bg7};
    static final class Shade extends View {
        private final Paint p=new Paint();
        private LinearGradient vertical,horizontal;
        Shade(MainActivity a){super(a);}
        @Override protected void onSizeChanged(int w,int h,int ow,int oh){
            if(w==0||h==0)return;
            vertical=new LinearGradient(0,0,0,h,new int[]{0xc4030b18,0x44030b18,0x00030b18,
                0x18030b18,0x60030b18,0xf0030b18},new float[]{0,.19f,.39f,.59f,.78f,1},Shader.TileMode.CLAMP);
            horizontal=new LinearGradient(0,0,w*.76f,0,new int[]{0x93010b15,0x63020b17,0x00020a14},
                new float[]{0,.34f,1},Shader.TileMode.CLAMP);
        }
        @Override protected void onDraw(Canvas c){
            p.setShader(vertical);c.drawRect(0,0,getWidth(),getHeight(),p);
            p.setShader(horizontal);c.drawRect(0,0,getWidth(),getHeight(),p);
        }
    }
    static final class OrbitalMark extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF ring=new RectF(-6,22,55,37);
        final MainActivity a;
        OrbitalMark(MainActivity host){super(host);a=host;setContentDescription("Orbital Eclipse");}
        @Override protected void onDraw(Canvas c){
            float scale=Math.min(getWidth()/324f,getHeight()/84f);
            c.save();c.scale(scale,scale);c.translate(4,0);p.setColor(WHITE);
            p.setTextSize(56);p.setTypeface(a.bold);p.setLetterSpacing(.112f);
            p.setStyle(Paint.Style.FILL);p.setTextScaleX(1.10f);
            c.drawText("ORBITAL",1,49,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.9f);
            c.save();c.rotate(-32,24,30);c.drawOval(ring,p);c.restore();
            p.setStyle(Paint.Style.FILL);p.setTypeface(a.regular);
            p.setTextScaleX(1);p.setLetterSpacing(.65f);p.setTextSize(16);
            float x=143-p.measureText("ECLIPSE")*.5f;
            c.drawText("ECLIPSE",x,72,p);
            p.setColor(0x99ffffff);p.setStrokeWidth(.65f);
            c.drawLine(6,66,x-9,66,p);c.drawLine(286-x+6,66,279,66,p);
            c.restore();
        }
    }
    private final MainActivity h;
    private final FrameLayout feature;
    private LinearLayout rail;
    private HorizontalScrollView track;
    final ArrayList<FrameLayout> covers=new ArrayList<>();
    private ValueAnimator shift;
    private float unit;
    private int w,ht,edge,small,big,gap,prev=-1;
    private boolean pending=true;
    private LinearLayout caption;
    private TextView currentLabel;
    private int drawToken;
    private TextView play;
    StationHome(MainActivity a){
        super(a);h=a;feature=new FrameLayout(a);
        setClipToPadding(false);setClipChildren(true);
    }
    private int u(float value){return Math.round(unit*value);}
    @Override protected void onSizeChanged(int width,int height,int oldW,int oldH){
        if(width==0||height==0)return;
        w=width;ht=height;unit=Math.min(ht/450f,w/756f);
        edge=Math.max(u(30),Math.round(w*.054f));
        small=u(57);big=u(88);gap=u(11);
        pending=true;post(this::refresh);
    }
    private <T extends View> T put(ViewGroup parent,T v,int x,int y,int width,int height){
        FrameLayout.LayoutParams pos=new FrameLayout.LayoutParams(width,height);
        pos.leftMargin=x;pos.topMargin=y;
        parent.addView(v,pos);return v;
    }
    private TextView text(String label,float size,int color,boolean bold){
        TextView v=new TextView(h);
        v.setText(label);v.setTypeface(bold?h.bold:h.regular);v.setTextColor(color);
        v.setIncludeFontPadding(false);v.setGravity(Gravity.CENTER_VERTICAL);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX,size*unit);
        v.setMaxLines(1);v.setEllipsize(TextUtils.TruncateAt.END);
        return v;
    }
    private ImageView pic(int res,int color){
        ImageView v=new ImageView(h);v.setImageResource(res);v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if(color!=0)v.setColorFilter(color);return v;
    }
    private GradientDrawable shape(int fill,int border,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(radius);
        if(border!=0)d.setStroke(Math.max(1,u(1.4f)),border);
        return d;
    }
    private void interactive(View v,String label,int fill,int edgeColor,int radius,Runnable run){
        v.setContentDescription(label);v.setFocusable(true);v.setSoundEffectsEnabled(false);
        StateListDrawable bg=new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_pressed},shape(0x69b2cfe9,WHITE,radius));
        bg.addState(new int[]{android.R.attr.state_focused},shape(fill==0?0x283ca9ed:fill,SKY,radius));
        bg.addState(new int[]{android.R.attr.state_hovered},shape(fill==WHITE?0xffcaebff:0x4c8facc5,0,radius));
        bg.addState(new int[]{},shape(fill,edgeColor,radius));v.setBackground(bg);
        v.setOnClickListener(view->{h.tone(h.click);run.run();});
    }
    private ImageView icon(ViewGroup parent,int id,String label,int x,int y,int side,int glyph,boolean circle,Runnable run){
        ImageView v=pic(id,0);int d=(side-glyph)/2;
        v.setPadding(d,d,d,d);
        interactive(v,label,circle?0x33c4d4e2:0,circle?0x3cffffff:0,side/2,run);
        return put(parent,v,x,y,side,side);
    }
    private TextView button(ViewGroup parent,String label,int x,int y,int width,int height,float fs,boolean light,Runnable run){
        TextView v=text(label,fs,light?INK:WHITE,true);v.setGravity(Gravity.CENTER);
        interactive(v,label,light?WHITE:0x25ffffff,light?0:0x22ffffff,height/2,run);
        return put(parent,v,x,y,width,height);
    }
    private void glyph(TextView v,int icon,int size,int color){
        Drawable d=h.getDrawable(icon).mutate();d.setTint(color);d.setBounds(0,0,u(size),u(size));
        v.setCompoundDrawables(d,null,null,null);v.setCompoundDrawablePadding(u(7));
    }
    // Avoid registering a TIME_TICK receiver every time the home screen is rebuilt.
    private TextView clock;
    private final Runnable tick=this::updateTime;
    private void updateTime(){
        removeCallbacks(tick);
        if(clock==null||!isShown()||getWindowVisibility()!=VISIBLE)return;
        long now=System.currentTimeMillis();
        clock.setText(android.text.format.DateFormat.format("HH:mm",now));
        postDelayed(tick,60020L-(now%60000L));
    }
    @Override public void onVisibilityAggregated(boolean visible){
        super.onVisibilityAggregated(visible);
        if(visible)updateTime();else removeCallbacks(tick);
    }
    @Override protected void onDetachedFromWindow(){
        removeCallbacks(tick);super.onDetachedFromWindow();
    }
    private void top(){
        int y=u(9),bar=u(42);
        icon(this,R.drawable.ic_brand,"Launcher Station",edge-u(8),y,bar,u(25),false,()->h.tab(0));
        int x=edge+u(48);
        int[] widths={66,103,88};
        String[] items={"Jogos","Biblioteca","Explorar"};
        for(int n=0;n<items.length;n++){
            int i=n,bw=u(widths[n]);
            TextView t=text(items[i],16.7f,i==h.page?WHITE:0xffc5d2df,i==h.page);t.setGravity(Gravity.CENTER);
            interactive(t,items[i],0,0,u(11),()->h.tab(i));t.setSelected(i==h.page);
            put(this,t,x,y,bw,bar);
            if(i==h.page){
                View line=new View(h);line.setBackground(shape(0xffdbf6ff,0,u(1)));line.setElevation(u(6));
                put(this,line,x+bw/2-u(9),y+bar-u(4),u(18),Math.max(2,u(1.6f)));
            }
            x+=bw+u(7);
        }
        int right=w-edge;
        clock=text("",15.5f,WHITE,false);
        clock.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);
        updateTime();
        put(this,clock,right-u(56),y,u(56),bar);
        ImageView portrait=icon(this,R.drawable.card8,"Perfil local",right-u(100),y+u(7),u(28),u(28),true,h::profileMenu);
        portrait.setScaleType(ImageView.ScaleType.CENTER_CROP);
        portrait.setClipToOutline(true);
        icon(this,R.drawable.ic_gear,"Configurações",right-u(152),y,bar,u(20),false,h::settings);
        icon(this,R.drawable.ic_search,"Pesquisar jogos",right-u(194),y,bar,u(20),false,()->h.lookup(false));
    }
    void refresh(){
        if(w<=0){pending=true;return;}
        if(shift!=null)shift.cancel();
        pending=false;drawToken++;removeAllViews();covers.clear();rail=null;track=null;prev=-1;play=null;
        if(h.page!=0){
            View tint=new View(h);
            tint.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xe8041024,0xd20a1527,0xf3030916}));
            put(this,tint,0,0,-1,-1);
        }
        top();
        if(h.page==0){
            if(h.games.isEmpty()){
                if(h.loaded)empty();
                else{
                    TextView status=text("Carregando sua biblioteca…",15,PALE,false);
                    status.setGravity(Gravity.CENTER);put(this,status,0,ht/2-u(20),w,u(40));
                }
            }
            else{
                buildRail();put(this,feature,0,0,-1,-1);feature.setClickable(false);
                updateSelection(false);
            }
        }else shelf();
        bottom();
    }
    private void bottom(){
        int y=ht-u(42),hh=u(39);
        TextView quick=text("Menu rápido",12.6f,WHITE,false);
        glyph(quick,R.drawable.ic_tune,17,WHITE);quick.setGravity(Gravity.CENTER);
        interactive(quick,"Menu rápido",0,0,u(13),h::quick);
        put(this,quick,edge-u(6),y,u(119),hh);
        if(h.option(TIPS)==1){
            String label=h.page==0?"Deslize para navegar    ·    Toque para selecionar":h.page==2?"Versões Android   ·   Preços e requisitos na loja":"Selecione uma capa para abrir";
            if(h.padMode)label="Direcional   Navegar      A   Selecionar      B   Voltar";
            else if(h.keyMode)label="← →   Navegar      Enter   Selecionar      Esc   Voltar";
            TextView hint=text(label,11.6f,0xffe4ebf5,false);
            put(this,hint,edge+u(136),y,w-2*edge-u(337),hh);
        }
        TextView add=text("Adicionar jogo",12.5f,WHITE,false);
        glyph(add,R.drawable.ic_add,16,WHITE);
        interactive(add,"Adicionar jogo",0,0,u(10),h::choose);add.setGravity(Gravity.CENTER);
        put(this,add,w-edge-u(177),y,u(128),hh);
        View hair=new View(h);hair.setBackgroundColor(0x54ffffff);
        put(this,hair,w-edge-u(44),y+u(11),1,u(17));
        boolean silent=h.option(MUTE)==1||h.option(LEVEL)==0;
        icon(this,silent?R.drawable.ic_muted:R.drawable.ic_volume,silent?"Ativar som":"Silenciar",
            w-edge-u(34),y,hh,u(18),false,h::toggleSound);
    }
    private void empty(){
        int x=edge+u(8),y=ht/2-u(40);
        put(this,text("Sua biblioteca",29,WHITE,true),x,y,w-2*x,u(44));
        put(this,text("Escolha um aplicativo ou restaure os jogos incluídos.",14,PALE,false),x,y+u(45),w-2*x,u(32));
        button(this,"Adicionar",x,y+u(89),u(140),u(41),14,true,h::choose);
        button(this,"Restaurar jogos",x+u(151),y+u(89),u(169),u(41),14,false,h::restoreThemes);
    }
    private FrameLayout tile(final Entry e,int side,boolean shelf){
        FrameLayout cell=new FrameLayout(h);
        cell.setFocusable(true);cell.setSoundEffectsEnabled(false);
        cell.setContentDescription(e.title);cell.setClipToOutline(true);
        cell.setBackground(shape(0xff18283c,0,Math.round(side*.16f)));
        ImageView img=new ImageView(h);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if(e.theme>=0)img.setImageResource(COVERS[e.theme]);
        else {
            h.loadCover(e,img);
        }
        cell.addView(img,new FrameLayout.LayoutParams(-1,-1));
        if(e.theme>=0){
            TextView name=text(SHORT[e.theme],shelf?11:8.2f,WHITE,true);
            name.setGravity(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);name.setLetterSpacing(.09f);
            name.setShadowLayer(3,0,1,0xff000000);
            name.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000611,0x04010611,0xc9000511}));
            name.setPadding(0,0,0,side/10);
            cell.addView(name,new FrameLayout.LayoutParams(-1,-1));
        }
        StateListDrawable press=new StateListDrawable();
        press.addState(new int[]{android.R.attr.state_pressed},shape(0x38ffffff,WHITE,side/6));
        press.addState(new int[]{android.R.attr.state_focused},shape(0,SKY,side/6));
        press.addState(new int[]{android.R.attr.state_hovered},shape(0x1fffffff,WHITE,side/6));
        cell.setForeground(press);
        cell.setOnClickListener(v->{
            if(shelf){h.prefs.edit().putString("last",e.id).apply();h.selected=e.id;h.tone(h.openSound);h.tab(0);}
            else if(e.id.equals(h.selected)){h.tone(h.openSound);h.launch(e);}
            else h.select(e);
        });
        cell.setOnLongClickListener(v->{h.gameOptions(e);return true;});
        cell.setOnContextClickListener(v->{
            if(h.option(RIGHT)==2)return false;
            if(h.option(RIGHT)==0)h.gameOptions(e);else h.quick();
            return true;
        });
        if(!shelf)cell.setOnHoverListener((v,event)->{
            if(event.getAction()==MotionEvent.ACTION_HOVER_ENTER&&event.isFromSource(InputDevice.SOURCE_MOUSE)&&h.option(HOVER)==1)
                v.postDelayed(()->{if(v.isAttachedToWindow()&&v.isHovered()&&h.atHome()&&!h.selected.equals(e.id))h.select(e);},new int[]{240,0,500}[h.option(DWELL)]);
            return false;
        });
        return cell;
    }
    private View focusRing;
    /** Keep the halo in a small transparent layer, separate from the cover artwork. */
    private View makeRing(){
        View ring=new View(h){
            final Paint edgePaint=new Paint(Paint.ANTI_ALIAS_FLAG);
            final RectF bounds=new RectF();
            @Override protected void onDraw(Canvas c){
                float inset=u(11);
                bounds.set(inset,inset,getWidth()-inset,getHeight()-inset);
                edgePaint.setStyle(Paint.Style.STROKE);
                edgePaint.setStrokeWidth(Math.max(1.5f,unit*1.55f));
                edgePaint.setColor(0xffeffbff);
                if(h.option(FOCUS)==1)edgePaint.setShadowLayer(u(7),0,0,0xff79d9ff);
                c.drawRoundRect(bounds,u(17),u(17),edgePaint);
                if(h.option(FOCUS)==1)edgePaint.setShadowLayer(u(3),0,0,0xb0ccecff);
                c.drawRoundRect(bounds,u(17),u(17),edgePaint);
            }
        };
        ring.setLayerType(LAYER_TYPE_SOFTWARE,null);
        ring.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        return ring;
    }
    private void buildRail(){
        rail=new LinearLayout(h);rail.setOrientation(LinearLayout.HORIZONTAL);
        rail.setGravity(Gravity.TOP);rail.setClipChildren(false);rail.setClipToPadding(false);
        rail.setPadding(u(10),u(10),u(10),u(10));rail.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        track=new HorizontalScrollView(h){
            float start;
            @Override public boolean dispatchTouchEvent(MotionEvent ev){
                if(ev.getActionMasked()==MotionEvent.ACTION_DOWN)start=ev.getX();
                boolean handled=super.dispatchTouchEvent(ev);
                if(ev.getActionMasked()==MotionEvent.ACTION_UP&&Math.abs(ev.getX()-start)>u(25)){
                    int delta=Math.max(1,Math.round(Math.abs(start-ev.getX())/(small+gap)));
                    int i=h.games.indexOf(h.current());
                    int dest=Math.max(0,Math.min(covers.size()-1,i+(start>ev.getX()?delta:-delta)));
                    if(dest>=0&&dest<h.games.size()&&h.atHome()){
                        final Entry value=h.games.get(dest);
                        post(()->{if(h.atHome()&&h.games.contains(value))h.select(value);});
                    }
                }
                return handled;
            }
        };
        track.setHorizontalScrollBarEnabled(false);track.setOverScrollMode(OVER_SCROLL_NEVER);
        track.setFocusable(false);track.setClipChildren(false);
        track.addView(rail,new HorizontalScrollView.LayoutParams(-2,-1));
        put(this,track,edge-u(10),u(59),w-edge*2+u(20),big+u(22));
        for(int i=-1;i<=h.games.size();i++){
            View item;
            if(i<0||i==h.games.size()){
                boolean store=i<0;
                ImageView tool=pic(store?R.drawable.ic_bag:R.drawable.ic_library,WHITE);
                int d=Math.round(small*.27f);tool.setPadding(d,d,d,d);
                interactive(tool,store?"Explorar jogos":"Abrir biblioteca",0xb41c3042,0x44ffffff,u(10),()->h.tab(store?2:1));
                if(store){
                    GradientDrawable glow=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                        new int[]{0xff41b8f4,0xff145fbf,0xff103d7e});
                    glow.setCornerRadius(u(10));tool.setBackground(glow);
                    tool.setOnFocusChangeListener((view,yes)->view.setAlpha(yes?.76f:1f));
                }
                item=tool;
            }else{
                FrameLayout cell=tile(h.games.get(i),small,false);
                covers.add(cell);item=cell;
            }
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(small,small);
            if(i<h.games.size())lp.rightMargin=gap;
            rail.addView(item,lp);
        }
        focusRing=makeRing();focusRing.setVisibility(INVISIBLE);
        put(this,focusRing,0,u(54),big+u(30),big+u(30));
        caption=new LinearLayout(h);caption.setVisibility(INVISIBLE);caption.setGravity(Gravity.CENTER_VERTICAL);
        TextView tag=text("ANDROID",7.4f,WHITE,true);
        tag.setGravity(Gravity.CENTER);tag.setBackground(shape(0x44020d1d,0xa0e5f6ff,u(2)));
        caption.addView(tag,new LinearLayout.LayoutParams(u(43),u(13)));
        currentLabel=text("",13.5f,WHITE,false);
        currentLabel.setPadding(u(8),0,0,0);
        currentLabel.setShadowLayer(u(4),0,1,0xff000000);
        caption.addView(currentLabel,new LinearLayout.LayoutParams(0,-1,1f));
        put(this,caption,0,u(128),u(312),u(29));
        track.setOnScrollChangeListener((view,x,y,ox,oy)->syncRing());
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        super.onLayout(changed,l,t,r,b);
        if(track!=null&&focusRing!=null)syncRing();
    }
    private void syncRing(){
        if(prev<0||prev>=covers.size()||track==null)return;
        View v=covers.get(prev);
        int left=track.getLeft()+v.getLeft()-track.getScrollX();
        int right=left+big;
        focusRing.setTranslationX(left-u(15));
        focusRing.setVisibility(left>edge-u(9)&&right<w-edge+u(9)?VISIBLE:INVISIBLE);
        caption.setTranslationX(right+u(12));
        int available=w-edge-right-u(12);
        if(available>=u(110)){
            int width=Math.min(available,u(312));
            if(width!=caption.getLayoutParams().width&&!isInLayout()){
                caption.getLayoutParams().width=width;caption.requestLayout();
            }
            caption.setVisibility(VISIBLE);
        }else caption.setVisibility(INVISIBLE);
    }
    private void reveal(int at,boolean animate){
        if(at<0||at>=covers.size()||track==null)return;
        int target=Math.max(0,(at-1)*(small+gap));
        if(animate)track.smoothScrollTo(target,0);else track.scrollTo(target,0);
        syncRing();
    }
    boolean focusedOnGames(){return h.getCurrentFocus()==null||covers.contains(h.getCurrentFocus());}
    void updateSelection(boolean animate){
        if(pending||h.page!=0||rail==null||covers.size()!=h.games.size())return;
        Entry e=h.current();
        int at=h.games.indexOf(e);
        if(at<0)return;
        if(shift!=null)shift.cancel();
        int old=prev;prev=at;
        boolean motion=animate&&h.option(REDUCE)==0;
        for(int i=0;i<covers.size();i++){
            FrameLayout cell=covers.get(i);
            boolean sel=i==at;
            cell.setSelected(sel);
            cell.setAlpha(sel?1f:.92f);
            if(cell.getChildCount()>1){
                TextView name=(TextView)cell.getChildAt(1);
                name.setTextSize(TypedValue.COMPLEX_UNIT_PX,(sel?12:8.1f)*unit);
                name.setPadding(0,0,0,sel?u(10):u(6));
            }
            if(!motion||i!=at&&i!=old)setSide(cell,sel?big:small);
        }
        ((TextView)caption.getChildAt(0)).setText(e.theme<0&&e.component==null?"ARQUIVO":"ANDROID");
        currentLabel.setText(e.title);
        if(motion&&old>=0&&old!=at){
            FrameLayout before=covers.get(old),after=covers.get(at);
            int b=before.getLayoutParams().width,a=after.getLayoutParams().width;
            focusRing.animate().cancel();focusRing.setAlpha(0);
            caption.setAlpha(0);
            shift=ValueAnimator.ofFloat(0f,1f);
            shift.setInterpolator(new android.view.animation.DecelerateInterpolator(2));
            shift.setDuration(220);
            shift.addUpdateListener(v->{
                float f=(float)v.getAnimatedValue();
                setSide(before,Math.round(b+(small-b)*f));
                setSide(after,Math.round(a+(big-a)*f));
                syncRing();focusRing.setAlpha(Math.max(0,2*f-1));caption.setAlpha(Math.max(0f,4*f-3));
            });
            shift.start();
        }else{
            setSide(covers.get(at),big);
            focusRing.setAlpha(1);caption.setAlpha(1);
        }
        int token=drawToken;
        covers.get(at).post(()->{
            if(token!=drawToken||prev!=at||track==null)return;
            if(h.atHome())covers.get(at).requestFocus();
            reveal(at,motion);
            postDelayed(()->{if(token==drawToken&&prev==at)syncRing();},260);
        });
        h.changeScene(e,motion);
        hero(e);
        if(motion){
            feature.animate().cancel();feature.setAlpha(.36f);feature.setTranslationY(u(7));
            feature.animate().alpha(1).translationY(0).setDuration(205).start();
        }else{feature.setAlpha(1);feature.setTranslationY(0);}
    }
    private void setSide(FrameLayout cell,int side){
        ViewGroup.LayoutParams p=cell.getLayoutParams();
        if(p.width==side&&p.height==side)return;
        p.width=p.height=side;cell.setLayoutParams(p);
        ((GradientDrawable)cell.getBackground()).setCornerRadius(side*.16f);
    }
    private void hero(Entry e){
        feature.removeAllViews();
        int x=edge+u(11),base=ht-u(95);
        int y=Math.max(u(176),base-u(154));
        boolean local=e.theme>=0,file=!local&&e.component==null;
        if(e.theme==0)put(feature,new OrbitalMark(h),x-u(7),y,u(319),u(81));
        else {
            TextView heading=text(e.title,39,WHITE,true);
            heading.setLetterSpacing(local?.043f:.003f);
            heading.setShadowLayer(u(9),0,u(2),0xb0000717);
            if(local){heading.setAllCaps(true);if(e.theme==1||e.theme==4)heading.setTypeface(h.bold,Typeface.BOLD_ITALIC);}
            heading.setAutoSizeTextTypeUniformWithConfiguration(Math.max(1,u(16)),u(45),1,TypedValue.COMPLEX_UNIT_PX);
            heading.setGravity(Gravity.BOTTOM|Gravity.START);
            put(feature,heading,x,y,u(443),u(71));
        }
        int info=base-u(71);
        String details=local?TAG[e.theme]+"     •     "+(e.theme==1?"Arcade":e.theme==3?"Quebra-cabeça":"Memória")+"     •     1 jogador":(file?"Arquivo local":"Android     •     Instalado")+"     •     "+h.profileName(e);
        TextView meta=text(details,12.1f,WHITE,false);
        put(feature,meta,x,info,u(423),u(23));
        String note=local?DESC[e.theme]:file?"Abre com um aplicativo compatível no aparelho.":"Mantenha a capa pressionada para personalizar o jogo.";
        TextView desc=text(note,13.1f,PALE,false);desc.setMaxLines(2);desc.setLineSpacing(0,1.1f);
        put(feature,desc,x,base-u(48),u(369),u(39));
        int side=u(41);
        play=button(feature,"Jogar",x,base,u(150),side,14.8f,true,()->h.launch(e));
        glyph(play,R.drawable.ic_play,14,INK);play.setPadding(u(37),0,u(37),0);
        icon(feature,R.drawable.ic_dots,"Opções do jogo",x+u(161),base,side,u(19),true,()->h.gameOptions(e));
        boolean liked=h.flag("star.",e.id);
        icon(feature,liked?R.drawable.ic_heart_on:R.drawable.ic_heart,liked?"Desfavoritar":"Favoritar",
            x+u(211),base,side,u(18),true,()->h.favorite(e));
        if(!local){
            FrameLayout design=new FrameLayout(h);
            interactive(design,"Capa e fundo",0xa2071426,0x42ffffff,u(14),()->h.imports.design(e));
            put(feature,design,w-edge-u(150),base-u(5),u(150),u(49));
            put(design,pic(R.drawable.ic_display,WHITE),u(13),u(14),u(22),u(22));
            put(design,text("Capa e fundo",12.5f,WHITE,true),u(46),u(6),u(103),u(20));
            put(design,text("Personalizar",11,PALE,false),u(46),u(24),u(101),u(17));
        }
        if(local){
            FrameLayout stats=new FrameLayout(h);
            interactive(stats,"Conquistas",0xae071222,0,u(11),()->h.scores(e));
            put(feature,stats,w-edge-u(124),base-u(6),u(124),u(48));
            put(stats,pic(R.drawable.ic_trophy,WHITE),u(12),u(13),u(21),u(21));
            put(stats,text("Conquistas",12.2f,WHITE,false),u(41),u(6),u(83),u(20));
            int wins=h.prefs.getInt("wins."+e.id,0);
            int medals=(wins>0?1:0)+(wins>=3?1:0)+(wins>=5?1:0);
            put(stats,text(medals+" de 3",10.7f,PALE,false),u(41),u(24),u(70),u(17));
        }
    }
    private void shelf(){
        boolean lib=h.page==1;
        int y=u(63);
        String title=lib?"Biblioteca de jogos":"Explorar jogos";
        put(this,text(title,25,WHITE,false),edge,y,u(296),u(40));
        if(lib){
            String[] tabs={"Todos","Favoritos","Instalados "+h.installedCount(),"Incluídos"};
            int x=w-edge-u(384);
            for(int i=0;i<4;i++){
                int index=i;
                button(this,tabs[i],x,y+u(2),u(91),u(35),i==2?11.4f:12.3f,h.libraryFilter==i,()->{h.libraryFilter=index;refresh();});
                x+=u(97);
            }
        }else{
            String[] filters={"Todos","PS2","PS3","PS4","Livres"};
            int x=w-edge-u(374);
            for(int i=0;i<filters.length;i++){
                int index=i;
                button(this,filters[i],x,y+u(2),u(68),u(35),12.5f,h.catalogFilter==i,
                    ()->{h.catalogFilter=index;h.tone(h.move);refresh();});
                x+=u(76);
            }
        }
        ScrollView list=new ScrollView(h);list.setVerticalScrollBarEnabled(false);
        int visible=ht-u(160);
        list.setClipBounds(new Rect(0,0,w-2*edge,visible));
        list.setClipChildren(true);list.setOutlineProvider(ViewOutlineProvider.BOUNDS);
        list.setClipToOutline(true);list.setOverScrollMode(OVER_SCROLL_NEVER);
        put(this,list,edge,u(114),w-2*edge,visible);
        LinearLayout items=new LinearLayout(h);items.setOrientation(LinearLayout.VERTICAL);
        list.addView(items,new ScrollView.LayoutParams(-1,-2));
        if(!lib){
            String[] filters={"Todos","PS2","PS3","PS4","Livres"};
            int[] palette={0xff245786,0xff246883,0xff984636,0xff563984,0xff38726c,0xff904f2e,0xff164798};
            for(String[] row:LibraryRules.CATALOG){
                if(h.catalogFilter!=0&&!row[3].equals(filters[h.catalogFilter]))continue;
                Entry match=h.byId(row[1]);
                FrameLayout card=new FrameLayout(h);
                interactive(card,row[0],0x2538506b,0x22ffffff,u(12),()->{if(match==null)h.store(row[1]);else h.launch(match);});
                int hh=u(81);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,hh);lp.bottomMargin=u(9);items.addView(card,lp);
                int accent=palette[Math.floorMod(row[1].hashCode(),palette.length)];
                FrameLayout thumbnail=new FrameLayout(h);
                GradientDrawable fill=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{accent,0xff0b1728});
                fill.setCornerRadius(u(9));thumbnail.setBackground(fill);thumbnail.setClipToOutline(true);
                put(card,thumbnail,u(7),u(7),u(112),hh-u(14));
                if(match!=null){
                    ImageView box=new ImageView(h);box.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    put(thumbnail,box,0,0,-1,-1);h.loadCover(match,box);
                }else{
                    TextView era=text(row[3].toUpperCase(Locale.ROOT),18,WHITE,true);
                    era.setGravity(Gravity.CENTER);era.setLetterSpacing(.12f);put(thumbnail,era,0,0,-1,-1);
                }
                put(card,text(row[0],17,WHITE,true),u(134),u(11),w-edge*2-u(285),u(33));
                put(card,text(row[2]+"    •    Android",13,PALE,false),u(134),u(42),u(236),u(23));
                TextView link=text(match==null?"Google Play":"Jogar",13,WHITE,true);
                glyph(link,match==null?R.drawable.ic_bag:R.drawable.ic_play,17,WHITE);
                put(card,link,w-2*edge-u(126),u(18),u(119),u(45));
            }
            return;
        }
        int count=0;
        int cols=Math.max(4,Math.min(9,(w-2*edge)/u(113))),step=(w-2*edge)/cols;
        int size=step-u(15);
        LinearLayout line=null;
        for(Entry e:h.games){
            if(h.libraryFilter==1&&!h.flag("star.",e.id)||h.libraryFilter==2&&e.component==null||h.libraryFilter==3&&e.theme<0)continue;
            if(count++%cols==0){line=new LinearLayout(h);items.addView(line);}
            FrameLayout box=new FrameLayout(h);line.addView(box,new LinearLayout.LayoutParams(step,size+u(41)));
            put(box,tile(e,size,true),u(3),u(4),size,size);
            put(box,text(e.title,12.1f,WHITE,false),u(4),size+u(7),size,u(24));
        }
        if(count==0){
            items.addView(text(h.libraryFilter==1?"Nenhum favorito ainda. Use o coração na tela Jogos.":h.libraryFilter==2?"Faltou um jogo? Use Adicionar jogo e escolha o app instalado.":"Nenhum jogo nesta categoria.",15,PALE,false));
            h.action(items,"Adicionar jogo",false,h::choose);
        }
    }
}
