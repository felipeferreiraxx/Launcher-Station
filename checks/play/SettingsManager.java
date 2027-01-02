// Play! 0.72 JNI bridge. See LICENSE.txt.
package com.virtualapplications.play;
public final class SettingsManager {
    private SettingsManager(){}
    public static native void setPreferenceBoolean(String name,boolean value);
    public static native int getPreferenceInteger(String name);
    public static native boolean getPreferenceBoolean(String name);
    public static native void setPreferenceInteger(String name,int value);
}
