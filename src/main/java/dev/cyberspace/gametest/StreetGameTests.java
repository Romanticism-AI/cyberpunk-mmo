package dev.cyberspace.gametest;

import com.mojang.logging.LogUtils;
import dev.cyberspace.Cyberspace;
import dev.cyberspace.core.Rules.Role;
import dev.cyberspace.game.StreetNpc;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Integration smoke tests: actual entity and world; not the full StreetRuntime controller. */
@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class StreetGameTests {
    // GameTestHelper measures from the structure block, one block below the template floor.
    private static final int FLOOR_Y = 1;
    private static final int FEET_Y = FLOOR_Y + 1;

    private static BlockPos standingPos(GameTestHelper h, int x, int z) {
        BlockPos feet = new BlockPos(x, FEET_Y, z);
        h.assertBlockPresent(Blocks.STONE, feet.below());
        h.assertBlockPresent(Blocks.AIR, feet);
        return feet;
    }

    private static StreetNpc spawn(GameTestHelper h, Role role, int x, int z) {
        StreetNpc npc = h.spawn(Cyberspace.NPC.get(), standingPos(h, x, z));
        npc.assign(role);
        return npc;
    }
    private static void pass(String id) { LogUtils.getLogger().info("CV_GT_PASS {}", id); }
    private static void wall(GameTestHelper h) {
        for(int z=2; z<=8; z++) for(int y=FEET_Y; y<FEET_Y+3; y++) h.setBlock(5,y,z,Blocks.STONE_BRICKS);
    }
    @GameTest(template="lab_flat", timeoutTicks=60)
    public static void registeredEntities(GameTestHelper h) {
        StreetNpc c=spawn(h,Role.C,2,2), a=spawn(h,Role.A,2,5), b=spawn(h,Role.B,9,5);
        h.runAfterDelay(20, () -> {
            h.assertTrue(c.isAlive() && a.isAlive() && b.isAlive(), "Three NPC must remain alive");
            h.assertTrue(c.role()==Role.C && a.role()==Role.A && b.role()==Role.B, "Role assignment");
            h.assertTrue(!c.getUUID().equals(a.getUUID()) && !a.getUUID().equals(b.getUUID()) && !b.getUUID().equals(c.getUUID()), "Distinct UUIDs");
            h.assertTrue(c.getMaxHealth()==20 && a.getMaxHealth()==20 && b.getMaxHealth()==20, "Registered attributes");
            pass("registered_entities"); h.succeed();
        });
    }
    @GameTest(template="lab_flat", timeoutTicks=80)
    public static void wallVisibility(GameTestHelper h) {
        StreetNpc a=spawn(h,Role.A,2,5), b=spawn(h,Role.B,9,5);
        h.runAfterDelay(5, () -> {
            h.assertTrue(a.hasLineOfSight(b) && b.hasLineOfSight(a), "Open sight must be mutual");
            wall(h);
        });
        h.runAfterDelay(20, () -> {
            h.assertTrue(!a.hasLineOfSight(b) && !b.hasLineOfSight(a), "Solid wall must occlude sight in both directions");
            pass("wall_visibility"); h.succeed();
        });
    }
    @GameTest(template="lab_flat", timeoutTicks=400)
    public static void actualNavigation(GameTestHelper h) {
        wall(h);
        StreetNpc c=spawn(h,Role.C,2,5);
        BlockPos dest=h.absolutePos(standingPos(h, 9, 5));
        Vec3 goal=Vec3.atBottomCenterOf(dest);
        h.runAfterDelay(5, () -> {
            Path path=c.getNavigation().createPath(dest,0);
            h.assertTrue(path!=null && path.canReach(), "Native pathfinder must find a reachable detour");
            h.assertTrue(c.getNavigation().moveTo(path,1.0), "Native navigation must accept path");
        });
        h.succeedWhen(() -> {
            h.assertTrue(c.isAlive(), "NPC must remain alive");
            h.assertTrue(c.position().distanceToSqr(goal)<1.0, "NPC must physically reach the other side of the wall");
            h.assertTrue(h.getBlockState(new BlockPos(5,FEET_Y,5)).is(Blocks.STONE_BRICKS), "Wall must remain intact");
            pass("actual_navigation");
        });
    }
    /** Entity-level safety test; not a test of the incident controller or projectile path. */
    @GameTest(template="lab_flat", timeoutTicks=80)
    public static void damageAuthorization(GameTestHelper h) {
        StreetNpc a=spawn(h,Role.A,2,5), b=spawn(h,Role.B,9,5), c=spawn(h,Role.C,6,2);
        h.runAfterDelay(5, () -> {
            float civilianHealth=c.getHealth(), attackerHealth=a.getHealth(), rivalHealth=b.getHealth();
            h.assertTrue(!c.testHit(a), "Band attack must not damage civilian");
            h.assertTrue(!a.testHit(c), "Civilian must not attack a band member");
            h.assertTrue(!a.hurt(a.damageSources().mobAttack(b),4.0F), "Direct unauthorized damage must be rejected");
            h.assertTrue(c.getHealth()==civilianHealth && a.getHealth()==attackerHealth, "Rejected attacks must leave health unchanged");
            h.assertTrue(b.testHit(a), "Authorized rival hit must be accepted");
            h.assertTrue(b.getHealth()<rivalHealth, "Authorized rival hit must reduce health");
            pass("damage_authorization"); h.succeed();
        });
    }
}
