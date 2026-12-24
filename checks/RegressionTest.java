package app.launcherstation.mobile;
class RegressionTest {
    static int errors;
    static void test(boolean ok,String name){
        if(!ok){System.err.println("Falha: "+name);errors++;}
    }
    public static void main(String[] args){
        test(LibraryRules.next(Integer.MAX_VALUE,1,3)==2,"overflow ao avançar o índice");
        test(LibraryRules.next(Integer.MIN_VALUE,-1,3)==0,"overflow ao retroceder o índice");
        String title=ImportRules.title("A".repeat(79)+"\ud83c\udfae.gba");
        test(!title.isEmpty()&&!Character.isHighSurrogate(title.charAt(title.length()-1)),"nome longo cortado no meio de um emoji");
        test(!ImportRules.allowedType("  Image/PNG "),"MIME de imagem com espaços");
        test(!ImportRules.allowedType("application/x-msdos-program"),"arquivo de programa");
        test(ImportRules.title("jogo.apk.gba").isEmpty(),"dupla extensão com APK");
        test(ImportRules.title("jogo.apks.iso").isEmpty(),"dupla extensão com pacote");
        test(!LibraryRules.include("@nitro","self",true,true,false),"jogo retirado ainda elegível");
        test(!LibraryRules.include("   ","self",true,true,false),"identificador vazio com espaços");
        test(ImportRules.sample(1407,1478,false)==4,"limite real de pixels da capa");
        test(ImportRules.sample(1000,4641,true)==4,"arredondamento da altura do fundo");
        if(errors!=0)throw new AssertionError(errors+" falhas de regressão");
        System.out.println("11 casos de regressão aprovados");
    }
}
