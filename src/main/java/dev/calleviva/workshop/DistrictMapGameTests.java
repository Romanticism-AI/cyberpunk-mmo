package dev.calleviva.workshop;

import com.mojang.logging.LogUtils;
import dev.calleviva.CalleViva;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CalleViva.ID)
@PrefixGameTestTemplate(false)
public final class DistrictMapGameTests {
    @GameTest(template="lab_flat",timeoutTicks=28500)
    public static void districtMapGeometry(GameTestHelper h) {
        var level=h.getLevel();
        // The game-test server is disposable. Load chunks before placing the independent map.
        // The native 'execute if loaded' predicate requires a fully loaded chunk, not merely a
        // synchronously obtained chunk during the first test tick. Match the documented installer precondition.
        for(int x=0;x<6;x++)for(int z=4;z<8;z++){level.setChunkForced(x,z,true);level.getChunk(x,z);}
        // GameTest scheduled tick tasks may be revisited; building and marker conversion must be one-shot.
        var started=new java.util.concurrent.atomic.AtomicBoolean();
        h.runAfterDelay(40,()->{if(started.compareAndSet(false,true))buildDistrict(h);});
    }
    private static void buildDistrict(GameTestHelper h){
        var level=h.getLevel();
        // The vanilla map sits high above the flat GameTest fixtures; commands are not packaged in the mod.
        var source=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(48,65,96)).withPermission(4).withSuppressedOutput();
        try{
            var path=Path.of(System.getProperty("calleviva.map.geometry",""));
            for(String line:Files.readAllLines(path)){
                if(line.isBlank()||line.startsWith("#"))continue;
                var parse=level.getServer().getCommands().getDispatcher().parse(line,source);
                h.assertTrue(!parse.getReader().canRead(),"Invalid vanilla map command: "+line);
                level.getServer().getCommands().performPrefixedCommand(source,line);
            }
        }catch(java.io.IOException ex){throw new IllegalStateException("Missing external map source",ex);}
        String error=DistrictMap.validate(level);
        h.assertTrue(error==null,"Map binding validation: "+error);
        // All functional stations must be connected on actual block geometry at street level.
        var visited=new HashSet<BlockPos>();var queue=new ArrayDeque<BlockPos>();
        BlockPos start=DistrictMap.at(48,32);visited.add(start);queue.add(start);
        while(!queue.isEmpty()){
            BlockPos p=queue.remove();
            for(var d:net.minecraft.core.Direction.Plane.HORIZONTAL){
                BlockPos next=p.relative(d);
                if(next.getX()<0||next.getX()>=96||next.getZ()<64||next.getZ()>=128||visited.contains(next))continue;
                if(DistrictMap.walkable(level,next)){visited.add(next);queue.add(next);}
            }
        }
        for(BlockPos station:DistrictMap.stations())h.assertTrue(visited.contains(station),"Disconnected station "+station);
        h.assertTrue(level.getBlockState(new BlockPos(4,84,66)).is(Blocks.POLISHED_BLACKSTONE_BRICKS),"Residential corner support");
        h.assertTrue(level.getBlockState(new BlockPos(6,84,68)).is(Blocks.DEEPSLATE_TILES),"Residential roof interior");
        // Actual vanilla furnishings, storage block entities and unobstructed entrances.
        for(int n=1;n<=3;n++){
            int y=65+5*n;
            for(int x:new int[]{7,19}){
                h.assertTrue(level.getBlockState(new BlockPos(x,y,69)).is(Blocks.CYAN_BED),"Upper bed foot");
                h.assertTrue(level.getBlockState(new BlockPos(x,y,68)).is(Blocks.CYAN_BED),"Upper bed head");
                h.assertTrue(level.getBlockEntity(new BlockPos(x+2,y,68)) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity,"Usable native storage");
                int door=x==7?10:20;
                for(int dx=0;dx<2;dx++)for(int dy=0;dy<3;dy++)h.assertTrue(level.getBlockState(new BlockPos(door+dx,y+dy,77)).isAir(),"Clear residential entry");
            }
            int startZ=68+6*(n-1);
            for(int i=0;i<5;i++)for(int x=26;x<=27;x++){
                var p=new BlockPos(x,y-5+i,startZ+i);
                h.assertTrue(level.getBlockState(p).is(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS),"Continuous stair tread");
                h.assertTrue(level.getBlockState(p.above()).isAir()&&level.getBlockState(p.above(2)).isAir(),"Stair headroom");
            }
            h.assertTrue(DistrictMap.walkable(level,new BlockPos(26,y,startZ+5)),"Flat landing");
        }
        for(var p:java.util.List.of(new BlockPos(6,66,84),new BlockPos(37,66,84),new BlockPos(37,66,107),new BlockPos(68,66,108)))
            h.assertTrue(level.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.SignBlockEntity,"Native wayfinding sign");
        LogUtils.getLogger().info("CV_GT_PASS district_habitable_interiors units=6 stairs=3 signs=4");
        // New neutral service bays are placed by the actual source map, not an isolated mock.
        var surgery=new BlockPos(40,65,84);
        h.assertTrue(level.getBlockState(surgery).is(Blocks.SMITHING_TABLE),"Matasanos surgery station");
        for(var storage:java.util.List.of(new BlockPos(39,65,83),new BlockPos(53,65,83)))
            h.assertTrue(level.getBlockEntity(storage) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity,"Clinical stock container");
        for(var sign:java.util.List.of(new BlockPos(39,68,81),new BlockPos(53,68,81)))
            h.assertTrue(level.getBlockEntity(sign) instanceof net.minecraft.world.level.block.entity.SignBlockEntity,"Service identification");
        h.assertTrue(level.getBlockState(new BlockPos(57,65,83)).is(Blocks.WHITE_BED)&&level.getBlockState(new BlockPos(57,65,84)).is(Blocks.WHITE_BED),"Trauma triage bed");
        var clinical=java.util.List.of(new BlockPos(40,65,81),new BlockPos(41,65,83),new BlockPos(40,65,83),new BlockPos(54,65,81),new BlockPos(55,65,82),new BlockPos(54,65,83),new BlockPos(54,65,84));
        for(var p:clinical){h.assertTrue(visited.contains(p)&&DistrictMap.walkable(level,p),"Connected open clinical station "+p);}
        checkRoute(h,DistrictMap.at(48,32),new BlockPos(40,65,83),"Matasanos from street");
        checkRoute(h,new BlockPos(40,65,83),new BlockPos(54,65,83),"Between medical services");
        LogUtils.getLogger().info("CV_GT_PASS district_clinical_sites sites=2 connected={}",clinical.size());

