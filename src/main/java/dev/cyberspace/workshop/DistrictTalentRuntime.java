package dev.cyberspace.workshop;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Locale;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import dev.cyberspace.cyberware.Cyberware;
import static dev.cyberspace.workshop.DistrictTalents.Talent;

/** RPG mechanics; district-only authority and stable transient attribute modifiers. */
public final class DistrictTalentRuntime {
    private DistrictTalentRuntime(){}
    static boolean eligible(ServerPlayer p){
        var level=p.serverLevel();
        return p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&level==level.getServer().overworld()
            &&WorkerCycle.DISTRICT_AREA.contains(p.position())&&level.hasChunkAt(DistrictMap.TERMINAL)
            &&level.getBlockState(DistrictMap.TERMINAL).is(WorkshopContent.TERMINAL.get())&&WorkshopLedger.get(level).mapBound();
    }
    static EnumSet<Talent> active(ServerPlayer p){
        if(!eligible(p))return EnumSet.noneOf(Talent.class);
        var level=p.serverLevel();return DistrictTalents.get(level).active(WorkshopLedger.get(level),p.getUUID());
    }
    static EnumSet<Talent> recoveryPerks(ServerPlayer p){
        if(eligible(p))return active(p);
        var level=p.serverLevel();
        if(p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&level==level.getServer().overworld()
            &&(SewerZone.contains(p.position())||DangerZones.contains(WorkshopLedger.get(level),p.position()))&&level.hasChunkAt(DistrictMap.TERMINAL)
            &&level.getBlockState(DistrictMap.TERMINAL).is(WorkshopContent.TERMINAL.get())&&WorkshopLedger.get(level).sewerEnabled())
            return DistrictTalents.get(level).active(WorkshopLedger.get(level),p.getUUID());
        return EnumSet.noneOf(Talent.class);
    }
    static int rank(ServerPlayer p,DistrictTalents.Attribute attribute){
        if(!eligible(p))return DistrictTalents.BASE;
        var level=p.serverLevel();var t=DistrictTalents.get(level);
        return t.valid(WorkshopLedger.get(level),p.getUUID())?t.attribute(p.getUUID(),attribute):DistrictTalents.BASE;
    }
    public static void tick(ServerTickEvent.Post e){
        if(e.getServer().getTickCount()%5!=0)return;
        RpgBreach.tick(e.getServer());
        for(var p:e.getServer().getPlayerList().getPlayers()){DistrictRpgActions.tick(p);RpgComposure.tick(p);refresh(p);if(e.getServer().getTickCount()%20==0)RpgNet.quickbar(p);}
    }
    private static void refresh(ServerPlayer p){
        var attrs=new EnumMap<DistrictTalents.Attribute,Integer>(DistrictTalents.Attribute.class);
        for(var a:DistrictTalents.Attribute.values())attrs.put(a,rank(p,a));
        apply(p,active(p),attrs);
    }
    static void apply(LivingEntity entity,EnumSet<Talent> perks,EnumMap<DistrictTalents.Attribute,Integer> ranks){
        double body=ranks.getOrDefault(DistrictTalents.Attribute.BODY,3)-3;
        double reflex=ranks.getOrDefault(DistrictTalents.Attribute.REFLEXES,3)-3;
        double tech=ranks.getOrDefault(DistrictTalents.Attribute.TECHNICAL,3)-3;
        
        value(entity,Attributes.MAX_HEALTH,"body",body*.5);
        mult(entity,Attributes.MOVEMENT_SPEED,"reflexes",reflex*.005);
        value(entity,Attributes.ARMOR,"technical",tech*.15);
        value(entity,Attributes.ATTACK_DAMAGE,"brute_force",perks.contains(Talent.BRUTE_FORCE)?1:0);
        value(entity,Attributes.KNOCKBACK_RESISTANCE,"pain_editor",perks.contains(Talent.PAIN_EDITOR)?.15:0);
        value(entity,Attributes.ARMOR,"adrenaline",perks.contains(Talent.ADRENALINE)&&entity.getHealth()<entity.getMaxHealth()*.5?2:0);
        mult(entity,Attributes.ATTACK_SPEED,"quick_hands",perks.contains(Talent.QUICK_HANDS)?.08:0);
        mult(entity,Attributes.MOVEMENT_SPEED,"street_legs",perks.contains(Talent.STREET_LEGS)&&entity.isSprinting()?.08:0);
        value(entity,Attributes.SAFE_FALL_DISTANCE,"soft_landing",perks.contains(Talent.SOFT_LANDING)?3:0);
        boolean cargo=entity instanceof ServerPlayer p&&eligible(p)&&carrying(WorkshopLedger.get(p.serverLevel()),p.getUUID());
        mult(entity,Attributes.MOVEMENT_SPEED,"cargo_runner",cargo&&perks.contains(Talent.CARGO_RUNNER)?.04:0);
        value(entity,Attributes.SAFE_FALL_DISTANCE,"cargo_balance",cargo&&perks.contains(Talent.CARGO_BALANCE)?2:0);
        if(entity.getHealth()>entity.getMaxHealth())entity.setHealth(entity.getMaxHealth());
    }
    private static void value(LivingEntity e,Holder<Attribute> a,String name,double n){modifier(e,a,name,n,AttributeModifier.Operation.ADD_VALUE);}
    private static void mult(LivingEntity e,Holder<Attribute> a,String name,double n){modifier(e,a,name,n,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);}
    private static void modifier(LivingEntity e,Holder<Attribute> a,String name,double n,AttributeModifier.Operation op){
        var instance=e.getAttribute(a);if(instance==null)return;
        var id=ResourceLocation.fromNamespaceAndPath("cyberspace","rpg/"+name);var old=instance.getModifier(id);
        if(n==0){if(old!=null)instance.removeModifier(id);return;}
        if(old==null||old.amount()!=n||old.operation()!=op)instance.addOrUpdateTransientModifier(new AttributeModifier(id,n,op));
    }
    static int recoveryTicks(int base,EnumSet<Talent> perks){return Math.max(20,base-(perks.contains(Talent.SALVAGE_PRO)?3:0));}
    static int recoveryTicks(ServerPlayer p,int base,boolean electronics){var perks=recoveryPerks(p);return Math.max(20,recoveryTicks(base,perks)-(electronics&&perks.contains(Talent.ELECTRONICS_SPECIALIST)?5:0));}
    static boolean carrying(WorkshopLedger l,java.util.UUID id){var lot=l.activeDelivery(id);return lot!=null&&lot.state()==DeliveryLot.State.PICKED_UP;}
    static int fabricationTicks(int base,EnumSet<Talent> perks){return Math.max(20,(int)Math.ceil(base*(perks.contains(Talent.INDUSTRIAL_FOCUS)?.65:perks.contains(Talent.BENCH_CALIBRATION)?.8:1)));}
    static int fabricationTicks(ServerPlayer p,int base){return fabricationTicks(base,active(p));}
    static int repairAmount(int durability,EnumSet<Talent> perks){return Math.max(1,durability*(perks.contains(Talent.FIELD_TECH)?30:20)/100);}
    public static int repairAmount(ServerPlayer p,int durability){return repairAmount(durability,active(p));}
    static double scanRange(double base,int intelligence,EnumSet<Talent> perks){
        return Math.min(32,base+Math.max(0,intelligence-3)*.25+(perks.contains(Talent.NETWORK_MAPPING)?4:0));
    }
    public static double scanRange(ServerPlayer p,double base){return scanRange(base,rank(p,DistrictTalents.Attribute.INTELLIGENCE),active(p));}
    static int cooldown(int base,Cyberware.Ability ability,EnumSet<Talent> perks){
        boolean data=ability==Cyberware.Ability.SALVAGE_SCAN||ability==Cyberware.Ability.DIAGNOSTIC;
        double reduction=data?(perks.contains(Talent.ICE_OPTIMIZATION)?.15:0):(perks.contains(Talent.CHROME_TUNING)?.10:0);
        return Math.max(1,(int)Math.ceil(base*(1-reduction)));
    }
    public static int cooldown(ServerPlayer p,int base,Cyberware.Ability ability){return cooldown(base,ability,active(p));}
    public static int duration(ServerPlayer p,int base,Cyberware.Ability ability){
        boolean timed=ability==Cyberware.Ability.RUSH||ability==Cyberware.Ability.LOW_LIGHT||ability==Cyberware.Ability.BRACE||ability==Cyberware.Ability.STABILIZE;
        var perks=active(p);double factor=timed&&perks.contains(Talent.CHROME_OVERDRIVE)?1.2:1;
        if(ability==Cyberware.Ability.BRACE&&perks.contains(Talent.BULWARK))factor*=1.25;
        return Math.max(base,(int)Math.ceil(base*factor));
    }
    private static int scan(ServerPlayer p){
        return DistrictRpgActions.cast(p,"SCAN")?1:0;
    }
    public static void register(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("district_rpg")
            .executes(c->status(c.getSource().getPlayerOrException()))
            .then(Commands.literal("scan").executes(c->scan(c.getSource().getPlayerOrException())))
            .then(Commands.literal("cast").then(Commands.argument("ability",com.mojang.brigadier.arguments.StringArgumentType.word())
                .suggests((c,b)->{for(var a:DistrictRpgActions.Ability.values())b.suggest(a.name().toLowerCase(Locale.ROOT));return b.buildFuture();})
                .executes(c->DistrictRpgActions.cast(c.getSource().getPlayerOrException(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"ability"))?1:0)))
            .then(Commands.literal("refund").then(Commands.argument("talent",com.mojang.brigadier.arguments.StringArgumentType.word())
                .executes(c->refund(c.getSource().getPlayerOrException(),Talent.parse(com.mojang.brigadier.arguments.StringArgumentType.getString(c,"talent"))))))
            .then(Commands.literal("attribute").then(Commands.argument("attribute",com.mojang.brigadier.arguments.StringArgumentType.word())
                .suggests((c,b)->{for(var a:DistrictTalents.Attribute.values())b.suggest(a.name().toLowerCase(Locale.ROOT));return b.buildFuture();})
                .executes(c->raise(c.getSource().getPlayerOrException(),DistrictTalents.Attribute.parse(com.mojang.brigadier.arguments.StringArgumentType.getString(c,"attribute"))))))
            .then(Commands.literal("unlock").then(Commands.argument("talent",com.mojang.brigadier.arguments.StringArgumentType.word())
                .suggests((c,b)->{for(var t:Talent.values())b.suggest(t.name().toLowerCase(Locale.ROOT));return b.buildFuture();})
                .executes(c->unlock(c.getSource().getPlayerOrException(),Talent.parse(com.mojang.brigadier.arguments.StringArgumentType.getString(c,"talent")))))));
    }
    private static Component clickable(String text,String cmd){return Component.literal(text).withStyle(style->style.withColor(net.minecraft.ChatFormatting.AQUA)
        .withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.SUGGEST_COMMAND,cmd)));}
    private static int status(ServerPlayer p){
        if(!eligible(p)){p.sendSystemMessage(Component.literal("RPG: distrito no disponible."));return 0;}
        var l=WorkshopLedger.get(p.serverLevel());var t=DistrictTalents.get(p.serverLevel());var id=p.getUUID();
        p.sendSystemMessage(Component.literal("[RPG] Nivel "+DistrictTalents.level(l,id)+"/30 · XP "+DistrictTalents.xp(l,id)+" · atributos "+t.attributePoints(l,id)+" pt · ventajas "+t.perkPoints(l,id)+" pt"));
        for(var a:DistrictTalents.Attribute.values()){
            p.sendSystemMessage(clickable(a.label+" "+t.attribute(id,a)+"/20","/district_rpg attribute "+a.name().toLowerCase(Locale.ROOT)));
            for(var perk:Talent.values())if(perk.attribute==a){
                var state=t.check(l,id,perk);
                String text="  "+perk.label+" ["+perk.rank+"] · "+perk.description+" · "+switch(state){
                    case OWNED->"Aprendida";case PREREQUISITE->"Requiere "+perk.required();case ATTRIBUTE->"Atributo insuficiente";case NO_POINTS->"Sin puntos";case EXCLUSIVE->"Incompatible con otra especialización";case OK->perk.cost()+" pt";default->"No disponible";
                };
                p.sendSystemMessage(state==DistrictTalents.Result.OK?clickable(text,"/district_rpg unlock "+perk.name().toLowerCase(Locale.ROOT)):Component.literal(text));
            }
        }return 1;
    }
    static int raise(ServerPlayer p,DistrictTalents.Attribute a){
        if(!eligible(p))return 0;
        var l=WorkshopLedger.get(p.serverLevel());var t=DistrictTalents.get(p.serverLevel());var result=t.raise(l,p.getUUID(),a);
        if(result==DistrictTalents.Result.OK){refresh(p);p.sendSystemMessage(Component.literal(a.label+" "+t.attribute(p.getUUID(),a)));return 1;}
        p.sendSystemMessage(Component.literal("Atributo: "+result));return 0;
    }
    static int unlock(ServerPlayer p,Talent talent){
        if(!eligible(p))return 0;
        var result=DistrictTalents.get(p.serverLevel()).unlock(WorkshopLedger.get(p.serverLevel()),p.getUUID(),talent);
        if(result==DistrictTalents.Result.OK){refresh(p);p.sendSystemMessage(Component.literal("Ventaja aprendida: "+talent.label));return 1;}
        p.sendSystemMessage(Component.literal("Ventaja: "+result));return 0;
    }
    static int refund(ServerPlayer p,Talent talent){
        if(!eligible(p))return 0;
        var l=WorkshopLedger.get(p.serverLevel());var result=DistrictTalents.get(p.serverLevel()).refund(l,p.getUUID(),talent);
        if(result==DistrictTalents.Result.OK){refresh(p);p.sendSystemMessage(Component.literal("Ventaja devuelta: "+talent.label));return 1;}
        p.sendSystemMessage(Component.literal("No se puede devolver: "+result));return 0;
    }
}
