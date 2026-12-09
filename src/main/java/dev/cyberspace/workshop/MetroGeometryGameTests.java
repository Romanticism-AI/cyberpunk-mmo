package dev.cyberspace.workshop;

import dev.cyberspace.Cyberspace;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipFile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class MetroGeometryGameTests {
    // Native tests share authored absolute locations. Keep overlapping fixture tickets
    // until the final test using that chunk finishes; never clear a pre-existing ticket.
    private record Lease(int refs,boolean owned){}
    private static final java.util.Map<net.minecraft.server.level.ServerLevel,java.util.Map<Long,Lease>> leases=new java.util.WeakHashMap<>();
    private static void hold(net.minecraft.server.level.ServerLevel level,int x,int z){
        var map=leases.computeIfAbsent(level,k->new java.util.HashMap<>());
        long key=net.minecraft.world.level.ChunkPos.asLong(x,z);
        var lease=map.get(key);
        if(lease==null)map.put(key,new Lease(1,level.setChunkForced(x,z,true)));
        else map.put(key,new Lease(lease.refs()+1,lease.owned()));
        level.getChunk(x,z);
    }
    private static void release(net.minecraft.server.level.ServerLevel level,int x,int z){
        var map=leases.get(level);if(map==null)return;
        long key=net.minecraft.world.level.ChunkPos.asLong(x,z);var lease=map.get(key);
        if(lease==null)throw new IllegalStateException("Unbalanced native chunk fixture");
        if(lease.refs()>1){map.put(key,new Lease(lease.refs()-1,lease.owned()));return;}
        map.remove(key);if(lease.owned())level.setChunkForced(x,z,false);if(map.isEmpty())leases.remove(level);
    }

    @GameTest(template="lab_flat",timeoutTicks=10000)
    public static void metroSuperblockNative(GameTestHelper h){
        var path=Path.of(System.getProperty("cyberspace.metro.geometry","build/world/district-01-metro-v7.zip"));
        if(!Files.isRegularFile(path)){com.mojang.logging.LogUtils.getLogger().info("ND_METRO_NATIVE_SKIP generated pack absent");h.succeed();return;}
        var level=h.getLevel();
        for(int x=-16;x<=-9;x++)for(int z=-4;z<=-1;z++){hold(level,x,z);}
        h.runAfterDelay(40,()->{
            try(var zip=new ZipFile(path.toFile())){
                var entry=zip.getEntry("data/cyberspace_metro/function/build/t04_03.mcfunction");
                h.assertTrue(entry!=null,"Megabuilding geometry entry");
                var src=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(-160,65,-32)).withPermission(4).withSuppressedOutput();
                String content=new String(zip.getInputStream(entry).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8)+"\n"+new String(zip.getInputStream(zip.getEntry("data/cyberspace_metro/function/build/t03_03.mcfunction")).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
                for(String line:content.split("\\R")){
                    if(line.isBlank()||line.startsWith("#")||line.startsWith("scoreboard"))continue;
                    var parse=level.getServer().getCommands().getDispatcher().parse(line,src);
                    h.assertTrue(!parse.getReader().canRead(),"Invalid V8 map command: "+line);
                    level.getServer().getCommands().performPrefixedCommand(src,line);
                }
                for(int id=21;id<=44;id++){
                    var u=HousingService.unit(id);h.assertTrue(HousingService.allocatable(level,u)&&DistrictMap.walkable(level,u.entrance()),"Native apartment "+id);
                }
                h.assertTrue(DistrictMap.walkable(level,MetroLife.SPAWN)&&MetroLife.fixture(level,MetroLife.FOOD)&&MetroLife.fixture(level,MetroLife.ARMORY),"Native arrival and services");
                for(int y=65;y<100;y++)for(var pos:new BlockPos[]{new BlockPos(-164,y,-39),new BlockPos(-156,y,-25)})
                    h.assertTrue(level.getBlockState(pos).is(Blocks.LADDER),"Continuous physical shaft "+pos);
                h.assertTrue(MetroPassage.validate(level)==null,"Native passage under the divider");
                com.mojang.logging.LogUtils.getLogger().info("ND_METRO_NATIVE_PASS apartments=24 shafts=2 underpass=1");
            }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
            finally{for(int x=-16;x<=-9;x++)for(int z=-4;z<=-1;z++)release(level,x,z);}
            h.succeed();
        });
    }

    @GameTest(template="lab_flat",timeoutTicks=10000)
    public static void metroEastGateNative(GameTestHelper h){
        var path=Path.of(System.getProperty("cyberspace.metro.geometry","build/world/district-01-metro-v7.zip"));
        if(!Files.isRegularFile(path)){com.mojang.logging.LogUtils.getLogger().info("ND_METRO_NATIVE_SKIP generated pack absent");h.succeed();return;}
        var level=h.getLevel();
        for(int x=12;x<=19;x++)for(int z=0;z<=3;z++){hold(level,x,z);}
        h.runAfterDelay(40,()->{
            try(var zip=new ZipFile(path.toFile())){
                var src=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(242,65,34)).withPermission(4).withSuppressedOutput();
                for(String tile:new String[]{"t10_04","t11_04"}){
                    var entry=zip.getEntry("data/cyberspace_metro/function/build/"+tile+".mcfunction");
                    h.assertTrue(entry!=null,"East gate geometry entry");
                    var content=new String(zip.getInputStream(entry).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
                    for(String line:content.split("\\R")){
                        if(line.isBlank()||line.startsWith("#")||line.startsWith("scoreboard"))continue;
                        var parse=level.getServer().getCommands().getDispatcher().parse(line,src);
                        h.assertTrue(!parse.getReader().canRead(),"Invalid east gate map command: "+line);
                        level.getServer().getCommands().performPrefixedCommand(src,line);
                    }
                }
                h.assertTrue(MetroPassage.validateEast(level,false)==null&&MetroLife.fixture(level,MetroCollective.TERMINAL),"Physical closed passage and relay console");
                h.assertTrue(MetroPassage.reconcile(level,MetroCollective.PER_SECTION)&&MetroPassage.validateEast(level,1)==null,"Only first section cleared and reinforced");
                h.assertTrue(MetroPassage.reconcile(level,MetroCollective.PACKAGES)&&MetroPassage.validateEast(level,true)==null&&MetroPassage.reconcile(level,MetroCollective.PACKAGES),"All four physical sections clear idempotently");
                com.mojang.logging.LogUtils.getLogger().info("ND_METRO_EAST_NATIVE_PASS closed=1 opened=1");
            }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
            finally{for(int x=12;x<=19;x++)for(int z=0;z<=3;z++)release(level,x,z);}
            h.succeed();
        });
    }

    @GameTest(template="lab_flat",timeoutTicks=10000)
    public static void metroCapitalNative(GameTestHelper h){
        var path=Path.of(System.getProperty("cyberspace.metro.geometry","build/world/district-01-metro-v7.zip"));
        if(!Files.isRegularFile(path)){com.mojang.logging.LogUtils.getLogger().info("ND_METRO_NATIVE_SKIP generated pack absent");h.succeed();return;}
        var level=h.getLevel();var chunks=new java.util.ArrayList<net.minecraft.world.level.ChunkPos>();
        for(int[] origin:new int[][]{{-20,24},{20,-8},{28,4},{-20,-12}})for(int dx=0;dx<4;dx++)for(int dz=0;dz<4;dz++){
            var c=new net.minecraft.world.level.ChunkPos(origin[0]+dx,origin[1]+dz);chunks.add(c);hold(level,c.x,c.z);
        }
        h.runAfterDelay(40,()->{
            try(var zip=new ZipFile(path.toFile())){
                var src=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(-288,65,416)).withPermission(4).withSuppressedOutput();
                for(String tile:new String[]{"t02_10","t12_02","t14_05","t02_01"}){
                    var entry=zip.getEntry("data/cyberspace_metro/function/build/"+tile+".mcfunction");h.assertTrue(entry!=null,"Capital/clinic map tile "+tile);
                    var content=new String(zip.getInputStream(entry).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
                    for(String line:content.split("\\R")){
                        if(line.isBlank()||line.startsWith("#")||line.startsWith("scoreboard"))continue;
                        var parsed=level.getServer().getCommands().getDispatcher().parse(line,src);h.assertTrue(!parsed.getReader().canRead(),"Invalid capital geometry command: "+line);
                        level.getServer().getCommands().performPrefixedCommand(src,line);
                    }
                }
                for(int i=0;i<24;i++)h.assertTrue(MetroCapital.intact(level,i)&&DistrictMap.walkable(level,MetroCapital.marker(i).north()),"Native finite frame "+i);
                h.assertTrue(level.getBlockState(MetroLife.CLINIC_BENCH).is(Blocks.SMITHING_TABLE)&&MetroLife.fixture(level,MetroLife.CLINIC_DESK)&&DistrictMap.walkable(level,MetroLife.CLINIC_BENCH.south()),"Native satellite clinic");
                var tag=new net.minecraft.nbt.CompoundTag();tag.putInt("Schema",3);tag.putInt("Grants",MetroCollective.PACKAGE_COST);
                var rows=new net.minecraft.nbt.ListTag();var row=new net.minecraft.nbt.CompoundTag();row.putInt("Frame",0);row.putUUID("Supplier",java.util.UUID.randomUUID());row.putString("Phase","STORED");rows.add(row);tag.put("Lots",rows);
                var project=new MetroCollective();project.load(tag);MetroCapital.reconcile(level,project);MetroCapital.reconcile(level,project);
                h.assertTrue(MetroCapital.metal(0).stream().allMatch(p->level.getBlockState(p).isAir())&&MetroCapital.intact(level,1)&&MetroLife.fixture(level,MetroCapital.marker(0)),"Only certified finite structure is dismantled");
                com.mojang.logging.LogUtils.getLogger().info("ND_METRO_CAPITAL_NATIVE_PASS frames=24 clinic=1 irreversible=1");
            }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
            finally{for(var c:chunks)release(level,c.x,c.z);}
            h.succeed();
        });
    }

    @GameTest(template="lab_flat",timeoutTicks=10000)
    public static void metroCourtyardNative(GameTestHelper h){
        var path=Path.of(System.getProperty("cyberspace.metro.geometry","build/world/district-01-metro-v7.zip"));
        if(!Files.isRegularFile(path)){com.mojang.logging.LogUtils.getLogger().info("ND_METRO_NATIVE_SKIP generated pack absent");h.succeed();return;}
        var level=h.getLevel();
        for(int x=-8;x<=-5;x++)for(int z=-8;z<=-5;z++){hold(level,x,z);}
        h.runAfterDelay(40,()->{
            try(var zip=new ZipFile(path.toFile())){
                var entry=zip.getEntry("data/cyberspace_metro/function/build/t05_02.mcfunction");
                h.assertTrue(entry!=null,"Courtyard tile present");
                var src=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(-96,65,-96)).withPermission(4).withSuppressedOutput();
                for(String line:new String(zip.getInputStream(entry).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).split("\\R")){
                    if(line.isBlank()||line.startsWith("#")||line.startsWith("scoreboard"))continue;
                    var parse=level.getServer().getCommands().getDispatcher().parse(line,src);h.assertTrue(!parse.getReader().canRead(),"Invalid courtyard command "+line);
                    level.getServer().getCommands().performPrefixedCommand(src,line);
                }
                for(int id=53;id<=60;id++){var u=HousingService.unit(id);h.assertTrue(HousingService.allocatable(level,u)&&DistrictMap.walkable(level,u.entrance()),"Native courtyard apartment "+id);}
                for(int i=0;i<5;i++){h.assertTrue(level.getBlockState(new BlockPos(-119,65+i,-102+i)).is(Blocks.POLISHED_ANDESITE_STAIRS),"First flight");h.assertTrue(level.getBlockState(new BlockPos(-114,70+i,-98-i)).is(Blocks.POLISHED_ANDESITE_STAIRS),"Second flight");}
                h.assertTrue(level.getBlockState(new BlockPos(-96,80,-96)).isAir()&&MetroLife.fixture(level,MetroLife.DESKS.get(3)),"Open courtyard and administration");
                com.mojang.logging.LogUtils.getLogger().info("ND_METRO_COURTYARD_NATIVE_PASS apartments=8 stairs=2");
            }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
            finally{for(int x=-8;x<=-5;x++)for(int z=-8;z<=-5;z++)release(level,x,z);}
            h.succeed();
        });
    }

    @GameTest(template="lab_flat",timeoutTicks=10000)
    public static void metroGalleryNative(GameTestHelper h){
        var path=Path.of(System.getProperty("cyberspace.metro.geometry","build/world/district-01-metro-v7.zip"));
        h.assertTrue(Files.isRegularFile(path),"Generated metro pack required");
        var level=h.getLevel();
        for(int x=4;x<=7;x++)for(int z=-12;z<=-9;z++){hold(level,x,z);}
        h.runAfterDelay(40,()->{
            try(var zip=new ZipFile(path.toFile())){
                var entry=zip.getEntry("data/cyberspace_metro/function/build/t08_01.mcfunction");
                h.assertTrue(entry!=null,"Gallery tile present");
                var src=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(79,65,-166)).withPermission(4).withSuppressedOutput();
                for(String line:new String(zip.getInputStream(entry).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).split("\\R")){
                    if(line.isBlank()||line.startsWith("#")||line.startsWith("scoreboard"))continue;
                    var parse=level.getServer().getCommands().getDispatcher().parse(line,src);h.assertTrue(!parse.getReader().canRead(),"Invalid gallery command "+line);
                    level.getServer().getCommands().performPrefixedCommand(src,line);
                }
                h.assertTrue(MetroMicrozones.validate(level,false)==null&&!MetroMicrozones.reconcile(level,false),"Closed shutter and both terminals");
                h.assertTrue(!DistrictMap.walkable(level,new BlockPos(79,65,-169)),"Physical barrier");
                h.assertTrue(MetroMicrozones.reconcile(level,true)&&MetroMicrozones.validate(level,true)==null&&MetroMicrozones.reconcile(level,true),"Irreversible, idempotent physical opening");
                h.assertTrue(DistrictMap.walkable(level,new BlockPos(79,65,-169))&&level.getBlockState(new BlockPos(79,69,-169)).is(Blocks.WAXED_CUT_COPPER),"Only shutter removed; roof remains");
                for(var e:MetroLife.EMPLOYEES)if(e.key().startsWith("GALLERY_"))h.assertTrue(DistrictMap.walkable(level,e.station())&&DistrictMap.walkable(level,e.rest()),"Gallery NPC navigation endpoints");
                com.mojang.logging.LogUtils.getLogger().info("ND_METRO_GALLERY_NATIVE_PASS closed=1 opened=1");
            }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
            finally{for(int x=4;x<=7;x++)for(int z=-12;z<=-9;z++)release(level,x,z);}
            h.succeed();
        });
    }

    @GameTest(template="lab_flat",timeoutTicks=10000)
    public static void metroSortingNative(GameTestHelper h){
        var path=Path.of(System.getProperty("cyberspace.metro.geometry","build/world/district-01-metro-v7.zip"));
        h.assertTrue(Files.isRegularFile(path),"Generated metro pack required");
        var level=h.getLevel();
        for(int x=-24;x<=-21;x++)for(int z=20;z<=23;z++){hold(level,x,z);}
        h.runAfterDelay(40,()->{
            try(var zip=new ZipFile(path.toFile())){
                var entry=zip.getEntry("data/cyberspace_metro/function/build/t01_09.mcfunction");
                h.assertTrue(entry!=null,"Sorting chamber tile present");
                var src=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(-367,65,351)).withPermission(4).withSuppressedOutput();
                for(String line:new String(zip.getInputStream(entry).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).split("\\R")){
                    if(line.isBlank()||line.startsWith("#")||line.startsWith("scoreboard"))continue;
                    var parse=level.getServer().getCommands().getDispatcher().parse(line,src);h.assertTrue(!parse.getReader().canRead(),"Invalid sorting chamber command "+line);
                    level.getServer().getCommands().performPrefixedCommand(src,line);
                }
                h.assertTrue(MetroSorting.validate(level,false)==null&&!MetroSorting.reconcile(level,false),"Closed shutter and both terminals");
                h.assertTrue(!DistrictMap.walkable(level,new BlockPos(-367,65,348)),"Physical barrier");
                h.assertTrue(MetroLocalRoutes.route(level,MetroSorting.DESK.south(),MetroSorting.BENCH.south()).isEmpty(),"Worker navigation cannot enter sealed hall");
                h.assertTrue(MetroSorting.reconcile(level,true)&&MetroSorting.validate(level,true)==null&&MetroSorting.reconcile(level,true),"Irreversible, idempotent physical opening");
                h.assertTrue(DistrictMap.walkable(level,new BlockPos(-367,65,348))&&level.getBlockState(new BlockPos(-367,70,348)).is(Blocks.WAXED_WEATHERED_CUT_COPPER),"Only shutter removed; roof remains");
                var route=MetroLocalRoutes.route(level,MetroSorting.DESK.south(),MetroSorting.BENCH.south());h.assertTrue(!route.isEmpty()&&route.stream().anyMatch(p->p.getZ()==348&&p.getX()>=-368&&p.getX()<=-366),"Actual local path passes through the opened shutter");
                for(var e:MetroLife.EMPLOYEES)if(e.key().startsWith("SORTING_"))h.assertTrue(DistrictMap.walkable(level,e.station())&&DistrictMap.walkable(level,e.rest()),"Sorting chamber NPC navigation endpoints");
                com.mojang.logging.LogUtils.getLogger().info("ND_METRO_SORTING_NATIVE_PASS closed=1 opened=1");
            }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
            finally{for(int x=-24;x<=-21;x++)for(int z=20;z<=23;z++)release(level,x,z);}
            h.succeed();
        });
    }

    @GameTest(template="lab_flat",timeoutTicks=10000)
    public static void metroCalderasFoodNative(GameTestHelper h){
        var path=Path.of(System.getProperty("cyberspace.metro.geometry","build/world/district-01-metro-v7.zip"));
        h.assertTrue(Files.isRegularFile(path),"Generated metro pack required");
        var level=h.getLevel();
        for(int x=-24;x<=-21;x++)for(int z=4;z<=7;z++){hold(level,x,z);}
        h.runAfterDelay(40,()->{
            try(var zip=new ZipFile(path.toFile())){
                var entry=zip.getEntry("data/cyberspace_metro/function/build/t01_05.mcfunction");
                h.assertTrue(entry!=null,"Calderas tile present");
                var src=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(-369,65,110)).withPermission(4).withSuppressedOutput();
                for(String line:new String(zip.getInputStream(entry).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).split("\\R")){
                    if(line.isBlank()||line.startsWith("#")||line.startsWith("scoreboard"))continue;
                    var parse=level.getServer().getCommands().getDispatcher().parse(line,src);h.assertTrue(!parse.getReader().canRead(),"Invalid Calderas command "+line);
                    level.getServer().getCommands().performPrefixedCommand(src,line);
                }
                var terminal=MetroMeals.Route.CALDERAS.terminal;
                h.assertTrue(MetroLife.fixture(level,terminal)&&DistrictMap.walkable(level,terminal.south()),"Real stall, accessible customer and break position");
                h.assertTrue(level.getBlockState(new BlockPos(-374,66,106)).is(Blocks.WAXED_CUT_COPPER)&&level.getBlockState(new BlockPos(-369,70,110)).is(Blocks.DARK_OAK_PLANKS),"Food counter and covered public hall");
                var e=MetroLife.EMPLOYEES.stream().filter(n->n.key().equals("CAL_MEALS")).findFirst().orElseThrow();
                h.assertTrue(DistrictMap.walkable(level,e.station())&&DistrictMap.walkable(level,e.rest()),"Luma service route");
                for(String key:new String[]{"CAL_TRADE","CAL_PORTER","CIV_CAL"}){var worker=MetroLife.EMPLOYEES.stream().filter(n->n.key().equals(key)).findFirst().orElseThrow();var route=MetroLocalRoutes.route(level,worker.station(),terminal.south());h.assertTrue(!route.isEmpty()&&route.getFirst().equals(worker.station())&&route.getLast().equals(terminal.south()),"Loaded physical walking route to meal seat: "+key);}
                var social=MetroPopulation.byKey("CIV_CAL").social();h.assertTrue(!MetroLocalRoutes.route(level,social,terminal.south()).isEmpty(),"Bastian can reach meal from social stop");
                com.mojang.logging.LogUtils.getLogger().info("ND_METRO_CALDERAS_NATIVE_PASS stall=1 public=1");
            }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
            finally{for(int x=-24;x<=-21;x++)for(int z=4;z<=7;z++)release(level,x,z);}
            h.succeed();
        });
    }

    @GameTest(template="lab_flat",timeoutTicks=10000)
    public static void metroSubstationNative(GameTestHelper h){
        var path=Path.of(System.getProperty("cyberspace.metro.geometry","build/world/district-01-metro-v7.zip"));
        h.assertTrue(Files.isRegularFile(path),"Generated metro pack required");
        var level=h.getLevel();
        for(int x=24;x<=27;x++)for(int z=-12;z<=-9;z++){hold(level,x,z);}
        h.runAfterDelay(40,()->{
            try(var zip=new ZipFile(path.toFile())){
                var entry=zip.getEntry("data/cyberspace_metro/function/build/t13_01.mcfunction");
                h.assertTrue(entry!=null,"Substation tile present");
                var src=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(401,65,-161)).withPermission(4).withSuppressedOutput();
                for(String line:new String(zip.getInputStream(entry).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).split("\\R")){
                    if(line.isBlank()||line.startsWith("#")||line.startsWith("scoreboard"))continue;
                    var parse=level.getServer().getCommands().getDispatcher().parse(line,src);h.assertTrue(!parse.getReader().canRead(),"Invalid substation command "+line);level.getServer().getCommands().performPrefixedCommand(src,line);
                }
                h.assertTrue(MetroSubstation.validate(level,false)==null&&!MetroSubstation.reconcile(level,false),"Closed facility with intact indicators");
                h.assertTrue(MetroLocalRoutes.route(level,MetroSubstation.DESK.south(),MetroSubstation.BENCH.south()).isEmpty(),"No route into sealed hall");
                h.assertTrue(MetroSubstation.reconcile(level,true)&&MetroSubstation.validate(level,true)==null,"Real shutter and indicator transition");
                var route=MetroLocalRoutes.route(level,MetroSubstation.DESK.south(),MetroSubstation.BENCH.south());
                h.assertTrue(!route.isEmpty()&&route.stream().anyMatch(p->p.getZ()==-165&&p.getX()>=400&&p.getX()<=402),"Route enters through commissioned shutter");
                h.assertTrue(level.getBlockState(new BlockPos(401,70,-165)).is(Blocks.POLISHED_BLACKSTONE),"Roof remains intact");
                h.assertTrue(MetroSubstation.reconcile(level,true,false)&&DistrictMap.walkable(level,new BlockPos(401,65,-165))&&MetroSubstation.indicators().stream().allMatch(p->level.getBlockState(p).is(Blocks.REDSTONE_LAMP)),"Worn station goes dark but keeps public entrance open");
                h.assertTrue(MetroSubstation.reconcile(level,true,true)&&MetroSubstation.validate(level,true)==null,"Recalibration restores indicators without rebuilding structure");
                for(var e:MetroLife.EMPLOYEES)if(e.key().startsWith("SUBSTATION_"))h.assertTrue(DistrictMap.walkable(level,e.station())&&DistrictMap.walkable(level,e.rest()),"Substation worker destinations");
                com.mojang.logging.LogUtils.getLogger().info("ND_METRO_SUBSTATION_NATIVE_PASS closed=1 opened=1 lights=3");
            }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
            finally{for(int x=24;x<=27;x++)for(int z=-12;z<=-9;z++)release(level,x,z);}
            h.succeed();
        });
    }

    @GameTest(template="lab_flat",timeoutTicks=10000)
    public static void metroTriageNative(GameTestHelper h){
        var path=Path.of(System.getProperty("cyberspace.metro.geometry","build/world/district-01-metro-v7.zip"));
        h.assertTrue(Files.isRegularFile(path),"Generated metro pack required");var level=h.getLevel();
        for(int x=-20;x<=-17;x++)for(int z=-8;z<=-5;z++){hold(level,x,z);}
        h.runAfterDelay(40,()->{
            try(var zip=new ZipFile(path.toFile())){
                var entry=zip.getEntry("data/cyberspace_metro/function/build/t02_02.mcfunction");
                h.assertTrue(entry!=null,"Triage ward tile present");
                var src=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(-301,65,-98)).withPermission(4).withSuppressedOutput();
                for(String line:new String(zip.getInputStream(entry).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).split("\\R")){
                    if(line.isBlank()||line.startsWith("#")||line.startsWith("scoreboard"))continue;
                    var parse=level.getServer().getCommands().getDispatcher().parse(line,src);h.assertTrue(!parse.getReader().canRead(),"Invalid triage command "+line);level.getServer().getCommands().performPrefixedCommand(src,line);
                }
                h.assertTrue(MetroTriage.validate(level,false)==null&&!MetroTriage.reconcile(level,false),"Ward shutter and two fixtures");
                h.assertTrue(MetroLocalRoutes.route(level,MetroTriage.DESK.south(),MetroTriage.BENCH.south()).isEmpty(),"No entry before rehabilitation");
                h.assertTrue(MetroTriage.reconcile(level,true)&&MetroTriage.validate(level,true)==null,"Actual permanent opening");
                var route=MetroLocalRoutes.route(level,MetroTriage.DESK.south(),MetroTriage.BENCH.south());h.assertTrue(!route.isEmpty()&&route.stream().anyMatch(p->p.getZ()==-101&&p.getX()>=-302&&p.getX()<=-300),"Physical path through open shutter");
                for(var e:MetroLife.EMPLOYEES)if(e.key().startsWith("TRIAGE_"))h.assertTrue(DistrictMap.walkable(level,e.station())&&DistrictMap.walkable(level,e.rest()),"Triage worker endpoints");
                h.assertTrue(!MetroLocalRoutes.route(level,new BlockPos(-279,65,-92),new BlockPos(-273,65,-80)).isEmpty(),"Nerea walks to the public shelter");
                h.assertTrue(level.getBlockState(new BlockPos(-301,69,-101)).is(Blocks.GRAY_CONCRETE),"Ward roof untouched");
                com.mojang.logging.LogUtils.getLogger().info("ND_METRO_TRIAGE_NATIVE_PASS closed=1 opened=1 shelter=1");
            }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
            finally{for(int x=-20;x<=-17;x++)for(int z=-8;z<=-5;z++)release(level,x,z);}
            h.succeed();
        });
    }

    @GameTest(template="lab_flat",timeoutTicks=10000)
    public static void metroCustomsNative(GameTestHelper h){
        var path=Path.of(System.getProperty("cyberspace.metro.geometry","build/world/district-01-metro-v7.zip"));
        h.assertTrue(Files.isRegularFile(path),"Generated metro pack required");var level=h.getLevel();
        for(int x=32;x<=35;x++)for(int z=0;z<=3;z++){hold(level,x,z);}
        h.runAfterDelay(40,()->{
            try(var zip=new ZipFile(path.toFile())){
                var entry=zip.getEntry("data/cyberspace_metro/function/build/t15_04.mcfunction");
                h.assertTrue(entry!=null,"Bonded warehouse tile present");
                var src=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(527,65,28)).withPermission(4).withSuppressedOutput();
                for(String line:new String(zip.getInputStream(entry).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).split("\\R")){
                    if(line.isBlank()||line.startsWith("#")||line.startsWith("scoreboard"))continue;
                    var parse=level.getServer().getCommands().getDispatcher().parse(line,src);h.assertTrue(!parse.getReader().canRead(),"Invalid customs command "+line);level.getServer().getCommands().performPrefixedCommand(src,line);
                }
                h.assertTrue(MetroCustoms.validate(level,false)==null&&!MetroCustoms.reconcile(level,false),"Closed depot, staffed terminals");
                h.assertTrue(MetroLocalRoutes.route(level,MetroCustoms.DESK.south(),MetroCustoms.STORE.south()).isEmpty(),"No path before opening");
                h.assertTrue(MetroCustoms.reconcile(level,true)&&MetroCustoms.validate(level,true)==null,"Actual shutter opens");
                var route=MetroLocalRoutes.route(level,MetroCustoms.DESK.south(),MetroCustoms.STORE.south());h.assertTrue(!route.isEmpty()&&route.stream().anyMatch(p->p.getZ()==25&&p.getX()>=526&&p.getX()<=528),"Actual path through opened gate");
                for(var e:MetroLife.EMPLOYEES)if(e.key().startsWith("CUSTOMS_"))h.assertTrue(DistrictMap.walkable(level,e.station())&&DistrictMap.walkable(level,e.rest()),"Customs worker endpoints");
                for(int x=527;x<=535;x++)h.assertTrue(DistrictMap.walkable(level,new BlockPos(x,65,29)),"Patrol street");
                h.assertTrue(level.getBlockState(new BlockPos(575,65,29)).is(Blocks.GRAY_CONCRETE),"Exterior district wall remains closed");
                com.mojang.logging.LogUtils.getLogger().info("ND_METRO_CUSTOMS_NATIVE_PASS closed=1 opened=1 perimeter=1");
            }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
            finally{for(int x=32;x<=35;x++)for(int z=0;z<=3;z++)release(level,x,z);}
            h.succeed();
        });
    }

    @GameTest(template="lab_flat",timeoutTicks=10000)
    public static void metroWalkwayNative(GameTestHelper h){
        var path=Path.of(System.getProperty("cyberspace.metro.geometry","build/world/district-01-metro-v7.zip"));
        h.assertTrue(Files.isRegularFile(path),"Generated metro pack required");var level=h.getLevel();
        for(int x=-9;x<=-4;x++)for(int z=-5;z<=0;z++){hold(level,x,z);}
        h.runAfterDelay(40,()->{
            try(var zip=new ZipFile(path.toFile())){
                var entry=zip.getEntry("data/cyberspace_metro/function/build/t05_03.mcfunction");
                h.assertTrue(entry!=null,"Patios de Turno tile present");
                var src=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(-114,65,-47)).withPermission(4).withSuppressedOutput();
                for(String line:new String(zip.getInputStream(entry).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).split("\\R")){
                    if(line.isBlank()||line.startsWith("#")||line.startsWith("scoreboard"))continue;
                    var parse=level.getServer().getCommands().getDispatcher().parse(line,src);h.assertTrue(!parse.getReader().canRead(),"Invalid walkway command "+line);level.getServer().getCommands().performPrefixedCommand(src,line);
                }
                h.assertTrue(MetroWalkway.validate(level,0)==null,"Both physical shutters intact");
                var marker=new BlockPos(-119,65,-60);
                h.assertTrue(MetroWayfinding.set(level,marker,"PASAJE SERVICIO","OBRA VECINAL","FIRMAS 2/2","TRAMOS 0/2")&&!MetroWayfinding.set(level,marker,"PASAJE SERVICIO","OBRA VECINAL","FIRMAS 2/2","TRAMOS 0/2"),"Physical sign changes once, unchanged text is not rewritten");
                var before=MetroLocalRoutes.route(level,MetroWalkway.ENTRY,MetroWalkway.EXIT);h.assertTrue(!before.isEmpty(),"Original pedestrian route remains accessible");
                MetroWalkway.reconcile(level,1);h.assertTrue(MetroWalkway.validate(level,1)==null,"Only northern closure repaired");
                var partial=MetroLocalRoutes.route(level,MetroWalkway.ENTRY,MetroWalkway.EXIT);
                MetroWalkway.reconcile(level,2);h.assertTrue(MetroWalkway.validate(level,2)==null,"Both closures repaired");
                h.assertTrue(MetroWayfinding.set(level,marker,"PASAJE SERVICIO","PASO ABIERTO","FIRMAS 2/2","TRAMOS 2/2")&&level.getBlockEntity(marker) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign&&sign.getFrontText().getMessage(1,false).getString().equals("PASO ABIERTO"),"Street signage updates to the real opened state");
                var after=MetroLocalRoutes.route(level,MetroWalkway.ENTRY,MetroWalkway.EXIT);
                h.assertTrue(!partial.isEmpty()&&!after.isEmpty()&&after.size()==43&&before.size()-after.size()>=12&&partial.size()>after.size(),"Measured shorter real route through both shutters");
                h.assertTrue(level.getBlockState(new BlockPos(-114,85,-49)).is(Blocks.DEEPSLATE_TILES),"Public building roof remains intact");
                for(var e:MetroLife.EMPLOYEES)if(e.key().startsWith("WALKWAY_"))h.assertTrue(DistrictMap.walkable(level,e.station())&&DistrictMap.walkable(level,e.rest()),"Maintenance staff endpoints");
                com.mojang.logging.LogUtils.getLogger().info("ND_METRO_WALKWAY_NATIVE_PASS before={} partial={} after={}",before.size()-1,partial.size()-1,after.size()-1);
            }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
            finally{for(int x=-9;x<=-4;x++)for(int z=-5;z<=0;z++)release(level,x,z);}
            h.succeed();
        });
    }

    @GameTest(template="lab_flat",timeoutTicks=10000)
    public static void metroNightStallNative(GameTestHelper h){
        var path=Path.of(System.getProperty("cyberspace.metro.geometry","build/world/district-01-metro-v7.zip"));
        h.assertTrue(Files.isRegularFile(path),"Generated metro pack required");var level=h.getLevel();
        for(int x=-16;x<=-13;x++)for(int z=-4;z<=-1;z++){hold(level,x,z);}
        h.runAfterDelay(40,()->{
            try(var zip=new ZipFile(path.toFile())){
                var entry=zip.getEntry("data/cyberspace_metro/function/build/t03_03.mcfunction");
                h.assertTrue(entry!=null,"Pasaje del Humo tile present");
                var src=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(-242,65,-13)).withPermission(4).withSuppressedOutput();
                for(String line:new String(zip.getInputStream(entry).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).split("\\R")){
                    if(line.isBlank()||line.startsWith("#")||line.startsWith("scoreboard"))continue;
                    var parse=level.getServer().getCommands().getDispatcher().parse(line,src);h.assertTrue(!parse.getReader().canRead(),"Invalid smoke passage command "+line);level.getServer().getCommands().performPrefixedCommand(src,line);
                }
                var desk=MetroNightExchange.DESK;
                h.assertTrue(MetroLife.fixture(level,desk)&&DistrictMap.walkable(level,desk.south())&&level.getBlockState(new BlockPos(-242,70,-13)).is(Blocks.WAXED_WEATHERED_CUT_COPPER),"Real sheltered stall and visitor cell");
                h.assertTrue(!MetroLocalRoutes.route(level,new BlockPos(-224,65,-32),desk.south()).isEmpty(),"Public route reaches stall without teleport or hidden barrier");
                for(var e:MetroLife.EMPLOYEES)if(e.key().startsWith("NIGHT_"))h.assertTrue(!MetroLocalRoutes.route(level,e.station(),e.rest()).isEmpty(),"Night workers have real walking route");
                h.assertTrue(!MetroLocalRoutes.route(level,new BlockPos(-235,65,-12),new BlockPos(-238,65,-7)).isEmpty(),"Social courtyard route");
                com.mojang.logging.LogUtils.getLogger().info("ND_METRO_NIGHT_NATIVE_PASS shelter=1 public=1 routines=1");
            }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
            finally{for(int x=-16;x<=-13;x++)for(int z=-4;z<=-1;z++)release(level,x,z);}
            h.succeed();
        });
    }

    @GameTest(template="lab_flat",timeoutTicks=10000)
    public static void metroPlayerMarketNative(GameTestHelper h){
        var path=Path.of(System.getProperty("cyberspace.metro.geometry","build/world/district-01-metro-v7.zip"));
        h.assertTrue(Files.isRegularFile(path),"Generated metro pack required");var level=h.getLevel();
        for(int x=-24;x<=-21;x++)for(int z=8;z<=11;z++){hold(level,x,z);}
        h.runAfterDelay(40,()->{
            try(var zip=new ZipFile(path.toFile())){
                var entry=zip.getEntry("data/cyberspace_metro/function/build/t01_06.mcfunction");
                h.assertTrue(entry!=null,"Player market tile present");
                var src=level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(-366,65,150)).withPermission(4).withSuppressedOutput();
                for(String line:new String(zip.getInputStream(entry).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).split("\\R")){
                    if(line.isBlank()||line.startsWith("#")||line.startsWith("scoreboard"))continue;
                    var parse=level.getServer().getCommands().getDispatcher().parse(line,src);h.assertTrue(!parse.getReader().canRead(),"Invalid market command "+line);level.getServer().getCommands().performPrefixedCommand(src,line);
                }
                h.assertTrue(MetroLife.fixture(level,MetroPlayerMarket.DESK)&&MetroLife.fixture(level,MetroPlayerMarket.PICKUP),"Two real terminals");
                var route=MetroLocalRoutes.route(level,MetroPlayerMarket.DESK.south(),MetroPlayerMarket.PICKUP.south());
                h.assertTrue(!route.isEmpty()&&route.size()-1>=24&&route.size()-1<=40,"Actual crossing between halls remains open");
                for(var e:MetroLife.EMPLOYEES)if(e.key().startsWith("PLAYER_MARKET_"))h.assertTrue(!MetroLocalRoutes.route(level,e.station(),e.rest()).isEmpty(),"Market staff route");
                h.assertTrue(level.getBlockState(new BlockPos(-366,71,150)).is(Blocks.WAXED_WEATHERED_CUT_COPPER),"Market shelter");
                com.mojang.logging.LogUtils.getLogger().info("ND_METRO_PLAYER_MARKET_NATIVE_PASS crossing={}",route.size()-1);
            }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
            finally{for(int x=-24;x<=-21;x++)for(int z=8;z<=11;z++)release(level,x,z);}
            h.succeed();
        });
    }

    @GameTest(template="lab_flat",timeoutTicks=10000)
    public static void metroIncidentPatrolNative(GameTestHelper h){
        var path=Path.of(System.getProperty("cyberspace.metro.geometry","build/world/district-01-metro-v7.zip"));
        h.assertTrue(Files.isRegularFile(path),"Generated metro pack required");var level=h.getLevel();
        String[] tiles={"t02_09","t14_04","t01_05"};
        int[][] bases={{-20,20},{28,0},{-24,4}};
        for(var base:bases)for(int x=base[0];x<base[0]+4;x++)for(int z=base[1];z<base[1]+4;z++){hold(level,x,z);}
        h.runAfterDelay(40,()->{
            try(var zip=new ZipFile(path.toFile())){
                for(int i=0;i<tiles.length;i++){
                    var site=MetroCrime.Site.values()[i];var entry=zip.getEntry("data/cyberspace_metro/function/build/"+tiles[i]+".mcfunction");
                    h.assertTrue(entry!=null,"Incident district tile "+tiles[i]);
                    var src=level.getServer().createCommandSourceStack().withLevel(level).withPosition(Vec3.atBottomCenterOf(site.pos)).withPermission(4).withSuppressedOutput();
                    for(String line:new String(zip.getInputStream(entry).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).split("\\R")){
                        if(line.isBlank()||line.startsWith("#")||line.startsWith("scoreboard"))continue;
                        var parse=level.getServer().getCommands().getDispatcher().parse(line,src);h.assertTrue(!parse.getReader().canRead(),"Invalid cache tile "+line);level.getServer().getCommands().performPrefixedCommand(src,line);
                    }
                    h.assertTrue(MetroLife.fixture(level,site.pos)&&!MetroLocalRoutes.route(level,MetroIncidents.post(site),MetroIncidents.patrolTarget(site)).isEmpty(),"Actual patrol approach to "+site.name());
                    var sign=MetroIncidents.sign(site);
                    h.assertTrue(MetroWayfinding.set(level,sign,"MILITECH","INSPECCION","FALTAN 1","DEVOLUCION")&&MetroWayfinding.set(level,sign,"MILITECH","DEPOSITO","RECUPERADO","ACCESO PUBLICO"),"Physical incident signage "+site.name());
                }
                com.mojang.logging.LogUtils.getLogger().info("ND_METRO_INCIDENT_NATIVE_PASS sites=3");
            }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
            finally{for(var base:bases)for(int x=base[0];x<base[0]+4;x++)for(int z=base[1];z<base[1]+4;z++)release(level,x,z);}
            h.succeed();
        });
    }
}
