package app.launcherstation.mobile;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Lightweight initial tile for games with no available photo, also while the image is in flight. */
final class TitleCover extends Drawable {
    private final String label;
    private final int top,bottom;
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private Shader fill;
    TitleCover(StationCatalog.Item t){
        String[] words=t.title.trim().split("\\s+");
        StringBuilder shortName=new StringBuilder();
        for(String part:words)if(!part.isEmpty()&&Character.isLetterOrDigit(part.codePointAt(0))&&shortName.codePointCount(0,shortName.length())<3)
            shortName.appendCodePoint(Character.toUpperCase(part.codePointAt(0)));
        label=shortName.length()==0?t.platform:shortName.toString();
        int hue=Math.floorMod(t.title.hashCode(),360);
        top=Color.HSVToColor(new float[]{hue,.69f,.72f});
        bottom=Color.HSVToColor(new float[]{(hue+48)%360,.81f,.22f});
        ink.setTypeface(Typeface.create("sans-serif-black",Typeface.ITALIC));
        ink.setTextAlign(Paint.Align.CENTER);
    }
    @Override protected void onBoundsChange(Rect b){
        fill=new LinearGradient(0,0,b.width(),Math.max(1,b.height()),top,bottom,Shader.TileMode.CLAMP);
    }
    @Override public void draw(Canvas canvas){
        Rect b=getBounds();
        ink.setShader(fill);canvas.drawRect(b,ink);ink.setShader(null);
        float s=Math.min(b.width(),b.height());
        ink.setColor(0x33ffffff);ink.setStrokeWidth(s*.035f);
        for(int i=0;i<3;i++)canvas.drawLine(b.left,b.bottom-s*(.15f+.06f*i),b.right,b.bottom-s*(.32f+.06f*i),ink);
        ink.setColor(Color.WHITE);ink.setTextSize(s*.31f);
        canvas.drawText(label,b.exactCenterX(),b.exactCenterY()-(ink.descent()+ink.ascent())*.5f,ink);
    }
    @Override public void setAlpha(int alpha){ink.setAlpha(alpha);}
    @Override public void setColorFilter(ColorFilter filter){ink.setColorFilter(filter);}
    @Override public int getOpacity(){return PixelFormat.OPAQUE;}
}
