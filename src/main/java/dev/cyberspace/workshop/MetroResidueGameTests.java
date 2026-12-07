package dev.cyberspace.workshop;

import dev.cyberspace.Cyberspace;
import java.util.HashSet;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class MetroResidueGameTests {
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroT1SourceAndCooldown(GameTestHelper h){
        var m=new MetroResidues();
        var p=MetroDistrict.p(-282,358);
        h.assertTrue(m.take(p,3,0)&&m.stock(p)==1&&!m.take(p,1,1),"Shared finite stock and active cooldown");
        h.assertTrue(m.take(p,1,1800)&&m.available(p,10000)==0,"Time alone cannot create material");
        h.assertTrue(m.procure(240)==0&&m.stock(p)==0,"Protect the commercial reserve");
        int cost=m.procure(264);
        h.assertTrue(cost>0&&cost<=24&&m.stock(p)==1,"Paid procurement reaches empty T1 depot");
        var restored=new MetroResidues();restored.load(m.save(),10000);
        h.assertTrue(restored.stock(p)==1&&restored.take(p,1,10000)&&restored.stock(p)==0,"Exact stock persists; no duplicate extraction");
        h.assertTrue(!restored.raid(MetroCrime.Site.SUMIDERO,1),"Theft cannot withdraw nonexistent local stock");
        h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroT1IndustrialResidues(GameTestHelper h){
        var m=new MetroResidues();
        var ch=MetroDistrict.p(358,282);var el=MetroDistrict.p(358,294);
        var pump=MetroDistrict.p(38,-154);var pumpEl=MetroDistrict.p(38,-166);
        h.assertTrue(m.take(ch,3,0)&&m.take(el,3,0)&&m.take(pump,3,0)&&m.take(pumpEl,3,0),"Deplete source-linked deposits");
        m.procure(10000);
        h.assertTrue(m.stock(ch)==1&&m.stock(el)==1&&m.stock(pump)==1&&m.stock(pumpEl)==1,"External lots cannot refill production-linked nodes");
        m.manufactured(1);var restored=new MetroResidues();restored.load(m.save(),0);
        restored.manufactured(1);
        h.assertTrue(restored.stock(ch)==2&&restored.stock(el)==1,"Two actual kits create one CH offcut; partial state survives restart");
        restored.manufactured(2);h.assertTrue(restored.stock(ch)==3&&restored.stock(el)==2,"Four actual kits create one EL residue");
        for(int i=0;i<4;i++)restored.repaired();
        h.assertTrue(restored.stock(pump)==5&&restored.stock(pumpEl)==2,"Pump maintenance creates bounded local residues");
        h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroT1AtlasAndCrime(GameTestHelper h){
        var positions=new HashSet<net.minecraft.core.BlockPos>();
        for(var n:MetroResidues.NODES)h.assertTrue(positions.add(n.pos())&&!MetroRecovery.isNode(n.pos(),n.electronic()),"T1 is distinct from T2");
        h.assertTrue(positions.size()==18,"All 18 T1 metropolitan nodes registered");
        for(var marker:MetroDistrict.markers()){
            var b=(RecoveryNodeBlock)marker.replacement();
            h.assertTrue(MetroResidues.isNode(marker.pos(),b.electronic())!=MetroRecovery.isNode(marker.pos(),b.electronic()),"Each metropolitan marker has exactly one finite source");
        }
        var m=new MetroResidues();
        h.assertTrue(m.raid(MetroCrime.Site.SUMIDERO,2)&&m.raidStock(MetroCrime.Site.SUMIDERO)==2&&m.raidStock(MetroCrime.Site.PUERTO)==4,"Theft consumes the correct regional stock only");
        h.assertTrue(m.raid(MetroCrime.Site.SUMIDERO,2)&&!m.raid(MetroCrime.Site.SUMIDERO,1),"No theft after depot depletion");
        var a=MilitechSecurity.POSTS.get(14);var b=MilitechSecurity.ENDS.get(14);
        var approach=MetroRecovery.Route.SUMP.dest.south();
        h.assertTrue(a.distManhattan(approach)>=15&&b.distManhattan(approach)>=15&&a.getZ()==b.getZ(),"Patrol anchors separated from Sumidero reception");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroExposedMaterialQuality(GameTestHelper h){
        var tool=new net.minecraft.world.item.ItemStack(RecoveryTiers.Tool.CUTTER.item());
        var node=new RecoveryTiers.Node("Chatarra",2,2,2,260,10);
        var sump=new net.minecraft.core.BlockPos(-218,65,346);var port=new net.minecraft.core.BlockPos(486,65,38);
        var covered=new net.minecraft.core.BlockPos(38,65,422);
        int risk=0,expert=0,precise=0,safe=0;
        for(int roll=0;roll<100;roll++){
            if(RecoveryTiers.regionalGrade(sump,node,tool,false,2,roll)==0)risk++;
            if(RecoveryTiers.regionalGrade(port,node,tool,false,5,roll)==0)expert++;
            if(RecoveryTiers.regionalGrade(sump,node,tool,true,5,roll)==0)precise++;
            if(RecoveryTiers.regionalGrade(covered,node,tool,false,2,roll)==0)safe++;
        }
        h.assertTrue(risk==18&&expert==9&&precise==3&&safe==0,"Specific exposed stock and bounded mastery mitigation");
        h.assertTrue(RecoveryTiers.regionalGrade(sump,node,tool,false,2,0)==ResourceQuality.PREMIUM,"Contamination does not erase good-grade outcomes");
        h.succeed();
    }
}
