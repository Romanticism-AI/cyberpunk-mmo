package dev.cyberspace.workshop;

import com.mojang.logging.LogUtils;
import dev.cyberspace.Cyberspace;
import dev.cyberspace.core.Rules;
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

@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class DistrictMapGameTests {
    @GameTest(template="lab_flat",timeoutTicks=160000)
    public static void districtMapGeometry(GameTestHelper h) {
        var level=h.getLevel();
        // The game-test server is disposable. Load chunks before placing the independent map.
        // The native 'execute if loaded' predicate requires a fully loaded chunk, not merely a
        // synchronously obtained chunk during the first test tick. Match the documented installer precondition.
        for(int x=0;x<6;x++)for(int z=4;z<8;z++){level.setChunkForced(x,z,true);level.getChunk(x,z);}
        for(int x=0;x<4;x++)for(int z=2;z<4;z++){level.setChunkForced(x,z,true);level.getChunk(x,z);}
        for(int x=6;x<8;x++)for(int z=5;z<7;z++){level.setChunkForced(x,z,true);level.getChunk(x,z);}
        // GameTest scheduled tick tasks may be revisited; building and marker conversion must be one-shot.
        // One callback registered before any phase starts. Never mutate GameTestInfo's
        // scheduled task map from within its iterator (fastutil may throw).
        final Runnable[] phase={null};
        final long start=level.getGameTime()+40;
        phase[0]=()->{if(level.getGameTime()>=start)buildDistrict(h,phase);};
        h.onEachTick(()->{if(phase[0]!=null)phase[0].run();});
    }
    private static void buildDistrict(GameTestHelper h,Runnable[] phase){
        var level=h.getLevel();
        // The vanilla map sits high above the flat GameTest fixtures; commands are not packaged in the mod.
        var source=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(48,65,96)).withPermission(4).withSuppressedOutput();
        try{
            var path=Path.of(System.getProperty("cyberspace.map.geometry",""));
            for(String line:Files.readAllLines(path)){
                if(line.isBlank()||line.startsWith("#"))continue;
                var parse=level.getServer().getCommands().getDispatcher().parse(line,source);
                h.assertTrue(!parse.getReader().canRead(),"Invalid vanilla map command: "+line);
                level.getServer().getCommands().performPrefixedCommand(source,line);
            }
            for(String line:Files.readAllLines(path.resolveSibling("housing_geometry.mcfunction"))){
                if(line.isBlank()||line.startsWith("#"))continue;
                var parse=level.getServer().getCommands().getDispatcher().parse(line,source);
                h.assertTrue(!parse.getReader().canRead(),"Invalid housing command: "+line);
                level.getServer().getCommands().performPrefixedCommand(source,line);
            }
            for(int id=9;id<=HousingService.LAST;id++){var u=HousingService.unit(id);h.assertTrue(HousingService.ready(level,u)&&DistrictMap.walkable(level,u.entrance()),"New player home "+HousingService.label(id));}
            for(int i=0;i<HousingExpansion.RESIDENTS;i++)h.assertTrue(HousingService.ready(level,HousingExpansion.residentUnit(i)),"Reserved NPC home "+i);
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
        h.assertTrue(SewerZone.present(level)&&visited.contains(SewerZone.APPROACH),"Physical U01 entrance connected to street");
        for(int y=58;y<=65;y++)h.assertTrue(level.getBlockState(new BlockPos(90,y,121)).is(Blocks.LADDER),"Continuous access ladder "+y);
        var underground=new HashSet<BlockPos>();var lower=new ArrayDeque<BlockPos>();lower.add(SewerZone.LANDING);underground.add(SewerZone.LANDING);
        while(!lower.isEmpty()){var here=lower.remove();for(var d:net.minecraft.core.Direction.Plane.HORIZONTAL){var next=here.relative(d);if(SewerZone.contains(Vec3.atCenterOf(next))&&!underground.contains(next)&&DistrictMap.walkable(level,next)){underground.add(next);lower.add(next);}}}
        for(var m:SewerZone.markers()){
            h.assertTrue(level.getBlockState(m.pos()).is(m.vanilla()),"Real U01 resource marker");
            h.assertTrue(java.util.stream.Stream.of(m.pos().north(),m.pos().south(),m.pos().east(),m.pos().west()).anyMatch(underground::contains),"Reachable lower resource");
        }
        for(var m:SewerZone.organicMarkers())h.assertTrue(level.getBlockState(m.pos()).is(m.vanilla())&&java.util.stream.Stream.of(m.pos().north(),m.pos().south(),m.pos().east(),m.pos().west()).anyMatch(underground::contains),"Organic resource physically accessible");
        for(var pos:BatColony.ROOSTS)h.assertTrue(BatColony.safeRoost(level,pos),"Physical bat roost: "+pos);
        for(var pos:BatColony.GUANO)h.assertTrue(underground.contains(pos),"Guano floor accessible: "+pos);
        for(var spawn:SewerZone.ratSpawnPositions())h.assertTrue(underground.contains(spawn)&&SewerZone.ratHabitat(Vec3.atCenterOf(spawn)),"Rat habitat connected to actual lower gallery: "+spawn);
        h.assertTrue(AgricultureService.present(level)&&AgricultureService.machineMarkersPresent(level),"Actual U02 stations, machine fixtures and plots built");
        for(var pos:java.util.List.of(AgricultureService.WATER,AgricultureService.FILTER,AgricultureService.LAB,AgricultureService.MILL))h.assertTrue(java.util.stream.Stream.of(pos.north(),pos.south(),pos.east(),pos.west()).anyMatch(underground::contains),"U02 station accessible "+pos);
        h.assertTrue(level.getBlockState(AgricultureService.ORGANIC_PROCESSOR).is(Blocks.SMOKER)&&java.util.stream.Stream.of(AgricultureService.ORGANIC_PROCESSOR.north(),AgricultureService.ORGANIC_PROCESSOR.south(),AgricultureService.ORGANIC_PROCESSOR.east(),AgricultureService.ORGANIC_PROCESSOR.west()).anyMatch(underground::contains),"Organic processor has actual walking access");
        for(var pos:AgricultureService.PLOTS.subList(0,4))h.assertTrue(java.util.stream.Stream.of(pos.north(),pos.south(),pos.east(),pos.west()).anyMatch(underground::contains),"U02 plot accessible "+pos);
        var sewerLedger=new WorkshopLedger();sewerLedger.bindMap();sewerLedger.enableSewer();sewerLedger.enableBioFood();sewerLedger.enableAgriculture();
        sewerLedger.wild.upgrade(level,sewerLedger);
        h.assertTrue(sewerLedger.wild.place(level,sewerLedger,WildPatches.Kind.DUNG,Vec3.atCenterOf(new BlockPos(76,58,112)),null)&&sewerLedger.wild.place(level,sewerLedger,WildPatches.Kind.GUANO,Vec3.atCenterOf(new BlockPos(89,62,117)),null),"Actual rat and bat positions generate physical floor piles");
        var patches=sewerLedger.wild.markers();h.assertTrue(patches.size()==2&&patches.stream().allMatch(m->level.getBlockState(m.pos()).is(m.replacement())&&(underground.contains(m.pos())||m.pos().getY()==59)),"Dynamic nodes on reachable floor surfaces");
        var reg=level.registryAccess();sewerLedger=WorkshopLedger.load(sewerLedger.save(new net.minecraft.nbt.CompoundTag(),reg),reg);var bag=new net.minecraft.world.SimpleContainer(2);
        for(var m:patches){h.assertTrue(sewerLedger.wild.extract(level,sewerLedger,m.pos(),m.replacement(),bag,2,ResourceQuality.STANDARD)==RecoveryNodeBlock.Result.EXTRACTED&&!sewerLedger.wild.matches(m.pos(),m.replacement())&&level.getBlockState(m.pos()).isAir(),"Single extraction removes the physical pile");}
        h.assertTrue(InventoryOps.count(bag,2,WorkshopContent.RAT_DUNG.get())==1&&InventoryOps.count(bag,2,WorkshopContent.BAT_GUANO.get())==1,"One pile equals one item, after roundtrip");
        h.assertTrue(SewerZone.playerArea(sewerLedger,Vec3.atCenterOf(SewerZone.LANDING))&&!WorkerCycle.DISTRICT_AREA.contains(Vec3.atCenterOf(SewerZone.LANDING)),"Underground activity independent of street combat");
        h.assertTrue(DistrictProtection.restricted(true,true,SewerZone.LANDING,false)&&!DistrictProtection.restricted(true,false,SewerZone.LANDING,false),"Only expanded maps protect U01");
        h.assertTrue(WorkshopLedger.load(sewerLedger.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess()),level.registryAccess()).sewerEnabled(),"U01 flag persists");
        LogUtils.getLogger().info("CV_GT_PASS district_sewer_geometry reachable={}",underground.size());
        h.assertTrue(BioFoodService.present(level)&&visited.contains(BioFoodService.APPROACH),"B01 culture tanks are constructed and reachable");
        h.assertTrue(visited.contains(WorkerCycle.Layout.district().food().south())&&level.getBlockState(new BlockPos(53,65,77)).is(Blocks.POLISHED_ANDESITE_SLAB)&&level.getBlockEntity(new BlockPos(54,66,72)) instanceof net.minecraft.world.level.block.entity.SignBlockEntity,"Community dining furniture and serving approach");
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
        for(int id=5;id<=8;id++){
            var unit=HousingService.unit(id);
            h.assertTrue(HousingService.ready(level,unit)&&HousingService.allocatable(level,unit),"Physical vacant apartment "+id);
            var barrel=(net.minecraft.world.level.block.entity.BarrelBlockEntity)level.getBlockEntity(unit.storage());
            try{
                barrel.setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE));
                h.assertTrue(HousingService.ready(level,unit)&&!HousingService.allocatable(level,unit),"Legacy storage contents block allocation "+id);
            }finally{barrel.clearContent();barrel.setChanged();}
            h.assertTrue(HousingService.allocatable(level,unit),"Reconciled unit can be assigned "+id);
            var entrance=level.getBlockState(unit.entrance());
            try{
                level.setBlockAndUpdate(unit.entrance(),Blocks.STONE.defaultBlockState());
                h.assertTrue(!HousingService.ready(level,unit)&&!HousingService.allocatable(level,unit)
                    &&HousingService.storageReady(level,unit),"Blocked entrance cannot transfer tenancy but does not strand owner storage "+id);
            }finally{level.setBlockAndUpdate(unit.entrance(),entrance);}
            h.assertTrue(HousingService.allocatable(level,unit),"Restored entrance allows future rental "+id);

        }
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
        h.assertTrue(level.getBlockState(CleanupService.MARKET_BIN).is(Blocks.COMPOSTER)&&level.getBlockState(CleanupService.INCIDENT_BIN).is(Blocks.COMPOSTER),"Physical refuse sites");
        h.assertTrue(visited.contains(new BlockPos(37,65,80))&&visited.contains(new BlockPos(34,65,102)),"Reachable refuse sites");
        LogUtils.getLogger().info("CV_GT_PASS district_cleanup_sites");
        var yardEntry=new BlockPos(80,65,104);var sortingPosition=new BlockPos(82,65,109);
        h.assertTrue(visited.contains(yardEntry)&&visited.contains(sortingPosition),"Reachable Chatarreros sorting counter");
        h.assertTrue(level.getBlockState(sortingPosition.north()).is(Blocks.GRINDSTONE),"Sorting bench");
        h.assertTrue(level.getBlockEntity(sortingPosition.east()) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity,"Sorting storage");
        h.assertTrue(level.getBlockEntity(new BlockPos(84,65,108)) instanceof net.minecraft.world.level.block.entity.SignBlockEntity,"Chatarreros sign");
        checkRoute(h,yardEntry,sortingPosition,"Salvage yard to sorting counter");
        checkRoute(h,DistrictFactions.Person.BRONCE.briefing(),sortingPosition,"Bronce to S02");
        checkRoute(h,sortingPosition,DistrictFactions.Person.BRONCE.home,"Bronce returns to refuge");
        h.assertTrue(level.getBlockState(WorkerCycle.Layout.district().mechanic().south()).is(Blocks.SMITHING_TABLE),"Mechanic player station");
        LogUtils.getLogger().info("CV_GT_PASS district_sorting_counter");
        var chemicalEntry=new BlockPos(16,65,104);var chemicalOperator=new BlockPos(24,65,117);
        h.assertTrue(visited.contains(chemicalEntry)&&visited.contains(chemicalOperator),"Quimiobarones connected to district");
        h.assertTrue(level.getBlockState(chemicalOperator.north()).is(Blocks.BREWING_STAND),"Native preparation instrument");
        h.assertTrue(level.getBlockState(new BlockPos(25,65,116)).is(Blocks.CAULDRON),"Native processing vessel");
        h.assertTrue(level.getBlockEntity(chemicalOperator.east()) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity,"Native chemical storage");
        h.assertTrue(level.getBlockEntity(new BlockPos(26,65,117)) instanceof net.minecraft.world.level.block.entity.SignBlockEntity,"Q01 semantic sign");
        checkRoute(h,chemicalEntry,chemicalOperator,"Quimiobarones entry to preparation");
        checkRoute(h,DistrictFactions.Person.SABLE.briefing(),chemicalOperator,"Sable to Q01");
        checkRoute(h,chemicalOperator,chemicalEntry,"Quimiobarones return");
        LogUtils.getLogger().info("CV_GT_PASS district_quimiobarones_site");
        // Verify the same bounded itinerary + native segment planner used by live workers.
        var g=WorkerCycle.Layout.district();
        h.assertTrue(g.homes().keySet().equals(java.util.EnumSet.allOf(WorkerNpc.Role.class)),"Every civil role has a home");
        h.assertTrue(new java.util.HashSet<>(g.homes().values()).size()==9,"Nine distinct civil home stations");
        h.assertTrue(g.homes().get(WorkerNpc.Role.MARA).equals(DistrictMap.at(11,7)),"Existing fixer home preserved");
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
        checkRoute(h,g.homes().get(WorkerNpc.Role.VERA),g.reception(),"Vera reception");
        checkRoute(h,g.reception(),g.inspection(),"Vera inspection");
        checkRoute(h,g.inspection(),g.homes().get(WorkerNpc.Role.VERA),"Vera return");
        checkRoute(h,g.inspection(),g.food().south(),"Vera lunch route");
        checkRoute(h,g.food().south(),g.inspection(),"Vera lunch return");
        checkRoute(h,g.dispatch(),g.food().south(),"Ada lunch route");
        h.assertTrue(AgricultureService.civicPresent(level)&&visited.contains(AgricultureService.CIVIC_APPROACH),"Public surface garden and walking access");
        checkRoute(h,g.assistant(),AgricultureService.CIVIC_APPROACH,"Ada garden route");
        checkRoute(h,g.market(),AgricultureService.CIVIC_APPROACH,"Ada carries purchased nutrient from Nela");
        checkRoute(h,AgricultureService.CIVIC_APPROACH,g.food().south(),"Ada delivers vegetables");
        for(int i=0;i<MilitechSecurity.CORE_POSTS;i++){var post=MilitechSecurity.POSTS.get(i);var end=MilitechSecurity.ENDS.get(i);h.assertTrue(DistrictFactions.publicSpace(Vec3.atCenterOf(post))&&DistrictFactions.publicSpace(Vec3.atCenterOf(end)),"Militech patrol in public space");checkRoute(h,post,end,"Militech patrol");checkRoute(h,end,post,"Militech return");}
        checkRoute(h,g.market(),g.food().south(),"Rook food supply route");
        checkRoute(h,g.food().south(),g.market(),"Rook returns to merchant");
        checkRoute(h,g.food().south(),g.dispatch(),"Ada lunch return");
        checkRoute(h,g.homes().get(WorkerNpc.Role.ADA),g.assistant(),"Ada workshop");
        checkRoute(h,g.assistant(),g.dispatch(),"Ada dispatch");
        checkRoute(h,g.dispatch(),g.homes().get(WorkerNpc.Role.ADA),"Ada return");
        LogUtils.getLogger().info("CV_MAP native segmented routes 24/24");
        // Native Minecraft structures, exported from the actual placed world, not reconstructed NBT guesses.
        try{
            var output=Path.of(System.getProperty("cyberspace.map.export"));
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
        verifyNativeBinding(h);
        verifyFullAlphaBinding(h);
        physicalDay(h,g,phase);
    }

    /** Run the real binding routine against the authored map, then restore the geometry fixture. */
    private static void verifyNativeBinding(GameTestHelper h){
        var level=h.getLevel();
        var source=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(48,65,96)).withPermission(4).withSuppressedOutput();
        var ledger=new WorkshopLedger();
        var markers=new java.util.ArrayList<DistrictMap.Marker>(DistrictMap.markers());
        markers.addAll(SewerZone.markers());markers.addAll(AgricultureService.machineMarkers());
        var before=new java.util.LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        for(var marker:markers)before.put(marker.pos(),level.getBlockState(marker.pos()));
        var ladder=new BlockPos(90,61,121);var ladderState=level.getBlockState(ladder);
        var display=AgricultureService.FILTER.above();var displayState=level.getBlockState(display);
        try{
            level.setBlockAndUpdate(ladder,Blocks.AIR.defaultBlockState());
            h.assertTrue(DistrictMap.bind(source,ledger)==0&&!ledger.mapBound()&&WorkerCycle.inhabitants(level,ledger).isEmpty()
                &&before.entrySet().stream().allMatch(e->level.getBlockState(e.getKey()).equals(e.getValue())),"Broken U01 ladder rejected before changing blocks");
            level.setBlockAndUpdate(ladder,ladderState);
            level.setBlockAndUpdate(display,Blocks.AIR.defaultBlockState());
            h.assertTrue(DistrictMap.bind(source,ledger)==0&&!ledger.mapBound()
                &&level.getEntitiesOfClass(WorkerNpc.class,WorkerCycle.DISTRICT_AREA).isEmpty(),"Incomplete U02 cannot create partial district");
            level.setBlockAndUpdate(display,displayState);
            h.assertTrue(DistrictMap.bind(source,ledger)==1&&ledger.mapBound()&&ledger.sewerEnabled()&&ledger.bioFood()&&ledger.agriculture.enabled(),"Actual map binding enables complete service infrastructure");
            var workers=WorkerCycle.inhabitants(level,ledger);
            h.assertTrue(workers.size()==9&&WorkerCycle.unique(workers).size()==9
                &&markers.stream().allMatch(m->level.getBlockState(m.pos()).is(m.replacement())),"Binding creates exactly nine canonical workers and converts all markers");
            h.assertTrue(DistrictMap.bind(source,ledger)==0&&WorkerCycle.inhabitants(level,ledger).size()==9,"Repeated binding cannot duplicate inhabitants");
            var expansion=HousingService.unit(9);
            var barrel=(net.minecraft.world.level.block.entity.BarrelBlockEntity)level.getBlockEntity(expansion.storage());
            try{
                barrel.setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE));
                h.assertTrue(HousingExpansion.bind(source,ledger)==0&&!ledger.housingExpansion(),"Existing private contents block expansion assignment");
            }finally{barrel.clearContent();barrel.setChanged();}
            h.assertTrue(HousingExpansion.bind(source,ledger)==1&&ledger.housingExpansion()
                &&HousingExpansion.bind(source,ledger)==0,"Housing expansion binds exactly once");
            var checks=AlphaReadiness.inspect(level,ledger,false);
            h.assertTrue(checks.size()==11&&checks.stream().filter(AlphaReadiness.Check::ready).count()==8
                &&checks.stream().filter(c->!c.ready()).map(AlphaReadiness.Check::module).collect(java.util.stream.Collectors.toSet())
                    .equals(java.util.Set.of("Inventario","Organizaciones","S03/Q03")),"Readiness distinguishes installed infrastructure from unactivated modules");
            ledger.enableInventory();
            h.assertTrue(AlphaReadiness.inspect(level,ledger,false).stream().filter(AlphaReadiness.Check::ready).count()==9,"Inventory activation changes only its own readiness gate");


            LogUtils.getLogger().info("ND_NATIVE_BIND_PASS workers=9 markers={}",markers.size());
            LogUtils.getLogger().info("CV_GT_PASS district_native_binding");
        }finally{
            level.getEntitiesOfClass(WorkerNpc.class,WorkerCycle.DISTRICT_AREA).forEach(WorkerNpc::discard);
            before.forEach(level::setBlockAndUpdate);
            level.setBlockAndUpdate(ladder,ladderState);
        }
    }

    /** Full alpha on the same authored geometry; detached state avoids contaminating endurance tests. */
    /** Detached copies of the real opening ledger; no test mutation of the live map. */
    private static void verifyWelcomeVariants(GameTestHelper h,net.minecraft.nbt.CompoundTag source,java.util.UUID player,java.util.UUID other){
        var reg=h.getLevel().registryAccess();var inv=new net.minecraft.world.SimpleContainer(9);
        var l=WorkshopLedger.load(source.copy(),reg);
        var lot=java.util.UUID.randomUUID();
        h.assertTrue(l.reserveDelivery(lot,player,1)&&l.cancelDeliveryReservation(lot,player)
            &&l.welcome.stage(player)==WelcomeContract.Stage.ACTIVE,"Cancelled transport cannot credit welcome");
        l.publishCleanup(CleanupJob.Kind.MARKET,0);
        h.assertTrue(l.acceptCleanup(CleanupJob.Kind.MARKET,player)==WorkshopLedger.CleanupResult.OK
            &&l.collectWaste(CleanupJob.Kind.MARKET,player,inv,9)==WorkshopLedger.CleanupResult.OK
            &&l.settleCleanup(CleanupJob.Kind.MARKET,player,true)==WorkshopLedger.CleanupResult.OK
            &&l.welcome.stage(player)==WelcomeContract.Stage.ACTIVE,"Partially paid cancellation cannot credit welcome");
        h.assertTrue(l.acceptCleanup(CleanupJob.Kind.MARKET,player)==WorkshopLedger.CleanupResult.OK,"Remaining actual cleanup");
        while(l.cleanup(CleanupJob.Kind.MARKET).remaining()>0)
            h.assertTrue(l.collectWaste(CleanupJob.Kind.MARKET,player,inv,9)==WorkshopLedger.CleanupResult.OK,"Recover remaining waste");
        h.assertTrue(l.settleCleanup(CleanupJob.Kind.MARKET,player,false)==WorkshopLedger.CleanupResult.OK
            &&l.welcome.stage(player)==WelcomeContract.Stage.READY&&l.welcome.practiced(player,WelcomeContract.Path.RECOVERY),"Recovery path");
        h.assertTrue(l.claimWelcome(player,inv,9)&&l.welcome.variety(player)==1,"Recovery earns the same backpack");
        var technical=WorkshopLedger.load(source.copy(),reg);
        h.assertTrue(technical.acceptMechanic(player,1)==WorkshopLedger.MechanicResult.OK
            &&technical.completeMechanic(technical.mechanicJob().id(),player)==WorkshopLedger.MechanicResult.OK
            &&technical.welcome.practiced(player,WelcomeContract.Path.TECHNICAL)&&technical.welcome.stage(player)==WelcomeContract.Stage.READY,"Technical path");
        var foodTag=source.copy();foodTag.putInt("Rations",16);
        var food=WorkshopLedger.load(foodTag,reg);
        h.assertTrue(food.acceptKitchen(player,2)==WorkshopLedger.KitchenResult.OK
            &&food.completeKitchen(food.kitchenJob().id(),player)==WorkshopLedger.KitchenResult.OK
            &&food.welcome.practiced(player,WelcomeContract.Path.FOOD)&&food.welcome.stage(player)==WelcomeContract.Stage.READY,"Food path");
        var earlier=WorkshopLedger.load(source.copy(),reg);
        h.assertTrue(earlier.acceptMechanic(other,1)==WorkshopLedger.MechanicResult.OK
            &&earlier.completeMechanic(earlier.mechanicJob().id(),other)==WorkshopLedger.MechanicResult.OK
            &&earlier.welcome.stage(other)==WelcomeContract.Stage.NEW&&earlier.acceptWelcome(other)
            &&earlier.welcome.stage(other)==WelcomeContract.Stage.ACTIVE,"Earlier and foreign work cannot be retroactively claimed");
        h.assertTrue(earlier.welcome.stage(player)==WelcomeContract.Stage.ACTIVE,"Independent commission progress");
        h.assertTrue(technical.claimWelcome(player,new net.minecraft.world.SimpleContainer(9),9),"Technical reward");
        technical.publishCleanup(CleanupJob.Kind.MARKET,0);
        h.assertTrue(technical.acceptCleanup(CleanupJob.Kind.MARKET,player)==WorkshopLedger.CleanupResult.OK,"Optional second career");
        var secondBag=new net.minecraft.world.SimpleContainer(9);
        while(technical.cleanup(CleanupJob.Kind.MARKET).remaining()>0)
            h.assertTrue(technical.collectWaste(CleanupJob.Kind.MARKET,player,secondBag,9)==WorkshopLedger.CleanupResult.OK,"Second career real work");
        h.assertTrue(technical.settleCleanup(CleanupJob.Kind.MARKET,player,false)==WorkshopLedger.CleanupResult.OK
            &&technical.welcome.variety(player)==2&&technical.welcome.stage(player)==WelcomeContract.Stage.CLAIMED
            &&!technical.claimWelcome(player,secondBag,9),"Breadth is optional and no additional reward is minted");
        h.assertTrue(technical.chooseCareerFocus(player,WorkshopLedger.Profession.RIPPERDOC)&&!technical.chooseCareerFocus(other,WorkshopLedger.Profession.COOK)
            &&CareerFocus.rows(technical,player).stream().anyMatch(r->r.id().equals("focus_RIPPERDOC")&&!r.enabled()),"Voluntary focus only for introduced owner");
        var focused=WorkshopLedger.load(technical.save(new net.minecraft.nbt.CompoundTag(),reg),reg);
        h.assertTrue(focused.welcome.focus(player)==WorkshopLedger.Profession.RIPPERDOC&&focused.welcome.focus(other)==null
            &&CareerFocus.practice(focused,player,new net.minecraft.world.SimpleContainer(9),9,WorkshopLedger.Profession.RIPPERDOC).target().equals(DistrictMap.CLINIC_OPERATOR)
            &&!focused.chooseCareerFocus(player,null)&&!focused.chooseCareerFocus(player,WorkshopLedger.Profession.COOK)&&focused.welcome.focus(player)==WorkshopLedger.Profession.RIPPERDOC,"Specialization persists and cannot be changed");
        focused.awardProfession(player,WorkshopLedger.Profession.COOK,100);focused.awardProfession(player,WorkshopLedger.Profession.RECOVERY,100);focused.awardProfession(player,WorkshopLedger.Profession.RIPPERDOC,100);
        h.assertTrue(focused.profession(player,WorkshopLedger.Profession.COOK).xp()==0&&focused.profession(player,WorkshopLedger.Profession.RECOVERY).xp()==0&&focused.profession(player,WorkshopLedger.Profession.RIPPERDOC).xp()==100&&focused.mechanicOffer(player)==0&&focused.kitchenOffer(player)==0,"Only selected profession earns XP and specialist jobs");
        var favor=WorkshopLedger.load(source.copy(),reg);var contributionBag=new net.minecraft.world.SimpleContainer(4);
        contributionBag.setItem(0,new net.minecraft.world.item.ItemStack(WorkshopContent.SCRAP.get(),2));
        h.assertTrue(favor.welcomeContributionCheck(player,contributionBag,4)==WorkshopLedger.Trade.NO_STOCK
            &&!favor.deliverWelcomeContribution(player,contributionBag,4),"Bought stock is not an original recovery favor");
        contributionBag.setItem(1,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),2,ResourceQuality.STANDARD,1));
        contributionBag.setItem(2,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),1,ResourceQuality.PREMIUM,3));
        int market=favor.merchantScrap(),cash=favor.merchantBudget(),credits=favor.credits(player),ordinary=favor.daily(player).ordinary();
        h.assertTrue(FixerDesk.resolve(FixerDesk.rows(favor,player,false,true,contributionBag,4),"welcome_salvage","welcome:salvage")!=null
            &&favor.deliverWelcomeContribution(player,contributionBag,4)&&!favor.deliverWelcomeContribution(player,contributionBag,4)
            &&favor.welcome.stage(player)==WelcomeContract.Stage.READY&&favor.daily(player).ordinary()==ordinary+1
            &&favor.merchantScrap()==market+2&&favor.merchantBudget()==cash&&favor.credits(player)==credits
            &&contributionBag.getItem(0).getCount()==2&&contributionBag.getItem(1).isEmpty()&&ResourceQuality.tier(contributionBag.getItem(2))==3,"One-time recovery contribution moves only eligible materials, no extra currency");
        // Simulate more newcomers than the housing capacity, without granting accounts in the live map.
        var newcomers=WorkshopLedger.load(source.copy(),reg);
        int materials=newcomers.merchantScrap(),cashBefore=newcomers.merchantBudget(),workshop=newcomers.budget();
        var beneficiaries=new java.util.ArrayList<java.util.UUID>();
        for(int i=0;i<40;i++){
            var resident=java.util.UUID.randomUUID();beneficiaries.add(resident);var reward=new net.minecraft.world.SimpleContainer(1);
            h.assertTrue(newcomers.alphaArrival(resident)&&newcomers.acceptWelcome(resident)
                &&newcomers.welcome.complete(resident,WelcomeContract.Path.LOGISTICS)
                &&newcomers.claimWelcome(resident,reward,1)&&!newcomers.claimWelcome(resident,reward,1),"Every independent newcomer receives exactly one bag");
        }
        h.assertTrue(newcomers.merchantScrap()==materials&&newcomers.merchantBudget()==cashBefore&&newcomers.budget()==workshop,"Introductory bags do not exhaust the shared economy");
        var reloadedNewcomers=WorkshopLedger.load(newcomers.save(new net.minecraft.nbt.CompoundTag(),reg),reg);
        for(var resident:beneficiaries)h.assertTrue(reloadedNewcomers.welcome.stage(resident)==WelcomeContract.Stage.CLAIMED&&!reloadedNewcomers.claimWelcome(resident,new net.minecraft.world.SimpleContainer(1),1),"Every prior claim survives a restart without restock");
        verifyDistrictStory(h,source,player,other);
        verifyUrbanEvents(h,source,player,other);
        LogUtils.getLogger().info("CV_GT_PASS district_welcome_campaign");
    }
    private static void verifyUrbanEvents(GameTestHelper h,net.minecraft.nbt.CompoundTag source,java.util.UUID player,java.util.UUID other){
        var reg=h.getLevel().registryAccess();
        var morning=source.copy();morning.putLong("ActiveTicks",6000);var l=WorkshopLedger.load(morning,reg);l.enableUrban();
        var water=UrbanEvents.Kind.WATER;var inv=new net.minecraft.world.SimpleContainer(9);
        inv.setItem(0,new net.minecraft.world.item.ItemStack(WorkshopContent.FILTERED_WATER.get(),2));
        int cash=l.foodBudget(),stock=l.agriculture.drinkingStock(),balance=l.credits(player),quota=l.daily(player).ordinary();
        h.assertTrue(l.urbanEvents.offer(l,water)!=null&&LinkPublicDirectory.resolve(l,water.id())!=null,"Morning water offer and trackable destination");
        var notice=UrbanEvents.notices(l).stream().filter(n->n.channel()==LinkInboxData.Channel.URBAN_WATER).findFirst().orElseThrow();
        var inbox=new LinkInboxData();h.assertTrue(inbox.observe(player,notice)&&!inbox.observe(player,notice)&&inbox.observe(other,notice),"Public alert once per account and day");
        h.assertTrue(l.completeUrbanEvent(player,inv,9,water)&&inv.getItem(0).isEmpty()&&l.foodBudget()==cash-water.pay&&l.agriculture.drinkingStock()==stock+2&&l.credits(player)==balance+water.pay&&l.daily(player).ordinary()==quota+1,"Water shift conserves goods, money and ordinary quota");
        var restored=WorkshopLedger.load(l.save(new net.minecraft.nbt.CompoundTag(),reg),reg);
        inv.setItem(0,new net.minecraft.world.item.ItemStack(WorkshopContent.FILTERED_WATER.get(),2));
        h.assertTrue(restored.urbanEnabled()&&restored.urbanEvents.offer(restored,water)==null&&!restored.completeUrbanEvent(other,inv,9,water)&&inv.getItem(0).getCount()==2,"Shared settlement persists; other account cannot repeat");
        var shortage=source.copy();shortage.putLong("ActiveTicks",11000);var ag=shortage.getCompound("Agriculture");ag.putInt("DrinkingStock",2);shortage.put("Agriculture",ag);
        var emergency=WorkshopLedger.load(shortage,reg);emergency.enableUrban();
        h.assertTrue(!water.regular(11000)&&emergency.urbanEvents.offer(emergency,water)!=null&&emergency.urbanEvents.offer(emergency,water).emergency(),"Actual shortage triggers outside regular hours");
        h.assertTrue(UrbanEvents.Kind.INDUSTRY.regular(12000)&&!UrbanEvents.Kind.INDUSTRY.regular(17000)&&UrbanEvents.Kind.FOOD.regular(18000)&&!UrbanEvents.Kind.FOOD.regular(23000),"Exact active-time windows");
        var invalid=new net.minecraft.world.SimpleContainer(9);invalid.setItem(0,new net.minecraft.world.item.ItemStack(WorkshopContent.SCRAP.get(),2));invalid.setItem(1,new net.minecraft.world.item.ItemStack(WorkshopContent.ELECTRONICS.get()));
        h.assertTrue(UrbanEvents.inputs(invalid,9,UrbanEvents.Kind.INDUSTRY)==null&&invalid.getItem(0).getCount()==2,"Unverified origin cannot settle industrial delivery");
        h.assertTrue(WorkshopLedger.urbanProfessionalXp(WorkshopLedger.Profession.LOGISTICS,4)==20&&WorkshopLedger.urbanProfessionalXp(WorkshopLedger.Profession.MECHANIC,100)==120,"Bounded occupational learning adjustment");
        h.assertTrue(UrbanDistrict.horizontal(-64,0)&&!UrbanDistrict.horizontal(192,0)&&!UrbanDistrict.horizontal(0,224)&&UrbanDistrict.nearestGate(new net.minecraft.world.phys.Vec3(193,65,144)).equals(UrbanDistrict.GATES.get(2)),"Urban district boundary and eastern checkpoint");
        LogUtils.getLogger().info("CV_GT_PASS district_urban_events");
    }
    /** Synthetic accounts exist only inside this copied GameTest ledger, not in the opening world. */
    private static void storyResident(GameTestHelper h,WorkshopLedger l,java.util.UUID id,WorkshopLedger.Profession skill){
        if(!l.welcomeEnabled(id))h.assertTrue(l.alphaArrival(id),"Independent fixture arrival");
        if(l.welcome.stage(id)==WelcomeContract.Stage.NEW)h.assertTrue(l.acceptWelcome(id),"Introductory fixture");
        h.assertTrue(l.welcome.complete(id,WelcomeContract.Path.LOGISTICS)
            &&l.claimWelcome(id,new net.minecraft.world.SimpleContainer(9),9)
            &&l.chooseCareerFocus(id,skill),"Fixture resident has exactly one profession");
    }
    private static void verifyDistrictStory(GameTestHelper h,net.minecraft.nbt.CompoundTag source,java.util.UUID player,java.util.UUID other){
        var reg=h.getLevel().registryAccess();var fixture=source.copy();fixture.putInt("MerchantScrap",6);
        var l=WorkshopLedger.load(fixture,reg);
        var mechanic=java.util.UUID.randomUUID();var sameTrade=java.util.UUID.randomUUID();
        storyResident(h,l,player,WorkshopLedger.Profession.TRADER);
        storyResident(h,l,other,WorkshopLedger.Profession.LOGISTICS);
        storyResident(h,l,mechanic,WorkshopLedger.Profession.MECHANIC);
        storyResident(h,l,sameTrade,WorkshopLedger.Profession.TRADER);
        var inv=new net.minecraft.world.SimpleContainer(9);var s=l.story;
        h.assertTrue(!s.frontierOpen()&&!s.advance(l,player,DistrictStory.Action.CIVIC)
            &&!s.contribute(l,player,DistrictStory.Work.TRADE),"Later phases cannot precede shared evidence");
        // Explicit fixture merit, no actual player accounts or free production rewards.
        for(int i=0;i<12;i++)l.recordMaraJob(player);
        var merit=l.save(new net.minecraft.nbt.CompoundTag(),reg);merit.getCompound("CharacterXP").putInt(player.toString(),DistrictBalance.threshold(15));
        l=WorkshopLedger.load(merit,reg);s=l.story;
        h.assertTrue(!DangerZones.entryAllowed(l,player,DangerZones.Zone.YARD),"Personal merit cannot bypass world lock");
        var quote=DistrictStory.rows(l,player,WorkerNpc.Role.NELA).stream().filter(r->r.id().equals("story_market")).findFirst().orElseThrow();
        h.assertTrue(FixerDesk.resolve(LocalServiceRows.rows(l,player,WorkerNpc.Role.NELA,inv,9,true,false),quote.id(),quote.key())!=null
            &&s.advance(l,player,DistrictStory.Action.MARKET)&&!s.advance(l,player,DistrictStory.Action.WORKSHOP)
            &&!s.advance(l,sameTrade,DistrictStory.Action.WORKSHOP)&&!s.inspectFilter(l,player)
            &&s.evidenceCount()==1,"One account and one profession can register only one report");
        h.assertTrue(DistrictStory.notice(l,player).key().equals(DistrictStory.notice(l,other).key())
            &&DistrictStory.objective(l,player,inv,9)==null&&DistrictStory.objective(l,other,inv,9).target().equals(WorkerCycle.Layout.district().mechanic()),"Shared phase, individual contribution guidance");
        l=WorkshopLedger.load(l.save(new net.minecraft.nbt.CompoundTag(),reg),reg);s=l.story;
        h.assertTrue(s.evidenceCount()==1&&s.advance(l,other,DistrictStory.Action.WORKSHOP)&&s.stage()==DistrictStory.Stage.SURVEY
            &&s.inspectFilter(l,mechanic)&&s.stage()==DistrictStory.Stage.NETWORK&&!s.inspectFilter(l,mechanic),"Asynchronous evidence survives restart");
        verifyMarketProcurement(h,l.save(new net.minecraft.nbt.CompoundTag(),reg),player,other);
        l.awardProfession(player,WorkshopLedger.Profession.TRADER,100);
        h.assertTrue(s.workCount()==0,"Generic XP does not advance world history");
        inv.setItem(0,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),1,ResourceQuality.STANDARD,1));
        h.assertTrue(l.trade(player,inv,9,WorkshopContent.SCRAP.get(),false,1)==WorkshopLedger.Trade.SOLD&&s.workCount()==1,"Actual material sale");
        inv.setItem(0,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),1,ResourceQuality.STANDARD,1));
        h.assertTrue(l.trade(sameTrade,inv,9,WorkshopContent.SCRAP.get(),false,1)==WorkshopLedger.Trade.SOLD&&s.workCount()==1,"A second account of same profession cannot advance the milestone");
        var cancelled=java.util.UUID.randomUUID();
        h.assertTrue(l.reserveDelivery(cancelled,other,1)&&l.cancelDeliveryReservation(cancelled,other)&&s.workCount()==1,"Cancelled transport is not a service");
        var lot=java.util.UUID.randomUUID();
        h.assertTrue(l.reserveDelivery(lot,other,1)&&l.pickUpDelivery(lot,other,"merchant")&&l.completeDelivery(lot,other,"workshop")&&s.workCount()==2,"Real transport");
        h.assertTrue(l.acceptMechanic(mechanic,1)==WorkshopLedger.MechanicResult.OK
            &&l.completeMechanic(l.mechanicJob().id(),mechanic)==WorkshopLedger.MechanicResult.OK
            &&s.stage()==DistrictStory.Stage.RELAY&&s.workCount()==3,"Real production unlocks cooperative project");
        int water=l.agriculture.filterCharges(),cash=l.credits(player),budget=l.budget(),market=l.merchantScrap();
        inv.setItem(0,new net.minecraft.world.item.ItemStack(WorkshopContent.SCRAP.get(),2));
        inv.setItem(1,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),1,ResourceQuality.STANDARD,1));
        h.assertTrue(!s.advance(l,player,DistrictStory.Action.DEPOSIT,inv,9),"Retail cannot satisfy relay origin");
        inv.setItem(0,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),2,ResourceQuality.STANDARD,1));
        h.assertTrue(s.advance(l,player,DistrictStory.Action.DEPOSIT,inv,9)&&inv.getItem(0).isEmpty()&&inv.getItem(1).isEmpty()
            &&!s.advance(l,player,DistrictStory.Action.PICKUP)&&!s.advance(l,sameTrade,DistrictStory.Action.PICKUP)
            &&s.advance(l,other,DistrictStory.Action.PICKUP)&&!s.advance(l,mechanic,DistrictStory.Action.DELIVER)
            &&!s.inspectFilter(l,mechanic),"Real escrow; two distinct occupations and owner-only custody");
        var custody=l.save(new net.minecraft.nbt.CompoundTag(),reg);
        var expired=custody.copy();expired.putLong("ActiveTicks",custody.getCompound("DistrictStory").getLong("Deadline"));
        var returned=WorkshopLedger.load(expired,reg);returned.story.expire(returned);
        h.assertTrue(!returned.story.advance(returned,other,DistrictStory.Action.DELIVER)
            &&returned.story.advance(returned,mechanic,DistrictStory.Action.PICKUP)
            &&returned.story.advance(returned,mechanic,DistrictStory.Action.DELIVER)
            &&returned.story.inspectFilter(returned,other),"Expired custody can be reassigned, no new material payment");
        l=WorkshopLedger.load(custody,reg);s=l.story;
        h.assertTrue(s.advance(l,other,DistrictStory.Action.DELIVER)&&!s.inspectFilter(l,other)&&!s.inspectFilter(l,player)
            &&s.inspectFilter(l,mechanic)&&!s.inspectFilter(l,mechanic)&&s.stage()==DistrictStory.Stage.PACT
            &&water==0&&l.agriculture.filterCharges()==4&&l.credits(player)==cash&&l.budget()==budget&&l.merchantScrap()==market,"Third specialist installs finite shared calibration without minting cash");
        var snapshot=DistrictInboxService.phoneView(l,new LinkPersonalData(),new LinkInboxData(),new LinkReplies(),player,48,96,DistrictStory.OBJECTIVE,inv,9).withDirectory(java.util.List.of(DistrictStory.publicRow(l)));
        var decoded=LinkPhoneView.decode(snapshot.encode());
        h.assertTrue(decoded.jobs().stream().anyMatch(r->r.id().equals(DistrictStory.OBJECTIVE)&&r.choice().equals("TRACKED"))
            &&decoded.district().stream().anyMatch(r->r.id().equals("world_story")),"Public milestone and trackable contribution survive wire");
        var pact=l.save(new net.minecraft.nbt.CompoundTag(),reg);
        for(var route:new DistrictStory.Route[]{DistrictStory.Route.CIVIC,DistrictStory.Route.COMMERCIAL}){
            var branch=WorkshopLedger.load(pact.copy(),reg);var story=branch.story;
            var vote=route==DistrictStory.Route.CIVIC?DistrictStory.Action.CIVIC:DistrictStory.Action.COMMERCIAL;
            var dissent=route==DistrictStory.Route.CIVIC?DistrictStory.Action.COMMERCIAL:DistrictStory.Action.CIVIC;
            h.assertTrue(story.advance(branch,player,vote)&&!story.advance(branch,player,dissent)&&!story.advance(branch,sameTrade,vote)
                &&story.advance(branch,other,dissent)&&!story.frontierOpen()&&story.voteCount()==2,"One voice per profession and no single or two-person verdict");
            branch=WorkshopLedger.load(branch.save(new net.minecraft.nbt.CompoundTag(),reg),reg);story=branch.story;
            h.assertTrue(story.advance(branch,mechanic,vote)&&story.frontierOpen()&&story.route()==route
                &&!story.advance(branch,mechanic,dissent)&&DangerZones.entryAllowed(branch,player,DangerZones.Zone.YARD)
                &&!DangerZones.entryAllowed(branch,other,DangerZones.Zone.YARD),"Collective majority unlocks territory, not personal permits");
            branch=WorkshopLedger.load(branch.save(new net.minecraft.nbt.CompoundTag(),reg),reg);
            var late=java.util.UUID.randomUUID();h.assertTrue(branch.alphaArrival(late)&&branch.story.frontierOpen()
                &&branch.story.route()==route&&branch.story.voteCount()==3&&DistrictStory.notice(branch,late).key().equals(DistrictStory.notice(branch,player).key())
                &&!branch.story.advance(branch,late,DistrictStory.Action.MARKET)&&branch.credits(late)==0,"Late arrival inherits world history but not personal rewards");
            // Isolated post-pact project fixture. Funding and professions are explicit.
            var metroTag=branch.save(new net.minecraft.nbt.CompoundTag(),reg);metroTag.putBoolean("UrbanEnabled",true);metroTag.putBoolean("MetroEnabled",true);
            metroTag.putInt("Budget",600);var capitalTag=new net.minecraft.nbt.CompoundTag();capitalTag.putInt("Schema",3);capitalTag.putInt("Capital",MetroCollective.CAPITAL_CAP);capitalTag.putInt("Grants",MetroCollective.CAPITAL_CAP);metroTag.put("MetroCollective",capitalTag);
            var city=WorkshopLedger.load(metroTag,reg);storyResident(h,city,late,WorkshopLedger.Profession.RECOVERY);
            var ranks=city.save(new net.minecraft.nbt.CompoundTag(),reg);
            for(var skill:new String[]{"Recovery","Mechanic"}){
                var row=new net.minecraft.nbt.CompoundTag();row.putInt("XP",DistrictBalance.professionThreshold(2));row.putLong("Day",DistrictBalance.day());
                ranks.getCompound(skill+"Progress").put((skill.equals("Recovery")?late:mechanic).toString(),row);
            }
            // Clear ordinary test quotas inherited from unrelated earlier fixture jobs.
            ranks.put("DailyBalance",new net.minecraft.nbt.CompoundTag());city=WorkshopLedger.load(ranks,reg);
            var materials=new net.minecraft.world.SimpleContainer(9);
            materials.setItem(0,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),10,ResourceQuality.STANDARD,1));
            materials.setItem(1,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),2,ResourceQuality.STANDARD,2));
            materials.setItem(2,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),2,ResourceQuality.STANDARD,1));
            materials.setItem(3,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),2,ResourceQuality.STANDARD,2));
            int projectOperating=city.budget(),oldPay=city.credits(late),courierPay=city.credits(other),mechanicPay=city.credits(mechanic);
            var wrong=materials.getItem(1).copy();materials.setItem(1,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),2,ResourceQuality.PREMIUM,2));
            h.assertTrue(!city.metroCollective.deposit(city,late,materials,9,0)&&materials.getItem(0).getCount()==10&&city.budget()==projectOperating,"Premium stock not accidentally charged at standard rate");materials.setItem(1,wrong);
            h.assertTrue(!city.metroCollective.deposit(city,mechanic,materials,9,0)&&city.metroCollective.deposit(city,late,materials,9,0)&&materials.isEmpty(),"Original mixed-tier package consumed");
            h.assertTrue(city.budget()==projectOperating&&city.metroCollective.capital()==MetroCollective.PACKAGE_COST&&city.credits(late)==oldPay+MetroCollective.RECOVERY_PAY&&city.metroCollective.escrow()==MetroCollective.COURIER_PAY+MetroCollective.INSTALL_PAY&&city.metroCollective.frameUsed(0),"Entire package funded once");
            h.assertTrue(!city.metroCollective.pickup(city,other,1)&&city.metroCollective.pickup(city,other,0)&&!city.canAcceptJob(other,false)&&!city.metroCollective.deliver(city,other)&&!city.metroCollective.inspect(city,late),"Custody blocks other jobs and requires inspection");
            city=WorkshopLedger.load(city.save(new net.minecraft.nbt.CompoundTag(),reg),reg);
            h.assertTrue(city.metroCollective.carrying(other)&&city.metroCollective.inspect(city,other)&&city.metroCollective.deliver(city,other)&&!city.metroCollective.deliver(city,other)&&city.credits(other)==courierPay+MetroCollective.COURIER_PAY&&city.metroCollective.escrow()==MetroCollective.INSTALL_PAY,"Persisted real project cargo pays once");
            materials.setItem(0,new net.minecraft.world.item.ItemStack(WorkshopContent.REPAIR_KIT.get(),MetroCollective.KITS));
            h.assertTrue(city.metroCollective.installable(city,mechanic,materials,9)&&!city.metroCollective.installable(city,other,materials,9),"Only correct specialist can start physical installation");
            // Ledger settlement is invoked by the live timed service only after the work session.
            h.assertTrue(city.metroCollective.install(city,mechanic,materials,9)&&materials.isEmpty()&&!city.metroCollective.open()&&city.metroCollective.installed()==1&&city.credits(mechanic)==mechanicPay+MetroCollective.INSTALL_PAY&&city.metroCollective.escrow()==0,"One module cannot open public infrastructure");
            city=WorkshopLedger.load(city.save(new net.minecraft.nbt.CompoundTag(),reg),reg);
            h.assertTrue(city.metroCollective.installed()==1&&!city.metroCollective.open()&&!city.metroCollective.install(city,mechanic,materials,9)&&city.metroCollective.frameUsed(0),"Partial progress and irreversible structure serial persist without replay");
        }
        LogUtils.getLogger().info("CV_GT_PASS district_story_cases");
    }
    private static void verifyMarketProcurement(GameTestHelper h,net.minecraft.nbt.CompoundTag source,java.util.UUID player,java.util.UUID other){
        var reg=h.getLevel().registryAccess();var l=WorkshopLedger.load(source.copy(),reg);
        var kind=MarketProcurement.Kind.SCRAP;var offer=l.procurement.offer(l,player,kind);
        h.assertTrue(offer!=null&&offer.quantity()>0&&l.procurement.offer(l,other,kind)==null,"Actual shortage and exclusive merchant permit");
        var inv=new net.minecraft.world.SimpleContainer(5);
        inv.setItem(0,new net.minecraft.world.item.ItemStack(WorkshopContent.SCRAP.get(),offer.quantity()));
        h.assertTrue(!l.completeProcurement(player,inv,5,kind),"Retail stock cannot fulfill special demand");
        inv.setItem(1,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),offer.quantity(),ResourceQuality.STANDARD,1));
        inv.setItem(2,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),1,ResourceQuality.PREMIUM,3));
        var row=MarketProcurement.rows(l,player,inv,5).stream().filter(r->r.id().equals("procure_scrap")).findFirst().orElseThrow();
        h.assertTrue(row.enabled()&&row.detail().contains(offer.pay()+" cr")&&FixerDesk.resolve(LocalServiceRows.rows(l,player,WorkerNpc.Role.NELA,inv,5,true,false),row.id(),row.key())!=null,"Exact actionable market quote");
        int funds=l.merchantBudget(),credits=l.credits(player),stock=l.merchantScrap(),quota=l.daily(player).ordinary();
        h.assertTrue(l.completeProcurement(player,inv,5,kind)&&!l.completeProcurement(player,inv,5,kind)
            &&l.merchantBudget()==funds-offer.pay()&&l.credits(player)==credits+offer.pay()&&l.merchantScrap()==stock+offer.quantity()
            &&inv.getItem(0).getCount()==offer.quantity()&&inv.getItem(1).isEmpty()&&ResourceQuality.tier(inv.getItem(2))==3
            &&l.daily(player).ordinary()==quota+1&&l.story.stage()==DistrictStory.Stage.NETWORK&&l.story.workCount()==1,"One exact professional settlement, preservation of other grades and world contribution");
        l=WorkshopLedger.load(l.save(new net.minecraft.nbt.CompoundTag(),reg),reg);
        h.assertTrue(l.procurement.offer(l,player,kind)==null&&l.linkReceipts(player).stream().anyMatch(r->r.kind()==LinkReceipts.Kind.MARKET_PROCUREMENT&&r.credits()==offer.pay()),"Same-day offer cannot replay after reload");
        LogUtils.getLogger().info("CV_GT_PASS district_merchant_procurement");
    }
    private static void verifyFullAlphaBinding(GameTestHelper h){
        var level=h.getLevel();
        var source=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(48,65,96)).withPermission(4).withSuppressedOutput();
        var ledger=new WorkshopLedger();var factions=new DistrictFactions.State();
        h.assertTrue(AlphaInstall.bind(source,ledger,factions)==0&&!ledger.mapBound()&&!factions.enabled&&!ledger.alphaProvisioning(),"Incomplete frontier cannot partially activate alpha");
        var interrupted=new WorkshopLedger();interrupted.beginAlphaProvisioning();interrupted.bindMap();
        interrupted.advance(true,false);
        interrupted=WorkshopLedger.load(interrupted.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess()),level.registryAccess());
        h.assertTrue(interrupted.alphaProvisioning()&&!interrupted.alphaInstalled()&&!interrupted.alphaArrival(java.util.UUID.randomUUID())
            &&interrupted.activeTicks()==0,"Interrupted installation persists without opening the economy");
        h.assertTrue(!AlphaAdmission.allowed(interrupted,false,false,false)&&!AlphaAdmission.allowed(interrupted,true,false,false)
            &&!AlphaAdmission.allowed(interrupted,false,true,false)&&!AlphaAdmission.allowed(interrupted,false,false,true)
            &&AlphaAdmission.allowed(interrupted,true,false,true)&&AlphaAdmission.allowed(interrupted,false,true,true)
            &&AlphaAdmission.allowed(ledger,false,false,false),"Partial installation denies normal admission and allows maintenance operators only");
        var floor=new BlockPos(90,57,121);var originalFloor=level.getBlockState(floor);
        try{
            var path=Path.of(System.getProperty("cyberspace.map.geometry","")).resolveSibling("frontier_geometry.mcfunction");
            for(String line:Files.readAllLines(path)){
                if(line.isBlank()||line.startsWith("#"))continue;
                var parse=level.getServer().getCommands().getDispatcher().parse(line,source);
                h.assertTrue(!parse.getReader().canRead(),"Invalid frontier command: "+line);
                level.getServer().getCommands().performPrefixedCommand(source,line);
            }
        }catch(java.io.IOException ex){throw new IllegalStateException("Missing frontier geometry",ex);}
        var markers=new java.util.ArrayList<DistrictMap.Marker>(DistrictMap.markers());
        markers.addAll(SewerZone.markers());markers.addAll(AgricultureService.machineMarkers());markers.addAll(DangerZones.markers());
        var before=new java.util.LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        for(var marker:markers)before.put(marker.pos(),level.getBlockState(marker.pos()));
        try{
            // The void-world street has no supporting terrain at Y63. Never use falling blocks.
            for(int x=106;x<=126;x++)for(int z=96;z<=98;z++){
                var expected=x<=107?net.minecraft.world.level.block.Blocks.CRACKED_STONE_BRICKS:net.minecraft.world.level.block.Blocks.ANDESITE;
                h.assertTrue(level.getBlockState(new BlockPos(x,64,z)).is(expected),"Stable frontier road at "+x+","+z);
            }
            String error=AlphaInstall.preflight(source,ledger,factions);
            h.assertTrue(error==null,"Complete authored alpha preflight: "+error);
            h.assertTrue(AlphaInstall.bind(source,ledger,factions)==1,"Complete alpha activation");
            h.assertTrue(SewerZone.playerArea(ledger,Vec3.atCenterOf(DangerZones.YARD_EXIT))&&DangerZones.zone(Vec3.atCenterOf(DangerZones.YARD_EXIT))==null
                &&SewerZone.playerArea(ledger,Vec3.atCenterOf(HousingService.unit(9).entrance()))
                &&SewerZone.playerArea(ledger,Vec3.atCenterOf(DangerZones.RAT_HOMES[0])),"Playable connector, residential and deep regions share district coverage without granting frontier access");
            h.assertTrue(AlphaWorldRules.dayTime(WorkshopLedger.PHASE)%24000==0&&AlphaWorldRules.dayTime(2L*WorkshopLedger.PHASE)%24000==6000
                &&AlphaWorldRules.dayTime(3L*WorkshopLedger.PHASE)%24000==12000,"Commercial morning and afternoon match world daylight");
            h.assertTrue(AlphaReadiness.inspect(level,ledger,factions.enabled).stream().allMatch(AlphaReadiness.Check::ready)
                &&ledger.inventoryLimited()&&!ledger.alphaProvisioning()&&factions.identities.size()==8&&ledger.danger.installed(),"All eleven modules enabled; canonical factions and nine-slot inventory");
            h.assertTrue(AlphaAdmission.allowed(ledger,false,false,false)&&!ledger.alphaOpened(),"Completed closed alpha admits the first real player");
            var player=java.util.UUID.randomUUID();
            h.assertTrue(ledger.credits(player)==0&&ledger.home(player)==0&&ledger.starterEligible(player),"Fresh alpha player begins without artificial grants");
            var restored=WorkshopLedger.load(ledger.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess()),level.registryAccess());
            h.assertTrue(restored.mapBound()&&restored.housingExpansion()&&restored.danger.installed()&&restored.inventoryLimited()
                &&restored.alphaInstalled()&&!restored.alphaOpened(),"All alpha activation flags survive serialization before first player");
            long initialTicks=restored.activeTicks();int initialFood=restored.rations(),initialBudget=restored.foodBudget();
            for(int i=0;i<100;i++)restored.advance(true,false);
            h.assertTrue(restored.activeTicks()==initialTicks&&restored.rations()==initialFood&&restored.foodBudget()==initialBudget,"Closed alpha cannot consume opening-day resources");
            h.assertTrue(restored.alphaArrival(player)&&restored.alphaOpened()&&!restored.alphaArrival(player)&&restored.credits(player)==0,"First actual arrival opens economy once, no currency grant");
            h.assertTrue(restored.activeTicks()==WorkshopLedger.PHASE-1&&restored.rations()==initialFood&&restored.foodBudget()==initialBudget,"Opening shift begins without simulated production or consumption");
            restored.advance(true,false);h.assertTrue(restored.activeTicks()==WorkshopLedger.PHASE&&restored.workHours(),"Opened alpha starts with commercial shift");
            restored=WorkshopLedger.load(restored.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess()),level.registryAccess());
            var second=java.util.UUID.randomUUID();
            h.assertTrue(restored.alphaOpened()&&!restored.alphaArrival(player)&&restored.alphaArrival(second)&&restored.credits(second)==0,"Independent arrivals persist across save/reload");
            h.assertTrue(restored.starterHome(player,5)&&restored.starterHome(second,6)&&restored.home(player)==5&&restored.home(second)==6
                &&!restored.starterHome(second,5)&&restored.occupant(5).equals(player),"Distinct initial households without duplicate subsidy");
            var bag=new net.minecraft.world.SimpleContainer(9);
            var guide=StarterGuide.resolve(restored,player,bag,9);
            h.assertTrue(guide!=null&&guide.target().equals(WorkerCycle.Layout.district().food()),"First survival arrival can locate finite community assistance");
            int water=restored.agriculture.drinkingStock(),food=restored.rations();
            h.assertTrue(restored.drinkingTrade(player,bag,9,true)==WorkshopLedger.Trade.BOUGHT
                &&restored.agriculture.drinkingStock()==water-1&&restored.rations()==food-1&&restored.credits(player)==0
                &&restored.drinkingTrade(player,bag,9,true)==WorkshopLedger.Trade.INVALID,"Initial aid consumes actual stocks once without awarding credits");
            guide=StarterGuide.resolve(restored,player,bag,9);
            h.assertTrue(guide!=null&&guide.target().equals(WorkerCycle.Layout.district().fixer()),"After aid, Mara introduces the first real assignment");
            h.assertTrue(restored.welcome.stage(player)==WelcomeContract.Stage.NEW
                &&restored.backpackCheck(player,bag,9)==WorkshopLedger.Trade.INVALID&&!restored.claimWelcome(player,bag,9)
                &&!restored.equipBack(player,new net.minecraft.world.item.ItemStack(WorkshopContent.BACKPACK.get())),"No purchase, equipment bypass or premature reward");
            h.assertTrue(FixerDesk.resolve(FixerDesk.rows(restored,player,false,true,bag,9),"welcome_accept","welcome:new")!=null
                &&restored.acceptWelcome(player)&&!restored.acceptWelcome(player)
                &&restored.welcome.stage(second)==WelcomeContract.Stage.NEW,"Owner-specific introduction, once only");
            guide=StarterGuide.resolve(restored,player,bag,9);
            h.assertTrue(guide!=null&&guide.target().equals(WorkerCycle.Layout.district().mechanic()),"Zero-credit player can locate paid transport without buying tools");
            var initialCampaign=restored.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess());
            verifyWelcomeVariants(h,initialCampaign,player,second);
            var lot=java.util.UUID.randomUUID();
            int workshopCash=restored.budget(),merchantCash=restored.merchantBudget(),merchantStock=restored.tradeStock(WorkshopContent.SCRAP.get()),workshopStock=restored.scrap(),wage=restored.deliveryWage(1);
            h.assertTrue(restored.reserveDelivery(lot,player,1),"First transport requires no currency");
            h.assertTrue(StarterGuide.resolve(restored,player,bag,9).target().equals(WorkerCycle.Layout.district().merchant())
                &&!restored.pickUpDelivery(lot,second,"merchant"),"Guide follows own reservation; other player cannot collect");
            h.assertTrue(restored.pickUpDelivery(lot,player,"merchant")
                &&StarterGuide.resolve(restored,player,bag,9).target().equals(WorkerCycle.Layout.district().mechanic()),"Guide changes to actual destination after pickup");
            h.assertTrue(restored.completeDelivery(lot,player,"workshop")&&!restored.completeDelivery(lot,player,"workshop")
                &&restored.credits(player)==wage&&restored.budget()==workshopCash-6-wage&&restored.merchantBudget()==merchantCash+6
                &&restored.tradeStock(WorkshopContent.SCRAP.get())==merchantStock-1&&restored.scrap()==workshopStock+1
                &&restored.welcome.stage(player)==WelcomeContract.Stage.READY
                &&StarterGuide.resolve(restored,player,bag,9).target().equals(WorkerCycle.Layout.district().fixer()),"First paid work conserves cash and material; guide returns to Mara");
            var personal=new LinkPersonalData();
            h.assertTrue(DistrictInboxService.reachableNotices(restored,personal,player).stream().anyMatch(n->n.channel()==LinkInboxData.Channel.WELCOME_READY)
                &&DistrictInboxService.reachableNotices(restored,personal,second).stream().noneMatch(n->n.channel()==LinkInboxData.Channel.WELCOME_READY),"Private reward message");
            int rewardCash=restored.credits(player),rewardBudget=restored.budget();
            var full=new net.minecraft.world.SimpleContainer(1);full.setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE,64));
            h.assertTrue(restored.welcomeRewardCheck(player,full,1)==WorkshopLedger.Trade.FULL&&!restored.claimWelcome(player,full,1)
                &&!restored.claimWelcome(second,bag,9),"Full or foreign inventory cannot lose reward");
            restored=WorkshopLedger.load(restored.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess()),level.registryAccess());
            var claimRows=FixerDesk.rows(restored,player,false,true,bag,9);
            h.assertTrue(FixerDesk.resolve(claimRows,"welcome_claim","welcome:ready")!=null&&restored.claimWelcome(player,bag,9)
                &&!restored.claimWelcome(player,bag,9)
                &&restored.credits(player)==rewardCash&&restored.budget()==rewardBudget&&restored.welcome.variety(player)==1
                &&InventoryOps.count(bag,9,WorkshopContent.BACKPACK.get())==1,"One personal backpack, no second pay or XP");
            restored=WorkshopLedger.load(restored.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess()),level.registryAccess());
            h.assertTrue(restored.welcome.stage(player)==WelcomeContract.Stage.CLAIMED
                &&FixerDesk.resolve(FixerDesk.rows(restored,player,false,true,bag,9),"welcome_claim","welcome:ready")==null
                &&!restored.claimWelcome(player,bag,9)&&!restored.acceptWelcome(player),"Claim persists and old quotes cannot replay");
            h.assertTrue(StarterGuide.resolve(restored,player,bag,9)!=null&&restored.welcome.variety(second)==0,"Post-reward guide remains useful without sharing progression");
            var milestoneView=DistrictInboxService.phoneView(restored,new LinkPersonalData(),new LinkInboxData(),new LinkReplies(),player,48,96,"",bag,9);
            var milestoneWire=LinkPhoneView.decode(milestoneView.encode());
            h.assertTrue(milestoneWire.careers().size()==42&&milestoneWire.careers().stream().filter(row->row.key().equals("milestone")).count()==7
                &&milestoneWire.careers().stream().anyMatch(row->row.id().equals("MILESTONE_WELCOME")&&row.subtitle().contains("Completado"))
                &&milestoneWire.careers().stream().anyMatch(row->row.id().equals("MILESTONE_FRONTIER")&&row.body().contains("12 encargos")),"Seven actual milestone gates survive the existing bounded phone codec");
            h.assertTrue(StarterGuide.resolve(restored,second,new net.minecraft.world.SimpleContainer(9),9).target().equals(WorkerCycle.Layout.district().food())
                &&restored.credits(second)==0&&restored.linkReceipts(second).isEmpty(),"Independent new player has private guidance and no shared rewards");
            while(restored.workHours())restored.advance(true,false);
            var nightGuide=StarterGuide.resolve(restored,second,new net.minecraft.world.SimpleContainer(9),9);
            var recovery=LinkMissionGuide.starterScrap(WorkerCycle.Layout.district());
            h.assertTrue(nightGuide!=null&&nightGuide.target().equals(recovery)&&DistrictMap.walkable(level,recovery)
                &&level.getBlockState(recovery.south()).is(WorkshopContent.SCRAP_NODE.get()),"Closed services route a penniless newcomer to a physical hand-recovery node");
            LogUtils.getLogger().info("CV_GT_PASS district_first_arrival_economy");
            h.assertTrue(AlphaInstall.bind(source,ledger,factions)==0&&factions.identities.size()==8&&WorkerCycle.inhabitants(level,ledger).size()==9,"Reactivation cannot duplicate population");
            LogUtils.getLogger().info("CV_GT_PASS district_full_alpha_binding");
        }finally{
            level.getEntitiesOfClass(WorkerNpc.class,WorkerCycle.DISTRICT_AREA).forEach(WorkerNpc::discard);
            level.getEntitiesOfClass(dev.cyberspace.game.StreetNpc.class,WorkerCycle.DISTRICT_AREA,n->!n.districtIdentity().isEmpty()).forEach(dev.cyberspace.game.StreetNpc::discard);
            before.forEach(level::setBlockAndUpdate);
            level.setBlockAndUpdate(floor,originalFloor);
            for(int x=6;x<8;x++)for(int z=5;z<7;z++)level.setChunkForced(x,z,false);
        }
    }

    /** Separate disposable fixture: never read the same volume that geometry/day tests mutate.
     * Translate every coordinate triple in the actual source guard, not an alternate guard implementation.
     */
    @GameTest(template="lab_flat",timeoutTicks=3000)
    public static void districtInstallPreflight(GameTestHelper h){
        var l=h.getLevel();
        for(int x=10;x<16;x++)for(int z=4;z<8;z++){l.setChunkForced(x,z,true);l.getChunk(x,z);}
        h.runAfterDelay(10,()->awaitPreflightChunks(h,0));
    }
    /** Wait for the actual vanilla loaded predicate, not a fixed number of ticks. */
    private static void awaitPreflightChunks(GameTestHelper h,int attempt){
        var l=h.getLevel();
        var source=l.getServer().createCommandSourceStack().withLevel(l).withPermission(4).withSuppressedOutput();
        var marker=h.absolutePos(new BlockPos(0,2,0));
        var before=l.getBlockState(marker);
        boolean ready=true;
        try{
            l.setBlockAndUpdate(marker,Blocks.AIR.defaultBlockState());
            String mark=" run setblock "+marker.getX()+" "+marker.getY()+" "+marker.getZ()+" minecraft:redstone_block";
            outer:for(int x=10;x<16;x++)for(int z=4;z<8;z++){
                l.getServer().getCommands().performPrefixedCommand(source,"execute unless loaded "+(x*16)+" 64 "+(z*16)+mark);
                if(l.getBlockState(marker).is(Blocks.REDSTONE_BLOCK)){ready=false;break outer;}
            }
        }finally{l.setBlockAndUpdate(marker,before);}
        if(!ready&&attempt<250){h.runAfterDelay(10,()->awaitPreflightChunks(h,attempt+1));return;}
        try{
            h.assertTrue(ready,"Preflight fixture chunks did not satisfy vanilla loaded predicate");
            testPreflight(h);h.succeed();
        }finally{for(int x=10;x<16;x++)for(int z=4;z<8;z++)l.setChunkForced(x,z,false);}
    }
    private static String shiftGuard(String line){
        var m=java.util.regex.Pattern.compile("(?<![\\w.-])(-?\\d+) (-?\\d+) (-?\\d+)(?=\\s|$)").matcher(line);
        return m.replaceAll(r->(Integer.parseInt(r.group(1))+160)+" "+r.group(2)+" "+r.group(3));
    }
    private static void testPreflight(GameTestHelper h){
        var level=h.getLevel();var marker=new BlockPos(160,90,64);
        var source=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(208,65,96)).withPermission(4).withSuppressedOutput();
        try{
            var dir=Path.of(System.getProperty("cyberspace.map.geometry")).getParent();
            var lines=Files.readAllLines(dir.resolve("preflight.mcfunction"));
            h.assertTrue(Files.readString(dir.resolve("build.mcfunction")).contains("execute if function cyberspace_map:preflight run function cyberspace_map:build_checked"),"Positive preflight gate");
            h.assertTrue(lines.stream().filter(l->l.startsWith("execute unless block ")).count()==1024,"Reference slice covers every cell");
            h.assertTrue(lines.stream().filter(l->l.startsWith("execute unless blocks ")).count()==145,"All remaining slices compared");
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
            for(var obstacle:java.util.List.of(new BlockPos(191,64,95),new BlockPos(255,86,127),new BlockPos(248,58,120))){
                level.setBlockAndUpdate(obstacle,Blocks.STONE.defaultBlockState());
                try{
                    level.setBlockAndUpdate(marker,Blocks.AIR.defaultBlockState());
                    for(String cmd:commands)level.getServer().getCommands().performPrefixedCommand(source,cmd);
                    h.assertTrue(level.getBlockState(marker).is(Blocks.REDSTONE_BLOCK),"Reject occupied cell "+obstacle);
                    h.assertTrue(level.getBlockState(obstacle).is(Blocks.STONE),"Never overwrite obstacle");
                }finally{level.setBlockAndUpdate(obstacle,Blocks.AIR.defaultBlockState());}
            }
            LogUtils.getLogger().info("CV_GT_PASS district_install_preflight volume=149504 isolated=true");
        }catch(java.io.IOException ex){throw new IllegalStateException("Missing preflight source",ex);}
        finally{level.setBlockAndUpdate(marker,Blocks.AIR.defaultBlockState());}
    }

    /** Test planner from each successive segment boundary, not physical traversal. */
    private static void checkRoute(GameTestHelper h,BlockPos from,BlockPos to,String label){
        var level=h.getLevel();var probe=Cyberspace.WORKER.get().create(level);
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
    private static void physicalDay(GameTestHelper h,WorkerCycle.Layout g,Runnable[] phase){
        var level=h.getLevel();var ledger=new WorkshopLedger();ledger.bindMap();ledger.enableBioFood();
        for(int x=0;x<6;x++)for(int z=4;z<8;z++)level.setChunkForced(x,z,true);
        for(var m:DistrictMap.markers())level.setBlockAndUpdate(m.pos(),m.replacement().defaultBlockState());
        var workers=new java.util.ArrayList<WorkerNpc>();
        for(var role:WorkerNpc.Role.values()){
            var w=Cyberspace.WORKER.get().create(level);h.assertTrue(w!=null,"Worker created "+role);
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
        phase[0]=()->{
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
                    h.assertTrue(away.size()==9,"All workers physically leave home: "+away);
                    h.assertTrue(ledger.workshopKits()==2,"Morning two kits; actual Taro arrival");
                    h.assertTrue(ledger.scrap()>0&&ledger.electronics()>0,"Both raw materials supplied by NPCs");
                    h.assertTrue(ledger.merchantKits()==2&&ledger.workshopFunds()==0,"No early market delivery");
                    h.assertTrue(WorkerCycle.at(workers.get(WorkerNpc.Role.VERA.ordinal()),g.reception()),"Vera physically at reception");
                    h.assertTrue(WorkerCycle.at(workers.get(WorkerNpc.Role.ADA.ordinal()),g.assistant()),"Ada physically at workshop");
                    h.assertTrue(published[0],"Mara publishes an actual offer while at office");
                    h.assertTrue(WorkerCycle.at(workers.get(WorkerNpc.Role.NELA.ordinal()),g.merchant()),"Nela physically at market");
                    h.assertTrue(WorkerCycle.at(workers.get(WorkerNpc.Role.IVO.ordinal()),g.food()),"Ivo physically at food stall");
                }
                if(n==3*WorkshopLedger.PHASE-20){
                    h.assertTrue(ledger.merchantKits()==4&&ledger.workshopFunds()==64&&ledger.merchantBudget()==336,"Rook's physical delivery settled exactly two kits");
                    h.assertTrue(WorkerCycle.at(workers.get(WorkerNpc.Role.VERA.ordinal()),g.inspection()),"Vera physically inspects common area");
                    h.assertTrue(WorkerCycle.at(workers.get(WorkerNpc.Role.ADA.ordinal()),g.dispatch()),"Ada physically at dispatch");
                    h.assertTrue(ledger.carrierKits()==0,"No duplicated transit kits");
                }
                if(n==WorkshopLedger.DAY-20){
                    h.assertTrue(!ledger.published(),"Market and fixer closed");
                    for(var w:workers)h.assertTrue(WorkerCycle.at(w,g.homes().get(w.role())),"Physically returned home: "+w.role()+" pos="+w.blockPosition());
                }
                if(n==WorkshopLedger.DAY){
                    h.assertTrue(ledger.activeTicks()==WorkshopLedger.DAY,"One complete 24000-tick day");
                    h.assertTrue(ledger.rations()>=12&&ledger.rations()<=20&&ledger.ingredients()<=WorkshopLedger.INGREDIENT_CAP,"Finite kitchen production and raw imports");
                    h.assertTrue(ledger.mealServed()>0,"Ivo fulfilled actual finite aggregate demand");
                    h.assertTrue(ledger.localCulturesHarvested()==0,"Stable food supply does not trigger emergency industrial culture");
                    h.assertTrue(ledger.residentMealsServed()==2,"Both residents physically reached Ivo and bought a meal");
                    LogUtils.getLogger().info("CV_GT_PASS district_resident_meals physical=2");
                    h.assertTrue(ledger.workshopFunds()==64,"Workshop income not reset overnight");
                    for(var w:workers)w.discard();
                    LogUtils.getLogger().info("CV_GT_PASS district_physical_day workers=9 ticks={} workshopFunds={}",ledger.activeTicks(),ledger.workshopFunds());
                    LogUtils.getLogger().info("CV_GT_PASS district_civil_services census=9");
                    emergencyCulture(h,g,phase);
                }
        };
    }


    /** Separate real shortage fixture, with the same physical stall and tank. */
    private static void emergencyCulture(GameTestHelper h,WorkerCycle.Layout g,Runnable[] phase){
        var level=h.getLevel();var reg=level.registryAccess();
        var initial=new WorkshopLedger();initial.bindMap();initial.enableBioFood();
        var tag=initial.save(new net.minecraft.nbt.CompoundTag(),reg);
        tag.putInt("Rations",8);tag.getCompound("FoodProduction").putInt("Protein",2);
        var ledger=WorkshopLedger.load(tag,reg);
        for(int i=0;i<WorkshopLedger.PHASE;i++)ledger.advance(true,false);
        h.assertTrue(ledger.canStartIndustrialCulture(),"Real shortage admits industrial culture");
        var ivo=Cyberspace.WORKER.get().create(level);h.assertTrue(ivo!=null,"Cook created for shortage");
        var home=g.homes().get(WorkerNpc.Role.IVO);ivo.assign(WorkerNpc.Role.IVO);
        ivo.moveTo(home.getX()+.5,home.getY(),home.getZ()+.5,0,0);
        h.assertTrue(level.addFreshEntity(ivo),"Cook spawned at home");
        long[] last={level.getGameTime()};int[] ticks={0};boolean[] started={false};
        phase[0]=()->{
            if(last[0]==level.getGameTime())return;last[0]=level.getGameTime();ticks[0]++;
            ledger.advance(true,false);WorkerCycle.step(level,ledger,g,java.util.List.of(ivo),true);
            if(ledger.cultureRemaining(0)>=0){started[0]=true;h.assertTrue(WorkerCycle.at(ivo,g.food()),"Industrial batch requires physical presence");}
            if(ledger.localCulturesHarvested()>0){
                h.assertTrue(started[0]&&ledger.localCulturesHarvested()==1&&WorkerCycle.at(ivo,g.food()),"One physical emergency batch");
                h.assertTrue(!ledger.canStartIndustrialCulture()&&ledger.cultureRemaining(0)<0,"No second emergency batch that day");
                civicDeliveryRegression(h,g,ivo);
                ivo.discard();
                for(var m:DistrictMap.markers())level.setBlockAndUpdate(m.pos(),m.vanilla().defaultBlockState());
                LogUtils.getLogger().info("CV_GT_PASS district_bioculture_physical ticks={}",ticks[0]);
                verticalWalk(h,phase);
            }else h.assertTrue(ticks[0]<5700,"Emergency cook failed to complete physical batch");
        };
    }

    /** Controlled station fixture: the harvest already exists and must be delivered
     * even during the carrier's meal window, but never into a missing stall.
     */
    private static void civicDeliveryRegression(GameTestHelper h,WorkerCycle.Layout g,WorkerNpc ivo){
        var level=h.getLevel();var reg=level.registryAccess();
        var l=new WorkshopLedger();l.bindMap();l.enableSewer();l.enableBioFood();l.enableAgriculture();
        while(l.activeTicks()<14500)l.advance(true,false);
        var state=l.save(new net.minecraft.nbt.CompoundTag(),reg);
        state.putInt("Rations",0);
        var food=state.getCompound("FoodProduction");food.putInt("Protein",0);food.putInt("Ingredients",0);state.put("FoodProduction",food);
        var garden=state.getCompound("CivicGarden");garden.putInt("Cargo",2);garden.putInt("Stock",0);state.put("CivicGarden",garden);
        l=WorkshopLedger.load(state,reg);
        var ada=Cyberspace.WORKER.get().create(level);
        h.assertTrue(ada!=null&&WorkerCycle.at(ivo,g.food()),"Civic delivery fixture requires physical Ivo");
        var approach=g.food().south();ada.assign(WorkerNpc.Role.ADA);
        ada.moveTo(approach.getX()+.5,approach.getY(),approach.getZ()+.5,0,0);
        h.assertTrue(level.addFreshEntity(ada),"Civic carrier spawned at approach");
        var station=g.food().north();var stall=level.getBlockState(station);
        h.assertTrue(stall.is(WorkshopContent.FOOD_STALL.get())&&l.residentMealDue(WorkerNpc.Role.ADA),"Actual kitchen and Ada meal window");
        try{
            h.assertTrue(WorkerCycle.serviceOpen(level,l,WorkerNpc.Role.IVO),"Physical kitchen is open before disruption");
            level.setBlockAndUpdate(station,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            h.assertTrue(!WorkerCycle.serviceOpen(level,l,WorkerNpc.Role.IVO)
                &&LinkPublicDirectory.status(level,l).get(LinkPersonalData.Contact.IVO).contains("infraestructura"),
                "Destroyed stall closes the desk and the public directory reports it");
            WorkerCycle.step(level,l,g,java.util.List.of(ivo,ada),true);
            h.assertTrue(l.civicGarden.cargo()==2&&l.civicGarden.stock()==0&&l.rations()==0,"Missing kitchen cannot receive physical crop");
            level.setBlockAndUpdate(station,stall);
            h.assertTrue(WorkerCycle.serviceOpen(level,l,WorkerNpc.Role.IVO),"Restored stall reopens the actual service");
            for(int i=0;i<20;i++)l.advance(true,false);
            WorkerCycle.step(level,l,g,java.util.List.of(ivo,ada),true);
            h.assertTrue(l.civicGarden.cargo()==0&&l.civicGarden.stock()==2&&l.rations()==0
                &&l.residentMealDue(WorkerNpc.Role.ADA),"Unload existing crop before meal, no manufactured rations");
            communityReturnRegression(h,g,ivo,l);
            // Infrastructure is shared by command, native screen, directory and NPC activity.
            var markers=java.util.Map.of(WorkerNpc.Role.NELA,g.merchant().north(),WorkerNpc.Role.MARA,g.fixer().north(),WorkerNpc.Role.TARO,g.mechanic().south());
            for(var entry:markers.entrySet()){
                var pos=entry.getValue();var original=level.getBlockState(pos);
                h.assertTrue(WorkerCycle.stationPresent(level,g,entry.getKey()),"Installed station "+entry.getKey());
                try{
                    level.setBlockAndUpdate(pos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    h.assertTrue(!WorkerCycle.stationPresent(level,g,entry.getKey()),"Removed station is not a service "+entry.getKey());
                }finally{level.setBlockAndUpdate(pos,original);}
                h.assertTrue(WorkerCycle.stationPresent(level,g,entry.getKey()),"Restored station "+entry.getKey());
            }
        }finally{
            level.setBlockAndUpdate(station,stall);
            ada.discard();
        }
    }

    /** Verify the controller itself returns an existing load at the real depot, not only the ledger API. */
    private static void communityReturnRegression(GameTestHelper h,WorkerCycle.Layout g,WorkerNpc ivo,WorkshopLedger base){
        var level=h.getLevel();var reg=level.registryAccess();
        var snapshot=base.save(new net.minecraft.nbt.CompoundTag(),reg);
        var supply=snapshot.getCompound("CommunitySupply");
        supply.putInt("Depot",0);supply.putInt("Cargo",4);snapshot.put("CommunitySupply",supply);
        var l=WorkshopLedger.load(snapshot,reg);
        var nela=Cyberspace.WORKER.get().create(level);var rook=Cyberspace.WORKER.get().create(level);
        h.assertTrue(nela!=null&&rook!=null,"Freight return workers created");
        nela.assign(WorkerNpc.Role.NELA);rook.assign(WorkerNpc.Role.ROOK);
        var merchant=g.merchant();var depot=g.market();
        nela.moveTo(merchant.getX()+.5,merchant.getY(),merchant.getZ()+.5,0,0);
        rook.moveTo(depot.getX()+.5,depot.getY(),depot.getZ()+.5,0,0);
        var station=g.food().north();var stall=level.getBlockState(station);
        try{
            h.assertTrue(level.addFreshEntity(nela)&&level.addFreshEntity(rook),"Freight return workers spawned");
            var workers=java.util.List.of(ivo,nela,rook);
            int raw=l.ingredients(),cash=l.foodBudget();
            level.setBlockAndUpdate(station,Blocks.AIR.defaultBlockState());
            WorkerCycle.step(level,l,g,workers,true);
            h.assertTrue(l.community.cargo()==0&&l.community.depot()==4&&l.ingredients()==raw&&l.foodBudget()==cash,
                "Rook returns undeliverable goods at staffed Nela, with no payment or teleport to kitchen");
            for(int i=0;i<20;i++)l.advance(true,false);
            WorkerCycle.step(level,l,g,workers,true);
            h.assertTrue(l.community.cargo()==0&&l.community.depot()==4,"Broken destination does not create repeated pickup loop");
            level.setBlockAndUpdate(station,stall);
            for(int i=0;i<20;i++)l.advance(true,false);
            WorkerCycle.step(level,l,g,workers,true);
            h.assertTrue(l.community.cargo()==4&&l.community.depot()==0&&l.ingredients()==raw,
                "Restored kitchen permits real collection again");
        }finally{
            level.setBlockAndUpdate(station,stall);nela.discard();rook.discard();
        }
    }

    /** Physical round trip on the existing first stair flight; no synthetic movement. */
    private static void verticalWalk(GameTestHelper h,Runnable[] phase){
        var level=h.getLevel();
        var foot=new BlockPos(26,65,67);
        var landings=java.util.List.of(new BlockPos(26,70,73),new BlockPos(26,75,79),new BlockPos(26,80,85));
        var npc=Cyberspace.WORKER.get().create(level);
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
        boolean[] returning={false},done={false},passed={false};
        int[] flight={0};
        boolean[] transfer={false};
        long[] legStart={start};
        long[] last={-1};
        phase[0]=()->{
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
                        if(flight[0]==2){done[0]=true;passed[0]=true;npc.discard();factionDay(h,phase);return;}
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
                    if(!passed[0])for(int x=0;x<6;x++)for(int z=4;z<8;z++)level.setChunkForced(x,z,false);
                }
            }
        };
    }

    private static void factionDay(GameTestHelper h,Runnable[] phase){
        var level=h.getLevel();var state=new DistrictFactions.State();state.enabled=true;
        var gang=new java.util.EnumMap<DistrictFactions.Person,dev.cyberspace.game.StreetNpc>(DistrictFactions.Person.class);
        for(var p:DistrictFactions.Person.values()){
            var n=DistrictFactions.spawn(level,p,p.home);h.assertTrue(n!=null,"Spawn faction identity "+p.id);
            state.identities.put(p,n.getUUID());gang.put(p,n);
        }
        var r=new DistrictFactions(level,state);
        // Real street route: no teleport after initial home spawn. Accelerate rest to morning only.
        final long start=WorkshopLedger.PHASE;
        var exchange=new WorkshopLedger();exchange.bindMap();for(long i=0;i<start;i++)exchange.advance(true,false);
        h.assertTrue(!ChemicalService.step(level,exchange,null),"No Q01 production without operator");
        var supplier=java.util.UUID.randomUUID();var materials=new net.minecraft.world.SimpleContainer(4);
        materials.setItem(0,new net.minecraft.world.item.ItemStack(WorkshopContent.SCRAP.get(),6));
        var civil=Cyberspace.WORKER.get().create(level);h.assertTrue(civil!=null,"Civil created");
        civil.assign(WorkerNpc.Role.ROOK);var pos=DistrictMap.at(48,30);civil.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);level.addFreshEntity(civil);
        boolean[] warning={false},panic={false},sorting={false},chemical={false};long[] firstWarn={-1};
        long[] last={level.getGameTime()};int[] elapsed={0};
        phase[0]=()->{
                if(last[0]==level.getGameTime())return;last[0]=level.getGameTime();
                int n=++elapsed[0];long time=start+n;
                exchange.advance(true,false);
                r.step(time,java.util.List.of(civil));sorting[0]|=r.salvageOperator()!=null;chemical[0]|=r.chemicalOperator()!=null;
                if(n==WorkshopLedger.PHASE){
                    h.assertTrue(exchange.salvageTrade(supplier,materials,4,false,3)==WorkshopLedger.Trade.SOLD&&exchange.salvageTrade(supplier,materials,4,false,3)==WorkshopLedger.Trade.SOLD,"Seed real scrap from supplier inventory");
                    h.assertTrue(!SalvageService.step(level,exchange,null),"No S02 production without operator");
                }
                if(time%200==0){SalvageService.step(level,exchange,r.salvageOperator());ChemicalService.step(level,exchange,r.chemicalOperator());}
                if(r.warning()){warning[0]=true;if(firstWarn[0]<0)firstWarn[0]=time;}
                if(firstWarn[0]>=0&&time-firstWarn[0]<Rules.WARN)h.assertTrue(r.shots==0,"No shots during first warning");
                panic[0]|=civil.panicked(time);
                if(n==5000){
                    h.assertTrue(gang.get(DistrictFactions.Person.MECANICO_GUARDIA).position().distanceToSqr(Vec3.atBottomCenterOf(DistrictFactions.Person.MECANICO_GUARDIA.gate()))<2,"East guard at gate");
                    h.assertTrue(gang.get(DistrictFactions.Person.HILO).position().distanceToSqr(Vec3.atBottomCenterOf(DistrictFactions.Person.HILO.gate()))<2,"West guard at gate");
                }
                if(n==11980){
                    h.assertTrue(warning[0]&&r.starts>0,"Natural rival encounter in afternoon");
                    h.assertTrue(sorting[0],"Bronce physically staffs S02 in the afternoon");
                    LogUtils.getLogger().info("CV_GT_PASS district_salvage_operator");
                    h.assertTrue(chemical[0],"Sable physically staffs Q01 in the morning");
                    LogUtils.getLogger().info("CV_GT_PASS district_chemical_operator");
                    h.assertTrue(exchange.chemicalStock()==2&&exchange.chemicalRaw()==0&&exchange.salvageElectronics()==2&&exchange.salvageRaw()==0,"Both physical stations convert bounded inputs into real stock");
                    LogUtils.getLogger().info("CV_GT_PASS district_staffed_production");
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
                    for(var entity:level.getEntitiesOfClass(dev.cyberspace.game.StreetNpc.class,WorkerCycle.DISTRICT_AREA,w->!w.districtIdentity().isEmpty()))entity.discard();
                    civil.discard();
                    LogUtils.getLogger().info("CV_GT_PASS district_faction_day census=8 incidents={} shots={} hits={} civilPanic={}",r.starts,r.shots,r.hits,panic[0]);
                    supportRecovery(h,phase);
                }
        };
    }

    /** Explicit support fixture, followed by the existing safety and economic recovery tests. */
    private static void supportRecovery(GameTestHelper h,Runnable[] phase){
        var level=h.getLevel();var state=new DistrictFactions.State();state.enabled=true;
        var caller=DistrictFactions.Person.TIZA;var ally=DistrictFactions.Person.COBRE;var guard=DistrictFactions.Person.MECANICO_GUARDIA;var rival=DistrictFactions.Person.VELO;
        var roster=java.util.Map.of(caller,DistrictMap.at(50,32),ally,DistrictMap.at(66,32),guard,DistrictMap.at(54,32),rival,DistrictMap.at(40,32));
        var entities=new java.util.EnumMap<DistrictFactions.Person,dev.cyberspace.game.StreetNpc>(DistrictFactions.Person.class);
        for(var e:roster.entrySet()){
            var npc=DistrictFactions.spawn(level,e.getKey(),e.getValue());h.assertTrue(npc!=null,"Support fixture spawn "+e.getKey());
            entities.put(e.getKey(),npc);state.identities.put(e.getKey(),npc.getUUID());
        }
        var runtime=new DistrictFactions(level,state);long start=WorkshopLedger.PHASE;
        runtime.step(start,java.util.List.of());
        h.assertTrue(runtime.active()&&runtime.warning(),"Existing rivals trigger warning");
        h.assertTrue(runtime.requestSupport(caller)==ally&&runtime.supporting(ally),"One nearby same-faction eligible responder");
        h.assertTrue(!runtime.supporting(guard)&&!runtime.supporting(rival)&&runtime.requestSupport(caller)==null,"Guard/rival excluded, alert cannot duplicate");
        long[] last={level.getGameTime()};int[] elapsed={0};
        phase[0]=()->{
                if(last[0]==level.getGameTime())return;last[0]=level.getGameTime();
                int n=++elapsed[0];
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
                    LogUtils.getLogger().info("CV_GT_PASS district_faction_support_restart");civilRecovery(h,phase);
                }
        };
    }

    /** Real collision, protected damage, closed services and resumption of mixed cargo. */
    private static void civilRecovery(GameTestHelper h,Runnable[] phase){
        var level=h.getLevel();var g=WorkerCycle.Layout.district();
        var state=DistrictFactions.State.get(level);state.enabled=true;state.setDirty();
        var r=new DistrictFactions(level,new DistrictFactions.State());
        var a=DistrictFactions.spawn(level,DistrictFactions.Person.TIZA,DistrictMap.at(40,32));
        var b=DistrictFactions.spawn(level,DistrictFactions.Person.VELO,DistrictMap.at(50,32));
        h.assertTrue(a!=null&&b!=null,"Safety fixture fighters");
        h.assertTrue(r.shotClear(a,b),"Open rival path permits fictional hit");
        var neutral=Cyberspace.WORKER.get().create(level);h.assertTrue(neutral!=null,"Neutral fixture");
        neutral.assign(WorkerNpc.Role.ROOK);var pos=DistrictMap.at(45,32);neutral.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);level.addFreshEntity(neutral);
        h.assertTrue(!r.shotClear(a,b),"Neutral physically blocks projectile trajectory");
        h.assertTrue(!neutral.hurt(level.damageSources().mobAttack(a),Rules.DAMAGE)&&neutral.getHealth()==neutral.getMaxHealth(),"Civil damage refused");
        h.assertTrue(MilitechSecurity.protectedTarget(neutral,true)&&MilitechSecurity.protectedTarget(a,false)&&!MilitechSecurity.protectedTarget(a,true),"Protected-target policy keeps explicit faction exception");
        neutral.discard();
        var guard=Cyberspace.MILITECH_GUARD.get().create(level);h.assertTrue(guard!=null,"Militech actor available");guard.assign(0);guard.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);h.assertTrue(level.addFreshEntity(guard),"Militech physical fixture");
        h.assertTrue(MilitechSecurity.protectedTarget(guard,true)&&!guard.hurt(level.damageSources().mobAttack(a),Rules.DAMAGE)&&guard.getHealth()==guard.getMaxHealth()&&!r.shotClear(a,b)&&DistrictCombat.first(level,a,a.getEyePosition(),b.getBoundingBox().getCenter())==guard,"Militech is invulnerable and blocks rival firing lines");guard.discard();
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
        // The preceding geometry fixture deliberately restored vanilla markers.
        // Install the actual market before exercising its staffed/panic lifecycle.
        var marketMarker=g.merchant().north();
        h.assertTrue(level.getBlockState(marketMarker).is(Blocks.WAXED_CUT_COPPER),"Unbound market marker before civil recovery");
        level.setBlockAndUpdate(marketMarker,WorkshopContent.MARKET.get().defaultBlockState());
        var l=new WorkshopLedger();l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var merchant=Cyberspace.WORKER.get().create(level);var carrier=Cyberspace.WORKER.get().create(level);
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
        long[] last={level.getGameTime()};int[] elapsed={0};
        phase[0]=()->{
                if(last[0]==level.getGameTime())return;last[0]=level.getGameTime();
                int n=++elapsed[0];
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
                     level.setBlockAndUpdate(marketMarker,Blocks.WAXED_CUT_COPPER.defaultBlockState());
                    LogUtils.getLogger().info("CV_GT_PASS district_civil_recovery");identityAndJointDay(h,phase);
                }
        };
    }


    /** Verify duplicate quarantine, then run both controllers with the same day and real entity ticks. */
    private static void identityAndJointDay(GameTestHelper h,Runnable[] phase){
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
        jointDay(h,phase);
    }

    private static void jointDay(GameTestHelper h,Runnable[] phase){
        var level=h.getLevel();var g=WorkerCycle.Layout.district();
        var ledger=new WorkshopLedger();ledger.bindMap();
        for(var m:DistrictMap.markers()){
            level.setBlockAndUpdate(m.pos(),m.vanilla().defaultBlockState());
            level.setBlockAndUpdate(m.pos(),m.replacement().defaultBlockState());
        }
        var workers=new java.util.ArrayList<WorkerNpc>();
        for(var role:WorkerNpc.Role.values()){
            var w=Cyberspace.WORKER.get().create(level);h.assertTrue(w!=null,"Joint worker "+role);
            var p=g.homes().get(role);w.assign(role);w.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);
            h.assertTrue(level.addFreshEntity(w),"Joint worker spawned "+role);workers.add(w);
        }
        var state=new DistrictFactions.State();state.enabled=true;
        var gangs=new java.util.ArrayList<dev.cyberspace.game.StreetNpc>();
        for(var p:DistrictFactions.Person.values()){
            var npc=DistrictFactions.spawn(level,p,p.home);
            h.assertTrue(npc!=null,"Joint faction "+p.id);state.identities.put(p,npc.getUUID());gangs.add(npc);
        }
        var runtime=new DistrictFactions(level,state);
        var away=java.util.EnumSet.noneOf(WorkerNpc.Role.class);
        boolean[] market={false},offer={false},panic={false};
        long[] last={level.getGameTime()};int[] elapsed={0};
        phase[0]=()->{
                if(last[0]==level.getGameTime())return;last[0]=level.getGameTime();
                int n=++elapsed[0];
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
                    h.assertTrue(away.size()==9&&market[0]&&offer[0],"All nine workers leave home, trade and publish");
                    h.assertTrue(runtime.starts>0&&runtime.ends>0&&!runtime.active(),"Natural faction incident closes within joint day");
                    h.assertTrue(ledger.workshopFunds()>0,"A physical kit delivery still succeeds with factions active");
                    h.assertTrue(ledger.activeTicks()==WorkshopLedger.DAY,"Shared clock completes one day");
                    LogUtils.getLogger().info("CV_GT_PASS district_joint_day census=17 incidents={} commerce={} civilPanic={}",runtime.starts,ledger.workshopFunds(),panic[0]);
                    enduranceDays(h,phase,ledger,state,runtime,workers,g);
                }
        };
    }

    /** Continue the same physical town for three complete days with the current food economy.
     * No extra player supplies, no replacement workers, no teleporting and no daily stock reset.
     * Save/load at midnight checks persistence; this is not a whole-server restart.
     */
    private static void enduranceDays(GameTestHelper h,Runnable[] phase,WorkshopLedger initial,
            DistrictFactions.State originalState,DistrictFactions originalRuntime,
            java.util.List<WorkerNpc> workers,WorkerCycle.Layout g){
        var level=h.getLevel();var reg=level.registryAccess();
        initial.enableSewer();initial.enableBioFood();initial.enableAgriculture();
        var ledgers=new WorkshopLedger[]{initial};
        var states=new DistrictFactions.State[]{originalState};
        var runtimes=new DistrictFactions[]{originalRuntime};
        long start=initial.activeTicks();
        int days=3;
        long[] lastTick={level.getGameTime()};
        int[] samples={0},daysDone={0},served={0},firstIncidents={originalState.incidentId};
        int[] blocked=new int[WorkerNpc.Role.values().length],home=new int[blocked.length],panic=new int[blocked.length];
        int[] maxBlocked=new int[blocked.length],consecutiveBlocked=new int[blocked.length];
        var allAway=java.util.EnumSet.noneOf(WorkerNpc.Role.class);
        var identities=new java.util.EnumMap<WorkerNpc.Role,java.util.UUID>(WorkerNpc.Role.class);
        workers.forEach(w->identities.put(w.role(),w.getUUID()));
        phase[0]=()->{
            if(lastTick[0]==level.getGameTime())return;
            lastTick[0]=level.getGameTime();
            var l=ledgers[0];var state=states[0];var runtime=runtimes[0];
            long previous=l.activeTicks();
            long merchantTotal=(long)l.merchantBudget()+l.workshopFunds();
            int oldKits=l.merchantKits(),oldEl=l.merchantElectronics(),oldCh=l.merchantScrap();
            l.advance(true,false);
            h.assertTrue(l.activeTicks()==previous+1,"Endurance clock advances exactly once");
            long elapsed=l.activeTicks()-start;
            boolean midnight=elapsed%WorkshopLedger.DAY==0;
            int export=32*(oldKits-l.merchantKits())+18*(oldEl-l.merchantElectronics())+6*(oldCh-l.merchantScrap());
            h.assertTrue(export>=0&&export<=120&&(midnight||export==0),"Endurance export is bounded and daily");
            h.assertTrue(l.merchantBudget()+ (long)l.workshopFunds()==merchantTotal+export,"Endurance export conservation");
            runtime.step(l.activeTicks(),workers);
            WorkerCycle.step(level,l,g,workers,true);
            if(l.activeTicks()%20==0){
                samples[0]++;
                h.assertTrue(l.merchantBudget()+ (long)l.workshopFunds()==merchantTotal+export,"Endurance physical workshop transfers conserve credits");
                h.assertTrue(l.foodBudget()>=0&&l.budget()>=0&&l.merchantBudget()>=0&&l.workshopFunds()>=0,"No negative treasury");
                h.assertTrue(l.rations()>=0&&l.rations()<=WorkshopLedger.FOOD_CAP&&l.protein()>=0&&l.protein()<=WorkshopLedger.PROTEIN_CAP
                    &&l.ingredients()>=0&&l.ingredients()<=WorkshopLedger.INGREDIENT_CAP,"Bounded food inventory");
                h.assertTrue(l.mealDemand()+l.mealServed()<=8&&l.residentMealsServed()<=9&&l.community.depot()+l.community.cargo()<=CommunitySupply.DEPOT_CAP,"Bounded demand and physical cargo");
                h.assertTrue(l.civicGarden.stock()+l.civicGarden.cargo()<=CivicGarden.CAP,"Bounded civic food");
                h.assertTrue(state.identities.size()==DistrictFactions.Person.values().length,"Persistent faction census");
                for(var w:workers){
                    int i=w.role().ordinal();
                    h.assertTrue(w.isAlive()&&w.getHealth()==w.getMaxHealth()&&level.getEntity(identities.get(w.role()))==w
                        &&WorkerCycle.DISTRICT_AREA.contains(w.position()),"Endurance civilian safety and identity "+w.role());
                    if(WorkerCycle.at(w,g.homes().get(w.role())))home[i]++;
                    if(w.position().distanceToSqr(Vec3.atBottomCenterOf(g.homes().get(w.role())))>16)allAway.add(w.role());
                    if(w.panicked(l.activeTicks()))panic[i]++;
                    if(w.activityText().equals("Ruta bloqueada")){
                        blocked[i]++;consecutiveBlocked[i]++;maxBlocked[i]=Math.max(maxBlocked[i],consecutiveBlocked[i]);
                    }else consecutiveBlocked[i]=0;
                }
            }
            if(midnight){
                int day=++daysDone[0];served[0]+=l.residentMealsServed();
                h.assertTrue(!runtime.active()&&!l.published(),"Endurance rest closes incidents and offers");
                h.assertTrue(WorkerCycle.inhabitants(level,l).size()==workers.size(),"No additional or missing civil identity");
                int prevId=-1;
                for(var report:state.history){
                    h.assertTrue(report.id()>prevId&&report.end()>=report.start()&&report.hits()<=report.shots(),"Ordered incident history");
                    prevId=report.id();
                }
                LogUtils.getLogger().info("ND_ENDURANCE_DAY day={} ticks={} food={} protein={} substrate={} served={} resident={} missedCurrent={} missedPrevious={} water={} merchant={} workshop={} incidents={} gardenStock={} gardenCargo={} foodFunds={} rawDepot={} rawCargo={} cultureHarvests={}",
                    day,l.activeTicks(),l.rations(),l.protein(),l.ingredients(),l.mealServed(),l.residentMealsServed(),l.residentMealTarget()-l.residentMealsServed(),l.residentMissed(),l.agriculture.drinkingStock(),l.merchantBudget(),l.workshopFunds(),state.incidentId,l.civicGarden.stock(),l.civicGarden.cargo(),l.foodBudget(),l.community.depot(),l.community.cargo(),l.localCulturesHarvested());
                // Verify pause does not import, export, advance deadlines or create new jobs.
                var snapshot=l.save(new net.minecraft.nbt.CompoundTag(),reg);
                for(int i=0;i<100;i++)l.advance(false,false);
                h.assertTrue(snapshot.equals(l.save(new net.minecraft.nbt.CompoundTag(),reg)),"Inactive district preserves exact ledger");
                var loaded=WorkshopLedger.load(snapshot,reg);
                var factionSnapshot=state.save(new net.minecraft.nbt.CompoundTag(),reg);
                var restored=DistrictFactions.State.load(factionSnapshot,reg);
                var after=loaded.save(new net.minecraft.nbt.CompoundTag(),reg);
                for(String key:java.util.List.of("ActiveTicks","FoodBudget","Rations","FoodProduction","Agriculture","CommunitySupply","CivicGarden","MerchantBudget","MerchantKits","WorkshopFunds","Scrap","Electronics","Budget","SewerEcology")){
                    h.assertTrue(java.util.Objects.equals(snapshot.get(key),after.get(key)),"Endurance persistent field "+key);
                }
                h.assertTrue(restored.identities.equals(state.identities)&&restored.incidentId==state.incidentId
                    &&restored.lastEnd==state.lastEnd&&restored.history.size()==state.history.size(),"Endurance faction save/load");
                if(day<days){
                    ledgers[0]=loaded;states[0]=restored;runtimes[0]=new DistrictFactions(level,restored);
                }else{
                    h.assertTrue(elapsed==3L*WorkshopLedger.DAY&&allAway.size()==workers.size()&&served[0]>0,"Three full food-economy days with actual resident service");
                    h.assertTrue(state.incidentId>=firstIncidents[0],"Incident sequence never resets across save/load");
                    for(var role:WorkerNpc.Role.values()){
                        int i=role.ordinal();
                        LogUtils.getLogger().info("ND_ENDURANCE_NPC role={} samples={} home={} panic={} blocked={} longestBlockedTicks={}",
                            role,samples[0],home[i],panic[i],blocked[i],20*maxBlocked[i]);
                    }
                    workers.forEach(w->w.discard());
                    for(var entity:level.getEntitiesOfClass(dev.cyberspace.game.StreetNpc.class,WorkerCycle.DISTRICT_AREA,w->!w.districtIdentity().isEmpty()))entity.discard();
                    for(int x=0;x<6;x++)for(int z=4;z<8;z++)level.setChunkForced(x,z,false);
                    for(int x=0;x<4;x++)for(int z=2;z<4;z++)level.setChunkForced(x,z,false);
                    LogUtils.getLogger().info("CV_GT_PASS district_endurance_three_days days=3 ticks={} residentMeals={} samples={}",elapsed,served[0],samples[0]);
                    phase[0]=null;h.succeed();
                }
            }
        };
    }

}
