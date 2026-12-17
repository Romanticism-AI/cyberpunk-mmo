package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.UrbanServices.Kind.*;
public final class UrbanServicesTest{
    static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-urban"),file=dir.resolve("ledger");
        UUID a=UUID.randomUUID(),b=UUID.randomUUID();
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);new SewerFood(s,e);
        UrbanServices u=new UrbanServices(s,e);DistrictSecurity security=new DistrictSecurity(s);
        check(s.transact(a,Map.of(),Map.of("clean_water",2,"scrap",2,"component",1,"rat_body",2),Map.of(),Map.of()));
        check(u.quote(a,WATER,6000,20)==null&&e.start(a));
        check(u.quote(a,WATER,5000,20)==null);
        var water=u.quote(a,WATER,6000,20);
        check(water!=null&&!u.settle(b,water,6001,20)&&u.settle(a,water,6001,20)&&!u.settle(a,water,6002,20));
        check(c.waterStock()==6&&c.cash()==90&&s.get(a,"clean_water")==0&&e.intro(a)==2&&e.remaining(a,20)==2&&e.credits(a)==10);
        var industry=u.quote(a,INDUSTRY,12000,20);
        check(industry!=null&&u.settle(a,industry,12001,20)&&e.workshopStock()==6&&e.workshopComponents()==3&&e.workshopCash()==564);
        var food=u.quote(a,FOOD,18000,20);
        check(food!=null&&u.settle(a,food,18001,20)&&e.remaining(a,20)==0&&e.credits(a)==58&&s.global("night_rat_pantry")==2&&c.cash()==78);
        check(u.quote(a,WATER,30000,20)==null);
        check(DistrictSecurity.horizontal(-64,0)&&!DistrictSecurity.horizontal(192,223)&&!DistrictSecurity.outside(48,58,121));
        check(DistrictSecurity.crossing(193,65,144)&&DistrictSecurity.nearest(193,144)==DistrictSecurity.Gate.EAST&&!DistrictSecurity.crossing(48,40,100));
        check(security.affinity(a)==9&&security.record(a,18000)&&!security.record(a,19199)&&security.record(a,19200)&&security.affinity(a)==1);
        check(security.record(a,20400)&&security.affinity(a)==-3&&security.infringements(a)==3);
        check(security.record(a,21600)&&security.record(a,22800)&&security.record(a,24000)&&security.standing(a).equals("Hostil")&&security.infringements(a)==6);
        ResidentStore ss=new ResidentStore(file);DistrictSecurity sec=new DistrictSecurity(ss);
        check(sec.affinity(a)==-15&&sec.affinity(b)==0&&!sec.record(a,24001));
        ResidentEconomy ee=new ResidentEconomy(ss);Canteen cc=new Canteen(ss,ee);
        check(new UrbanServices(ss,ee).status(WATER,6000).equals("Liquidado hoy"));
        check(ss.transact(a,Map.of(),Map.of(),Map.of(),Map.of("drinking",10,"food_cash",100,"protein",4)));
        check(cc.restock(1)&&cc.waterStock()==10&&cc.cash()==100);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_URBAN_PASS checks="+checks);
    }
}
