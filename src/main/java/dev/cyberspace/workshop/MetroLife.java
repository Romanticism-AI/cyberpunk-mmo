package dev.cyberspace.workshop;

import java.util.List;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import dev.cyberspace.core.CombatRules.Weapon;

/** Satellite services share existing ledgers; no second copy of municipal stocks. */
public final class MetroLife {
    private MetroLife(){}
    record Residence(int x,int z,int first,int floors,String label){}
    static final List<Residence> HOMES=List.of(new Residence(-192,-64,21,6,"LB"),new Residence(-320,-192,45,1,"BP"),new Residence(448,0,49,1,"PS"),new Residence(-128,-128,53,2,"CV"));
    static BlockPos p(int x,int z){return new BlockPos(x,65,z);}
    static final BlockPos SPAWN=p(-160,-24);
    static final BlockPos FOOD=p(-160,-36),ARMORY=p(-160,-28),MARKET=p(-352,100);
    static final BlockPos CLINIC_DESK=p(-288,-152),CLINIC_BENCH=p(-288,-150),WASTE_DESK=p(32,420),SUMP_DESK=p(-288,348);
    static final List<BlockPos> DESKS=List.of(p(-158,-32),p(-286,-160),p(482,32),p(-94,-96));
    static Residence residence(int id){return HOMES.stream().filter(h->id>=h.first&&id<h.first+4*h.floors).findFirst().orElse(null);}
    static String label(int id){var h=residence(id);return h==null?"?":h.label+"-"+(id-h.first+1);}
    static HousingService.Unit unit(int id){
        var h=residence(id);if(h==null)return null;int local=id-h.first,f=local/4,room=local%4;
        int bx=h.x+(room%2==0?16:48),bz=h.z+(room<2?14:52),y=70+f*5;
        return new HousingService.Unit(id,new BlockPos(bx,y,bz),new BlockPos(bx+3,y,bz-2),new BlockPos(bx,y,h.z+(room<2?20:44)));
    }
    static BlockPos reception(int id){var h=residence(id);return h==null?p(48,96):DESKS.get(HOMES.indexOf(h));}
    static boolean nearResidence(Vec3 pos){return HOMES.stream().anyMatch(h->within(pos,h));}
    static boolean nearUnit(Vec3 pos,int id){var h=residence(id);return h!=null&&within(pos,h);}
    static boolean within(Vec3 pos,Residence h){return pos.x>=h.x&&pos.x<h.x+64&&pos.z>=h.z&&pos.z<h.z+64&&pos.y>=65&&pos.y<101;}
    static boolean fixture(ServerLevel l,BlockPos p){return l.hasChunkAt(p)&&l.getBlockState(p).is(Blocks.LODESTONE);}
    static boolean at(ServerPlayer player,BlockPos p){
        var level=player.serverLevel();var ledger=WorkshopLedger.get(level);
        return ledger.metroEnabled()&&ledger.alphaOpened()&&!ledger.metroProvisioning()&&DistrictTalentRuntime.eligible(player)&&fixture(level,p)&&RecoveryWork.visible(player,p,4.5);
    }
    static boolean atHousing(ServerPlayer p,int id){return staffed(p,reception(id));}
    static boolean atArmory(ServerPlayer p){return staffed(p,ARMORY)&&!WorkshopLedger.get(p.serverLevel()).security.flagged(p.getUUID(),WorkshopLedger.get(p.serverLevel()).activeTicks());}
    static String validate(ServerLevel level,boolean bound){
        for(var pos:List.of(MetroDistrict.p(-224,352),MetroDistrict.p(288,-160),MetroDistrict.p(416,32),MetroDistrict.p(-224,-32),MetroDistrict.p(-96,-32),MetroDistrict.p(352,352),p(-96,-96),p(544,96),p(-352,96)))if(!DistrictMap.walkable(level,pos))return "Subzona industrial obstruida: "+pos.toShortString();
        if(!DistrictMap.walkable(level,SPAWN))return "Llegada V8 no transitable.";
        var sites=new ArrayList<>(DESKS);sites.addAll(List.of(FOOD,ARMORY,MARKET,CLINIC_DESK,WASTE_DESK,SUMP_DESK));sites.addAll(MetroCollective.terminals());sites.addAll(MetroImportService.terminals());sites.add(MetroFoundryService.BENCH);sites.addAll(MetroMealService.terminals());
        for(var site:MetroCrime.Site.values())sites.add(site.pos);sites.add(MetroNightExchange.DESK);sites.add(MetroPlayerMarket.DESK);sites.add(MetroPlayerMarket.PICKUP);sites.add(MetroTrauma.DESK);sites.add(MetroTrauma.BENCH);sites.add(MetroSocialRun.DESK);for(var side:MetroPulseGame.Side.values()){sites.add(side.terminal);if(!DistrictMap.walkable(level,side.terminal.south()))return "Consola recreativa obstruida: "+side.desk;}for(var pos:List.of(MetroSocialRun.START,MetroSocialRun.WEST,MetroSocialRun.WEST_MARKET,MetroSocialRun.EAST,MetroSocialRun.MEET))if(!DistrictMap.walkable(level,pos))return "Circuito recreativo obstruido: "+pos.toShortString();for(var route:MetroNeighborhoodWater.Route.values()){sites.add(route.terminal);if(!DistrictMap.walkable(level,route.terminal.south()))return "Puesto vecinal obstruido: "+route.label;}
        if(!level.hasChunkAt(CLINIC_BENCH)||!level.getBlockState(CLINIC_BENCH).is(Blocks.SMITHING_TABLE)||!DistrictMap.walkable(level,CLINIC_BENCH.south()))return "Clínica de Bajo Puente incompleta.";
        for(var pos:sites)if(!fixture(level,pos))return "Falta puesto V8: "+pos.toShortString();
        for(var e:EMPLOYEES){
            var routine=MetroPopulation.byKey(e.key);
            if(!DistrictMap.walkable(level,e.station)||!DistrictMap.walkable(level,e.rest)||routine!=null&&!DistrictMap.walkable(level,routine.social()))return "Ruta de habitante incompleta: "+e.name;
        }
        for(int id=21;id<=HousingService.MAX;id++){
            var u=unit(id);
            if(!HousingService.ready(level,u)||!DistrictMap.walkable(level,u.entrance())||!bound&&!HousingService.allocatable(level,u))return "Vivienda V8 incompleta: "+label(id);
        }
        var gallery=MetroMicrozones.validate(level,false);if(gallery!=null)return gallery;
        var sorting=MetroSorting.validate(level,false);if(sorting!=null)return sorting;
        var substation=MetroSubstation.validate(level,false);if(substation!=null)return substation;
        var triage=MetroTriage.validate(level,false);if(triage!=null)return triage;
        var customs=MetroCustoms.validate(level,false);if(customs!=null)return customs;
        var walkway=MetroWalkway.validate(level,0);if(walkway!=null)return walkway;
        var capital=MetroCapital.validate(level);if(capital!=null)return capital;
        var meals=MetroMealService.validate(level);if(meals!=null)return meals;
        var imports=MetroImportService.validate(level);if(imports!=null)return imports;
        var freight=MetroFreight.validate(level);if(freight!=null)return freight;var utility=MetroUtility.validate(level);if(utility!=null)return utility;var passage=MetroPassage.validate(level);return passage!=null?passage:MetroPassage.validateEast(level,false);
    }
    static int execute(ServerPlayer p,String action,String item){
        var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();
        if(!l.metroEnabled()||!DistrictTalentRuntime.eligible(p))return say(p,"Servicios metropolitanos no disponibles.",false);
        switch(action){
            case "district" -> {return MetroAtlas.execute(p,item);}
            case "freight" -> {return MetroFreight.execute(p,item);}
            case "supply" -> {return MetroImportService.execute(p,item);}
            case "export" -> {return MetroExport.execute(p,item);}
            case "foundry" -> {return MetroFoundryService.execute(p,item);}
            case "meals" -> {return MetroMealService.execute(p,item);}
            case "kits" -> {return MetroKitFreight.execute(p,item);}
            case "gallery" -> {return MetroMicrozones.execute(p,item);}
            case "sorting" -> {return MetroSortingService.execute(p,item);}
            case "substation" -> {return MetroSubstationService.execute(p,item);}
            case "social" -> {return MetroSocialService.command(p,item);}
            case "waternet" -> {return MetroNeighborhoodRows.command(p,item);}
            case "trauma" -> {return MetroTraumaService.execute(p,item);}
            case "triage" -> {return MetroTriageService.execute(p,item);}
            case "customs" -> {return MetroCustomsService.execute(p,item);}
            case "walkway" -> {return MetroWalkwayService.execute(p,item);}
            case "night" -> {return MetroNightService.execute(p,item);}
            case "exchange" -> {return MetroPlayerMarketService.execute(p,item);}
            case "pump" -> {return MetroUtility.execute(p,item);}
            case "relay" -> {return MetroCollective.execute(p,item);}
            case "food" -> {if(!at(p,FOOD)||l.workHours()&&!staffed(p,FOOD))return say(p,"Acércate al dispensario de Los Bloques.",false);
                var r=l.buyRation(id,p.getInventory(),36);return say(p,"Comedor satélite · "+r,r==WorkshopLedger.Trade.BOUGHT);}
            case "aid","water" -> {if(!staffed(p,FOOD))return say(p,"Visita el comedor de Los Bloques durante atención.",false);
                var r=l.drinkingTrade(id,p.getInventory(),36,action.equals("aid"));return say(p,"Comedor · "+r,r==WorkshopLedger.Trade.BOUGHT);}
            case "fence" -> {if(!SalvageService.accessible(p))return say(p,"Consulta a los Chatarreros S02 durante su turno con la mercancía en mano.",false);
                boolean ok=l.metroFence(id,p.getInventory(),36,p.getInventory().selected);
                return say(p,ok?"Chatarreros · mercancía aceptada, créditos de caja y afinidad.":"Mercancía, afiliación, capacidad o fondos no válidos.",ok);}
            case "market" -> {if(!staffed(p,MARKET))return say(p,"Acércate a Calderas durante el turno.",false);
                var selected=switch(item){case "scrap"->WorkshopContent.SCRAP.get();case "electronics"->WorkshopContent.ELECTRONICS.get();case "repair"->WorkshopContent.REPAIR_KIT.get();default->null;};
                if(selected==null)return say(p,"/district metro market scrap|electronics|repair · compra del inventario comercial compartido.",true);
                var r=l.buyMaterial(id,p.getInventory(),36,selected);return say(p,"Mercado · "+r,r==WorkshopLedger.Trade.BOUGHT);}
            case "sell" -> {if(!staffed(p,MARKET))return say(p,"Acércate a Calderas durante el turno.",false);
                var r=l.sell(id,p.getInventory(),36,p.getMainHandItem().getItem());return say(p,"Mercado · "+r,r==WorkshopLedger.Trade.SOLD);}
            case "armory" -> {if(!atArmory(p))return say(p,"Armería de Los Bloques: horario de trabajo, sin alerta activa.",false);
                if(item.isBlank())return say(p,"Encargos de equipo: "+java.util.Arrays.stream(Weapon.values()).map(w->w.id).toList()+" · /district metro armory <id>. Planos, materiales, nivel y precio del taller.",true);
                var w=java.util.Arrays.stream(Weapon.values()).filter(v->v.id.equals(item)).findFirst().orElse(null);
                return EquipmentCommission.start(p,w);}
            case "restitution" -> {
                for(var site:MetroCrime.Site.values())if(at(p,MetroIncidents.control(site,l.metroIncidents.get(site)))){
                    if("replace".equals(item)){boolean ok=l.replaceIncident(id,p.getInventory(),36,p.getInventory().selected,site);return say(p,ok?l.metroIncidents.status(site,l.activeTicks()):"Reposición no disponible: origen, oficio, caja y capacidad.",ok);}
                    if(!"return".equals(item))return say(p,MetroIncidents.label(site)+" · "+l.metroIncidents.status(site,l.activeTicks())+" · /district metro restitution return o replace con la mercancía en mano.",true);
                    boolean ok=l.restitute(id,p.getInventory(),36,p.getInventory().selected,site);
                    return say(p,ok?"Mercancía devuelta al stock local. "+l.metroIncidents.status(site,l.activeTicks()):"Sin devolución válida: turno comercial, expediente vigente, origen exacto y espacio real.",ok);
                }
                return say(p,"Acércate al depósito afectado.",false);}
            case "raid" -> {
                for(var site:MetroCrime.Site.values())if(at(p,site.pos)){
                    boolean witnessed=p.serverLevel().getEntitiesOfClass(MilitechGuard.class,p.getBoundingBox().inflate(12),g->g.isAlive()&&g.distanceToSqr(p)<=144&&g.hasLineOfSight(p)).size()>0;
                    if(l.affinity.member(id)==FactionAffinity.Faction.MILITECH||l.metroCustody.active(site,false,l.activeTicks()))return say(p,"Depósito protegido por custodia o por tu propio contrato de afiliación. Las calles siguen abiertas.",false);
                    boolean ok=l.metroTheft(id,p.getInventory(),36,site,witnessed);
                    return say(p,ok?(witnessed?"Mercancía sustraída. Un guardia te ha visto: alerta Militech activa.":"Mercancía sustraída. La pérdida se registra; reputación con Militech reducida."):"Sin oportunidad: turno nocturno, stock, espacio y cupos requeridos.",ok);
                }
                return say(p,"No hay depósito accesible aquí.",false);}
            default -> {return say(p,"/district metro district|freight|supply|foundry|export|meals|kits|gallery|sorting|substation|triage|trauma|customs|walkway|night|exchange|pump|relay|food|aid|water|market|sell|armory|raid|restitution|fence · requiere presencia física. Viviendas: /district housing y /district rent <unidad>.",true);}
        }
    }
    record Employee(String key,String name,BlockPos terminal,BlockPos station,BlockPos rest){}
    static final List<Employee> EMPLOYEES=List.of(
        new Employee("LB_ADMIN","Lena · Administración",DESKS.get(0),p(-157,-32),p(-151,-32)),
        new Employee("LB_FOOD","Omar · Comedor",FOOD,p(-159,-36),p(-153,-36)),
        new Employee("LB_ARMORY","Kira · Armería",ARMORY,p(-159,-28),p(-153,-28)),
        new Employee("CAL_TRADE","Tess · Comercio",MARKET,p(-351,100),p(-351,108)),
        new Employee("BP_ADMIN","Mina · Administración",DESKS.get(1),p(-285,-160),p(-279,-160)),
        new Employee("PS_ADMIN","Dax · Administración",DESKS.get(2),p(483,32),p(489,32)),
        new Employee("WORKS_WEST","Inez · Inventario de demolición",MetroCapital.DEPOTS.get(0),p(-287,416),p(-282,416)),
        new Employee("WORKS_NORTH","Noa · Inventario corporativo",MetroCapital.DEPOTS.get(1),p(353,-96),p(358,-96)),
        new Employee("WORKS_EAST","León · Carga industrial",MetroCapital.DEPOTS.get(2),p(481,96),p(486,96)),
        new Employee("BP_CLINIC","Iris Vega · Clínica de barrio",CLINIC_DESK,p(-287,-152),p(-282,-152)),
        new Employee("WATER_DISPATCH","Sira · Distribución de agua",MetroDistrict.eventTerminal(UrbanEvents.Kind.WATER),p(35,-160),p(39,-160)),
        new Employee("PUMP_MAINT","Niko · Bombas y válvulas",MetroUtility.PUMP,p(33,-92),p(38,-92)),
        new Employee("FOUNDRY_SHIFT","Rhea · Jefa de turno",MetroDistrict.eventTerminal(UrbanEvents.Kind.INDUSTRY),p(355,288),p(359,288)),
        new Employee("WEIGH_EAST","Oren · Control de carga",MetroCollective.SCALE,p(417,228),p(422,228)),
        new Employee("WASTE_GUIDE","Fenn · Clasificación",WASTE_DESK,p(33,420),p(36,420)),
        new Employee("SUMP_GUIDE","Vico · Recuperador",SUMP_DESK,p(-287,348),p(-282,348)),
        new Employee("IMPORT_DISPATCH","Ciro · Aduana de mercancías",MetroRecovery.ORIGIN,p(481,104),p(486,104)),
        new Employee("IMPORT_DOCK","Nara · Recepción de componentes",MetroRecovery.Route.DOCK.dest,p(481,48),p(485,48)),
        new Employee("FOUNDRY_BENCH","Bram · Mecánico industrial",MetroFoundryService.BENCH,p(353,300),p(357,300)),
        new Employee("FOUNDRY_MEALS","Eda · Comedor obrero",MetroMeals.Route.FOUNDRY.terminal,p(353,312),p(357,312)),
        new Employee("DOCK_MEALS","Milo · Comedor de estibadores",MetroMeals.Route.DOCK.terminal,p(481,112),p(486,112)),
        new Employee("COURT_ADMIN","Tania · Administración de vecinos",DESKS.get(3),p(-93,-96),p(-87,-96)),
        new Employee("GALLERY_SURVEY","Lázaro · Inspector de conducciones",MetroMicrozones.SURVEY,p(80,-166),p(84,-166)),
        new Employee("GALLERY_WATER","Elena · Encargada de reserva",MetroMicrozones.WATER,p(80,-177),p(84,-177)),
        new Employee("GALLERY_PIPE","Rita · Operaria de tuberías",MetroMicrozones.SURVEY,p(95,-158),p(95,-152)),
        new Employee("GALLERY_CIVIL","Gael · Vecino del Reservorio",MetroMicrozones.SURVEY,p(99,-158),p(99,-152)),
        new Employee("CAL_PORTER","Simón · Mozo de Calderas",MARKET,p(-354,96),p(-358,96)),
        new Employee("DOCK_PORTER","Yara · Estibadora",MetroRecovery.ORIGIN,p(476,104),p(476,108)),
        new Employee("CIV_LB_1","Jano · Vecino de Los Bloques",DESKS.get(0),p(-160,-16),p(-160,-8)),
        new Employee("CIV_LB_2","Nuri · Vecina de Los Bloques",DESKS.get(0),p(-164,-16),p(-164,-8)),
        new Employee("CIV_COURT","Mael · Vecino de Ventilación",DESKS.get(3),p(-96,-78),p(-96,-74)),
        new Employee("CIV_CLINIC","Eloísa · Vecina de Bajo Puente",CLINIC_DESK,p(-288,-140),p(-288,-144)),
        new Employee("CIV_CAL","Bastián · Clasificador de carga",MARKET,p(-352,80),p(-352,76)),
        new Employee("CIV_SUMP","Silas · Desmontador",SUMP_DESK,p(-288,368),p(-288,372)),
        new Employee("CIV_WASTE","Runa · Clasificadora",WASTE_DESK,p(32,432),p(32,436)),
        new Employee("CIV_CORP","Vera Sol · Operaria eléctrica",MetroCapital.DEPOTS.get(1),p(288,-176),p(288,-180)),
        new Employee("CIV_FOUNDRY","Dima · Auxiliar de Fundición",MetroFoundryService.BENCH,p(352,276),p(352,272)),
        new Employee("CIV_DOCK","Tadeo · Estibador",MetroRecovery.ORIGIN,p(480,16),p(480,12)),
        new Employee("SORTING_DESK","Vesta · Supervisora de clasificación",MetroSorting.DESK,p(-366,351),p(-363,351)),
        new Employee("SORTING_BENCH","Nadir · Operario de clasificación",MetroSorting.BENCH,p(-366,334),p(-363,334)),
        new Employee("SORTING_YARD","Uma · Recuperadora",MetroSorting.DESK,p(-373,356),p(-369,356)),
        new Employee("CAL_MEALS","Luma · Puesto de comida",MetroMeals.Route.CALDERAS.terminal,p(-368,110),p(-369,116)),
        new Employee("SUBSTATION_DESK","Arel · Supervisor eléctrico",MetroSubstation.DESK,p(402,-161),p(407,-161)),
        new Employee("SUBSTATION_BENCH","Iria · Certificadora industrial",MetroSubstation.BENCH,p(402,-175),p(407,-175)),
        new Employee("SUBSTATION_YARD","Celia · Vigilante de instalaciones",MetroSubstation.DESK,p(417,-158),p(421,-158)),
        new Employee("TRIAGE_DESK","Amal · Coordinadora sanitaria",MetroTriage.DESK,p(-300,-98),p(-295,-98)),
        new Employee("TRIAGE_BENCH","Soren · Auxiliar de triaje",MetroTriage.BENCH,p(-300,-112),p(-295,-112)),
        new Employee("TRIAGE_CIVIL","Nerea · Vecina desplazada",MetroTriage.DESK,p(-279,-92),p(-275,-92)),
        new Employee("CUSTOMS_DESK","Belén · Administradora de aduana",MetroCustoms.DESK,p(528,28),p(533,28)),
        new Employee("CUSTOMS_STORE","Darío · Revisor de consignaciones",MetroCustoms.STORE,p(528,15),p(533,15)),
        new Employee("CUSTOMS_CIVIL","Nahir · Transportista de patio",MetroCustoms.DESK,p(550,29),p(554,29)),
        new Employee("WALKWAY_NORTH","Lior · Mantención de patios",MetroWalkway.NORTH,p(-111,-47),p(-108,-47)),
        new Employee("WALKWAY_SOUTH","Dalia · Mantención de pasajes",MetroWalkway.SOUTH,p(-111,-42),p(-108,-42)),
        new Employee("NIGHT_BROKER","Risco · Reparador",MetroNightExchange.DESK,p(-241,-13),p(-246,-9)),
        new Employee("NIGHT_CIVIL","Zaira · Vecina del pasaje",MetroNightExchange.DESK,p(-235,-12),p(-235,-8)),
        new Employee("PLAYER_MARKET_DESK","Alma · Depósito de lotes",MetroPlayerMarket.DESK,p(-365,150),p(-371,152)),
        new Employee("PLAYER_MARKET_PICKUP","Eren · Entrega de lotes",MetroPlayerMarket.PICKUP,p(-341,150),p(-335,152)),
        new Employee("TRAUMA_DESK","Nadia · Trauma Team",MetroTrauma.DESK,p(339,-230),p(343,-230)),
        new Employee("TRAUMA_BENCH","Keira · Trauma Team",MetroTrauma.BENCH,p(339,-239),p(343,-239)),
        new Employee("NW_BRIDGE","Asha · Agua de Bajo Puente",MetroNeighborhoodWater.Route.BRIDGE.terminal,p(-265,-110),p(-263,-108)),
        new Employee("NW_COURT","Yun · Agua de Ventilación",MetroNeighborhoodWater.Route.COURT.terminal,p(-74,-105),p(-73,-107)),
        new Employee("SOCIAL_HOST","Lex · Frecuencia Cero",MetroSocialRun.DESK,p(-204,-54),p(-201,-56)));
    static boolean staffed(ServerPlayer p,BlockPos terminal){return staffedAt(p,terminal,false);}
    static boolean socialStaffed(ServerPlayer p){return staffedAt(p,MetroSocialRun.DESK,true);}
    static boolean nightStaffed(ServerPlayer p,BlockPos terminal){return terminal.equals(MetroNightExchange.DESK)&&staffedAt(p,terminal,true);}
    private static boolean staffedAt(ServerPlayer p,BlockPos terminal,boolean night){
        if(!at(p,terminal))return false;
        var l=WorkshopLedger.get(p.serverLevel());if(night?!(terminal.equals(MetroSocialRun.DESK)?MetroSocialRun.hours(l.activeTicks()):MetroNightExchange.hours(l.activeTicks())):!l.workHours()||terminal.equals(MetroNightExchange.DESK)||terminal.equals(MetroSocialRun.DESK))return false;
        for(int i=0;i<EMPLOYEES.size();i++){
            var e=EMPLOYEES.get(i);if(!terminal.equals(e.terminal))continue;
            var id=l.metroEmployees[i];if(id==null)return false;
            var npc=p.serverLevel().getEntity(id);
            return npc instanceof dev.cyberspace.game.StreetNpc n&&n.isAlive()&&n.position().distanceToSqr(Vec3.atBottomCenterOf(e.station))<=2.25&&p.distanceToSqr(n)<=36&&p.hasLineOfSight(n);
        }
        return false;
    }
    static boolean employeePresent(ServerLevel level,WorkshopLedger l,BlockPos terminal){
        if(!l.workHours()||!fixture(level,terminal))return false;
        for(int i=0;i<EMPLOYEES.size();i++){
            var e=EMPLOYEES.get(i);if(!terminal.equals(e.terminal))continue;
            var id=l.metroEmployees[i];if(id==null)return false;
            var npc=level.getEntity(id);
            return npc instanceof dev.cyberspace.game.StreetNpc n&&n.isAlive()&&n.position().distanceToSqr(Vec3.atBottomCenterOf(e.station))<=2.25;
        }
        return false;
    }
    private static int employeeIndex(String key){
        for(int i=0;i<EMPLOYEES.size();i++)if(("METRO-"+EMPLOYEES.get(i).key).equals(key))return i;return -1;
    }
    public static boolean canonical(dev.cyberspace.game.StreetNpc n){
        if(!(n.level() instanceof ServerLevel level)||level!=level.getServer().overworld())return false;
        var l=WorkshopLedger.get(level);int i=employeeIndex(n.districtIdentity());
        return l.metroEnabled()&&i>=0&&n.getUUID().equals(l.metroEmployees[i]);
    }
    public static boolean interact(dev.cyberspace.game.StreetNpc n,ServerPlayer p){
        int i=employeeIndex(n.districtIdentity());if(i<0)return false;
        if(canonical(n)){
            var e=EMPLOYEES.get(i);var l=WorkshopLedger.get(p.serverLevel());
            if(e.key.equals("PLAYER_MARKET_DESK")||e.key.equals("PLAYER_MARKET_PICKUP")){LinkPersonalData.get(p.serverLevel()).discover(p.getUUID(),LinkPersonalData.Contact.LONJA,true);if(!FixerNet.openPlayerMarket(p,e.key.equals("PLAYER_MARKET_DESK")))say(p,e.name+" · Acércate al mostrador durante el turno comercial.",true);return true;}
            if(e.key.equals("IMPORT_DISPATCH")&&l.metroExport.carrying(p.getUUID())){MetroExport.execute(p,p.isShiftKeyDown()?"deliver":"status");return true;}
            if(e.key.equals("IMPORT_DISPATCH")&&(l.traumaFreightOffer(p.getUUID())||l.metroTrauma.carrying(p.getUUID()))&&!p.isShiftKeyDown()&&FixerNet.openTrauma(p,MetroTraumaService.DISPATCH))return true;
            if(e.key.equals("PUMP_MAINT")&&!p.isShiftKeyDown()&&l.specialist(p.getUUID(),WorkshopLedger.Profession.LOGISTICS)&&FixerNet.openNeighborhood(p,MetroNeighborhoodRows.DISPATCH))return true;
            for(var route:MetroNeighborhoodWater.Route.values())if(e.terminal.equals(route.terminal)){if(!FixerNet.openNeighborhood(p,MetroNeighborhoodRows.desk(route)))say(p,e.name+" · "+l.metroNeighborhoodWater.status(route),true);return true;}
            if(e.key.equals("BP_CLINIC")&&FixerNet.openClinicProduction(p))return true;
            if(e.key.equals("TRAUMA_DESK")||e.key.equals("TRAUMA_BENCH")){if(!FixerNet.openTrauma(p,e.key))say(p,e.name+" · "+l.metroTrauma.status(),true);return true;}
            if(e.key.equals("TRIAGE_BENCH")){if(!FixerNet.openTriage(p))say(p,e.name+" · "+l.metroTriage.status()+" Acércate al puesto durante el turno.",true);return true;}
            if(e.key.equals("FOUNDRY_BENCH")){if(!FixerNet.openFoundry(p))say(p,e.name+" · "+l.metroFoundry.status()+" Acércate al banco durante el turno.",true);return true;}
            for(var route:MetroMeals.Route.values())if(e.terminal.equals(route.terminal)){
                if(!FixerNet.openCanteen(p,route))say(p,e.name+" · "+l.metroMeals.status(route)+" Acércate al mostrador durante el turno.",true);
                return true;
            }
            if(e.key.equals("SOCIAL_HOST")){if(!FixerNet.openSocial(p))say(p,e.name+" · "+l.metroSocialRun.status(l.activeTicks()),true);return true;}
            if(e.key.equals("NIGHT_BROKER")){if(!FixerNet.openNight(p))say(p,e.name+" · "+(l.nightExchangeEligible(p.getUUID())?l.metroNightExchange.status(l)+" · Acércate durante la noche.":"Reparo aparatos usados. No tengo nada más que ofrecer."),true);return true;}
            var routine=MetroPopulation.byKey(e.key);
            if(routine!=null){String water=l.metroNeighborhoodWater.residentStatus(e.key,l.activeTicks());say(p,e.name+" · "+routine.activity(l.activeTicks())+" · "+routine.detail()+(water.isEmpty()?"":" "+water),true);return true;}
            String detail=switch(e.key){
                case "WORKS_WEST","WORKS_NORTH","WORKS_EAST"->l.metroCollective.detail(l)+" · Consulta el almacén y los bastidores señalizados.";
                case "LB_FOOD"->"Agua, asistencia y raciones según existencias. /district metro food|aid|water";
                case "LB_ARMORY"->"Encargos de armas y planos compatibles con el taller. /district metro armory";
                case "CAL_TRADE"->"Compra y venta del inventario compartido. /district metro market|sell";
                case "BP_CLINIC"->"Banco clínico al sur de la recepción. Clic en la mesa para abrir el terminal de implantes; compartimos el stock C01.";
                case "WATER_DISPATCH"->UrbanEvents.state(l,UrbanEvents.Kind.WATER)+" · "+UrbanEvents.Kind.WATER.requirement()+" · entrega en la terminal.";
                case "PUMP_MAINT"->l.metroUtility.detail(l.metroCollective.open())+" · "+l.metroKitFreight.status(l.metroUtility)+" · /district metro kits · "+l.metroMicrozones.status();
                case "SORTING_DESK","SORTING_BENCH"->l.metroSorting.status(l.activeTicks())+" · /district metro sorting";
                case "SORTING_YARD"->"La trituradora vieja quedó sellada por fallos del aislamiento. Vesta registra la obra; no se extrae material de una máquina vacía.";
                case "GALLERY_SURVEY","GALLERY_WATER"->l.metroMicrozones.status()+" · /district metro gallery";
                case "GALLERY_PIPE"->"Las juntas del viejo depósito se cerraron cuando falló el bombeo. Lázaro coordina la inspección.";
                case "GALLERY_CIVIL"->"Vivo cerca de los tanques. Cuando abran la reserva, habrá otro lugar donde comprar agua, si llegan los repartos.";
                case "CAL_PORTER"->"Los patios de carga no son un atajo. Tess compra material y los transportistas lo llevan al este.";
                case "DOCK_PORTER"->"Los lotes T2 que descarga Ciro tienen destino asignado. Si no llegan al barrio, sus depósitos se agotan.";
                case "FOUNDRY_SHIFT"->UrbanEvents.state(l,UrbanEvents.Kind.INDUSTRY)+" · "+UrbanEvents.Kind.INDUSTRY.requirement()+" · recepción de carga en Fundición.";
                case "FOUNDRY_MEALS"->l.metroMeals.status(MetroMeals.Route.FOUNDRY);
                case "DOCK_MEALS"->l.metroMeals.status(MetroMeals.Route.DOCK);
                case "COURT_ADMIN"->"8 viviendas · /district rent 53–60 · "+l.metroWalkway.status(l)+" · /district metro walkway sign";
                case "PLAYER_MARKET_DESK"->"Comerciantes: CH/EL y nutrientes; cocineros: comidas; mecánicos: kits; alquimistas: sueros. Un lote por vendedor; recupera aquí los depósitos vencidos. /district metro exchange";
                case "PLAYER_MARKET_PICKUP"->"Entrego lotes exactos de otros jugadores. Consulta los precios y el ID antes de comprar. /district metro exchange";
                case "WALKWAY_NORTH","WALKWAY_SOUTH"->l.metroWalkway.status(l)+" · /district metro walkway";
                case "CUSTOMS_DESK","CUSTOMS_STORE"->l.metroCustoms.status(l)+" · /district metro customs";
                case "CUSTOMS_CIVIL"->"Ciro recibe las compras. Aquí se verifica el lote de Puerto Seco; los demás barrios conservan sus rutas.";
                case "TRIAGE_DESK","TRIAGE_BENCH"->l.metroTriage.status()+" · /district metro triage";
                case "TRIAGE_CIVIL"->"La clínica de Iris coloca implantes, pero este antiguo refugio servía para atender heridas. Amal intenta recuperar la sala.";
                case "SUBSTATION_DESK","SUBSTATION_BENCH"->l.metroSubstation.status()+" · /district metro substation";
                case "SUBSTATION_YARD"->"La antigua corporación abandonó sus equipos; Arel conserva los registros. Iria certificará los componentes para Fundición cuando vuelva el servicio.";
                case "CAL_MEALS"->l.metroMeals.status(MetroMeals.Route.CALDERAS)+" · El puesto depende de Ivo y de los repartos; la comida que falta se registra.";
                case "FOUNDRY_BENCH"->l.metroFoundry.status()+" · "+l.metroKitFreight.status(l.metroUtility)+" · /district metro foundry o kits";
                case "IMPORT_DISPATCH","IMPORT_DOCK"->MetroImportService.status(l)+" · /district metro supply";
                case "WEIGH_EAST"->"Registra el manifiesto en la báscula que corresponde a tu ruta. No se crea carga en tránsito.";
                case "WASTE_GUIDE"->"Chatarra compacta T2 en el vertedero. N6, R2 y martillo T2. Las placas sirven para herramientas y obra; la reposición depende de los fletes desde Puerto Seco.";
                case "SUMP_GUIDE"->"Chatarra suelta y electrónica recuperable. La chatarra T2 del patio requiere martillo; no confundas estos nodos con bastidores de obra irrepetibles.";
                default->"/district housing y /district rent <unidad>";
            };
            say(p,e.name+" · "+(l.workHours()?"Atiendo en mi puesto. "+detail:"Mi turno ha terminado. Regresa de día."),true);
        }
        return true;
    }
    static void step(ServerLevel level,WorkshopLedger l){
        if(!l.metroEnabled()||l.activeTicks()%20!=0)return;
        if(l.metroMeals.beginDay(l.activeTicks()/WorkshopLedger.DAY))l.setDirty();
        if(l.metroNeighborhoodWater.beginDay(l.activeTicks()/WorkshopLedger.DAY))l.setDirty();
        for(int i=0;i<EMPLOYEES.size();i++){
            var e=EMPLOYEES.get(i);
            if(e.key.equals("GALLERY_WATER")&&!l.metroMicrozones.open()||e.key.equals("SORTING_BENCH")&&!l.metroSorting.open()||e.key.equals("SUBSTATION_BENCH")&&!l.metroSubstation.open()||e.key.equals("TRIAGE_BENCH")&&!l.metroTriage.open()||e.key.equals("CUSTOMS_STORE")&&!l.metroCustoms.open())continue;
            var routine=MetroPopulation.byKey(e.key);
            var scheduled=routine==null?((e.key.equals("SOCIAL_HOST")?MetroSocialRun.hours(l.activeTicks()):e.key.equals("NIGHT_BROKER")?MetroNightExchange.hours(l.activeTicks()):l.workHours())?e.station:e.rest):routine.target(e,l.activeTicks());
            if(!level.isPositionEntityTicking(scheduled)||!DistrictMap.walkable(level,scheduled)){pauseEmployee(level,l.metroEmployees[i]);continue;}
            if(!fixture(level,e.terminal)||!level.isPositionEntityTicking(e.station)||!level.isPositionEntityTicking(e.rest)||!DistrictMap.walkable(level,e.station)||!DistrictMap.walkable(level,e.rest)){pauseEmployee(level,l.metroEmployees[i]);continue;}
            if(l.metroEmployees[i]==null){
                if(level.players().stream().noneMatch(p->!p.isSpectator()&&!p.isCreative()&&p.position().distanceToSqr(Vec3.atBottomCenterOf(e.station))<64*64))continue;
                var n=dev.cyberspace.Cyberspace.NPC.get().create(level);if(n==null)continue;
                n.assignResidence("METRO-"+e.key,e.name);var pos=scheduled;n.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
                if(level.addFreshEntity(n)){l.metroEmployees[i]=n.getUUID();l.setDirty();}
            }
            // A missing persisted UUID is not replaced blindly: its chunk may be unloaded.
            var id=l.metroEmployees[i];if(id==null||!(level.getEntity(id) instanceof dev.cyberspace.game.StreetNpc n)||!canonical(n)||!n.isAlive())continue;
            var meal=l.metroMeals.due(e.key,l.activeTicks());
            var water=l.metroNeighborhoodWater.due(e.key,l.activeTicks());
            var target=meal!=null&&level.isPositionEntityTicking(meal.seat())&&DistrictMap.walkable(level,meal.seat())?meal.seat():water!=null&&level.isPositionEntityTicking(water.queue)&&DistrictMap.walkable(level,water.queue)?water.queue:scheduled;
            if(n.position().distanceToSqr(Vec3.atBottomCenterOf(target))<1){MetroLocalRoutes.stop(n);if(meal!=null&&target.equals(meal.seat())&&employeePresent(level,l,meal.route.terminal))l.serveRegionalEmployee(meal);if(water!=null&&target.equals(water.queue)&&employeePresent(level,l,water.route.terminal)&&l.metroNeighborhoodWater.observe(water,l.activeTicks()))l.setDirty();continue;}
            MetroLocalRoutes.go(level,n,target);
        }
    }
    private static void pauseEmployee(ServerLevel level,java.util.UUID id){if(id!=null&&level.getEntity(id) instanceof dev.cyberspace.game.StreetNpc n&&canonical(n))MetroLocalRoutes.stop(n);}
    static void pause(ServerLevel level,WorkshopLedger l){if(l.metroEnabled()&&level.getGameTime()%20==0)for(var id:l.metroEmployees)pauseEmployee(level,id);}
    record Address(String key,String label,BlockPos marker,String detail){}
    static final List<Address> ADDRESSES=List.of(
        new Address("MEGA_RENT","Los Bloques · administración",DESKS.get(0),"24 unidades privadas · /district rent 21–44"),
        new Address("MEGA_FOOD","Los Bloques · comedor",FOOD,"Dispensario · /district metro food, aid, water"),
        new Address("MEGA_ARMORY","Los Bloques · armería",ARMORY,"Encargos de equipo · /district metro armory"),
        new Address("CALDERAS_TRADE","Calderas · comercio",MARKET,"Compra y venta · /district metro market|sell"),
        new Address("BP_RENT","Bajo Puente · viviendas",DESKS.get(1),"4 unidades · /district rent 45–48"),
        new Address("PS_RENT","Puerto Seco · viviendas",DESKS.get(2),"4 unidades · /district rent 49–52"),
        new Address("FREIGHT_WEST","Calderas · patio de expedición",MetroFreight.Route.WEST.pickup,"Transporte de chatarra · /district metro freight"),
        new Address("FREIGHT_EAST","Puerto Seco · almacén de carga",MetroFreight.Route.EAST.pickup,"Transporte de chatarra · /district metro freight"),
        new Address("FREIGHT_WEIGH","Intercambiador del Acueducto",MetroFreight.Route.WEST.inspect,"Báscula de tránsito oeste"),
        new Address("FREIGHT_SWITCH","Patio de Agujas",MetroFreight.Route.EAST.inspect,"Báscula de tránsito este"),
        new Address("FREIGHT_WORKS","Fundición · recepción de carga",MetroFreight.DEST,"Recepción de mercancía del taller"),
        new Address("PUMPWORKS","Planta de Bombeo",MetroUtility.PUMP,"Mantenimiento de agua · /district metro pump"),
        new Address("EAST_RELAY","Paso oriental · obra de rehabilitación",MetroCollective.TERMINAL,"Proyecto del distrito · /district metro relay"),
        new Address("WORKS_DEPOT","Puerto Seco · oficina de obras",MetroCollective.DEPOT,"Consulta capital; aporte voluntario 50 cr con /district metro relay donate"),
        new Address("WORKS_SCALE","Patio de Agujas · control de obras",MetroCollective.SCALE,"Inspección de lotes de construcción"),
        new Address("DEMOLITION","Patio de Desmontaje",MetroDistrict.p(-224,352),"Residuos metálicos y chatarra avanzada · acceso por portones"),
        new Address("TRANSFORMERS","Estación de Transformadores",MetroDistrict.p(288,-160),"Componentes T2 · acceso por recinto industrial"),
        new Address("CROSSDOCK","Patio de Transbordo",MetroDistrict.p(416,32),"Almacenamiento de mercancías y recuperación de componentes"),
        new Address("FRAME_WEST","Desguace de estructuras",MetroCapital.DEPOTS.get(0),"Inez · 8 bastidores finitos; recogida de paquetes de obra"),
        new Address("FRAME_NORTH","Almacén de equipos retirados",MetroCapital.DEPOTS.get(1),"Noa · 8 bastidores finitos; recogida de paquetes de obra"),
        new Address("FRAME_EAST","Depósito de carga abandonada",MetroCapital.DEPOTS.get(2),"León · 8 bastidores finitos; recogida de paquetes de obra"),
        new Address("BP_CLINIC","Bajo Puente · clínica de barrio",CLINIC_BENCH,"Iris Vega · implantes y formación con stock C01 compartido"),
        new Address("SMOKE_PASSAGE","Pasaje del Humo",p(-224,-32),"Arcadas, pasajes y accesos occidentales al acueducto"),
        new Address("SHIFT_COURTS","Patios de Turno",p(-96,-32),"Patios de vecindad y edificios públicos de la franja residencial"),
        new Address("FURNACE_LANE","Calle de los Hornos",p(352,352),"Viales de servicio de la Fundición y portones industriales"),
        new Address("IMPORT_ORIGIN","Puerto Seco · Aduana de mercancías",MetroRecovery.ORIGIN,"Ciro · expedición de lotes T2 financiados; /district metro supply"),
        new Address("FOUNDRY_BENCH","Fundición · Banco industrial",MetroFoundryService.BENCH,"Bram · pedidos y venta de kits con stock local"),
        new Address("FOUNDRY_MEALS","Fundición · Comedor obrero",MetroMeals.Route.FOUNDRY.terminal,"Eda · comidas por reparto"),
        new Address("DOCK_MEALS","Puerto Seco · Comedor de estibadores",MetroMeals.Route.DOCK.terminal,"Milo · comidas por reparto"),
        new Address("VENT_COURT","Patio de Ventilación · vecindad",DESKS.get(3),"Tania · 8 viviendas de dos plantas; /district rent 53–60"),
        new Address("CALDERAS_HALL","Calderas · plaza y naves",p(-352,96),"Mercado peatonal, almacenes y portones de carga; Tess atiende en el puesto comercial."),
        new Address("CUSTOMS_YARD","Patio de Aduana",p(544,96),"Accesos de carga desde control exterior; el despacho de Ciro está al oeste. Sin salida de la alfa."),
        new Address("REGULATION_GALLERY","Galería de Regulación",MetroMicrozones.SURVEY,"Lázaro · rehabilitación colectiva, reserva de agua tras apertura."),
        new Address("SORTING_CHAMBER","Sumidero · Cámara de Clasificación",MetroSorting.DESK,"Vesta · rehabilitación colectiva y tratamiento de CH/EL T2."),
        new Address("CAL_MEALS","Calderas · Comedor de mercado",MetroMeals.Route.CALDERAS.terminal,"Luma · raciones locales, turnos de comida y reparto desde Ivo."),
        new Address("SUBSTATION","Cordón · Subestación 09",MetroSubstation.DESK,"Arel · rehabilitación de banco eléctrico; certificación de componentes para Fundición."),
        new Address("SOCIAL_RUN","Frecuencia Cero · encuentro nocturno",MetroSocialRun.DESK,"Lex · circuito cooperativo a pie y mesa de Sincronía. Sin profesión, apuestas ni salario."),
        new Address("WATER_BRIDGE","Bajo Puente · agua vecinal",MetroNeighborhoodWater.Route.BRIDGE.terminal,"Asha · reserva local financiada por alquileres."),
        new Address("WATER_COURT","Ventilación · agua vecinal",MetroNeighborhoodWater.Route.COURT.terminal,"Yun · reserva local financiada por alquileres."),
        new Address("TRAUMA","Cordón Corporativo · Trauma Team",MetroTrauma.DESK,"Nadia y Keira · estabilización corporativa, preparación y suministro independiente."),
        new Address("TRIAGE","Bajo Puente · Sala de Triaje",MetroTriage.DESK,"Amal · rehabilitación sanitaria, suministros y atención entre jugadores."),
        new Address("CUSTOMS_STORE","Puerto Seco · Depósito bajo custodia",MetroCustoms.DESK,"Belén · consignaciones retenidas, revisión y expedición local."),
        new Address("WALKWAY","Patios de Turno · Pasaje de Servicio",MetroWalkway.NORTH,"Tania · petición vecinal y mantenimiento de conexión peatonal."),
        new Address("PLAYER_MARKET","Calderas · Lonja de jugadores",MetroPlayerMarket.DESK,"Alma recibe CH/EL y nutrientes originales, comida, kits y sueros; Eren entrega a compradores. /district metro exchange"),
        new Address("LOSS_SUMIDERO","Sumidero · depósito local",MetroCrime.Site.SUMIDERO.pos,"Control de mercancías y restitución."),
        new Address("LOSS_PUERTO","Puerto Seco · depósito local",MetroCrime.Site.PUERTO.pos,"Control de mercancías y restitución."),
        new Address("LOSS_CALDERAS","Calderas · depósito local",MetroCrime.Site.CALDERAS.pos,"Control de raciones y restitución."));
    static LinkMissionGuide.Objective objective(String id){
        for(var a:ADDRESSES)if((LinkPublicDirectory.PREFIX+a.key).equals(id))return new LinkMissionGuide.Objective(id,a.label,a.detail,a.marker,-1,"");
        return null;
    }
    static List<LinkPhoneView.Row> directory(WorkshopLedger l,double x,double y,double z,String tracking){
        if(!l.metroEnabled())return List.of();
        return ADDRESSES.stream().map(a->{var o=objective(LinkPublicDirectory.PREFIX+a.key);return new LinkPhoneView.Row(o.id(),"place",o.title(),LinkTracking.detail3d(o,x,y,z),a.key.equals("FOUNDRY_MEALS")?l.metroMeals.status(MetroMeals.Route.FOUNDRY):a.key.equals("DOCK_MEALS")?l.metroMeals.status(MetroMeals.Route.DOCK):a.key.equals("CAL_MEALS")?l.metroMeals.status(MetroMeals.Route.CALDERAS):a.key.equals("FOUNDRY_BENCH")?l.metroFoundry.status()+" · "+l.metroKitFreight.status(l.metroUtility)+" · "+l.metroExport.status(l):a.key.equals("IMPORT_ORIGIN")?MetroImportService.status(l):a.key.startsWith("LOSS_")?l.custodyStatus(MetroCrime.Site.valueOf(a.key.substring(5))):a.key.equals("PLAYER_MARKET")?l.metroPlayerMarket.active(l.activeTicks()).size()+"/8 lotes · "+l.metroPlayerOrders.active(l.activeTicks()).size()+"/8 pedidos financiados":a.key.equals("WALKWAY")?l.metroWalkway.status(l):a.key.equals("CUSTOMS_STORE")?l.metroCustoms.status(l):a.key.equals("SOCIAL_RUN")?l.metroSocialRun.status(l.activeTicks())+" "+l.metroPulseGame.publicStatus(l.activeTicks()):a.key.equals("WATER_BRIDGE")?l.metroNeighborhoodWater.status(MetroNeighborhoodWater.Route.BRIDGE):a.key.equals("WATER_COURT")?l.metroNeighborhoodWater.status(MetroNeighborhoodWater.Route.COURT):a.key.equals("TRAUMA")?l.metroTrauma.status():a.key.equals("TRIAGE")?l.metroTriage.status():a.key.equals("SUBSTATION")?l.metroSubstation.status():a.key.equals("SORTING_CHAMBER")?l.metroSorting.status(l.activeTicks()):a.key.equals("REGULATION_GALLERY")?l.metroMicrozones.status():a.key.equals("PUMPWORKS")?l.metroUtility.detail(l.metroCollective.open())+" · "+l.metroKitFreight.status(l.metroUtility):a.key.equals("EAST_RELAY")?l.metroCollective.detail(l):a.key.equals("BP_CLINIC")?"Iris · horario laboral. Banco compartido C01; atención entre jugadores con consentimiento. Caja clínica "+l.clinicFunds()+" cr.":o.action(),false,false,o.id().equals(tracking)?"TRACKED":"");}).toList();
    }
    public static void interactTerminal(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event){
        if(!(event.getLevel() instanceof ServerLevel level)||!(event.getEntity() instanceof ServerPlayer p)||level!=level.getServer().overworld())return;
        var l=WorkshopLedger.get(level);var pos=event.getPos();
        if(!l.metroEnabled()||AlphaAdmission.maintenanceOperator(p)||!MetroFreight.terminals().contains(pos)&&!pos.equals(MetroUtility.PUMP)&&!MetroCollective.terminals().contains(pos)&&!MetroImportService.terminals().contains(pos)&&!pos.equals(MetroFoundryService.BENCH)&&!MetroMealService.terminals().contains(pos)&&!pos.equals(MetroMicrozones.SURVEY)&&!pos.equals(MetroMicrozones.WATER)&&!pos.equals(MetroSorting.DESK)&&!pos.equals(MetroSorting.BENCH)&&!pos.equals(MetroSubstation.DESK)&&!pos.equals(MetroSubstation.BENCH)&&!pos.equals(CLINIC_DESK)&&!pos.equals(MetroPulseGame.Side.WEST.terminal)&&!pos.equals(MetroPulseGame.Side.EAST.terminal)&&!pos.equals(MetroSocialRun.DESK)&&!pos.equals(MetroNeighborhoodWater.Route.BRIDGE.terminal)&&!pos.equals(MetroNeighborhoodWater.Route.COURT.terminal)&&!pos.equals(MetroTrauma.DESK)&&!pos.equals(MetroTrauma.BENCH)&&!pos.equals(MetroTriage.DESK)&&!pos.equals(MetroTriage.BENCH)&&!pos.equals(MetroCustoms.DESK)&&!pos.equals(MetroCustoms.STORE)&&!pos.equals(MetroWalkway.NORTH)&&!pos.equals(MetroWalkway.SOUTH)&&!pos.equals(MetroNightExchange.DESK)&&!pos.equals(MetroPlayerMarket.DESK)&&!pos.equals(MetroPlayerMarket.PICKUP)&&java.util.Arrays.stream(MetroCrime.Site.values()).noneMatch(site->site.pos.equals(pos)))return;
        event.setCanceled(true);event.setCancellationResult(net.minecraft.world.InteractionResult.CONSUME);
        if(event.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND||!at(p,pos))return;
        if(!p.isShiftKeyDown()&&pos.equals(MetroCustoms.STORE)&&l.metroIncidents.active(MetroCrime.Site.PUERTO,l.activeTicks())&&l.metroIncidents.get(MetroCrime.Site.PUERTO).bonded()){if(!FixerNet.openIncident(p,MetroCrime.Site.PUERTO))execute(p,"restitution","status");return;}
        for(var site:MetroCrime.Site.values())if(site.pos.equals(pos)){if(!FixerNet.openIncident(p,site)){if(site==MetroCrime.Site.PUERTO&&l.metroIncidents.get(site)!=null&&l.metroIncidents.get(site).bonded())say(p,"Expediente aduanero · consulta el almacén de Aduana. "+l.custodyStatus(site),true);else execute(p,"restitution","status");}return;}
        if(pos.equals(MetroPlayerMarket.DESK)||pos.equals(MetroPlayerMarket.PICKUP)){if(!FixerNet.openPlayerMarket(p,pos.equals(MetroPlayerMarket.DESK)))MetroPlayerMarketService.execute(p,"status");return;}
        if(pos.equals(MetroNightExchange.DESK)){MetroNightService.interact(p,p.isShiftKeyDown());return;}
        if(pos.equals(MetroWalkway.NORTH)||pos.equals(MetroWalkway.SOUTH)){MetroWalkwayService.execute(p,p.isShiftKeyDown()?"repair":"status");return;}
        if(pos.equals(MetroCustoms.DESK)||pos.equals(MetroCustoms.STORE)){MetroCustomsService.interact(p,pos.equals(MetroCustoms.DESK),p.isShiftKeyDown());return;}
        if(pos.equals(CLINIC_DESK)){if(!FixerNet.openClinicProduction(p))say(p,"Iris · Acércate al banco durante el turno. Clic en la mesa clínica para instalar implantes.",false);return;}
        for(var side:MetroPulseGame.Side.values())if(pos.equals(side.terminal)){if(!FixerNet.openPulse(p,side))say(p,l.metroPulseGame.publicStatus(l.activeTicks()),false);return;}
        if(pos.equals(MetroSocialRun.DESK)){if(!FixerNet.openSocial(p))say(p,l.metroSocialRun.status(l.activeTicks()),false);return;}
        for(var route:MetroNeighborhoodWater.Route.values())if(pos.equals(route.terminal)){if(!FixerNet.openNeighborhood(p,MetroNeighborhoodRows.desk(route)))say(p,l.metroNeighborhoodWater.status(route),false);return;}
        if(pos.equals(MetroTrauma.DESK)||pos.equals(MetroTrauma.BENCH)){if(!FixerNet.openTrauma(p,pos.equals(MetroTrauma.DESK)?MetroTraumaService.RECEPTION:MetroTraumaService.WARD))MetroTraumaService.execute(p,"status");return;}
        if(l.metroTrauma.carrying(p.getUUID())&&pos.equals(MetroTrauma.SCALE)){MetroTraumaService.execute(p,p.isShiftKeyDown()?"weigh":"status");return;}
        if(pos.equals(MetroTrauma.ORIGIN)&&!p.isShiftKeyDown()&&(l.traumaFreightOffer(p.getUUID())||l.metroTrauma.carrying(p.getUUID()))&&FixerNet.openTrauma(p,MetroTraumaService.DISPATCH))return;
        if(pos.equals(MetroTriage.DESK)||pos.equals(MetroTriage.BENCH)){MetroTriageService.interact(p,pos.equals(MetroTriage.DESK),p.isShiftKeyDown());return;}
        if(l.metroTriage.carrying(p.getUUID())&&pos.equals(MetroTriage.SCALE)){MetroTriageService.execute(p,p.isShiftKeyDown()?"weigh":"status");return;}
        if(pos.equals(MetroSubstation.DESK)||pos.equals(MetroSubstation.BENCH)){MetroSubstationService.interact(p,pos.equals(MetroSubstation.DESK),p.isShiftKeyDown());return;}
        if(l.metroSubstation.carrying(p.getUUID())&&(pos.equals(MetroSubstation.SCALE)||pos.equals(MetroFreight.DEST))){MetroSubstationService.execute(p,p.isShiftKeyDown()?(pos.equals(MetroSubstation.SCALE)?"weigh":"deliver"):"status");return;}
        if(pos.equals(MetroSorting.DESK)||pos.equals(MetroSorting.BENCH)){MetroSortingService.interact(p,pos.equals(MetroSorting.DESK),p.isShiftKeyDown());return;}
        if(pos.equals(MetroMicrozones.SURVEY)){MetroMicrozones.execute(p,p.isShiftKeyDown()?"inspect":"status");return;}
        if(pos.equals(MetroMicrozones.WATER)){MetroMicrozones.execute(p,p.isShiftKeyDown()?(l.metroMicrozones.carrying(p.getUUID())?"deliver":"buy"):"status");return;}
        if(MetroMealService.terminals().contains(pos)){MetroMealService.interact(p,pos,p.isShiftKeyDown());return;}
        if(pos.equals(MetroFoundryService.BENCH)){if(p.isShiftKeyDown()&&l.specialist(p.getUUID(),WorkshopLedger.Profession.LOGISTICS)){MetroKitFreight.execute(p,"pickup");}else MetroFoundryService.interact(p,p.isShiftKeyDown());return;}
        if(MetroImportService.terminals().contains(pos)){MetroImportService.interact(p,pos,p.isShiftKeyDown());return;}
        if(MetroCollective.terminals().contains(pos)){MetroCollective.execute(p,p.isShiftKeyDown()?"contribute":"status");return;}
        if(pos.equals(MetroUtility.PUMP)){if(p.isShiftKeyDown()&&l.metroKitFreight.carrying(p.getUUID()))MetroKitFreight.execute(p,"deliver");else if(p.isShiftKeyDown()&&l.galleryWaterOffer(p.getUUID()))MetroMicrozones.execute(p,"pickup");else if(!p.isShiftKeyDown()&&l.specialist(p.getUUID(),WorkshopLedger.Profession.LOGISTICS)&&FixerNet.openNeighborhood(p,MetroNeighborhoodRows.DISPATCH))return;else MetroUtility.execute(p,p.isShiftKeyDown()?"repair":"status");return;}
        MetroFreight.interact(p,pos,p.isShiftKeyDown());
    }
    private static int say(ServerPlayer p,String text,boolean ok){p.sendSystemMessage(Component.literal(text));return ok?1:0;}
}
