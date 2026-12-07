package dev.cyberspace.workshop;

import dev.cyberspace.Cyberspace;
import java.util.HashSet;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class MetroCapitalGameTests {
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroCapitalBudgetAndAtlas(GameTestHelper h){
        h.assertTrue(MetroCollective.PACKAGES==24&&MetroCollective.PER_SECTION*MetroPassage.SECTIONS.length==24,"Four independently rehabilitated sections");
        h.assertTrue(MetroCollective.RECOVERY_PAY==10*DistrictBalance.resourceValue(0,1,1)+2*DistrictBalance.resourceValue(0,2,1)+2*DistrictBalance.resourceValue(1,1,1)+2*DistrictBalance.resourceValue(1,2,1),"Procurement price matches fixed material specification");
        var project=new MetroCollective();int funded=0;
        for(int day=0;day<300;day++){
            int operating=day%2==0?300:540,before=project.capital();
            int regular=project.allocate(operating,true);
            h.assertTrue(regular+project.capital()-before<=120&&operating+regular<=600&&project.capital()<=MetroCollective.CAPITAL_CAP,"One external allocation and bounded accounts");
            if(project.spend(MetroCollective.PACKAGE_COST))funded++;
        }
        h.assertTrue(funded>0&&!project.spend(1),"Capital available only for complete contracts");
        var civic=new MetroCollective();h.assertTrue(!civic.acceptDonation(1)&&civic.acceptDonation(MetroCollective.DONATION)&&civic.capital()==50&&civic.donations()==50,"Explicit, fixed voluntary contribution");
        var restoredCivic=new MetroCollective();restoredCivic.load(civic.save());h.assertTrue(restoredCivic.capital()==50&&restoredCivic.donations()==50,"Donation accounting survives reload");
        var pump=new MetroUtility();pump.imported(6,true);h.assertTrue(pump.wear()==3&&pump.importLimit(true)==6,"Redundant supply improves actual throughput and wear");pump.imported(5,true);var restoredPump=new MetroUtility();restoredPump.load(pump.save());restoredPump.imported(1,true);h.assertTrue(restoredPump.wear()==6,"Partial hydraulic wear survives reload");
        h.assertTrue(new HashSet<>(MetroCapital.markers()).size()==24&&MetroCapital.metal(0).size()==9,"Distinct finite geometry");
        var ids=new HashSet<String>();for(var d:MetroAtlas.ALL)h.assertTrue(ids.add(d.id())&&MetroAtlas.description(d.id()).length()<590,"Distinct bounded atlas entry");
        for(var s:MetroDistrict.SITES)h.assertTrue(MetroAtlas.byId(s.id())!=null,"Each public neighborhood has lore and current gameplay");
        h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroRecoveryStock(GameTestHelper h){
        var stocks=new MetroRecovery();var pos=MetroRecovery.NODES.get(0).pos();
        h.assertTrue(stocks.take(pos,3,10)&&stocks.stock(pos)==5&&stocks.available(pos,10)==0&&!stocks.take(pos,1,11),"Shared T2 stock and cooldown");
        h.assertTrue(stocks.take(pos,3,1810)&&stocks.take(pos,2,3610)&&stocks.stock(pos)==0&&stocks.available(pos,9000)==0,"Time cannot replenish a depleted stock");
        var restored=new MetroRecovery();restored.load(stocks.save(),9000);
        h.assertTrue(restored.stock(pos)==0&&restored.replenish(200)==0&&restored.stock(pos)==0,"Persisted depletion and protected commercial reserve");
        int cost=restored.replenish(272);
        h.assertTrue(cost>0&&cost<=120&&restored.stock(pos)==0&&restored.pending()>0,"Paid procurement does not teleport resources");
        var route=MetroRecovery.Route.WASTE;var shipment=restored.shipment(route);h.assertTrue(shipment!=null,"Depleted west stock ordered");
        var a=java.util.UUID.randomUUID();var b=java.util.UUID.randomUUID();
        h.assertTrue(restored.pickup(route,a,9000)&&!restored.pickup(route,b,9000)&&!restored.deliver(route,a,9000),"One manifest, inspection required");
        var reload=new MetroRecovery();reload.load(restored.save(),9000);
        h.assertTrue(reload.carrying(a)&&!reload.inspect(route,b,9000)&&reload.inspect(route,a,9000),"Custody persists and is owner bound");
        h.assertTrue(reload.deliver(route,a,9000)&&!reload.deliver(route,a,9000)&&reload.stock(pos)==shipment.a(),"Only delivery restores exact stock");
        var local=MetroRecovery.Route.DOCK;
        if(reload.shipment(local)!=null){int pending=reload.pending(),escrow=reload.escrow();h.assertTrue(reload.pickup(local,b,9000)&&reload.expire(9000+MetroRecovery.CUSTODY)&&!reload.carrying(b)&&reload.pending()==pending&&reload.escrow()==escrow,"Expiry returns same funded lot");}
        h.succeed();
    }
}
