// Play! 0.72 frame statistics JNI bridge. See LICENSE.txt.
package com.virtualapplications.play;

public final class StatsManager {
    private StatsManager() {}
    public static native int getFrames();
}
