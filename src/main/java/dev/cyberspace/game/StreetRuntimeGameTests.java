package dev.cyberspace.game;

import com.mojang.logging.LogUtils;
import dev.cyberspace.Cyberspace;
import dev.cyberspace.core.Rules.Role;
import dev.cyberspace.core.Rules.State;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises production geometry and an isolated civilian tick-loop fixture. */
@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class StreetRuntimeGameTests {
    private static final int FEET_Y=2;

    private static StreetNpc spawn(GameTestHelper h, Role role, int x, int z) {
        BlockPos feet=new BlockPos(x,FEET_Y,z);
        h.assertBlockPresent(Blocks.STONE,feet.below());
        h.assertBlockPresent(Blocks.AIR,feet);
        StreetNpc npc=h.spawn(Cyberspace.NPC.get(),feet);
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
    /** Real tick body: peaceful start, warning, no early fire and withdrawal. */
    @GameTest(template="lab_flat",timeoutTicks=220)
    public static void runtimeIncidentWarning(GameTestHelper h) {
        // Shift the logical street so the small flat template contains the southern encounter.
        StreetNpc a=spawn(h,Role.A,2,5), b=spawn(h,Role.B,9,5), c=spawn(h,Role.C,6,8);
        BlockPos floor=h.absolutePos(new BlockPos(-10,FEET_Y-1,-14));
        StreetRuntime runtime=StreetRuntime.isolatedFixture(h.getLevel(),floor,a,b,c);
        Vec3 pa=a.position(),pb=b.position();
        for(int t=1;t<=145;t++){
            final int now=t;
            h.runAfterDelay(t,()->{
                // Keep the fixture's initial encounter reproducible until armed; warning itself stops navigation.
                if(now<=10){
                    a.getNavigation().stop(); b.getNavigation().stop();
                    a.moveTo(pa.x,pa.y,pa.z,0,0); b.moveTo(pb.x,pb.y,pb.z,0,0);
                    a.setDeltaMovement(Vec3.ZERO); b.setDeltaMovement(Vec3.ZERO);
                }
                if(now==11)runtime.armEncounter();
                if(now==121){
                    b.setHealth(6);
                }
                runtime.step(true);
                if(now==10)h.assertTrue(!runtime.incidentActive()&&runtime.shotCount()==0,"Unarmed runtime must remain peaceful");
                if(now==20)h.assertTrue(runtime.incidentActive()&&runtime.incidentStarted()==20,"Armed visible encounter must start on evaluation tick");
                if(now>=26&&now<120){
                    h.assertTrue(runtime.incidentActive()&&runtime.incidentId()==1,"Only one incident during warning");
                    h.assertTrue(runtime.actorState(Role.A)==State.WARNING&&runtime.actorState(Role.B)==State.WARNING,"Both rivals must warn before combat");
                    h.assertTrue(runtime.shotCount()==0,"No shots during 100 tick warning");
                    h.assertTrue(a.getHealth()==a.getMaxHealth()&&b.getHealth()==b.getMaxHealth(),"No rival damage during warning");
                }
                if(now==40)h.assertTrue(runtime.actorState(Role.C)==State.FLEE,"Visible incident must interrupt civilian routine");
                if(now==145){
                    h.assertTrue(!runtime.incidentActive()&&runtime.incidentId()==1,"Withdrawal must terminate incident without immediate restart");
                    h.assertTrue(c.isAlive()&&c.getHealth()==c.getMaxHealth(),"Civilian must remain unharmed");
                    LogUtils.getLogger().info("CV_GT_PASS runtime_incident_warning");
                    h.succeed();
                }
            });
        }
    }
    /** Native pathfinding and real occupancy: cached reservations must be invalidated immediately. */
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void runtimeCoverReservation(GameTestHelper h) {
        StreetNpc a=spawn(h,Role.A,2,5), b=spawn(h,Role.B,9,5);
        // Logical markers (13,12)/(17,12) map to (3,5)/(7,5).
        StreetRuntime runtime=StreetRuntime.isolatedFixture(h.getLevel(),
                h.absolutePos(new BlockPos(-10,FEET_Y-1,-7)),a,b);
        Vec3 left=Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3,FEET_Y,5)));
        Vec3 right=Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(7,FEET_Y,5)));
        for(int y=FEET_Y;y<FEET_Y+3;y++)for(int z=2;z<=8;z++)h.setBlock(5,y,z,Blocks.STONE_BRICKS);
        h.runAfterDelay(5,()->{
            h.assertTrue(!a.hasLineOfSight(b),"Wall must occlude the rivals");
            // Inject the previously observed threat position; actual occlusion, occupancy and paths are production code.
            h.assertTrue(left.equals(runtime.selectCover(Role.A,b.getEyePosition())),"A must reserve the reachable occluded left marker");
            h.assertTrue(right.equals(runtime.selectCover(Role.B,a.getEyePosition())),"B must reserve the distinct reachable right marker");
            h.assertTrue(left.equals(runtime.selectCover(Role.A,b.getEyePosition())),"A may reuse a still-valid cached marker");
            spawn(h,Role.C,3,5);
            h.assertTrue(runtime.selectCover(Role.A,b.getEyePosition())==null,"A must release an occupied marker even before cache expiry and with no path budget");
            h.assertTrue(right.equals(runtime.selectCover(Role.B,a.getEyePosition())),"Invalidating A must not release B's valid marker");
            for(int y=FEET_Y;y<FEET_Y+3;y++)for(int z=2;z<=8;z++)h.setBlock(5,y,z,Blocks.AIR);
            h.assertTrue(runtime.selectCover(Role.B,a.getEyePosition())==null,"Removing the wall must invalidate cached cover immediately");
            LogUtils.getLogger().info("CV_GT_PASS runtime_cover_reservation");
            h.succeed();
        });
    }

    /** Assert actual NeoForge mod loading, not merely the presence of a downloaded file. */
    @GameTest(template="lab_flat",timeoutTicks=40)
    public static void runtimePackLoaded(GameTestHelper h) {
        var mods=net.neoforged.fml.ModList.get();
        h.assertTrue(mods.isLoaded("cyberspace"),"Our mod must be loaded");
        for(String id:System.getProperty("cyberspace.pack.expected","").split(",")){
            if(!id.isBlank())h.assertTrue(mods.isLoaded(id),"Expected pack mod not loaded: "+id);
        }
        LogUtils.getLogger().info("CV_GT_PASS runtime_pack_loaded expected={}",System.getProperty("cyberspace.pack.expected",""));
        h.succeed();
    }

}
