package dev.calleviva.game;

import com.mojang.logging.LogUtils;
import dev.calleviva.CalleViva;
import dev.calleviva.core.Rules.Role;
import dev.calleviva.core.Rules.State;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises production geometry and an isolated civilian tick-loop fixture. */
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

    /**
     * Uses the same decision and native movement code as production. The small fixture
     * contains the civilian home and first waypoint only. No combat or real player.
     */
    @GameTest(template="lab_flat",timeoutTicks=620)
    public static void runtimeCivilFlee(GameTestHelper h) {
        StreetNpc c=spawn(h,Role.C,3,6);
        Vec3 initial=c.position();
        Vec3 home=Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3,FEET_Y,3)));
        StreetRuntime runtime=StreetRuntime.isolatedFixture(h.getLevel(),
                h.absolutePos(new BlockPos(0,FEET_Y-1,0)),c);
        // Pause for 100 server ticks during flight; logical alert time must not advance.
        Vec3[] pausedPosition=new Vec3[1];
        for(int t=1;t<=570;t++){
            final int now=t;
            h.runAfterDelay(t,()->{
                if(now>=51&&now<=150){
                    runtime.step(false);
                    h.assertTrue(c.getNavigation().isDone(),"Inactive controller must stop native navigation");
                    if(now==70)pausedPosition[0]=c.position();
                    if(now==150){
                        h.assertTrue(c.position().distanceToSqr(pausedPosition[0])<0.25,"Civilian must remain stationary during pause");
                        h.assertTrue(runtime.actorState(Role.C)==State.FLEE,"Pause must preserve flight state");
                    }
                    return;
                }
                runtime.step(true);
                if(now==30){
                    h.assertTrue(runtime.actorState(Role.C)==State.WORK,"Civilian starts ordinary routine");
                    h.assertTrue(c.position().distanceToSqr(initial)>0.5,"Controller must physically move the civilian before the alert");
                    runtime.recordNoise(c.position());
                }
                if(now==50)h.assertTrue(runtime.actorState(Role.C)==State.FLEE,"Nearby noise must interrupt routine");
                if(now==300||now==510){
                    h.assertTrue(runtime.actorState(Role.C)==State.FLEE,"Civilian must remain in flight/wait state before 20 s from last alert");
                    h.assertTrue(c.position().distanceToSqr(home)<1.5,"Civilian must physically reach and wait at refuge");
                }
                if(now==570){
                    h.assertTrue(runtime.actorState(Role.C)==State.WORK,"Civilian must resume routine after the alert wait");
                    h.assertTrue(c.position().distanceToSqr(home)>1.5,"Civilian must physically leave the refuge");
                    h.assertTrue(c.isAlive()&&c.getHealth()==c.getMaxHealth(),"Civilian must remain unharmed");
                    LogUtils.getLogger().info("CV_GT_PASS runtime_pause_resume");
                    LogUtils.getLogger().info("CV_GT_PASS runtime_civil_flee");
                    h.succeed();
                }
            });
        }
    }
}
