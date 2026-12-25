package app.launcherstation.mobile;

import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.usb.*;
import android.view.InputDevice;

/** Only enumerate when the user enters the test or refreshes it. Never claim
 * an interface, request USB access, open a connection or read serial numbers. */
final class UsbStatus {
    static String inspect(Context context){
        boolean host=context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_USB_HOST);
        int visible=0,hid=0,matched=0;
        try{
            UsbManager manager=context.getSystemService(UsbManager.class);
            if(manager==null)return PadRules.usb(host,!host,0,0,0);
            int[] ids=InputDevice.getDeviceIds();
            for(UsbDevice dev:manager.getDeviceList().values()){
                if(dev.getDeviceClass()==UsbConstants.USB_CLASS_HUB)continue;
                visible++;
                for(int n=0;n<dev.getInterfaceCount();n++){
                    if(dev.getInterface(n).getInterfaceClass()==UsbConstants.USB_CLASS_HID){hid++;break;}
                }
                for(int id:ids){
                    InputDevice pad=InputDevice.getDevice(id);
                    if(pad!=null&&!pad.isVirtual()&&PadRules.direct(pad.getSources())&&
                            PadRules.matches(dev.getVendorId(),dev.getProductId(),pad.getVendorId(),pad.getProductId())){
                        matched++;break;
                    }
                }
            }
        }catch(RuntimeException ignored){return PadRules.usb(host,false,0,0,0);}
        return PadRules.usb(host,true,visible,hid,matched);
    }
    private UsbStatus(){}
}
