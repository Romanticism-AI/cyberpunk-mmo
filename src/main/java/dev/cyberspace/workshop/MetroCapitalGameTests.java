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
        h.assertTrue(new HashSet<>(MetroCapital.markers()).size()==24&&MetroCapital.metal(0).size()==9,"Distinct finite geometry");
        var ids=new HashSet<String>();for(var d:MetroAtlas.ALL)h.assertTrue(ids.add(d.id())&&MetroAtlas.description(d.id()).length()<590,"Distinct bounded atlas entry");
        for(var s:MetroDistrict.SITES)h.assertTrue(MetroAtlas.byId(s.id())!=null,"Each public neighborhood has lore and current gameplay");
        h.succeed();
    }
}
