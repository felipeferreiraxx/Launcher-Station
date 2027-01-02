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
import static app.launcherstation.mobile.Rail.Tool;
import static app.launcherstation.mobile.InputRules.Option.*;

/** The landscape layout uses a 450-unit short edge. All hit targets are Android views. */
@SuppressLint("ViewConstructor")
final class StationHome extends FrameLayout {
    static final int WHITE=0xfff9fbff, PALE=0xffd6e1ee, SKY=0xfface7ff, INK=0xff07101f;
    static final class Shade extends View {
        private final Paint p=new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Rect target=new Rect();
        private final Bitmap vignette=Bitmap.createBitmap(480,270,Bitmap.Config.ARGB_8888);
        Shade(MainActivity a){
            super(a);
            // Rasterize the two gradients once instead of shading two full frames on every swipe.
            Canvas canvas=new Canvas(vignette);
            p.setShader(new LinearGradient(0,0,0,270,new int[]{0xad030509,0x3d050815,0x0001070b,
                0x1603070a,0x4303070c,0xe0030508},new float[]{0,.19f,.39f,.59f,.78f,1},Shader.TileMode.CLAMP));
            canvas.drawPaint(p);
            p.setShader(new LinearGradient(0,0,365,0,new int[]{0x9f03060a,0x6a04070e,0x00030a12},
                new float[]{0,.34f,1},Shader.TileMode.CLAMP));
            canvas.drawPaint(p);p.setShader(null);
        }
        @Override protected void onSizeChanged(int w,int h,int ow,int oh){target.set(0,0,w,h);}
        @Override protected void onDraw(Canvas c){c.drawBitmap(vignette,null,target,p);}
    }
    private final MainActivity h;
    private final FrameLayout feature;
    private LinearLayout rail;
    private RailView track;
    final ArrayList<FrameLayout> covers=new ArrayList<>();
    private ValueAnimator shift;
    private float visual=-1;
    private boolean previewing;
    // Size changes during a drag are transforms. The row itself only lays out on commit.
    private void blend(float pos){
        int lo=(int)Math.floor(pos),hi=(int)Math.ceil(pos);
        int left=Math.max(0,Math.min(prev,Math.min((int)visual,lo)));
        int right=Math.min(covers.size()-1,Math.max(prev,Math.max((int)Math.ceil(visual),hi)));
        int delta=big-small;
        for(int i=left;i<=right;i++){
            View tile=covers.get(i);
            float weight=Math.max(0,1-Math.abs(pos-i));
            float scale=(small+weight*delta)/(i==prev?big:small);
            float before=Math.min(1,Math.max(0,i-pos));
            tile.setTranslationX((before-(i>prev?1f:0f))*delta);
            tile.setScaleX(scale);tile.setScaleY(scale);
        }
        visual=pos;
        float proximity=Math.max(0,1-Math.abs(pos-prev));
        focusRing.setAlpha(proximity);caption.setAlpha(Math.max(0,3*proximity-2));
        syncRing();
    }
    private void animateToSelection(){
        float start=visual;
        if(Math.abs(start-prev)<.001f){blend(prev);return;}
        shift=ValueAnimator.ofFloat(start,prev);
        shift.setInterpolator(new android.view.animation.DecelerateInterpolator(1.7f));
        shift.setDuration(Math.min(235,125+Math.round(72*Math.abs(start-prev))));
        shift.addUpdateListener(v->blend((float)v.getAnimatedValue()));
        shift.start();
    }
    private float unit;
    private int w,ht,edge,small,big,gap,prev=-1;
    private boolean pending=true;
    private LinearLayout caption;
    private TextView currentLabel;
    private int drawToken,selectionRevision;
    private String gameAtSelection;
    private TextView play;
    ImageView profileButton;
    void finishArrival(){
        if(profileButton!=null)profileButton.setAlpha(1f);
        if(h.atHome()&&!isInTouchMode()&&hasRail())covers.get(prev).requestFocus();
    }
    StationHome(MainActivity a){
        super(a);h=a;feature=new FrameLayout(a);
        setClipToPadding(false);setClipChildren(true);
    }
    private int u(float value){return Math.round(unit*value);}
    @Override protected void onSizeChanged(int width,int height,int oldW,int oldH){
        if(width<=0||height<=0){pending=true;return;}
        w=width;ht=height;unit=Math.max(.08f,Math.min(ht/450f,w/756f));
        edge=Math.max(u(30),Math.round(w*.054f));
        small=u(52);big=u(85);gap=u(9);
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
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX,size*unit*(h.option(TV)==1?1.09f:1f));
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
        bg.addState(new int[]{android.R.attr.state_focused},shape(fill==0?0x26222b35:fill,WHITE,radius));
        bg.addState(new int[]{android.R.attr.state_hovered},shape(fill==WHITE?0xffcaebff:0x4c8facc5,0,radius));
        bg.addState(new int[]{},shape(fill,edgeColor,radius));v.setBackground(bg);
        v.setOnClickListener(view->{h.tone(h.click);run.run();});
    }
    private ImageView icon(ViewGroup parent,int id,String label,int x,int y,int side,int glyph,boolean circle,Runnable run){
        ImageView v=pic(id,0);int d=(side-glyph)/2;
        v.setPadding(d,d,d,d);
        interactive(v,label,circle?0x5830343a:0,circle?0x35ffffff:0,side/2,run);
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
    private TextView clock,battery;
    private final Runnable tick=this::updateTime;
    private void updateTime(){
        removeCallbacks(tick);
        if(clock==null||!isShown()||getWindowVisibility()!=VISIBLE)return;
        long now=System.currentTimeMillis();
        clock.setText(android.text.format.DateFormat.format("HH:mm",now));
        if(battery!=null){
            android.os.BatteryManager manager=h.getSystemService(android.os.BatteryManager.class);
            int value=manager==null?-1:manager.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
            battery.setText(value>=0&&value<=100?value+"%":"");
        }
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
        int y=u(7),bar=u(41);
        int x=edge-u(11);
        int[] widths={70,108,88};
        String[] items={"Jogos","Biblioteca","Explorar"};
        for(int n=0;n<items.length;n++){
            int i=n,bw=u(widths[n]);
            TextView t=text(items[i],17.5f,i==h.page?WHITE:0xbde0e6f1,false);
            t.setGravity(Gravity.CENTER);t.setShadowLayer(u(6),0,u(1),0xb0000000);
            interactive(t,items[i],0,0,u(18),()->h.tab(i));t.setSelected(i==h.page);
            put(this,t,x,y,bw,bar);
            x+=bw+u(3);
        }
        TextView center=text("Central",17.5f,h.ambience.accent,false);
        center.setGravity(Gravity.CENTER);
        interactive(center,"Central",0,0,u(18),()->h.central(0));put(this,center,x,y,u(80),bar);
        int right=w-edge;
        clock=text("",16.5f,WHITE,false);
        clock.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);
        battery=null;
        if(right-x>u(278)){
            battery=text("",12.8f,PALE,false);battery.setGravity(Gravity.CENTER);
            put(this,battery,right-u(256),y,u(58),bar);
        }
        updateTime();
        put(this,clock,right-u(56),y,u(56),bar);
        ImageView portrait=icon(this,R.drawable.card8,"Perfil local",right-u(99),y+u(8),u(25),u(25),true,h::profileMenu);
        profileButton=portrait;
        if(h.arrival!=null)portrait.setAlpha(0f);
        Portrait.show(portrait,h.players.icon(h.players.active));
        portrait.setContentDescription("Perfil local · "+h.players.name(h.players.active));
        portrait.setScaleType(ImageView.ScaleType.CENTER_CROP);
        portrait.setClipToOutline(true);
        icon(this,R.drawable.ic_gear,"Configurações",right-u(152),y,bar,u(20),false,h::settings);
        icon(this,R.drawable.ic_search,"Pesquisar jogos",right-u(194),y,bar,u(20),false,()->h.lookup(false));
    }
    boolean hasRail(){return track!=null&&!pending&&prev>=0&&prev<covers.size();}
    boolean railBusy(){return track!=null&&(track.moving()||(shift!=null&&shift.isRunning()));}
    Tool selectedTool(){return hasRail()?Rail.tool(prev,h.games.size()):null;}
    // A file picker can request a specific game before the next scan completes.
    Tool shortcutForScan(){return h.selected.equals(gameAtSelection)?selectedTool():null;}
    void refresh(){refresh(null);}
    void refresh(Tool shortcut){
        if(w<=0){pending=true;return;}
        if(shift!=null)shift.cancel();
        previewing=false;visual=-1;
        if(track!=null)track.dispose();
        boolean tv=h.option(TV)==1;
        edge=Math.max(u(tv?42:30),Math.round(w*(tv?.069f:.054f)));
        small=u(tv?61:52);big=u(tv?96:85);gap=u(tv?12:9);
        feature.animate().cancel();
        feature.removeAllViews();caption=null;currentLabel=null;focusRing=null;
        onlineShelf=null;pending=false;drawToken++;removeAllViews();covers.clear();rail=null;track=null;prev=-1;play=null;
        if(h.page!=2)sheet=null;
        if(h.page!=0){
            View tint=new View(h);
            tint.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xe7141f31,0xdb091222,0xf3060b14}));
            put(this,tint,0,0,-1,-1);
        }
        top();
        if(h.page==0){
            if(!h.loaded){
                TextView status=text("Carregando sua biblioteca…",15,PALE,false);
                status.setGravity(Gravity.CENTER);put(this,status,0,ht/2-u(20),w,u(40));
            }else{
                buildRail();put(this,feature,0,0,-1,-1);feature.setClickable(false);
                if(shortcut==null)updateSelection(false);
                else showSelection(Rail.position(shortcut,h.games.size()),false);
            }
        }else{shelf();bottom();}
    }
    private void bottom(){
        int y=ht-u(44),hh=u(40);
        TextView quick=text("Menu rápido",12.6f,WHITE,false);
        glyph(quick,R.drawable.ic_brand,19,WHITE);quick.setGravity(Gravity.CENTER);
        interactive(quick,"Menu rápido",0,0,u(13),h::quick);
        put(this,quick,edge-u(6),y,u(119),hh);
        if(h.option(TIPS)==1){
            String label=h.page==1&&h.libraryFilter==4?"Escolha um jogo para baixar ou jogar":h.page==2?"Versões Android   ·   Preços e requisitos na loja":"Selecione uma capa para abrir";
            if(h.padMode)label=h.option(SWAP)==0?"Direcional   Navegar      A   Selecionar      B   Voltar":"Direcional   Navegar      B   Selecionar      A   Voltar";
            else if(h.keyMode)label="← →   Navegar      Enter   Selecionar      Esc   Voltar";
            put(this,text(label,11.6f,PALE,false),edge+u(140),y,w-2*edge-u(343),hh);
        }
        boolean files=h.libraryFilter==3&&h.page==1||h.page==2;
        String addLabel=files?"Explorar arquivos":"Adicionar jogo";
        TextView add=text(addLabel,12.5f,WHITE,false);
        glyph(add,R.drawable.ic_add,16,WHITE);
        interactive(add,addLabel,0,0,u(10),files?h.imports::browse:h::choose);add.setGravity(Gravity.CENTER);
        put(this,add,w-edge-u(197),y,u(150),hh);
        boolean silent=h.option(MUTE)==1||h.option(LEVEL)==0;
        icon(this,silent?R.drawable.ic_muted:R.drawable.ic_volume,silent?"Ativar som":"Silenciar",
            w-edge-u(34),y,hh,u(18),false,h::toggleSound);
    }
    private FrameLayout tile(final Entry e,int side,boolean shelf){
        FrameLayout cell=new FrameLayout(h);
        cell.setFocusable(true);cell.setSoundEffectsEnabled(false);
        cell.setContentDescription(e.title);cell.setClipToOutline(true);
        cell.setBackground(shape(0xff18283c,0,Math.round(side*.16f)));
        cell.addView(new GameCover(h,e),new FrameLayout.LayoutParams(-1,-1));
        if(!shelf&&MainActivity.downloaded(e.id)){
            boolean ps2=e.id.startsWith("@file.ps2.");
            TextView format=text(ps2?"PS2":"PSP",9.4f,WHITE,true);
            format.setGravity(Gravity.CENTER);
            format.setBackground(shape(0xeb0d1b2e,0x66d8edff,u(5)));
            put(cell,format,u(4),side-u(20),Math.min(side-u(8),u(32)),u(16));
        }
        String pairBadge=PairMenu.badge(h,e);
        if(shelf&&!pairBadge.isEmpty()){
            TextView mark=text(pairBadge,10.5f,0xffadf6ff,true);
            mark.setGravity(Gravity.CENTER);mark.setBackground(shape(0xee0b233c,0x65a0ffff,u(10)));
            put(cell,mark,u(5),u(5),Math.min(u(83),side-u(10)),u(22));
        }
        if(shelf&&!h.access.limited()){
            int cw=Math.min(u(52),side/2);
            TextView edit=button(cell,"Foto",side-cw-u(6),side-u(31),cw,u(25),11.5f,false,()->h.imports.design(e));
            edit.setBackground(shape(0xdf071321,0x66ffffff,u(14)));
            edit.setContentDescription("Foto de "+e.title);
        }
        StateListDrawable press=new StateListDrawable();
        press.addState(new int[]{android.R.attr.state_pressed},shape(0x38ffffff,WHITE,side/6));
        if(shelf)press.addState(new int[]{android.R.attr.state_focused},shape(0,WHITE,side/6));
        press.addState(new int[]{android.R.attr.state_hovered},shape(0x1fffffff,WHITE,side/6));
        cell.setForeground(press);
        cell.setOnClickListener(v->{
            if(shelf){h.prefs.edit().putString("last",e.id).apply();h.selected=e.id;h.tone(h.openSound);h.tab(0);}
            else if(!onTool()&&e.id.equals(h.selected)){h.launch(e);}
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
                v.postDelayed(()->{if(v.isAttachedToWindow()&&v.isHovered()&&h.atHome()&&(onTool()||!h.selected.equals(e.id)))h.select(e);},new int[]{240,0,500}[h.option(DWELL)]);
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
                edgePaint.setStrokeWidth(Math.max(1.5f,unit*1.35f));
                edgePaint.setColor(h.option(THEME)==0?0xffeffbff:h.ambience.accent);
                if(h.option(FOCUS)==1)edgePaint.setShadowLayer(u(7),0,0,0xbad5f5ff);
                c.drawRoundRect(bounds,u(17),u(17),edgePaint);
                if(h.option(FOCUS)==1)edgePaint.setShadowLayer(u(3),0,0,0xcce1f5ff);
                c.drawRoundRect(bounds,u(17),u(17),edgePaint);
            }
        };
        ring.setLayerType(LAYER_TYPE_SOFTWARE,null);
        ring.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        return ring;
    }
    private String label(Tool tool){
        switch(tool){
            case STORE:return "Explorar jogos";
            case WELCOME:return "Boas-vindas";
            case LIBRARY:return "Biblioteca de jogos";
            case FAVORITES:return "Favoritos";
            case ADD:return "Adicionar jogo";
            case ACCESSORIES:return "Acessórios";
            case SOUND:return "Som";
            default:return "Pesquisar jogos";
        }
    }
    private void open(Tool tool){
        switch(tool){
            case STORE:h.tab(2);break;
            case WELCOME:if(h.games.isEmpty())h.choose();else h.quick();break;
            case LIBRARY:h.libraryFilter=0;h.tab(1);break;
            case FAVORITES:h.libraryFilter=1;h.tab(1);break;
            case ADD:h.choose();break;
            case ACCESSORIES:h.settings();break;
            case SOUND:h.openSettings("","",3);break;
            default:h.lookup(false);
        }
    }
    private FrameLayout shortcut(Tool tool,int at){
        FrameLayout cell=new FrameLayout(h);
        interactive(cell,label(tool),0xff151b28,0,u(9),()->open(tool));
        cell.setBackground(shape(0xff151b28,0,u(9)));
        cell.setClipToOutline(true);
        cell.addView(new StationTile(h,tool),new FrameLayout.LayoutParams(-1,-1));
        StateListDrawable active=new StateListDrawable();
        active.addState(new int[]{android.R.attr.state_pressed},shape(0x4cffffff,WHITE,u(9)));

        active.addState(new int[]{android.R.attr.state_hovered},shape(0x26ffffff,WHITE,u(9)));
        cell.setForeground(active);
        cell.setOnHoverListener((v,event)->{
            if(event.getAction()==MotionEvent.ACTION_HOVER_ENTER&&event.isFromSource(InputDevice.SOURCE_MOUSE)&&h.option(HOVER)==1)
                v.postDelayed(()->{if(v.isAttachedToWindow()&&v.isHovered()&&h.atHome()&&prev!=at)choose(at);},new int[]{240,0,500}[h.option(DWELL)]);
            return false;
        });
        return cell;
    }
    private void buildRail(){
        rail=new LinearLayout(h);rail.setOrientation(LinearLayout.HORIZONTAL);
        rail.setGravity(Gravity.TOP);rail.setClipChildren(false);rail.setClipToPadding(false);
        int left=edge+u(34)-small-gap-u(7);
        // Pad to the same anchor even on the final card.
        rail.setPadding(u(7),u(10),Math.max(0,w-edge-u(34)-big),u(10));
        rail.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        track=new RailView(h,small+gap,new RailView.Host(){
            public int selection(){return prev;}
            public int count(){return covers.size();}
            public boolean reduced(){return h.option(REDUCE)!=0||!ValueAnimator.areAnimatorsEnabled();}
            public void preview(float at){
                if(!h.atHome()||prev<0)return;
                if(!previewing){if(shift!=null)shift.cancel();previewing=true;}
                blend(at);
            }
            public void resetPreview(){
                if(previewing){previewing=false;animateToSelection();}
            }
            public void settle(int index){
                if(h.atHome()&&!pending){
                    if(h.option(HAPTICS)==1)performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    choose(index);
                }
                else if(track!=null&&prev>=0)track.align(prev,false);
            }
        });
        track.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        track.setHorizontalScrollBarEnabled(false);track.setOverScrollMode(OVER_SCROLL_NEVER);
        track.setFocusable(false);track.setClipChildren(false);
        track.addView(rail,new HorizontalScrollView.LayoutParams(-2,-1));
        put(this,track,left,u(49),w-left,big+u(22));
        for(int at=0;at<Rail.size(h.games.size());at++){
            int game=Rail.game(at,h.games.size());
            FrameLayout cell=game<0?shortcut(Rail.tool(at,h.games.size()),at):tile(h.games.get(game),small,false);
            final int index=at;
            cell.setOnFocusChangeListener((v,focused)->{
                if(focused&&h.atHome()&&prev>=0&&prev!=index&&index<covers.size()&&covers.get(index)==v)choose(index);
            });
            covers.add(cell);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(small,small);
            if(at+1<Rail.size(h.games.size()))lp.rightMargin=gap;
            rail.addView(cell,lp);
        }
        focusRing=makeRing();focusRing.setVisibility(INVISIBLE);
        focusRing.setPivotX(0);focusRing.setPivotY(0);
        put(this,focusRing,0,0,big+2*u(15),big+2*u(15));
        caption=new LinearLayout(h);caption.setVisibility(INVISIBLE);caption.setGravity(Gravity.CENTER_VERTICAL);
        TextView tag=text("ANDROID",7.4f,WHITE,true);
        tag.setGravity(Gravity.CENTER);tag.setTextColor(INK);tag.setBackground(shape(0xfff1f4f8,0,u(2)));
        caption.addView(tag,new LinearLayout.LayoutParams(u(43),u(13)));
        currentLabel=text("",13.5f,WHITE,false);
        currentLabel.setPadding(u(8),0,0,0);
        currentLabel.setShadowLayer(u(4),0,1,0xff000000);
        caption.addView(currentLabel,new LinearLayout.LayoutParams(0,-1,1f));
        put(this,caption,0,u(113),u(312),u(29));
        track.setOnScrollChangeListener((view,x,y,ox,oy)->syncRing());
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        super.onLayout(changed,l,t,r,b);
        if(track!=null&&focusRing!=null)syncRing();
    }
    private void syncRing(){
        if(prev<0||prev>=covers.size()||track==null)return;
        View v=covers.get(prev);
        // The rail can translate, scale and scroll simultaneously. Derive both axes
        // from the visible tile on every frame, including an interrupted swipe.
        if(v.getWidth()==0||focusRing.getWidth()==0)return;
        float tileX=track.getX()+rail.getX()+v.getX()-track.getScrollX();
        float tileY=track.getY()+rail.getY()+v.getY()-track.getScrollY();
        float size=v.getWidth()*v.getScaleX(), margin=u(15);
        float ratio=(size+2*margin)/focusRing.getWidth();
        focusRing.setScaleX(ratio);focusRing.setScaleY(ratio);
        focusRing.setX(tileX-margin);focusRing.setY(tileY-margin);
        int right=Math.round(tileX+size);
        focusRing.setVisibility(tileX>=track.getLeft()&&right<=track.getRight()?VISIBLE:INVISIBLE);
        caption.setY(tileY+small+u(2));
        caption.setX(right+u(12));
        int available=w-edge-right-u(12);
        if(available>=u(110)){
            int width=Math.min(available,u(312));
            if(width!=caption.getLayoutParams().width&&!isInLayout()&&!track.moving()){
                caption.getLayoutParams().width=width;caption.requestLayout();
            }
            caption.setVisibility(VISIBLE);
        }else caption.setVisibility(INVISIBLE);
    }
    boolean ringAligned(){
        if(prev<0||prev>=covers.size()||focusRing==null||!focusRing.isShown()||focusRing.getAlpha()<.99f)return false;
        int[] ring=new int[2],tile=new int[2];View view=covers.get(prev);
        view.getLocationInWindow(tile);focusRing.getLocationInWindow(ring);
        int margin=u(15);
        return Math.abs(tile[0]-ring[0]-margin)<=1&&Math.abs(tile[1]-ring[1]-margin)<=1&&
            Math.abs(focusRing.getWidth()*focusRing.getScaleX()-view.getWidth()-2*margin)<=1&&
            Math.abs(focusRing.getHeight()*focusRing.getScaleY()-view.getHeight()-2*margin)<=1;
    }
    boolean railSettled(){
        // A ring can be aligned before the profile transition or a relayout finishes.
        return !pending&&isAttachedToWindow()&&isShown()&&getAlpha()>=.999f&&Math.abs(getScaleX()-1)<.001f&&
            Math.abs(getTranslationY())<.5f&&!isLayoutRequested()&&track!=null&&track.isLaidOut()&&
            !railBusy()&&
            track.getScrollX()==Rail.scroll(prev,small+gap)&&ringAligned();
    }
    boolean focusedOnGames(){return h.getCurrentFocus()==null||covers.contains(h.getCurrentFocus());}
    boolean onTool(){return prev>=0&&prev<covers.size()&&Rail.game(prev,h.games.size())<0;}
    boolean activateTool(){
        return h.atHome()&&onTool()&&covers.get(prev).performClick();
    }
    boolean advance(int delta){
        if(prev<0||!h.atHome()||covers.size()!=Rail.size(h.games.size()))return false;
        choose(Rail.advance(prev,delta,h.games.size()));return true;
    }
    private void choose(int at){
        if(at<0||at>=covers.size()||!h.atHome())return;
        int game=Rail.game(at,h.games.size());
        if(game>=0){h.select(h.games.get(game));return;}
        if(prev!=at)h.tone(h.move);
        showSelection(at,prev!=at);
    }
    void updateSelection(boolean animate){
        showSelection(Rail.position(h.games.indexOf(h.current())),animate);
    }
    private void showSelection(int at,boolean animate){
        if(pending||h.page!=0||rail==null||covers.size()!=Rail.size(h.games.size())||at<0||at>=covers.size())return;
        int game=Rail.game(at,h.games.size());
        Entry e=game<0?null:h.games.get(game);
        Tool tool=Rail.tool(at,h.games.size());
        if(shift!=null&&shift.isRunning())shift.cancel();
        previewing=false;
        int old=prev;prev=at;gameAtSelection=h.selected;
        boolean motion=animate&&h.option(REDUCE)==0&&ValueAnimator.areAnimatorsEnabled();
        for(int i=old<0?0:Math.min(old,at);i<=(old<0?covers.size()-1:Math.max(old,at));i++){
            FrameLayout cell=covers.get(i);
            boolean sel=i==at;
            cell.setSelected(sel);
            cell.setAlpha(sel?1f:.94f);
            cell.setScaleX(1);cell.setScaleY(1);cell.setTranslationX(0);
            cell.setPivotX(0);cell.setPivotY(0);setSide(cell,sel?big:small);
        }
        TextView tag=(TextView)caption.getChildAt(0);
        tag.setVisibility(e==null?GONE:VISIBLE);
        tag.setText(e!=null&&e.component==null?"ARQUIVO":"ANDROID");
        currentLabel.setPadding(e==null?0:u(8),0,0,0);
        currentLabel.setText(e==null?label(tool):e.title);
        if(motion&&old>=0&&visual>=0&&Math.abs(visual-at)<=w/(small+gap)+2){
            blend(visual);animateToSelection();
        }else{
            blend(at);
        }
        int token=drawToken,seq=++selectionRevision;
        // Start from the exact finger position, in the same frame as the size change.
        boolean laidOut=track.isLaidOut();
        if(laidOut)track.align(at,motion&&Math.abs(at-old)<=w/(small+gap)+2);
        covers.get(at).post(()->{
            if(token!=drawToken||seq!=selectionRevision||prev!=at||track==null)return;
            if(h.atHome()&&!isInTouchMode())covers.get(at).requestFocus();
            if(!laidOut)track.align(at,false);
            syncRing();
        });
        if(animate){
            // Keep a burst of input from decoding and inflating intermediate cards.
            postOnAnimation(()->{
                if(seq==selectionRevision&&token==drawToken&&prev==at)present(e,tool,motion);
            });
        }else present(e,tool,false);
    }
    private void present(Entry e,Tool tool,boolean motion){
        h.changeScene(e,motion);
        feature.animate().cancel();
        hero(e,tool);
        if(motion){
            feature.setAlpha(.36f);feature.setTranslationY(u(11));
            feature.animate().alpha(1).translationY(0).setDuration(240).start();
        }else{feature.setAlpha(1);feature.setTranslationY(0);}
    }
    private void setSide(FrameLayout cell,int side){
        ViewGroup.LayoutParams p=cell.getLayoutParams();
        if(p.width==side&&p.height==side)return;
        p.width=p.height=side;cell.setLayoutParams(p);
        ((GradientDrawable)cell.getBackground()).setCornerRadius(side*.16f);
    }
    private int stars(){
        int count=0;
        for(Entry e:h.games)if(h.flag("star.",e.id))count++;
        return count;
    }
    private String summary(Tool tool){
        switch(tool){
            case WELCOME:
                if(h.scanFailed)return "A busca foi interrompida. Atualize a biblioteca.";
                if(h.games.isEmpty())return "Adicione seu primeiro jogo ou explore o catálogo.";
                return h.games.size()==1?"Você tem um jogo na biblioteca.":"Você tem "+h.games.size()+" jogos na biblioteca.";
            case STORE:return "Descubra jogos para Android no Google Play.";
            case LIBRARY:return "Todos os seus jogos e arquivos em um só lugar.";
            case ADD:return "Escolha um app instalado ou importe um arquivo.";
            case FAVORITES:return stars()==0?"Use o coração para salvar seus jogos aqui.":stars()==1?"Um jogo favorito.":stars()+" jogos favoritos.";
            case ACCESSORIES:return "Ajuste seu controle, teclado e mouse.";
            case SOUND:return "Personalize o volume e os efeitos do menu.";
            default:return "Encontre um jogo na sua biblioteca.";
        }
    }
    private String primary(Tool t){
        switch(t){
            case WELCOME:return h.games.isEmpty()?"Adicionar jogo":"Menu rápido";
            case STORE:return "Explorar jogos";
            case SEARCH:return "Pesquisar";
            case ADD:return "Adicionar jogo";
            case ACCESSORIES:case SOUND:return "Configurar";
            default:return "Abrir";
        }
    }
    private void activityCard(String title,int icon,int x,int width,int tint,Runnable action){
        int y=ht-u(54);
        FrameLayout card=new FrameLayout(h);card.setClipToOutline(true);
        interactive(card,title,tint,0x26ffffff,u(8),action);
        put(feature,card,x,y,width,u(45));
        View glass=new View(h);glass.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0x295593c4,0x095b75a4,0x0610141a}));
        put(card,glass,0,0,-1,-1);
        ImageView glyph=pic(icon,WHITE);
        put(card,glyph,u(14),u(13),u(19),u(19));
        put(card,text(title,12.7f,WHITE,false),u(42),u(4),width-u(48),u(37));
    }
    private TextView preference;
    private Entry preferenceGame;
    void devices(){
        Entry e=preferenceGame;
        if(preference==null||e==null)return;
        boolean auto=h.input.connected&&!h.prefs.contains("input."+e.id);
        int[] badges={R.drawable.ic_phone,R.drawable.ic_pad,R.drawable.ic_keyboard,R.drawable.ic_mouse};
        int count=PadPair.live().size();
        preference.setText(count>=2?"2 controles":auto?"Controle":h.profileName(e));
        glyph(preference,badges[auto?1:h.profile(e)],16,WHITE);
        preference.setContentDescription(auto?"Controle conectado · Acessório preferido":"Acessório preferido");
    }
    private void hero(Entry e,Tool tool){
        preference=null;preferenceGame=e;
        feature.removeAllViews();
        int x=edge+u(34),base=ht-u(116);
        int side=u(40);
        boolean file=e!=null&&e.component==null, welcome=tool==Tool.WELCOME;
        boolean empty=welcome&&h.games.isEmpty();
        String title=e!=null?e.title:welcome?"Olá, "+h.players.name(h.players.active):label(tool);
        boolean downloaded=file&&MainActivity.downloaded(e.id);
        TextView marker=text(e!=null?(downloaded?(e.id.startsWith("@file.ps2.")?"BAIXADOS   /   PS2":"BAIXADOS   /   PSP"):file?"MINHA COLEÇÃO":"JOGOS   /   ANDROID"):"S T A T I O N     /     0 3",10.6f,0xffa5d9ff,true);
        marker.setLetterSpacing(.14f);
        put(feature,marker,x,base-u(142),u(299),u(23));
        TextView heading=text(title,40,WHITE,false);
        heading.setLetterSpacing(e==null?-.036f:-.02f);
        heading.setShadowLayer(u(8),0,u(2),0xc4000411);
        heading.setAutoSizeTextTypeUniformWithConfiguration(Math.max(1,u(16)),u(e==null?42:46),1,TypedValue.COMPLEX_UNIT_PX);
        heading.setGravity(Gravity.BOTTOM|Gravity.START);
        put(feature,heading,x-u(2),base-u(132),u(435),u(66));
        int metaY=base-u(54);
        if(e==null){
            TextView lead=text(summary(tool),14,0xffedf2f9,false);
            if(empty&&!h.scanFailed)lead.setContentDescription("Sua biblioteca está vazia. "+summary(tool));
            lead.setMaxLines(2);lead.setShadowLayer(u(6),0,1,0xd4000000);
            put(feature,lead,x,metaY-u(5),u(351),u(44));
        }else{
            TextView lead=text(downloaded?"Pronto para jogar":file?"Arquivo local":"Instalado",13.8f,WHITE,false);
            glyph(lead,file?R.drawable.ic_library:R.drawable.ic_check,16,WHITE);
            lead.setShadowLayer(u(4),0,1,Color.BLACK);
            put(feature,lead,x,metaY,u(143),u(32));
            if(h.journal.visits(e.id)>0&&h.journal.saving()){
                TextView history=text("≈ "+PlayRules.time(h.journal.time(e.id))+"   ·   Ver atividade",12.5f,h.ambience.accent,false);
                interactive(history,"Ver estatísticas",0,0,u(9),()->h.central(3));
                put(feature,history,x+u(145),metaY,u(220),u(32));
            }
        }
        play=button(feature,e==null?primary(tool):"Jogar",x,base,u(151),side,14.2f,true,
            ()->{if(e==null)open(tool);else h.launch(e);});
        play.setTypeface(h.regular);
        if(e!=null)play.setOnClickListener(v->{if(e==h.current()&&!onTool())h.launch(e);});
        if(e!=null){
            icon(feature,R.drawable.ic_dots,"Opções do jogo",x+u(161),base,side,u(21),true,()->h.gameOptions(e));
            boolean liked=h.flag("star.",e.id);
            icon(feature,liked?R.drawable.ic_heart_on:R.drawable.ic_heart,liked?"Desfavoritar":"Favoritar",
                x+u(211),base,side,u(18),true,()->h.favorite(e));
            int right=w-x-u(97);
            if(PairMenu.supports(e)&&right>x+u(351))button(feature,"Dupla",x+u(262),base,u(82),side,13,false,()->new PairMenu(h,e).show());
            preference=text("",12.5f,WHITE,false);
            preference.setGravity(Gravity.CENTER);
            preference.setPadding(u(8),0,u(8),0);
            interactive(preference,"Acessório preferido",0xac10151c,0x26ffffff,u(5),()->h.profileDialog(e));
            put(feature,preference,right,base+u(3),u(97),u(34));devices();
        }else{
            icon(feature,R.drawable.ic_refresh,"Atualizar jogos",x+u(161),base,side,u(20),true,h::scan);
            icon(feature,R.drawable.ic_dots,"Mais opções",x+u(211),base,side,u(21),true,h::profileMenu);
        }
        int span=w-2*x,g=u(9),cw=(span-3*g)/4;
        activityCard("Menu rápido",R.drawable.ic_brand,x,cw,0xb525364d,h::quick);
        if(e!=null)activityCard("Capa e fundo",R.drawable.ic_display,x+cw+g,cw,0xed191f28,()->h.imports.design(e));
        else activityCard("Explorar jogos",R.drawable.ic_bag,x+cw+g,cw,0xb72f598c,()->h.tab(2));
        if(e!=null)activityCard(h.flag("pin.",e.id)?"Desafixar":"Fixar no início",R.drawable.ic_tune,x+2*(cw+g),cw,0xb52b3547,()->{
            h.prefs.edit().putBoolean("pin."+e.id,!h.flag("pin.",e.id)).apply();h.filter();h.render();
        });
        else activityCard("Central",R.drawable.ic_tune,x+2*(cw+g),cw,0xb52b3547,()->h.central(0));
        if(e!=null)activityCard("Adicionar jogo",R.drawable.ic_add,x+3*(cw+g),cw,0xed18212c,h::choose);
        else activityCard("Biblioteca",R.drawable.ic_library,x+3*(cw+g),cw,0xb8283443,()->open(Tool.LIBRARY));
    }
    private void filter(String name,int x,int y,int width,boolean active,Runnable open){
        TextView title=text(name,12.4f,active?WHITE:0xffbec2cc,false);
        title.setGravity(Gravity.CENTER);title.setSelected(active);
        interactive(title,name,active?0x1affffff:0,active?0xc5ffffff:0,u(5),open);
        put(this,title,x,y+u(2),width,u(35));
    }
    private void storeCard(FrameLayout strip,int x,int width,int slot){
        boolean ps2=slot==2,tiles=slot==1;
        boolean ready=ps2?h.psp.marsReady():tiles?h.psp.puzzleReady():h.psp.webReady();
        String name=ps2?MarsGame.TITLE:tiles?PuzzleGame.TITLE:WebFest.TITLE;
        FrameLayout tile=new FrameLayout(h);
        tile.setBackground(shape(0xff101d35,0,u(12)));tile.setClipToOutline(true);
        put(strip,tile,x,0,width,u(166));
        ImageView art=new ImageView(h);
        int pixels=Math.min(980,width),height=Math.max(1,Math.round(pixels*u(166)/(float)width));
        art.setImageBitmap((ps2||tiles)?CardArt.draw(pixels,height,false,ps2):TunnelArt.draw(pixels,height,false));
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        put(tile,art,0,0,-1,-1);
        View fade=new View(h);
        fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xb3041120,0x82041224,0x00051128}));
        put(tile,fade,0,0,-1,-1);
        int left=u(17);
        put(tile,text(ps2?"PS2   /   TESTE":"PSP   /   GRÁTIS",12,ps2?0xff92f9cc:0xff82ebff,true),left,u(13),width-left,u(19));
        put(tile,text(name,22,WHITE,true),left,u(35),width-left,u(33));
        String state=ready?"Offline":ps2?"3,30 MB":tiles?"144 KiB":"640 KiB";
        put(tile,text((ps2?"Português":tiles?"Quebra-cabeça":"20 fases")+"   •   "+state,12,WHITE,false),left,u(69),width-left,u(20));
        TextView action=button(tile,ready?"Jogar":"Instalar",left,u(105),u(141),u(43),15,true,ps2?h.psp::mars:tiles?h.psp::puzzle:h.psp::web);
        glyph(action,ready?R.drawable.ic_play:R.drawable.ic_download,17,INK);
        action.setPadding(u(23),0,u(23),0);
        action.setContentDescription((ready?"Jogar ":"Instalar ")+name);
    }
    private void discs(LinearLayout items,boolean ps2Only){
        int width=w-edge*2,gutter=u(9),tileW=(width-2*gutter)/3;
        int index=0;
        FrameLayout strip=null;
        for(DiscCatalog game:DiscCatalog.values()){
            if(ps2Only==game.psp)continue;
            int slot=index++%3;
            if(slot==0){
                strip=new FrameLayout(h);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,u(137));
                lp.bottomMargin=u(8);items.addView(strip,lp);
            }
            FrameLayout tile=new FrameLayout(h);
            tile.setBackground(shape(0xff101a2a,0,u(11)));tile.setClipToOutline(true);
            put(strip,tile,slot*(tileW+gutter),0,tileW,u(137));
            ImageView art=new ImageView(h);
            int pixels=Math.max(1,Math.min(tileW,720));
            art.setImageBitmap(DiscArt.draw(game,pixels,Math.max(1,Math.round(pixels*u(137)/(float)tileW)),true));
            art.setScaleType(ImageView.ScaleType.FIT_XY);put(tile,art,0,0,-1,-1);
            View shade=new View(h);
            shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xe4071021,0x78071222,0x00000000}));
            put(tile,shade,0,0,-1,-1);
            boolean ready=h.psp.ready(game);
            int pad=u(13);
            String state=ready?"Na biblioteca":game.size==0?"Importação":Math.round(game.size/1048576f)+" MB";
            put(tile,text((game.psp?"PSP":game==DiscCatalog.RACING?"PS2 · Adaptado":"PS2 beta")+"   /   "+state,12,game.color,true),pad,u(7),tileW-pad,u(21));
            TextView title=text(game.title,game==DiscCatalog.INFINITE?16:18,WHITE,true);
            title.setAutoSizeTextTypeUniformWithConfiguration(Math.max(1,u(11)),Math.max(2,u(18)),1,TypedValue.COMPLEX_UNIT_PX);
            put(tile,title,pad,u(29),tileW-2*pad,u(26));
            put(tile,text(game.genre,12,PALE,false),pad,u(54),tileW-u(58),u(19));
            String label=ready?"Jogar":game.upload==0?"ISO ou RAR":"Instalar";
            TextView action=button(tile,label,pad,u(82),u(127),u(42),13,true,()->h.psp.select(game));
            action.setContentDescription(label+" "+game.title);
            if(game.upload>0){
                glyph(action,ready?R.drawable.ic_play:R.drawable.ic_download,16,INK);
                action.setPadding(u(17),0,u(17),0);
            }
            tile.setOnClickListener(v->action.performClick());
        }
    }
    private void pilot(LinearLayout items,boolean ps2){
        TextView downloads=text("Downloads    ›    Catálogo Station",15,WHITE,true);
        downloads.setGravity(Gravity.CENTER_VERTICAL);downloads.setPadding(u(16),0,0,0);
        interactive(downloads,"Downloads",0xff193653,0x4444bdff,u(10),()->h.central(9));
        LinearLayout.LayoutParams first=new LinearLayout.LayoutParams(-1,u(46));first.bottomMargin=u(10);items.addView(downloads,first);
        if(h.room.catalog.allowed())online(items,ps2?"PS2":"PSP");
        discs(items,ps2);
        int width=w-edge*2,half=(width-u(10))/2;
        boolean demo=h.psp.demoReady();
        FrameLayout strip=new FrameLayout(h);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,u(166));lp.bottomMargin=u(8);items.addView(strip,lp);
        if(ps2)storeCard(strip,0,width,2);
        else{storeCard(strip,0,half,0);storeCard(strip,width-half,half,1);}
        FrameLayout tools=new FrameLayout(h);
        tools.setBackground(shape(0x382b354e,0x31c7d2ef,u(9)));
        lp=new LinearLayout.LayoutParams(-1,u(60));lp.bottomMargin=u(9);items.addView(tools,lp);
        int x=width-u(300);
        put(tools,text("Meus discos",15,WHITE,true),u(14),u(6),x-u(17),u(25));
        put(tools,text(ps2?"PS2 beta":"PSP integrado",12,PALE,false),u(14),u(30),x-u(16),u(22));
        if(!ps2)button(tools,"ISO ou CSO · PSP",x,u(9),u(164),u(42),13,false,h.imports::psp);
        else button(tools,"ISO/RAR · PS2",x,u(9),u(131),u(42),13,false,h.imports::ps2);
        button(tools,"Opções",x+u(186),u(9),u(95),u(42),13,false,h.psp::options);
        if(ps2)return;
        FrameLayout sample=new FrameLayout(h);
        sample.setBackground(shape(0xff251322,0,u(9)));sample.setClipToOutline(true);
        lp=new LinearLayout.LayoutParams(-1,u(66));lp.bottomMargin=u(8);items.addView(sample,lp);
        put(sample,new PspLandscape(h),0,0,-1,-1);
        put(sample,text(PspRules.DEMO_NAME+"   •   Demo",15,WHITE,true),u(17),u(8),width-u(203),u(25));
        put(sample,text("BATTLE OF ATTICA    •    "+(demo?"Disponível offline":"169 MB    •    PlayDreamCreate"),12,0xffffe7d3,false),u(17),u(33),width-u(203),u(22));
        button(sample,demo?"Jogar demo":"Instalar demo",width-u(171),u(12),u(158),u(42),13,false,h.psp::demo);
        disc(items,width,PspDisc.CHAINS,PspRules.DEMO_NAME);
        disc(items,width,PspRules.GAME,PspRules.TITLE);
    }
    private void disc(LinearLayout items,int width,String id,String title){
        Entry e=h.byId(id);
        FrameLayout row=new FrameLayout(h);
        row.setBackground(shape(0x2524354b,0x1dbed5ed,u(9)));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,u(58));lp.bottomMargin=u(8);
        items.addView(row,lp);
        put(row,text(title,15,WHITE,true),u(17),u(6),width-u(203),u(25));
        put(row,text(e==null?"Versão completa    •    Requer sua cópia":"Disco vinculado    •    PSP",12,PALE,false),
            u(17),u(29),width-u(202),u(22));
        button(row,e==null?"Usar arquivo local":"Jogar",width-u(171),u(8),u(158),u(42),13,false,
            e==null?h.imports::psp:()->h.launch(e));
    }
    private static final String[] GROUPS={"Em alta","Seleção","PSP","PS2","PS3","PS4","Livres"};
    private Bitmap sheet;
    private void details(String[] game){
        Entry found=h.byId(game[1]);
        if(found!=null){h.launch(found);return;}
        ConsoleMenu dialog=new ConsoleMenu(h);
        dialog.heading(game[0]);
        TextView about=text(game[2]+"  ·  Android",13,0xffa6d6ff,true);
        dialog.body.addView(about);
        TextView note=text("Consulte preço, espaço, controles compatíveis e classificação no Google Play. Ao voltar, a Station procura o jogo instalado.",13,WHITE,false);
        note.setSingleLine(false);note.setMaxLines(5);note.setPadding(0,u(10),0,u(15));
        dialog.body.addView(note);
        h.action(dialog.body,"Abrir no Google Play",true,()->{dialog.dialog.dismiss();h.store(game[1]);});
        h.action(dialog.body,"Voltar",false,dialog::back);
        dialog.show(false);
    }
    private void discovery(LinearLayout parent,boolean hot){
        if(sheet==null)sheet=BitmapFactory.decodeResource(getResources(),R.drawable.tiles);
        int start=hot?0:6,end=hot?6:LibraryRules.DISCOVER.length;
        int span=w-2*edge,columns=hot?3:4,gap=u(10),cell=(span-(columns-1)*gap)/columns;
        int height=hot?u(119):u(128);
        if(hot){
            TextView label=text("Brasil   /   Destaques de downloads e receita    ·    29 dez 2026",12.4f,PALE,false);
            parent.addView(label,new LinearLayout.LayoutParams(-1,u(25)));
        }
        LinearLayout row=null;
        for(int i=start;i<end;i++){
            if((i-start)%columns==0){row=new LinearLayout(h);parent.addView(row);}
            String[] game=LibraryRules.DISCOVER[i];
            int n=Integer.parseInt(game[3]);
            FrameLayout box=new FrameLayout(h);box.setClipToOutline(true);
            interactive(box,game[0]+" · "+game[2],0xff131a26,0x55ffffff,u(10),()->details(game));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(cell,height);
            lp.rightMargin=gap;lp.bottomMargin=gap;row.addView(box,lp);
            View art=new View(h){
                final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
                final Rect source=new Rect(),dest=new Rect();
                @Override protected void onSizeChanged(int width,int hh,int old,int oh){
                    int side=sheet.getWidth()/4,sz=side-8;
                    float scale=sz/(float)Math.max(width,hh);
                    int x=(n%4)*side+side/2,y=(n/4)*side+side/2;
                    int sw=Math.round(width*scale/2),sh=Math.round(hh*scale/2);
                    source.set(x-sw,y-sh,x+sw,y+sh);dest.set(0,0,width,hh);
                }
                @Override protected void onDraw(Canvas c){c.drawBitmap(sheet,source,dest,paint);}
            };
            put(box,art,0,0,-1,-1);
            View tint=new View(h);
            tint.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x03060a13,0x18060a13,0xbd060a13,0xfc060a13}));
            put(box,tint,0,0,-1,-1);
            TextView title=text(game[0],hot?18:15,WHITE,true);
            title.setAutoSizeTextTypeUniformWithConfiguration(u(10),u(hot?18:15),1,TypedValue.COMPLEX_UNIT_PX);
            put(box,title,u(11),height-u(51),cell-u(23),u(26));
            String action=h.byId(game[1])!=null?"Jogar":"Google Play";
            put(box,text(game[2]+"   ·   "+action,10.4f,PALE,false),u(11),height-u(26),cell-u(18),u(21));
            if(h.option(REDUCE)==0){box.setAlpha(.2f);box.setTranslationY(u(7));box.animate().alpha(1).translationY(0).setDuration(220).setStartDelay((i-start)*23L).start();}
        }
    }
    private LinearLayout onlineShelf;
    private int onlinePage;
    private String platform="";
    private void online(LinearLayout items,String system){
        onlineShelf=new LinearLayout(h);
        onlineShelf.setOrientation(LinearLayout.VERTICAL);
        items.addView(onlineShelf,new LinearLayout.LayoutParams(-1,-2));
        platform=system;onlinePage=0;
        updateCatalog();
    }
    void refreshDownloads(){
        for(FrameLayout tile:covers){
            if(tile.getChildCount()>0&&tile.getChildAt(0) instanceof GameCover)
                ((GameCover)tile.getChildAt(0)).refreshDownload();
        }
    }
    void updateCatalog(){
        if(onlineShelf==null)return;
        StationCatalog catalog=h.room.catalog;
        View focus=onlineShelf.findFocus();
        Object selected=focus==null?null:focus.getTag();
        onlineShelf.removeAllViews();
        if(!catalog.allowed())return;
        boolean full=h.page==1&&h.libraryFilter==4;
        int width=w-2*edge;
        ArrayList<StationCatalog.Item> list=new ArrayList<>();
        for(StationCatalog.Item t:catalog.items()){
            if(!platform.isEmpty()&&!platform.equals(t.platform))continue;
            if(full||!catalog.installed(t))list.add(t);
        }
        FrameLayout head=new FrameLayout(h);
        onlineShelf.addView(head,new LinearLayout.LayoutParams(-1,u(44)));
        String label=full?"Catálogo online":platform.isEmpty()?"Disponíveis para baixar":"Disponíveis para "+platform;
        put(head,text(label,16,WHITE,true),u(3),0,u(212),u(38));
        String status=catalog.unavailable()?catalog.status():list.isEmpty()?"Nenhum novo jogo":list.size()==1?"1 jogo":list.size()+" jogos";
        put(head,text(status,12,SKY,false),u(218),0,width-u(462),u(38));
        TextView search=button(head,"Pesquisar",width-u(222),0,u(104),u(34),12,false,()->h.lookup(false));
        search.setTag("search");
        TextView more=button(head,full?"Downloads":"Ver todos",width-u(111),0,u(108),u(34),12,true,()->{
            if(full){h.central(9);return;}
            h.folder=0;h.libraryFilter=4;h.tab(1);
        });
        more.setTag("all");
        int cols=width>=u(930)?3:2,per=full?cols*6:cols;
        onlinePage=Math.min(onlinePage,Math.max(0,(list.size()-1)/per));
        int first=onlinePage*per,end=Math.min(first+per,list.size());
        int gap=u(10),cell=(width-gap*(cols-1))/cols;
        LinearLayout line=null;
        for(int i=first;i<end;i++){
            if(i%cols==0){
                line=new LinearLayout(h);onlineShelf.addView(line,new LinearLayout.LayoutParams(-1,u(100)));
            }
            StationCatalog.Item t=list.get(i);
            boolean psp=t.platform.equals("PSP");
            FrameLayout card=new FrameLayout(h);
            int tint=psp?0xff8be0ff:0xffc5b4ff;
            interactive(card,t.title,psp?0xe416304a:0xe4252549,0x384ca7d6,u(12),()->catalog.select(t));
            card.setTag(t.key);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(cell,u(90));
            if(i%cols!=0)lp.leftMargin=gap;
            line.addView(card,lp);
            Entry game=new Entry(t.key,t.title,null);
            FrameLayout frame=new FrameLayout(h);
            int accent=Color.HSVToColor(new float[]{Math.floorMod(t.title.hashCode(),360),.64f,.76f});
            GradientDrawable colors=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{accent,0xff101a31});
            colors.setCornerRadius(u(9));frame.setBackground(colors);frame.setClipToOutline(true);
            put(card,frame,u(7),u(7),u(84),u(76));
            String[] words=t.title.split("\\s+");
            String initials=words[0].substring(0,words[0].offsetByCodePoints(0,1));
            if(words.length>1)initials+=words[1].substring(0,words[1].offsetByCodePoints(0,1));
            TextView monogram=text(initials.toUpperCase(Locale.ROOT),26,WHITE,true);
            monogram.setGravity(Gravity.CENTER);
            put(frame,monogram,0,0,-1,-1);
            GameCover cover=new GameCover(h,game,t);
            cover.setScaleType(ImageView.ScaleType.FIT_CENTER);
            put(frame,cover,0,0,-1,-1);
            TextView name=text(t.title,14.1f,WHITE,true);
            name.setMaxLines(2);put(card,name,u(102),u(3),cell-u(110),u(39));
            String details=t.platform+(PairMenu.badge(h,game).isEmpty()?"":"  ·  2P")+"  ·  "+((t.size+1048575)/1048576)+" MiB  ·  "+t.kind.toUpperCase(Locale.ROOT);
            put(card,text(details,11.1f,PALE,false),u(102),u(40),cell-u(110),u(18));
            TextView act=text(catalog.action(t),12,tint,true);
            put(card,act,u(102),u(59),cell-u(175),u(24));
            TextView edit=button(card,"Foto",cell-u(66),u(55),u(57),u(29),12,false,()->h.imports.design(game));
            edit.setContentDescription("Foto de "+t.title);
            card.setOnLongClickListener(v->{h.imports.design(game);return true;});
        }
        if(full&&list.size()>per){
            FrameLayout nav=new FrameLayout(h);onlineShelf.addView(nav,new LinearLayout.LayoutParams(-1,u(45)));
            if(first>0)button(nav,"Anterior",0,0,u(120),u(37),13,false,()->{onlinePage--;newPage();});
            if(end<list.size())button(nav,"Próxima",width-u(120),0,u(120),u(37),13,false,()->{onlinePage++;newPage();});
        }
        if(selected!=null&&!isInTouchMode()){
            View target=onlineShelf.findViewWithTag(selected);
            (target!=null?target:more).requestFocus();
        }
    }
    private void newPage(){
        updateCatalog();
        if(onlineShelf.getParent() instanceof View&&((View)onlineShelf.getParent()).getParent() instanceof ScrollView){
            ScrollView scroll=(ScrollView)((View)onlineShelf.getParent()).getParent();
            scroll.scrollTo(0,0);
        }
    }
    private void shelf(){
        boolean lib=h.page==1;
        int y=u(64);
        String title=lib?"Biblioteca":"Explorar";
        put(this,text(title,22,WHITE,false),edge,y,u(124),u(40));
        if(lib)filter(h.folder==0?"Pastas":MainActivity.SHELVES[h.folder],edge+u(124),y,u(114),h.folder!=0,()->h.folderMenu(null));
        if(lib){
            boolean enabled=h.room.catalog.allowed();
            if(!enabled&&h.libraryFilter==4)h.libraryFilter=0;
            String[] tabs={"Todos","Favoritos","Instalados "+h.installedCount(),"Arquivos","Online"};
            int count=enabled?5:4;
            int stride=Math.min(u(102),(w-2*edge-u(244))/count),x=w-edge-count*stride;
            for(int i=0;i<count;i++){
                int index=i;
                filter(tabs[i],x,y,stride-u(3),h.libraryFilter==i,()->{
                    h.libraryFilter=index;if(index==4)h.folder=0;
                    h.room.catalog.entered();h.render();
                });
                x+=stride;
            }
        }else{
            String[] filters=GROUPS;
            int step=(w-2*edge-u(125))/filters.length,x=w-edge-step*filters.length;
            for(int i=0;i<filters.length;i++){
                int index=i;
                filter(filters[i],x,y,step-u(4),h.catalogFilter==i,
                    ()->{h.catalogFilter=index;h.tone(h.move);h.render();});
                x+=step;
            }
        }
        ScrollView list=new ScrollView(h);list.setVerticalScrollBarEnabled(false);
        int visible=Math.max(1,ht-u(160));
        list.setClipBounds(new Rect(0,0,w-2*edge,visible));
        list.setVerticalFadingEdgeEnabled(false);list.setFadingEdgeLength(0);list.setClipChildren(true);list.setOutlineProvider(ViewOutlineProvider.BOUNDS);
        list.setClipToOutline(true);list.setOverScrollMode(OVER_SCROLL_NEVER);
        put(this,list,edge,u(114),w-2*edge,visible);
        LinearLayout items=new LinearLayout(h);items.setOrientation(LinearLayout.VERTICAL);
        list.addView(items,new ScrollView.LayoutParams(-1,-2));

        if(!lib){
            String[] filters=GROUPS;
            if(h.catalogFilter<=1){discovery(items,h.catalogFilter==0);return;}
            if(h.catalogFilter==2){pilot(items,false);return;}
            if(h.catalogFilter==3)pilot(items,true);
            int[] palette={0xff245786,0xff246883,0xff984636,0xff563984,0xff38726c,0xff904f2e,0xff164798};
            for(String[] row:LibraryRules.CATALOG){
                if(h.catalogFilter!=0&&!row[3].equals(filters[h.catalogFilter]))continue;
                Entry match=h.byId(row[1]);
                FrameLayout card=new FrameLayout(h);
                interactive(card,row[0],0x12252936,0x1effffff,u(6),()->{if(match==null)h.store(row[1]);else h.launch(match);});
                if(match!=null)card.setOnClickListener(v->h.launch(match));
                int hh=u(85);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,hh);lp.bottomMargin=u(9);items.addView(card,lp);
                int accent=palette[Math.floorMod(row[1].hashCode(),palette.length)];
                FrameLayout thumbnail=new FrameLayout(h);
                GradientDrawable fill=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{accent,0xff0b1728});
                fill.setCornerRadius(u(9));thumbnail.setBackground(fill);thumbnail.setClipToOutline(true);
                put(card,thumbnail,u(7),u(7),u(112),hh-u(14));
                if(match!=null){
                    put(thumbnail,new GameCover(h,match),0,0,-1,-1);
                }else{
                    TextView era=text(row[3].toUpperCase(Locale.ROOT),18,WHITE,true);
                    era.setGravity(Gravity.CENTER);era.setLetterSpacing(.12f);put(thumbnail,era,0,0,-1,-1);
                }
                put(card,text(row[0],17,WHITE,true),u(134),u(11),w-edge*2-u(285),u(33));
                put(card,text(row[2]+"    •    Android",13,PALE,false),u(134),u(42),u(236),u(23));
                TextView link=text(match==null?(row[1].equals("com.shatteredpixel.shatteredpixeldungeon")?"Play / GitHub":"Google Play"):"Jogar",13,WHITE,true);
                glyph(link,match==null?R.drawable.ic_bag:R.drawable.ic_play,17,WHITE);
                put(card,link,w-2*edge-u(126),u(18),u(119),u(45));
            }
            return;
        }
        if(h.room.catalog.allowed()&&h.folder==0&&(h.libraryFilter==0||h.libraryFilter==4)){
            online(items,"");
            if(h.libraryFilter==4)return;
            items.addView(text("Minha coleção",16,WHITE,true),new LinearLayout.LayoutParams(-1,u(38)));
        }
        int count=0;
        int cols=Math.max(4,Math.min(9,(w-2*edge)/u(130))),step=(w-2*edge)/cols;
        int size=step-u(15);
        LinearLayout line=null;
        for(Entry e:h.games){
            if(h.folder!=0&&h.prefs.getInt("folder."+e.id,0)!=h.folder)continue;
            if(!LibraryRules.onShelf(h.libraryFilter,e.component!=null,h.flag("star.",e.id)))continue;
            if(count++%cols==0){line=new LinearLayout(h);items.addView(line);}
            FrameLayout box=new FrameLayout(h);line.addView(box,new LinearLayout.LayoutParams(step,size+u(41)));
            put(box,tile(e,size,true),u(3),u(4),size,size);
            put(box,text(e.title,12.1f,WHITE,false),u(4),size+u(7),size,u(24));
        }
        if(count==0){
            LinearLayout center=new LinearLayout(h);
            center.setOrientation(LinearLayout.VERTICAL);center.setGravity(Gravity.CENTER);
            items.addView(center,new LinearLayout.LayoutParams(-1,onlineShelf==null?visible:Math.max(u(165),visible-u(172))));
            center.addView(pic(h.libraryFilter==1?R.drawable.ic_heart:R.drawable.ic_library,0xafffffff),new LinearLayout.LayoutParams(u(46),u(46)));
            TextView msg=text(h.libraryFilter==3?"Escolha um jogo local. Para APK, instale o aplicativo primeiro.":h.libraryFilter==1?"Nenhum favorito ainda. Use o coração na tela Jogos.":h.libraryFilter==2?"Faltou um jogo? Use Adicionar jogo e escolha o app instalado.":h.folder!=0?"Use Opções do jogo para mover jogos para esta pasta.":"Adicione o primeiro jogo ou explore os destaques.",15,PALE,false);
            msg.setGravity(Gravity.CENTER);
            center.addView(msg,new LinearLayout.LayoutParams(-1,u(62)));
            boolean file=h.libraryFilter==3;
            TextView add=text(file?"Importar arquivo":"Adicionar jogo",14,INK,false);
            interactive(add,file?"Importar arquivo":"Adicionar jogo",WHITE,0,u(22),file?h.imports::browse:h::choose);
            add.setGravity(Gravity.CENTER);center.addView(add,new LinearLayout.LayoutParams(u(160),u(43)));
        }
    }
}
