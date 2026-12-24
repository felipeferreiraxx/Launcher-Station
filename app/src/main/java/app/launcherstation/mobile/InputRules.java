package app.launcherstation.mobile;

/** All values stored by the menu are validated here before use. */
public final class InputRules {
    private InputRules() {}
    public static final String[] SECTIONS={"Controle","Teclado","Mouse","Som","Tela e biblioteca"};
    public enum Option {
        SWAP(0,"Trocar botões de confirmar e voltar",0,"Não","Sim"),
        ZONE(0,"Zona morta do analógico",35),
        REPEAT(0,"Velocidade do direcional",1,"Lenta","Normal","Rápida"),
        STICK(0,"Analógico para navegar",0,"Esquerdo","Direito","Desativado"),
        SHOULDERS(0,"Alternar abas com L1 e R1",1,"Não","Sim"),
        WASD(1,"Navegar com W, A, S e D",0,"Não","Sim"),
        KEY_SPEED(1,"Repetição das teclas",1,"Lenta","Normal","Rápida"),
        PLAY(1,"Jogar",'J'), FAVORITE(1,"Favoritar",'F'),
        ADD(1,"Adicionar à biblioteca",'P'), MENU(1,"Menu rápido",'M'),
        WHEEL(2,"Trocar jogo com a roda",1,"Não","Sim"),
        REVERSE(2,"Inverter roda",0,"Não","Sim"),
        WHEEL_SPEED(2,"Velocidade da rolagem",1,"Lenta","Normal","Rápida"),
        HOVER(2,"Selecionar com o ponteiro",0,"Não","Sim"),
        RIGHT(2,"Botão direito",0,"Opções do jogo","Menu rápido","Sistema"),
        MUTE(3,"Silenciar efeitos",0,"Não","Sim"),
        LEVEL(3,"Volume dos efeitos",65),
        NAV(3,"Som de navegação",1,"Não","Sim"),
        REDUCE(4,"Reduzir animações",0,"Não","Sim"),
        TIPS(4,"Mostrar dicas de navegação",1,"Não","Sim"),
        INTRO(4,"Animação de abertura",1,"Não","Sim"),
        LAUNCH(3,"Som de abertura",1,"Não","Sim"),
        DEMO(4,"Mostrar jogo da memória",1,"Não","Sim"),
        DIM(4,"Brilho do fundo",0,"Natural","Suave","Escuro"),
        FOCUS(4,"Destacar seleção",1,"Não","Sim");
        public final String label;
        public final int group,initial;
        final String[] names;
        Option(int g,String text,int value,String... values){
            group=g;label=text;initial=value;names=values;
        }
        public boolean isKey(){return group==1 && names.length==0;}
        public boolean range(){return this==LEVEL||this==ZONE;}
        public int min(){return this==ZONE?10:0;}
        public int max(){return this==ZONE?80:this==LEVEL?100:names.length-1;}
        public int check(int value){
            if(isKey())return accepted(value)?value:initial;
            if(value<min()||value>max()||range()&&value%5!=0)return initial;
            return value;
        }
        public String display(int value){
            int v=check(value);
            if(isKey())return Character.toString((char)v);
            return range()?v+"%":names[v];
        }
    }
    public static boolean accepted(int key){
        return key>='A'&&key<='Z'&&"WASD".indexOf(key)<0;
    }
    public static int interval(int speed){return speed==0?340:speed==2?98:205;}
    public static int direction(float x,float y,int zone){
        if(!Float.isFinite(x)||!Float.isFinite(y))return 0;
        if(Math.max(Math.abs(x),Math.abs(y))<Option.ZONE.check(zone)/100f)return 0;
        if(Math.abs(x)>Math.abs(y))return x<0?-1:1;
        return y<0?-2:2;
    }
    public static int wheel(float delta,boolean reverse){
        if(!Float.isFinite(delta)||delta==0)return 0;
        return (delta<0?1:-1)*(reverse?-1:1);
    }
}