        // Verify the same bounded itinerary + native segment planner used by live workers.
        var g=WorkerCycle.Layout.district();
        var targets=java.util.Map.of(WorkerNpc.Role.SIMA,g.collect(),WorkerNpc.Role.ROOK,g.depot(),WorkerNpc.Role.TARO,g.mechanic(),WorkerNpc.Role.NELA,g.merchant(),WorkerNpc.Role.IVO,g.food(),WorkerNpc.Role.LIO,g.scrapNodes().get(0).north(),WorkerNpc.Role.MARA,g.fixer());
        for(var entry:targets.entrySet()){
            var from=g.homes().get(entry.getKey());
            checkRoute(h,from,entry.getValue(),entry.getKey()+" outbound");
            checkRoute(h,entry.getValue(),from,entry.getKey()+" return");
        }
        checkRoute(h,g.collect(),g.depot().west(),"electronics to depot");
        checkRoute(h,g.scrapNodes().get(0).north(),g.depot().south(),"scrap to depot");
        checkRoute(h,g.depot(),g.workshop(),"loaded carrier to workshop");
        checkRoute(h,g.workshop(),g.market(),"loaded carrier to market");
        // A closed destination must not be considered reachable by the street itinerary.
        BlockPos blocked=g.food();
        level.setBlockAndUpdate(blocked,Blocks.STONE_BRICKS.defaultBlockState());
        h.assertTrue(DistrictRoutes.streetRoute(level,g.merchant(),blocked).isEmpty(),"Closed station rejects itinerary");
        level.setBlockAndUpdate(blocked,Blocks.AIR.defaultBlockState());
        LogUtils.getLogger().info("CV_MAP native segmented routes 18/18");
        // Native Minecraft structures, exported from the actual placed world, not reconstructed NBT guesses.
        try{
            var output=Path.of(System.getProperty("calleviva.map.export"));
            Files.createDirectories(output);
            for(int z=0;z<2;z++)for(int x=0;x<3;x++){
                var template=new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate();
                template.fillFromWorld(level,new BlockPos(x*32,64,64+z*32),new net.minecraft.core.Vec3i(32,23,32),false,Blocks.STRUCTURE_VOID);
                var tag=template.save(new net.minecraft.nbt.CompoundTag());
                // Includes air to preserve exact geometry; use only in a fresh disposable map area.
                net.minecraft.nbt.NbtIo.writeCompressed(tag,output.resolve("tile_"+x+"_"+z+".nbt"));
            }
        }catch(java.io.IOException ex){throw new IllegalStateException("Native structure export failed",ex);}
        LogUtils.getLogger().info("CV_GT_PASS district_map_geometry reachable={}",visited.size());
        physicalDay(h,g);
    }

    /** Separate disposable fixture: never read the same volume that geometry/day tests mutate.
     * Translate every coordinate triple in the actual source guard, not an alternate guard implementation.
     */
    @GameTest(template="lab_flat",timeoutTicks=200)
    public static void districtInstallPreflight(GameTestHelper h){
        var l=h.getLevel();
        for(int x=10;x<16;x++)for(int z=4;z<8;z++){l.setChunkForced(x,z,true);l.getChunk(x,z);}
        var started=new java.util.concurrent.atomic.AtomicBoolean();
        h.runAfterDelay(40,()->{
            if(!started.compareAndSet(false,true))return;
            try{testPreflight(h);h.succeed();}
            finally{for(int x=10;x<16;x++)for(int z=4;z<8;z++)l.setChunkForced(x,z,false);}
        });
    }
    private static String shiftGuard(String line){
        var m=java.util.regex.Pattern.compile("(?<![\\w.-])(-?\\d+) (-?\\d+) (-?\\d+)(?=\\s|$)").matcher(line);
        return m.replaceAll(r->(Integer.parseInt(r.group(1))+160)+" "+r.group(2)+" "+r.group(3));
    }
    private static void testPreflight(GameTestHelper h){
        var level=h.getLevel();var marker=new BlockPos(160,90,64);
        var source=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(208,65,96)).withPermission(4).withSuppressedOutput();
        try{
            var dir=Path.of(System.getProperty("calleviva.map.geometry")).getParent();
            var lines=Files.readAllLines(dir.resolve("preflight.mcfunction"));
            h.assertTrue(Files.readString(dir.resolve("build.mcfunction")).contains("execute if function calleviva_map:preflight run function calleviva_map:build_checked"),"Positive preflight gate");
            h.assertTrue(lines.stream().filter(l->l.startsWith("execute unless block ")).count()==1024,"Reference slice covers every cell");
            h.assertTrue(lines.stream().filter(l->l.startsWith("execute unless blocks ")).count()==137,"All remaining slices compared");
            var commands=lines.stream().filter(line->line.endsWith("run return fail")).map(DistrictMapGameTests::shiftGuard)
                .map(line->line.replace("run return fail","run setblock 160 90 64 minecraft:redstone_block")).toList();
            for(int x=160;x<256;x++)for(int z=64;z<128;z++)for(int y=64;y<87;y++)
                if(!level.getBlockState(new BlockPos(x,y,z)).isAir())throw new IllegalStateException("Isolated preflight fixture not empty at "+x+","+y+","+z);
            for(String cmd:commands){
                var parse=level.getServer().getCommands().getDispatcher().parse(cmd,source);
                h.assertTrue(!parse.getReader().canRead(),"Invalid guard command: "+cmd);
                level.getServer().getCommands().performPrefixedCommand(source,cmd);
                h.assertTrue(level.getBlockState(marker).isAir(),"Empty isolated volume rejected: "+cmd);
            }
            for(var obstacle:java.util.List.of(new BlockPos(191,64,95),new BlockPos(255,86,127))){
                level.setBlockAndUpdate(obstacle,Blocks.STONE.defaultBlockState());
                try{
                    level.setBlockAndUpdate(marker,Blocks.AIR.defaultBlockState());
                    for(String cmd:commands)level.getServer().getCommands().performPrefixedCommand(source,cmd);
                    h.assertTrue(level.getBlockState(marker).is(Blocks.REDSTONE_BLOCK),"Reject occupied cell "+obstacle);
                    h.assertTrue(level.getBlockState(obstacle).is(Blocks.STONE),"Never overwrite obstacle");
                }finally{level.setBlockAndUpdate(obstacle,Blocks.AIR.defaultBlockState());}
            }
            LogUtils.getLogger().info("CV_GT_PASS district_install_preflight volume=141312 isolated=true");
        }catch(java.io.IOException ex){throw new IllegalStateException("Missing preflight source",ex);}
        finally{level.setBlockAndUpdate(marker,Blocks.AIR.defaultBlockState());}
    }

    /** Test planner from each successive segment boundary, not physical traversal. */
    private static void checkRoute(GameTestHelper h,BlockPos from,BlockPos to,String label){
        var level=h.getLevel();var probe=CalleViva.WORKER.get().create(level);
        h.assertTrue(probe!=null,"Pathfinder probe created");
        try{
            var visited=new HashSet<BlockPos>();
            BlockPos cursor=from;
            for(int i=0;i<128&&!cursor.equals(to);i++){
                h.assertTrue(visited.add(cursor),"Route loop: "+label+" at "+cursor);
                probe.moveTo(cursor.getX()+.5,cursor.getY(),cursor.getZ()+.5,0,0);
                probe.setOnGround(true);
                probe.getNavigation().stop();
                var path=DistrictRoutes.nextPath(probe,to);
                h.assertTrue(path!=null&&path.canReach(),"Native route segment: "+label+" from "+cursor);
                cursor=path.getTarget();
            }
            h.assertTrue(cursor.equals(to),"Route must reach final destination: "+label);
        }finally{probe.discard();}
    }

    /**
     * One unaccelerated logical day, real entity ticks and real scheduled resource ticks.
     * Force chunks only in disposable test world; production never does this.
     * No player required for this isolated controller test; no teleports after spawn.
     */
    private static void physicalDay(GameTestHelper h,WorkerCycle.Layout g){
        var level=h.getLevel();var ledger=new WorkshopLedger();ledger.bindMap();
        for(int x=0;x<6;x++)for(int z=4;z<8;z++)level.setChunkForced(x,z,true);
        for(var m:DistrictMap.markers())level.setBlockAndUpdate(m.pos(),m.replacement().defaultBlockState());
        var workers=new java.util.ArrayList<WorkerNpc>();
        for(var role:WorkerNpc.Role.values()){
            var w=CalleViva.WORKER.get().create(level);h.assertTrue(w!=null,"Worker created "+role);
            var p=g.homes().get(role);w.assign(role);w.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);
            h.assertTrue(level.addFreshEntity(w),"Worker spawned "+role);workers.add(w);
        }
        // Allow chunk tickets to settle before starting the active clock.
        boolean[] published={false};
        long first=level.getGameTime()+100;
        long[] lastWorldTick={-1};
        int[] elapsed={0};
        java.util.EnumSet<WorkerNpc.Role> away=java.util.EnumSet.noneOf(WorkerNpc.Role.class);
        // A single tick callback, not 24,000 independent scheduled callbacks.
        h.onEachTick(()->{
                long worldTick=level.getGameTime();
                if(worldTick<first||worldTick==lastWorldTick[0]||elapsed[0]>=WorkshopLedger.DAY)return;
                lastWorldTick[0]=worldTick;
                int n=++elapsed[0];
                ledger.advance(true,false);WorkerCycle.step(level,ledger,g,workers,true);
                if(n%20==0){
                    published[0]|=ledger.published();
                    for(var w:workers){
                        h.assertTrue(w.isAlive(),"Worker alive: "+w.role());
                        if(w.position().distanceToSqr(Vec3.atBottomCenterOf(g.homes().get(w.role())))>16)away.add(w.role());
                    }
                }
                if(n==WorkshopLedger.PHASE-20){
                    h.assertTrue(ledger.workshopKits()==0&&ledger.merchantKits()==2,"No work during rest");
                    for(var w:workers)h.assertTrue(WorkerCycle.at(w,g.homes().get(w.role())),"Initial rest "+w.role());
                }
                if(n==2*WorkshopLedger.PHASE-20){
                    h.assertTrue(away.size()==7,"All workers physically leave home: "+away);
                    h.assertTrue(ledger.workshopKits()==2,"Morning two kits; actual Taro arrival");
                    h.assertTrue(ledger.scrap()>0&&ledger.electronics()>0,"Both raw materials supplied by NPCs");
                    h.assertTrue(ledger.merchantKits()==2&&ledger.workshopFunds()==0,"No early market delivery");
                    h.assertTrue(published[0],"Mara publishes an actual offer while at office");
                    h.assertTrue(WorkerCycle.at(workers.get(WorkerNpc.Role.NELA.ordinal()),g.merchant()),"Nela physically at market");
                    h.assertTrue(WorkerCycle.at(workers.get(WorkerNpc.Role.IVO.ordinal()),g.food()),"Ivo physically at food stall");
                }
                if(n==3*WorkshopLedger.PHASE-20){
                    h.assertTrue(ledger.merchantKits()==4&&ledger.workshopFunds()==64&&ledger.merchantBudget()==336,"Rook's physical delivery settled exactly two kits");
                    h.assertTrue(ledger.carrierKits()==0,"No duplicated transit kits");
                }
                if(n==WorkshopLedger.DAY-20){
                    h.assertTrue(!ledger.published(),"Market and fixer closed");
                    for(var w:workers)h.assertTrue(WorkerCycle.at(w,g.homes().get(w.role())),"Physically returned home: "+w.role()+" pos="+w.blockPosition());
                }
                if(n==WorkshopLedger.DAY){
                    h.assertTrue(ledger.activeTicks()==WorkshopLedger.DAY,"One complete 24000-tick day");
                    h.assertTrue(ledger.rations()==30,"Bounded external food replenishment");
                    h.assertTrue(ledger.workshopFunds()==64,"Workshop income not reset overnight");
                    for(var w:workers)w.discard();
                    for(var m:DistrictMap.markers())level.setBlockAndUpdate(m.pos(),m.vanilla().defaultBlockState());
                    LogUtils.getLogger().info("CV_GT_PASS district_physical_day workers=7 ticks={} workshopFunds={}",ledger.activeTicks(),ledger.workshopFunds());
                    verticalWalk(h);
                }
        });
    }


    /** Physical round trips on all three existing stair flights; no synthetic movement. */
    private static void verticalWalk(GameTestHelper h){
        var level=h.getLevel();
        var foot=new BlockPos(26,65,67);
        var landings=java.util.List.of(new BlockPos(26,70,73),new BlockPos(26,75,79),new BlockPos(26,80,85));
        var npc=CalleViva.WORKER.get().create(level);
        try{
            h.assertTrue(npc!=null,"Vertical probe created");
            h.assertTrue(DistrictMap.walkable(level,foot),"Stair foot walkable");
            npc.assign(WorkerNpc.Role.ROOK);
            npc.moveTo(26.5,65,67.5,0,0);
            h.assertTrue(level.addFreshEntity(npc),"Vertical probe spawned");
        }catch(RuntimeException e){
            if(npc!=null)npc.discard();
            for(int x=0;x<6;x++)for(int z=4;z<8;z++)level.setChunkForced(x,z,false);
            throw e;
        }
        long start=level.getGameTime();
        boolean[] returning={false},done={false};
        int[] flight={0};
        boolean[] transfer={false};
        long[] legStart={start};
        long[] last={-1};
        h.onEachTick(()->{
            if(done[0]||last[0]==level.getGameTime())return;
            last[0]=level.getGameTime();
            try{
                h.assertTrue(npc.isAlive(),"Vertical probe alive");
                h.assertTrue(last[0]-legStart[0]<1000,"Vertical round trip timeout at "+npc.position()+" returning="+returning[0]);
                BlockPos lower=flight[0]==0?foot:landings.get(flight[0]-1);
                BlockPos upper=landings.get(flight[0]);
                BlockPos target=transfer[0]?lower:(returning[0]?lower:upper);
                if(npc.position().distanceToSqr(Vec3.atBottomCenterOf(target))<.64){
                    npc.getNavigation().stop();
                    if(transfer[0]){transfer[0]=false;return;}
                    if(returning[0]){
                        LogUtils.getLogger().info("CV_GT_PASS district_vertical_walk_{} roundtrip=true ticks={}",upper.getY(),last[0]-legStart[0]);
                        if(flight[0]==0)LogUtils.getLogger().info("CV_GT_PASS district_vertical_walk landing=70 roundtrip=true ticks={}",last[0]-start);
                        if(flight[0]==2){done[0]=true;h.succeed();return;}
                        // Climb the verified flight again to reach the next flight's foot.
                        returning[0]=false;
                        flight[0]++;
                        transfer[0]=true;
                        legStart[0]=last[0];
                        return;
                    }
                    returning[0]=true;
                    target=lower;
                }
                // The probe is spawned inside the day callback, before its first entity tick.
                // Let gravity establish ground contact before asking the native walk evaluator.
                // During descent navigation may finish while the mob is still airborne.
                // Wait for the actual landing before requesting another walk path.
                if(last[0]-start<20||!npc.onGround())return;
                if(npc.getNavigation().isDone()){
                    var path=npc.getNavigation().createPath(target,0);
                    if(path==null||!path.canReach()){
                        // Native evaluator may reject a full flight; try its actual intermediate
                        // stair cells, never move the entity directly or accept a partial round trip.
                        int z=npc.blockPosition().getZ();
                        int nextZ=returning[0]?Math.max(lower.getZ(),z-1):Math.min(upper.getZ(),z+1);
                        // The next flight starts at the previous landing; use the actual tread elevation.
                        int band=Math.max(0,Math.min(2,(nextZ-68)/6));
                        int y=Math.max(65,Math.min(65+5*(band+1),65+5*band+nextZ-(67+6*band)));
                        var segment=new BlockPos(26,y,nextZ);
                        path=npc.getNavigation().createPath(segment,0);
                        h.assertTrue(path!=null&&path.canReach(),"Native vertical segment "+segment+" toward "+target+" from "+npc.position()+" grounded="+npc.onGround());
                    }
                    npc.getNavigation().moveTo(path,1.0);
                }
            }catch(RuntimeException e){done[0]=true;throw e;}
            finally{
                if(done[0]){
                    npc.discard();
                    for(int x=0;x<6;x++)for(int z=4;z<8;z++)level.setChunkForced(x,z,false);
                }
            }
        });
    }
}
