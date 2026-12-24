package android.content;

// JVM-only test double. These sources are outside app/src.
public interface SharedPreferences {
    boolean getBoolean(String k,boolean fallback);
    int getInt(String k,int fallback);
    String getString(String key,String def);
    java.util.Map<String,?> getAll();
    Editor edit();
    interface Editor {
        Editor putString(String k,String v);
        Editor putInt(String k,int v);
        Editor putBoolean(String k,boolean v);
        Editor remove(String k);
        void apply();
    }
}
