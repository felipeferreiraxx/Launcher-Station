package app.launcherstation.mobile;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.widget.ImageView;

final class Portrait {
    private Portrait(){}
    static void show(ImageView view,int index){
        Context c=view.getContext();
        if(index==0){view.setImageResource(R.drawable.card8);return;}
        Bitmap sheet=((BitmapDrawable)c.getDrawable(R.drawable.portraits)).getBitmap();
        int side=sheet.getWidth()/2,at=Math.min(3,index-1);
        view.setImageBitmap(Bitmap.createBitmap(sheet,(at%2)*side,(at/2)*side,side,side));
    }
}
