package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Permanent pedestrian shortcut, financed by real rental revenue rather than industry subsidy. */
final class MetroWalkway {
    static final String ID="story:walkway";
    static final BlockPos PETITION=MetroDistrict.p(-94,-96), NORTH=MetroDistrict.p(-112,-47), SOUTH=MetroDistrict.p(-112,-42);
    static final BlockPos ENTRY=MetroDistrict.p(-114,-61), EXIT=MetroDistrict.p(-114,-19);
    static final int PAY=65, RESERVE=20;
    private UUID first,second;
    private final UUID[] repair=new UUID[2];
    boolean requested(){return second!=null;}
    boolean signed(UUID id){return id!=null&&(id.equals(first)||id.equals(second));}
    int signatures(){return second!=null?2:first!=null?1:0;}
    boolean sign(UUID id){if(id==null||requested()||signed(id))return false;if(first==null)first=id;else second=id;return true;}
    static boolean localHome(int home){return home>=21&&home<=44||home>=53&&home<=60;}
    int completed(){return repair[1]!=null?2:repair[0]!=null?1:0;}
    boolean open(){return completed()==2;}
    boolean repair(int section,UUID id){if(!requested()||id==null||section!=completed()||section<0||section>=2)return false;repair[section]=id;return true;}
    static BlockPos station(int section){return section==0?NORTH:SOUTH;}
    static List<BlockPos> gate(int section){var cells=new ArrayList<BlockPos>();for(int x=-115;x<=-113;x++)for(int y=65;y<=68;y++)cells.add(new BlockPos(x,y,section==0?-49:-44));return List.copyOf(cells);}
    String status(WorkshopLedger l){return "Pasaje de Servicio · firmas "+signatures()+"/2 · tramos "+completed()+"/2 · caja de alquileres "+l.housingFunds()+" cr · "+(open()?"conexión peatonal abierta":!requested()?"dos vecinos de Los Bloques o Ventilación deben firmar con Tania":"mecánico R2: un kit y 65 cr por tramo; reserva vecinal de 20 cr");}
    static String validate(ServerLevel l,int completed){
        for(var p:List.of(NORTH,SOUTH))if(!MetroLife.fixture(l,p)||!DistrictMap.walkable(l,p.south()))return "Pasaje: puesto incompleto";
        for(int i=0;i<2;i++)for(var p:gate(i))if(!l.hasChunkAt(p)||!(i<completed?l.getBlockState(p).isAir():l.getBlockState(p).is(Blocks.IRON_BLOCK)))return "Pasaje: cierre incorrecto";
        return null;
    }
    static void reconcile(ServerLevel l,int completed){
        for(int i=0;i<completed;i++){
            var cells=gate(i);
            if(cells.stream().anyMatch(p->!l.hasChunkAt(p)||!(l.getBlockState(p).isAir()||l.getBlockState(p).is(Blocks.IRON_BLOCK))))continue;
            for(var p:cells)if(!l.getBlockState(p).isAir())l.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());
        }
    }
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id){
        if(!l.metroEnabled()||!DistrictStory.eligible(l,id)||l.metroWalkway.open())return null;
        var m=l.metroWalkway;
        if(!m.requested()&&!m.signed(id)&&localHome(l.home(id)))return new LinkMissionGuide.Objective(ID,"Pasaje · solicitud vecinal","Firma con Tania en Ventilación",PETITION,-1,"");
        if(m.requested()&&l.specialist(id,WorkshopLedger.Profession.MECHANIC))return new LinkMissionGuide.Objective(ID,"Pasaje · tramo "+(m.completed()+1),"Repara el cierre con un kit; financiación de alquileres",station(m.completed()),-1,"");
        return null;
    }
    CompoundTag save(){var t=new CompoundTag();if(first!=null)t.putUUID("First",first);if(second!=null)t.putUUID("Second",second);for(int i=0;i<2;i++)if(repair[i]!=null)t.putUUID("Repair"+i,repair[i]);return t;}
    void load(CompoundTag t){first=MetroSorting.read(t,"First");second=MetroSorting.read(t,"Second");for(int i=0;i<2;i++)repair[i]=MetroSorting.read(t,"Repair"+i);if(second!=null&&(first==null||second.equals(first))||repair[0]!=null&&second==null||repair[1]!=null&&repair[0]==null)throw new IllegalStateException("Invalid walkway state");}
    void validateParticipants(WorkshopLedger l){for(var id:repair)if(id!=null&&!l.specialist(id,WorkshopLedger.Profession.MECHANIC))throw new IllegalStateException("Invalid walkway mechanic");}
}
