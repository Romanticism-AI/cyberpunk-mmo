package dev.cyberspace.workshop;

import java.util.EnumSet;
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
import static dev.cyberspace.workshop.DistrictTalents.Talent;

/** Server-owned passive modifiers with distinct identifiers from implants, equipment and professions. */
public final class DistrictTalentRuntime {
    private DistrictTalentRuntime(){}
    private static boolean eligible(ServerPlayer p){
        var level=p.serverLevel();
        return p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&level==level.getServer().overworld()
            &&WorkerCycle.DISTRICT_AREA.contains(p.position())&&level.hasChunkAt(DistrictMap.TERMINAL)
            &&level.getBlockState(DistrictMap.TERMINAL).is(WorkshopContent.TERMINAL.get());
    }
    public static void tick(ServerTickEvent.Post e){
        if(e.getServer().getTickCount()%20!=0)return;
        for(var p:e.getServer().getPlayerList().getPlayers())refresh(p);
    }
    private static void refresh(ServerPlayer p){
        var level=p.serverLevel().getServer().overworld();
        var active=eligible(p)?DistrictTalents.get(level).active(WorkshopLedger.get(level),p.getUUID()):EnumSet.noneOf(Talent.class);
        apply(p,active);
    }
    static void apply(LivingEntity entity,EnumSet<Talent> active){
        modifier(entity,Attributes.MOVEMENT_SPEED,Talent.STREET_LEGS,.04,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL,active);
        modifier(entity,Attributes.SAFE_FALL_DISTANCE,Talent.SOFT_LANDING,2,AttributeModifier.Operation.ADD_VALUE,active);
        modifier(entity,Attributes.ARMOR,Talent.TOUGH_SKIN,1,AttributeModifier.Operation.ADD_VALUE,active);
        modifier(entity,Attributes.KNOCKBACK_RESISTANCE,Talent.STEADY_STANCE,.1,AttributeModifier.Operation.ADD_VALUE,active);
        modifier(entity,Attributes.ATTACK_SPEED,Talent.QUICK_HANDS,.08,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL,active);
        modifier(entity,Attributes.MAX_HEALTH,Talent.SURVIVOR,2,AttributeModifier.Operation.ADD_VALUE,active);
        if(entity.getHealth()>entity.getMaxHealth())entity.setHealth(entity.getMaxHealth());
    }
    static ResourceLocation modifierId(Talent t){return ResourceLocation.fromNamespaceAndPath("cyberspace","talent_"+t.name().toLowerCase(java.util.Locale.ROOT));}
    private static void modifier(LivingEntity entity,Holder<Attribute> attribute,Talent talent,double amount,AttributeModifier.Operation op,EnumSet<Talent> active){
        var instance=entity.getAttribute(attribute);if(instance==null)return;
        var id=modifierId(talent);var old=instance.getModifier(id);
        if(!active.contains(talent)){if(old!=null)instance.removeModifier(id);return;}
        if(old==null||old.amount()!=amount||old.operation()!=op)instance.addOrUpdateTransientModifier(new AttributeModifier(id,amount,op));
    }
    public static void register(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("district_rpg")
            .executes(c->status(c.getSource().getPlayerOrException()))
            .then(Commands.literal("unlock").then(Commands.argument("talent",com.mojang.brigadier.arguments.StringArgumentType.word())
                .suggests((c,b)->{for(var t:Talent.values())b.suggest(t.name().toLowerCase(java.util.Locale.ROOT));return b.buildFuture();})
                .executes(c->unlock(c.getSource().getPlayerOrException(),Talent.parse(com.mojang.brigadier.arguments.StringArgumentType.getString(c,"talent")))))));
    }
    private static int status(ServerPlayer p){
        if(!eligible(p)){p.sendSystemMessage(Component.literal("RPG: señal del distrito no disponible."));return 0;}
        var level=p.serverLevel();var ledger=WorkshopLedger.get(level);var talents=DistrictTalents.get(level);var id=p.getUUID();
        int jobs=ledger.completedDistrictJobs(id),next=DistrictTalents.next(jobs);
        p.sendSystemMessage(Component.literal("[RPG] Trabajos liquidados: "+jobs+" · Puntos disponibles: "+talents.available(ledger,id)+(next<0?" · Máximo de esta etapa":" · Próximo punto: "+next+" trabajos")));
        for(var t:Talent.values()){
            var state=talents.check(ledger,id,t);
            String text=t.path+" / "+t.label+" · "+t.description+" · "+t.cost+" pt · "+switch(state){
                case OWNED->"Aprendido";case PREREQUISITE->"Requiere "+t.prerequisite.label;case NO_POINTS->"Puntos insuficientes";case OK->"Desbloquear";default->"No disponible";
            };
            var row=Component.literal(text);
            if(state==DistrictTalents.Result.OK)row.withStyle(style->style.withColor(net.minecraft.ChatFormatting.AQUA)
                .withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.SUGGEST_COMMAND,"/district_rpg unlock "+t.name().toLowerCase(java.util.Locale.ROOT))));
            p.sendSystemMessage(row);
        }return 1;
    }
    private static int unlock(ServerPlayer p,Talent talent){
        if(!eligible(p))return 0;
        var result=DistrictTalents.get(p.serverLevel()).unlock(WorkshopLedger.get(p.serverLevel()),p.getUUID(),talent);
        if(result==DistrictTalents.Result.OK){refresh(p);p.sendSystemMessage(Component.literal("Talento aprendido: "+talent.label));return 1;}
        p.sendSystemMessage(Component.literal("No se pudo aprender el talento: "+result));return 0;
    }
}
