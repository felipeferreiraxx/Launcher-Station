package app.launcherstation.fixture;
import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

/** Separate test package simulating the lifecycle of an installed Android game. */
public final class ReturnActivity extends Activity {
    private static boolean warmed;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        TextView title = new TextView(this);
        title.setText("Station Lab");
        setContentView(title);
        android.util.Log.i("StationFixture","fixture created");
        title.postDelayed(this::finish,warmed?520:1500);warmed=true;
    }
}
