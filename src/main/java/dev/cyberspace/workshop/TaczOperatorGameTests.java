package dev.cyberspace.workshop;

import com.mojang.logging.LogUtils;
import dev.cyberspace.Cyberspace;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Optional API contract probe only. It neither executes weapon actions nor registers a second backend. */
@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class TaczOperatorGameTests {
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void taczOperatorProbe(GameTestHelper h) {
        if(!ModList.get().isLoaded("tacz")) {h.succeed();return;}
        var npc=Cyberspace.NPC.get().create(h.getLevel());
        h.assertTrue(npc!=null,"Native NPC created in TaCZ profile");
        try {
            Class<?> operator=Class.forName("com.tacz.guns.api.entity.IGunOperator");
            Class<?> item=Class.forName("com.tacz.guns.api.item.IGun");
            h.assertTrue(operator.isInterface()&&item.isInterface(),"Both published API interfaces resolve");
            var factory=operator.getMethod("fromLivingEntity",LivingEntity.class);
            Object handle=factory.invoke(null,npc);
            h.assertTrue(operator.isInstance(handle),"Operator available on NEON DISTRICT NPC");
            // Discover methods without calling mutators or exposing foreign weapons in the district.
            var names=java.util.Arrays.stream(operator.getMethods()).map(java.lang.reflect.Method::getName).collect(java.util.stream.Collectors.toSet());
            h.assertTrue(names.contains("shoot")&&names.contains("reload")&&names.contains("aim"),"Expected operator operations");
            LogUtils.getLogger().info("CV_GT_PASS tacz_operator_probe");
            h.succeed();
        } catch(ReflectiveOperationException | LinkageError ex) {
            h.fail("TaCZ API is incompatible: "+ex);
        } finally {if(npc!=null)npc.discard();}
    }
}
