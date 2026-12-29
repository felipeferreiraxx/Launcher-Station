package app.launcherstation.mobile;

/** All values stored by the menu are validated here before use. */
public final class InputRules {
    private InputRules() {}
    public static float volume(int master,int gain,float peak){
        return Math.min(100,Math.max(0,master))*Math.min(100,Math.max(0,gain))*.0001f*peak;
    }
    public static final String[] SECTIONS={"Controle","Teclado","Mouse","Som","Tela e biblioteca"};
    public enum Option {
        SWAP(0,"Trocar botões de confirmar e voltar",0,"Não","Sim"),
        ZONE(0,"Zona morta do analógico",35),
        REPEAT(0,"Velocidade do direcional",1,"Lenta","Normal","Rápida"),
        STICK(0,"Analógico para navegar",0,"Esquerdo","Direito","Desativado"),
        SHOULDERS(0,"Alternar abas com L1 e R1",1,"Não","Sim"),
        INVERT_X(0,"Inverter horizontal do analógico",0,"Não","Sim"),
        INVERT_Y(0,"Inverter vertical do analógico",0,"Não","Sim"),
        TRIGGERS(0,"Gatilhos L2 e R2",0,"Trocar jogo","Trocar aba","Desativados"),
        PAD_X(0,"X / Quadrado",0,actions()), PAD_Y(0,"Y / Triângulo",1,actions()),
        PAD_START(0,"Start / Options",2,actions()), PAD_SELECT(0,"Select / Create",3,actions()),
        L3(0,"Clique no analógico esquerdo",4,actions()), R3(0,"Clique no analógico direito",5,actions()),
        WASD(1,"Navegar com W, A, S e D",0,"Não","Sim"),
        KEY_SPEED(1,"Repetição das teclas",1,"Lenta","Normal","Rápida"),
        PLAY(1,"Jogar",'J'), FAVORITE(1,"Favoritar",'F'),
        ADD(1,"Adicionar à biblioteca",'P'), MENU(1,"Menu rápido",'M'),
        TABS(1,"Trocar abas com Tab e Shift + Tab",1,"Não","Sim"),
        WHEEL(2,"Trocar jogo com a roda",1,"Não","Sim"),
        REVERSE(2,"Inverter roda",0,"Não","Sim"),
        WHEEL_SPEED(2,"Velocidade da rolagem",1,"Lenta","Normal","Rápida"),
        HOVER(2,"Selecionar com o ponteiro",0,"Não","Sim"),
        RIGHT(2,"Botão direito",0,"Opções do jogo","Menu rápido","Sistema"),
        DWELL(2,"Tempo sobre a capa",0,"Normal","Imediato","Longo"),
        MIDDLE(2,"Botão do meio",2,actions()),
        SIDE(2,"Botões laterais",0,"Trocar jogo","Trocar aba","Sistema"),
        MUSIC(3,"Música do menu",25),
        RATE(4,"Taxa preferida",0,"Automática","60 Hz","90 Hz","120 Hz","144 Hz"),
        MUTE(3,"Silenciar tudo",0,"Não","Sim"),
        GAME_AUDIO(3,"Som ao iniciar jogo",1,"Não","Sim"),
        LEVEL(3,"Volume dos efeitos",65),
        NAV(3,"Som de navegação",1,"Não","Sim"),
        REDUCE(4,"Reduzir animações",0,"Não","Sim"),
        GAME_INTRO(4,"Animação ao iniciar jogo",1,"Desativada","Padrão","Estendida"),
        TIPS(4,"Mostrar dicas de navegação",1,"Não","Sim"),
        INTRO(4,"Animação de abertura",1,"Desativada","Completa","Rápida"),
        LAUNCH(3,"Som de abertura",1,"Não","Sim"),
        DIM(4,"Brilho do fundo",0,"Natural","Suave","Escuro"),
        MOTION(4,"Luz e partículas",1,"Não","Sim"),
        TV(4,"Modo Console",0,"Não","Sim"),
        THEME(4,"Tema",0,"Polar","Nebulosa","Âmbar","Jade"),
        WALL(4,"Fundo do menu",0,"Do jogo","Horizonte","Noite","Ondas"),
        AUDIOSET(3,"Pacote de efeitos",0,"Original","Suave","Cristal"),
        BOOT_GAIN(3,"Volume da abertura",80),
        GAME_GAIN(3,"Volume ao iniciar jogo",100),
        AWARD_GAIN(3,"Volume de troféus e favoritos",80),
        DOCK(4,"Modo TV em tela externa",1,"Não","Sim"),
        RENDER(4,"Qualidade dos efeitos",1,"Econômica","Equilibrada","Máxima"),
        SAVER(4,"Tela de descanso",0,"Desativada","1 minuto","5 minutos","15 minutos"),
        DUST(4,"Partículas",1,"Nenhuma","Discretas","Intensas"),
        HAPTICS(4,"Vibração ao deslizar",0,"Não","Sim"),
        FOCUS(4,"Destacar seleção",1,"Não","Sim");
        private static String[] actions(){
            return new String[]{"Opções","Favoritar","Menu rápido","Pesquisar","Configurações","Jogar","Desativado"};
        }
        public final String label;
        public final int group,initial;
        final String[] names;
        Option(int g,String text,int value,String... values){
            group=g;label=text;initial=value;names=values;
        }
        public boolean isKey(){return group==1 && names.length==0;}
        public boolean range(){return this==MUSIC||this==LEVEL||this==ZONE||this==BOOT_GAIN||this==GAME_GAIN||this==AWARD_GAIN;}
        public int min(){return this==ZONE?10:0;}
        public int max(){return this==ZONE?80:range()?100:names.length-1;}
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
        return key>='0'&&key<='9'||key>='A'&&key<='Z'&&"WASD".indexOf(key)<0;
    }
    public static int interval(int speed){return speed==0?340:speed==2?98:205;}
    public static int direction(float x,float y,int zone){
        if(!Float.isFinite(x)||!Float.isFinite(y))return 0;
        if(Math.max(Math.abs(x),Math.abs(y))<Option.ZONE.check(zone)/100f)return 0;
        if(Math.abs(x)>Math.abs(y))return x<0?-1:1;
        return y<0?-2:2;
    }
    public static int stick(float hatX,float hatY,float x,float y,int stick,int zone,boolean flipX,boolean flipY){
        int hat=direction(hatX,hatY,35);
        if(hat!=0||stick==2)return hat;
        return direction(flipX?-x:x,flipY?-y:y,zone);
    }
    public static boolean pressed(float amount,boolean wasDown){
        return Float.isFinite(amount)&&amount>=(wasDown?.35f:.62f);
    }
    public static int scroll(float vertical,float horizontal,boolean reverse){
        if(!Float.isFinite(vertical)||!Float.isFinite(horizontal))return 0;
        return wheel(Math.abs(horizontal)>Math.abs(vertical)?-horizontal:vertical,reverse);
    }
    public static int wheel(float delta,boolean reverse){
        if(!Float.isFinite(delta)||delta==0)return 0;
        return (delta<0?1:-1)*(reverse?-1:1);
    }
}
