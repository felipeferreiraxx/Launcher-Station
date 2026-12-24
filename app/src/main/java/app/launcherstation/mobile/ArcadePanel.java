package app.launcherstation.mobile;

import android.annotation.SuppressLint;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import static app.launcherstation.mobile.ArcadeRules.*;

/** Two self-contained games, drawn at a logical height of 450. */
@SuppressLint("ViewConstructor")
final class ArcadePanel extends View {
    private static final int WHITE=0xfff6faff, ICE=0xff81faff, SOFT=0xffc0d6ea, GOLD=0xffffdb84;
    final MainActivity host;
    final boolean racing;
    final String id;
    Race race;
    final Lights lights;
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final Matrix scale=new Matrix();
    private final float[] point=new float[2];
    private final RectF primary=new RectF(),secondary=new RectF(),exit=new RectF();
    private float left,center,width;
    private int best;
    private long last;
    private LinearGradient road;
    private float downX,downY;
    private int pointer=-1;

    ArcadePanel(MainActivity h,int theme,int[] saved){
        super(h);host=h;racing=theme==1;id=racing?"@nitro":"@lume";
        race=new Race((int)SystemClock.uptimeMillis());
        lights=new Lights(h.prefs.getInt("lume.level",0));
        best=h.prefs.getInt("nitro.best",0);
        if(racing)race.restore(saved);else lights.restore(saved);
        setFocusable(true);setFocusableInTouchMode(true);setSoundEffectsEnabled(false);
        setClickable(true);describe();
    }
    int[] save(){return racing?race.save():lights.save();}
    void pause(){
        if(race.playing){race.playing=false;describe();invalidate();}
        last=0;
    }
    private void describe(){
        setContentDescription(racing?"Nitro Shift · "+(race.done()?race.shields==0?"Fim de corrida":"Chegada":race.playing?"Correndo":"Pausado")+" · faixa "+(race.lane+1):
            "Lume · fase "+(lights.level+1)+" · "+(lights.done()?"Completa":"casa "+(lights.cursor+1)+" · "+lights.moves+" jogadas"));
    }
    private void won(){
        String key="wins."+id;
        host.prefs.edit().putInt(key,host.prefs.getInt(key,0)+1).apply();
        host.tone(host.starSound);
    }
    void move(int dir){
        if(racing){
            if(Math.abs(dir)!=1||race.done())return;
            race.move(dir);
        }else if(!lights.done())lights.move(dir);
        host.tone(host.move);describe();invalidate();
    }
    @Override public boolean performClick(){
        super.performClick();host.tone(host.click);
        if(racing){
            if(race.done())race=new Race((int)SystemClock.uptimeMillis());
            race.playing=!race.playing;last=0;
        }else if(lights.done()){
            lights.reset(lights.level+1);
        }else{
            lights.press();
            if(lights.done()){
                host.prefs.edit().putInt("lume.level",(lights.level+1)%Lights.LEVELS.length).apply();won();
            }
        }
        describe();invalidate();return true;
    }
    void extra(){
        if(racing)race=new Race((int)SystemClock.uptimeMillis());
        else if(!lights.done())lights.hint();
        host.tone(host.click);describe();invalidate();
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        float factor=Math.min(w/750f,h/450f);
        if(factor<=0)return;
        width=Math.min(w/factor,1040);
        scale.setScale(factor,factor);scale.postTranslate((w-width*factor)/2,(h-450*factor)/2);
        left=width*.055f;center=width*.714f;
        primary.set(left,299,left+151,346);
        secondary.set(left+161,299,left+282,346);
        exit.set(left-10,17,left+109,66);
        road=new LinearGradient(center,90,center,450,0xc333435d,0xfe0a1022,Shader.TileMode.CLAMP);
    }
    private void text(Canvas c,String s,float x,float y,float sz,int color,boolean bold){
        ink.setColor(color);ink.setTypeface(bold?host.bold:host.regular);ink.setTextSize(sz);
        ink.setTextAlign(Paint.Align.LEFT);c.drawText(s,x,y,ink);
    }
    private void button(Canvas c,RectF b,String label,boolean accent){
        ink.setColor(accent?WHITE:0x391f425b);c.drawRoundRect(b,25,25,ink);
        ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(1);ink.setColor(0x76dcf6ff);
        c.drawRoundRect(b,25,25,ink);ink.setStyle(Paint.Style.FILL);
        ink.setTextAlign(Paint.Align.CENTER);ink.setTypeface(host.bold);ink.setTextSize(15);
        ink.setColor(accent?0xff0a1724:WHITE);c.drawText(label,b.centerX(),b.centerY()+5,ink);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(width==0)return;
        c.drawColor(0x87010a18);c.save();c.concat(scale);
        text(c,"‹   Voltar",left,47,17,WHITE,true);
        if(racing)drawRace(c);else drawLights(c);
        c.restore();
    }
    private void drawLights(Canvas c){
        text(c,"F L O R E S T A     /     "+(lights.level+1)+"  DE  16",left,103,13,GOLD,true);
        text(c,"Lume",left-2,163,55,WHITE,true);
        text(c,lights.done()?"Floresta iluminada!":"Acenda todas as luzes.",left,203,20,WHITE,true);
        text(c,"Cada toque troca a luz da casa",left,234,16,SOFT,false);
        text(c,"e das vizinhas em cruz.",left,257,16,SOFT,false);
        button(c,primary,lights.done()?(lights.level==15?"Recomeçar":"Próxima fase"):"Acionar",true);
        if(!lights.done())button(c,secondary,"Dica",false);
        text(c,lights.moves+" jogadas    /    "+Integer.bitCount(lights.board)+" de 16 acesas",left,386,15,GOLD,true);
        text(c,"Direcional e confirmar    ·    X ou H para dica",left,415,13,SOFT,false);
        c.save();c.translate(center,225);
        ink.setColor(0x99112829);c.drawRoundRect(-185,-185,185,185,28,28,ink);
        for(int i=0;i<16;i++){
            float x=-129+86*(i%4),y=-129+86*(i/4);
            boolean on=(lights.board&(1<<i))!=0;
            ink.setColor(on?0xc64d5136:0xeb0d2732);c.drawRoundRect(x-38,y-38,x+38,y+38,16,16,ink);
            ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(i==lights.cursor?3:1);
            ink.setColor(i==lights.cursor?WHITE:on?0xdcf5b851:0x606d9fb1);
            c.drawRoundRect(x-38,y-38,x+38,y+38,16,16,ink);ink.setStyle(Paint.Style.FILL);
            if(on){
                ink.setColor(0x20ffbc34);c.drawCircle(x,y,32,ink);ink.setColor(0x47ffce5f);c.drawCircle(x,y,23,ink);
            }
            ink.setColor(on?GOLD:0xff3d6573);
            path.reset();path.moveTo(x,y-21);path.quadTo(x+4,y-3,x+17,y);path.quadTo(x+4,y+3,x,y+21);
            path.quadTo(x-4,y+3,x-17,y);path.quadTo(x-4,y-3,x,y-21);path.close();c.drawPath(path,ink);
            ink.setColor(on?WHITE:0xff0c2632);c.drawCircle(x,y,4,ink);
        }
        c.restore();
    }
    private void progress(){
        long now=SystemClock.uptimeMillis();
        int shield=race.shields,energy=race.boosts;
        if(last>0)race.tick((now-last)/1000f);
        last=now;
        if(race.done()){
            if(race.shields>0)won();else host.tone(host.backSound);
            if(race.score()>best){best=race.score();host.prefs.edit().putInt("nitro.best",best).apply();}
            describe();
        }else if(shield!=race.shields)host.tone(host.backSound);
        else if(energy!=race.boosts)host.tone(host.starSound);
    }
    private void drawRace(Canvas c){
        if(race.playing)progress();
        text(c,"A R C A D E     /     0 1",left,104,13,ICE,true);
        ink.setTextSkewX(-.18f);text(c,"NITRO SHIFT",left-4,159,42,WHITE,true);ink.setTextSkewX(0);
        String state=race.done()?(race.shields>0?"Chegada!":"Fim de corrida"):race.playing?"Em corrida":race.passed>0||race.progress>0?"Pausa":"Pronto para correr";
        text(c,state,left,201,21,WHITE,true);
        text(c,"Desvie dos carros amarelos.",left,232,16,SOFT,false);
        text(c,"Colete energia azul para pontuar.",left,255,16,SOFT,false);
        button(c,primary,race.done()?"Jogar de novo":race.playing?"Pausar":race.passed>0||race.progress>0?"Continuar":"Jogar",true);
        button(c,secondary,"Reiniciar",false);
        text(c,race.score()+" pts     /     Recorde "+best,left,385,16,ICE,true);
        text(c,"Toque na pista ou use as setas e confirmar",left,414,13,SOFT,false);
        c.save();c.translate(center,0);
        float f=Math.min(1,(center-left-291)/211f);
        c.scale(f,1);
        ink.setColor(0xdc061424);c.drawRoundRect(-194,20,194,78,19,19,ink);
        text(c,"PERCURSO    "+race.passed+" / 30",-173,53,14,WHITE,true);
        for(int i=0;i<3;i++){
            ink.setColor(i<race.shields?0xff72e8ff:0xff344559);
            c.drawRoundRect(77+i*33,40,104+i*33,52,3,3,ink);
        }
        ink.setColor(0xff344559);c.drawRect(-172,64,172,67,ink);
        ink.setColor(ICE);c.drawRect(-172,64,-172+344*race.passed/30f,67,ink);
        path.reset();path.moveTo(-50,104);path.lineTo(50,104);path.lineTo(212,450);path.lineTo(-212,450);path.close();
        ink.setColor(WHITE);ink.setShader(road);c.drawPath(path,ink);ink.setShader(null);
        for(int sign=-1;sign<=1;sign+=2){
            ink.setColor(0x50ff4067);ink.setStrokeWidth(9);c.drawLine(sign*50,104,sign*212,450,ink);
            ink.setColor(0xffff8b96);ink.setStrokeWidth(3);c.drawLine(sign*50,104,sign*212,450,ink);
            for(int i=0;i<14;i++){
                float t=(i+(race.progress*4)%1)/13;
                float y=t*t*346,dy=(t+.039f)*(t+.039f)*346;
                ink.setColor(0xb0d4deff);ink.setStrokeWidth(1+3*t);
                c.drawLine(sign*(50+.468f*y)/3,104+y,sign*(50+.468f*dy)/3,104+dy,ink);
            }
        }
        if(!race.done())for(int j=2;j>=0;j--){
            int row=race.passed+j;
            if(row>=Race.FINISH)continue;
            float t=(3-j+race.progress)/4;
            float y=104+275*t*t*t,k=(50+(y-104)*.468f)/178;
            car(c,(race.obstacle(row)-1)*119*k,y,k,false);
            float x=(race.energy(row)-1)*119*k;
            ink.setColor(0x4700dcff);c.drawCircle(x,y,k*28,ink);
            ink.setColor(ICE);c.drawCircle(x,y,k*17,ink);ink.setColor(0xff007d9a);c.drawCircle(x,y,k*10,ink);
            ink.setColor(WHITE);c.drawCircle(x,y,k*6,ink);
        }
        car(c,(race.lane-1)*119,379,1,true);c.restore();
        if(race.playing)postInvalidateOnAnimation();
    }
    private void car(Canvas c,float x,float y,float k,boolean player){
        c.save();c.translate(x,y);c.scale(k,k);
        ink.setColor(0x77000000);c.drawOval(-45,-32,45,52,ink);
        ink.setColor(0xff060c1a);c.drawRoundRect(-34,-25,34,39,10,10,ink);
        ink.setColor(player?0xfff63e54:0xffffb629);c.drawRoundRect(-30,-43,30,38,12,12,ink);
        ink.setColor(player?0xffa90939:0xffc67615);c.drawRoundRect(-26,-13,26,25,7,7,ink);
        ink.setColor(0xff0b233e);c.drawRoundRect(-24,-26,24,-9,6,6,ink);c.drawRoundRect(-23,11,23,23,4,4,ink);
        ink.setColor(0xff85bbd4);c.drawRect(-19,-24,19,-21,ink);
        ink.setColor(WHITE);c.drawRect(-24,-38,-11,-34,ink);c.drawRect(11,-38,24,-34,ink);
        ink.setColor(0xffffd6ba);c.drawRect(-26,28,-9,33,ink);c.drawRect(9,28,26,33,ink);
        if(player){
            ink.setColor(WHITE);c.drawRect(-4,-8,3,11,ink);
            ink.setColor(ICE);c.drawRect(-19,38,-11,43,ink);c.drawRect(11,38,19,43,ink);
        }
        c.restore();
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        Matrix inverse=new Matrix();if(!scale.invert(inverse))return false;
        point[0]=e.getX();point[1]=e.getY();inverse.mapPoints(point);
        float x=point[0],y=point[1];
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
            pointer=e.getPointerId(0);downX=x;downY=y;
        }else if(e.getActionMasked()==MotionEvent.ACTION_CANCEL)pointer=-1;
        else if(e.getActionMasked()==MotionEvent.ACTION_UP&&pointer==e.getPointerId(0)){
            pointer=-1;
            if(exit.contains(x,y)&&exit.contains(downX,downY)){host.navigateBack();return true;}
            if(primary.contains(x,y)&&primary.contains(downX,downY))performClick();
            else if(secondary.contains(x,y)&&secondary.contains(downX,downY))extra();
            else if(racing&&x>left+286&&!race.done()){
                if(Math.abs(x-downX)>32)move(x>downX?1:-1);
                else{
                    float lane=Math.min(1,(center-left-291)/211f)*(50+.468f*Math.max(0,y-104))/3;
                    race.lane=x<center-lane?0:x>center+lane?2:1;describe();invalidate();
                }
            }else if(!racing&&!lights.done()&&Math.abs(x-center)<172&&Math.abs(y-225)<172){
                lights.cursor=(int)((y-53)/86)*4+(int)((x-center+172)/86);performClick();
            }
        }
        return true;
    }
}
