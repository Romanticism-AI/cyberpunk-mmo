package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.core.CombatRules.Weapon.*;
public final class StreetEquipmentTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-combat"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),b=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);StreetEquipment g=new StreetEquipment(s,e);
  check(s.transact(p,Map.of(),Map.of("intro",3,"scrap",12,"component",5,"credits",50,"effort_cell",1),Map.of(),Map.of()));
  check(g.commission(p,SIDEARM,6000)&&!g.commission(p,BATON,6000)&&!e.mechanicOffer(b,20,6000));
  var q=g.order(p);check(!g.complete(p,q,6099)&&g.complete(p,q,6100)&&!g.complete(p,q,6101));
  check(g.owns(p,SIDEARM)&&e.credits(p)==38&&e.workshopCash()==612&&e.count(p,ResidentEconomy.Material.SCRAP,false)==7);
  check(g.fabricateAmmo(p)&&g.reserveAmmo(p)==6&&g.equip(p,SIDEARM,6100)&&!g.startReload(p,6109));
  check(g.startReload(p,6110)&&!g.finishReload(p,6133)&&g.finishReload(p,6134)&&g.magazine(p)==5&&g.reserveAmmo(p)==1);
  var hit=g.attack(p,true,4,6134);check(hit!=null&&hit.damage()==4&&hit.magazine()==4&&hit.effort()==90&&!g.reloading(p));
  check(g.attack(p,true,4,6149)==null&&g.attack(p,false,2,6150)==null);
  for(int t=6150;t<=6198;t+=16)check(g.attack(p,true,20,t)!=null);
  check(g.magazine(p)==0&&g.attack(p,true,4,6214)==null&&g.effort(p,6198)<=70);
  check(g.useCell(p,6198)&&!g.useCell(p,6199)&&g.cells(p)==0);
  check(g.startReload(p,6214)&&g.finishReload(p,6238)&&g.magazine(p)==1&&g.reserveAmmo(p)==0);
  ResidentStore ss=new ResidentStore(file);ResidentEconomy ee=new ResidentEconomy(ss);StreetEquipment gg=new StreetEquipment(ss,ee);
  check(gg.owns(p,SIDEARM)&&gg.equipped(p)==SIDEARM&&gg.magazine(p)==1&&gg.equip(p,null,6238)&&gg.attack(p,false,2,6248)!=null);
  check(gg.commission(p,BATON,6300)&&gg.cancel(p,gg.order(p))&&!gg.owns(p,BATON));
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_STREET_EQUIPMENT_PASS checks="+checks);
 }
}
