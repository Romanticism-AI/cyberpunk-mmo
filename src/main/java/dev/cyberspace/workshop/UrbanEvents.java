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
    private final int[] count=new int[Kind.values().length];
    private final java.util.EnumMap<Kind,java.util.Set<UUID>> participants=new java.util.EnumMap<>(Kind.class);
    static final int METRO_DAILY_LIMIT=3;
    boolean settled(Kind k,long day){return last[k.ordinal()]>=day;}
    boolean settled(Kind k,long day,boolean metro){return !metro?settled(k,day):last[k.ordinal()]>day||last[k.ordinal()]==day&&count[k.ordinal()]>=METRO_DAILY_LIMIT;}
    int remaining(Kind k,long day,boolean metro){return settled(k,day,metro)?0:!metro?1:last[k.ordinal()]==day?METRO_DAILY_LIMIT-count[k.ordinal()]:METRO_DAILY_LIMIT;}
    static boolean physical(ServerLevel level,Kind k){return physical(level,k,false);}
    static boolean physical(ServerLevel level,Kind k,boolean metro){var terminal=metro?MetroDistrict.eventTerminal(k):k.terminal;var approach=metro?MetroDistrict.eventApproach(k):k.approach;return level.hasChunkAt(terminal)&&level.getBlockState(terminal).is(Blocks.LODESTONE)&&DistrictMap.walkable(level,approach);}
    static String area(WorkshopLedger l,Kind k){return l.metroEnabled()?MetroDistrict.eventArea(k):k.area;}
    Offer offer(WorkshopLedger l,Kind k){
        if(!l.urbanEnabled()||!l.alphaOpened()||k==null)return null;
        long now=l.activeTicks(),day=now/WorkshopLedger.DAY;
        if(settled(k,day,l.metroEnabled()))return null;
        boolean emergency=k==Kind.WATER&&l.agriculture.drinkingStock()<=2;
        if(!k.regular(now)&&!emergency)return null;
        if(!l.urbanDemand(k))return null;
        return new Offer(k,day,emergency);
    }
    boolean mark(Offer o){
        if(o==null||settled(o.kind(),o.day()))return false;
        last[o.kind().ordinal()]=o.day();count[o.kind().ordinal()]=1;return true;
    }
    /** Same stock and treasury checks occur in WorkshopLedger before settlement.
     * V7 accepts at most three distinct accounts per type/day, no synthetic demand. */
    boolean mark(Offer o,UUID id,boolean metro){
        if(!metro)return mark(o);
        if(o==null||id==null||settled(o.kind(),o.day(),true))return false;
        var k=o.kind();int i=k.ordinal();
        if(last[i]<o.day()){last[i]=o.day();count[i]=0;participants.remove(k);}
        var people=participants.computeIfAbsent(k,ignored->new java.util.HashSet<>());
        if(!people.add(id))return false;
        count[i]++;return true;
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
        if(l.urbanEvents.settled(k,day,l.metroEnabled()))return "Cupo del distrito liquidado hoy";
        if(k.regular(now))return "Sin demanda o caja disponible";
        return "Fuera del turno";
    }
    private static String hours(Kind k){
        return switch(k){case WATER->"06:00–10:00 (o escasez en cualquier turno)";case INDUSTRY->"12:00–17:00";case FOOD->"18:00–23:00";};
    }
    static String detail(WorkshopLedger l,Kind k){
        String stock=switch(k){case WATER->"Agua comunitaria: "+l.agriculture.drinkingStock()+"/12.";case INDUSTRY->"Taller: "+l.scrap()+" CH, "+l.electronics()+" EL.";case FOOD->"Comedor: "+l.rations()+" raciones; espacio de carne: "+l.freeRawFoodRoom()+".";};
        return hours(k)+" · "+area(l,k)+". "+k.requirement()+" por "+k.pay+" cr si hay demanda y cupo ordinario. "+stock+" Clic derecho en terminal para consultar; agachado para entregar. "+(l.metroEnabled()?"Hasta tres entregas por tipo y día del distrito, una por cuenta y tipo. Cupo restante: "+l.urbanEvents.remaining(k,l.activeTicks()/WorkshopLedger.DAY,true)+".":"Una liquidación por día del distrito.");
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
        if(l.metroEnabled()&&l.alphaOpened()&&l.metroMeals.marketShortage(l.activeTicks()))result.add(new LinkInboxData.Notice(LinkInboxData.Channel.CALDERAS_SHORTAGE,"calderas:"+l.activeTicks()/WorkshopLedger.DAY,"Luma · Calderas",marketAlert(l)));
        if(l.metroEnabled()&&l.alphaOpened()&&l.workHours()&&l.metroSubstation.open()){
            long day=l.activeTicks()/WorkshopLedger.DAY;
            if(!l.metroSubstation.operational())result.add(new LinkInboxData.Notice(LinkInboxData.Channel.SUBSTATION_MAINTENANCE,"maintenance:"+day,"Iria · Subestación 09","Calibración agotada tras seis lotes entregados. Mecánico R2: un kit, 65 cr; el acceso público sigue abierto."));
            else if(l.substationDemand()||l.metroSubstation.prepared()&&l.metroSubstation.carrier()==null)result.add(new LinkInboxData.Notice(LinkInboxData.Channel.SUBSTATION_DEMAND,"components:"+day,"Iria · Subestación 09",l.metroSubstation.prepared()?"Lote certificado en espera de repartidor. 40 cr al entregar en Fundición tras báscula.":"Fundición necesita componentes: comerciante, 3 EL T1 originales estándar por 60 cr."));
        }
        if(l.metroEnabled()&&l.alphaOpened()&&l.workHours()&&(l.triageDemand()||l.metroTriage.prepared()&&l.metroTriage.carrier()==null))result.add(new LinkInboxData.Notice(LinkInboxData.Channel.TRIAGE_SUPPLY,"triage:"+l.activeTicks()/WorkshopLedger.DAY,"Amal · Bajo Puente","Triaje necesita suministros estériles. Ciro: cuatro unidades selladas, báscula oeste y entrega con Soren. 40 cr por flete."));
        if(l.metroEnabled()&&l.alphaOpened()&&l.workHours()){
            long day=l.activeTicks()/WorkshopLedger.DAY;
            if(l.metroTrauma.available())result.add(new LinkInboxData.Notice(LinkInboxData.Channel.TRAUMA_SUPPLY,"trauma:supply:"+day,"Nadia · Trauma Team","Consignación corporativa financiada: cuatro paquetes, Ciro y báscula este. 32 cr por entrega."));
            if(l.metroTrauma.canPrepare())result.add(new LinkInboxData.Notice(LinkInboxData.Channel.TRAUMA_PREP,"trauma:prep:"+day,"Keira · Trauma Team","Se necesitan matasanos acreditados para preparar paquetes recibidos. 12 cr por dos unidades."));
        }
        if(l.metroEnabled()&&l.alphaOpened()&&l.workHours())for(var r:MetroNeighborhoodWater.Route.values()){
            boolean supply=l.neighborhoodWaterDemand(r);int waiting=l.metroNeighborhoodWater.shortage(r);
            if(!supply&&waiting==0)continue;
            var channel=r==MetroNeighborhoodWater.Route.BRIDGE?LinkInboxData.Channel.NEIGHBORHOOD_BRIDGE:LinkInboxData.Channel.NEIGHBORHOOD_COURT;
            result.add(new LinkInboxData.Notice(channel,"water:"+r.name()+":"+l.activeTicks()/WorkshopLedger.DAY+":"+(supply?"funded":"waiting"),r.attendant+" · "+r.label,(waiting>0?"Residentes sin agua al llegar al puesto: "+waiting+". ":"")+(supply?"Reparto financiado de dos botellas con Niko por "+r.wage+" cr.":"No hay lote libre financiado; se conserva la reserva central.")));
        }
        if(l.metroEnabled()&&l.alphaOpened()&&l.workHours()&&l.customsDemand())result.add(new LinkInboxData.Notice(LinkInboxData.Channel.CUSTOMS_HELD,"customs:"+l.activeTicks()/WorkshopLedger.DAY,"Darío · Aduana","Consignación EL T2 de Puerto Seco retenida. Comerciante sin alerta ni reputación negativa: revisión 14 cr."));
        if(l.metroEnabled()&&l.alphaOpened()&&l.workHours()&&l.metroWalkway.requested()&&!l.metroWalkway.open()&&l.housingFunds()>=MetroWalkway.PAY+MetroWalkway.RESERVE)result.add(new LinkInboxData.Notice(LinkInboxData.Channel.WALKWAY_WORK,"walkway:"+l.metroWalkway.completed(),"Tania · Ventilación","Obra vecinal financiada: tramo "+(l.metroWalkway.completed()+1)+"/2. Mecánico R2, un kit, 65 cr."));
        if(l.metroEnabled())for(var site:MetroCrime.Site.values())if(l.metroIncidents.active(site,l.activeTicks())){var loss=l.metroIncidents.get(site);result.add(new LinkInboxData.Notice(LinkInboxData.Channel.METRO_LOSS,"loss:"+loss.key(),"Red del distrito",MetroIncidents.label(site,loss)+" · "+l.metroIncidents.status(site,l.activeTicks())+". Devuelve mercancía identificada sin recompensa o consulta reposición legal remunerada en el depósito durante el turno comercial."));}
        if(l.metroEnabled()&&l.alphaOpened()&&MetroSocialRun.registration(l.activeTicks()))result.add(new LinkInboxData.Notice(LinkInboxData.Channel.SOCIAL_EVENING,"social:"+l.activeTicks()/WorkshopLedger.DAY,"Lex · Frecuencia Cero","Inscripciones abiertas: circuito cooperativo a pie por Bajo Puente, Calderas y Patios de Turno. También Sincronía, dos consolas y seis rondas. Entrada libre; sin profesión ni salario."));
        return List.copyOf(result);
    }
    private static String marketAlert(WorkshopLedger l){
        var r=MetroMeals.Route.CALDERAS;var s=l.metroMeals.shipment(r);
        return "Calderas · escasez en el turno de comidas. "+l.metroMeals.stock(r)+"/"+MetroMeals.CAP+" raciones. "+(s!=null?(s.owner()==null?"Lote preparado con Ivo; busca transporte.":"Lote en tránsito; esperamos entrega."):"Cocina y logística: consulta la oferta real de reparto.")+" /district metro meals calderas.";
    }
    static String bulletin(WorkshopLedger l){
        var active=new ArrayList<String>();for(var k:Kind.values()){var o=l.urbanEvents.offer(l,k);if(o!=null)active.add(k.title+(o.emergency()?" (escasez)":""));}
        if(l.metroEnabled()&&l.metroMeals.marketShortage(l.activeTicks()))active.add("Escasez de comidas en Calderas");
        if(l.metroEnabled()&&l.workHours()&&l.metroWalkway.requested()&&!l.metroWalkway.open()&&l.housingFunds()>=MetroWalkway.PAY+MetroWalkway.RESERVE)active.add("Obra vecinal del Pasaje de Servicio");
        if(l.metroEnabled())for(var site:MetroCrime.Site.values())if(l.metroIncidents.active(site,l.activeTicks()))active.add("Inspección local · "+MetroIncidents.label(site));
        if(l.workHours()&&l.customsDemand())active.add("Consignación retenida en Aduana");
        if(l.workHours()&&l.triageDemand())active.add("Abastecimiento sanitario de Bajo Puente");
        if(l.metroEnabled()&&l.workHours())for(var r:MetroNeighborhoodWater.Route.values())if(l.neighborhoodWaterDemand(r)||l.metroNeighborhoodWater.shortage(r)>0)active.add("Agua vecinal · "+r.label);
        if(l.metroEnabled()&&l.workHours()&&l.metroTrauma.available())active.add("Consignación de Trauma Team");
        if(l.metroEnabled()&&l.workHours()&&l.metroTrauma.canPrepare())active.add("Preparación clínica corporativa");
        if(l.metroEnabled()&&l.workHours()&&l.metroSubstation.open()&&!l.metroSubstation.operational())active.add("Calibración eléctrica agotada");
        else if(l.workHours()&&l.substationDemand())active.add("Demanda de componentes certificados");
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
    CompoundTag save(){
        var t=new CompoundTag();
        for(var k:Kind.values()){
            int i=k.ordinal();t.putLong(k.name(),last[i]);t.putInt(k.name()+"Count",count[i]);
            var people=new CompoundTag();participants.getOrDefault(k,java.util.Set.of()).forEach(id->people.putBoolean(id.toString(),true));t.put(k.name()+"People",people);
        }
        return t;
    }
    void load(CompoundTag t,long now){
        participants.clear();
        for(var k:Kind.values()){
            int i=k.ordinal();long d=t.contains(k.name())?t.getLong(k.name()):-1;
            if(d< -1||d>now/WorkshopLedger.DAY)throw new IllegalStateException("Invalid urban event day");
            last[i]=d;count[i]=t.contains(k.name()+"Count")?t.getInt(k.name()+"Count"):d<0?0:1;
            if(count[i]<0||count[i]>METRO_DAILY_LIMIT||d<0&&count[i]!=0||d>=0&&count[i]==0)throw new IllegalStateException("Invalid urban event count");
            var people=t.getCompound(k.name()+"People");var ids=new java.util.HashSet<UUID>();
            for(String key:people.getAllKeys())if(people.getBoolean(key))ids.add(UUID.fromString(key));
            if(!ids.isEmpty()&&ids.size()!=count[i])throw new IllegalStateException("Invalid urban event participants");
            if(!ids.isEmpty())participants.put(k,ids);
        }
    }
}
