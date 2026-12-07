package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;

/** Public certification hall: permanent rehabilitation and a recurring, conserved component supply chain. */
final class MetroSubstation {
    static final String ID="story:substation";
    static final BlockPos DESK=MetroDistrict.p(401,-161), BENCH=MetroDistrict.p(401,-175), SCALE=MetroRecovery.EAST_SCALE;
    static final int PARTS_PAY=130, INSTALL_PAY=145, PACK=3, SUPPLIER_PAY=60, FREIGHT_PAY=40, RESERVE=160;
    static final int WEAR_LIMIT=6, MAINTENANCE_PAY=65;
    static final long CUSTODY=2L*WorkshopLedger.DAY;
    private UUID inspector,supplier,installer,carrier;
    private boolean prepared,checked;
    private long deadline;
    private int wear;
    int wear(){return wear;} boolean operational(){return open()&&wear<WEAR_LIMIT;}
    boolean maintain(){if(!open()||wear!=WEAR_LIMIT||prepared)return false;wear=0;return true;}
    boolean surveyed(){return inspector!=null;} boolean supplied(){return supplier!=null;} boolean open(){return installer!=null;}
    boolean prepared(){return prepared;} boolean checked(){return checked;} UUID carrier(){return carrier;} long deadline(){return deadline;}
    boolean carrying(UUID id){return id!=null&&id.equals(carrier);}
    int reserved(){return prepared?PACK:0;}
    boolean survey(UUID id){if(id==null||surveyed())return false;inspector=id;return true;}
    boolean supply(UUID id){if(id==null||!surveyed()||supplied()||id.equals(inspector))return false;supplier=id;return true;}
    boolean install(UUID id){if(id==null||!supplied()||open()||id.equals(inspector)||id.equals(supplier))return false;installer=id;return true;}
    boolean prepare(){if(!operational()||prepared)return false;prepared=true;return true;}
    boolean pickup(UUID id,long now){if(id==null||!prepared||carrier!=null)return false;carrier=id;deadline=now+CUSTODY;return true;}
    boolean inspect(UUID id,long now){if(!carrying(id)||checked||now>=deadline)return false;checked=true;return true;}
    boolean deliver(UUID id,long now){if(!carrying(id)||!checked||now>=deadline)return false;prepared=false;carrier=null;checked=false;deadline=0;wear++;return true;}
    boolean release(UUID id){if(!carrying(id))return false;carrier=null;checked=false;deadline=0;return true;}
    boolean expire(long now){return carrier!=null&&now>=deadline&&release(carrier);}
    static ItemStack[] parts(Container inv,int slots){
        var c=IndustrialInventory.copy(inv,slots);
        return c!=null&&MetroSorting.removeOriginal(c,WorkshopContent.ELECTRONICS.get(),2,2)&&MetroSorting.removeOriginal(c,WorkshopContent.SCRAP.get(),2,1)?IndustrialInventory.snapshot(c):null;
    }
    static ItemStack[] lot(Container inv,int slots){
        var c=IndustrialInventory.copy(inv,slots);if(c==null)return null;int left=PACK;
        for(int i=0;i<c.getContainerSize()&&left>0;i++){var s=c.getItem(i);
            if(!s.is(WorkshopContent.ELECTRONICS.get())||!ResourceQuality.harvested(s)||MetroCrime.stolen(s)||ResourceQuality.tier(s)!=1||ResourceQuality.grade(s)!=1)continue;
            int n=Math.min(left,s.getCount());left-=n;var rest=s.copy();rest.shrink(n);c.setItem(i,rest.isEmpty()?ItemStack.EMPTY:rest);}
        return left==0?IndustrialInventory.snapshot(c):null;
    }
    String status(){return "Subestación 09 · "+(open()?(!operational()?"calibración agotada · mecánico R2: un kit, 65 cr":prepared?(carrier==null?"lote EL certificado listo":"lote en tránsito"+(checked?" · pesado":"")):"operativa · consultar demanda de Fundición")+" · desgaste "+wear+"/"+WEAR_LIMIT:!surveyed()?"clausurada · inspección recolector R2":!supplied()?"diagnóstico listo · comerciante: 2 EL T2 seleccionados + 2 CH T2 estándar (130 cr)":"materiales listos · mecánico R2: 2 kits (145 cr)");}
    static List<BlockPos> gate(){var a=new ArrayList<BlockPos>();for(int x=400;x<=402;x++)for(int y=65;y<=69;y++)a.add(new BlockPos(x,y,-165));return List.copyOf(a);}
    static List<BlockPos> indicators(){return List.of(new BlockPos(397,68,-165),new BlockPos(405,68,-165),new BlockPos(401,69,-176));}
    static String validate(ServerLevel l,boolean open){
        if(!MetroLife.fixture(l,DESK)||!MetroLife.fixture(l,BENCH)||!DistrictMap.walkable(l,DESK.south())||!DistrictMap.walkable(l,BENCH.south()))return "Subestación: terminal o acceso ausente";
        for(var p:gate())if(!l.hasChunkAt(p)||!(open?l.getBlockState(p).isAir():l.getBlockState(p).is(Blocks.IRON_BLOCK)))return "Subestación: portón incorrecto";
        for(var p:indicators())if(!l.hasChunkAt(p)||!l.getBlockState(p).is(open?Blocks.SEA_LANTERN:Blocks.REDSTONE_LAMP))return "Subestación: indicador incorrecto";
        return null;
    }
    static boolean reconcile(ServerLevel l,boolean open){return reconcile(l,open,open);}
    static boolean reconcile(ServerLevel l,boolean open,boolean operational){
        if(!open)return false;var cells=gate();
        if(cells.stream().anyMatch(p->!l.hasChunkAt(p)||!(l.getBlockState(p).isAir()||l.getBlockState(p).is(Blocks.IRON_BLOCK))))return false;
        for(var p:cells)if(!l.getBlockState(p).isAir())l.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());
        for(var p:indicators())if(l.hasChunkAt(p)){var current=l.getBlockState(p);if(operational&&current.is(Blocks.REDSTONE_LAMP))l.setBlockAndUpdate(p,Blocks.SEA_LANTERN.defaultBlockState());else if(!operational&&current.is(Blocks.SEA_LANTERN))l.setBlockAndUpdate(p,Blocks.REDSTONE_LAMP.defaultBlockState());}
        return true;
    }
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id){
        var m=l.metroSubstation;if(!l.metroEnabled()||!DistrictStory.eligible(l,id))return null;var f=l.welcome.focus(id);
        if(m.carrying(id))return new LinkMissionGuide.Objective("substation_freight","Componentes certificados",m.checked?"Entrega en Fundición":"Registra el manifiesto en báscula este",m.checked?MetroFreight.DEST:SCALE,Math.max(0,(m.deadline-l.activeTicks())/20),"s activos");
        if(m.open()){if(!m.operational()&&f==WorkshopLedger.Profession.MECHANIC)return new LinkMissionGuide.Objective("substation_maintenance","Subestación · calibración agotada","Instala un kit con Iria para restablecer certificación",BENCH,-1,"");return null;}
        if(!m.surveyed()&&f==WorkshopLedger.Profession.RECOVERY)return new LinkMissionGuide.Objective(ID,"Subestación · diagnóstico","Inspecciona con Mael (R2)",DESK,-1,"");
        if(m.surveyed()&&!m.supplied()&&f==WorkshopLedger.Profession.TRADER)return new LinkMissionGuide.Objective(ID,"Subestación · calibradores","Entrega 2 EL T2 seleccionados y 2 CH T2 estándar originales",DESK,-1,"");
        if(m.supplied()&&f==WorkshopLedger.Profession.MECHANIC)return new LinkMissionGuide.Objective(ID,"Subestación · puesta en servicio","Instala dos kits con Mael (R2)",DESK,-1,"");
        return null;
    }
    CompoundTag save(){var t=new CompoundTag();if(inspector!=null)t.putUUID("Inspector",inspector);if(supplier!=null)t.putUUID("Supplier",supplier);if(installer!=null)t.putUUID("Installer",installer);if(carrier!=null)t.putUUID("Carrier",carrier);t.putInt("Wear",wear);t.putBoolean("Prepared",prepared);t.putBoolean("Checked",checked);t.putLong("Deadline",deadline);return t;}
    void load(CompoundTag t,long now){
        inspector=MetroSorting.read(t,"Inspector");supplier=MetroSorting.read(t,"Supplier");installer=MetroSorting.read(t,"Installer");carrier=MetroSorting.read(t,"Carrier");wear=t.getInt("Wear");prepared=t.getBoolean("Prepared");checked=t.getBoolean("Checked");deadline=t.getLong("Deadline");
        if(supplier!=null&&(inspector==null||supplier.equals(inspector))||installer!=null&&(supplier==null||installer.equals(inspector)||installer.equals(supplier))||wear<0||wear>WEAR_LIMIT||!open()&&wear!=0||prepared&&!operational()||carrier!=null&&(!prepared||deadline<=0||deadline>now+CUSTODY)||carrier==null&&(checked||deadline!=0))throw new IllegalStateException("Invalid substation state");expire(now);
    }
    void validateParticipants(WorkshopLedger l){
        if(inspector!=null&&!l.specialist(inspector,WorkshopLedger.Profession.RECOVERY)||supplier!=null&&!l.specialist(supplier,WorkshopLedger.Profession.TRADER)||installer!=null&&!l.specialist(installer,WorkshopLedger.Profession.MECHANIC)||carrier!=null&&(!l.welcomeEnabled(carrier)||!l.specialist(carrier,WorkshopLedger.Profession.LOGISTICS)||l.activeDelivery(carrier)!=null||l.metroRecovery.carrying(carrier)||l.metroCollective.carrying(carrier)||l.metroMeals.carrying(carrier)||l.metroKitFreight.carrying(carrier)||l.metroMicrozones.carrying(carrier))||l.metroFoundry.electronics()+reserved()>MetroFoundry.EL_CAP)throw new IllegalStateException("Invalid substation participants or destination capacity");
    }
}
