package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

final class MetroCustoms {
    static final String ID="story:customs";
    static final BlockPos DESK=MetroDistrict.p(527,28), STORE=MetroDistrict.p(527,15);
    static final int INSTALL_PAY=145,AUDIT_PAY=14,RESERVE=160;
    private UUID courier,installer,auditor;
    boolean surveyed(){return courier!=null;}
    boolean open(){return installer!=null;}
    boolean cleared(){return auditor!=null;}
    boolean witness(UUID id){if(id==null||surveyed())return false;courier=id;return true;}
    boolean install(UUID id){if(id==null||!surveyed()||open()||id.equals(courier))return false;installer=id;return true;}
    boolean audit(UUID id){if(!open()||cleared()||id==null)return false;auditor=id;return true;}
    void reset(){auditor=null;}
    static BlockPos origin(WorkshopLedger l,MetroRecovery.Route route){return route==MetroRecovery.Route.DOCK&&l.metroCustoms.open()?STORE:MetroRecovery.ORIGIN;}
    String status(WorkshopLedger l){
        var lot=l.metroRecovery.shipment(MetroRecovery.Route.DOCK);
        return "Depósito bajo custodia · "+(!surveyed()?"registra una entrega T2 de Puerto Seco":!open()?"entrega registrada · mecánico R2: dos kits (145 cr)":lot==null?"abierto · sin consignación financiada":lot.owner()!=null?"consignación en tránsito":cleared()?"lote liberado: "+lot.quantity()+" EL T2":"lote retenido: "+lot.quantity()+" EL T2 · comerciante sin alerta ni reputación negativa con Militech: revisión 14 cr");
    }
    static List<BlockPos> gate(){var a=new ArrayList<BlockPos>();for(int x=526;x<=528;x++)for(int y=65;y<=69;y++)a.add(new BlockPos(x,y,25));return List.copyOf(a);}
    static String validate(ServerLevel l,boolean open){
        if(!MetroLife.fixture(l,DESK)||!MetroLife.fixture(l,STORE)||!DistrictMap.walkable(l,DESK.south())||!DistrictMap.walkable(l,STORE.south()))return "Aduana: puestos incompletos";
        for(var p:gate())if(!l.hasChunkAt(p)||!(open?l.getBlockState(p).isAir():l.getBlockState(p).is(Blocks.IRON_BLOCK)))return "Aduana: portón incorrecto";
        return null;
    }
    static boolean reconcile(ServerLevel l,boolean open){
        if(!open)return false;var cells=gate();
        if(cells.stream().anyMatch(p->!l.hasChunkAt(p)||!(l.getBlockState(p).isAir()||l.getBlockState(p).is(Blocks.IRON_BLOCK))))return false;
        for(var p:cells)if(!l.getBlockState(p).isAir())l.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());
        return true;
    }
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id){
        var m=l.metroCustoms;if(!l.metroEnabled()||!DistrictStory.eligible(l,id))return null;
        var f=l.welcome.focus(id);
        if(!m.surveyed()&&f==WorkshopLedger.Profession.LOGISTICS)return new LinkMissionGuide.Objective(ID,"Aduana · prueba de tránsito","Completa una entrega T2 a Puerto Seco",MetroRecovery.ORIGIN,-1,"");
        if(m.surveyed()&&!m.open()&&f==WorkshopLedger.Profession.MECHANIC)return new LinkMissionGuide.Objective(ID,"Aduana · rehabilitación","Instala dos kits con Belen (R2)",DESK,-1,"");
        return null;
    }
    CompoundTag save(){var t=new CompoundTag();if(courier!=null)t.putUUID("Courier",courier);if(installer!=null)t.putUUID("Installer",installer);if(auditor!=null)t.putUUID("Auditor",auditor);return t;}
    void load(CompoundTag t){courier=MetroSorting.read(t,"Courier");installer=MetroSorting.read(t,"Installer");auditor=MetroSorting.read(t,"Auditor");if(installer!=null&&(courier==null||installer.equals(courier))||auditor!=null&&!open())throw new IllegalStateException("Invalid customs registry");}
    void validateParticipants(WorkshopLedger l){if(courier!=null&&!l.specialist(courier,WorkshopLedger.Profession.LOGISTICS)||installer!=null&&!l.specialist(installer,WorkshopLedger.Profession.MECHANIC)||auditor!=null&&(!l.specialist(auditor,WorkshopLedger.Profession.TRADER)||l.metroRecovery.shipment(MetroRecovery.Route.DOCK)==null))throw new IllegalStateException("Invalid customs participants");}
}
