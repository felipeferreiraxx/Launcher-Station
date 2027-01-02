package app.launcherstation.mobile;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import static android.view.KeyEvent.*;

/** Instrumentation for a disposable AVD. No network or account required.
 * Model cases run on ART, not as UI gestures. UI counts are reported separately. */
public final class StationLab extends Instrumentation {
    private MainActivity a;
    private int cases,operations,keys;
    private Bundle args;
    private final StringBuilder report=new StringBuilder();
    @Override public void onCreate(Bundle args){super.onCreate(args);this.args=args==null?new Bundle():args;start();}
    private void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private void line(String text){
        report.append(text).append('\n');
        android.util.Log.i("StationLab",text);
        Bundle data=new Bundle();data.putString("stream",text+"\n");sendStatus(1,data);
    }
    private void ui(Runnable task){
        AtomicReference<Throwable> fail=new AtomicReference<>();
        runOnMainSync(()->{try{task.run();}catch(Throwable t){fail.set(t);}});
        if(fail.get()!=null)throw new AssertionError(fail.get());
    }
    private void until(java.util.function.BooleanSupplier predicate,String label){
        long end=SystemClock.elapsedRealtime()+180000;
        boolean[] ready={false};
        do{ui(()->ready[0]=predicate.getAsBoolean());if(ready[0])return;SystemClock.sleep(160);}while(SystemClock.elapsedRealtime()<end);
        throw new AssertionError(label);
    }
    private void press(int code){press(code,InputDevice.SOURCE_GAMEPAD);}
    private void press(int code,int source){
        for(int action:new int[]{ACTION_DOWN,ACTION_UP}){
            long now=SystemClock.uptimeMillis();
            a.dispatchKeyEvent(new KeyEvent(now,now,action,code,0,0,-1,0,0,source));
        }
        keys++;
    }
    private void rules(){
        int[] sizes={0,1,2,3,5,7,8,9,10,11,15,16,17,24,30,50,99,100,500,1000,5000};
        int[] deltas={-10001,-5000,-509,-100,-13,-8,-3,-2,-1,0,1,2,3,9,36,5000,10001};
        for(int count:sizes)for(int delta:deltas){
            int n=Rail.size(count);
            for(int step=0;step<300;step++){
                int i=(step*113)%n,actual=Rail.advance(i,delta,count);
                check(actual==((i+delta)%n+n)%n,"rail "+count+"/"+delta+"/"+i);
                int game=Rail.game(actual,count);
                check((game<0)==(Rail.tool(actual,count)!=null),"shortcut");
                if(game>=0)check(game<count&&Rail.position(game)==actual,"index");
                check(Rail.advance(actual,-delta,count)==i,"reverse");
                operations++;
            }
            cases++;
        }
        line("ART • rail cases="+cases+" transitions="+operations);
        for(int k=0;k<2000;k++){
            LaunchState state=new LaunchState();Object stale=state.begin(false);state.reset();
            Object ticket=state.begin(true);
            state.prepared(stale);state.finishIntro(stale);
            check(!state.claim(stale)&&!state.claim(ticket),"stale");
            if(k%2==0)state.prepared(ticket);else state.finishIntro(ticket);
            check(!state.claim(ticket),"early");state.prepared(ticket);state.finishIntro(ticket);
            check(state.claim(ticket)&&!state.claim(ticket),"launch once");operations++;
        }
        for(int i=0;i<5000;i++){
            int z=10+5*(i%15);
            float amount=(i%101)/100f;
            boolean flip=(i&1)==1;
            int out=PadRules.choose(0,0,amount,0,0,z,flip,false,0);
            check(out==(amount<z/100f?0:flip?-1:1),"axis "+i);operations++;
        }
        line("ART • launch transitions=2000 axis samples=5000");
    }
    // 152 (length, cursor) combinations, each tested with two kinds of editing.
    private void cursorMatrix(){
        int tested=0,atStart=keys;
        for(int n=1;n<=16;n++){
            int len=n;
            ui(()->{
                ProfileKeys kb=(ProfileKeys)find(a.userScreen,ProfileKeys.class);
                press(KEYCODE_MOVE_END);
                int old=kb.value().length();
                for(int i=0;i<old;i++)press(KEYCODE_BUTTON_X);
                check(kb.value().isEmpty(),"clear "+len);
                // Alternate characters to expose a one-position error in either direction.
                for(int i=0;i<len;i++){
                    press(KEYCODE_BUTTON_A);
                    press((i&1)==0?KEYCODE_DPAD_RIGHT:KEYCODE_DPAD_LEFT);
                }
                if((len&1)==1)press(KEYCODE_DPAD_LEFT);
                String base="asasasasasasasas".substring(0,len);
                check(base.equals(kb.value()),"seed "+len);
                for(int pos=0;pos<=len;pos++){
                    press(KEYCODE_MOVE_HOME);
                    for(int j=0;j<pos;j++)press(KEYCODE_BUTTON_R2);
                    press(KEYCODE_BUTTON_Y);
                    String want=len==16?base:base.substring(0,pos)+" "+base.substring(pos);
                    check(want.equals(kb.value()),"insert "+len+"/"+pos);
                    if(len<16)press(KEYCODE_BUTTON_X);
                    check(base.equals(kb.value()),"undo insert "+len+"/"+pos);
                    press(KEYCODE_FORWARD_DEL);
                    check((pos==len?base:base.substring(0,pos)+base.substring(pos+1)).equals(kb.value()),"delete "+len+"/"+pos);
                    if(pos<len){
                        if((pos&1)==1)press(KEYCODE_DPAD_RIGHT);
                        press(KEYCODE_BUTTON_A);
                        if((pos&1)==1)press(KEYCODE_DPAD_LEFT);
                    }
                    check(base.equals(kb.value()),"restore "+len+"/"+pos);
                }
            });
            tested+=2*(n+1);
        }
        check(tested==304,"matrix");
        ui(()->{press(KEYCODE_BUTTON_B);check(find(a.userScreen,ProfileKeys.class)==null,"cancel");
            press(KEYCODE_BUTTON_START);check(find(a.userScreen,ProfileKeys.class)!=null,"reopen");});
        line("UI • cursor cases="+tested+" commands="+(keys-atStart));
    }
    private void finger(long down,int action,float x,float y){
        MotionEvent event=MotionEvent.obtain(down,SystemClock.uptimeMillis(),action,x,y,0);
        event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        // Send through the Android input dispatcher, off the UI thread, in screen coordinates.
        try{sendPointerSync(event);}
        finally{event.recycle();}
    }
    private void touchRail(){
        waitForIdleSync();
        until(()->a.hasWindowFocus()&&a.atHome()&&a.home.railSettled(),"initial rail position");
        int[] initial={0};
        ui(()->initial[0]=selected(a.home.covers));
        for(int k=0;k<12;k++){
            int mode=k%6;
            int[] point=new int[2],plan=new int[4];
            RailView[] source=new RailView[1];
            StringBuilder trace=new StringBuilder();
            View.OnAttachStateChangeListener observer=new View.OnAttachStateChangeListener(){
                public void onViewAttachedToWindow(View v){}
                public void onViewDetachedFromWindow(View v){
                    for(StackTraceElement frame:Thread.currentThread().getStackTrace())
                        if(frame.getClassName().startsWith("app.launcherstation.mobile."))
                            trace.append(" detachedBy=").append(frame.getMethodName()).append('#').append(frame.getLineNumber());
                }
            };

            ui(()->{
                ArrayList<FrameLayout> cards=a.home.covers;
                int at=selected(cards);
                View small=cards.get(at==0?1:0);
                RailView rail=(RailView)small.getParent().getParent();
                source[0]=rail;
                rail.addOnAttachStateChangeListener(observer);
                rail.getLocationOnScreen(point);
                trace.append(" games=").append(a.games.size()).append(" tool=").append(a.home.selectedTool()).append(" origin=").append(point[0]).append(",").append(point[1])
                    .append(" width=").append(rail.getWidth()).append(" scroll=").append(rail.getScrollX());
                rail.setOnTouchListener((view,event)->{
                    trace.append(' ').append(event.getActionMasked()).append('@')
                        .append(Math.round(event.getX())).append('/').append(rail.getScrollX());
                    return false;
                });
                // Keep both ends inside the window and clear of system back gesture insets.
                point[0]+=rail.getWidth()/2;
                point[1]+=rail.getHeight()/2;
                plan[0]=at;
                plan[1]=small.getWidth()+((LinearLayout.LayoutParams)small.getLayoutParams()).rightMargin;
                plan[2]=at<cards.size()/2?1:-1;
                plan[3]=ViewConfiguration.get(a).getScaledTouchSlop();
            });
            int at=plan[0],step=plan[1],direction=plan[2],slop=plan[3];
            int next=at+direction*(mode==0?1:mode==1?2:0);
            float x=point[0],y=point[1];
            float dx=mode==3?1:direction*(slop+step*(mode==1?2f:mode==2?.18f:1f));
            float dy=mode==3?slop*3:0;
            long down=SystemClock.uptimeMillis();
            finger(down,MotionEvent.ACTION_DOWN,x,y);
            ui(()->{
                trace.append(" down=").append(source[0].moving());
                if(mode==4)a.scanPackages(false);
                if(mode==1)a.scan();
            });
            for(int j=1;j<=8;j++){
                float fraction=mode==4?Math.min(j,8-j)/4f:j/8f;
                SystemClock.sleep(18);
                finger(down,MotionEvent.ACTION_MOVE,x-dx*fraction,y+dy*fraction);
            }
            if(mode==4)dx=0;
            SystemClock.sleep(140);
            finger(down,MotionEvent.ACTION_MOVE,x-dx,y+dy);
            ui(()->trace.append(" held=").append(source[0].getScrollX()));
            finger(down,mode==5?MotionEvent.ACTION_CANCEL:MotionEvent.ACTION_UP,x-dx,y+dy);
            waitForIdleSync();
            float dxForLog=dx;
            String label="gesture="+k+" start="+at+" expected="+next+" stride="+step;
            ui(()->{
                source[0].removeOnAttachStateChangeListener(observer);
                source[0].setOnTouchListener(null);
                line(label+trace+" attached="+source[0].isAttachedToWindow()+" x="+x+" y="+y+
                    " dx="+dxForLog+" ended="+source[0].getScrollX()+" focus="+a.hasWindowFocus()+
                    " gamesNow="+a.games.size()+" toolNow="+a.home.selectedTool());
                check(a.atHome(),"left home "+label);
                check(selected(a.home.covers)==next,label+" actual="+selected(a.home.covers));
            });
            until(()->a.home.railSettled(),"touch snap "+label);
            ui(()->{
                check(a.atHome()&&selected(a.home.covers)==next,"unstable selection "+label);
                RailView rail=(RailView)a.home.covers.get(next).getParent().getParent();
                line("UI • "+label+" finalScroll="+rail.getScrollX());
            });
        }
        ui(()->a.home.advance(initial[0]-selected(a.home.covers)));
        until(()->a.home.railSettled(),"restore touch start");
        line("UI • 12 touchscreen paths: single, double, short, vertical, reversal, cancel");
    }
    private void screen(){
        a=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        until(()->a.loaded&&a.intro==null&&a.window.getWidth()>0,"home ready");
        ui(()->{
            if(a.userScreen!=null){
                check(!a.userScreen.isFocusable(),"profile background focus");
                press(KEYCODE_DPAD_CENTER,InputDevice.SOURCE_DPAD);
                check(a.userScreen==null,"center enters selected avatar");
            }
        });
        until(()->a.atHome()&&a.arrival==null,"entry completed");
        line("UI • DPAD_CENTER enters the highlighted avatar");
        until(()->!a.home.covers.isEmpty()&&a.home.covers.get(1).getWidth()>0,"rail ready");
        ui(()->{check(a.atHome(),"start");a.showUsers(true,true,null);});
        until(()->a.userScreen!=null&&a.userScreen.getWidth()>0&&find(a.userScreen,EditText.class)!=null,"user form");
        ui(()->{
            press(KEYCODE_BUTTON_START);
            check(find(a.userScreen,ProfileKeys.class)!=null,"open keyboard");
        });
        if("yes".equals(args.getString("matrix")))cursorMatrix();
        int typing=Integer.parseInt(args.getString("typing","0"));
        for(int offset=0;offset<typing;offset+=40){
            int pairs=Math.min(40,typing-offset);
            ui(()->{
                ProfileKeys keyboard=(ProfileKeys)find(a.userScreen,ProfileKeys.class);
                String initial=keyboard.value();
                for(int i=0;i<pairs;i++){
                    press(KEYCODE_BUTTON_X);
                    check(keyboard.value().length()==initial.length()-1,"delete "+keys);
                    press(KEYCODE_BUTTON_A);
                    check(keyboard.value().length()==initial.length()&&keyboard.value().endsWith("a"),"insert "+keys);
                }
            });
            if((offset+pairs)%400==0)line("UI • typed pairs="+(offset+pairs));
        }
        ui(()->{
            press(KEYCODE_BUTTON_X);press(KEYCODE_BUTTON_A);
            ProfileKeys keyboard=(ProfileKeys)find(a.userScreen,ProfileKeys.class);
            String initial=keyboard.value();
            press(KEYCODE_BUTTON_L2);press(KEYCODE_BUTTON_X);press(KEYCODE_BUTTON_R2);
            check(keyboard.value().length()==initial.length()-1&&keyboard.value().endsWith("a"),"cursor");
            press(KEYCODE_BUTTON_START);
            check(find(a.userScreen,ProfileKeys.class)==null,"close keyboard");
            check(((EditText)find(a.userScreen,EditText.class)).getText().toString().endsWith("a"),"input");
            a.userScreen.back();a.userScreen.back();
            check(a.atHome(),"return");
        });
        line("UI • profile editor opened, typed and cancelled");
        touchRail();
        int target=Integer.parseInt(args.getString("presses","40"));
        int batch=8;
        for(int offset=0;offset<target;offset+=batch){
            int amount=Math.min(batch,target-offset);
            ui(()->{
                ArrayList<FrameLayout> cells=a.home.covers;
                int index=selected(cells);
                cells.get(index).requestFocusFromTouch();
                for(int i=0;i<amount;i++){
                    int d=(keys/37%2)==0?1:-1;
                    press(d>0?KEYCODE_DPAD_RIGHT:KEYCODE_DPAD_LEFT,keys%5<2?InputDevice.SOURCE_KEYBOARD:InputDevice.SOURCE_GAMEPAD);
                    index=Math.floorMod(index+d,cells.size());
                    check(selected(cells)==index,"focus "+keys);
                }
            });
            if((offset+amount)%400==0)until(()->a.home.ringAligned(),"mid-run selector");
            if((offset+amount)%200==0)line("UI • rail presses="+(offset+amount));
        }
        line("UI • control="+(target/5*3)+" keyboard="+(target/5*2)+" rail input pairs for complete groups of 5");
        if("yes".equals(args.getString("matrix"))){
            for(int i=0;i<10;i++){
                int direction=(i%2==0?1:-1);
                SystemClock.sleep(350);
                ui(()->{
                    int index=selected(a.home.covers);
                    MotionEvent.PointerProperties info=new MotionEvent.PointerProperties();
                    info.id=0;info.toolType=MotionEvent.TOOL_TYPE_MOUSE;
                    MotionEvent.PointerCoords xy=new MotionEvent.PointerCoords();
                    xy.setAxisValue(MotionEvent.AXIS_VSCROLL,-direction);
                    long t=SystemClock.uptimeMillis();
                    MotionEvent wheel=MotionEvent.obtain(t,t,MotionEvent.ACTION_SCROLL,1,
                        new MotionEvent.PointerProperties[]{info},new MotionEvent.PointerCoords[]{xy},
                        0,0,1f,1f,-1,0,InputDevice.SOURCE_MOUSE,0);
                    try{check(a.dispatchGenericMotionEvent(wheel),"wheel consumed");}
                    finally{wheel.recycle();}
                    check(selected(a.home.covers)==Math.floorMod(index+direction,a.home.covers.size()),"wheel focus");
                });
            }
            line("UI • mouse wheel events=10");
        }
        SystemClock.sleep(1200);
        until(()->a.home.ringAligned(),"selector bounds");
        line("UI • selection geometry verified");
        capture("home");

        ui(()->{a.settings();check(a.panel!=null,"settings");});
        capture("settings");
        for(int i=0;i<5;i++){
            int n=i;ui(()->{check(a.panel.entries[n].performClick(),"setting click");check(a.panel.section==n&&a.panel.entries[n].isShown(),"settings "+n);});
        }
        for(int i=0;i<10;i++){
            int d=i<5?1:-1;
            ui(()->{
                int targetSection=Math.floorMod(a.panel.section+d,a.panel.entries.length);
                press(d>0?KEYCODE_BUTTON_R1:KEYCODE_BUTTON_L1);
                check(a.panel.section==targetSection,"settings shoulder");
            });
        }
        ui(()->{a.closeSettings();a.central(0);});
        for(int i=0;i<a.hub.pages.length;i++){
            int n=i;ui(()->{check(a.hub.tabs[n].performClick(),"section click");check(a.hub.section==n&&a.hub.content.getChildCount()>0,"central "+n);});
        }
        for(int i=0;i<20;i++){
            int d=i<10?1:-1;
            ui(()->{
                int targetSection=Math.floorMod(a.hub.section+d,a.hub.tabs.length);
                press(d>0?KEYCODE_BUTTON_R1:KEYCODE_BUTTON_L1);
                check(a.hub.section==targetSection&&a.hub.tabs[targetSection].isSelected(),"central shoulder");
            });
        }
        ui(()->{a.closeCentral();a.tab(1);check(a.page==1,"library");});
        capture("library");
        ui(()->{a.tab(2);check(a.page==2,"explore");});
        ui(()->{a.tab(0);check(a.atHome(),"back");});
        line("UI • settings, central, library and explore checked. Key pairs="+keys);
    }
    private View row(String name){
        LinearLayout content=a.hub.content;
        for(int i=0;i<content.getChildCount();i++){
            View child=content.getChildAt(i);
            if(name.equals(child.getContentDescription()))return child;
        }
        return null;
    }
    private void mediaTest()throws Exception{
        mediaTest(null);
    }
    private void mediaTest(MediaFixture existing)throws Exception{
        if(!("https://"+MediaFixture.HOST).equals(a.getString(R.string.station_catalog_origin)))return;
        MediaFixture fixture=existing==null?new MediaFixture():existing;
        if(existing==null)fixture.install();
        java.io.File folder=new java.io.File(a.getNoBackupFilesDir(),"psp-"+a.players.storage());
        check(folder.isDirectory()||folder.mkdirs(),"test directory");
        java.io.File part=new java.io.File(folder,MediaFixture.ID+"-"+fixture.sha+".part");
        try(java.io.FileOutputStream out=new java.io.FileOutputStream(part)){
            out.write(fixture.image,0,MediaFixture.START);
        }
        String key=MediaFixture.KEY+MediaFixture.ID;
        String bad=MediaFixture.KEY+MediaFixture.CORRUPT;
        ui(()->{
            a.central(9);
            check(row("Atualizar catálogo").performClick(),"request catalog");
        });
        until(()->row(MediaFixture.TITLE)!=null,"test catalog");
        ui(()->{
            check(row(MediaFixture.TITLE).performClick(),"request item");
            check(row("Teste de corrupção").performClick(),"enqueue");
            check(row("Organizar fila")!=null,"queue visible");
            check(a.prefs.getString("catalog.queue.1","").length()==192,"queue persisted");
        });
        until(()->a.byId(key)!=null&&row("Retomar")!=null,"integrity gate");
        ui(()->{
            check(fixture.ranges.get()==1&&!part.exists(),"resume");
            check(!a.prefs.contains("doc."+bad)&&a.byId(bad)==null,"tampered item rejected");
            check(a.games.contains(a.byId(key)),"registered in library");
            check(row("Descartar download").performClick(),"discard");
            check(!a.prefs.contains("catalog.queue.1"),"queue clean");
        });
        String stored=a.prefs.getString("doc."+key,"");
        check(PspRules.privateCopy(stored),"local path");
        java.io.File file=new java.io.File(folder,stored.substring(PspRules.LOCAL.length()));
        check(file.isFile()&&TransferRules.digest(file).equals(fixture.sha),"final bytes");
        android.graphics.Bitmap embedded=a.art.embedded(key,false);
        check(embedded!=null&&embedded.getWidth()==144,"stored PSP icon");
        java.io.File photo=new java.io.File(a.getCacheDir(),"station-test-cover.png");
        java.nio.file.Files.write(photo.toPath(),fixture.poster);
        a.art.save(key,android.net.Uri.fromFile(photo),0);
        check(a.art.local(key,false)!=null&&a.art.local(key,true)!=null,"custom art for both slots");
        a.art.erase(key);
        check(a.art.local(key,false)==null&&a.art.embedded(key,false)!=null,"restore automatic");
        java.nio.file.Files.delete(photo.toPath());
        line("ART_PASS local PSP icon, photo and restoration");
        ui(()->{a.closeCentral();a.imports.remove(a.byId(key));});
        until(()->a.byId(key)==null&&!a.prefs.contains("doc."+key)&&a.atHome(),"remove");
        check(!file.exists(),"orphan");
        line("UI • synthetic catalog, range resume, queue, integrity failure, local registration and removal verified");
    }
    // Optional local check. Only the original diagnostic program from the Station 0.19 kit is accepted.
    private void pad()throws Exception{
        java.io.File source=new java.io.File(a.getFilesDir(),"pad.iso");
        check("a57097399283a6a338ce0824b349a05fa2021211b4288a512d4edd75ad35a559".equals(TransferRules.digest(source)),"diagnostic hash");
        String key=PspDisc.TEST;
        try(java.io.FileInputStream in=new java.io.FileInputStream(source)){
            check(key.equals(new PspDisc(in.getChannel(),"pad.iso").id),"diagnostic id");
        }
        check(!a.prefs.contains("doc."+key),"diagnostic already exists");
        java.io.File folder=new java.io.File(a.getNoBackupFilesDir(),"psp-"+a.players.storage());
        check(folder.isDirectory()||folder.mkdirs(),"diagnostic directory");
        String filename=UUID.randomUUID()+".iso";
        java.io.File dest=new java.io.File(folder,filename);
        java.nio.file.Files.copy(source.toPath(),dest.toPath());
        int visits=a.journal.visits(key);
        ui(()->{
            a.prefs.edit().putString("doc."+key,PspRules.LOCAL+filename).putString("label."+key,"Station Pad")
              .putBoolean("add."+key,true).apply();a.scan();
        });
        until(()->a.hasWindowFocus()&&a.atHome()&&a.byId(key)!=null,"diagnostic discovery");
        ui(()->a.launch(a.byId(key)));
        until(()->a.journal.visits(key)>visits,"PSP activity");
        line("PSP • dispatched. Inspect display and send BACK on the AVD.");
        until(()->a.atHome()&&a.hasWindowFocus()&&key.equals(a.selected),"diagnostic return");
        ui(()->a.imports.remove(a.byId(key)));
        until(()->a.byId(key)==null,"remove diagnostic");
        check(!dest.exists(),"diagnostic cleanup");
        line("PSP • return and cleanup verified");
    }
    private void gameCycle(){
        String fixture=getContext().getPackageName();
        until(()->a.hasWindowFocus()&&a.atHome()&&a.byId(fixture)!=null&&
            a.classified.contains(fixture)&&a.games.contains(a.byId(fixture)),"installed game discovery");
        int before=a.journal.visits(fixture);
        ui(()->{
            MainActivity.Entry e=a.byId(fixture);
            check(!a.flag("add.",fixture)&&e.component!=null,"automatic classification");
            a.launch(e);a.launch(e);
            check(a.launcher.busy(),"launch state");
        });
        if("yes".equals(args.getString("tour")))photo("18-iniciando",520);
        until(()->a.journal.visits(fixture)>before&&a.hasWindowFocus()&&a.atHome(),"game return");
        ui(()->{
            check(a.journal.visits(fixture)==before+1,"double dispatch");
            check(a.selected.equals(fixture)&&a.byId(fixture)!=null,"game restored");
        });
        line("UI • installed game detected, double activation suppressed, history and return verified");
    }
    private void capture(String label){
        if(!"yes".equals(args.getString("screens")))return;
        until(()->a.hasWindowFocus()&&a.window.isShown()&&!a.window.isLayoutRequested()&&
                ("settings".equals(label)?a.panel!=null&&a.panel.getAlpha()>.99f&&a.panel.getWidth()>0:
                a.hub==null&&a.panel==null&&a.home.isShown()&&a.page==("home".equals(label)?0:1)),"ready "+label);
        // Wait for rendered frames, not a fixed delay on a potentially slow virtual GPU.
        for(int pass=0;pass<3;pass++){
            java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);
            ui(()->{
                View root=a.window;
                if(Build.VERSION.SDK_INT>=29&&root.isHardwareAccelerated())
                    root.getViewTreeObserver().registerFrameCommitCallback(done::countDown);
                else root.postOnAnimation(()->root.postOnAnimation(done::countDown));
                root.invalidate();
            });
            try{check(done.await(90,java.util.concurrent.TimeUnit.SECONDS),"frame "+label);}
            catch(InterruptedException ex){throw new AssertionError(ex);}
        }
        SystemClock.sleep(250);
        android.graphics.Bitmap picture=getUiAutomation().takeScreenshot();
        check(picture!=null,"capture "+label);
        try(java.io.FileOutputStream dst=getTargetContext().openFileOutput(label+".png",0)){
            check(picture.compress(android.graphics.Bitmap.CompressFormat.PNG,100,dst),"png");
        }catch(java.io.IOException ex){throw new AssertionError(ex);}
        finally{picture.recycle();}
    }
    private int selected(ArrayList<FrameLayout> cells){
        int found=-1;
        for(int i=0;i<cells.size();i++)if(cells.get(i).isSelected()){check(found==-1,"multiple selected");found=i;}
        check(found>=0,"no selection");return found;
    }
    private View find(View v,Class<?> type){
        if(type.isInstance(v))return v;
        if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){View child=find(g.getChildAt(i),type);if(child!=null)return child;}
        return null;
    }
    private View button(View root,String label){
        if(root instanceof Button b&&label.contentEquals(b.getText()))return b;
        if(root instanceof ViewGroup group){
            for(int i=0;i<group.getChildCount();i++){
                View found=button(group.getChildAt(i),label);if(found!=null)return found;
            }
        }
        return null;
    }
    private void click(String label){
        View item=button(a.dialog.getWindow().getDecorView(),label);
        check(item!=null&&item.isEnabled()&&item.performClick(),"action "+label);
    }
    private void typeCode(String digits){
        for(int i=0;i<digits.length();i++)click(digits.substring(i,i+1));
        click("Confirmar");
    }
    private void pin(){
        int slot=a.players.active;
        SharedPreferences db=a.getSharedPreferences("station.locks",0);
        int id=a.players.storage();
        check(!a.access.locked(slot),"clean profile");
        ui(()->{a.access.options();typeCode("7148");typeCode("7148");});
        until(()->a.access.locked(slot)&&a.dialog!=null&&button(a.dialog.getWindow().getDecorView(),"Alterar PIN")!=null,"PIN saved");
        check(!db.getString("lock."+id,"").equals("7148"),"no plain PIN");
        ui(()->{
            click("Permitir só Favoritos e bloquear loja");
            check(a.access.limited(),"restrictions");
            a.tab(2);check(a.page==0,"store blocked");
            a.launch(a.byId(getContext().getPackageName()));check(!a.launcher.busy(),"app blocked");
            a.showUsers(false,false,null);a.enter(slot);typeCode("8111");
        });
        until(()->db.getInt("fails."+id,0)==1,"refusal");
        check(a.userScreen!=null&&a.dialog!=null&&a.arrival==null,"still locked");
        SystemClock.sleep(1050);
        ui(()->typeCode("7148"));
        until(()->a.atHome()&&a.hasWindowFocus(),"correct PIN");
        ui(()->{a.access.options();typeCode("7148");});
        until(()->a.dialog!=null&&button(a.dialog.getWindow().getDecorView(),"Desativar PIN e restrições")!=null,"manage");
        ui(()->click("Desativar PIN e restrições"));
        until(()->a.atHome()&&!a.access.limited()&&!a.access.locked(slot),"unlocked");
        line("UI • PIN creation, wrong and correct entry, restrictions, store and launch gates verified");
    }
    private void guest(){
        int id=a.players.storage();
        String family=Players.library(id);
        SharedPreferences owner=a.getSharedPreferences(family,0);
        owner.edit().putString("lab.marker","primary").apply();
        ActivityMonitor monitor=addMonitor(MainActivity.class.getName(),null,false);
        ui(()->a.access.guest());
        Activity guest=waitForMonitorWithTimeout(monitor,45000);removeMonitor(monitor);
        check(guest!=null&&guest!=a,"guest recreate");
        a=(MainActivity)guest;
        until(()->a.hasWindowFocus()&&a.loaded&&a.atHome(),"guest active");
        int temp=a.players.storage();
        check(a.players.isGuest()&&temp!=id&&!a.prefs.contains("lab.marker"),"isolated guest");
        a.prefs.edit().putString("lab.marker","temporary").apply();
        ActivityMonitor back=addMonitor(MainActivity.class.getName(),null,false);
        ui(()->{a.profileMenu();click("Encerrar e limpar");});
        Activity previous=waitForMonitorWithTimeout(back,45000);removeMonitor(back);
        check(previous!=null&&previous!=a,"guest return");
        a=(MainActivity)previous;
        until(()->a.hasWindowFocus()&&a.loaded&&!a.switching,"owner ready");
        ui(()->{if(a.userScreen!=null)a.enter(a.players.active);});
        until(()->a.atHome()&&a.home.railSettled(),"owner active");
        check(a.players.storage()==id&&"primary".equals(a.prefs.getString("lab.marker","")),"owner preserved");
        check(!a.getSharedPreferences(Players.library(temp),0).contains("lab.marker")&&a.players.guest()<0,"guest cleared");
        owner.edit().remove("lab.marker").apply();
        line("UI • guest entered, owner data isolated, guest removed, original profile restored");
    }
    private void storeAndFolders(){
        ui(()->{
            MainActivity.Entry e=a.byId(getContext().getPackageName());
            a.folderMenu(e);click("Campanha");check(a.prefs.getInt("folder."+e.id,0)==3,"move to folder");
            a.tab(1);a.folderMenu(null);click("Campanha");check(a.folder==3,"folder");
            a.folderMenu(e);click("Remover da pasta");check(a.prefs.getInt("folder."+e.id,0)==0,"remove from folder");
            a.tab(2);
        });
        for(int group=0;group<=6;group++){
            int index=group;
            ui(()->{a.catalogFilter=index;a.render();});
            until(()->a.page==2&&!a.home.isLayoutRequested()&&a.home.getChildCount()>2,"store section "+group);
        }
        ui(()->{a.catalogFilter=0;a.tab(0);});
        until(()->a.hasWindowFocus()&&a.atHome()&&a.home.railSettled(),"back from shelf");
        line("UI • all seven store filters and library folder lifecycle verified");
    }
    private void profiles(){
        SharedPreferences preferences=getTargetContext().getSharedPreferences("station-lab-only",0);
        preferences.edit().clear().apply();
        HashSet<Integer> seen=new HashSet<>();
        for(int k=0;k<150;k++){
            Players u=new Players(preferences);
            check(u.count()==1&&u.active==0,"profile leftover "+k);
            check(u.save(1,"Extra "+k,k%5).isEmpty(),"new profile");
            check(u.save(2,"Colega "+k,(k+1)%5).isEmpty(),"second profile");
            int before=u.storage(1),id=u.storage(2);
            check(before!=id&&seen.add(before)&&seen.add(id),"permanent IDs");
            check(u.activate(2),"activation");
            u=new Players(preferences);
            check(u.active==2&&u.save(2,"Teste "+k,1).isEmpty(),"edit");
            check(!u.save(1,"TESTE "+k,4).isEmpty(),"duplicate");
            check(u.remove(1),"remove first");
            u=new Players(preferences);
            check(u.active==1&&u.storage()==id&&u.name(1).equals("Teste "+k),"preserve slot");
            check(u.addGuest(),"new guest");
            u=new Players(preferences);
            check(u.isGuest()&&seen.add(u.storage())&&u.remove(u.active),"end guest");
            u=new Players(preferences);
            check(!u.isGuest()&&u.storage()==id&&u.remove(1),"recover original");
        }
        preferences.edit().clear().apply();
        line("ANDROID preferences • 150 profile scenarios and temporary sessions verified");
    }
    private void stress(){
        profiles();
        ui(()->{
            a.controls.put("",InputRules.Option.REDUCE,1);
            a.controls.put("",InputRules.Option.WHEEL_SPEED,2);
            a.home.refresh(Rail.Tool.LIBRARY);
        });
        until(()->a.atHome()&&a.hasWindowFocus()&&a.home.railSettled(),"stress alignment");
        for(int b=0;b<150;b++){
            ui(()->{
                ArrayList<FrameLayout> cells=a.home.covers;
                View small=cells.get(0);
                RailView rv=(RailView)small.getParent().getParent();
                int step=small.getWidth()+((LinearLayout.LayoutParams)small.getLayoutParams()).rightMargin;
                float x=rv.getWidth()/2f,y=rv.getHeight()/2f;
                int slop=ViewConfiguration.get(a).getScaledTouchSlop();
                for(int j=0;j<10;j++){
                    int before=selected(cells),direction=j%2==0?1:-1;
                    float target=x-direction*(step+slop);
                    long t=SystemClock.uptimeMillis()-130;
                    for(int i=0;i<4;i++){
                        MotionEvent m=MotionEvent.obtain(t,t+(i==3?130:i*16),i==0?MotionEvent.ACTION_DOWN:
                            i==3?MotionEvent.ACTION_UP:MotionEvent.ACTION_MOVE,i==0?x:i==1?(x+target)/2:target,y,0);
                        m.setSource(InputDevice.SOURCE_TOUCHSCREEN);
                        try{rv.dispatchTouchEvent(m);}finally{m.recycle();}
                    }
                    check(selected(cells)==before+direction,"finger step "+before+" -> "+selected(cells));
                }
            });
            SystemClock.sleep(14);
            if((b+1)%30==0)line("UI • touch drag sequences="+(b+1)*10);
        }
        until(()->a.home.railSettled(),"drag settled");
        for(int j=0;j<1500;j++){
            int direction=j%2==0?1:-1;
            SystemClock.sleep(107);
            ui(()->{
                int before=selected(a.home.covers);
                MotionEvent.PointerProperties p=new MotionEvent.PointerProperties();
                p.id=0;p.toolType=MotionEvent.TOOL_TYPE_MOUSE;
                MotionEvent.PointerCoords xy=new MotionEvent.PointerCoords();
                xy.setAxisValue(MotionEvent.AXIS_VSCROLL,-direction);
                long t=SystemClock.uptimeMillis();
                MotionEvent m=MotionEvent.obtain(t,t,MotionEvent.ACTION_SCROLL,1,
                    new MotionEvent.PointerProperties[]{p},new MotionEvent.PointerCoords[]{xy},0,0,1f,1f,-1,0,InputDevice.SOURCE_MOUSE,0);
                try{check(a.dispatchGenericMotionEvent(m),"wheel dispatch");}finally{m.recycle();}
                check(selected(a.home.covers)==before+direction,"wheel step");
            });
            if((j+1)%250==0)line("UI • additional wheel steps="+(j+1));
        }
        ui(()->a.controls.put("",InputRules.Option.WHEEL_SPEED,1));
        for(int i=1;i<=142;i++){
            gameCycle();
            if(i%20==0)line("UI • additional fixture cycles="+i);
        }
        ui(()->a.controls.put("",InputRules.Option.REDUCE,0));
        line("UI • verified device totals: 143 launches with return, 1500 drag sequences, 1510 wheel steps");
    }
    private void photo(String label,long delay){
        SystemClock.sleep(delay);
        android.graphics.Bitmap picture=getUiAutomation().takeScreenshot();
        check(picture!=null,"photo "+label);
        try(java.io.FileOutputStream dst=getTargetContext().openFileOutput(label+".png",0)){
            check(picture.compress(android.graphics.Bitmap.CompressFormat.PNG,100,dst),"png "+label);
        }catch(java.io.IOException ex){throw new AssertionError(ex);}
        finally{picture.recycle();}
        line("screen "+label+" t="+SystemClock.elapsedRealtime());
    }
    private void startHome(){
        a=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        until(()->a.loaded&&a.intro==null&&a.window.getWidth()>0,"ready");
        ui(()->{if(a.userScreen!=null)a.enter(a.players.active);});
        until(()->a.hasWindowFocus()&&a.atHome()&&a.home.railSettled(),"ready after login");
    }
    private void waitForShelf(String label){
        until(()->a.hasWindowFocus()&&a.loaded&&a.atHome()&&a.home.railSettled()&&
               a.home.profileButton!=null&&a.home.profileButton.getAlpha()==1f,label);
        check(a.arrival==null&&!a.switching&&a.userScreen==null,label+" cleanup");
        check(a.menuLayer.getAlpha()==1f&&a.menuLayer.getLayerType()==View.LAYER_TYPE_NONE&&
                a.menuLayer.getDescendantFocusability()!=ViewGroup.FOCUS_BLOCK_DESCENDANTS&&
                a.menuLayer.getImportantForAccessibility()!=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS,
                label+" shelf restored");
    }
    private void picker(){
        ui(()->a.showUsers(true,false,null));
        until(()->a.userScreen!=null&&a.userScreen.findFocus()!=null&&a.userScreen.getWidth()>0,"chooser focus");
    }
    private void login(){
        Players profiles=new Players(getTargetContext().getSharedPreferences("players",0));
        check(profiles.save(0,"Piloto",2).isEmpty()&&profiles.save(1,"Luna",1).isEmpty(),"lab profiles");
        a=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        until(()->a.hasWindowFocus()&&a.loaded&&a.intro==null&&a.userScreen!=null&&a.userScreen.findFocus()!=null,"first focus");
        SystemClock.sleep(550);
        ui(()->{
            press(KEYCODE_BUTTON_A);
            ProfileArrival one=a.arrival;
            check(one!=null&&a.switching&&!a.atHome()&&a.userScreen==null,"animated confirmation");
            check(one.getContentDescription().toString().equals("Entrando como Piloto"),"correct name");
            for(int i=0;i<8;i++){
                press(KEYCODE_ENTER,InputDevice.SOURCE_KEYBOARD);press(KEYCODE_BUTTON_A);
                press(KEYCODE_DPAD_RIGHT,InputDevice.SOURCE_DPAD);
                long now=SystemClock.uptimeMillis();
                for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}){
                    MotionEvent e=MotionEvent.obtain(now,now,action,80,50,0);
                    try{check(a.dispatchTouchEvent(e),"blocked tap");}finally{e.recycle();}
                }
            }
            check(one==a.arrival&&!a.launcher.busy()&&a.page==0&&a.dialog==null,"no repeat");
        });
        photo("entry",760);
        waitForShelf("first arrival");
        line("UI • single arrival, repeated keys and taps consumed, profile button restored");
        picker();
        ui(()->{
            press(KEYCODE_ENTER,InputDevice.SOURCE_KEYBOARD);
            check(a.arrival!=null,"keyboard entrance");
            press(KEYCODE_ESCAPE,InputDevice.SOURCE_KEYBOARD);
            check(a.arrival==null&&a.atHome()&&!a.isFinishing(),"skip once");
        });
        waitForShelf("skip");
        ui(()->a.controls.put("",InputRules.Option.REDUCE,1));
        picker();
        ui(()->{
            press(KEYCODE_DPAD_CENTER,InputDevice.SOURCE_DPAD);
            check(a.atHome()&&a.arrival==null,"reduced motion instant");
            a.controls.put("",InputRules.Option.REDUCE,0);
        });
        waitForShelf("reduced");
        picker();
        ui(()->{a.userScreen.back();check(a.atHome()&&a.arrival==null,"cancel without entrance");});
        waitForShelf("cancel");
        line("UI • keyboard, skip, reduced motion, cancel verified");
        picker();
        ActivityMonitor monitor=addMonitor(MainActivity.class.getName(),null,false);
        ui(()->{press(KEYCODE_DPAD_RIGHT);press(KEYCODE_BUTTON_A);});
        Activity another=waitForMonitorWithTimeout(monitor,25000);removeMonitor(monitor);
        check(another!=null&&another!=a,"switch recreation");a=(MainActivity)another;
        check(a.players.active==1&&a.players.name(1).equals("Luna"),"new identity");
        ui(()->check(a.arrival!=null&&a.arrival.getContentDescription().toString().equals("Entrando como Luna"),"new portrait"));
        waitForShelf("new profile");
        line("UI • profile change, new name and navigation after recreation verified");
        pin();
        guest();
        waitForShelf("after guest");
        ui(()->{a.players.auto(true);a.controls.put("",InputRules.Option.INTRO,0);});
        // Instrumentation.finish() kills the target immediately. Drain pending apply() writes
        // on this worker, leaving the user's UI thread free and the real checkbox unchanged.
        check(a.getSharedPreferences("players",0).edit().commit()&&a.prefs.edit().commit(),"settings persisted");
        check(a.players.auto(),"automatic enabled");
        line("UI • automatic login enabled for cold start");
    }
    // A separate, deterministic preview. Sample the real Android surface at 60 instants/s.
    // The signed pilot's screenrecord remains independent and runs on the system clock.
    private void sampleArrival() throws Exception{
        startHome();picker();
        photo("before-entry",660);
        ProfileArrival[] overlay={null};
        ui(()->{
            press(KEYCODE_BUTTON_A);
            ProfileArrival view=a.arrival;
            check(view!=null,"preview overlay");
            overlay[0]=view;
            view.clock.addListener(new android.animation.AnimatorListenerAdapter(){
                @Override public void onAnimationStart(android.animation.Animator anim){anim.pause();}
            });
        });
        ProfileArrival view=overlay[0];
        until(()->view.clock.isPaused()&&a.home.profileButton.getWidth()>0,"preview ready");
        int count=Math.round(ArrivalMotion.DURATION_MS*60f/1000);
        try(java.util.zip.ZipOutputStream output=new java.util.zip.ZipOutputStream(
                getTargetContext().openFileOutput("frames.zip",0))){
            output.setLevel(0);
            for(int i=0;i<count;i++){
                float phase=i/(float)count;
                java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);
                ui(()->{
                    check(a.arrival==view&&view.clock.isPaused(),"preview active");
                    view.clock.setCurrentFraction(phase);
                    view.postOnAnimation(()->view.postOnAnimation(()->view.postOnAnimation(done::countDown)));
                });
                check(done.await(5,java.util.concurrent.TimeUnit.SECONDS),"presented preview");
                SystemClock.sleep(38);
                android.graphics.Bitmap screen=getUiAutomation().takeScreenshot();
                check(screen!=null&&screen.getWidth()>screen.getHeight(),"preview dimensions");
                output.putNextEntry(new java.util.zip.ZipEntry(String.format(Locale.ROOT,"%03d.jpg",i)));
                try{check(screen.compress(android.graphics.Bitmap.CompressFormat.JPEG,96,output),"preview encoding");}
                finally{screen.recycle();}
                output.closeEntry();
            }
        }
        ui(view::finish);
        waitForShelf("end of preview");
        photo("after-entry",650);
        line("Preview • "+count+" sampled frames. Not a device FPS measurement.");
    }
    private void tour(){
        Players u=new Players(getTargetContext().getSharedPreferences("players",0));
        check(u.save(0,"Piloto",2).isEmpty()&&u.save(1,"Luna",1).isEmpty()&&u.save(2,"Leo",3).isEmpty(),"lab users");
        a=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        // The instrumentation startup barrier can return after the launch animation.
        until(()->a.loaded&&a.intro==null,"first boot finished");
        ui(()->a.previewIntro());
        photo("01-abertura",1740);
        until(()->a.loaded&&a.intro==null&&a.userScreen!=null,"picker");
        photo("02-perfis",980);
        ui(()->press(KEYCODE_DPAD_RIGHT));SystemClock.sleep(620);
        ui(()->press(KEYCODE_DPAD_LEFT));SystemClock.sleep(550);
        ui(()->a.enter(0));
        until(()->a.hasWindowFocus()&&a.atHome()&&a.home.railSettled(),"home");
        ui(()->a.home.refresh(Rail.Tool.WELCOME));
        photo("03-inicio",1260);
        ui(()->a.step(-1));SystemClock.sleep(850);
        ui(()->a.step(1));SystemClock.sleep(730);
        ui(()->a.tab(2));photo("04-em-alta",1120);
        ui(()->{a.catalogFilter=1;a.render();});photo("05-selecao",1180);
        ui(()->{a.catalogFilter=2;a.render();});photo("06-psp",1100);
        ui(()->{a.catalogFilter=3;a.render();});photo("06-ps-dois",1200);
        ui(()->a.tab(1));photo("07-biblioteca",1000);
        ui(()->a.tab(0));SystemClock.sleep(840);
        ui(()->a.quick());photo("08-rapido",1030);
        ui(()->a.dialog.dismiss());SystemClock.sleep(610);
        ui(()->a.settings());photo("09-controle",1100);
        ui(()->a.panel.entries[1].performClick());photo("10-teclado",1020);
        ui(()->a.panel.entries[2].performClick());photo("11-mouse",1020);
        ui(()->a.panel.entries[3].performClick());photo("12-som",1000);
        ui(()->{a.closeSettings();a.central(0);});photo("13-central",1070);
        ui(()->a.hub.show(2));photo("14-trofeus",1000);
        ui(()->a.hub.show(10));photo("15-amigos",1020);
        ui(()->{a.closeCentral();a.showUsers(true,true,null);});photo("16-editar",1040);
        ui(()->press(KEYCODE_BUTTON_START));photo("17-digitar",1000);
        ui(()->{a.userScreen.back();a.userScreen.back();a.userScreen.back();});
        until(()->a.atHome()&&a.hasWindowFocus(),"return to home");
        SystemClock.sleep(1000);
        gameCycle();photo("18-voltar",2940);
        ui(()->a.home.refresh(Rail.Tool.WELCOME));SystemClock.sleep(850);
        touchRail();SystemClock.sleep(1100);
        ui(()->a.home.refresh(Rail.Tool.WELCOME));SystemClock.sleep(1300);
    }
    private void onlineShot(String name)throws Exception{
        SystemClock.sleep(450);
        android.graphics.Bitmap b=getUiAutomation().takeScreenshot();
        check(b!=null,"screenshot "+name);
        try(java.io.FileOutputStream out=a.openFileOutput("check-"+name+".jpg",0)){
            android.graphics.Bitmap scaled=android.graphics.Bitmap.createScaledBitmap(b,800,Math.round(b.getHeight()*800f/b.getWidth()),true);
            check(scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG,85,out),"preview");
            if(scaled!=b)scaled.recycle();
        }finally{b.recycle();}
    }
    private void onlineTest()throws Exception{
        ui(()->new StationPadLab().run(getTargetContext()));
        line("PAD_TRANSITIONS_PASS 1200");
        MediaFixture fixture=new MediaFixture();
        byte[] all=fixture.list;
        fixture.list="{\"schema\":1,\"games\":[]}".getBytes("UTF-8");
        fixture.install();
        startHome();
        ui(()->a.tab(1));
        until(()->!a.room.catalog.unavailable(),"initial sync");
        ui(()->{
            a.lookup(false);
            EditText edit=(EditText)find(a.dialog.getWindow().getDecorView(),EditText.class);
            edit.setText("cOrruPCao");
        });
        long now=SystemClock.elapsedRealtime();
        fixture.list=all;
        until(()->{
            ListView list=(ListView)find(a.dialog.getWindow().getDecorView(),ListView.class);
            return list.getCount()==1&&list.getItemAtPosition(0).toString().contains("Teste de corrupção");
        },"search while publishing");
        line("SEARCH_APPEARED_MS "+(SystemClock.elapsedRealtime()-now));
        onlineShot("search");
        ui(()->{a.dialog.dismiss();a.libraryFilter=4;a.tab(1);});
        until(()->a.home.findViewWithTag(MediaFixture.KEY+MediaFixture.ID)!=null,"library card");
        String titleKey=MediaFixture.KEY+MediaFixture.ID;
        until(()->a.art.covers.get(titleKey)!=null&&a.art.covers.get(MediaFixture.KEY+MediaFixture.CORRUPT)!=null,"artwork loaded");
        check(fixture.previews.get()>0&&a.art.covers.get(titleKey).getWidth()==144,"PSP range thumbnail");
        check(a.art.covers.get(titleKey).getPixel(4,4)!=a.art.covers.get(MediaFixture.KEY+MediaFixture.CORRUPT).getPixel(4,4),"two sources");
        onlineShot("library");
        ui(()->{
            android.view.ViewGroup card=a.home.findViewWithTag(titleKey);
            boolean clicked=false;
            for(int j=0;j<card.getChildCount();j++){
                android.view.View child=card.getChildAt(j);
                if(("Foto de "+MediaFixture.TITLE).contentEquals(String.valueOf(child.getContentDescription())))clicked=child.performClick();
            }
            check(clicked&&a.dialog!=null,"artwork editor");
        });
        onlineShot("editor");
        ui(()->a.dialog.dismiss());
        line("ART_PASS embedded range and catalog PNG, editor");
        fixture.list="{\"schema\":1,\"games\":[]}".getBytes("UTF-8");
        until(()->a.home.findViewWithTag(MediaFixture.KEY+MediaFixture.ID)==null,"withdrawal");
        fixture.list=all;
        until(()->a.home.findViewWithTag(MediaFixture.KEY+MediaFixture.ID)!=null,"republication");
        ui(()->a.tab(0));
        mediaTest(fixture);
        line("ONLINE_UI_PASS");
    }
    private boolean attachedPad(){
        for(int id:InputDevice.getDeviceIds()){
            InputDevice d=InputDevice.getDevice(id);
            if(d!=null&&d.getName().contains("Station QA")&&!d.isVirtual()&&PadRules.direct(d.getSources()))return true;
        }
        return false;
    }
    private void reopenTest()throws Exception{
        startHome();
        String key="@file.psp.store.00000000000000000000000000000306";
        String name="ad8225b9-7da1-4691-a2ec-000000000306.iso";
        java.io.File dir=new java.io.File(a.getNoBackupFilesDir(),"psp-"+a.players.storage());
        check(dir.isDirectory()||dir.mkdirs(),"psp folder");
        java.io.File target=new java.io.File(dir,name);
        check(new java.io.File(a.getFilesDir(),"sprint.iso").renameTo(target),"game fixture");
        check("c5447d69d62cd82d8ececa2e1148f9bd44be40e146686519fd1e5e9ef7e2a273".equals(TransferRules.digest(target)),"original test game only");
        ui(()->{
            a.prefs.edit().putString("doc."+key,PspRules.LOCAL+name).putString("label."+key,"Neon Sprint").putBoolean("add."+key,true).apply();
            a.scan();
        });
        until(()->a.byId(key)!=null&&a.atHome(),"registered");
        java.io.File system=new java.io.File(a.getFilesDir(),"player/memory/PSP/SYSTEM");
        java.io.File ini=new java.io.File(system,"ppsspp.ini");
        for(int i=1;i<=3;i++){
            if(i==3){
                java.io.File gameIni=new java.io.File(system,"STAT00021_ppsspp.ini");
                try(java.io.FileOutputStream out=new java.io.FileOutputStream(gameIni)){
                    out.write("\ufeff[Control]\r\nShowTouchControls = True\r\nTouchButtonOpacity = 65\r\n".getBytes("UTF-8"));
                }
            }
            ui(()->a.launch(a.byId(key)));
            until(()->!a.hasWindowFocus(),"opened PSP");
            SystemClock.sleep(5400);
            check(!a.hasWindowFocus(),"player closed early");
            onlineShot("pad"+i);
            if(i==2){
                line("PAD_CONNECT_REQUEST");
                for(int n=0;n<35&&!attachedPad();n++)SystemClock.sleep(100);
                if(attachedPad()){
                    SystemClock.sleep(900);
                    onlineShot("physical");
                    line("PAD_DETECTED");
                }else line("PAD_DEVICE_UNAVAILABLE");
                line("PAD_DISCONNECT_REQUEST");
                until(()->!attachedPad(),"device removed");
                SystemClock.sleep(2200);
                check(!a.hasWindowFocus(),"game remains active");
                onlineShot("touchback");
            }
            String text=new String(java.nio.file.Files.readAllBytes(ini.toPath()),"UTF-8");
            check(text.contains("ShowTouchControls = False")&&text.contains("TouchButtonOpacity = 0"),"native settings "+i);
            if(i==3){
                String overrides=new String(java.nio.file.Files.readAllBytes(new java.io.File(system,"STAT00021_ppsspp.ini").toPath()),"UTF-8");
                check(overrides.contains("ShowTouchControls = False"),"per game setting");
            }
            sendKeyDownUpSync(KEYCODE_BACK);
            until(()->a.hasWindowFocus()&&a.atHome()&&!a.launcher.busy(),"returned "+i);
            SystemClock.sleep(900);
            line("REOPEN_PASS "+i);
        }
    }
    PairActivity duo;
    private void duoKey(int p,int key)throws Exception{
        int device=duo.lane[p].p;
        ui(()->{
            check(!duo.closing,"pair active");
            int id=duo.pads.seats.id[device];
            long t=SystemClock.uptimeMillis();
            check(id>=0,"missing device");
            duo.dispatchKeyEvent(new KeyEvent(t,t,ACTION_DOWN,key,0,0,id,0,0,InputDevice.SOURCE_GAMEPAD));
            check(duo.lane[p].last!=0&&duo.lane[1-p].last==0,"isolated input "+p);
        });
        SystemClock.sleep(275);
        ui(()->{
            int id=duo.pads.seats.id[device];long t=SystemClock.uptimeMillis();
            duo.dispatchKeyEvent(new KeyEvent(t,t,ACTION_UP,key,0,0,id,0,0,InputDevice.SOURCE_GAMEPAD));
            check(duo.lane[p].last==0&&duo.lane[1-p].last==0,"release");
        });
        SystemClock.sleep(225);
    }
    private void both(int key)throws Exception{duoKey(0,key);duoKey(1,key);}
    private void duoTest()throws Exception{
        boolean local="yes".equals(args.getString("local"));
        startHome();
        String key="@file.psp.store.00000000000000000000000000000308";
        String name="ad8225b9-7da1-4691-a2ec-000000000308.iso";
        java.io.File dir=new java.io.File(a.getNoBackupFilesDir(),"psp-"+a.players.storage());
        check(dir.isDirectory()||dir.mkdirs(),"folder");
        java.io.File target=new java.io.File(dir,name);
        check(new java.io.File(a.getFilesDir(),"pair.iso").renameTo(target),"game fixture");
        if(!local)check("c5447d69d62cd82d8ececa2e1148f9bd44be40e146686519fd1e5e9ef7e2a273".equals(TransferRules.digest(target)),"test game only");
        ui(()->{
            a.prefs.edit().putString("doc."+key,PspRules.LOCAL+name).putString("label."+key,local?args.getString("fixture","Station Sprint"):"Neon Sprint").putBoolean("add."+key,true).putBoolean("duo."+key,true).apply();
            a.scan();
        });
        until(()->a.byId(key)!=null&&a.atHome(),"registered");
        line("PAIR_ADD");
        for(int i=0;i<80&&PadPair.live().size()<2;i++)SystemClock.sleep(125);
        check(PadPair.live().size()==2,"two Android gamepads "+PadPair.live().size());
        line("PAIR_DETECTED");
        PairMenu[] menu={null};
        ui(()->{
            PairMenu m=menu[0]=new PairMenu(a,a.byId(key));m.show();
            check(m.launch.isEnabled(),"launch");
            int first=m.pads.seats.id[0];m.pads.seats.swap();check(m.pads.seats.id[1]==first,"swap");m.pads.seats.swap();
            Seats.assign(m.pads.map[1],9,8);m.pads.save(a.prefs);
            PadPair stored=new PadPair(a,null,()->{});stored.load(a.prefs);
            check(stored.map[0][9]==9&&stored.map[1][9]==8&&stored.map[1][8]==9,"mapping");
            m.pads.map[1]=Seats.mapping();m.pads.save(a.prefs);
        });
        line("PAIR_VIDEO");SystemClock.sleep(2200);
        ui(()->menu[0].editor(1));SystemClock.sleep(1450);
        ui(()->menu[0].main());SystemClock.sleep(850);
        ActivityMonitor monitor=addMonitor(PairActivity.class.getName(),null,false);
        ui(()->menu[0].launch.performClick());
        duo=(PairActivity)monitor.waitForActivityWithTimeout(20000);removeMonitor(monitor);
        check(duo!=null,"pair activity");
        for(int i=0;i<100;i++){boolean[] ok={false};ui(()->ok[0]=duo.closing||duo.lane[0].ready&&duo.lane[1].ready);if(ok[0])break;SystemClock.sleep(250);}
        ui(()->check(!duo.closing&&duo.lane[0].ready&&duo.lane[1].ready,"both engines"));
        line("PAIR_BOOTED");SystemClock.sleep(local?6400:4800);
        line("SNAP title");
        if(local){
            String steps=args.getString("steps","ssssa");
            int step=0;
            for(char token:steps.toCharArray()){
                if(token!='_'){
                    int code;
                    switch(Character.toLowerCase(token)){
                        case 's':code=KEYCODE_BUTTON_START;break;
                        case 'd':code=KEYCODE_DPAD_DOWN;break;
                        case 'u':code=KEYCODE_DPAD_UP;break;
                        case 'l':code=KEYCODE_DPAD_LEFT;break;
                        case 'r':code=KEYCODE_DPAD_RIGHT;break;
                        case 'b':code=KEYCODE_BUTTON_B;break;
                        default:code=KEYCODE_BUTTON_A;
                    }
                    if(Character.isUpperCase(token))duoKey(0,code);
                    else if(token=='2')duoKey(1,KEYCODE_BUTTON_A);
                    else both(code);
                }
                SystemClock.sleep(1850);line("SNAP n"+(++step));
            }
        }else{
            duoKey(0,KEYCODE_BUTTON_A);SystemClock.sleep(1400);line("SNAP first");
            duoKey(1,KEYCODE_BUTTON_A);SystemClock.sleep(1400);line("SNAP second");
            for(int i=0;i<3;i++){duoKey(0,KEYCODE_DPAD_LEFT);duoKey(1,KEYCODE_DPAD_RIGHT);}
        }
        line("PAIR_INPUT_PASS");int first=duo.pads.seats.id[0];
        line("PAIR_REMOVE_J2");SystemClock.sleep(2200);
        ui(()->check(duo.pads.seats.id[0]==first&&duo.pads.seats.id[1]<0,"disconnect J2"));
        line("PAIR_RECONNECT_J2");SystemClock.sleep(2600);
        ui(()->check(duo.pads.seats.id[0]==first&&duo.pads.seats.ready(),"reconnect J2"));
        line("PAIR_RECONNECT_PASS");duoKey(1,KEYCODE_BUTTON_A);
        line("SNAP final");SystemClock.sleep(900);
        ui(()->duo.finish());
        until(()->a.hasWindowFocus()&&a.atHome()&&!a.launcher.busy(),"exit pair");
    }
    // No commercial image required. Pass synthetic Android events through the actual
    // activity and JNI bridge. The native listener is checked separately on the host.
    private void bt3Test(){
        startHome();
        check(PairBuild.PS2,"missing two-port Play!");
        Context c=getTargetContext();
        com.virtualapplications.play.NativeInterop.setFilesDirPath(c.getFilesDir().getAbsolutePath());
        com.virtualapplications.play.NativeInterop.setCacheDirPath(c.getCacheDir().getAbsolutePath());
        com.virtualapplications.play.NativeInterop.setAssetManager(c.getAssets());
        com.virtualapplications.play.NativeInterop.setContentResolver(c.getContentResolver());
        com.virtualapplications.play.NativeInterop.createVirtualMachine();
        com.virtualapplications.play.SettingsManager.setPreferenceInteger("video.gshandler",0);
        ui(()->{
            PairMenu menu=new PairMenu(a,new MainActivity.Entry(Tenkaichi.USA.id(),Tenkaichi.USA.label(),null));
            menu.show();
            for(Ps2Mode profile:Ps2Mode.values()){
                menu.chooseMode(profile);
                check(PairMenu.mode(a,menu.e)==profile,"profile choice");
                Ps2Player.configure(profile,true);
                check(com.virtualapplications.play.SettingsManager.getPreferenceInteger("station.ee")==(profile==Ps2Mode.COMPAT?0:profile.ordinal()),"native mode");
                check(com.virtualapplications.play.SettingsManager.getPreferenceBoolean("renderer.ramreads.enabled")==profile.readback(true),"native readbacks");
            }
            menu.chooseMode(Ps2Mode.LIGHT);
            Seats seats=menu.pads.seats;
            seats.refresh(Collections.emptyMap());
            seats.refresh(Collections.singletonMap(71,"synthetic-A"));menu.update();
            check(!menu.launch.isEnabled(),"single pad");
            Map<Integer,String> devices=new TreeMap<>();
            devices.put(71,"synthetic-A");devices.put(72,"synthetic-B");seats.refresh(devices);
            menu.update();check(menu.launch.isEnabled(),"duo available");
            menu.editor(1);menu.main();menu.editor(0);menu.main();
            check(menu.launch.isEnabled(),"return after editing both gamepads");
            Ps2Player player=new Ps2Player();
            try{
                for(String name:new String[]{"pair","duo","started","ready"}){
                    java.lang.reflect.Field f=Ps2Player.class.getDeclaredField(name);
                    f.setAccessible(true);
                    if(name.equals("pair"))f.set(player,menu.pads);else f.setBoolean(player,true);
                }
                java.lang.reflect.Field field=Ps2Player.class.getDeclaredField("applied");
                field.setAccessible(true);int[] applied=(int[])field.get(player);
                long now=SystemClock.uptimeMillis();
                for(int i=0;i<256;i++){
                    int k=i%16,j=i/16;
                    int a1=PadPair.codes[k],a2=j==9?KEYCODE_DPAD_CENTER:PadPair.codes[j];
                    for(int action:new int[]{ACTION_DOWN,ACTION_UP}){
                        player.dispatchKeyEvent(new KeyEvent(now,now,action,a1,0,0,71,0,0,InputDevice.SOURCE_GAMEPAD));
                        check(applied[0]==(action==ACTION_DOWN?1<<k:0)&&applied[1]==(action==ACTION_DOWN?0:1<<j),"J1");
                        player.dispatchKeyEvent(new KeyEvent(now,now,action,a2,0,0,72,0,0,InputDevice.SOURCE_GAMEPAD));
                        check(applied[1]==(action==ACTION_DOWN?1<<j:0),"J2");
                    }
                }
                seats.refresh(Collections.singletonMap(71,"synthetic-A"));menu.update();
                check(!menu.launch.isEnabled()&&seats.id[0]==71,"disconnect");
                devices.remove(72);devices.put(74,"synthetic-B");seats.refresh(devices);menu.update();
                check(menu.launch.isEnabled()&&seats.id[1]==74,"reconnect");
            }catch(ReflectiveOperationException e){throw new AssertionError(e);}
            finally{menu.dialog.dismiss();}
        });
        line("PS2 JNI loaded, menu, reconnect, 256 pairs of synthetic buttons");
    }
    // Exercise the same menu, preference lookup and off-line launch as a library download.
    private void repeatPs2()throws Exception{
        startHome();
        String key="@file.ps2.iso.store.30930930930930930930930930930930";
        java.io.File dir=new java.io.File(a.getNoBackupFilesDir(),"psp-"+a.players.storage());
        check(dir.isDirectory()||dir.mkdirs(),"create profile directory");
        java.io.File iso=new java.io.File(dir,UUID.randomUUID()+".ps2.iso");
        try(java.io.InputStream in=getContext().getAssets().open("lab309.iso");java.io.OutputStream out=new java.io.FileOutputStream(iso)){
            byte[] buf=new byte[32768];
            for(int n;(n=in.read(buf))>0;)out.write(buf,0,n);
        }
        ui(()->{
            a.prefs.edit().putString("doc."+key,PspRules.LOCAL+iso.getName()).putString("label."+key,"Station Lab")
              .putBoolean("add."+key,true).putBoolean("bt3."+key,true).putBoolean("vk."+key,false)
              .putInt("speed."+key,0).apply();
            a.scan();
        });
        until(()->a.byId(key)!=null&&a.atHome()&&a.hasWindowFocus(),"offline entry");
        int lap=0;
        boolean recovery=args.containsKey("recover310");
        for(Ps2Mode next:recovery?new Ps2Mode[]{Ps2Mode.LIGHT,Ps2Mode.COMPAT}:new Ps2Mode[]{Ps2Mode.LIGHT,Ps2Mode.LOW,Ps2Mode.ORIGINAL,Ps2Mode.LIGHT}){
            waitForShelf("ready to launch");
            ui(()->a.launch(a.byId(key)));
            until(()->a.dialog!=null&&a.dialog.isShowing()&&a.dialog.getWindow().getDecorView().hasWindowFocus(),"performance dialog");
            ui(()->{
                if(!recovery||next!=Ps2Mode.COMPAT)click(next.label);
                check(PairMenu.mode(a,a.byId(key))==next,"saved profile");
                click("Jogar solo");
            });
            until(()->a.launcher.busy(),"start triggered");
            until(()->!a.hasWindowFocus(),"player window");
            if(recovery&&lap==0){
                // Instrumentation only. Simulate loss of our own PS2 process after boot.
                SystemClock.sleep(9000);
                int child=-1;
                for(ActivityManager.RunningAppProcessInfo proc:a.getSystemService(ActivityManager.class).getRunningAppProcesses()){
                    if(proc.uid==android.os.Process.myUid()&&proc.processName.equals(a.getPackageName()+":ps2"))child=proc.pid;
                }
                check(child>0&&child!=android.os.Process.myPid(),"child is active");
                line("STATION_310_LOSS_SIMULATION");
                android.os.Process.killProcess(child);
            }
            until(()->a.hasWindowFocus()&&a.atHome(),"back at library");
            if(recovery){
                check(iso.isFile()&&a.prefs.contains("doc."+key),"file preserved");
                if(lap==0){
                    check(a.prefs.contains("ps2.issue."+key)&&PairMenu.mode(a,a.byId(key))==Ps2Mode.COMPAT,"recovery choice");
                    line("STATION_310_RECOVERED file=present EE=100");
                }else check(!a.prefs.contains("ps2.issue."+key),"normal back");
            }
            line("Library returned lap "+(++lap)+" EE="+next.percent);
            SystemClock.sleep(3100);
        }
        waitForShelf("final");
    }
    private void bootTest()throws Exception{
        startHome();
        java.io.File dir=new java.io.File(a.getNoBackupFilesDir(),"psp-309");
        check(dir.isDirectory()||dir.mkdirs(),"private test dir");
        java.io.File iso=new java.io.File(dir,"test.ps2.iso");
        try(java.io.InputStream in=getContext().getAssets().open("lab309.iso");java.io.OutputStream out=new java.io.FileOutputStream(iso)){
            byte[] buf=new byte[32768];
            for(int n;(n=in.read(buf))>0;)out.write(buf,0,n);
        }
        String token=args.getString("speed");
        Intent game=new Intent(a,Ps2Player.class).putExtra("speed",Integer.parseInt(token)).putExtra("vk",args.containsKey("vk310"))
            .putExtra("game",iso.getAbsolutePath()).putExtra("discKey","@file.ps2.iso.lab309")
            .putExtra("meter",true).putExtra("solo",true);
        ui(()->a.startActivity(game));
        until(()->!a.hasWindowFocus(),"enter PS2 process");
        until(()->a.hasWindowFocus(),"return to launcher");
        line("PS2 process returned, mode="+token);
        // finishInstrumentation force-stops all target processes. Give the VM executor time to exit.
        SystemClock.sleep(8000);
    }
    private boolean hasNotice(String channel,int id){
        for(android.service.notification.StatusBarNotification n:getTargetContext()
            .getSystemService(NotificationManager.class).getActiveNotifications())
            if(n.getId()==id&&channel.equals(n.getNotification().getChannelId()))return true;
        return false;
    }
    private void asleep()throws Exception{
        MediaFixture fixture=new MediaFixture();
        fixture.hold=true;fixture.install();startHome();
        until(()->!a.room.catalog.unavailable(),"index");
        java.io.File folder=new java.io.File(a.getNoBackupFilesDir(),"psp-"+a.players.storage());
        check(folder.isDirectory()||folder.mkdirs(),"directory");
        java.io.File part=new java.io.File(folder,MediaFixture.ID+"-"+fixture.sha+".part");
        try(java.io.FileOutputStream out=new java.io.FileOutputStream(part)){
            out.write(fixture.image,0,MediaFixture.START);
        }
        String key=MediaFixture.KEY+MediaFixture.ID;
        ui(()->a.central(9));
        until(()->row(MediaFixture.TITLE)!=null,"download row");
        until(()->a.art.covers.get(key)!=null,"art visible in downloads");
        check(a.art.savedCover(key,fixture.sha)!=null,"offline cover");
        line("STATION_COVER_BEFORE_DOWNLOAD_OK");
        ui(()->check(row(MediaFixture.TITLE).performClick(),"download click"));
        until(()->fixture.waiting&&hasNotice(StationDownloadService.PROGRESS,310),"progress notice");
        check(!a.prefs.contains("doc."+key)&&!hasNotice(StationDownloadService.READY,311),"no premature ready");
        boolean finish=Build.VERSION.SDK_INT>=35;
        if(finish){ui(()->a.finish());until(()->a.isDestroyed(),"exit screen");}
        PowerManager power=getTargetContext().getSystemService(PowerManager.class);
        line("STATION_SCREEN_READY destroyed="+finish);
        until(()->!power.isInteractive(),"display off");
        SystemClock.sleep(1400);
        check(!power.isInteractive()&&fixture.waiting,"hold until display blank");
        fixture.hold=false;
        until(()->a.prefs.contains("doc."+key)&&hasNotice(StationDownloadService.READY,311)&&
            !hasNotice(StationDownloadService.PROGRESS,310),"ready notice and progress removed");
        check(!power.isInteractive(),"installed before wake");
        String saved=a.prefs.getString("doc."+key,"");
        check(PspRules.privateCopy(saved)&&!part.exists()&&!a.prefs.contains("catalog.queue.1"),"atomic import");
        check(fixture.ranges.get()==1&&TransferRules.digest(new java.io.File(folder,saved.substring(PspRules.LOCAL.length()))).equals(fixture.sha),"verified prefix and bytes");
        line("STATION_ASLEEP_VERIFIED ready=1 progress=0 interactive=false");
        until(power::isInteractive,"wake");
        if(finish)startHome();
        else ui(()->{if(a.hub!=null)a.closeCentral();a.tab(0);});
        until(()->a.byId(key)!=null&&!a.games.isEmpty()&&a.games.get(0).id.equals(key)&&a.home.hasRail(),"installed at front");
        check(a.prefs.getLong("downloaded."+key,0)>0,"creation time");
        until(()->a.art.covers.get(key)!=null,"offline tile");
        line("STATION_HOME_DOWNLOAD_OK first=1 cover=1");
        java.io.ByteArrayOutputStream copy=new java.io.ByteArrayOutputStream();
        try(java.io.InputStream in=new java.io.FileInputStream(new java.io.File(folder,saved.substring(PspRules.LOCAL.length())))){
            GameImports.copyOffline(in,copy,fixture.image.length,a.prefs.getString("download.digest."+key,""),x->{});
        }
        check(Arrays.equals(copy.toByteArray(),fixture.image),"local backup");
        try{
            GameImports.copyOffline(new java.io.ByteArrayInputStream(fixture.image),new java.io.ByteArrayOutputStream(),fixture.image.length,"bad",x->{});
            throw new AssertionError("unverified copy");
        }catch(java.io.IOException expected){}
        line("STATION_BACKUP_OK copied and verified");
        ui(()->a.central(9));
        until(()->!a.room.catalog.unavailable()&&row("Teste de corrupção")!=null,"catalog back after recreation");
        ui(()->check(row("Teste de corrupção").performClick(),"request invalid file"));
        until(()->row("Retomar")!=null,"bad content rejected");
        check(!a.prefs.contains("doc."+MediaFixture.KEY+MediaFixture.CORRUPT),"invalid rejected");
        ui(()->check(row("Descartar download").performClick(),"clear failed"));
        check(!a.prefs.contains("catalog.queue.1"),"discard failed item");
        line("STATION_CORRUPT_REJECTED");
    }
    @Override public void onStart(){
        Bundle b=new Bundle();
        try{
            line("API "+Build.VERSION.SDK_INT+" "+Build.MODEL);
            if(args.containsKey("screen310")){asleep();b.putString("stream","STATION_SCREEN_PASS\n");finish(Activity.RESULT_OK,b);return;}
            if(args.containsKey("repeatPS2")){repeatPs2();b.putString("stream","STATION_REPEAT_OK\n");finish(Activity.RESULT_OK,b);return;}
            if(args.containsKey("speed")){bootTest();b.putString("stream","STATION_RETURN_OK\n");finish(Activity.RESULT_OK,b);return;}
            if("yes".equals(args.getString("bt3"))){bt3Test();b.putString("stream","STATION_BT3_PASS\n");finish(Activity.RESULT_OK,b);return;}
            if("yes".equals(args.getString("duo"))){duoTest();b.putString("stream","STATION_PAIR_PASS\n");finish(Activity.RESULT_OK,b);return;}
            if("yes".equals(args.getString("online"))){
                onlineTest();b.putString("stream","STATION_ONLINE_PASS\n");finish(Activity.RESULT_OK,b);return;
            }
            if("yes".equals(args.getString("reopen"))){
                reopenTest();b.putString("stream","STATION_REOPEN_PASS\n");finish(Activity.RESULT_OK,b);return;
            }
            if("yes".equals(args.getString("controls"))){
                ui(()->new StationPadLab().run(getTargetContext()));
                b.putString("stream","STATION_CONTROLS_PASS\n");finish(Activity.RESULT_OK,b);return;
            }
            if("yes".equals(args.getString("sample"))){
                sampleArrival();b.putString("stream","STATION_SAMPLE_PASS\n");finish(Activity.RESULT_OK,b);return;
            }
            if("yes".equals(args.getString("login"))){
                login();b.putString("stream","STATION_LOGIN_PASS\n");finish(Activity.RESULT_OK,b);return;
            }
            if("yes".equals(args.getString("tour"))){
                tour();b.putString("stream","STATION_TOUR_PASS\n");finish(Activity.RESULT_OK,b);return;
            }
            if("yes".equals(args.getString("longrun")))startHome();
            else{rules();screen();if("yes".equals(args.getString("pad")))pad();else{gameCycle();mediaTest();if("yes".equals(args.getString("stress"))){storeAndFolders();pin();guest();stress();}}}
            long end=SystemClock.elapsedRealtime()+1000L*Integer.parseInt(args.getString("soak","0"));
            int loops=0;
            while(SystemClock.elapsedRealtime()<end){
                ui(()->{
                    check(a.atHome(),"soak home");
                    int index=selected(a.home.covers);
                    a.home.covers.get(index).requestFocusFromTouch();
                    press(KEYCODE_DPAD_RIGHT);
                    check(selected(a.home.covers)==(index+1)%a.home.covers.size(),"soak focus");
                });
                SystemClock.sleep(1700);
                if(++loops%60==0)line("soak cycles="+loops+" heapKiB="+(Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory())/1024);
                if(loops%120==0)gameCycle();
            }
            line("completed cycles="+loops);
            b.putString("stream","STATION_PASS cases="+cases+" model="+operations+" keys="+keys+"\n");
            finish(Activity.RESULT_OK,b);
        }catch(Throwable t){
            b.putString("stream","STATION_FAIL "+android.util.Log.getStackTraceString(t)+"\n");
            finish(Activity.RESULT_CANCELED,b);
        }
    }
}
