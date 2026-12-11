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

/** Existing physical S02, staffed by the canonical faction leader during a bounded shift. */
final class SalvageService {
    static final BlockPos OPERATOR=new BlockPos(82,65,109);
    private static final BlockPos BENCH=OPERATOR.north(),STORAGE=OPERATOR.east();
    static boolean physical(ServerLevel level){
        return DistrictMap.walkable(level,OPERATOR)&&level.hasChunkAt(BENCH)&&level.hasChunkAt(STORAGE)&&level.getBlockState(BENCH).is(Blocks.GRINDSTONE)&&level.getBlockState(STORAGE).is(Blocks.BARREL);
    }
    static boolean accessible(ServerPlayer p){
        if(!DistrictTalentRuntime.eligible(p))return false;
        var l=WorkshopLedger.get(p.serverLevel());var worker=DistrictFactions.salvageOperator(p.serverLevel());
        return l.salvageHours()&&l.salvageEligible(p.getUUID())&&physical(p.serverLevel())&&worker!=null&&p.distanceToSqr(worker)<=16&&p.position().distanceToSqr(Vec3.atBottomCenterOf(OPERATOR))<=16&&p.hasLineOfSight(worker);
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        step(level,l,DistrictFactions.salvageOperator(level));
    }
    static boolean step(ServerLevel level,WorkshopLedger l,dev.cyberspace.game.StreetNpc worker){
        return l.activeTicks()%200==0&&l.salvageHours()&&physical(level)&&worker!=null&&worker.isAlive()&&worker.level()==level&&worker.position().distanceToSqr(Vec3.atBottomCenterOf(OPERATOR))<=1.0&&l.processSalvage();
    }
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,Container inv,int slots){
        var rows=new ArrayList<FixerNet.Row>();
        rows.add(FixerDesk.row("salvage_info","s02","Clasificación S02","Chatarra "+l.salvageRaw()+"/12 · componentes "+l.salvageElectronics()+"/4 · caja "+l.salvageFunds()+" cr. Historial comercial propio: "+l.salvageStanding(id)+"/100. Seis unidades suministradas habilitan compra por lotes; no concede afiliación ni experiencia.","Consultar",false));
        if(l.metroEnabled()&&l.specialist(id,WorkshopLedger.Profession.RECOVERY))rows.add(FixerDesk.row("license_yard","license:"+l.metroLicenses.until(id,DangerZones.Zone.YARD),"Permiso de extracción S03 · 40 cr",l.metroLicenses.status(id,DangerZones.Zone.YARD,l.activeTicks())+". Requiere pacto colectivo, N15, Recolector R3, afinidad 12–29, sin alerta, contrato o afiliación rival. Un día activo de acceso y tregua con Chatarreros; herramientas y fauna sin cambios.","Adquirir",l.licenseOffer(id,DangerZones.Zone.YARD)));
        if(l.nightExchangeEligible(id))rows.add(FixerDesk.row("night_contact","s02","Contacto · Risco","Pasaje del Humo, (-242, 65, -13). Compra por lotes de tres unidades sustraídas durante el turno nocturno. Entrega en S02 durante la tarde. "+l.metroNightExchange.status(l),"Consultar",false));
        for(boolean buy:new boolean[]{false,true})for(int n:buy?new int[]{1,2}:new int[]{1,3}){
            int price=buy?n*WorkshopLedger.SALVAGE_SELL_EL:ResourceQuality.quote(inv,slots,WorkshopContent.SCRAP.get(),n,WorkshopLedger.SALVAGE_BUY_RAW);
            var result=l.salvageCheck(id,inv,slots,buy,n);boolean ok=result==(buy?WorkshopLedger.Trade.BOUGHT:WorkshopLedger.Trade.SOLD);
            String reason=ok?"Disponible.":switch(result){case NO_STOCK->"Material insuficiente.";case NO_FUNDS->"Fondos insuficientes.";case FULL->"Sin espacio para el lote.";default->"Requiere acceso comercial o historial suficiente.";};
            rows.add(FixerDesk.row("salvage_"+(buy?"buy_":"sell_")+n,"s02:"+price,(buy?"Comprar componentes ×":"Entregar chatarra ×")+n,price+" cr en total. "+reason,buy?"Comprar":"Entregar",ok));
        }
        return List.copyOf(rows);
    }
    static void execute(ServerPlayer p,String action){
        if(!accessible(p))return;
        if("license_yard".equals(action)){boolean ok=WorkshopLedger.get(p.serverLevel()).buyLicense(p.getUUID(),DangerZones.Zone.YARD);p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ok?"S02 · Permiso S03 registrado.":"S02 · Requisitos o saldo cambiaron."));return;}
        if(!java.util.Set.of("salvage_sell_1","salvage_sell_3","salvage_buy_1","salvage_buy_2").contains(action))return;
        boolean buy=action.startsWith("salvage_buy");int n=Integer.parseInt(action.substring(action.length()-1));
        var result=WorkshopLedger.get(p.serverLevel()).salvageTrade(p.getUUID(),p.getInventory(),36,buy,n);
        p.sendSystemMessage(net.minecraft.network.chat.Component.literal("S02 · "+result));
    }
}
