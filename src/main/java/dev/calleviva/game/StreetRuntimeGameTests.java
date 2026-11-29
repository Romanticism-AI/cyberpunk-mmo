package dev.calleviva.game;

import com.mojang.logging.LogUtils;
import dev.calleviva.CalleViva;
import dev.calleviva.core.Rules.Role;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises the production controller's geometric authorization, not its tick loop. */
@GameTestHolder(CalleViva.ID)
@PrefixGameTestTemplate(false)
public final class StreetRuntimeGameTests {
    private static final int FEET_Y=2;

    private static StreetNpc spawn(GameTestHelper h, Role role, int x, int z) {
        BlockPos feet=new BlockPos(x,FEET_Y,z);
        h.assertBlockPresent(Blocks.STONE,feet.below());
        h.assertBlockPresent(Blocks.AIR,feet);
        StreetNpc npc=h.spawn(CalleViva.NPC.get(),feet);
        npc.assign(role);
        return npc;
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void runtimeShotSafety(GameTestHelper h) {
        // Isolated GameTest coordinates are not the fixed street's coordinates.
        // The explicit zone flag exercises the same authorization used by StreetRuntime.
        StreetRuntime runtime=new StreetRuntime(h.getLevel());
        StreetNpc a=spawn(h,Role.A,2,5), b=spawn(h,Role.B,9,5);
        StreetNpc[] civilian=new StreetNpc[1];
        h.runAfterDelay(5,()->{
            h.assertTrue(a.hasLineOfSight(b),"Fixture must begin with unobstructed line of sight");
            h.assertTrue(runtime.shotClear(a,b,false),"Controller must permit a clear rival trajectory");
            h.assertTrue(!runtime.shotClear(a,b,true),"Controller must refuse a protected-zone trajectory");
            civilian[0]=spawn(h,Role.C,6,5);
        });
        h.runAfterDelay(15,()->{
            h.assertTrue(a.hasLineOfSight(b),"Civilian must obstruct the trajectory, not block visibility");
            h.assertTrue(!runtime.shotClear(a,b,false),"Controller must refuse a trajectory through a civilian");
            h.assertTrue(!runtime.shotClear(a,civilian[0],false),"Controller must refuse a civilian target");
            civilian[0].discard();
        });
        h.runAfterDelay(25,()->{
            h.assertTrue(runtime.shotClear(a,b,false),"Controller must permit the cleared trajectory again");
            for(int y=FEET_Y;y<FEET_Y+3;y++) for(int z=2;z<=8;z++) h.setBlock(5,y,z,Blocks.STONE_BRICKS);
        });
        h.runAfterDelay(35,()->{
            h.assertTrue(!a.hasLineOfSight(b),"Wall fixture must occlude the rival");
            h.assertTrue(!runtime.shotClear(a,b,false),"Controller must refuse a trajectory through a wall");
            LogUtils.getLogger().info("CV_GT_PASS runtime_shot_safety");
            h.succeed();
        });
    }
}
