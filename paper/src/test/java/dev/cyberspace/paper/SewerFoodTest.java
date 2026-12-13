package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
public final class SewerFoodTest{
    static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-sewer"),file=dir.resolve("ledger");UUID a=UUID.randomUUID(),b=UUID.randomUUID();
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);SewerFood f=new SewerFood(s,e);
        check(f.cap()==10&&f.organic()==2&&f.admit(0,6000,0)&&f.due(0)==7400);
        int gen=f.generation(0);
        check(!f.drop(0,gen,7399,11,0)&&f.drop(0,gen,7400,11,0)&&f.organic()==1);
        var pile=f.pile(0);check(pile.expiry()==13400&&!f.drop(0,gen,8800,12,0));
        check(f.gather(a,0,pile,7401,20)&&!f.gather(b,0,pile,7401,20)&&f.count(a,"rat_dung")==1);
        check(f.hunt(a,0,gen,7500,20)&&!f.hunt(b,0,gen,7500,20)&&f.respawn(0)==8700);
        check(!f.admit(0,8699,0)&&f.admit(0,8700,0));
        var sale=f.quote(a);check(sale!=null&&f.sell(a,sale)&&!f.sell(a,sale)&&e.credits(a)==4&&c.cash()==96&&f.pantry()==1);
        check(f.process(8800)&&!f.process(8801)&&f.pantry()==0&&f.raw()==1&&c.protein()==4);
        check(f.process(8900)&&f.raw()==0&&c.protein()==5&&c.cash()==95);
        int g2=f.generation(0);check(f.drop(0,g2,10100,12,0)&&f.organic()==0);
        var p2=f.pile(0);ResidentStore loaded=new ResidentStore(file);ResidentEconomy ee=new ResidentEconomy(loaded);SewerFood ff=new SewerFood(loaded,ee);
        check(ff.pile(0).equals(p2)&&ff.count(a,"rat_dung")==1&&ff.organic()==0);
        check(!ff.clearExpired(0,16099)&&ff.clearExpired(0,16100)&&!ff.gather(b,0,p2,16100,20));
        check(!ff.drop(0,g2,16101,13,0)&&ee.used(a)==1);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_SEWER_PASS checks="+checks);
    }
}
