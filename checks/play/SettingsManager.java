// Play! 0.72 JNI bridge. See LICENSE.txt.
package com.virtualapplications.play;
public final class SettingsManager {
    private SettingsManager(){}
    public static native void setPreferenceInteger(String name,int value);
}
