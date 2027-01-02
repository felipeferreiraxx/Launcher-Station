package app.launcherstation.mobile;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.view.ViewTreeObserver;
import android.widget.ImageView;

/** Decode only tiles intersecting the viewport. A scrolled-out tile drops its bitmap. */
@android.annotation.SuppressLint("ViewConstructor")
final class GameCover extends ImageView implements ViewTreeObserver.OnScrollChangedListener {
    private final MainActivity host;
    private final MainActivity.Entry item;
    private final StationCatalog.Item remote;
    private final Rect visible=new Rect();
    private volatile int generation;
    private boolean requested;
    private final Runnable refresh=this::update;

    GameCover(MainActivity h,MainActivity.Entry e){
        this(h,e,null);
    }
    GameCover(MainActivity h,MainActivity.Entry e,StationCatalog.Item online){
        super(h);host=h;item=e;remote=online;
        setScaleType(ScaleType.CENTER_CROP);
        resetImage();
    }
    private void resetImage(){
        if(remote==null)setImageResource(R.drawable.ic_pad);
        else setImageDrawable(new TitleCover(remote));
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        getViewTreeObserver().addOnScrollChangedListener(this);
        post(refresh);
    }
    @Override protected void onDetachedFromWindow(){
        getViewTreeObserver().removeOnScrollChangedListener(this);
        removeCallbacks(refresh);clearTile();
        super.onDetachedFromWindow();
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);
        if(w>0&&h>0&&!requested){removeCallbacks(refresh);post(refresh);}
    }
    @Override public void onVisibilityAggregated(boolean shown){
        super.onVisibilityAggregated(shown);
        if(host==null)return;
        removeCallbacks(refresh);
        if(shown)post(refresh);else clearTile();
    }
    @Override public void onScrollChanged(){update();}
    private void clearTile(){
        if(!requested)return;
        generation++;requested=false;resetImage();
    }
    void refreshDownload(){
        if(MainActivity.downloaded(item.id)&&host.art.covers.get(item.id)==null){
            clearTile();post(refresh);
        }
    }
    private void update(){
        if(!isAttachedToWindow()||host.isDestroyed()||!isShown()||!getLocalVisibleRect(visible)){
            clearTile();return;
        }
        if(requested)return;
        requested=true;
        Bitmap cached=host.art.covers.get(item.id);
        if(cached!=null){setImageBitmap(cached);return;}
        int token=++generation;
        StationCatalog catalog=host.room.catalog;
        StationCatalog.Item source=remote!=null?remote:catalog.sharedArt(item.id);
        if(source!=null){
            boolean permitted=catalog.allowed();
            CoverSource.WORKER.execute(()->{
                if(token!=generation)return;
                try{
                    Bitmap image=host.art.local(item.id,false);
                    if(image==null)image=host.art.savedCover(item.id,source.sha+source.cover);
                    if(image==null&&permitted){
                        CoverSource preview=new CoverSource(catalog,source,()->token!=generation);
                        if(!source.cover.isEmpty())try{image=preview.fetch();}catch(java.io.IOException ignored){}
                        if(image==null&&token==generation)try{image=BoxArt.fetch(source);}catch(java.io.IOException ignored){}
                        if(image==null&&token==generation&&catalog.installed(source)){
                            try{image=host.art.embedded(item.id,false);}catch(java.io.IOException ignored){}
                        }
                        if(image==null&&token==generation&&"PSP".equals(source.platform)){
                            try{image=preview.disc();}catch(java.io.IOException ignored){}
                        }
                        if(image!=null&&token==generation)try{host.art.remember(source,image);}catch(java.io.IOException ignored){}
                    }
                    if(image==null&&remote==null)image=host.art.load(item,false);
                    final Bitmap result=image;
                    if(result!=null)host.runOnUiThread(()->{
                        if(token==generation&&isAttachedToWindow()&&!host.isDestroyed()&&catalog==host.room.catalog){
                            host.art.covers.put(item.id,result);setImageBitmap(result);
                        }
                    });
                }catch(RuntimeException|OutOfMemoryError ignored){/* keep title initials */}
            });
            return;
        }
        host.images.execute(()->{
            if(token!=generation)return;
            try{
                Bitmap b=host.art.load(item,false);
                if(b==null||token!=generation)return;
                host.runOnUiThread(()->{
                    if(token==generation&&isAttachedToWindow()&&!host.isDestroyed()){
                        host.art.covers.put(item.id,b);setImageBitmap(b);
                    }
                });
            }catch(OutOfMemoryError|RuntimeException ignored){/* Keep the fallback icon. */}
        });
    }
}
