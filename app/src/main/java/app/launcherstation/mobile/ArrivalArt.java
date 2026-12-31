package app.launcherstation.mobile;

import android.graphics.*;

/** Reusable textures. No full-screen bitmap, per-frame shader construction or view capture. */
final class ArrivalArt {
    private ArrivalArt(){}

    static Bitmap glow(int color){
        Bitmap bitmap=Bitmap.createBitmap(192,192,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);
        Paint paint=new Paint(Paint.DITHER_FLAG);
        paint.setShader(new RadialGradient(96,96,96,
                new int[]{color,0x58000000|(color&0xffffff),color&0xffffff},
                new float[]{0,.38f,1},Shader.TileMode.CLAMP));
        canvas.drawPaint(paint);
        bitmap.prepareToDraw();
        return bitmap;
    }
    static Bitmap round(Bitmap original){
        int side=Math.min(384,Math.min(original.getWidth(),original.getHeight()));
        Bitmap bitmap=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888);
        BitmapShader shader=new BitmapShader(original,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
        float scale=(float)side/Math.min(original.getWidth(),original.getHeight());
        Matrix crop=new Matrix();
        crop.setScale(scale,scale);
        crop.postTranslate((side-original.getWidth()*scale)/2,(side-original.getHeight()*scale)/2);
        shader.setLocalMatrix(crop);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        paint.setShader(shader);
        new Canvas(bitmap).drawCircle(side*.5f,side*.5f,side*.5f,paint);
        bitmap.prepareToDraw();
        return bitmap;
    }
}
