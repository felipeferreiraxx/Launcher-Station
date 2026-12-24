package app.launcherstation.mobile;

import android.graphics.Color;
import android.view.*;
import android.widget.*;
import java.util.Random;

/** A small game embedded in the activity. Does not open another app. */
final class PairPanel extends ScrollView {
    static final String ID="@pairs", NAME="Pares Estelares";
    private final int theme;
    private final String gameId;
    private final MainActivity host;
    private final ImageButton[] cards=new ImageButton[PairRound.SIZE];
    private final TextView status;
    private final Button again;
    private final Runnable hide=()->concealPair();
    PairRound round;
    PairPanel(MainActivity activity,int[] saved){
        super(activity);
        host=activity;
        MainActivity.Entry e=host.current();
        theme=e==null?0:Math.max(0,e.theme);gameId=e==null?ID:e.id;
        round=PairRound.restore(saved);
        setFillViewport(true);
        setBackgroundColor(0xac04101e);
        LinearLayout column=new LinearLayout(host);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER);
        column.setPadding(host.dp(12),host.dp(4),host.dp(12),host.dp(6));
        addView(column,new ScrollView.LayoutParams(-1,-2));
        LinearLayout top=new LinearLayout(host);top.setGravity(Gravity.CENTER);
        column.addView(top);
        host.action(top,"Voltar",false,host::closePairs);
        host.label(top,StationHome.NAMES[theme]+"   ·   Memória",19,Color.WHITE);
        status=host.label(column,"",16,0xffabecff);
        status.setGravity(Gravity.CENTER);
        status.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        int w=getResources().getConfiguration().screenWidthDp;
        int h=getResources().getConfiguration().screenHeightDp;
        int side=host.dp(Math.max(48,Math.min(Math.min((w-56)/4,(h-140)/2),120)));
        for(int r=0;r<2;r++){
            LinearLayout row=new LinearLayout(host);
            row.setGravity(Gravity.CENTER);column.addView(row);
            for(int c=0;c<4;c++){
                int index=r*4+c;
                ImageButton card=new ImageButton(host);
                cards[index]=card;
                card.setSoundEffectsEnabled(false);
                card.setScaleType(ImageView.ScaleType.FIT_CENTER);
                card.setPadding(host.dp(4),host.dp(4),host.dp(4),host.dp(4));
                host.focusStyle(card,0xd4182a43,0x6672bcec,10);
                card.setOnClickListener(v->play(index));
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(side,side);
                p.setMargins(host.dp(3),host.dp(4),host.dp(3),host.dp(4));
                row.addView(card,p);
            }
        }
        again=host.action(column,"Jogar de novo",true,()->{
            round=new PairRound(new Random());refresh();cards[0].requestFocus();
        });
        refresh();
        post(()->{if(isAttachedToWindow())(round.won()?again:cards[0]).requestFocus();});
    }
    private void play(int pos){
        int before=round.pairs();
        if(!round.flip(pos))return;
        host.tone(round.pairs()>before?host.starSound:host.click);
        refresh();
        if(round.won()){
            String key="wins."+gameId;
            host.prefs.edit().putInt(key,host.prefs.getInt(key,0)+1).apply();
            again.requestFocus();
        }
    }
    private void concealPair(){
        if(!isAttachedToWindow())return;
        round.conceal();refresh();
    }
    private void refresh(){
        removeCallbacks(hide);
        for(int i=0;i<cards.length;i++){
            int face=round.visible(i);
            cards[i].setImageResource(face<0?R.drawable.station:StationHome.COVERS[(face+theme)%StationHome.COVERS.length]);
            cards[i].setContentDescription("Carta "+(i+1)+(face<0?", fechada":", figura "+(face+1)));
        }
        status.setText((round.won()?"Você venceu!":round.turns()==0?"Encontre os quatro pares":round.pairs()+" de 4 pares")+
            (round.turns()==0?"":"   ·   Tentativas "+round.turns()));
        again.setVisibility(round.won()?VISIBLE:GONE);
        if(round.waiting())postDelayed(hide,900);
    }
    @Override protected void onDetachedFromWindow(){removeCallbacks(hide);super.onDetachedFromWindow();}
}
