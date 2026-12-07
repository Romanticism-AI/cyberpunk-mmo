package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;

/** Four-stage public work, then physical material processing. No autonomous resource creation. */
final class MetroSorting {
    static final String ID="story:sorting_chamber", JOB="sorting_work";
    static final BlockPos DESK=MetroDistrict.p(-367,351), BENCH=MetroDistrict.p(-367,334);
    static final int MATERIAL_PAY=160, INSTALL_PAY=145, RESERVE=160, FEE=4, MAX_DAILY=3;
    static final int INSTALL_TICKS=400, PROCESS_TICKS=300, TOOL_WEAR=6;
    enum Mode {
        CLEAN_CH(false,0,3,1,2), CLEAN_EL(true,0,3,1,2),
        SELECT_CH(false,1,2,2,1), SELECT_EL(true,1,2,2,1);
        final boolean electronic;final int grade,input,outGrade,output;
        Mode(boolean electronic,int grade,int input,int outGrade,int output){this.electronic=electronic;this.grade=grade;this.input=input;this.outGrade=outGrade;this.output=output;}
        Item item(){return electronic?WorkshopContent.ELECTRONICS.get():WorkshopContent.SCRAP.get();}
        String label(){return (grade==0?"Descontaminación ":"Selección ")+(electronic?"EL":"CH")+" T2";}
        static Mode parse(String s){try{return valueOf(s.toUpperCase(java.util.Locale.ROOT));}catch(RuntimeException ex){return null;}}
    }
    private UUID surveyor,courier,supplier,installer;
    private long processedDay=-1;
    private int processed;
    boolean surveyed(){return surveyor!=null;} boolean supplied(){return courier!=null;}
    boolean purchased(){return supplier!=null;} boolean open(){return installer!=null;}
    private boolean distinct(UUID id){return id!=null&&!id.equals(surveyor)&&!id.equals(courier)&&!id.equals(supplier)&&!id.equals(installer);}
    boolean survey(UUID id){if(surveyed()||!distinct(id))return false;surveyor=id;return true;}
    boolean delivered(UUID id){if(!surveyed()||supplied()||!distinct(id))return false;courier=id;return true;}
    boolean purchase(UUID id){if(!supplied()||purchased()||!distinct(id))return false;supplier=id;return true;}
    boolean install(UUID id){if(!purchased()||open()||!distinct(id))return false;installer=id;return true;}
    int used(long now){return processedDay==now/WorkshopLedger.DAY?processed:0;}
    boolean room(long now){return open()&&used(now)<MAX_DAILY;}
    boolean process(long now){if(!room(now))return false;if(processedDay!=now/WorkshopLedger.DAY){processedDay=now/WorkshopLedger.DAY;processed=0;}processed++;return true;}
    static boolean removeOriginal(Container inv,Item item,int quantity,int grade){
        int remaining=quantity;
        for(int i=0;i<inv.getContainerSize()&&remaining>0;i++){
            var s=inv.getItem(i);
            if(!s.is(item)||!ResourceQuality.harvested(s)||MetroCrime.stolen(s)||ResourceQuality.tier(s)!=2||ResourceQuality.grade(s)!=grade)continue;
            int n=Math.min(s.getCount(),remaining);remaining-=n;var left=s.copy();left.shrink(n);inv.setItem(i,left.isEmpty()?ItemStack.EMPTY:left);
        }
        return remaining==0;
    }
    static ItemStack[] materials(Container inv,int slots){
        var c=IndustrialInventory.copy(inv,slots);
        return c!=null&&removeOriginal(c,WorkshopContent.SCRAP.get(),4,1)&&removeOriginal(c,WorkshopContent.ELECTRONICS.get(),2,1)?IndustrialInventory.snapshot(c):null;
    }
    static ItemStack[] processing(Container inv,int slots,Mode mode){
        if(mode==null)return null;var c=IndustrialInventory.copy(inv,slots);
        if(c==null||!removeOriginal(c,mode.item(),mode.input,mode.grade))return null;
        var plan=InventoryOps.planAdd(c,c.getContainerSize(),ResourceQuality.harvested(mode.item(),mode.output,mode.outGrade,2),mode.output);
        return plan;
    }
    String status(long now){
        return "Cámara de Clasificación · "+(open()?"abierta · tratamientos "+used(now)+"/"+MAX_DAILY+" hoy · limpia 3 contaminados → 2 estándar; selecciona 2 estándar → 1 seleccionado; 4 cr por lote.":!surveyed()?"sellada · inspección de recolector R2":!supplied()?"diagnóstico registrado · completa un flete T2 a Sumidero":!purchased()?"flete registrado · comerciante: 4 CH T2 + 2 EL T2 originales estándar, 160 cr":"material adquirido · mecánico R2: instala 2 kits, 145 cr");
    }
    static List<BlockPos> gate(){var a=new ArrayList<BlockPos>();for(int x=-368;x<=-366;x++)for(int y=65;y<=69;y++)a.add(new BlockPos(x,y,348));return List.copyOf(a);}
    static String validate(ServerLevel l,boolean open){
        if(!MetroLife.fixture(l,DESK)||!MetroLife.fixture(l,BENCH)||!DistrictMap.walkable(l,DESK.south())||!DistrictMap.walkable(l,BENCH.south()))return "Cámara: puesto o banco incompleto";
        for(var p:gate())if(!l.hasChunkAt(p)||!(open?l.getBlockState(p).isAir():l.getBlockState(p).is(Blocks.IRON_BLOCK)))return "Cámara: portón incorrecto";
        return null;
    }
    static boolean reconcile(ServerLevel l,boolean open){
        if(!open)return false;var cells=gate();
        if(cells.stream().anyMatch(p->!l.hasChunkAt(p)||!(l.getBlockState(p).isAir()||l.getBlockState(p).is(Blocks.IRON_BLOCK))))return false;
        for(var p:cells)if(!l.getBlockState(p).isAir())l.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());
        return true;
    }
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id){
        var m=l.metroSorting;if(!l.metroEnabled()||!DistrictStory.eligible(l,id)||m.open())return null;var f=l.welcome.focus(id);
        if(!m.surveyed()&&f==WorkshopLedger.Profession.RECOVERY)return new LinkMissionGuide.Objective(ID,"Cámara · diagnóstico","Habla con Vesta; recolector R2",DESK,-1,"");
        if(m.surveyed()&&!m.supplied()&&f==WorkshopLedger.Profession.LOGISTICS)return new LinkMissionGuide.Objective(ID,"Cámara · suministro","Completa el flete de Puerto Seco a Sumidero, pasando por báscula",MetroRecovery.ORIGIN,-1,"");
        if(m.supplied()&&!m.purchased()&&f==WorkshopLedger.Profession.TRADER)return new LinkMissionGuide.Objective(ID,"Cámara · materiales","Entrega 4 CH T2 y 2 EL T2 originales estándar a Vesta",DESK,-1,"");
        if(m.purchased()&&f==WorkshopLedger.Profession.MECHANIC)return new LinkMissionGuide.Objective(ID,"Cámara · reparación","Monta dos kits junto al portón con Vesta",DESK,-1,"");
        return null;
    }
    CompoundTag save(){var t=new CompoundTag();if(surveyor!=null)t.putUUID("Surveyor",surveyor);if(courier!=null)t.putUUID("Courier",courier);if(supplier!=null)t.putUUID("Supplier",supplier);if(installer!=null)t.putUUID("Installer",installer);t.putLong("Day",processedDay);t.putInt("Processed",processed);return t;}
    static UUID read(CompoundTag t,String key){return t.hasUUID(key)?t.getUUID(key):null;}
    void load(CompoundTag t,long now){
        surveyor=read(t,"Surveyor");courier=read(t,"Courier");supplier=read(t,"Supplier");installer=read(t,"Installer");processedDay=t.getLong("Day");processed=t.getInt("Processed");
        var ids=new java.util.HashSet<UUID>();for(var id:new UUID[]{surveyor,courier,supplier,installer})if(id!=null&&!ids.add(id))throw new IllegalStateException("Duplicate sorting witness");
        if(courier!=null&&surveyor==null||supplier!=null&&courier==null||installer!=null&&supplier==null||processedDay< -1||processedDay>now/WorkshopLedger.DAY||processed<0||processed>MAX_DAILY||processedDay<0&&processed!=0||!open()&&processed!=0)throw new IllegalStateException("Invalid sorting state");
    }
    void validateParticipants(WorkshopLedger l){
        if(surveyor!=null&&!l.specialist(surveyor,WorkshopLedger.Profession.RECOVERY)||courier!=null&&!l.specialist(courier,WorkshopLedger.Profession.LOGISTICS)||supplier!=null&&!l.specialist(supplier,WorkshopLedger.Profession.TRADER)||installer!=null&&!l.specialist(installer,WorkshopLedger.Profession.MECHANIC))throw new IllegalStateException("Invalid sorting professions");
    }
}
