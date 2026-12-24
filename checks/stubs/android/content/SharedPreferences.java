package android.content;

// JVM-only test double. These sources are outside app/src.
public interface SharedPreferences {
    boolean getBoolean(String k,boolean fallback);
    int getInt(String k,int fallback);
    Editor edit();
    interface Editor {
        Editor putInt(String k,int v);
        Editor putBoolean(String k,boolean v);
        Editor remove(String k);
        void apply();
    }
}
