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
    @GameTest(template="lab_flat",timeoutTicks=10000)
    public static void metroSuperblockNative(GameTestHelper h){
        var path=Path.of(System.getProperty("cyberspace.metro.geometry","build/world/district-01-metro-v7.zip"));
        if(!Files.isRegularFile(path)){com.mojang.logging.LogUtils.getLogger().info("ND_METRO_NATIVE_SKIP generated pack absent");h.succeed();return;}
        var level=h.getLevel();
        for(int x=-16;x<=-9;x++)for(int z=-4;z<=-1;z++){level.setChunkForced(x,z,true);level.getChunk(x,z);}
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
            finally{for(int x=-16;x<=-9;x++)for(int z=-4;z<=-1;z++)level.setChunkForced(x,z,false);}
            h.succeed();
        });
    }

    @GameTest(template="lab_flat",timeoutTicks=10000)
    public static void metroEastGateNative(GameTestHelper h){
        var path=Path.of(System.getProperty("cyberspace.metro.geometry","build/world/district-01-metro-v7.zip"));
        if(!Files.isRegularFile(path)){com.mojang.logging.LogUtils.getLogger().info("ND_METRO_NATIVE_SKIP generated pack absent");h.succeed();return;}
        var level=h.getLevel();
        for(int x=12;x<=19;x++)for(int z=0;z<=3;z++){level.setChunkForced(x,z,true);level.getChunk(x,z);}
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
            finally{for(int x=12;x<=19;x++)for(int z=0;z<=3;z++)level.setChunkForced(x,z,false);}
            h.succeed();
        });
    }
}
