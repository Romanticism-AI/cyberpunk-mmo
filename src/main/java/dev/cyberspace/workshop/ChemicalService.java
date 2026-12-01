package dev.cyberspace.workshop;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Q01 fictional consumable exchange; physical site and canonical operator required. */
final class ChemicalService {
    static final BlockPos OPERATOR=new BlockPos(24,65,117);
    private static final BlockPos BENCH=OPERATOR.north(),STORAGE=OPERATOR.east(),VESSEL=new BlockPos(25,65,116);
    static boolean physical(ServerLevel level){
        return DistrictMap.walkable(level,OPERATOR)&&level.hasChunkAt(BENCH)&&level.hasChunkAt(STORAGE)&&level.hasChunkAt(VESSEL)&&level.getBlockState(BENCH).is(Blocks.BREWING_STAND)&&level.getBlockState(STORAGE).is(Blocks.BARREL)&&level.getBlockState(VESSEL).is(Blocks.CAULDRON);
    }
    static boolean accessible(ServerPlayer p){
        if(!DistrictTalentRuntime.eligible(p))return false;
        var l=WorkshopLedger.get(p.serverLevel());var worker=DistrictFactions.chemicalOperator(p.serverLevel());
        return l.chemicalHours()&&l.chemicalEligible(p.getUUID())&&physical(p.serverLevel())&&worker!=null&&p.distanceToSqr(worker)<=16&&p.position().distanceToSqr(Vec3.atBottomCenterOf(OPERATOR))<=16&&p.hasLineOfSight(worker);
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        step(level,l,DistrictFactions.chemicalOperator(level));
    }
    static boolean step(ServerLevel level,WorkshopLedger l,dev.cyberspace.game.StreetNpc worker){
        return l.activeTicks()%200==0&&l.chemicalHours()&&physical(level)&&worker!=null&&worker.isAlive()&&worker.level()==level&&worker.position().distanceToSqr(Vec3.atBottomCenterOf(OPERATOR))<=1.0&&l.prepareChemical();
    }
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,Container inv,int slots){
        var rows=new ArrayList<FixerNet.Row>();
        rows.add(FixerDesk.row("chemical_info","q01","Preparación Q01","Insumos "+l.chemicalRaw()+"/12 · celdas "+l.chemicalStock()+"/6 · caja "+l.chemicalFunds()+" cr. Consumible ficticio: recupera 30 puntos de esfuerzo con déficit suficiente y recarga de 60 segundos activos.","Consultar",false));
        for(int n:new int[]{1,2}){
            var result=l.chemicalCheck(id,inv,slots,n);
            String reason=switch(result){case BOUGHT->"Disponible.";case NO_STOCK->"Existencias insuficientes.";case NO_FUNDS->"Fondos insuficientes.";case FULL->"Sin espacio para el lote.";default->"Acceso comercial denegado.";};
            rows.add(FixerDesk.row("chemical_buy_"+n,"q01:"+(12*n),"Comprar celda de esfuerzo ×"+n,(12*n)+" cr en total. "+reason,"Comprar",result==WorkshopLedger.Trade.BOUGHT));
        }
        return List.copyOf(rows);
    }
    static void execute(ServerPlayer p,String action){
        if(!accessible(p)||!java.util.Set.of("chemical_buy_1","chemical_buy_2").contains(action))return;
        int n=Integer.parseInt(action.substring(action.length()-1));
        var result=WorkshopLedger.get(p.serverLevel()).buyChemical(p.getUUID(),p.getInventory(),36,n);
        p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Q01 · "+result));
    }
}
