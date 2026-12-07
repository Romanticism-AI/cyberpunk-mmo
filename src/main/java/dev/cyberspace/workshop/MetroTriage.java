package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;

/** Municipal recovery ward: real stock, funded import custody, permanent public access. */
final class MetroTriage {
    static final String ID="story:triage";
    static final BlockPos DESK=MetroDistrict.p(-301,-98), BENCH=MetroDistrict.p(-301,-112), ORIGIN=MetroRecovery.ORIGIN, SCALE=MetroRecovery.WEST_SCALE;
    static final int CAP=6, PACK=4, IMPORT_PRICE=8, FREIGHT_PAY=40, INSTALL_PAY=145, RESERVE=160, PRICE=28, MEDIC_PAY=9;
    static final int IMPORT_COST=PACK*IMPORT_PRICE+FREIGHT_PAY;
    static final long CUSTODY=2L*WorkshopLedger.DAY;
    static final float HEAL=8f, MIN_DEFICIT=4f;
    private UUID inspector,installer,carrier;
    private int stock;
    private boolean prepared,checked;
    private long deadline;
    boolean inspected(){return inspector!=null;} boolean open(){return installer!=null;}
    int stock(){return stock;} boolean prepared(){return prepared;} UUID carrier(){return carrier;} boolean checked(){return checked;} long deadline(){return deadline;}
    boolean carrying(UUID id){return id!=null&&id.equals(carrier);}
    boolean inspect(UUID id){if(id==null||inspected())return false;inspector=id;return true;}
    boolean install(UUID id){if(id==null||!inspected()||open()||id.equals(inspector))return false;installer=id;return true;}
    boolean needs(){return open()&&!prepared&&stock<=CAP-PACK;}
    boolean prepare(){if(!needs())return false;prepared=true;return true;}
    boolean pickup(UUID id,long now){if(!prepared||carrier!=null||id==null)return false;carrier=id;deadline=now+CUSTODY;return true;}
    boolean weigh(UUID id,long now){if(!carrying(id)||checked||now>=deadline)return false;checked=true;return true;}
    boolean deliver(UUID id,long now){if(!carrying(id)||!checked||now>=deadline||stock+PACK>CAP)return false;stock+=PACK;prepared=false;carrier=null;checked=false;deadline=0;return true;}
    boolean release(UUID id){if(!carrying(id))return false;carrier=null;checked=false;deadline=0;return true;}
    boolean expire(long now){return carrier!=null&&now>=deadline&&release(carrier);}
    boolean consume(){if(!open()||stock==0)return false;stock--;return true;}
    static boolean injured(float health,float max){return Float.isFinite(health)&&Float.isFinite(max)&&health>0&&max-health>=MIN_DEFICIT;}
    String status(){return "Sala de Triaje · "+(open()?"abierta · suministros "+stock+"/"+CAP+(prepared?(carrier==null?" · lote preparado en aduana":" · lote en tránsito"):"")+" · curación entre jugadores: "+PRICE+" cr, requiere matasanos acreditado":!inspected()?"clausurada · matasanos acreditado C01 debe inspeccionar":"inspección lista · mecánico R2, dos kits para rehabilitar (145 cr)");}
    static List<BlockPos> gate(){var result=new ArrayList<BlockPos>();for(int x=-302;x<=-300;x++)for(int y=65;y<=68;y++)result.add(new BlockPos(x,y,-101));return List.copyOf(result);}
    static String validate(ServerLevel l,boolean open){
        if(!MetroLife.fixture(l,DESK)||!MetroLife.fixture(l,BENCH)||!DistrictMap.walkable(l,DESK.south())||!DistrictMap.walkable(l,BENCH.south()))return "Triaje: puesto incompleto";
        for(var p:gate())if(!l.hasChunkAt(p)||!(open?l.getBlockState(p).isAir():l.getBlockState(p).is(Blocks.IRON_BLOCK)))return "Triaje: portón incorrecto";
        return null;
    }
    static boolean reconcile(ServerLevel l,boolean open){
        if(!open)return false;var cells=gate();
        if(cells.stream().anyMatch(p->!l.hasChunkAt(p)||!(l.getBlockState(p).isAir()||l.getBlockState(p).is(Blocks.IRON_BLOCK))))return false;
        for(var p:cells)if(!l.getBlockState(p).isAir())l.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());return true;
    }
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id){
        var m=l.metroTriage;if(!l.metroEnabled()||!DistrictStory.eligible(l,id))return null;var f=l.welcome.focus(id);
        if(m.carrying(id))return new LinkMissionGuide.Objective("triage_freight","Suministros estériles",m.checked?"Entrega en Sala de Triaje":"Registra la carga en báscula oeste",m.checked?BENCH:SCALE,Math.max(0,(m.deadline-l.activeTicks())/20),"s activos");
        if(m.open())return null;
        if(!m.inspected()&&f==WorkshopLedger.Profession.RIPPERDOC)return new LinkMissionGuide.Objective(ID,"Triaje · diagnóstico clínico","Completa acreditación C01 e inspecciona con Amal",DESK,-1,"");
        if(m.inspected()&&f==WorkshopLedger.Profession.MECHANIC)return new LinkMissionGuide.Objective(ID,"Triaje · rehabilitación","Instala dos kits con Amal (R2)",DESK,-1,"");
        return null;
    }
    CompoundTag save(){var t=new CompoundTag();if(inspector!=null)t.putUUID("Inspector",inspector);if(installer!=null)t.putUUID("Installer",installer);if(carrier!=null)t.putUUID("Carrier",carrier);t.putInt("Stock",stock);t.putBoolean("Prepared",prepared);t.putBoolean("Checked",checked);t.putLong("Deadline",deadline);return t;}
    void load(CompoundTag t,long now){
        inspector=MetroSorting.read(t,"Inspector");installer=MetroSorting.read(t,"Installer");carrier=MetroSorting.read(t,"Carrier");stock=t.getInt("Stock");prepared=t.getBoolean("Prepared");checked=t.getBoolean("Checked");deadline=t.getLong("Deadline");
        if(installer!=null&&(inspector==null||installer.equals(inspector))||stock<0||stock>CAP||!open()&&(stock!=0||prepared)||prepared&&stock+PACK>CAP||carrier!=null&&(!prepared||deadline<=0||deadline>now+CUSTODY)||carrier==null&&(checked||deadline!=0))throw new IllegalStateException("Invalid triage registry");expire(now);
    }
    void validateParticipants(WorkshopLedger l){
        if(inspector!=null&&!l.clinicalQualified(inspector,"arm_r1")||installer!=null&&!l.specialist(installer,WorkshopLedger.Profession.MECHANIC)||carrier!=null&&(!l.welcomeEnabled(carrier)||!l.specialist(carrier,WorkshopLedger.Profession.LOGISTICS)||l.activeDelivery(carrier)!=null||l.metroRecovery.carrying(carrier)||l.metroCollective.carrying(carrier)||l.metroMeals.carrying(carrier)||l.metroKitFreight.carrying(carrier)||l.metroMicrozones.carrying(carrier)||l.metroSubstation.carrying(carrier)))throw new IllegalStateException("Invalid triage participants");
    }
}
