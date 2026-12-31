package app.launcherstation.mobile;
import java.util.*;
import java.util.regex.Pattern;

/** Native PSP input stays enabled for controllers. Only hide the built-in screen widgets. */
public final class StationTouchConfig {
    private StationTouchConfig(){}
    private static final String[] HIDE={
        "ShowTouchControls","ShowTouchPause","ShowTouchCross","ShowTouchCircle","ShowTouchSquare",
        "ShowTouchTriangle","ShowTouchDpad","ShowTouchStart","ShowTouchSelect","ShowTouchUnthrottle",
        "ShowTouchLTrigger","ShowTouchRTrigger","ShowAnalogStick","ShowRightAnalogStick"
    };
    private static final Pattern CONTROL=Pattern.compile("(?i)^\\[\\s*Control\\s*\\]\\s*(?:[#;].*)?$");
    private static boolean managed(String key){
        for(String name:HIDE)if(name.equalsIgnoreCase(key))return true;
        return key.equalsIgnoreCase("TouchButtonOpacity");
    }
    private static void flags(StringBuilder out){
        out.append("ShowTouchControls = False\n");
        for(int i=1;i<HIDE.length;i++)out.append(HIDE[i]).append(" = False\n");
        out.append("TouchButtonOpacity = 0\n");
    }
    public static String apply(String input){
        if(input.startsWith("\ufeff"))input=input.substring(1);
        StringBuilder out=new StringBuilder(input.length()+512);
        boolean inControl=false,found=false;
        for(String raw:input.split("\\r\\n|\\n|\\r")){
            String line=raw.trim();
            if(line.startsWith("[")){
                inControl=CONTROL.matcher(line).matches();
                if(inControl){
                    out.append("[Control]\n");
                    flags(out);found=true;continue;
                }
            }
            int eq=line.indexOf('=');
            if(inControl&&eq>0&&managed(line.substring(0,eq).trim()))continue;
            if(!raw.isEmpty()||out.length()>0)out.append(raw).append('\n');
        }
        if(!found){out.append("[Control]\n");flags(out);}
        return out.toString();
    }
}