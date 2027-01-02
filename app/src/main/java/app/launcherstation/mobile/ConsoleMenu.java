package app.launcherstation.mobile;

import android.app.Dialog;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.IntConsumer;
import static app.launcherstation.mobile.InputRules.Option.*;
import static app.launcherstation.mobile.MainActivity.Entry;

/** Short-lived overlay that preserves the selected cover and input focus. */
final class ConsoleMenu {
    final MainActivity a;
    final Dialog dialog;
    final LinearLayout body;
    private int dp(int n){return a.dp(n);}
    ConsoleMenu(MainActivity host){
        a=host;
        dialog=new Dialog(a,android.R.style.Theme_Material_NoActionBar){
            @android.annotation.SuppressLint("GestureBackNavigation")
            @Override public void onBackPressed(){
                if(a.editor!=null)a.editor.cancel();else super.onBackPressed();
            }
            @Override public boolean dispatchKeyEvent(KeyEvent k){
                return super.dispatchKeyEvent(PadMapping.translate(a,k,getCurrentFocus()));
            }
            @Override public boolean dispatchGenericMotionEvent(MotionEvent e){
                return AccessoryInput.padMotion(e)&&a.input.motion(e)||super.dispatchGenericMotionEvent(e);
            }
        };
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        body=new LinearLayout(a);body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16),dp(10),dp(16),dp(14));
    }
    void show(boolean bottom){
        a.tone(a.openSound);
        a.dialog=dialog;
        FrameLayout frame=new FrameLayout(a);
        if(bottom){
            frame.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x67010408,0xcd020509,0xf306080d,0xff07080d}));
        }else frame.setBackgroundColor(0x9903060b);
        frame.setOnClickListener(v->back());
        body.setClickable(true);
        GradientDrawable surface=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xfc262831,0xfc191b21,0xff111318});
        surface.setStroke(dp(1),0x35d3e7ff);surface.setCornerRadius(dp(9));
        if(!bottom)body.setBackground(surface);
        int max=a.getResources().getConfiguration().screenWidthDp;
        int width=bottom?Math.min(1010,max-42):Math.min(466,max-38);
        FrameLayout.LayoutParams params=new FrameLayout.LayoutParams(dp(width),-2,
            bottom?Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL:Gravity.CENTER);
        params.bottomMargin=bottom?dp(5):0;
        frame.addView(body,params);
        dialog.setContentView(frame);
        Window w=dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0x00000000));
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        w.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        if(bottom)w.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.setOnCancelListener(d->a.tone(a.backSound));
        dialog.setOnDismissListener(d->{a.input.release();if(a.dialog==dialog)a.dialog=null;if(catalogObserver!=null)a.room.catalog.unlisten(catalogObserver);});
        dialog.setOnKeyListener((d,code,k)->{
            if(ProfileKeys.route(a,frame,k))return true;
            code=AccessoryInput.normalize(code);
            if(code==KeyEvent.KEYCODE_ESCAPE||code==KeyEvent.KEYCODE_BUTTON_B||code==KeyEvent.KEYCODE_BUTTON_A){
                if(k.getAction()==KeyEvent.ACTION_DOWN&&k.getRepeatCount()==0){
                    if(code==KeyEvent.KEYCODE_ESCAPE||(code==KeyEvent.KEYCODE_BUTTON_B)!=(a.option(SWAP)==1))back();
                    else{
                        View f=dialog.getCurrentFocus();
                        if(f!=null&&f.isClickable()&&!(f instanceof ListView))f.performClick();
                        else a.sendDirection(KeyEvent.KEYCODE_DPAD_CENTER);
                    }
                }
                return true;
            }
            return false;
        });
        dialog.show();
        w.setLayout(-1,-1);
        a.immersive(w);
        w.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        w.getDecorView().post(()->{if(dialog.isShowing())a.immersive(w);});
        if(a.option(REDUCE)==0){
            body.setTranslationY(dp(bottom?47:17));body.setAlpha(.25f);
            body.animate().translationY(0).alpha(1).setDuration(160).start();
        }
    }
    void back(){a.tone(a.backSound);dialog.dismiss();}
    void heading(String label){
        LinearLayout row=new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=a.label(row,label,21,0xfff6f9ff);
        title.setMaxLines(1);title.setEllipsize(TextUtils.TruncateAt.END);
        title.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        ImageButton x=new ImageButton(a);
        x.setContentDescription("Voltar");x.setImageResource(R.drawable.ic_close);
        x.setScaleType(ImageView.ScaleType.FIT_CENTER);x.setPadding(dp(11),dp(11),dp(11),dp(11));
        x.setSoundEffectsEnabled(false);x.setOnClickListener(v->back());
        a.focusStyle(x,0x12ffffff,0,24);
        row.addView(x,new LinearLayout.LayoutParams(dp(41),dp(41)));
        body.addView(row);
    }
    void options(String title,String[] labels,int[] icons,IntConsumer chosen){
        heading(title);
        ScrollView scroller=new ScrollView(a);
        LinearLayout list=new LinearLayout(a);list.setOrientation(LinearLayout.VERTICAL);
        scroller.addView(list);body.addView(scroller,new LinearLayout.LayoutParams(-1,-2));
        for(int i=0;i<labels.length;i++){
            int id=i;
            Button b=a.action(list,labels[i],false,()->{dialog.dismiss();chosen.accept(id);});
            b.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
            b.setCompoundDrawablePadding(dp(14));
            b.setCompoundDrawablesWithIntrinsicBounds(icons[i],0,R.drawable.ic_chevron,0);
            b.setMinHeight(dp(44));b.getLayoutParams().width=-1;
            a.focusStyle(b,0x09ffffff,0,4);
        }
        show(false);
    }
    private void quickCard(LinearLayout group,int icon,String title,String value,int start,Runnable action){
        FrameLayout card=new FrameLayout(a);
        card.setFocusable(true);card.setContentDescription(title+". "+value);
        card.setSoundEffectsEnabled(false);
        card.setOnClickListener(v->{dialog.dismiss();a.tone(a.click);action.run();});
        GradientDrawable shade=new GradientDrawable(GradientDrawable.Orientation.BL_TR,new int[]{0xff10131a,start});
        shade.setCornerRadius(dp(10));shade.setStroke(dp(1),0x32ffffff);
        card.setBackground(shade);card.setClipToOutline(true);
        StateListDrawable focus=new StateListDrawable();
        focus.addState(new int[]{android.R.attr.state_focused},a.capsule(0x10ffffff,Color.WHITE,10));
        focus.addState(new int[]{android.R.attr.state_pressed},a.capsule(0x22ffffff,Color.WHITE,10));
        focus.addState(new int[]{android.R.attr.state_hovered},a.capsule(0x0dffffff,0xb0ffffff,10));
        card.setForeground(focus);
        boolean small=a.getResources().getConfiguration().screenHeightDp<375;
        ImageView glyph=new ImageView(a);glyph.setImageResource(icon);
        glyph.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams corner=new FrameLayout.LayoutParams(dp(28),dp(28),Gravity.TOP|Gravity.START);
        corner.leftMargin=dp(16);corner.topMargin=dp(13);card.addView(glyph,corner);
        LinearLayout content=new LinearLayout(a);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(11),0,dp(10),dp(10));
        TextView primary=a.label(content,title,small?15:18,Color.WHITE);
        TextView detail=a.label(content,value,small?12:13,0xffd5dbe4);
        for(TextView text:new TextView[]{primary,detail}){
            text.setSingleLine();text.setEllipsize(TextUtils.TruncateAt.END);text.setPadding(dp(5),dp(2),0,dp(1));
        }
        card.addView(content,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        LinearLayout.LayoutParams slot=new LinearLayout.LayoutParams(0,dp(small?104:133),1);
        slot.setMargins(dp(5),dp(4),dp(5),dp(6));group.addView(card,slot);
    }
    void quick(){
        body.setPadding(dp(8),0,dp(8),dp(2));
        heading("Central de controle");
        LinearLayout actions=new LinearLayout(a);
        body.addView(actions,new LinearLayout.LayoutParams(-1,-2));
        int n=a.games.size(),installed=a.installedCount(),stars=0;
        for(Entry e:a.games)if(a.flag("star.",e.id))stars++;
        String count=installed==1?"1 instalado":installed+" instalados";
        quickCard(actions,R.drawable.ic_library,"Biblioteca de jogos",count+"   ·   "+(n-installed)+" "+(n-installed==1?"arquivo":"arquivos"),0xff294774,
            ()->{a.libraryFilter=0;a.tab(1);});
        if(a.getResources().getConfiguration().screenWidthDp>=580){
            quickCard(actions,R.drawable.ic_heart,"Favoritos",stars==1?"1 jogo salvo":stars+" jogos salvos",0xff523343,
                ()->{a.libraryFilter=1;a.tab(1);});
        }
        quickCard(actions,R.drawable.ic_tune,"Central","Jogos, troféus e desempenho",0xff344056,()->a.central(0));
        View rule=new View(a);rule.setBackgroundColor(0x42ffffff);
        LinearLayout.LayoutParams hr=new LinearLayout.LayoutParams(-1,Math.max(1,dp(1)));
        hr.setMargins(dp(6),dp(9),dp(6),dp(5));body.addView(rule,hr);
        boolean mute=a.option(MUTE)==1||a.option(LEVEL)==0;
        String[] names={"Início","Explorar","Adicionar","Pesquisar",mute?"Ativar som":"Silenciar","Som","Atualizar","Perfil","Controle","Amigos","Avisos","Downloads","Wi-Fi"};
        int[] symbols={R.drawable.ic_home,R.drawable.ic_bag,R.drawable.ic_add,R.drawable.ic_search,
            mute?R.drawable.ic_muted:R.drawable.ic_volume,R.drawable.ic_tune,R.drawable.ic_refresh,R.drawable.ic_phone,R.drawable.ic_pad,R.drawable.ic_people,R.drawable.ic_medal,R.drawable.ic_bag,R.drawable.ic_gear};
        HorizontalScrollView sc=new HorizontalScrollView(a);sc.setFillViewport(true);sc.setHorizontalScrollBarEnabled(false);
        LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER);
        sc.addView(row);body.addView(sc,new LinearLayout.LayoutParams(-1,-2));
        for(int i=0;i<names.length;i++){
            int index=i;
            Button b=a.action(row,names[i],false,()->{
                dialog.dismiss();
                switch(index){
                    case 0:a.tab(0);break;
                    case 1:a.tab(2);break;
                    case 2:a.choose();break;
                    case 3:a.lookup(false);break;
                    case 4:a.toggleSound();break;
                    case 5:a.openSettings("","",3);break;
                    case 6:a.scan();a.tip("Atualizando a biblioteca");break;
                    case 7:a.profileMenu();break;
                    case 8:a.settings();break;
                    case 9:a.central(10);break;
                    case 10:a.central(11);break;
                    case 11:a.central(9);break;
                    default:try{a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_WIFI_SETTINGS));}
                        catch(RuntimeException ex){a.tip("Rede indisponível.");}
                }
            });
            b.setTextSize(11);b.setSingleLine(true);b.setPadding(0,dp(9),0,dp(8));
            b.setGravity(Gravity.CENTER);b.setCompoundDrawablePadding(dp(5));
            Drawable mark=a.getDrawable(symbols[i]);mark.setBounds(0,0,dp(21),dp(21));
            b.setCompoundDrawables(null,mark,null,null);
            LinearLayout.LayoutParams slot=(LinearLayout.LayoutParams)b.getLayoutParams();
            slot.width=dp(66);slot.weight=1;
            a.focusStyle(b,0,0,8);
            if(i==0)b.post(()->{if(dialog.isShowing())b.requestFocus();});
        }
        show(true);
    }
    private Runnable catalogObserver;
    void lookup(boolean add){
        heading(add?"Adicionar jogo":"Pesquisar jogos");
        EditText search=new EditText(a);
        search.setTypeface(a.regular);search.setHint(add?"Nome do aplicativo":"Nome do jogo");
        search.setContentDescription(search.getHint());search.setSingleLine();search.setTextColor(Color.WHITE);search.setHintTextColor(0xaaffffff);
        search.setTextSize(16);
        search.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        body.addView(search,new LinearLayout.LayoutParams(-1,dp(48)));
        ListView list=new ListView(a);list.setDivider(null);
        int height=Math.max(96,Math.min(306,a.getResources().getConfiguration().screenHeightDp-162));
        body.addView(list,new LinearLayout.LayoutParams(-1,dp(height)));
        StationCatalog catalog=a.room.catalog;
        ArrayList<StationCatalog.Item> online=new ArrayList<>();
        HashMap<String,String> index=new HashMap<>();
        ArrayList<Entry> visible=new ArrayList<>();
        ArrayAdapter<String> adapter=new ArrayAdapter<String>(a,android.R.layout.simple_list_item_1,new ArrayList<>()){
            @Override public View getView(int i,View recycled,ViewGroup parent){
                TextView t=(TextView)super.getView(i,recycled instanceof TextView?recycled:null,parent);
                t.setTextColor(Color.WHITE);t.setTextSize(14);t.setTypeface(a.regular);
                t.setMaxLines(2);t.setEllipsize(TextUtils.TruncateAt.END);
                if(add||i>=visible.size()+online.size())return t;
                StationCatalog.Item item=i<visible.size()?null:online.get(i-visible.size());
                Entry entry=item==null?visible.get(i):new Entry(item.key,item.title,null);
                LinearLayout box=new LinearLayout(a);box.setGravity(Gravity.CENTER_VERTICAL);
                box.setPadding(dp(8),dp(3),dp(8),dp(3));
                GameCover cover=new GameCover(a,entry,item);cover.setScaleType(ImageView.ScaleType.FIT_CENTER);
                box.addView(cover,new LinearLayout.LayoutParams(dp(48),dp(52)));
                box.addView(t,new LinearLayout.LayoutParams(0,-2,1));return box;
            }
        };
        list.setAdapter(adapter);
        Runnable filter=()->{
            visible.clear();adapter.setNotifyOnChange(false);adapter.clear();
            online.clear();
            String key=search.getText().toString().trim().toLowerCase(Locale.ROOT);
            String[] words=CatalogIndex.clean(key).split(" ");
            for(Entry e:add?a.all:a.games){
                if(add&&e.component==null)continue;
                if(CatalogIndex.matches(index.computeIfAbsent(e.id,id->CatalogIndex.index(e.title,"")),words)||(add&&e.id.contains(key))){
                    visible.add(e);
                    adapter.add(e.title+(add?"   ·   "+e.id:""));
                }
            }
            if(!add&&catalog.allowed()){
                for(StationCatalog.Item t:catalog.items()){
                    if(catalog.installed(t)||!CatalogIndex.matches(t.index,words))continue;
                    online.add(t);
                    adapter.add(t.title+"   ·   "+t.platform+"   ·   "+((t.size+1048575)/1048576)+" MiB   ·   "+catalog.action(t));
                }
                if(online.isEmpty()&&visible.isEmpty())adapter.add(catalog.unavailable()?catalog.status():"Nenhum resultado");
            }else if(visible.isEmpty())adapter.add("Nenhum resultado");
            adapter.notifyDataSetChanged();
        };
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){filter.run();}
            public void afterTextChanged(Editable value){}
        });
        filter.run();
        list.setOnItemClickListener((parent,v,i,id)->{
            if(i>=visible.size()){
                int pos=i-visible.size();
                if(pos<online.size()&&pos>=0){
                    StationCatalog.Item item=online.get(pos);
                    dialog.dismiss();a.tone(a.click);catalog.select(item);
                }
                return;
            }
            Entry e=visible.get(i);
            if(a.byId(e.id)==null){dialog.dismiss();a.tip("Este item saiu da biblioteca.");a.scan();return;}
            a.prefs.edit().putString("last",e.id).apply();
            if(add)a.prefs.edit().putBoolean("add."+e.id,true).remove("hide."+e.id).apply();
            dialog.dismiss();a.tone(a.click);
            a.selected=e.id;a.libraryFilter=0;a.tab(0);
        });
        show(false);
        if(!add&&catalog.allowed()){catalogObserver=filter;catalog.listen(filter);}
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        search.post(()->{if(dialog.isShowing()&&a.editor==null)search.requestFocusFromTouch();});
    }
}
