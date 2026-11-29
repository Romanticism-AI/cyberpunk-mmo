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
        LogUtils.getLogger().info("CV_GT_PASS district_map_geometry reachable={}",visited.size());h.succeed();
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

}
