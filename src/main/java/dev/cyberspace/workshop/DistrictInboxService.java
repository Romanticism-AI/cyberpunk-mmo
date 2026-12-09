package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import static dev.cyberspace.workshop.LinkInboxData.Channel;
import static dev.cyberspace.workshop.LinkInboxData.Notice;

/** Live messages from the authoritative district ledger. Reading is never accepting or settling. */
public final class DistrictInboxService {
    private DistrictInboxService() {}
    private static boolean available(ServerLevel level) {
        var ledger=WorkshopLedger.get(level);
        return UrbanDistrict.signal(level,ledger)&&!ledger.alphaProvisioning();
    }
    private static boolean eligible(ServerPlayer p, ServerLevel level) {
        return p.serverLevel() == level && p.isAlive() && !p.isCreative() && !p.isSpectator()
                && SewerZone.playerArea(WorkshopLedger.get(level),p.position());
    }
    static List<Notice> notices(WorkshopLedger ledger, UUID player) {
        if (!ledger.mapBound()) return List.of();
        var result = new ArrayList<Notice>();
        String day = Long.toString(ledger.activeTicks() / WorkshopLedger.DAY);
        var g = WorkerCycle.Layout.district();
        if (player.equals(ledger.owner())) {
            result.add(new Notice(Channel.FIXER_ACTIVE, ledger.supplyContractId().toString(), ledger.supplyPriority()?"Mara":"Taro",
                    "Tienes un encargo de suministro activo. Entrega 3 CH y 1 EL en " + (ledger.supplyPriority()?g.fixer():g.mechanic()).toShortString() + "."));
        } else if (ledger.published() && ledger.supplyAcceptCheck(player)==WorkshopLedger.Result.ACCEPTED) {
            result.add(new Notice(Channel.FIXER_OFFER, ledger.supplyOfferKey(), ledger.supplyPriority()?"Mara":"Taro",
                    (ledger.supplyPriority()?"Emergencia industrial. ":"Pedido ordinario del taller. ")+"Consulta "+(ledger.supplyPriority()?g.fixer():g.mechanic()).toShortString() + "."));
        }
        var lot = ledger.activeDelivery(player);
        if (lot != null) {
            boolean pickup = lot.state() == DeliveryLot.State.RESERVED;
            result.add(new Notice(Channel.DELIVERY_ACTIVE, lot.id() + ":" + lot.state(), pickup ? "Nela" : "Taro",
                    (pickup ? "Retira " + lot.quantity() + " CH en " + g.merchant().toShortString() + ". /district transport pickup"
                            : "Entrega " + lot.quantity() + " CH en " + g.mechanic().toShortString() + ". /district transport deliver")));
        } else {
            int offer = ledger.deliveryOffer(player);
            if (offer > 0) result.add(new Notice(Channel.DELIVERY_OFFER, day, "Taro",
                    "El taller necesita transporte de hasta " + offer + " CH. Consulta /district transport y acércate al taller."));
        }
        var deliveryResult=ledger.deliveryOutcome(player);
        if(deliveryResult!=null)result.add(new Notice(Channel.DELIVERY_RESULT,deliveryResult.lot()+":"+deliveryResult.reason(),"Nela",
            switch(deliveryResult.reason()){
                case RESERVATION_EXPIRED->"Venció la reserva de "+deliveryResult.quantity()+" CH antes de recoger. Se liberaron existencias y presupuesto.";
                case CUSTODY_EXPIRED->"Venció el plazo de custodia de "+deliveryResult.quantity()+" CH. El lote lógico regresó al registro comercial. No hay pago ni XP.";
                case CANCELLED->"Reserva cancelada. No se cobró ni se pagó el encargo.";
                case RETURNED->"Devolución de "+deliveryResult.quantity()+" CH confirmada. No hay pago por entrega.";
            }));
        var mechanic = ledger.mechanicJob();
        if (mechanic != null && player.equals(mechanic.owner())) {
            long remaining = Math.max(0, (mechanic.deadline() - ledger.activeTicks()) / 20);
            result.add(new Notice(Channel.MECHANIC_ACTIVE, mechanic.id().toString(), "Taro",
                    "Pedido de " + mechanic.quantity() + " kits. Quedan " + remaining + " s activos. Banco " + g.mechanic().toShortString() + ". /district mechanic work"));
        } else {
            int offer = ledger.mechanicOffer(player);
            if (offer > 0) result.add(new Notice(Channel.MECHANIC_OFFER, day, "Taro",
                    "Necesito fabricar hasta " + offer + " kits. Consulta el banco del taller; /district mechanic."));
        }
        for (var kind : CleanupJob.Kind.values()) {
            var job = ledger.cleanup(kind);
            if (job == null) continue;
            boolean market = kind == CleanupJob.Kind.MARKET;
            String sender = market ? "Nela" : "Mara";
            String action = kind.name().toLowerCase(java.util.Locale.ROOT);
            if (player.equals(job.owner())) {
                boolean finished = job.remaining() == 0;
                result.add(new Notice(market ? Channel.MARKET_ACTIVE : Channel.INCIDENT_ACTIVE,
                        job.source() + ":" + job.deadline() + ":" + finished, sender,
                        finished ? "Limpieza terminada. Regresa a mi puesto o se liquidará automáticamente al vencimiento. /district missions finish " + action
                        : "Quedan " + job.remaining() + " residuos. Contenedor " + CleanupService.bin(kind).toShortString() + "."));
            } else if (ledger.cleanupOffer(kind,player)==WorkshopLedger.CleanupResult.OK) {
                result.add(new Notice(market ? Channel.MARKET_OFFER : Channel.INCIDENT_OFFER,
                        Long.toString(job.source()), sender, kind.label + ": " + job.remaining()
                        + " residuos pendientes. Consulta conmigo disponibilidad y presupuesto."));
            }
        }
        var foodOrder=ledger.community.order();
        if(foodOrder!=null&&player.equals(foodOrder.owner()))result.add(new Notice(Channel.FOOD_ACTIVE,foodOrder.id().toString(),"Ivo","Entrega 4 unidades proteicas (biomasa, carne o cuerpos de rata) al comedor comunitario. Pago reservado: "+foodOrder.pay()+" cr."));
        else if(ledger.community.offer(ledger)&&ledger.canAcceptJob(player,ledger.community.emergency(ledger))&&(ledger.community.emergency(ledger)||ledger.community.interested(player))){
            boolean urgent=ledger.community.emergency(ledger);
            result.add(new Notice(urgent?Channel.FOOD_EMERGENCY:Channel.FOOD_REQUEST,Long.toString(ledger.community.shortage()),urgent?"Mara":"Ivo",urgent?"Emergencia: el comedor casi no tiene raciones. Necesitamos 4 unidades proteicas (biomasa, carne o cuerpos de rata). Consulta mi oficina; entrega a Ivo. "+ledger.jobBlockReason(player,true):"Necesito provisiones para el comedor comunitario: 4 unidades proteicas (biomasa, carne o cuerpos de rata). Pásate por mi puesto si te interesa."));
        }
        var hunt=ledger.huntOrder();
        if(hunt!=null&&player.equals(hunt.owner()))result.add(new Notice(Channel.HUNT_ACTIVE,hunt.id().toString(),"Ivo",
            "Abastecimiento U01: reúne 2 cuerpos de rata o carnes. Pago reservado: "+hunt.pay()+" cr. Plazo: "+Math.max(0,(hunt.deadline()-ledger.activeTicks())/20)+" s activos. Consulta Encargos para seguir la ruta."));
        var chemical=ledger.chemicalJob();
        if(chemical!=null&&player.equals(chemical.owner()))result.add(new Notice(Channel.CHEMICAL_ACTIVE,chemical.id().toString(),"Dra. Selene Voss",
            "Q01: prepara "+chemical.quantity()+" celdas en mi laboratorio. Pago reservado: "+chemical.pay()+" cr. Plazo: "+Math.max(0,(chemical.deadline()-ledger.activeTicks())/20)+" s activos. Consulta Encargos."));
        var kitchen=ledger.kitchenJob();
        if(kitchen!=null&&player.equals(kitchen.owner()))result.add(new Notice(Channel.COOK_ACTIVE,kitchen.id().toString(),"Ivo","Prepara "+kitchen.label()+" en mi comedor. Plazo: "+(kitchen.deadline()-ledger.activeTicks())/20+" s activos."));
        else if(ledger.kitchenOffer(player)>0||ledger.specialOffer(player,MenuFood.PIZZA)||ledger.specialOffer(player,MenuFood.FRESH))result.add(new Notice(Channel.COOK_OFFER,Long.toString(ledger.activeTicks()/WorkshopLedger.PHASE),"Ivo","Hay pedidos de cocina disponibles. Consulta el comedor y las recetas de tu rango."));
        var civil=ledger.civilOutcome(player);if(civil!=null)result.add(civil.notice());
        var intervention=ledger.combat.contract(player,ledger.activeTicks());
        if(intervention!=null)result.add(new Notice(Channel.INTERVENTION_ACTIVE,Long.toString(intervention.expires()),"Mara",
            "Intervención voluntaria en apoyo de "+DistrictCombat.label(intervention.sponsor())+". Consulta Encargos para ver el estado. No implica afiliación permanente."));
        var outcome=ledger.combat.outcome(player);
        if(outcome!=null)result.add(new Notice(Channel.INTERVENTION_RESULT,outcome.tick()+":"+outcome.result(),"Mara",
            switch(outcome.result()){
                case COMPLETED->"Intervención concluida a favor de "+DistrictCombat.label(outcome.sponsor())+". Se registró la experiencia y la reputación correspondientes.";
                case WITHDRAWN->"Intervención interrumpida. Se registró la retirada, sin recompensa.";
                case CANCELLED->"Intervención cancelada. No se entregaron recompensas.";
                case EXPIRED->"Venció el plazo de la intervención. Se liberó la reserva; no se entregaron recompensas.";
            }));
        if(ledger.welcomeEnabled(player)&&ledger.welcome.stage(player)==WelcomeContract.Stage.READY)
            result.add(new Notice(Channel.WELCOME_READY,"welcome:ready","Mara","Trabajo confirmado. Regresa a mi oficina para reclamar tu mochila de nueve espacios. No se entrega por teléfono."));
        var story=DistrictStory.notice(ledger,player);if(story!=null)result.add(story);
        var request=ledger.metroPlayerOrders.own(player);
        if(ledger.metroEnabled()&&request!=null){
            if(request.filled())result.add(new Notice(Channel.PLAYER_ORDER_READY,"order:"+request.id(),"Lonja","Tu pedido "+request.label()+" está listo con Eren. No debes pagar otra vez."));
            else if(!request.active(ledger.activeTicks()))result.add(new Notice(Channel.PLAYER_ORDER_EXPIRED,"order:"+request.id(),"Lonja","Tu pedido venció. Recupera "+request.price()+" cr con Alma."));
        }
        // Routine expenses remain in the journal; they do not flood the phone or discover contacts.
        ledger.linkReceipts(player).stream().filter(receipt->receipt.kind().notifies()).reduce((first,last)->last)
            .ifPresent(receipt->result.add(receipt.notice()));
        return List.copyOf(result);
    }
    static List<Notice> reachableNotices(WorkshopLedger ledger, LinkPersonalData personal, UUID player) {
        var result = new ArrayList<Notice>();
        for (var n : notices(ledger, player)) {
            var contact = LinkPersonalData.Contact.parse(n.sender());
            if (contact == null) continue;
            boolean assigned = switch(n.channel()) {
                case FIXER_ACTIVE, DELIVERY_ACTIVE, MECHANIC_ACTIVE, MARKET_ACTIVE, INCIDENT_ACTIVE, RECEIPT, INTERVENTION_ACTIVE, INTERVENTION_RESULT, DELIVERY_RESULT, CIVIL_RESULT, COOK_ACTIVE, FOOD_ACTIVE, FOOD_EMERGENCY, HUNT_ACTIVE, CHEMICAL_ACTIVE, WELCOME_READY, PLAYER_ORDER_READY, PLAYER_ORDER_EXPIRED -> true;
                default -> false;
            };
            // An existing assignment authorizes its participating NPCs to contact its owner.
            // Unknown unsolicited contacts require actual completed work plus relevant experience.
            boolean referral = ledger.completedDistrictJobs(player) >= 3 && switch(contact) {
                case MARA -> true;
                case NELA -> ledger.profession(player, WorkshopLedger.Profession.RECOVERY).level() >= 2;
                case TARO -> ledger.profession(player, WorkshopLedger.Profession.MECHANIC).level() >= 2;
                default -> false;
            };
            if (personal.known(player, contact) || assigned) result.add(n);
            else if (referral) {
                String intro = switch(contact) {
                    case MARA -> "He oído hablar de tus trabajos en el distrito. ";
                    case NELA -> "Me recomendaron tus servicios de recuperación. ";
                    case TARO -> "Me han hablado de tu experiencia en el taller. ";
                    default -> "";
                };
                result.add(new Notice(n.channel(),n.key(),n.sender(),intro+n.body()));
            }
        }
        return List.copyOf(result);
    }
    public static void tick(ServerTickEvent.Post event) {
        var level = event.getServer().overworld();
        // Bound cadence; no chunk tickets, no scans outside the district, no client authority.
        if(level.getGameTime()%20==0){
            boolean online=available(level);
            for(var p:event.getServer().getPlayerList().getPlayers()){
                if(LinkTracking.current(p).isEmpty())continue;
                if(!online||!eligible(p,level))LinkTracking.clear(p);
                else LinkTracking.update(p,WorkshopLedger.get(level));
            }
        }
        if (level.getGameTime() % 100 != 0 || !available(level)) return;
        var ledger = WorkshopLedger.get(level);
        var inbox = LinkInboxData.get(level);
        var personal = LinkPersonalData.get(level);
        var bulletin=LinkDistrictBulletin.current(DistrictFactions.State.get(level),ledger.activeTicks());
        for (var player : level.players()) {
            if (!eligible(player, level)) continue;
            int added = 0;
            String sender="";
            for (var notice : reachableNotices(ledger, personal, player.getUUID())) {
                if (!inbox.observe(player.getUUID(), notice)) {
                    if (!personal.known(player.getUUID(), LinkPersonalData.Contact.parse(notice.sender()))) personal.record(player.getUUID(), notice, ledger.activeTicks());
                    continue;
                }
                personal.record(player.getUUID(), notice, ledger.activeTicks());
                if (!personal.muted(player.getUUID(), LinkPersonalData.Contact.parse(notice.sender()))) {added++;sender=notice.sender();}
            }
            if(bulletin.alert()&&inbox.observe(player.getUUID(),bulletin.notice())){
                LinkPhoneNet.hud(player,"bulletin",bulletin.title(),bulletin.body());
                player.sendSystemMessage(Component.literal("[Red del distrito] "+bulletin.body()));
            }
            for(var notice:UrbanEvents.notices(ledger))if(inbox.observe(player.getUUID(),notice)){
                player.sendSystemMessage(Component.literal("[Red del distrito] "+notice.body()));
                LinkPhoneNet.hud(player,"bulletin","Turno urbano",notice.body());
            }
            if (added > 0) {
                LinkPhoneNet.hud(player,"alert",added==1?sender:"District Link",added==1?"Nuevo mensaje · J para abrir":added+" mensajes nuevos · J para abrir");
                player.sendSystemMessage(Component.literal("[District Link] " + added + " mensaje(s) nuevo(s). J / /districtlink inbox"));
            }
        }
    }
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("districtlink")
                 .then(Commands.literal("phone").executes(c -> {LinkPhoneNet.send(c.getSource().getPlayerOrException(),true);return 1;}))
                .then(Commands.literal("inbox").executes(c -> show(c.getSource().getPlayerOrException())))
                .then(Commands.literal("receipts").executes(c -> receipts(c.getSource().getPlayerOrException())))
                .then(Commands.literal("interests").executes(c -> interests(c.getSource().getPlayerOrException())))
                .then(Commands.literal("reply").then(Commands.argument("channel",com.mojang.brigadier.arguments.StringArgumentType.word())
                    .then(Commands.argument("key",com.mojang.brigadier.arguments.StringArgumentType.word())
                        .then(Commands.argument("choice",com.mojang.brigadier.arguments.StringArgumentType.word())
                            .suggests((c,b)->b.suggest("interested").suggest("later").buildFuture())
                            .executes(c->reply(c.getSource().getPlayerOrException(),
                                com.mojang.brigadier.arguments.StringArgumentType.getString(c,"channel"),
                                com.mojang.brigadier.arguments.StringArgumentType.getString(c,"key"),
                                com.mojang.brigadier.arguments.StringArgumentType.getString(c,"choice")))))))
                .then(Commands.literal("contacts").executes(c -> contacts(c.getSource().getPlayerOrException())))
                .then(Commands.literal("history").executes(c -> history(c.getSource().getPlayerOrException(), ""))
                        .then(Commands.argument("contact", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .executes(c -> history(c.getSource().getPlayerOrException(), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "contact")))))
                .then(Commands.literal("mute").then(Commands.argument("contact", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .executes(c -> mute(c.getSource().getPlayerOrException(), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "contact"), true))))
                .then(Commands.literal("unmute").then(Commands.argument("contact", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .executes(c -> mute(c.getSource().getPlayerOrException(), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "contact"), false))))
                .then(Commands.literal("route").executes(c -> route(c.getSource().getPlayerOrException(), ""))
                        .then(Commands.argument("job", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((c,b) -> b.suggest("supply").suggest("transport").suggest("mechanic").suggest("market").suggest("incident").buildFuture())
                                .executes(c -> route(c.getSource().getPlayerOrException(), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "job"))))));
    }
    private static int show(ServerPlayer p) {
        var level = p.serverLevel().getServer().overworld();
        if (!eligible(p, level) || !available(level)) {
            p.sendSystemMessage(Component.literal("District Link: señal local del distrito no disponible."));
            return 0;
        }
        var inbox = LinkInboxData.get(level);
        var ledger = WorkshopLedger.get(level);
        var personal = LinkPersonalData.get(level);
        var messages = reachableNotices(ledger, personal, p.getUUID());
        for (var notice : messages) personal.record(p.getUUID(), notice, ledger.activeTicks());
        if (messages.isEmpty()) p.sendSystemMessage(Component.literal("[District Link] Sin mensajes vigentes."));
        else p.sendSystemMessage(Component.literal("[District Link] Bandeja personal · " + messages.size() + " mensajes vigentes"));
        for (var notice : messages) {
            boolean fresh = inbox.unread(p.getUUID(), notice);
            p.sendSystemMessage(Component.literal((fresh ? "[Nuevo] " : "") + notice.sender() + " · " + notice.body()));
            inbox.read(p.getUUID(), notice);
            if(LinkReplies.offer(notice.channel())){
                var choice=LinkReplies.get(level).reply(p.getUUID(),notice);
                if(choice!=null)p.sendSystemMessage(Component.literal("Tu respuesta: "+(choice.choice()==LinkReplies.Choice.INTERESTED?"Me interesa":"Ahora no")));
                var prefix="/districtlink reply "+notice.channel().name().toLowerCase(java.util.Locale.ROOT)+" "+notice.key()+" ";
                // Clicks carry only a stable server-validated offer identity; no privileged action.
                p.sendSystemMessage(Component.literal("[Me interesa]").withStyle(style->style.withColor(net.minecraft.ChatFormatting.AQUA)
                    .withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND,prefix+"interested")))
                    .append(Component.literal("  ")).append(Component.literal("[Ahora no]").withStyle(style->style.withColor(net.minecraft.ChatFormatting.GRAY)
                    .withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND,prefix+"later")))));
            }
        }
        if (!messages.isEmpty()) p.sendSystemMessage(Component.literal("Los encargos requieren presencia física, horario y validación del NPC."));
        return 1;
    }

    private static ServerLevel signal(ServerPlayer p) {
        var level = p.serverLevel().getServer().overworld();
        if (eligible(p, level) && available(level)) return level;
        p.sendSystemMessage(Component.literal("District Link: señal local del distrito no disponible."));
        return null;
    }
    static void meet(ServerPlayer p, WorkerNpc npc) {
        var level = p.serverLevel();
        if (!eligible(p, level) || level != level.getServer().overworld() || !available(level)
                || !WorkerCycle.DISTRICT_AREA.contains(npc.position()) || !npc.isAlive()
                || p.distanceToSqr(npc) > 16 || !p.hasLineOfSight(npc)) return;
        // Do not register duplicate role identities or contacts outside the actual census.
        if (WorkerCycle.inhabitants(level).stream().filter(w -> w.role() == npc.role()).count() != 1) return;
        var contact = LinkPersonalData.Contact.parse(npc.role().name());
        if (contact != null && LinkPersonalData.get(level).discover(p.getUUID(), contact, true))
            p.sendSystemMessage(Component.literal("[District Link] Contacto conocido en persona: " + contact.label));
    }
    private static int contacts(ServerPlayer p) {
        var level = signal(p); if (level == null) return 0;
        var personal = LinkPersonalData.get(level);
        var all = personal.contacts(p.getUUID());
        p.sendSystemMessage(Component.literal("[District Link] Contactos · " + all.keySet().stream().filter(c -> personal.known(p.getUUID(),c)).count()));
        for (var c : LinkPersonalData.Contact.values()) {
            var state = all.get(c); if (state == null || !personal.known(p.getUUID(), c)) continue;
            String trust = c == LinkPersonalData.Contact.MARA ? " · confianza " + WorkshopLedger.get(level).trust(p.getUUID()) : "";
            p.sendSystemMessage(Component.literal(c.label + " · " + c.occupation + (state.met() ? " · conocido en persona" : " · contacto por mensaje") + (state.muted() ? " · silenciado" : "") + trust));
        }
        return 1;
    }
    private static int history(ServerPlayer p, String filter) {
        var level = signal(p); if (level == null) return 0;
        var contact = LinkPersonalData.Contact.parse(filter);
        if (!filter.isEmpty() && contact == null) {
            p.sendSystemMessage(Component.literal("Contacto desconocido.")); return 0;
        }
        var ledger = WorkshopLedger.get(level);
        var live = reachableNotices(ledger, LinkPersonalData.get(level), p.getUUID());
        var entries = LinkPersonalData.get(level).history(p.getUUID());
        var selected = entries.stream().filter(e -> contact == null || LinkPersonalData.Contact.parse(e.notice().sender()) == contact).toList();
        p.sendSystemMessage(Component.literal("[District Link] Historial · " + selected.size() + " mensajes"));
        // Limit chat output per invocation, with newest messages at the bottom.
        for (var e : selected) {
            var n = e.notice();
            boolean current = live.stream().anyMatch(v -> LinkPersonalData.same(v, n));
            p.sendSystemMessage(Component.literal("Día " + (e.tick() / WorkshopLedger.DAY + 1) + " · " + (current ? "[Vigente] " : "[Archivado] ") + n.sender() + " · " + n.body()));
        }
        return 1;
    }
    private static int mute(ServerPlayer p, String name, boolean value) {
        var level = signal(p); if (level == null) return 0;
        var contact = LinkPersonalData.Contact.parse(name);
        boolean ok = LinkPersonalData.get(level).mute(p.getUUID(), contact, value);
        p.sendSystemMessage(Component.literal(ok ? contact.label + (value ? " · avisos silenciados (mensajes conservados)." : " · avisos reactivados.") : "Contacto desconocido."));
        return ok ? 1 : 0;
    }
    private static int route(ServerPlayer p, String filter) {
        var level = signal(p); if (level == null) return 0;
        var ledger = WorkshopLedger.get(level);
        var objectives = LinkMissionGuide.objectives(ledger, p.getUUID(),p.getInventory(),36).stream()
                .filter(o -> filter.isEmpty() || o.id().equalsIgnoreCase(filter)).toList();
        p.sendSystemMessage(Component.literal("[District Link] Objetivos activos · " + objectives.size()));
        for (var o : objectives) {
            double dx = o.target().getX() + 0.5 - p.getX(), dz = o.target().getZ() + 0.5 - p.getZ();
            p.sendSystemMessage(Component.literal(o.title() + " · " + o.action() + " · " + o.target().toShortString()
                    + " · " + Math.round(Math.hypot(dx, dz)) + " bloques en línea recta · " + LinkMissionGuide.direction(dx, dz)
                    + (o.seconds() < 0 ? "" : " · " + o.seconds() + " " + o.timing())));
        }
        if (!ledger.workHours()) p.sendSystemMessage(Component.literal("Fuera del horario de atención; algunos objetivos requieren esperar."));
        return 1;
    }

    private static int reply(ServerPlayer p,String name,String key,String answer){
        var level=signal(p);if(level==null)return 0;
        LinkInboxData.Channel channel;LinkReplies.Choice choice;
        try{
            channel=LinkInboxData.Channel.valueOf(name.toUpperCase(java.util.Locale.ROOT));
            choice=LinkReplies.Choice.valueOf(answer.toUpperCase(java.util.Locale.ROOT));
        }catch(IllegalArgumentException ex){p.sendSystemMessage(Component.literal("Respuesta no disponible."));return 0;}
        var ledger=WorkshopLedger.get(level);var personal=LinkPersonalData.get(level);
        var result=LinkReplies.get(level).choose(ledger,personal,p.getUUID(),channel,key,choice);
        if(result==LinkReplies.Result.INVALID||result==LinkReplies.Result.STALE){
            p.sendSystemMessage(Component.literal("El mensaje ya no está disponible. Actualiza /districtlink inbox."));return 0;
        }
        if(result==LinkReplies.Result.UNCHANGED){p.sendSystemMessage(Component.literal("Ya enviaste esa respuesta."));return 1;}
        var notice=reachableNotices(ledger,personal,p.getUUID()).stream().filter(n->n.channel()==channel&&n.key().equals(key)).findFirst().orElseThrow();
        LinkConversations.get(level).reply(p.getUUID(),notice,choice,ledger.activeTicks());
        if(choice==LinkReplies.Choice.INTERESTED){
            p.sendSystemMessage(Component.literal("Tú: Me interesa."));
            p.sendSystemMessage(Component.literal(notice.sender()+": Perfecto. Pásate por mi puesto "+LinkReplies.issuer(notice).toShortString()+". Si sigue disponible, hablamos."));
        }else{
            p.sendSystemMessage(Component.literal("Tú: Ahora no."));
            p.sendSystemMessage(Component.literal(notice.sender()+": Entendido. Lo ofreceré a quien pueda venir."));
        }
        return 1;
    }
    private static int interests(ServerPlayer p){
        var level=signal(p);if(level==null)return 0;
        var replies=LinkReplies.get(level);var ledger=WorkshopLedger.get(level);
        var selected=reachableNotices(ledger,LinkPersonalData.get(level),p.getUUID()).stream().filter(n->{
            var reply=replies.reply(p.getUUID(),n);return reply!=null&&reply.choice()==LinkReplies.Choice.INTERESTED;
        }).toList();
        p.sendSystemMessage(Component.literal("[District Link] Oportunidades guardadas: "+selected.size()));
        for(var n:selected)p.sendSystemMessage(Component.literal(n.sender()+" · "+n.body()+" · Visita "+LinkReplies.issuer(n).toShortString()));
        if(!selected.isEmpty())p.sendSystemMessage(Component.literal("El interés no reserva trabajos. Confirma disponibilidad presencialmente."));
        return 1;
    }
    private static int receipts(ServerPlayer p){
        var level=signal(p);if(level==null)return 0;
        var list=WorkshopLedger.get(level).linkReceipts(p.getUUID());
        p.sendSystemMessage(Component.literal("[District Link] Comprobantes de trabajo · "+list.size()));
        for(var receipt:list.subList(Math.max(0,list.size()-16),list.size()))p.sendSystemMessage(Component.literal("Día "+(receipt.tick()/WorkshopLedger.DAY+1)+" · "+receipt.kind().sender+" · "+receipt.notice().body()));
        return 1;
    }

    static LinkPhoneView phoneView(ServerPlayer p){
        var level=p.serverLevel().getServer().overworld();
        if(!eligible(p,level)||!available(level))return LinkPhoneView.offline();
        var ledger=WorkshopLedger.get(level);
        return phoneView(ledger,LinkPersonalData.get(level),LinkInboxData.get(level),LinkReplies.get(level),p.getUUID(),p.getX(),p.getZ(),LinkTracking.current(p),p.getInventory(),36)
            .withDistrict(LinkDistrictBulletin.current(DistrictFactions.State.get(level),ledger.activeTicks()).row())
            .withDirectory(LinkPublicDirectory.rows(ledger,p.getX(),p.getZ(),LinkTracking.current(p),LinkPublicDirectory.status(level,ledger)))
            .withDirectory(LinkPublicDirectory.extraRows(level,ledger,p.getUUID(),p.getX(),p.getY(),p.getZ(),LinkTracking.current(p)))
            .withDirectory(ledger.alphaInstalled()?List.of(DistrictStory.publicRow(ledger)):List.of())
            .withConversations(conversationRows(LinkConversations.get(level),LinkPersonalData.get(level),p.getUUID()));
    }
    static LinkPhoneView phoneView(WorkshopLedger ledger,LinkPersonalData personal,LinkInboxData inbox,LinkReplies replies,UUID id,double x,double z){
        return phoneView(ledger,personal,inbox,replies,id,x,z,"");
    }
    static LinkPhoneView phoneView(WorkshopLedger ledger,LinkPersonalData personal,LinkInboxData inbox,LinkReplies replies,UUID id,double x,double z,String tracking){
        return phoneView(ledger,personal,inbox,replies,id,x,z,tracking,null,0);
    }
    static LinkPhoneView phoneView(WorkshopLedger ledger,LinkPersonalData personal,LinkInboxData inbox,LinkReplies replies,UUID id,double x,double z,String tracking,net.minecraft.world.Container inventory,int slots){
        if(!ledger.mapBound())return LinkPhoneView.offline();
        var live=reachableNotices(ledger,personal,id);
        var messages=new ArrayList<LinkPhoneView.Row>();
        for(var n:live){
            // Opening the phone may deliver a message, but never marks it read.
            inbox.observe(id,n);
            personal.record(id,n,ledger.activeTicks());
            var reply=replies.reply(id,n);
            messages.add(new LinkPhoneView.Row(n.channel().name(),n.key(),n.sender(),LinkReplies.offer(n.channel())?"Oferta disponible":n.channel()==Channel.STORY?"Historia del distrito":n.channel()==Channel.WELCOME_READY?"Recompensa pendiente":n.channel()==Channel.RECEIPT?"Movimiento confirmado":(n.channel()==Channel.INTERVENTION_RESULT||n.channel()==Channel.DELIVERY_RESULT||n.channel()==Channel.CIVIL_RESULT)?"Resultado confirmado":"Encargo activo",
                    n.body(),inbox.unread(id,n),LinkReplies.offer(n.channel()),reply==null?"":reply.choice().name()));
        }
        var contacts=new ArrayList<LinkPhoneView.Row>();
        for(var c:LinkPersonalData.Contact.values()){
            if(!personal.known(id,c))continue;
            var state=personal.contacts(id).get(c);
            String detail=state.met()?"Conocido en persona":"Presentado por mensaje";
            if(c==LinkPersonalData.Contact.MARA)detail+=" · confianza "+ledger.trust(id);
            var station=LinkContactGuide.resolve(ledger,personal,id,LinkContactGuide.PREFIX+c.name());
            String key="";
            if(station!=null){
                key=station.id().equals(tracking)?"tracked":"station";
                detail+=" · "+station.action()+" · "+station.target().toShortString()+" · "+LinkTracking.detail(station,x,z);
            }
            contacts.add(new LinkPhoneView.Row(c.name(),key,c.label,c.occupation,detail,false,false,state.muted()?"MUTED":""));
        }
        var jobs=new ArrayList<LinkPhoneView.Row>();
        for(var o:LinkMissionGuide.objectives(ledger,id,inventory,slots)){
            double dx=o.target().getX()+.5-x,dz=o.target().getZ()+.5-z;
            jobs.add(new LinkPhoneView.Row(o.id(),"",o.title(),Math.round(Math.hypot(dx,dz))+" bloques · "+LinkMissionGuide.direction(dx,dz),
                    o.action()+" · "+o.target().toShortString()+(o.seconds()<0?"":" · "+o.seconds()+" "+o.timing()),false,false,o.id().equals(tracking)?"TRACKED":""));
        }
        var intervention=ledger.combat.contract(id,ledger.activeTicks());
        if(intervention!=null){
            long seconds=Math.max(0,(intervention.expires()-ledger.activeTicks())/20);
            jobs.add(new LinkPhoneView.Row("intervention","status","Intervención · "+DistrictCombat.label(intervention.sponsor()),
                seconds+" s activos · "+(intervention.target().isEmpty()?"Sin rival reservado":"Rival reservado"),
                "Intervención voluntaria. No hay rastreo de habitantes. Visita a Mara para cancelar en persona. No implica afiliación permanente.",false,false,""));
        }
        var history=new ArrayList<LinkPhoneView.Row>();
        for(var e:personal.history(id)){
            var n=e.notice();boolean current=live.stream().anyMatch(v->LinkPersonalData.same(v,n));
            history.add(new LinkPhoneView.Row(n.channel().name(),n.key(),n.sender(),"Día "+(e.tick()/WorkshopLedger.DAY+1)+(current?" · Vigente":" · Archivado"),n.body(),false,false,""));
        }
        java.util.Collections.reverse(history);
        var receipts=new ArrayList<LinkPhoneView.Row>();
        for(var receipt:ledger.linkReceipts(id)){
            var n=receipt.notice();
            receipts.add(new LinkPhoneView.Row("receipt",n.key(),n.sender(),(receipt.kind().debit()?"−":"+")+receipt.credits()+" cr · Día "+(receipt.tick()/WorkshopLedger.DAY+1),n.body(),false,false,""));
        }
        java.util.Collections.reverse(receipts);
        return new LinkPhoneView(true,ledger.credits(id),ledger.completedDistrictJobs(id),messages,contacts,jobs,history,receipts.subList(0,Math.min(32,receipts.size()))).withCareers(CareerGuide.treeRows(ledger,id));
    }
    static void phoneAction(ServerPlayer p,LinkPhoneNet.Request request){
        var level=p.serverLevel().getServer().overworld();
        if(!eligible(p,level)||!available(level))return;
        var id=p.getUUID();var ledger=WorkshopLedger.get(level);var personal=LinkPersonalData.get(level);
        switch(request.action()){
            case "prof_unlock"->{var node=ProfessionalTalents.Node.parse(request.channel());if(node!=null&&request.key().equals("talent:"+node.profession.name())&&request.choice().isEmpty())ledger.professionalTalents.unlock(ledger,id,node);}
            case "read"->markPhoneRead(ledger,personal,LinkInboxData.get(level),id,request.channel(),request.key());
            case "track"->{if(LinkTracking.choose(p,ledger,request.channel()))LinkTracking.update(p,ledger);}
            case "untrack"->LinkTracking.clear(p);
            case "visit"->{if(LinkTracking.chooseContact(p,ledger,request.channel()))LinkTracking.update(p,ledger);}
            case "directory"->{if(LinkTracking.choosePublic(p,ledger,request.channel()))LinkTracking.update(p,ledger);}
            case "ask"->{
                var contact=LinkPersonalData.Contact.parse(request.channel());
                try{
                    var topic=LinkConversations.Topic.valueOf(request.choice().toUpperCase(java.util.Locale.ROOT));
                    boolean available=false;
                    if(contact==LinkPersonalData.Contact.SABLE){
                        available=ledger.chemicalHours()&&ledger.chemicalEligible(id)&&ChemicalService.physical(level)&&DistrictFactions.chemicalOperator(level)!=null;
                    }else if(contact==LinkPersonalData.Contact.LONJA){
                        available=ledger.metroEnabled()&&MetroLife.employeePresent(level,ledger,MetroPlayerMarket.DESK);
                    }else if(contact!=null){
                        var role=WorkerNpc.Role.valueOf(contact.name());
                        if(role==WorkerNpc.Role.TARO){
                            var worker=WorkerCycle.unique(WorkerCycle.inhabitants(level,ledger)).get(role);
                            available=ledger.workHours()&&worker!=null&&!worker.panicked(ledger.activeTicks())&&WorkerCycle.at(worker,WorkerCycle.Layout.district().mechanic());
                        }else available=WorkerCycle.serviceOpen(level,ledger,role);
                    }
                    var exchange=LinkConversations.get(level).ask(ledger,personal,id,contact,topic,available);
                    if(exchange==null)p.displayClientMessage(Component.literal("Consulta no disponible. Intenta más tarde."),true);
                    else p.sendSystemMessage(Component.literal("[District Link] "+contact.label+": "+exchange.answer()));
                }catch(IllegalArgumentException invalid){/* invalid contact or topic */}
            }
            case "reply"->reply(p,request.channel(),request.key(),request.choice());
            case "mute","unmute"->{
                var contact=LinkPersonalData.Contact.parse(request.channel());
                if(personal.known(id,contact))personal.mute(id,contact,request.action().equals("mute"));
            }
            default->{}
        }
    }
    static boolean markPhoneRead(WorkshopLedger ledger,LinkPersonalData personal,LinkInboxData inbox,UUID id,String channel,String key){
        var notice=reachableNotices(ledger,personal,id).stream().filter(n->n.channel().name().equals(channel)&&n.key().equals(key)).findFirst().orElse(null);
        if(notice==null)return false;
        personal.record(id,notice,ledger.activeTicks());inbox.read(id,notice);return true;
    }

    static List<LinkPhoneView.Row> conversationRows(LinkConversations conversations,LinkPersonalData personal,UUID id){
        record Item(LinkPersonalData.Contact contact,LinkConversations.Exchange exchange){}
        var all=new ArrayList<Item>();
        for(var contact:LinkPersonalData.Contact.values()){
            if(!personal.known(id,contact))continue;
            for(var e:conversations.thread(id,contact))all.add(new Item(contact,e));
        }
        all.sort(java.util.Comparator.comparingLong((Item i)->i.exchange().tick()).reversed());
        return all.stream().limit(16).map(item->{
            var e=item.exchange();return new LinkPhoneView.Row(item.contact().name(),e.id().toString(),item.contact().label,
                "Día "+(e.tick()/WorkshopLedger.DAY+1),(e.question().isEmpty()?"":"Tú: "+e.question()+"\n")+item.contact().label+": "+e.answer(),false,false,"");
        }).toList();
    }
}
