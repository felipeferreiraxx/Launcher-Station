package android.content;

// JVM-only test double. These sources are outside app/src.
public interface SharedPreferences {
    boolean getBoolean(String k,boolean fallback);
    default boolean contains(String k){return getAll().containsKey(k);}
    int getInt(String k,int fallback);
    String getString(String key,String def);
    java.util.Map<String,?> getAll();
    Editor edit();
    interface Editor {
        Editor putString(String k,String v);
        default Editor putLong(String k,long v){throw new UnsupportedOperationException();}
        Editor putInt(String k,int v);
        Editor putBoolean(String k,boolean v);
        Editor remove(String k);
        void apply();
    }
}
