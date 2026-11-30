package dev.calleviva.cyberware;

import com.mojang.logging.LogUtils;
import dev.calleviva.CalleViva;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CalleViva.ID)
@PrefixGameTestTemplate(false)
public final class CyberwareGameTests {
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void cyberwarePersistenceAndAttributes(GameTestHelper h){
        var store=new CyberwareStore();var id=UUID.randomUUID();var other=UUID.randomUUID();
        var p=Cyberware.Profile.empty().install("leg_r1").profile().install("eye_l1").profile().activate(50).profile();
        store.put(id,p);
        var saved=CyberwareStore.load(store.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(saved.profile(id).equals(p)&&saved.profile(other).installed().isEmpty(),"UUID isolation and complete round trip");
        h.assertTrue(saved.profile(id).activate(649).result()==Cyberware.Result.COOLDOWN,"Cooldown persisted");
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        double baseline=player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        CyberwareRuntime.apply(player,saved.profile(id));
        double modified=player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        h.assertTrue(Math.abs(modified-baseline*1.12)<1e-6,"Actual movement attribute");
        CyberwareRuntime.apply(player,saved.profile(id));
        h.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED)-modified)<1e-6,"No stacking on repeated reconciliation");
        CyberwareRuntime.apply(player,p.remove(Cyberware.Slot.LEG_RIGHT).profile());
        h.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED)-baseline)<1e-6,"Removal restores baseline");
        h.assertTrue(CyberwareNet.decode(CyberwareNet.encode(p.installed().values())).equals(p.installed()),"Wire profile round trip");
        h.assertTrue(CyberwareNet.decode(CyberwareNet.encode(p.appearance().values())).equals(p.appearance()),"Public appearance contains only visible pieces");
        h.assertTrue(Cyberware.Profile.empty().install("arm_r1").profile().recoveryTicks()<40,"Recovery bonus is not vanilla mining");
        h.assertTrue(Cyberware.Profile.empty().install("eye_scrap").profile().activate("eye_l1",0).result()==Cyberware.Result.NO_ABILITY,"Cannot activate uninstalled variant");
        LogUtils.getLogger().info("CV_GT_PASS cyberware_persistence_attributes");
        h.succeed();
    }
}
