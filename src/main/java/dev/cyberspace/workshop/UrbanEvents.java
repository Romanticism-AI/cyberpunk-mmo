package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Timetabled district service windows and shortage-driven mobilization, owned by the economy.
 * Each event pays at most once per active day of the world, consumes a normal personal job slot,
 * and transfers only valid physical goods into existing stocks. No NPCs or stock are created by a timer.
 */
public final class UrbanEvents {
    enum Kind {
        WATER("Turno de agua", "Las Agujas",new BlockPos(50,65,16),new BlockPos(48,65,16),6000,10000,10),
        INDUSTRY("Repuestos del turno", "Drenaje Sur",new BlockPos(50,65,184),new BlockPos(48,65,184),12000,17000,36),
        FOOD("Abastecimiento nocturno","La Fosa",new BlockPos(-28,65,96),new BlockPos(-30,65,96),18000,23000,12);
        final String title,area;final BlockPos terminal,approach;final int start,end,pay;
        Kind(String title,String area,BlockPos terminal,BlockPos approach,int start,int end,int pay){this.title=title;this.area=area;this.terminal=terminal;this.approach=approach;this.start=start;this.end=end;this.pay=pay;}
        String id(){return LinkPublicDirectory.PREFIX+"URBAN_EVENT_"+name();}
        String requirement(){return switch(this){
            case WATER->"2 botellas de agua potable (purificadas o entregadas voluntariamente)";
            case INDUSTRY->"2 CH y 1 EL T1 estándar de recuperación original";
            case FOOD->"2 cuerpos de rata T1 estándar de caza original";
        };}
        boolean regular(long tick){long t=tick%WorkshopLedger.DAY;return t>=start&&t<end;}
    }
    record Offer(Kind kind,long day,boolean emergency){}
    private final long[] last={-1,-1,-1};
    boolean settled(Kind k,long day){return last[k.ordinal()]>=day;}
    static boolean physical(ServerLevel level,Kind k){return physical(level,k,false);}
    static boolean physical(ServerLevel level,Kind k,boolean metro){var terminal=metro?MetroDistrict.eventTerminal(k):k.terminal;var approach=metro?MetroDistrict.eventApproach(k):k.approach;return level.hasChunkAt(terminal)&&level.getBlockState(terminal).is(Blocks.LODESTONE)&&DistrictMap.walkable(level,approach);}
    static String area(WorkshopLedger l,Kind k){return l.metroEnabled()?MetroDistrict.eventArea(k):k.area;}
    Offer offer(WorkshopLedger l,Kind k){
        if(!l.urbanEnabled()||!l.alphaOpened()||k==null)return null;
        long now=l.activeTicks(),day=now/WorkshopLedger.DAY;
        if(settled(k,day))return null;
        boolean emergency=k==Kind.WATER&&l.agriculture.drinkingStock()<=2;
        if(!k.regular(now)&&!emergency)return null;
        if(!l.urbanDemand(k))return null;
        return new Offer(k,day,emergency);
    }
    boolean mark(Offer o){
        if(o==null||settled(o.kind(),o.day()))return false;
        last[o.kind().ordinal()]=o.day();return true;
    }
    static ItemStack[] inputs(Container inv,int slots,Kind k){
        if(inv==null||slots<1||slots>inv.getContainerSize())return null;
        if(k==Kind.WATER)return InventoryOps.planExchange(inv,slots,new ItemStack[]{new ItemStack(WorkshopContent.FILTERED_WATER.get(),2)},new ItemStack[0]);
        var copy=IndustrialInventory.copy(inv,slots);if(copy==null)return null;
        Item[] items=k==Kind.INDUSTRY?new Item[]{WorkshopContent.SCRAP.get(),WorkshopContent.ELECTRONICS.get()}:new Item[]{WorkshopContent.RAT_CARCASS.get()};
        for(Item item:items){int left=item==WorkshopContent.ELECTRONICS.get()?1:2;
            for(int i=0;i<copy.getContainerSize()&&left>0;i++){
                var s=copy.getItem(i);if(!s.is(item)||!ResourceQuality.harvested(s)||ResourceQuality.tier(s)!=1||ResourceQuality.grade(s)!=ResourceQuality.STANDARD)continue;
                int n=Math.min(left,s.getCount());left-=n;var rem=s.copy();rem.shrink(n);copy.setItem(i,rem.isEmpty()?ItemStack.EMPTY:rem);
            }
            if(left>0)return null;
        }
        return IndustrialInventory.snapshot(copy);
    }
    static String state(WorkshopLedger l,Kind k){
        long now=l.activeTicks(),day=now/WorkshopLedger.DAY;
        var offer=l.urbanEvents.offer(l,k);
        if(offer!=null)return offer.emergency()?"Alerta de escasez · activo":"Turno activo";
        if(l.urbanEvents.settled(k,day))return "Liquidado hoy";
        if(k.regular(now))return "Sin demanda o caja disponible";
        return "Fuera del turno";
    }
    private static String hours(Kind k){
        return switch(k){case WATER->"06:00–10:00 (o escasez en cualquier turno)";case INDUSTRY->"12:00–17:00";case FOOD->"18:00–23:00";};
    }
    static String detail(WorkshopLedger l,Kind k){
        String stock=switch(k){case WATER->"Agua comunitaria: "+l.agriculture.drinkingStock()+"/12.";case INDUSTRY->"Taller: "+l.scrap()+" CH, "+l.electronics()+" EL.";case FOOD->"Comedor: "+l.rations()+" raciones; espacio de carne: "+l.freeRawFoodRoom()+".";};
        return hours(k)+" · "+area(l,k)+". "+k.requirement()+" por "+k.pay+" cr si hay demanda y cupo ordinario. "+stock+" Clic derecho en terminal para consultar; agachado para entregar. Una liquidación por día del distrito.";
    }
    static List<LinkPhoneView.Row> directory(WorkshopLedger l,double x,double y,double z,String tracking){
        if(!l.urbanEnabled())return List.of();var rows=new ArrayList<LinkPhoneView.Row>();
        for(var k:Kind.values()){var o=objective(l,k.id());rows.add(new LinkPhoneView.Row(o.id(),"event",k.title,state(l,k)+" · "+LinkTracking.detail3d(o,x,y,z),detail(l,k),false,false,o.id().equals(tracking)?"TRACKED":""));}
        return List.copyOf(rows);
    }
    static LinkMissionGuide.Objective objective(WorkshopLedger l,String id){
        if(!l.urbanEnabled()||id==null)return null;
        for(var k:Kind.values())if(k.id().equals(id))return new LinkMissionGuide.Objective(id,k.title,state(l,k)+" · "+k.requirement()+" · "+k.pay+" cr",l.metroEnabled()?MetroDistrict.eventApproach(k):k.approach,-1,"");
        return null;
    }
    static List<LinkInboxData.Notice> notices(WorkshopLedger l){
        var result=new ArrayList<LinkInboxData.Notice>();
        for(var k:Kind.values()){var o=l.urbanEvents.offer(l,k);if(o!=null)result.add(new LinkInboxData.Notice(switch(k){case WATER->LinkInboxData.Channel.URBAN_WATER;case INDUSTRY->LinkInboxData.Channel.URBAN_INDUSTRY;case FOOD->LinkInboxData.Channel.URBAN_FOOD;},k.name()+":"+o.day(),"Red del distrito",k.title+" · "+area(l,k)+" · "+k.requirement()+" · "+k.pay+" cr. Consulta Distrito."));}
        return List.copyOf(result);
    }
    static String bulletin(WorkshopLedger l){
        var active=new ArrayList<String>();for(var k:Kind.values()){var o=l.urbanEvents.offer(l,k);if(o!=null)active.add(k.title+(o.emergency()?" (escasez)":""));}
        return active.isEmpty()?"No hay turno público con necesidad confirmada.":"Turnos activos: "+String.join(", ",active)+". Consulta Distrito.";
    }
    public static void interact(PlayerInteractEvent.RightClickBlock event){
        if(!(event.getLevel() instanceof ServerLevel level)||!(event.getEntity() instanceof ServerPlayer p)||level!=level.getServer().overworld())return;
        var l=WorkshopLedger.get(level);if(!l.urbanEnabled())return;
        Kind k=null;for(var kind:Kind.values())if((l.metroEnabled()?MetroDistrict.eventTerminal(kind):kind.terminal).equals(event.getPos())){k=kind;break;}
        if(k==null||AlphaAdmission.maintenanceOperator(p))return;
        event.setCanceled(true);event.setCancellationResult(InteractionResult.CONSUME);
        if(event.getHand()!=InteractionHand.MAIN_HAND||!DistrictTalentRuntime.eligible(p)||!physical(level,k,l.metroEnabled())||!RecoveryWork.visible(p,l.metroEnabled()?MetroDistrict.eventTerminal(k):k.terminal,4.5))return;
        if(!p.isShiftKeyDown()){p.sendSystemMessage(Component.literal(k.title+" · "+state(l,k)+". "+detail(l,k)));return;}
        boolean ok=l.completeUrbanEvent(p.getUUID(),p.getInventory(),36,k);
        p.sendSystemMessage(Component.literal(ok?"RED DEL DISTRITO · Entrega liquidada, "+k.pay+" cr. El stock comunitario se ha actualizado.":"Entrega no disponible: "+state(l,k)+". Comprueba origen, espacio, materiales y cupo."));
    }
    CompoundTag save(){var t=new CompoundTag();for(var k:Kind.values())t.putLong(k.name(),last[k.ordinal()]);return t;}
    void load(CompoundTag t,long now){for(var k:Kind.values()){long d=t.contains(k.name())?t.getLong(k.name()):-1;if(d< -1||d>now/WorkshopLedger.DAY)throw new IllegalStateException("Invalid urban event day");last[k.ordinal()]=d;}}
}
