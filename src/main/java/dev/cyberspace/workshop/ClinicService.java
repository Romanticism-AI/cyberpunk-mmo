package dev.cyberspace.workshop;
import dev.cyberspace.cyberware.Cyberware;
import dev.cyberspace.cyberware.CyberwareRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Pilot staffed-by-operator clinic. Future NPC/matasano gates reuse this ledger. */
public final class ClinicService {
    private ClinicService(){}
    private record Training(java.util.UUID player,String part,BlockPos station,long lastTick,int elapsed,boolean commercial){}
    private static final java.util.Map<ServerLevel,Training> training=new java.util.IdentityHashMap<>();
    static void pause(ServerLevel level){training.remove(level);}
    static void clear(){training.clear();}
    static boolean operatorAuthorized(ServerPlayer p,WorkshopLedger l,String part){return eligible(p,l)&&(p.hasPermissions(2)||l.clinicalQualified(p.getUUID(),part));}
    public static int practice(ServerPlayer p,String part){
        var level=p.serverLevel();var l=accounts(level);
        if(!eligible(p,l)||training.containsKey(level))return msg(p,"C01: estación ocupada o fuera de alcance.",false);
        var result=l.clinicalPracticeCheck(p.getUUID(),part,p.getInventory(),36);
        if(result!=WorkshopLedger.Clinic.OK)return msg(p,"Práctica clínica: "+result,false);
        training.put(level,new Training(p.getUUID(),part,station(p,l),level.getGameTime(),0,false));
        return msg(p,"Fabricación supervisada por protocolo C01: permanece junto al banco. Requiere 2 CH y 1 EL. Si hay espacio, la pieza abastece la clínica; con stock lleno, se desmonta la práctica y conservas los materiales.",true);
    }
    static boolean productionAccessible(ServerPlayer p){
        var l=accounts(p.serverLevel());return l.metroEnabled()&&MetroLife.CLINIC_BENCH.equals(station(p,l))&&MetroLife.staffed(p,MetroLife.CLINIC_DESK)&&l.welcomeEnabled(p.getUUID());
    }
    static boolean occupied(ServerPlayer p,WorkshopLedger l){
        var t=training.get(p.serverLevel());return t!=null&&t.station().equals(station(p,l));
    }
    static boolean busy(ServerLevel l){return training.containsKey(l);}
    static boolean ownProduction(ServerPlayer p){var t=training.get(p.serverLevel());return t!=null&&t.commercial()&&t.player().equals(p.getUUID());}
    static int produce(ServerPlayer p,String part){
        var l=accounts(p.serverLevel());var level=p.serverLevel();
        if(!productionAccessible(p)||busy(level))return msg(p,"C01: banco ocupado o fuera de alcance.",false);
        var result=l.clinicalProductionCheck(p.getUUID(),part,p.getInventory(),36);
        if(result!=WorkshopLedger.Clinic.OK)return msg(p,"Fabricación C01: "+result,false);
        training.put(level,new Training(p.getUUID(),part,station(p,l),level.getGameTime(),0,true));
        return msg(p,"Fabricación C01 iniciada. Permanece junto a Iris "+ClinicRecipe.find(part).ticks()/20+" segundos; material y pago se liquidan al terminar.",true);
    }
    static int cancelProduction(ServerPlayer p){
        if(!ownProduction(p))return msg(p,"No tienes fabricación propia.",false);
        pause(p.serverLevel());return msg(p,"Fabricación cancelada sin coste.",true);
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        var t=training.get(level);if(t==null)return;
        var p=level.getServer().getPlayerList().getPlayer(t.player());long now=level.getGameTime();
        if(p==null||p.serverLevel()!=level||now-t.lastTick()>1||!eligible(p,l)||!t.station().equals(station(p,l))||(t.commercial()?l.clinicalProductionCheck(t.player(),t.part(),p.getInventory(),36):l.clinicalPracticeCheck(t.player(),t.part(),p.getInventory(),36))!=WorkshopLedger.Clinic.OK){
            pause(level);if(p!=null)msg(p,"Práctica interrumpida; no se han consumido materiales.",false);return;
        }
        if(now<=t.lastTick())return;
        int elapsed=t.elapsed()+1;
        int required=t.commercial()?ClinicRecipe.find(t.part()).ticks():120;
        if(elapsed>=required){pause(level);var result=t.commercial()?l.completeClinicalProduction(t.player(),t.part(),p.getInventory(),36):l.completeClinicalPractice(t.player(),t.part(),p.getInventory(),36);msg(p,t.commercial()?"Fabricación C01: "+result:"Práctica clínica: "+result+" · módulos acreditados "+l.clinicalPractice(t.player())+"/2",result==WorkshopLedger.Clinic.OK);dev.cyberspace.cyberware.CyberwareNet.refresh(p);}
        else{training.put(level,new Training(t.player(),t.part(),t.station(),now,elapsed,t.commercial()));if(elapsed%10==0)p.displayClientMessage(Component.literal((t.commercial()?"Fabricación":"Formación")+" C01 · "+elapsed*100/required+"%"),true);}
    }
    private static WorkshopLedger accounts(ServerLevel l){return WorkshopLedger.get(l.getServer().overworld());}
    public static Cyberware.Profile profile(ServerLevel l,java.util.UUID id,Cyberware.Profile legacy){return accounts(l).implantProfile(id,legacy);}
    public static void put(ServerLevel l,java.util.UUID id,Cyberware.Profile p){accounts(l).implantPut(id,p);}
    private static boolean near(ServerPlayer p,BlockPos pos){
        return pos!=null&&p.serverLevel()==p.serverLevel().getServer().overworld()&&p.isAlive()&&!p.isSpectator()&&p.serverLevel().hasChunkAt(pos)&&p.serverLevel().getBlockState(pos).is(Blocks.SMITHING_TABLE)&&p.position().distanceToSqr(Vec3.atCenterOf(pos))<=16&&RecoveryWork.visible(p,pos,4.5);
    }
    private static BlockPos station(ServerPlayer p,WorkshopLedger l){
        if(near(p,l.clinicStation()))return l.clinicStation();
        if(l.metroEnabled()&&l.alphaOpened()&&MetroLife.staffed(p,MetroLife.CLINIC_DESK)&&near(p,MetroLife.CLINIC_BENCH))return MetroLife.CLINIC_BENCH;
        return null;
    }
    private static boolean together(ServerPlayer a,ServerPlayer b,WorkshopLedger l){
        if(a.serverLevel()!=b.serverLevel())return false;var site=station(a,l);return site!=null&&site.equals(station(b,l));
    }
    public static int bind(ServerPlayer p,BlockPos pos){
        var l=accounts(p.serverLevel());
        if(!p.hasPermissions(2)||!p.isCreative()||!near(p,pos)||!WorkerCycle.DISTRICT_AREA.contains(Vec3.atCenterOf(pos))||pos.equals(WorkerCycle.Layout.district().mechanic())||!l.setClinicStation(pos))return msg(p,"Clínica: estación inválida, ya vinculada o fuera del distrito.",false);
        return msg(p,"Clínica piloto vinculada a "+pos.toShortString(),true);
    }
    public static int fabricate(ServerPlayer p,String id){
        var l=accounts(p.serverLevel());
        if(!p.hasPermissions(2)||!near(p,l.clinicStation()))return msg(p,"Requiere operador en estación clínica.",false);
        var result=l.fabricateImplant(id);return msg(p,"Fabricación clínica: "+result,result==WorkshopLedger.Clinic.OK);
    }
    public static dev.cyberspace.cyberware.ClinicView view(ServerPlayer p){
        var l=accounts(p.serverLevel());
        if(p.isCreative()||station(p,l)==null)return dev.cyberspace.cyberware.ClinicView.absent();
        var stock=new java.util.HashMap<String,Integer>();var restricted=new java.util.HashSet<String>();
        for(String id:WorkshopLedger.CLINIC_PARTS){stock.put(id,l.clinicStock(id));if(!l.professionalImplantAllowed(p.getUUID(),id))restricted.add(id);}
        return new dev.cyberspace.cyberware.ClinicView(true,l.workHours()&&!occupied(p,l),l.credits(p.getUUID()),stock,restricted);
    }
    public static void interact(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p)||e.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND)return;
        var l=accounts(p.serverLevel());
        if(!e.getPos().equals(station(p,l))||p.isCreative())return;
        e.setCanceled(true);e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        dev.cyberspace.cyberware.CyberwareNet.open(p);
    }
    public static int status(ServerPlayer p){
        var l=accounts(p.serverLevel());var station=station(p,l);if(station==null)station=l.clinicStation();
        if(station==null)return msg(p,"Clínica todavía no vinculada.",false);
        var profile=CyberwareRuntime.profile(p);
        msg(p,"Clínica piloto · "+station.toShortString()+" · "+(l.workHours()?"abierta":"cerrada")+" · saldo "+l.credits(p.getUUID())+" · revisión "+profile.revision(),true);
        for(String id:WorkshopLedger.CLINIC_PARTS.stream().sorted().toList()){
            var part=Cyberware.find(id).orElseThrow();msg(p,id+" · "+part.label()+" · "+part.price()+" cr · stock "+l.clinicStock(id)+(l.professionalImplantAllowed(p.getUUID(),id)?"":" · requiere rango profesional o afiliación vigente"),true);
        }
        msg(p,"Retirar: 15 cr. Sustituir: precio +15 cr. Pieza retirada se descarta; sin devolución.",true);return 1;
    }
    public static int operate(ServerPlayer p,String id,Cyberware.Slot remove,long revision){
        var l=accounts(p.serverLevel());
        if(p.isCreative()||station(p,l)==null||occupied(p,l))return msg(p,"Requiere banco libre y jugador en supervivencia/aventura junto a la clínica.",false);
        CyberwareRuntime.profile(p); // migrate legacy once before validating revision
        var result=l.operate(p.getUUID(),id,remove,revision,p.serverLevel().getGameTime());
        if(result==WorkshopLedger.Clinic.OK)CyberwareRuntime.refresh(p);
        return msg(p,"Operación clínica: "+result,result==WorkshopLedger.Clinic.OK);
    }
    static boolean eligible(ServerPlayer p,WorkshopLedger l){return !p.isCreative()&&station(p,l)!=null;}
    public static int consent(ServerPlayer patient,ServerPlayer operator,String part){
        return consent(patient,operator,part,CyberwareRuntime.profile(patient).revision());
    }
    static int consent(ServerPlayer patient,ServerPlayer operator,String part,long revision){
        var l=accounts(patient.serverLevel());
        if(!eligible(patient,l)||!operatorAuthorized(operator,l,part)||!together(patient,operator,l)||occupied(patient,l))return msg(patient,"Se requiere operador autorizado y ambos jugadores en clínica.",false);
        var profile=CyberwareRuntime.profile(patient);
        var implant=Cyberware.find(part).orElse(null);
        if(implant==null||implant.id().equals(profile.installed().get(implant.slot()))||!view(patient).allowed(profile,implant)||patient.serverLevel().getGameTime()<profile.readyAt())return msg(patient,"La instalación no está disponible.",false);
        var result=l.consent(patient.getUUID(),operator.getUUID(),part,revision,patient.serverLevel().getGameTime());
        if(result==WorkshopLedger.Clinic.OK)msg(operator,patient.getGameProfile().getName()+" autorizó "+part+" durante 30 s. Consulta el consentimiento antes de operar.",true);
        return msg(patient,"Consentimiento clínico: "+result,result==WorkshopLedger.Clinic.OK);
    }
    public static int revoke(ServerPlayer patient){accounts(patient.serverLevel()).revokeConsent(patient.getUUID());return msg(patient,"Consentimiento revocado.",true);}
    public static int treat(ServerPlayer operator,ServerPlayer patient,String part){
        return treat(operator,patient,part,null);
    }
    static int treat(ServerPlayer operator,ServerPlayer patient,String part,String token){
        var l=accounts(operator.serverLevel());
        if(!operatorAuthorized(operator,l,part)||!eligible(patient,l)||!together(patient,operator,l)||occupied(patient,l))return msg(operator,"Se requiere operador autorizado y ambos jugadores en clínica.",false);
        CyberwareRuntime.profile(patient);
        var result=token==null?l.treat(operator.getUUID(),patient.getUUID(),part,operator.serverLevel().getGameTime()):l.treat(operator.getUUID(),patient.getUUID(),part,operator.serverLevel().getGameTime(),token);
        if(result==WorkshopLedger.Clinic.OK){CyberwareRuntime.refresh(patient);msg(patient,"Tratamiento clínico completado: "+part,true);}
        return msg(operator,"Tratamiento clínico: "+result,result==WorkshopLedger.Clinic.OK);
    }
    private static int msg(ServerPlayer p,String text,boolean ok){p.sendSystemMessage(Component.literal(text));return ok?1:0;}
}
