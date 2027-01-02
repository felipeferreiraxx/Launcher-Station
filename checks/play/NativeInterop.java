// Play! Android JNI bridge. See LICENSE.txt and assets/licenses/Play.txt.
package com.virtualapplications.play;

import android.content.ContentResolver;
import android.content.res.AssetManager;
import android.view.Surface;

public class NativeInterop
{
	static
	{
		System.loadLibrary("Play");
	}

	public static native void setFilesDirPath(String dirPath);

	public static native void setCacheDirPath(String dirPath);

	public static native void setContentResolver(ContentResolver contentResolver);

	public static native void setAssetManager(AssetManager assetManager);

	public static native void createVirtualMachine();

	public static native boolean isVirtualMachineCreated();

	public static native void resumeVirtualMachine();

	public static native void pauseVirtualMachine();

	public static native void loadState(int slot);

	public static native void saveState(int slot);

	public static native void loadElf(String selectedFilePath);

	public static native void bootDiskImage(String selectedFilePath);

	public static native void setupGsHandler(Surface surface);

	public static native void notifyPreferencesChanged();

    // Required only in the two-port 3.0.9 build.
    public static native void endSession();
    public static native int eePercent();
    // High 31 bits count successful OpenGL swaps. Low 32 count deliberately omitted frames.
    public static native long renderCounters();
    public static native int internalScale();
}
