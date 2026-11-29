package dev.calleviva.workshop;

import com.mojang.logging.LogUtils;
import dev.calleviva.CalleViva;
import dev.calleviva.core.Rules;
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
    @GameTest(template="lab_flat",timeoutTicks=70000)
    public static void districtMapGeometry(GameTestHelper h) {
        var level=h.getLevel();
        // The game-test server is disposable. Load chunks before placing the independent map.
        for(int x=0;x<6;x++)for(int z=4;z<8;z++)level.getChunk(x,z);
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
        // Primitive BFS must preserve shortest routes, contiguous cells and fresh geometry.
        BlockPos routeStart=DistrictMap.at(48,32),routeEnd=DistrictMap.at(48,34);
        var straight=DistrictRoutes.streetRoute(level,routeStart,routeEnd);
        h.assertTrue(straight.size()==3&&straight.getFirst().equals(routeStart)&&straight.getLast().equals(routeEnd),"Shortest two-step street itinerary");
        h.assertTrue(DistrictRoutes.streetRoute(level,routeStart,routeStart).equals(java.util.List.of(routeStart)),"Zero-length route retains origin");
        BlockPos obstruction=DistrictMap.at(48,33);
        level.setBlockAndUpdate(obstruction,Blocks.STONE_BRICKS.defaultBlockState());
        var detour=DistrictRoutes.streetRoute(level,routeStart,routeEnd);
        h.assertTrue(detour.size()==5&&!detour.contains(obstruction),"Fresh obstacle requires shortest detour");
        for(int i=1;i<detour.size();i++)h.assertTrue(detour.get(i-1).distManhattan(detour.get(i))==1&&DistrictMap.walkable(level,detour.get(i)),"Every route step is adjacent and walkable");
        level.setBlockAndUpdate(obstruction,Blocks.AIR.defaultBlockState());
        h.assertTrue(DistrictRoutes.streetRoute(level,routeStart,routeEnd).equals(straight),"Removing obstacle immediately restores route");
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
        java.util.EnumSet<WorkerNpc.Role> away=java.util.EnumSet.noneOf(WorkerNpc.Role.class);
        for(int tick=1;tick<=WorkshopLedger.DAY;tick++){
            final int n=tick;
            h.runAfterDelay(100+n,()->{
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
                    factionDay(h);
                }
            });
        }
    }

    private static void factionDay(GameTestHelper h){
        var level=h.getLevel();var state=new DistrictFactions.State();state.enabled=true;
        var gang=new java.util.EnumMap<DistrictFactions.Person,dev.calleviva.game.StreetNpc>(DistrictFactions.Person.class);
        for(var p:DistrictFactions.Person.values()){
            var n=DistrictFactions.spawn(level,p,p.home);h.assertTrue(n!=null,"Spawn faction identity "+p.id);
            state.identities.put(p,n.getUUID());gang.put(p,n);
        }
        var r=new DistrictFactions(level,state);
        // Real street route: no teleport after initial home spawn. Accelerate rest to morning only.
        final long start=WorkshopLedger.PHASE;
        var civil=CalleViva.WORKER.get().create(level);h.assertTrue(civil!=null,"Civil created");
        civil.assign(WorkerNpc.Role.ROOK);var pos=DistrictMap.at(48,30);civil.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);level.addFreshEntity(civil);
        boolean[] warning={false},panic={false};long[] firstWarn={-1};
        for(int tick=1;tick<=18000;tick++){
            final int n=tick;
            h.runAfterDelay(tick,()->{
                long time=start+n;
                r.step(time,java.util.List.of(civil));
                if(r.warning()){warning[0]=true;if(firstWarn[0]<0)firstWarn[0]=time;}
                if(firstWarn[0]>=0&&time-firstWarn[0]<Rules.WARN)h.assertTrue(r.shots==0,"No shots during first warning");
                panic[0]|=civil.panicked(time);
                if(n==5000){
                    h.assertTrue(gang.get(DistrictFactions.Person.REMACHE).position().distanceToSqr(Vec3.atBottomCenterOf(DistrictFactions.Person.REMACHE.gate()))<2,"East guard at gate");
                    h.assertTrue(gang.get(DistrictFactions.Person.HILO).position().distanceToSqr(Vec3.atBottomCenterOf(DistrictFactions.Person.HILO.gate()))<2,"West guard at gate");
                }
                if(n==11980){
                    h.assertTrue(warning[0]&&r.starts>0,"Natural rival encounter in afternoon");
                    h.assertTrue(panic[0],"Civil perceives actual warning");
                    h.assertTrue(r.shots>0&&r.hits>0,"Physical encounter produces a valid simulated hit");
                    h.assertTrue(civil.getHealth()==civil.getMaxHealth(),"No civilian harm");
                    h.assertTrue(state.identities.size()==8,"Eight persistent identity records");
                    var saved=DistrictFactions.State.load(state.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess()),level.registryAccess());
                    h.assertTrue(saved.identities.equals(state.identities)&&saved.incidentId==state.incidentId&&saved.lastEnd==state.lastEnd,"Persistent census and cooldown");
                    h.assertTrue(java.util.List.copyOf(saved.history).equals(java.util.List.copyOf(state.history)),"Persistent incident history");
                    h.assertTrue(saved.regroupUntil.equals(state.regroupUntil)&&saved.lastSupport.equals(state.lastSupport)&&saved.openShots==state.openShots&&saved.openHits==state.openHits,"Persistent regroup, support cooldown and interrupted counters");
                }
                if(n==18000){
                    h.assertTrue(!r.active(),"Incident ended before rest");
                    h.assertTrue(r.ends>0,"Recorded incident end");
                    h.assertTrue(state.history.size()==r.ends,"Every finished encounter retained");
                    long previous=-Rules.GLOBAL_COOLDOWN;
                    for(var entry:state.history){
                        h.assertTrue(entry.start()-previous>=Rules.GLOBAL_COOLDOWN,"Global cooldown between encounters");
                        h.assertTrue(entry.end()-entry.start()<=DistrictFactions.MAX_INCIDENT_TICKS,"Bounded encounter duration");
                        previous=entry.end();
                    }
                    h.assertTrue(civil.getHealth()==civil.getMaxHealth(),"Civil survives entire encounter");
                    for(var entity:level.getEntitiesOfClass(dev.calleviva.game.StreetNpc.class,WorkerCycle.DISTRICT_AREA,w->!w.districtIdentity().isEmpty()))entity.discard();
                    civil.discard();
                    LogUtils.getLogger().info("CV_GT_PASS district_faction_day census=8 incidents={} shots={} hits={} civilPanic={}",r.starts,r.shots,r.hits,panic[0]);
                    supportRecovery(h);
                }
            });
        }
    }

    /** Explicit support fixture, followed by the existing safety and economic recovery tests. */
    private static void supportRecovery(GameTestHelper h){
        var level=h.getLevel();var state=new DistrictFactions.State();state.enabled=true;
        var caller=DistrictFactions.Person.TIZA;var ally=DistrictFactions.Person.COBRE;var guard=DistrictFactions.Person.REMACHE;var rival=DistrictFactions.Person.VELO;
        var roster=java.util.Map.of(caller,DistrictMap.at(50,32),ally,DistrictMap.at(66,32),guard,DistrictMap.at(54,32),rival,DistrictMap.at(40,32));
        var entities=new java.util.EnumMap<DistrictFactions.Person,dev.calleviva.game.StreetNpc>(DistrictFactions.Person.class);
        for(var e:roster.entrySet()){
            var npc=DistrictFactions.spawn(level,e.getKey(),e.getValue());h.assertTrue(npc!=null,"Support fixture spawn "+e.getKey());
            entities.put(e.getKey(),npc);state.identities.put(e.getKey(),npc.getUUID());
        }
        var runtime=new DistrictFactions(level,state);long start=WorkshopLedger.PHASE;
        runtime.step(start,java.util.List.of());
        h.assertTrue(runtime.active()&&runtime.warning(),"Existing rivals trigger warning");
        h.assertTrue(runtime.requestSupport(caller)==ally&&runtime.supporting(ally),"One nearby same-faction eligible responder");
        h.assertTrue(!runtime.supporting(guard)&&!runtime.supporting(rival)&&runtime.requestSupport(caller)==null,"Guard/rival excluded, alert cannot duplicate");
        for(int tick=1;tick<=80;tick++){
            final int n=tick;h.runAfterDelay(tick,()->{
                runtime.step(start+n,java.util.List.of());
                if(n==80){
                    h.assertTrue(entities.get(ally).position().distanceToSqr(Vec3.atBottomCenterOf(ally.patrolOuter()))<2,"Support physically reaches its outer street post");
                    h.assertTrue(runtime.shots==0,"Support does not fire during warning");
                    // Round-trip an interrupted incident with nonzero counters; do not pretend this is a full server restart.
                    state.openShots=2;state.openHits=1;
                    var loaded=DistrictFactions.State.load(state.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess()),level.registryAccess());
                    var restarted=new DistrictFactions(level,loaded);restarted.step(start+81,java.util.List.of());restarted.step(start+82,java.util.List.of());
                    h.assertTrue(loaded.history.size()==1&&loaded.history.getLast().shots()==2&&loaded.history.getLast().hits()==1,"Interrupted incident logged once with saved counters");
                    h.assertTrue(loaded.unfinished<0&&loaded.regroupUntil.get(caller)==start+81+Rules.RETREAT_WAIT&&loaded.lastSupport.get(caller.faction)==start,"Saved support cooldown and regroup after interruption");
                    entities.values().forEach(e->e.discard());
                    LogUtils.getLogger().info("CV_GT_PASS district_faction_support_restart");civilRecovery(h);
                }
            });
        }
    }

    /** Real collision, protected damage, closed services and resumption of mixed cargo. */
    private static void civilRecovery(GameTestHelper h){
        var level=h.getLevel();var g=WorkerCycle.Layout.district();
        var state=DistrictFactions.State.get(level);state.enabled=true;state.setDirty();
        var r=new DistrictFactions(level,new DistrictFactions.State());
        var a=DistrictFactions.spawn(level,DistrictFactions.Person.TIZA,DistrictMap.at(40,32));
        var b=DistrictFactions.spawn(level,DistrictFactions.Person.VELO,DistrictMap.at(50,32));
        h.assertTrue(a!=null&&b!=null,"Safety fixture fighters");
        h.assertTrue(r.shotClear(a,b),"Open rival path permits fictional hit");
        var neutral=CalleViva.WORKER.get().create(level);h.assertTrue(neutral!=null,"Neutral fixture");
        neutral.assign(WorkerNpc.Role.ROOK);var pos=DistrictMap.at(45,32);neutral.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);level.addFreshEntity(neutral);
        h.assertTrue(!r.shotClear(a,b),"Neutral physically blocks projectile trajectory");
        h.assertTrue(!neutral.hurt(level.damageSources().mobAttack(a),Rules.DAMAGE)&&neutral.getHealth()==neutral.getMaxHealth(),"Civil damage refused");
        neutral.discard();
        level.setBlockAndUpdate(pos,Blocks.STONE_BRICKS.defaultBlockState());level.setBlockAndUpdate(pos.above(),Blocks.STONE_BRICKS.defaultBlockState());
        h.assertTrue(!r.shotClear(a,b),"Physical wall blocks projectile");
        level.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());level.setBlockAndUpdate(pos.above(),Blocks.AIR.defaultBlockState());
        h.assertTrue(r.shotClear(a,b),"Restored open path");
        b.discard();
        var protectedRival=DistrictFactions.spawn(level,DistrictFactions.Person.VELO,DistrictMap.at(48,20));
        h.assertTrue(protectedRival!=null,"Protected rival fixture");
        h.assertTrue(!r.shotClear(a,protectedRival),"No combat inside market");
        h.assertTrue(!protectedRival.testHit(a)&&protectedRival.getHealth()==protectedRival.getMaxHealth(),"Actual damage event cancels protected attack");
        protectedRival.discard();a.discard();
        state.enabled=false;state.setDirty();
        LogUtils.getLogger().info("CV_GT_PASS district_faction_safety");
        var l=new WorkshopLedger();l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var merchant=CalleViva.WORKER.get().create(level);var carrier=CalleViva.WORKER.get().create(level);
        h.assertTrue(merchant!=null&&carrier!=null,"Civil routine fixture");
        merchant.assign(WorkerNpc.Role.NELA);carrier.assign(WorkerNpc.Role.ROOK);
        var market=g.merchant();merchant.moveTo(market.getX()+.5,market.getY(),market.getZ()+.5,0,0);
        var street=DistrictMap.at(48,32);carrier.moveTo(street.getX()+.5,street.getY(),street.getZ()+.5,0,0);
        h.assertTrue(level.addFreshEntity(merchant)&&level.addFreshEntity(carrier),"Civilians spawned");
        h.assertTrue(WorkerCycle.serviceOpen(level,l,WorkerNpc.Role.NELA),"Market initially staffed");
        l.recordScrap();l.depositScrap();l.recordCollection();l.depositCollection();
        h.assertTrue(l.loadSupplies(),"Carrier holds mixed goods");
        merchant.frightened(l.activeTicks());carrier.frightened(l.activeTicks());
        h.assertTrue(!WorkerCycle.serviceOpen(level,l,WorkerNpc.Role.NELA),"Panic immediately closes staffed market");
        for(int tick=1;tick<=1200;tick++){
            final int n=tick;
            h.runAfterDelay(tick,()->{
                l.advance(true,false);WorkerCycle.step(level,l,g,java.util.List.of(merchant,carrier),true);
                if(n==250){
                    h.assertTrue(merchant.panicked(l.activeTicks())&&carrier.panicked(l.activeTicks()),"Twenty-second alert hold");
                    h.assertTrue(DistrictFactions.protectedZone(carrier.position()),"Carrier physically reaches neutral refuge");
                    h.assertTrue(!WorkerCycle.serviceOpen(level,l,WorkerNpc.Role.NELA),"Market remains closed");
                    h.assertTrue(l.carrierScrap()==2&&l.carrierElectronics()==1&&l.scrap()==4&&l.electronics()==2,"No goods teleported during panic");
                }
                if(n==1200){
                    h.assertTrue(!merchant.panicked(l.activeTicks())&&!carrier.panicked(l.activeTicks()),"Panic expires only at safety");
                    h.assertTrue(WorkerCycle.serviceOpen(level,l,WorkerNpc.Role.NELA),"Merchant physically returns, reopens");
                    h.assertTrue(!l.hasSupplyCargo()&&l.scrap()==6&&l.electronics()==3,"Carrier resumes delivery once");
                    merchant.discard();carrier.discard();
                    LogUtils.getLogger().info("CV_GT_PASS district_civil_recovery");identityAndJointDay(h);
                }
            });
        }
    }


    /** Verify duplicate quarantine, then run both controllers with the same day and real entity ticks. */
    private static void identityAndJointDay(GameTestHelper h){
        var level=h.getLevel();
        var person=DistrictFactions.Person.TIZA;
        var state=new DistrictFactions.State();state.enabled=true;
        var original=DistrictFactions.spawn(level,person,person.home);
        h.assertTrue(original!=null,"Canonical identity spawned");
        state.identities.put(person,original.getUUID());
        var runtime=new DistrictFactions(level,state);
        runtime.step(0,java.util.List.of());
        h.assertTrue(runtime.tracked(person),"Canonical actor tracked");
        var duplicate=DistrictFactions.spawn(level,person,DistrictMap.at(84,11));
        h.assertTrue(duplicate!=null,"Duplicate fixture spawned");
        runtime.step(10,java.util.List.of());
        h.assertTrue(!runtime.tracked(person),"Duplicate identity quarantined, no actor available");
        duplicate.discard();
        runtime.step(20,java.util.List.of());
        h.assertTrue(runtime.tracked(person)&&state.identities.get(person).equals(original.getUUID()),"Canonical actor recovers without replacing UUID");
        original.discard();
        LogUtils.getLogger().info("CV_GT_PASS district_identity_quarantine");
        jointDay(h);
    }

    private static void jointDay(GameTestHelper h){
        var level=h.getLevel();var g=WorkerCycle.Layout.district();
        var ledger=new WorkshopLedger();ledger.bindMap();
        for(var m:DistrictMap.markers()){
            level.setBlockAndUpdate(m.pos(),m.vanilla().defaultBlockState());
            level.setBlockAndUpdate(m.pos(),m.replacement().defaultBlockState());
        }
        var workers=new java.util.ArrayList<WorkerNpc>();
        for(var role:WorkerNpc.Role.values()){
            var w=CalleViva.WORKER.get().create(level);h.assertTrue(w!=null,"Joint worker "+role);
            var p=g.homes().get(role);w.assign(role);w.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);
            h.assertTrue(level.addFreshEntity(w),"Joint worker spawned "+role);workers.add(w);
        }
        var state=new DistrictFactions.State();state.enabled=true;
        var gangs=new java.util.ArrayList<dev.calleviva.game.StreetNpc>();
        for(var p:DistrictFactions.Person.values()){
            var npc=DistrictFactions.spawn(level,p,p.home);
            h.assertTrue(npc!=null,"Joint faction "+p.id);state.identities.put(p,npc.getUUID());gangs.add(npc);
        }
        var runtime=new DistrictFactions(level,state);
        var away=java.util.EnumSet.noneOf(WorkerNpc.Role.class);
        boolean[] market={false},offer={false},panic={false};
        for(int tick=1;tick<=WorkshopLedger.DAY;tick++){
            final int n=tick;
            h.runAfterDelay(n,()->{
                int beforeBudget=ledger.merchantBudget(),beforeFunds=ledger.workshopFunds();
                int beforeKits=ledger.merchantKits(),beforeEl=ledger.merchantElectronics(),beforeCh=ledger.merchantScrap();
                ledger.advance(true,false);
                // External merchant income is the bounded export at midnight.
                int export=32*(beforeKits-ledger.merchantKits())+18*(beforeEl-ledger.merchantElectronics())+6*(beforeCh-ledger.merchantScrap());
                h.assertTrue(export>=0&&export<=120&&(n==WorkshopLedger.DAY||export==0),"Bounded export occurs only at midnight");
                h.assertTrue(ledger.merchantBudget()-beforeBudget==export,"Export proceeds match actual goods removed");
                runtime.step(ledger.activeTicks(),workers);
                WorkerCycle.step(level,ledger,g,workers,true);
                if(n%20==0){
                    market[0]|=WorkerCycle.at(workers.get(WorkerNpc.Role.NELA.ordinal()),g.merchant())&&ledger.workHours();
                    offer[0]|=ledger.published();
                    for(var w:workers){
                        h.assertTrue(w.isAlive()&&w.getHealth()==w.getMaxHealth(),"Civil unharmed in joint day "+w.role());
                        panic[0]|=w.panicked(ledger.activeTicks());
                        if(w.position().distanceToSqr(Vec3.atBottomCenterOf(g.homes().get(w.role())))>16)away.add(w.role());
                    }
                    h.assertTrue(state.identities.size()==8,"Faction census unchanged");
                    h.assertTrue(ledger.workshopFunds()%32==0&&ledger.merchantBudget()+ledger.workshopFunds()==beforeBudget+beforeFunds+export,"Conserved merchant/taller payment including declared exports");
                }
                if(n==WorkshopLedger.DAY){
                    h.assertTrue(away.size()==7&&market[0]&&offer[0],"All seven workers leave home, trade and publish");
                    h.assertTrue(runtime.starts>0&&runtime.ends>0&&!runtime.active(),"Natural faction incident closes within joint day");
                    h.assertTrue(ledger.workshopFunds()>0,"A physical kit delivery still succeeds with factions active");
                    h.assertTrue(ledger.activeTicks()==WorkshopLedger.DAY,"Shared clock completes one day");
                    workers.forEach(w->w.discard());
                    for(var entity:level.getEntitiesOfClass(dev.calleviva.game.StreetNpc.class,WorkerCycle.DISTRICT_AREA,w->!w.districtIdentity().isEmpty()))entity.discard();
                    for(int x=0;x<6;x++)for(int z=4;z<8;z++)level.setChunkForced(x,z,false);
                    LogUtils.getLogger().info("CV_GT_PASS district_joint_day census=15 incidents={} commerce={} civilPanic={}",runtime.starts,ledger.workshopFunds(),panic[0]);
                    h.succeed();
                }
            });
        }
    }
}
