package dev.cyberspace.workshop;

import net.minecraft.commands.CommandSourceStack;
import dev.cyberspace.Cyberspace;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Opt-in, empty-volume administrative fixture next to the existing street. */
public final class WorkshopCommands {
    private WorkshopCommands(){}
    private static final int X=40,Y=100,Z=0,W=16,D=12;
    public static void register(RegisterCommandsEvent event){
        var root=event.getDispatcher().register(Commands.literal("district")
                .then(Commands.literal("setup").requires(s->s.hasPermission(2)).executes(c->setup(c.getSource())))
                .then(Commands.literal("bind_map").requires(s->s.hasPermission(2)).executes(c->DistrictMap.bind(c.getSource())))
                .then(Commands.literal("alpha_status").requires(s->s.hasPermission(2)).executes(c->AlphaReadiness.show(c.getSource())))
                .then(Commands.literal("alpha_verify_closed").requires(s->s.hasPermission(4)&&s.getEntity()==null).executes(c->AlphaReadiness.verifyClosed(c.getSource())))
                .then(Commands.literal("alpha_verify_tickets").requires(s->s.hasPermission(4)&&s.getEntity()==null).executes(c->AlphaReadiness.verifyTickets(c.getSource())))
                .then(Commands.literal("alpha_bind").requires(s->s.hasPermission(2)).executes(c->AlphaInstall.bind(c.getSource())))
                .then(Commands.literal("metro_prepare").requires(s->s.hasPermission(4)).executes(c->MetroDistrict.prepare(c.getSource())))
                .then(Commands.literal("metro_activate").requires(s->s.hasPermission(4)).executes(c->MetroDistrict.activate(c.getSource())))
                .then(Commands.literal("metro").then(Commands.argument("action",com.mojang.brigadier.arguments.StringArgumentType.word())
                    .executes(c->MetroLife.execute(c.getSource().getPlayerOrException(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"action"),""))
                    .then(Commands.argument("item",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c->MetroLife.execute(c.getSource().getPlayerOrException(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"action"),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"item"))))))
                .then(Commands.literal("metro_verify_closed").requires(s->s.hasPermission(4)&&s.getEntity()==null).executes(c->MetroDistrict.verifyClosed(c.getSource())))
                .then(Commands.literal("bind_fauna").requires(s->s.hasPermission(2)).executes(c->SewerZone.bindFauna(c.getSource())))
                .then(Commands.literal("bind_housing").requires(s->s.hasPermission(2)).executes(c->HousingExpansion.bind(c.getSource())))
                .then(Commands.literal("bind_frontier").requires(s->s.hasPermission(2)).executes(c->DangerZones.bind(c.getSource())))
                .then(Commands.literal("inventory_enable").requires(s->s.hasPermission(2)).executes(c->{var w=WorkshopLedger.get(c.getSource().getServer().overworld());if(!w.mapBound())return 0;w.enableInventory();c.getSource().sendSuccess(()->Component.literal("Inventario limitado activo: hotbar 9; mochila equipada con 9 espacios propios."),true);return 1;}))
                .then(Commands.literal("factions").requires(s->s.hasPermission(2)).then(Commands.literal("enable").executes(c->DistrictFactions.enable(c.getSource()))).then(Commands.literal("status").executes(c->DistrictFactions.status(c.getSource()))))
                .then(Commands.literal("status").executes(c->status(c.getSource())))
                .then(Commands.literal("affinities").executes(c->{var player=c.getSource().getPlayerOrException();var ledger=WorkshopLedger.get(player.serverLevel());var id=player.getUUID();for(var f:FactionAffinity.Faction.values())player.sendSystemMessage(Component.literal(f.label+" · "+ledger.affinity.score(id,f)+"/100 · "+ledger.affinity.standing(id,f)));player.sendSystemMessage(Component.literal("S03: "+(DangerZones.permitted(player,DangerZones.Zone.YARD)?"acceso":"cerrado")+" · Q03: "+(DangerZones.permitted(player,DangerZones.Zone.DEEP)?"acceso":"cerrado")));return 1;}))
                .then(Commands.literal("resources").executes(c->ResourceGuide.show(c.getSource().getPlayerOrException())))
                .then(Commands.literal("skills").executes(c->skills(c.getSource())))
                .then(Commands.literal("profession").executes(c->skills(c.getSource()))
                    .then(Commands.literal("uniform").then(Commands.argument("job",com.mojang.brigadier.arguments.StringArgumentType.word())
                        .suggests((c,b)->b.suggest("recolector").suggest("repartidor").suggest("mecanico").suggest("comerciante").buildFuture())
                        .executes(c->uniform(c.getSource(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"job"))))))
                .then(Commands.literal("missions").executes(c->CleanupService.status(c.getSource().getPlayerOrException()))
                    .then(Commands.literal("accept").then(Commands.argument("kind",com.mojang.brigadier.arguments.StringArgumentType.word()).suggests((c,b)->b.suggest("market").suggest("incident").buildFuture()).executes(c->CleanupService.execute(c.getSource().getPlayerOrException(),"accept",com.mojang.brigadier.arguments.StringArgumentType.getString(c,"kind")))))
                    .then(Commands.literal("finish").then(Commands.argument("kind",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c->CleanupService.execute(c.getSource().getPlayerOrException(),"finish",com.mojang.brigadier.arguments.StringArgumentType.getString(c,"kind")))))
                    .then(Commands.literal("cancel").then(Commands.argument("kind",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c->CleanupService.execute(c.getSource().getPlayerOrException(),"cancel",com.mojang.brigadier.arguments.StringArgumentType.getString(c,"kind"))))))
                .then(Commands.literal("mechanic").executes(c->MechanicService.status(c.getSource().getPlayerOrException()))
                    .then(Commands.literal("accept").then(Commands.argument("quantity",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,2)).executes(c->MechanicService.execute(c.getSource().getPlayerOrException(),"accept",com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"quantity")))))
                    .then(Commands.literal("work").executes(c->MechanicService.execute(c.getSource().getPlayerOrException(),"work",0)))
                    .then(Commands.literal("cancel").executes(c->MechanicService.execute(c.getSource().getPlayerOrException(),"cancel",0))))
                .then(Commands.literal("transport")
                    .executes(c->DeliveryService.status(c.getSource().getPlayerOrException()))
                    .then(Commands.literal("accept").then(Commands.argument("quantity",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,6))
                        .executes(c->DeliveryService.execute(c.getSource().getPlayerOrException(),DeliveryService.Action.ACCEPT,com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"quantity")))))
                    .then(Commands.literal("pickup").executes(c->DeliveryService.execute(c.getSource().getPlayerOrException(),DeliveryService.Action.PICKUP,0)))
                    .then(Commands.literal("deliver").executes(c->DeliveryService.execute(c.getSource().getPlayerOrException(),DeliveryService.Action.DELIVER,0)))
                    .then(Commands.literal("return").executes(c->DeliveryService.execute(c.getSource().getPlayerOrException(),DeliveryService.Action.RETURN,0)))
                    .then(Commands.literal("cancel").executes(c->DeliveryService.execute(c.getSource().getPlayerOrException(),DeliveryService.Action.CANCEL,0))))
                .then(Commands.literal("clinic_practice").then(Commands.argument("part",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c->ClinicService.practice(c.getSource().getPlayerOrException(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"part")))))
                .then(Commands.literal("clinic_service")
                    .then(Commands.literal("consent").then(Commands.argument("operator",net.minecraft.commands.arguments.EntityArgument.player()).then(Commands.argument("part",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c->ClinicService.consent(c.getSource().getPlayerOrException(),net.minecraft.commands.arguments.EntityArgument.getPlayer(c,"operator"),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"part"))))))
                    .then(Commands.literal("revoke").executes(c->ClinicService.revoke(c.getSource().getPlayerOrException())))
                    .then(Commands.literal("treat").then(Commands.argument("patient",net.minecraft.commands.arguments.EntityArgument.player()).then(Commands.argument("part",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c->ClinicService.treat(c.getSource().getPlayerOrException(),net.minecraft.commands.arguments.EntityArgument.getPlayer(c,"patient"),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"part")))))))
                .then(Commands.literal("backpack").executes(c->BackpackService.open(c.getSource().getPlayerOrException()))
                    .then(Commands.literal("equip").executes(c->BackpackService.equip(c.getSource().getPlayerOrException())))
                    .then(Commands.literal("unequip").executes(c->BackpackService.unequip(c.getSource().getPlayerOrException()))))
                .then(Commands.literal("housing").executes(c->HousingService.status(c.getSource().getPlayerOrException())).then(Commands.literal("renew").executes(c->HousingService.renew(c.getSource().getPlayerOrException()))))
                .then(Commands.literal("rent").then(Commands.argument("unit",com.mojang.brigadier.arguments.IntegerArgumentType.integer(HousingService.FIRST,HousingService.MAX))
                    .executes(c->HousingService.rent(c.getSource().getPlayerOrException(),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"unit")))))
                .then(Commands.literal("buy").then(Commands.argument("item",com.mojang.brigadier.arguments.StringArgumentType.word())
                    .executes(c->MarketTerminalBlock.buyMaterial(c.getSource().getPlayerOrException(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"item"))))));
    }
    private static int uniform(CommandSourceStack s,String job){
        var p=s.getPlayer();if(p==null||p.isCreative()||p.isSpectator()||!p.isAlive()||p.serverLevel()!=s.getServer().overworld())return fail(s,"Jugador del distrito requerido");
        var l=WorkshopLedger.get(p.serverLevel());var g=WorkerCycle.Layout.district();
        var mara=WorkerCycle.unique(WorkerCycle.inhabitants(p.serverLevel(),l)).get(WorkerNpc.Role.MARA);
        if(!l.mapBound()||!l.workHours()||!WorkerCycle.at(mara,g.fixer())||mara.panicked(l.activeTicks())||p.distanceToSqr(mara)>16||!p.hasLineOfSight(mara))return fail(s,"Visita a Mara en horario de atención");
        var skill=switch(job){case "recolector"->WorkshopLedger.Profession.RECOVERY;case "repartidor"->WorkshopLedger.Profession.LOGISTICS;case "mecanico"->WorkshopLedger.Profession.MECHANIC;case "comerciante"->WorkshopLedger.Profession.TRADER;default->null;};
        if(skill==null)return fail(s,"Profesión sin uniforme disponible");
        var result=l.claimUniform(p.getUUID(),skill,p.getInventory(),36);
        p.sendSystemMessage(Component.literal("Uniforme profesional: "+result));return result==WorkshopLedger.UniformResult.OK?1:0;
    }
    private static int skills(CommandSourceStack s){
        var p=s.getPlayer();if(p==null)return fail(s,"Player required");
        var ledger=WorkshopLedger.get(s.getServer().overworld());
        for(var job:ProfessionCatalog.Job.values()){
            if(job==ProfessionCatalog.Job.TRADER){var pgr=ledger.profession(p.getUUID(),WorkshopLedger.Profession.TRADER);p.sendSystemMessage(Component.literal("Comerciante · "+ProfessionCatalog.rank(pgr.level())+" · "+pgr.xp()+" XP · suministros originales y lotes"));continue;}
            if(job==ProfessionCatalog.Job.CHEMIST){var progress=ledger.profession(p.getUUID(),WorkshopLedger.Profession.CHEMIST);p.sendSystemMessage(Component.literal("Alquimista · "+(ledger.alchemistTrained(p.getUUID())?ProfessionCatalog.rank(progress.level())+" · "+progress.xp()+" XP":"prácticas U02 "+ledger.agriculture.practices(p.getUUID())+"/2 o favores Q01 "+ledger.chemicalFavors(p.getUUID())+"/2")+" · consulta U02 o Sable"));continue;}
            if(job==ProfessionCatalog.Job.COOK){var progress=ledger.profession(p.getUUID(),WorkshopLedger.Profession.COOK);p.sendSystemMessage(Component.literal("Cocinero · "+ProfessionCatalog.rank(progress.level())+" · "+progress.xp()+" XP · consulta a Ivo"));continue;}
            if(job==ProfessionCatalog.Job.RIPPERDOC){
                var progress=ledger.profession(p.getUUID(),WorkshopLedger.Profession.RIPPERDOC);
                p.sendSystemMessage(Component.literal("Matasanos · acreditaciones "+ledger.clinicalPractice(p.getUUID())+"/2 · "+ProfessionCatalog.rank(progress.level())+" · "+progress.xp()+" XP · sin uniforme ni implante profesional todavía"));continue;
            }
            if(!job.live){p.sendSystemMessage(Component.literal(job.label+" · en desarrollo · "+job.activity));continue;}
            var skill=WorkshopLedger.Profession.valueOf(job.name());var progress=ledger.profession(p.getUUID(),skill);
            p.sendSystemMessage(Component.literal(job.label+" · "+ProfessionCatalog.rank(progress.level())+" · nivel "+progress.level()+"/5 · "+progress.xp()+" XP"+(progress.level()<5?" / "+progress.nextThreshold():" · rango máximo")+" · XP diaria a rendimiento completo restante "+progress.remainingToday(ledger.activeTicks()/WorkshopLedger.DAY)));
            p.sendSystemMessage(Component.literal("N2 uniforme "+(ledger.uniformClaimed(p.getUUID(),skill)?"reclamado":progress.level()>=2?"disponible":"bloqueado")+" · N4 implante "+job.implant+(progress.level()>=4?" autorizado":" bloqueado")+(skill==WorkshopLedger.Profession.LOGISTICS?" · carga máxima "+ledger.deliveryLimit(p.getUUID()):"")));
        }
        p.sendSystemMessage(Component.literal("Uniforme: visita a Mara y usa /district profession uniform recolector|repartidor|mecanico|comerciante"));
        return 1;
    }
    private static int status(CommandSourceStack s){
        var player=s.getPlayer();
        if(player==null)return fail(s,"Player required");
        var ledger=WorkshopLedger.get(s.getLevel());
        s.sendSuccess(()->Component.translatable("workshop.cyberspace.status",ledger.credits(player.getUUID()),ledger.scrap(),ledger.electronics(),ledger.budget()),false);
        s.sendSuccess(()->Component.translatable("workshop.cyberspace.production",ledger.activeTicks()/WorkshopLedger.DAY+1,(ledger.activeTicks()%WorkshopLedger.DAY)/WorkshopLedger.PHASE,ledger.workshopKits(),ledger.workshopFunds(),ledger.trust(player.getUUID())),false);
        s.sendSuccess(()->Component.literal("NPC cargo: Sima="+ledger.collectorCargo()+" EL; depot="+ledger.depotElectronics()+" EL; Rook="+ledger.carrierElectronics()+" EL / "+ledger.carrierKits()+" KI"),false);
        return 1;
    }
    private static int fail(CommandSourceStack s,String message){s.sendFailure(Component.literal(message));return 0;}
    private static int setup(CommandSourceStack s){
        ServerLevel level=s.getLevel();
        if(WorkshopLedger.get(level).mapBound())return fail(s,"District map already bound");
        if(level!=s.getServer().overworld()||s.getPosition().distanceToSqr(X+8,Y+2,Z+6)>32*32)
            return fail(s,"New flat Overworld only, near 48 102 6");
        for(int x=X;x<X+W;x++)for(int z=Z;z<Z+D;z++){
            if(!level.hasChunkAt(new BlockPos(x,Y,z)))return fail(s,"Load all workshop chunks first");
            for(int y=Y;y<=Y+4;y++)if(!level.getBlockState(new BlockPos(x,y,z)).isAir())
                return fail(s,"Workshop volume must be entirely empty; never overwrite an existing world");
        }
        for(int x=0;x<W;x++)for(int z=0;z<D;z++){
            var floor=(x<7?Blocks.DEEPSLATE_TILES:Blocks.SMOOTH_STONE);
            level.setBlock(new BlockPos(X+x,Y,Z+z),floor.defaultBlockState(),Block.UPDATE_ALL);
            if(z==0||z==D-1||x==0||x==W-1&&z!=5&&z!=6)
                for(int y=1;y<=3;y++)level.setBlock(new BlockPos(X+x,Y+y,Z+z),Blocks.DEEPSLATE_BRICKS.defaultBlockState(),Block.UPDATE_ALL);
        }
        // Two scrap nodes and one electronics node: exactly the GDD's first recovery route.
        for(int z:new int[]{3,8})level.setBlock(new BlockPos(X+3,Y+1,Z+z),WorkshopContent.SCRAP_NODE.get().defaultBlockState(),Block.UPDATE_ALL);
        level.setBlock(new BlockPos(X+5,Y+1,Z+5),WorkshopContent.ELECTRONICS_NODE.get().defaultBlockState(),Block.UPDATE_ALL);
        level.setBlock(new BlockPos(X+12,Y+1,Z+5),WorkshopContent.TERMINAL.get().defaultBlockState(),Block.UPDATE_ALL);
        for(int x:new int[]{2,13})for(int z:new int[]{2,9})level.setBlock(new BlockPos(X+x,Y+1,Z+z),Blocks.SEA_LANTERN.defaultBlockState(),Block.UPDATE_ALL);
        level.setBlock(new BlockPos(X+12,Y+1,Z+3),Blocks.SMITHING_TABLE.defaultBlockState(),Block.UPDATE_ALL);
        level.setBlock(new BlockPos(X+13,Y+1,Z+3),Blocks.BLAST_FURNACE.defaultBlockState(),Block.UPDATE_ALL);
        level.setBlock(new BlockPos(X+11,Y+1,Z+3),Blocks.CRAFTING_TABLE.defaultBlockState(),Block.UPDATE_ALL);
        level.setBlock(new BlockPos(X+12,Y+1,Z+8),WorkshopContent.MARKET.get().defaultBlockState(),Block.UPDATE_ALL);
        level.setBlock(new BlockPos(X+13,Y+1,Z+8),WorkshopContent.FOOD_STALL.get().defaultBlockState(),Block.UPDATE_ALL);
        // The same fixed roster is created only on first empty-volume setup.
        var layout=WorkerCycle.Layout.real();
        int spawned=0;
        for(var role:WorkerNpc.Role.values()){
            if(!layout.homes().containsKey(role))continue;
            var npc=Cyberspace.WORKER.get().create(level);
            if(npc==null)continue;
            var p=layout.homes().get(role);
            npc.assign(role);npc.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);
            if(level.addFreshEntity(npc))spawned++;
        }
        final int count=spawned;
        s.sendSuccess(()->Component.literal("Experimental workshop built; workers "+count+"/5. Enter from east at 55 101 5. Survival: use the terminal and recovery nodes; merchants work by district schedule."),false);
        return 1;
    }
}
