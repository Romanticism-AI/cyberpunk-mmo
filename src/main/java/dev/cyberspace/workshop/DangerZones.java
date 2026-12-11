package dev.cyberspace.workshop;

import java.util.*;
import dev.cyberspace.Cyberspace;
import dev.cyberspace.core.Rules;
import dev.cyberspace.game.StreetNpc;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static dev.cyberspace.workshop.FactionAffinity.Faction.*;

/** Optional, explicitly installed territory. All gates, stock and NPC ownership are server-side. */
public final class DangerZones {
    enum Zone { YARD, DEEP }
    enum Deposit { SCRAP, COMPONENTS, SUBSTRATE }
    static final AABB YARD=new AABB(105,64,87,128,80,112), DEEP=new AABB(70,48,110,92,57,125);
    static final BlockPos YARD_EXIT=new BlockPos(102,65,97), DEEP_EXIT=new BlockPos(89,58,120);
    static final BlockPos YARD_GUARD=new BlockPos(104,65,95), DEEP_GUARD=new BlockPos(88,50,120);
    static final BlockPos SCRAP=new BlockPos(114,65,93), COMPONENTS=new BlockPos(121,65,105), SUBSTRATE=new BlockPos(75,50,113);
    static final BlockPos[] RAT_HOMES={new BlockPos(76,50,114),new BlockPos(79,50,116),new BlockPos(74,50,119),new BlockPos(72,50,115),new BlockPos(76,50,118),new BlockPos(78,50,121),new BlockPos(79,50,112),new BlockPos(73,50,122)};
    private static final BlockPos[] CREW_HOME={new BlockPos(111,65,96),new BlockPos(123,65,101),DEEP_GUARD,new BlockPos(109,65,95),new BlockPos(116,65,95),new BlockPos(124,65,97),new BlockPos(113,65,105),new BlockPos(120,65,99)};
    static final int CREW_COUNT=CREW_HOME.length, BOSS=7, GUARD=2, RESPAWN=2400;
    private static boolean regular(int i){return i>=0&&i<CREW_COUNT&&i!=GUARD&&i!=BOSS;}
    private static String identity(int i){return i==GUARD?"Q03-1":i==BOSS?"S03-BOSS":"S03-"+(i+1);}
    private final UUID[] crew=new UUID[CREW_COUNT];
    private UUID gate;
    private boolean installed;
    private int scrap,components,splitScrap,splitComponents;
    final SewerEcology mutants=new SewerEcology();
    private final long[] workStarted=new long[CREW_COUNT];
    private final int[] cargo=new int[CREW_COUNT];
    private final long[] respawnAt=new long[CREW_COUNT];
    private final long[] seen=new long[CREW_COUNT];
    DangerZones(){Arrays.fill(workStarted,-1);}
    boolean installed(){return installed;}
    static Zone zone(Vec3 p){return YARD.contains(p)?Zone.YARD:DEEP.contains(p)?Zone.DEEP:null;}
    static Deposit deposit(BlockPos p){return p.equals(SCRAP)?Deposit.SCRAP:p.equals(COMPONENTS)?Deposit.COMPONENTS:p.equals(SUBSTRATE)?Deposit.SUBSTRATE:null;}
    static Zone zone(Deposit d){return d==Deposit.SUBSTRATE?Zone.DEEP:Zone.YARD;}
    private static final AABB CONNECTOR=new AABB(96,64,92,105,80,103);
    static boolean transit(Vec3 p){return CONNECTOR.contains(p);}
    static boolean contains(WorkshopLedger l,Vec3 p){return l.danger.installed&&(zone(p)!=null||transit(p));}
    static boolean entryAllowed(WorkshopLedger l,UUID id,Zone zone){
        if(zone==null||!l.mapBound()||l.alphaInstalled()&&!l.story.frontierOpen())return false;
        var contract=l.combat.contract(id,l.activeTicks());
        var faction=zone==Zone.YARD?CHATARREROS:QUIMIOBARONES;
        if(l.affinity.friendly(id,faction,contract))return true;
        if(l.affinity.score(id,faction)<=-12||l.affinity.rivalContract(id,faction,contract))return false;
        if(zone==Zone.YARD&&(l.security.flagged(id,l.activeTicks())||l.affinity.score(id,MILITECH)<=-12))return false;
        return MetroLicenses.valid(l,id,zone)||meritAllowed(DistrictTalents.level(l,id),l.maraJobs(id));
    }
    static final int MERIT_LEVEL=DistrictBalance.FRONTIER_LEVEL, MERIT_JOBS=12;
    static boolean meritAllowed(int level,int jobs){return level>=MERIT_LEVEL&&jobs>=MERIT_JOBS;}
    static boolean permitted(ServerPlayer p,Zone zone){
        var l=WorkshopLedger.get(p.serverLevel());
        return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&p.serverLevel()==p.serverLevel().getServer().overworld()&&l.danger.installed&&entryAllowed(l,p.getUUID(),zone);
    }
    static boolean insideAllowed(ServerPlayer p,Zone zone){return zone!=null&&zone(p.position())==zone&&permitted(p,zone);}
    static boolean hostile(WorkshopLedger l,UUID id){
        return !l.affinity.friendly(id,CHATARREROS,l.combat.contract(id,l.activeTicks()))&&!MetroLicenses.valid(l,id,Zone.YARD);
    }
    static boolean zoneIdentity(String id){return crewIndex(id)>=0;}
    static int crewIndex(String id){for(int i=0;i<CREW_COUNT;i++)if(identity(i).equals(id))return i;return -1;}
    public static boolean canonical(StreetNpc npc){
        if(!(npc.level() instanceof ServerLevel l))return false;
        var d=WorkshopLedger.get(l).danger;int i=crewIndex(npc.districtIdentity());
        return d.installed&&i>=0&&npc.getUUID().equals(d.crew[i]);
    }
    boolean ownsGate(UUID id){return installed&&id!=null&&id.equals(gate);}
    static boolean yardTarget(ServerPlayer p,StreetNpc npc){
        return canonical(npc)&&regular(crewIndex(npc.districtIdentity()))&&npc.isAlive()&&zone(npc.position())==Zone.YARD
            &&insideAllowed(p,Zone.YARD)&&p.level()==npc.level()&&hostile(WorkshopLedger.get(p.serverLevel()),p.getUUID());
    }
    public static boolean canDefend(ServerPlayer p,StreetNpc n){return yardTarget(p,n)&&p.distanceToSqr(n)<=40*40;}
    static boolean strike(ServerPlayer p,StreetNpc n,float amount){
        return canDefend(p,n)&&Float.isFinite(amount)&&amount>0&&n.zoneHit(p,amount);
    }
    public static void killed(StreetNpc n){
        if(!canonical(n)||!regular(crewIndex(n.districtIdentity())))return;
        var l=(ServerLevel)n.level();var w=WorkshopLedger.get(l);var d=w.danger;int i=crewIndex(n.districtIdentity());
        d.releaseCrew(l,w,i,n.getUUID());d.respawnAt[i]=w.activeTicks()+RESPAWN;w.setDirty();
    }
    private void releaseCrew(ServerLevel l,WorkshopLedger w,int i,UUID id){
        RecoveryWork.releaseNpc(id,l,SCRAP);RecoveryWork.releaseNpc(id,l,COMPONENTS);
        // Return unbanked cargo to finite stock; no corpse duplication or guaranteed loot.
        if(i%2==0)scrap=Math.min(18,scrap+cargo[i]);else components=Math.min(8,components+cargo[i]);
        cargo[i]=0;workStarted[i]=-1;crew[i]=null;seen[i]=0;w.setDirty();
    }
    public static boolean interact(StreetNpc n,ServerPlayer p){
        if(!zoneIdentity(n.districtIdentity()))return false;
        int i=crewIndex(n.districtIdentity());if(regular(i))return true;
        if(i==BOSS){if(canonical(n))p.sendSystemMessage(Component.literal(hostile(WorkshopLedger.get(p.serverLevel()),p.getUUID())?"Garrick Rourke · Este taller es privado. Fuera.":"Garrick Rourke · Bienvenido. Los depósitos son compartidos; entrega material en S02 para ganar afinidad."));return true;}
        if(canonical(n)&&crewIndex(n.districtIdentity())==2&&insideAllowed(p,Zone.DEEP)&&p.getMainHandItem().is(WorkshopContent.MUTANT_MEAT.get())){var w=WorkshopLedger.get(p.serverLevel());boolean ok=w.sellMutantMeat(p.getUUID(),p.getInventory(),36);p.sendSystemMessage(Component.literal(ok?"Quimiobarones · Carne mutante entregada. +9 cr":"Quimiobarones · Comercio reservado a aliados o sin demanda."));return true;}
        if(canonical(n))p.sendSystemMessage(Component.literal(crewIndex(n.districtIdentity())==2?
            (permitted(p,Zone.DEEP)?"Quimiobarones · Baja. No confundas confianza con inmunidad.":"Quimiobarones · Todavía no tienes nombre aquí."):
            (hostile(WorkshopLedger.get(p.serverLevel()),p.getUUID())?"Chatarreros · Este desguace tiene dueño.":"Chatarreros · Tienes permiso, pero la chatarra no se reserva para ti.")));
        return true;
    }
    static List<DistrictMap.Marker> markers(){return List.of(
        new DistrictMap.Marker(SCRAP,Blocks.RAW_IRON_BLOCK,WorkshopContent.SCRAP_NODE.get()),
        new DistrictMap.Marker(COMPONENTS,Blocks.REDSTONE_BLOCK,WorkshopContent.ELECTRONICS_NODE.get()),
        new DistrictMap.Marker(SUBSTRATE,Blocks.BROWN_MUSHROOM_BLOCK,WorkshopContent.CONDENSED_NODE.get()));}
    static String validateInfrastructure(ServerLevel l,boolean bound){
        for(var m:markers())if(!l.hasChunkAt(m.pos())||!l.getBlockState(m.pos()).is(bound?m.replacement():m.vanilla()))return "Marcador ausente: "+m.pos().toShortString();
        var stations=new ArrayList<>(List.of(YARD_EXIT,DEEP_EXIT,YARD_GUARD,DEEP_GUARD,SCRAP.south(),COMPONENTS.north(),new BlockPos(112,65,99),new BlockPos(122,65,99)));stations.addAll(Arrays.asList(CREW_HOME));stations.addAll(Arrays.asList(RAT_HOMES));
        for(var p:stations)
            if(!DistrictMap.walkable(l,p))return "Acceso bloqueado: "+p.toShortString()+" · suelo="+l.getBlockState(p.below()).getBlock()+" · pies="+l.getBlockState(p).getBlock()+" · cabeza="+l.getBlockState(p.above()).getBlock();
        for(int y=50;y<=57;y++){
            var pos=new BlockPos(90,y,121);
            if(!l.hasChunkAt(pos)||!l.getBlockState(pos).is(Blocks.LADDER))return "Falta escalera profunda en Y"+y;
        }
        return null;
    }
    static int bind(CommandSourceStack source){return bind(source,WorkshopLedger.get(source.getLevel()),DistrictFactions.enabled(source.getLevel()));}
    static int bind(CommandSourceStack source,WorkshopLedger w,boolean factions){
        var l=source.getLevel();var d=w.danger;
        if(l!=source.getServer().overworld()||!w.mapBound()||!w.agriculture.enabled()||!factions||d.installed)return fail(source,"Vincula distrito, U02 y organizaciones antes de instalar S03/Q03; una sola vez.");
        String error=validateInfrastructure(l,false);if(error!=null)return fail(source,error);
        var changed=new java.util.LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        for(var m:markers()){
            var prior=l.getBlockState(m.pos());
            if(l.setBlock(m.pos(),m.replacement().defaultBlockState(),Block.UPDATE_ALL))changed.put(m.pos(),prior);
            else{changed.forEach(l::setBlockAndUpdate);return fail(source,"No se pudo vincular el marcador.");}
        }
        d.installed=true;d.scrap=8;d.components=4;d.mutants.waste(6);w.setDirty();
        source.sendSuccess(()->Component.literal("S03/Q03 vinculados. Nodos T3, acceso individual y fauna profunda activos."),false);return 1;
    }
    private static int fail(CommandSourceStack s,String text){s.sendFailure(Component.literal(text));return 0;}
    int stock(Deposit d){return switch(d){case SCRAP->scrap;case COMPONENTS->components;case SUBSTRATE->mutants.dung();};}
    static int quantity(Deposit d){return 1;} // Minimum and NPC batch; players roll within the remaining stock.
    /** One unit of actual workshop residue, routed rather than duplicated. */
    boolean divert(boolean electronic){
        if(!installed)return false;
        if(electronic){splitComponents=(splitComponents+1)%2;if(splitComponents==0&&components<8){components++;return true;}}
        else{splitScrap=(splitScrap+1)%2;if(splitScrap==0&&scrap<18){scrap++;return true;}}
        return false;
    }
    RecoveryNodeBlock.Result extract(WorkshopLedger w,ServerLevel level,BlockPos p,RecoveryNodeBlock block,Container inv,int slots,int grade){
        return extract(w,level,p,block,inv,slots,grade,quantity(deposit(p)));
    }
    RecoveryNodeBlock.Result extract(WorkshopLedger w,ServerLevel level,BlockPos p,RecoveryNodeBlock block,Container inv,int slots,int grade,int desired){
        var d=deposit(p);if(!installed||d==null||!level.getBlockState(p).is(block)||!markers().stream().anyMatch(m->m.pos().equals(p)&&(m.replacement()==block||d==Deposit.SUBSTRATE&&block==WorkshopContent.DUNG_NODE.get())))return RecoveryNodeBlock.Result.INVALID;
        if(RecoveryWork.reserved(level,p))return RecoveryNodeBlock.Result.BUSY;
        int n=ResourceYield.limit(Math.clamp(desired,1,d==Deposit.SUBSTRATE?1:d==Deposit.COMPONENTS?2:3),stock(d));if(n==0)return RecoveryNodeBlock.Result.DEPLETED;
        var item=switch(d){case SCRAP->WorkshopContent.SCRAP.get();case COMPONENTS->WorkshopContent.ELECTRONICS.get();case SUBSTRATE->WorkshopContent.SUBSTRATE.get();};
        var plan=InventoryOps.planAdd(inv,slots,ResourceQuality.harvested(item,n,grade,3),n);
        if(plan==null)return RecoveryNodeBlock.Result.FULL;
        if(d==Deposit.SCRAP)scrap-=n;else if(d==Deposit.COMPONENTS)components-=n;else if(!mutants.takeDung())return RecoveryNodeBlock.Result.DEPLETED;
        InventoryOps.apply(inv,plan);w.setDirty();syncNode(level,p);return RecoveryNodeBlock.Result.EXTRACTED;
    }
    private void syncNode(ServerLevel l,BlockPos p){
        if(!l.hasChunkAt(p))return;var s=l.getBlockState(p);
        if(s.getBlock() instanceof RecoveryNodeBlock&&s.getValue(RecoveryNodeBlock.DEPLETED)!=(stock(deposit(p))<quantity(deposit(p))))
            l.setBlockAndUpdate(p,s.setValue(RecoveryNodeBlock.DEPLETED,stock(deposit(p))<quantity(deposit(p))));
    }
    static void enforce(ServerPlayer p){
        var l=p.serverLevel();if(l!=l.getServer().overworld()||p.isCreative()&&p.hasPermissions(2)||p.isSpectator()||!p.isAlive())return;
        var w=WorkshopLedger.get(l);var z=zone(p.position());
        if(!w.danger.installed||z==null)return;
        if(entryAllowed(w,p.getUUID(),z)){
            if(MetroLicenses.valid(w,p.getUUID(),z)&&p.tickCount%100==0){
                long left=w.metroLicenses.until(p.getUUID(),z)-w.activeTicks();
                if(left<=1200)p.displayClientMessage(Component.literal("PERMISO "+(z==Zone.YARD?"S03":"Q03")+" · "+((left+19)/20)+" s activos · vuelve hacia la salida."),true);
            }
            return;
        }
        var exit=z==Zone.YARD?YARD_EXIT:DEEP_EXIT;
        RecoveryWork.release(p.getUUID());
        if(!DistrictMap.walkable(l,exit))exit=new BlockPos(48,65,96);
        if(DistrictMap.walkable(l,exit))p.teleportTo(exit.getX()+.5,exit.getY(),exit.getZ()+.5);
        p.displayClientMessage(Component.literal(w.alphaInstalled()&&!w.story.frontierOpen()?"FRONTERA · Cerrada hasta el pacto colectivo. Consulta el estado del mundo en District Link.":z==Zone.YARD?"MILITECH · Acceso restringido. Aliado de Chatarreros, permiso S03 vigente o N15 y 12 encargos de Mara.":"QUIMIOBARONES · No tienes nombre aquí. Aliado de Quimiobarones, permiso Q03 vigente o N15 y 12 encargos de Mara."),true);
    }
    void step(ServerLevel l,WorkshopLedger w){
        if(!installed)return;long now=w.activeTicks();if(now%20!=0)return;
        for(var m:markers())syncNode(l,m.pos());
        if(gate==null&&l.isPositionEntityTicking(YARD_GUARD)&&DistrictMap.walkable(l,YARD_GUARD)){
            var g=Cyberspace.MILITECH_GUARD.get().create(l);if(g!=null){g.assignGate();g.moveTo(YARD_GUARD.getX()+.5,YARD_GUARD.getY(),YARD_GUARD.getZ()+.5,0,0);if(l.addFreshEntity(g)){gate=g.getUUID();w.setDirty();}}
        }
        for(int i=0;i<CREW_COUNT;i++){
            var home=CREW_HOME[i];
            if(crew[i]==null&&now>=respawnAt[i]&&l.isPositionEntityTicking(home)&&DistrictMap.walkable(l,home)&&(!regular(i)||l.players().stream().noneMatch(p->p.isAlive()&&p.distanceToSqr(Vec3.atBottomCenterOf(home))<16))){
                var n=Cyberspace.NPC.get().create(l);if(n==null)continue;
                n.assignDistrict(i==GUARD?Rules.Role.B:Rules.Role.A,identity(i),i==GUARD?"Darian Krell":i==BOSS?"Garrick «Fundidor» Rourke":"Chatarrero");
                n.moveTo(home.getX()+.5,home.getY(),home.getZ()+.5,0,0);if(l.addFreshEntity(n)){crew[i]=n.getUUID();seen[i]=now;w.setDirty();}
            }
            if(crew[i]==null)continue;
            if(!(l.getEntity(crew[i]) instanceof StreetNpc n)||!n.isAlive()){if(l.isPositionEntityTicking(home)&&l.isPositionEntityTicking(SCRAP)&&l.isPositionEntityTicking(COMPONENTS)&&now-seen[i]>=RESPAWN){releaseCrew(l,w,i,crew[i]);respawnAt[i]=now+RESPAWN;}continue;}
            seen[i]=now;
            if(i==GUARD){go(n,home);continue;}
            if(i==BOSS){bossStep(n,l,w,home,now);continue;}
            var pos=i%2==0?SCRAP:COMPONENTS;var approach=i%2==0?pos.south():pos.north();var drop=new BlockPos(i%2==0?112:122,65,99);
            if(zone(n.position())!=Zone.YARD){go(n,home);continue;}
            var enemy=l.players().stream().filter(p->insideAllowed(p,Zone.YARD)&&hostile(w,p.getUUID())&&p.distanceToSqr(n)<8*8&&n.hasLineOfSight(p))
                .min(Comparator.comparingDouble(p->p.distanceToSqr(n))).orElse(null);
            if(enemy!=null){workStarted[i]=-1;RecoveryWork.releaseNpc(n.getUUID(),l,pos);if(n.distanceToSqr(enemy)<3){n.getNavigation().stop();enemy.hurt(l.damageSources().mobAttack(n),3f);}else n.getNavigation().moveTo(enemy,1.05);continue;}
            if(cargo[i]>0){if(go(n,drop)&&w.receiveYardCargo(i%2!=0,cargo[i])){cargo[i]=0;w.setDirty();}continue;}
            if(!l.hasChunkAt(pos)||stock(deposit(pos))<quantity(deposit(pos))||!go(n,approach)){workStarted[i]=-1;RecoveryWork.releaseNpc(n.getUUID(),l,pos);continue;}
            if(!RecoveryWork.reserveNpc(n.getUUID(),l,pos,l.getGameTime())){workStarted[i]=-1;continue;}
            if(workStarted[i]<0)workStarted[i]=now;
            if(now-workStarted[i]>=400){RecoveryWork.releaseNpc(n.getUUID(),l,pos);workStarted[i]=-1;
                if(l.getBlockState(pos).getBlock() instanceof RecoveryNodeBlock b&&extract(w,l,pos,b,new SimpleContainer(2),2,ResourceQuality.STANDARD)==RecoveryNodeBlock.Result.EXTRACTED){cargo[i]=quantity(deposit(pos));w.setDirty();}}
        }
        for(var p:l.players())if(insideAllowed(p,Zone.DEEP)&&p.isInWater())
            p.addEffect(new MobEffectInstance(MobEffects.POISON,80,0,false,true));
        if(now%200==0)ecology(l,w,now);
    }
    private static void bossStep(StreetNpc n,ServerLevel l,WorkshopLedger w,BlockPos home,long now){
        var intruder=l.players().stream().filter(p->insideAllowed(p,Zone.YARD)&&hostile(w,p.getUUID())&&p.getX()>=119&&p.getZ()>=96&&p.getZ()<=103&&n.hasLineOfSight(p)).min(Comparator.comparingDouble(p->p.distanceToSqr(n))).orElse(null);
        if(intruder!=null){if(n.distanceToSqr(intruder)<4){n.getNavigation().stop();intruder.hurt(l.damageSources().mobAttack(n),4f);}else n.getNavigation().moveTo(intruder,1.1);return;}
        var patrol=(now/200)%2==0?home:new BlockPos(123,65,99);go(n,patrol);
    }
    private static boolean go(StreetNpc n,BlockPos p){
        if(n.position().distanceToSqr(Vec3.atBottomCenterOf(p))<1.0){n.getNavigation().stop();return true;}
        if(DistrictMap.walkable((ServerLevel)n.level(),p))n.getNavigation().moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,1.0);
        return false;
    }
    private void ecology(ServerLevel l,WorkshopLedger w,long now){
        if(!l.players().stream().anyMatch(p->insideAllowed(p,Zone.DEEP))||Arrays.stream(RAT_HOMES).anyMatch(p->!l.isPositionEntityTicking(p)))return;
        if(w.sewerEcology.organic()>=6&&mutants.organic()<=10&&w.sewerEcology.withdrawOrganic(2)){mutants.waste(2);w.setDirty();}
        int living=0;
        for(var id:mutants.identities()){if(l.getEntity(id) instanceof SewerRat n&&n.isAlive()){mutants.seen(id,now);living++;}else if(mutants.missing(id,now)&&mutants.lost(id,now,true)){w.setDirty();}}
        if(mutants.produceCondensed(now,living))w.setDirty();
        if(!mutants.canArrive(now,true))return;
        for(var p:RAT_HOMES){
            if(mutants.identities().stream().anyMatch(id->l.getEntity(id) instanceof SewerRat n&&p.equals(n.assignedHabitat())))continue;
            if(!DistrictMap.walkable(l,p)||!l.getEntitiesOfClass(SewerRat.class,new AABB(p).inflate(.75)).isEmpty()||l.players().stream().anyMatch(player->player.isAlive()&&player.distanceToSqr(Vec3.atBottomCenterOf(p))<9))continue;
            var n=Cyberspace.SEWER_RAT.get().create(l);if(n==null)return;n.makeMutant();n.assignHabitat(p);
            n.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);
            if(l.addFreshEntity(n)){if(!mutants.arrive(n.getUUID(),now,true))n.discard();else w.setDirty();}return;
        }
    }
    CompoundTag save(){
        var t=new CompoundTag();t.putBoolean("Installed",installed);t.putInt("Scrap",scrap);t.putInt("Components",components);t.putInt("SplitScrap",splitScrap);t.putInt("SplitComponents",splitComponents);
        if(gate!=null)t.putUUID("Gate",gate);for(int i=0;i<crew.length;i++)if(crew[i]!=null)t.putUUID("Crew"+i,crew[i]);t.putIntArray("Cargo",cargo);t.putLongArray("RespawnAt",respawnAt);t.putLongArray("CrewSeen",seen);t.put("Mutants",mutants.save());return t;
    }
    void load(CompoundTag t,long now){
        installed=t.getBoolean("Installed");scrap=Math.clamp(t.getInt("Scrap"),0,18);components=Math.clamp(t.getInt("Components"),0,8);splitScrap=Math.clamp(t.getInt("SplitScrap"),0,1);splitComponents=Math.clamp(t.getInt("SplitComponents"),0,1);
        gate=t.hasUUID("Gate")?t.getUUID("Gate"):null;var ids=new HashSet<UUID>();if(gate!=null)ids.add(gate);
        for(int i=0;i<crew.length;i++){crew[i]=t.hasUUID("Crew"+i)?t.getUUID("Crew"+i):null;if(crew[i]!=null&&!ids.add(crew[i]))throw new IllegalStateException("Duplicate S03/Q03 actor");}
        var c=t.getIntArray("Cargo");for(int i=0;i<Math.min(c.length,CREW_COUNT);i++)cargo[i]=regular(i)?Math.clamp(c[i],0,i%2==0?3:2):0;
        var respawn=t.getLongArray("RespawnAt");var sightings=t.getLongArray("CrewSeen");for(int i=0;i<CREW_COUNT;i++){respawnAt[i]=i<respawn.length?Math.clamp(respawn[i],0,now+RESPAWN):0;seen[i]=i<sightings.length?Math.clamp(sightings[i],0,now):now;}
        if(t.contains("Mutants"))mutants.load(t.getCompound("Mutants"),now);
    }
}
