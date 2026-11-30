package dev.calleviva.cyberware;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Opt-in operator fixture. Regular players can inspect and activate an already installed part.
 * No items, credits or clinical transaction are granted by this experiment.
 */
public final class CyberwareRuntime {
    private CyberwareRuntime(){}
    public static void register(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("callecyberware")
            .then(Commands.literal("status").executes(c->status(c.getSource())))
            .then(Commands.literal("catalog").executes(c->catalog(c.getSource())))
            .then(Commands.literal("open").executes(c->{CyberwareNet.open(c.getSource().getPlayerOrException());return 1;}))
            .then(Commands.literal("activate").executes(c->activate(c.getSource(),null))
                .then(Commands.argument("part",StringArgumentType.word()).executes(c->activate(c.getSource(),StringArgumentType.getString(c,"part")))))
            .then(Commands.literal("test_install").requires(s->s.hasPermission(2))
                .then(Commands.argument("part",StringArgumentType.word()).suggests((c,b)->{Cyberware.CATALOG.forEach(p->b.suggest(p.id()));return b.buildFuture();})
                    .executes(c->change(c.getSource(),StringArgumentType.getString(c,"part"),true))))
            .then(Commands.literal("test_remove").requires(s->s.hasPermission(2))
                .then(Commands.argument("slot",StringArgumentType.word()).suggests((c,b)->{for(var slot:Cyberware.Slot.values())b.suggest(slot.name());return b.buildFuture();})
                    .executes(c->change(c.getSource(),StringArgumentType.getString(c,"slot"),false)))));
    }
    private static int catalog(CommandSourceStack s){
        for(var part:Cyberware.CATALOG)s.sendSuccess(()->Component.literal(part.id()+" · "+part.label()+" / "+part.maker().label+" | "+part.slot()+" | capacidad "+part.capacity()+" | precio provisional "+part.price()),false);
        return 1;
    }
    private static int status(CommandSourceStack s)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
        var p=s.getPlayerOrException();var profile=CyberwareStore.get(p.serverLevel()).profile(p.getUUID());
        s.sendSuccess(()->Component.literal("Cyberware experimental: "+profile.used()+"/"+Cyberware.CAPACITY+" · "+profile.installed()+" · revisión "+profile.revision()),false);
        s.sendSuccess(()->Component.literal("Trabajo +"+Math.round(profile.stat(Cyberware.Stat.WORK_SPEED)*100)+"% | movimiento +"+Math.round(profile.stat(Cyberware.Stat.MOVE_SPEED)*100)+"% | armadura +"+profile.stat(Cyberware.Stat.ARMOR)+" | óptica: "+profile.has(Cyberware.Ability.LOW_LIGHT)),false);
        return 1;
    }
    private static int change(CommandSourceStack s,String value,boolean install)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
        var p=s.getPlayerOrException();if(!p.isAlive()||p.isSpectator())return fail(s,"Invalid player");
        var store=CyberwareStore.get(p.serverLevel());var old=store.profile(p.getUUID());Cyberware.Change change;
        try{change=install?old.install(value):old.remove(Cyberware.Slot.valueOf(value));}
        catch(IllegalArgumentException ex){return fail(s,"Unknown slot");}
        if(change.result()!=Cyberware.Result.OK)return fail(s,change.result().name());
        store.put(p.getUUID(),change.profile());apply(p,change.profile());CyberwareNet.publishAppearance(p);return status(s);
    }
    public static Cyberware.Profile profile(ServerPlayer p){return CyberwareStore.get(p.serverLevel()).profile(p.getUUID());}
    private static int activate(CommandSourceStack s,String id)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
        return activatePart(s.getPlayerOrException(),id)?1:0;
    }
    static boolean activatePart(ServerPlayer p,String id){
        if(!p.isAlive()||p.isSpectator())return false;
        var store=CyberwareStore.get(p.serverLevel());var profile=store.profile(p.getUUID());
        long now=p.serverLevel().getServer().overworld().getGameTime();
        String chosen=id;
        if(chosen==null)chosen=profile.installed().values().stream().sorted().filter(k->Cyberware.find(k).orElseThrow().ability()!=Cyberware.Ability.NONE).findFirst().orElse("");
        var change=profile.activate(chosen,now);
        if(change.result()!=Cyberware.Result.OK){p.displayClientMessage(Component.literal("Cyberware: "+change.result()),true);return false;}
        var part=Cyberware.find(chosen).orElseThrow();
        int duration=part.pulse().duration();
        boolean success=switch(part.ability()){
            case LOW_LIGHT -> p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,duration,0,false,false));
            case RUSH -> p.getFoodData().getFoodLevel()>6&&p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,duration,1,false,true));
            case BRACE -> p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,duration,0,false,true));
            case STABILIZE -> p.getHealth()<p.getMaxHealth()/2&&p.getFoodData().getFoodLevel()>6&&p.addEffect(new MobEffectInstance(MobEffects.REGENERATION,duration,0,false,true));
            case SALVAGE_SCAN -> {dev.calleviva.workshop.RecoveryWork.scan(p);yield true;}
            case NONE -> false;
        };
        if(!success){p.displayClientMessage(Component.literal("Condiciones de activación no satisfechas."),true);return false;}
        if(part.pulse().exhaustion()>0)p.causeFoodExhaustion(part.pulse().exhaustion());
        store.put(p.getUUID(),change.profile());
        p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,p.getX(),p.getY()+1,p.getZ(),8,.25,.35,.25,.03);
        p.displayClientMessage(Component.literal(part.label()+" · "+part.ability()+" · recarga "+part.pulse().cooldown()/20+" s"),true);
        return true;
    }
    private static int fail(CommandSourceStack s,String msg){s.sendFailure(Component.literal(msg));return 0;}
    /** Transient stable IDs: no stacking on reconnect or respawn; no global time changes. */
    static void apply(LivingEntity entity,Cyberware.Profile profile){
        // Remove legacy mining modifier; extraction speed is now a domain stat.
        modifier(entity,Attributes.BLOCK_BREAK_SPEED,"work_speed",0,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(entity,Attributes.MOVEMENT_SPEED,"move_speed",profile.stat(Cyberware.Stat.MOVE_SPEED),AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(entity,Attributes.ARMOR,"armor",profile.stat(Cyberware.Stat.ARMOR),AttributeModifier.Operation.ADD_VALUE);
    }
    private static void modifier(LivingEntity entity,Holder<Attribute> attribute,String name,double value,AttributeModifier.Operation operation){
        var instance=entity.getAttribute(attribute);if(instance==null)return;
        var id=ResourceLocation.fromNamespaceAndPath("calleviva","cyberware/"+name);
        var previous=instance.getModifier(id);
        if(value==0){if(previous!=null)instance.removeModifier(id);return;}
        if(previous==null||previous.amount()!=value||previous.operation()!=operation)instance.addOrUpdateTransientModifier(new AttributeModifier(id,value,operation));
    }
    public static void tick(ServerTickEvent.Post e){
        var server=e.getServer();if(server.getTickCount()%20!=0||server.getPlayerList().getPlayers().isEmpty())return;
        var store=CyberwareStore.get(server.overworld());
        for(ServerPlayer p:server.getPlayerList().getPlayers())apply(p,store.profile(p.getUUID()));
    }
}
