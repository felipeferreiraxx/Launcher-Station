package app.launcherstation.mobile;

import java.util.*;

public final class PlayerTest {
    static int checks;
    static void verify(boolean valid){if(!valid)throw new AssertionError("Caso "+checks);checks++;}
    public static void main(String[] args){
        Random dice=new Random(7008123L);
        for(int i=0;i<12000;i++){
            int n=i<120?i%5:dice.nextInt(3200),len=Rail.size(n);
            int start=dice.nextInt(len),d=i%7==0?Integer.MIN_VALUE:i%5==0?Integer.MAX_VALUE:dice.nextInt();
            int at=Rail.advance(start,d,n);
            verify(at>=0&&at<len);
            verify(((long)start+d-at)%len==0);
            verify(Rail.advance(Rail.advance(start,1,n),-1,n)==start);
            verify(Rail.position(-1)==1&&Rail.tool(1,n)==Rail.Tool.WELCOME);
            int mapped=Rail.game(at,n);
            verify((mapped<0)==(Rail.tool(at,n)!=null));
            verify(mapped<0||mapped<n&&Rail.position(mapped)==at);
            verify(Rail.tool(len-1,n)==Rail.Tool.SEARCH);
            int stride=12+dice.nextInt(400);
            verify(at*stride-Rail.scroll(at,stride)==(at==0?0:stride));
        }
        ProfileTest.Fake memory=new ProfileTest.Fake();
        Players players=new Players(memory);
        verify(players.count()==1&&players.active==0&&!players.auto());
        verify(Players.library(0).equals("library")&&Players.artKey(0,"id").equals("id"));
        verify(!players.save(1,"   ",1).isEmpty()&&players.count()==1);
        verify(!players.save(1,"JoGADOr 1",2).isEmpty());
        verify(!players.save(1,"12345678901234567",3).isEmpty());
        verify(players.save(1,"  Joa\u0303o   🐯  ",2).isEmpty()&&players.name(1).equals("João 🐯"));
        verify(!players.save(2,"JOÃO 🐯",3).isEmpty());
        verify(!players.activate(-1)&&!players.activate(3));
        verify(players.activate(1)&&players.active==0&&new Players(memory).active==1);
        verify(players.save(1,"Beta",3).isEmpty()&&players.count()==2&&players.icon(1)==3);
        for(int i=2;i<Players.MAX;i++)verify(players.save(i,"Novo "+i,i).isEmpty());
        verify(!players.save(Players.MAX,"Cheio",1).isEmpty());
        verify(!players.save(1,"Inválido",Players.ICONS).isEmpty());
        players.auto(true);verify(new Players(memory).auto());
        for(int i=0;i<12000;i++){
            int id=dice.nextInt(Players.MAX),other=(id+1+dice.nextInt(Players.MAX-1))%Players.MAX;
            String game="app.game."+i;
            verify(!Players.artKey(id,game).equals(Players.artKey(other,game)));
            verify(!Players.library(id).equals(Players.library(other)));
            String before=players.name(other);
            int face=dice.nextInt(Players.ICONS);
            String raw="\u200f  Usuário   "+i+"\t";
            verify(players.save(id,raw,face).isEmpty());
            verify(players.name(id).equals("Usuário "+i)&&players.icon(id)==face);
            verify(players.name(other).equals(before));
            verify(!players.save(other,raw,face).isEmpty());
            verify(players.activate(id)&&new Players(memory).active==id);
        }
        System.out.println("12.000 cenários do seletor e 12.000 de perfis locais. "+checks+" verificações aprovadas.");
    }
}
