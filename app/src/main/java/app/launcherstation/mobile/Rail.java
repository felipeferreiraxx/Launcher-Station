package app.launcherstation.mobile;

/** Ordering is independent of the game IDs. A shortcut is never persisted as a game. */
final class Rail {
    enum Tool { STORE, WELCOME, LIBRARY, FAVORITES, ADD, ACCESSORIES, SOUND, SEARCH }
    private static final Tool[] TOOLS=Tool.values();
    static int size(int count){return count+TOOLS.length;}
    static int position(int game){return game<0?1:game+2;}
    static int position(Tool tool,int count){
        int index=tool.ordinal();
        return index<2?index:index+count;
    }
    static int game(int at,int count){return at>=2&&at<2+count?at-2:-1;}
    static Tool tool(int at,int count){
        return game(at,count)>=0?null:TOOLS[at<2?at:at-count];
    }
    static int advance(int at,int delta,int count){
        int length=size(count);
        return (int)Math.floorMod((long)at+delta,(long)length);
    }
    static int scroll(int at,int stride){return Math.max(0,at-1)*stride;}
    private Rail(){}
}
