package dev.cyberspace.workshop;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** U02 physical fixtures. No remote crafting, chunk tickets or vanilla crop random ticks. */
public final class AgricultureService {
    static final BlockPos WATER=new BlockPos(72,58,119), FILTER=new BlockPos(74,58,121), LAB=new BlockPos(76,58,119), MILL=new BlockPos(80,58,121);
    static final List<BlockPos> PLOTS=List.of(new BlockPos(86,58,116),new BlockPos(88,58,116),new BlockPos(76,58,121),new BlockPos(78,58,121),new BlockPos(59,65,78));
    static final BlockPos ORGANIC_PROCESSOR=new BlockPos(71,58,118);
    static final BlockPos CIVIC_APPROACH=new BlockPos(59,65,77);
    static boolean civicPresent(ServerLevel l){var p=PLOTS.get(CivicGarden.PLOT);return l.hasChunkAt(p)&&l.getBlockState(p).is(Blocks.COMPOSTER);}
    private AgricultureService(){}
    static List<DistrictMap.Marker> machineMarkers(){return List.of(
        new DistrictMap.Marker(FILTER,Blocks.BLAST_FURNACE,WorkshopContent.PURIFIER_CONTROL.get()),
        new DistrictMap.Marker(FILTER.above(),Blocks.OBSERVER,WorkshopContent.PURIFIER_DISPLAY.get()),
        new DistrictMap.Marker(new BlockPos(72,58,121),Blocks.SMOOTH_QUARTZ,WorkshopContent.PURIFIER_TANK.get()),
        new DistrictMap.Marker(new BlockPos(72,59,121),Blocks.SMOOTH_QUARTZ,WorkshopContent.PURIFIER_TANK.get()),
        new DistrictMap.Marker(new BlockPos(73,58,121),Blocks.SMOOTH_QUARTZ,WorkshopContent.PURIFIER_TANK.get()),
        new DistrictMap.Marker(new BlockPos(73,59,121),Blocks.SMOOTH_QUARTZ,WorkshopContent.PURIFIER_TANK.get()));}
    static boolean machineMarkersPresent(ServerLevel l){return machineMarkers().stream().allMatch(m->l.hasChunkAt(m.pos())&&l.getBlockState(m.pos()).is(m.vanilla()));}
    static boolean evidence(ServerLevel l){
        return l.getBlockState(WATER).is(Blocks.WATER_CAULDRON)||l.getBlockState(FILTER).is(Blocks.BLAST_FURNACE)
            ||l.getBlockState(FILTER).is(WorkshopContent.PURIFIER_CONTROL.get())||l.getBlockState(LAB).is(Blocks.BREWING_STAND)
            ||l.getBlockState(MILL).is(Blocks.STONECUTTER)||PLOTS.subList(0,4).stream().anyMatch(p->l.getBlockState(p).is(Blocks.COMPOSTER));
    }
    static boolean present(ServerLevel l){
        return l.hasChunkAt(WATER)&&l.hasChunkAt(PLOTS.get(1))&&l.getBlockState(WATER).is(Blocks.WATER_CAULDRON)&&(l.getBlockState(FILTER).is(Blocks.BLAST_FURNACE)||l.getBlockState(FILTER).is(WorkshopContent.PURIFIER_CONTROL.get()))&&l.getBlockState(LAB).is(Blocks.BREWING_STAND)&&l.getBlockState(MILL).is(Blocks.STONECUTTER)&&PLOTS.subList(0,4).stream().allMatch(p->l.getBlockState(p).is(Blocks.COMPOSTER));
    }
    static boolean display(net.minecraft.world.level.block.state.BlockState state){return state.is(WorkshopContent.WHEAT_DISPLAY.get())||state.is(WorkshopContent.BEET_DISPLAY.get());}
    private static void renderPlot(ServerLevel level,BlockPos pos,DistrictAgriculture.Plot p,long now){
        var top=pos.above();var old=level.getBlockState(top);
        if(p==null){if(display(old))level.removeBlock(top,false);return;}
        if(!old.isAir()&&!display(old))return;
        int age=DistrictAgriculture.visualAge(p,now);
        var next=(p.crop().beet?WorkshopContent.BEET_DISPLAY.get():WorkshopContent.WHEAT_DISPLAY.get()).defaultBlockState().setValue(CropDisplayBlock.AGE,age);
        if(!old.equals(next))level.setBlockAndUpdate(top,next);
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        if(!l.agriculture.enabled()||l.activeTicks()%100!=0||!present(level))return;
        for(int i=0;i<PLOTS.size();i++){
            if(i==CivicGarden.PLOT&&!civicPresent(level))continue;
            var pos=PLOTS.get(i);var plot=l.agriculture.plot(i);
            if(i<2&&plot!=null&&plot.ready()<=l.activeTicks()&&!plot.raided()&&!level.getEntitiesOfClass(SewerRat.class,new AABB(pos).inflate(2),r->r.isAlive()&&l.sewerEcology.owns(r.getUUID())).isEmpty())l.agriculture.raid(l,i);
            var state=level.getBlockState(pos);
            int age=plot==null?0:plot.ready()<=l.activeTicks()?8:Math.max(1,Math.min(7,8-(int)((plot.ready()-l.activeTicks()+999)/1000)));
            if(state.getValue(ComposterBlock.LEVEL)!=age)level.setBlockAndUpdate(pos,state.setValue(ComposterBlock.LEVEL,age));
            renderPlot(level,pos,plot,l.activeTicks());
        }
    }
    public static void interact(PlayerInteractEvent.RightClickBlock event){
        if(!(event.getLevel() instanceof ServerLevel level)||!(event.getEntity() instanceof ServerPlayer p)||level!=level.getServer().overworld())return;
        var pos=event.getPos();if(pos.equals(FILTER.above())&&level.getBlockState(pos).is(WorkshopContent.PURIFIER_DISPLAY.get()))pos=FILTER;
        if(display(level.getBlockState(pos))&&PLOTS.contains(pos.below()))pos=pos.below();
        int index=PLOTS.indexOf(pos);
        if(index<0&&!pos.equals(WATER)&&!pos.equals(FILTER)&&!pos.equals(LAB)&&!pos.equals(MILL)&&!pos.equals(ORGANIC_PROCESSOR))return;
        var l=WorkshopLedger.get(level);if(!l.sewerEnabled()||!l.agriculture.enabled())return;
        if(p.isCreative()&&p.hasPermissions(2))return;
        event.setCanceled(true);event.setCancellationResult(InteractionResult.CONSUME);
        if(event.getHand()!=InteractionHand.MAIN_HAND||!present(level)||(index==CivicGarden.PLOT?(!civicPresent(level)||!DistrictHydration.eligible(p)):!SewerRat.hunter(p,level))||!RecoveryWork.visible(p,pos,4.5))return;
        var inv=p.getInventory();var owner=p.getUUID();var a=l.agriculture;String label;DistrictAgriculture.Result result;
        if(pos.equals(FILTER)&&p.isShiftKeyDown()&&p.getMainHandItem().isEmpty()&&l.story.inspectFilter(l,owner)){
            l.setDirty();p.sendSystemMessage(Component.literal("Folio 17 · Inspección registrada: "+a.filterStatus()+". El equipo existe y su estado se registra sin alterar suministros. Habla con Ivo."));return;
        }
        if(index>=0){
            var plot=a.plot(index);
            if(index==CivicGarden.PLOT&&(plot==null||!plot.owner().equals(owner))){p.sendSystemMessage(Component.literal("Huerto comunitario de Ada · reserva vecinal; usa las parcelas públicas de U02."));return;}
            if(plot!=null&&plot.ready()>l.activeTicks()){p.sendSystemMessage(Component.literal("Cultivo "+plot.crop()+" · "+((plot.ready()-l.activeTicks()+19)/20)+" s activos restantes."));return;}
            var held=p.getMainHandItem();boolean fertilizer=held.is(WorkshopContent.RAT_DUNG.get())||held.is(WorkshopContent.BAT_GUANO.get())||held.is(WorkshopContent.SUBSTRATE.get())||held.is(WorkshopContent.GROWTH_SERUM.get());
            boolean beet=held.is(Items.BEETROOT_SEEDS)||fertilizer&&(p.isShiftKeyDown()||InventoryOps.count(inv,36,Items.WHEAT_SEEDS)==0)&&InventoryOps.count(inv,36,Items.BEETROOT_SEEDS)>0;
            label=plot==null?"Sembrar · sostén nutriente; agáchate para elegir remolacha con nutriente":"Cosechar · calidad "+plot.grade()+"/3";result=plot==null?a.plantSelected(l,owner,index,inv,36,beet,fertilizer?inv.selected:-1):a.harvest(l,owner,index,inv,36);
        }else if(pos.equals(ORGANIC_PROCESSOR)){p.sendSystemMessage(Component.literal("Reciclador U02: procesa residuos para el circuito ecológico. El guano T2 aparece donde vuelan los murciélagos."));return;
        }else if(pos.equals(WATER)){label="Agua de U02 · botella vacía";result=a.draw(l,inv,36);}
        else if(pos.equals(FILTER)){if(p.getMainHandItem().is(WorkshopContent.SUBSTRATE.get())){label="U02 · Entregar sustrato T3 al medio filtrante";result=a.supplyFilter(l,owner,inv,36,inv.selected);}else{label="Purificadora U02 · agua estancada + "+a.filterFee()+" cr";result=a.filter(l,owner,inv,36);}p.sendSystemMessage(Component.literal(a.filterStatus()));}
        else if(pos.equals(LAB)){
            var sample=p.getMainHandItem();int tier=sample.is(WorkshopContent.BAT_GUANO.get())?2:sample.is(WorkshopContent.SUBSTRATE.get())?3:0;
            if(tier>0){int grade=ResourceQuality.grade(sample);label="Lote U02 · "+SerumBatch.doses(tier,grade)+" dosis T"+tier+" · "+SerumBatch.water(tier)+" agua tratada + "+SerumBatch.bottles(tier,grade)+" botellas vacías · N"+ResourceAccess.level(tier)+"/Químico R"+tier;result=a.serumBatch(l,owner,inv,36,inv.selected);}
            else{label="Suero · agua tratada + sustrato T1 · práctica de filtración previa o acreditación";result=a.serum(l,owner,inv,36);}
        }
        else{label="Molino · 2 trigos (granos antiguos compatibles)";result=a.mill(l,inv,36,p.getMainHandItem().is(WorkshopContent.FORTIFIED_GRAIN.get()));}
        if(index>=0&&result==DistrictAgriculture.Result.OK)renderPlot(level,pos,a.plot(index),l.activeTicks());
        p.sendSystemMessage(Component.literal(label+" · "+result));
    }
}
