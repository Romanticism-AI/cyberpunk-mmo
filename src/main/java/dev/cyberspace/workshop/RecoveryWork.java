package dev.cyberspace.workshop;

import dev.cyberspace.cyberware.CyberwareRuntime;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Non-destructive shared extraction. Start by interacting, remain in range/line of sight.
 * No forced chunks, item creation before atomic finish, or client-supplied duration.
 */
public final class RecoveryWork {
    private RecoveryWork(){}
    private record Node(ServerLevel level,BlockPos pos){}
    private record Job(Node node,RecoveryNodeBlock block,long start,int duration,boolean attempted,int precisionBonus){}
    private static final Map<UUID,Job> jobs=new HashMap<>();
    /** Empty hands share ItemStack.EMPTY: the slot must also remain the same. */
    record ToolLock(int slot,net.minecraft.world.item.ItemStack stack){
        boolean matches(int selected,net.minecraft.world.item.ItemStack held){return slot==selected&&stack==held;}
    }
    private static final Map<UUID,ToolLock> toolLocks=new HashMap<>();
    private static final Map<Node,UUID> owners=new HashMap<>();
    private static final Map<Node,UUID> breachOwners=new HashMap<>();
    // NPC lease is separate from player jobs. Renewed only while at an eligible node.
    private record Lease(UUID worker,long until){}
    private static final Map<Node,Lease> npcLeases=new HashMap<>();
    private static Lease liveLease(Node key,long now){
        var lease=npcLeases.get(key);
        if(lease!=null&&lease.until()<=now){npcLeases.remove(key);return null;}
        return lease;
    }
    static boolean reserved(ServerLevel level,BlockPos pos){
        var key=new Node(level,pos);return owners.containsKey(key)||breachOwners.containsKey(key)||liveLease(key,level.getGameTime())!=null;
    }
    static boolean reserveNpc(UUID worker,ServerLevel level,BlockPos pos,long now){
        var key=new Node(level,pos.immutable());var current=liveLease(key,now);
        if(owners.containsKey(key)||breachOwners.containsKey(key)||current!=null&&!current.worker().equals(worker))return false;
        npcLeases.put(key,new Lease(worker,now+40));return true;
    }
    static void releaseNpc(UUID worker,ServerLevel level,BlockPos pos){
        var key=new Node(level,pos);var current=npcLeases.get(key);
        if(current!=null&&current.worker().equals(worker))npcLeases.remove(key);
    }
    static boolean npcOwns(UUID worker,ServerLevel level,BlockPos pos,long now){
        var lease=liveLease(new Node(level,pos),now);return lease!=null&&lease.worker().equals(worker);
    }
    static boolean reserve(UUID player,ServerLevel level,BlockPos pos,RecoveryNodeBlock block,long start,int duration){
        var key=new Node(level,pos.immutable());
        if(jobs.containsKey(player)||breachOwners.containsValue(player)||reserved(level,pos)||duration<20||duration>RecoveryTiers.MAX_DURATION)return false;
        jobs.put(player,new Job(key,block,start,duration,false,0));owners.put(key,player);return true;
    }
    static boolean reserveBreach(UUID player,ServerLevel level,BlockPos pos){
        if(jobs.containsKey(player)||breachOwners.containsValue(player)||reserved(level,pos))return false;
        breachOwners.put(new Node(level,pos.immutable()),player);return true;
    }
    static boolean ownsBreach(UUID player,ServerLevel level,BlockPos pos){return player.equals(breachOwners.get(new Node(level,pos)));}
    static void releaseBreach(UUID player,ServerLevel level,BlockPos pos){breachOwners.remove(new Node(level,pos),player);}
    static void release(UUID player){toolLocks.remove(player);var job=jobs.remove(player);if(job!=null)owners.remove(job.node(),player);}
    static boolean visible(ServerPlayer p,BlockPos pos,double distance){
        if(!p.serverLevel().hasChunkAt(pos))return false;var eye=p.getEyePosition();var state=p.serverLevel().getBlockState(pos);var target=(state.getBlock() instanceof FaunaCarcassBlock||state.getBlock() instanceof RecoveryNodeBlock b&&(b.organicKind()==1||b.organicKind()==3)&&DangerZones.deposit(pos)==null)?Vec3.atLowerCornerOf(pos).add(.5,.12,.5):state.is(net.minecraft.world.level.block.Blocks.COMPOSTER)?Vec3.atLowerCornerOf(pos).add(.5,.06,.5):Vec3.atCenterOf(pos);
        if(eye.distanceToSqr(target)>distance*distance||!p.serverLevel().hasChunkAt(pos))return false;
        var hit=p.serverLevel().clip(new ClipContext(eye,target,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        return hit instanceof BlockHitResult&&hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&hit.getBlockPos().equals(pos);
    }
    static void begin(ServerPlayer p,BlockPos pos,RecoveryNodeBlock block){
        var level=p.serverLevel();var state=level.getBlockState(pos);
        var advanced=DangerZones.deposit(pos);if(advanced!=null&&(!DangerZones.insideAllowed(p,DangerZones.zone(advanced))||DistrictTalents.level(WorkshopLedger.get(level),p.getUUID())<DistrictBalance.FRONTIER_LEVEL)){p.displayClientMessage(Component.literal("Acceso T3 no autorizado."),true);return;}
        var existing=jobs.get(p.getUUID());
        if(existing!=null&&existing.node().level()==level&&existing.node().pos().equals(pos)){
            var lock=toolLocks.get(p.getUUID());
            if(lock!=null&&!lock.matches(p.getInventory().selected,p.getMainHandItem())){release(p.getUUID());p.displayClientMessage(Component.literal("Extracción cancelada: herramienta o ranura cambiada."),true);return;}
            precision(p,existing);return;
        }
        if(!state.is(block)||!visible(p,pos,4.5)||!p.isAlive()||p.isCreative()||p.isSpectator())return;
        if(state.getValue(RecoveryNodeBlock.DEPLETED)){message(p,"depleted");return;}
        int ticks=CyberwareRuntime.profile(p).recoveryTicks();
        if(professionalNode(level,pos)){
            ticks=WorkshopLedger.get(level).profession(p.getUUID(),WorkshopLedger.Profession.RECOVERY).recoveryDuration(ticks);
            ticks=DistrictTalentRuntime.recoveryTicks(p,ticks,block==WorkshopContent.ELECTRONICS_NODE.get());
            ticks=WorkshopLedger.get(level).professionalTalents.recoveryTicks(p.getUUID(),ticks);
        }
        boolean mapped=professionalNode(level,pos);var held=p.getMainHandItem();
        if(mapped){var node=RecoveryTiers.node(pos,block);int rank=WorkshopLedger.get(level).profession(p.getUUID(),WorkshopLedger.Profession.RECOVERY).level();if(!RecoveryTiers.allowedFor(node,DistrictTalents.level(WorkshopLedger.get(level),p.getUUID()),rank,held)){p.displayClientMessage(Component.literal(node.label()+" · T"+node.tier()+" · Recolector R"+node.rank()+" · poder "+node.power()+" · personaje N"+ResourceAccess.level(node.tier())+(node.required()==null?"":" · "+node.required().label)),true);return;}ticks=RecoveryTiers.duration(node,held,ticks-40);}
        if(!reserve(p.getUUID(),level,pos,block,level.getGameTime(),ticks)){message(p,"busy");return;}
        if(mapped)toolLocks.put(p.getUUID(),new ToolLock(p.getInventory().selected,held));
        p.displayClientMessage(Component.literal((mapped?RecoveryTiers.node(pos,block).label()+" · T"+RecoveryTiers.node(pos,block).tier():"Clasificando residuos")+" · "+ticks/20.0+" s"+(DistrictTalentRuntime.recoveryPerks(p).contains(DistrictTalents.Talent.PRECISE_HANDS)?" · pulsa otra vez en la ventana de precisión":"")),true);
    }
    static boolean precisionWindow(int elapsed,int duration,java.util.EnumSet<DistrictTalents.Talent> perks){
        int low=perks.contains(DistrictTalents.Talent.PERFECT_TIMING)?40:perks.contains(DistrictTalents.Talent.MEASURED_CUT)?50:60;
        int high=perks.contains(DistrictTalents.Talent.PERFECT_TIMING)?95:perks.contains(DistrictTalents.Talent.MEASURED_CUT)?92:90;
        return elapsed*100>=duration*low&&elapsed*100<=duration*high;
    }
    static int precisionDuration(int duration,int elapsed,java.util.EnumSet<DistrictTalents.Talent> perks){
        int cut=perks.contains(DistrictTalents.Talent.PERFECT_TIMING)?12:perks.contains(DistrictTalents.Talent.FINISHING_TOUCH)?9:perks.contains(DistrictTalents.Talent.MEASURED_CUT)?6:0;
        return Math.max(20,Math.max(elapsed+1,duration-cut));
    }
    static int precisionXp(java.util.EnumSet<DistrictTalents.Talent> perks){
        return perks.contains(DistrictTalents.Talent.MASTER_OPERATOR)?8:perks.contains(DistrictTalents.Talent.EXPERT_HAND)?5:perks.contains(DistrictTalents.Talent.PATIENT_OPERATOR)?3:1;
    }
    private static void precision(ServerPlayer p,Job job){
        var perks=DistrictTalentRuntime.recoveryPerks(p);var id=p.getUUID();
        if(!perks.contains(DistrictTalents.Talent.PRECISE_HANDS)||job.attempted()||!professionalNode(p.serverLevel(),job.node().pos())||!visible(p,job.node().pos(),4.5))return;
        long elapsed=p.serverLevel().getGameTime()-job.start();
        if(elapsed<0||elapsed>=job.duration())return;
        boolean hit=precisionWindow((int)elapsed,job.duration(),perks);
        int duration=hit?Math.max((RecoveryTiers.node(job.node().pos(),job.block()).ticks()+1)/2,precisionDuration(job.duration(),(int)elapsed,perks)):job.duration();
        jobs.put(id,new Job(job.node(),job.block(),job.start(),duration,true,hit?precisionXp(perks):0));
        p.displayClientMessage(Component.literal(hit?"TEMPLE · corte preciso":"TEMPLE · ventana perdida; extracción normal"),true);
    }
    static boolean professionalNode(ServerLevel level,BlockPos pos){
        if(level!=level.getServer().overworld()||!WorkshopLedger.get(level).mapBound())return false;
        return DistrictMap.recoveryMarkers(WorkshopLedger.get(level)).stream().anyMatch(m->m.pos().equals(pos)&&m.replacement() instanceof RecoveryNodeBlock);
    }
    private static void message(ServerPlayer p,String key){p.displayClientMessage(Component.translatable("workshop.cyberspace.node."+key),true);}
    public static void tick(ServerTickEvent.Post event){
        var server=event.getServer();
        if(server.getTickCount()%20==0)npcLeases.entrySet().removeIf(e->e.getValue().until()<=e.getKey().level().getGameTime());
        for(var id:new ArrayList<>(jobs.keySet())){
            var job=jobs.get(id);var p=server.getPlayerList().getPlayer(id);var key=job.node();
            if(p==null||p.serverLevel()!=key.level()||!p.isAlive()||p.isCreative()||p.isSpectator()||!visible(p,key.pos(),4.5)){
                release(id);if(p!=null)p.displayClientMessage(Component.literal("Recuperación cancelada."),true);continue;
            }
            var advanced=DangerZones.deposit(key.pos());if(advanced!=null&&(!DangerZones.insideAllowed(p,DangerZones.zone(advanced))||DistrictTalents.level(WorkshopLedger.get(key.level()),id)<DistrictBalance.FRONTIER_LEVEL)){release(id);continue;}
            var locked=toolLocks.get(id);var w=WorkshopLedger.get(key.level());var nodeCheck=RecoveryTiers.node(key.pos(),job.block());int rankCheck=w.profession(id,WorkshopLedger.Profession.RECOVERY).level();if(locked!=null&&(!locked.matches(p.getInventory().selected,p.getMainHandItem())||!RecoveryTiers.allowedFor(nodeCheck,DistrictTalents.level(w,id),rankCheck,locked.stack()))){release(id);p.displayClientMessage(Component.literal("Extracción cancelada: herramienta cambiada."),true);continue;}
            var state=key.level().getBlockState(key.pos());
            if(!state.is(job.block())||state.getValue(RecoveryNodeBlock.DEPLETED)){release(id);message(p,"invalid");continue;}
            long elapsed=key.level().getGameTime()-job.start();
            if(elapsed>=job.duration()){
                boolean mapped=professionalNode(key.level(),key.pos());release(id);int grade=ResourceQuality.STANDARD;
                if(mapped){int rank=WorkshopLedger.get(key.level()).profession(id,WorkshopLedger.Profession.RECOVERY).level();grade=RecoveryTiers.regionalGrade(key.pos(),RecoveryTiers.node(key.pos(),job.block()),p.getMainHandItem(),job.precisionBonus()>0,rank,p.getRandom().nextInt(100));}
                int quantity=mapped?RecoveryTiers.quantity(nodeCheck,job.block(),p.getMainHandItem(),rankCheck,job.precisionBonus()>0,p.getRandom().nextInt(100)):job.block().electronic()?1:2;
                if(advanced!=null)quantity=ResourceYield.limit(quantity,w.danger.stock(advanced));else if(SewerZone.wasteNode(key.level(),key.pos()))quantity=ResourceYield.limit(quantity,w.sewerWaste(job.block().electronic()));else if(w.metroEnabled()&&MetroRecovery.isNode(key.pos(),job.block().electronic()))quantity=ResourceYield.limit(quantity,w.metroRecovery.available(key.pos(),w.activeTicks()));else if(w.metroEnabled()&&MetroResidues.isNode(key.pos(),job.block().electronic()))quantity=ResourceYield.limit(quantity,w.metroResidues.available(key.pos(),w.activeTicks()));
                var result=quantity==0?RecoveryNodeBlock.Result.DEPLETED:job.block().extract(key.level(),key.pos(),p.getInventory(),36,grade,quantity);
                message(p,result.name().toLowerCase(Locale.ROOT));
                if(result==RecoveryNodeBlock.Result.EXTRACTED){
                    p.displayClientMessage(Component.literal("Recuperado ×"+quantity+" · "+nodeCheck.label()+" · "+switch(grade){case 0->"Contaminado";case 2->"Seleccionado";case 3->"Superior";default->"Estándar";}),true);
                    boolean manual=RecoveryTiers.manualGuano(nodeCheck,p.getMainHandItem());
                    if(locked!=null){RecoveryTiers.wear(p.getMainHandItem());p.getInventory().setChanged();}
                    if(mapped){
                        var ledger=WorkshopLedger.get(key.level());var old=ledger.profession(id,WorkshopLedger.Profession.RECOVERY);
                        var node=RecoveryTiers.node(key.pos(),job.block());int tier=manual?1:node.tier();int gain=(manual?3:node.xp())+job.precisionBonus()+ledger.professionalTalents.recoveryXp(id);
                        ledger.awardProfession(id,WorkshopLedger.Profession.RECOVERY,gain,tier);if(grade>=ResourceQuality.STANDARD)ledger.story.contribute(ledger,id,DistrictStory.Work.RECOVER);ledger.practiceXP(id,tier==1?2:tier==2?5:10,tier);
                        var next=ledger.profession(id,WorkshopLedger.Profession.RECOVERY);
                        if(next.level()>old.level())p.sendSystemMessage(Component.literal("Recolector · nivel "+next.level()+" alcanzado."));
                    }
                    key.level().sendParticles(ParticleTypes.ELECTRIC_SPARK,key.pos().getX()+.5,key.pos().getY()+.8,key.pos().getZ()+.5,10,.2,.2,.2,.03);
                }
            }else if(elapsed%2==0){
                int filled=(int)(10*elapsed/job.duration());p.displayClientMessage(Component.literal("RECUPERANDO ["+"=".repeat(filled)+"-".repeat(10-filled)+"]"+(!job.attempted()&&DistrictTalentRuntime.recoveryPerks(p).contains(DistrictTalents.Talent.PRECISE_HANDS)&&precisionWindow((int)elapsed,job.duration(),DistrictTalentRuntime.recoveryPerks(p))?" · AHORA [clic derecho]":"")),true);
            }
        }
    }
    public static void stopped(ServerStoppedEvent event){jobs.clear();toolLocks.clear();owners.clear();npcLeases.clear();breachOwners.clear();RpgBreach.clear();}
    /** Only shorten an existing reservation; never extract directly or extend ownership. */
    static int acceleratedDuration(int duration,long elapsed){
        return (int)Math.max(Math.max(20,elapsed+1),duration-10);
    }
    public static boolean accelerate(ServerPlayer p){
        var id=p.getUUID();var job=jobs.get(id);
        if(job==null||p.serverLevel()!=job.node().level()||!p.isAlive()||p.isCreative()||p.isSpectator()||!visible(p,job.node().pos(),4.5))return false;
        var lock=toolLocks.get(id);
        if(lock!=null&&!lock.matches(p.getInventory().selected,p.getMainHandItem())){release(id);return false;}
        long elapsed=p.serverLevel().getGameTime()-job.start();
        if(elapsed<0||elapsed>=job.duration())return false;
        int next=acceleratedDuration(job.duration(),elapsed);
        if(professionalNode(job.node().level(),job.node().pos()))next=Math.max(next,(RecoveryTiers.node(job.node().pos(),job.block()).ticks()+1)/2);
        if(next>=job.duration())return false;
        jobs.put(id,new Job(job.node(),job.block(),job.start(),next,job.attempted(),job.precisionBonus()));return true;
    }
    public static void scan(ServerPlayer p,double range){scan(p,range,false);}
    public static void scan(ServerPlayer p,double range,boolean mapped){
        int seen=0;var level=p.serverLevel();
        for(var m:DistrictMap.recoveryMarkers(WorkshopLedger.get(level))){
            var pos=m.pos();if(!level.hasChunkAt(pos)||(!mapped&&!visible(p,pos,range))||(mapped&&p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos))>range*range))continue;var s=level.getBlockState(pos);
            if(s.getBlock() instanceof RecoveryNodeBlock){
                seen++;p.sendSystemMessage(Component.literal("SABUESO · "+RecoveryTiers.node(pos,(RecoveryNodeBlock)s.getBlock()).label()+" T"+RecoveryTiers.node(pos,(RecoveryNodeBlock)s.getBlock()).tier()+" · N"+ResourceAccess.level(RecoveryTiers.node(pos,(RecoveryNodeBlock)s.getBlock()).tier())+" | "+pos.toShortString()+" | "+(s.getValue(RecoveryNodeBlock.DEPLETED)?"agotado":reserved(level,pos)?"reservado":"disponible")));
            }
        }
        if(seen==0)p.sendSystemMessage(Component.literal("SABUESO · ninguna fuente visible en alcance."));
    }
}
