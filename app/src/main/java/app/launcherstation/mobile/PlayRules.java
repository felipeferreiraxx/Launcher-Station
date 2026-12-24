package app.launcherstation.mobile;

/** Time comes from a monotonic clock. Recorded sessions are always estimates. */
final class PlayRules {
    static final long MAX_MS=8L*3600000;
    static long duration(long start,long now){
        return start>=0&&now>start?Math.min(MAX_MS,now-start):0;
    }
    static int rank(int sessions,int distinct,int days,long ms){
        if(sessions<1)return 0;
        if(sessions<3)return 1;
        if(distinct<2||ms<1800000L)return 2;
        if(days<3||sessions<10)return 3;
        return 4;
    }
    static int recommend(float peak){
        if(!Float.isFinite(peak)||peak<0||peak>.65f)return -1;
        return Math.min(80,Math.max(10,(int)Math.ceil(peak*20+.9999)*5));
    }
    static String time(long ms){
        long min=Math.max(0,ms)/60000;
        return min>=60?min/60+" h "+min%60+" min":min>0?min+" min":Math.max(0,ms)/1000+" s";
    }
    private PlayRules(){}
}
