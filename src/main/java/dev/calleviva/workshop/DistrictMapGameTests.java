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
    @GameTest(template="lab_flat",timeoutTicks=300)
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
        h.assertTrue(level.getBlockState(new BlockPos(4,84,66)).is(Blocks.DEEPSLATE_TILES),"Residential roof");
        LogUtils.getLogger().info("CV_GT_PASS district_map_geometry reachable={}",visited.size());h.succeed();
    }
}
