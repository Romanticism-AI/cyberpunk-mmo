package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Persistent, bounded exchanges with known contacts. No generated text or transaction authority. */
final class LinkConversations extends SavedData {
    static final int LIMIT=12;
    static final long COOLDOWN=200;
    enum Topic { WORK, SERVICES, OFFER, REFERRAL, INTRODUCTION }
    record Exchange(UUID id,Topic topic,String question,String answer,long tick) {
        Exchange {
            if(id==null||topic==null||question==null||answer==null||question.length()>120||answer.length()>400||tick<0)
                throw new IllegalArgumentException("Invalid conversation");
        }
    }
    private final Map<UUID,EnumMap<LinkPersonalData.Contact,ArrayList<Exchange>>> players=new HashMap<>();
    private static final Factory<LinkConversations> FACTORY=new Factory<>(LinkConversations::new,LinkConversations::load,null);
    static LinkConversations get(ServerLevel l){return l.getDataStorage().computeIfAbsent(FACTORY,"cyberspace_link_conversations");}
    List<Exchange> thread(UUID player,LinkPersonalData.Contact contact){
        var account=players.get(player);var list=account==null?null:account.get(contact);
        return list==null?List.of():List.copyOf(list);
    }
    private Exchange append(UUID player,LinkPersonalData.Contact contact,Topic topic,String question,String answer,long tick){
        var list=players.computeIfAbsent(player,k->new EnumMap<>(LinkPersonalData.Contact.class)).computeIfAbsent(contact,k->new ArrayList<>());
        var e=new Exchange(UUID.randomUUID(),topic,question,answer,tick);
        list.add(e);if(list.size()>LIMIT)list.removeFirst();setDirty();return e;
    }
    Exchange ask(WorkshopLedger ledger,LinkPersonalData personal,UUID player,LinkPersonalData.Contact contact,Topic topic,boolean available){
        if(!ledger.mapBound()||contact==null||!personal.known(player,contact)||topic==null||(topic==Topic.OFFER||topic==Topic.INTRODUCTION))return null;
        long now=ledger.activeTicks();
        var previous=thread(player,contact).stream().filter(e->e.topic()!=Topic.OFFER&&e.topic()!=Topic.INTRODUCTION).reduce((a,b)->b).orElse(null);
        if(previous!=null&&now>=previous.tick()&&now-previous.tick()<COOLDOWN)return null;
        if(topic==Topic.REFERRAL){
            if(contact!=LinkPersonalData.Contact.MARA)return null;
            String question="¿Puedes presentarme a alguien del distrito?";
            if(ledger.completedDistrictJobs(player)<LinkReferrals.CIVIL_JOBS)
                return append(player,contact,topic,question,"Primero completa algún encargo. No doy referencias sin conocer cómo trabajas.",now);
            if(!available)return append(player,contact,topic,question,"Ahora no estoy atendiendo. Hablamos cuando vuelva a mi puesto.",now);
            var candidates=LinkReferrals.eligible(ledger,personal,player);
            if(candidates.isEmpty())return append(player,contact,topic,question,"Por ahora no tengo nuevas referencias acordes a tu experiencia.",now);
            var target=candidates.getFirst();
            // No reward, fabricated meeting, contract reservation or faction enrollment.
            personal.discover(player,target,false);
            append(player,target,Topic.INTRODUCTION,"",LinkReferrals.introduction(target),now);
            return append(player,contact,topic,question,"Te pondré en contacto con "+target.label+" ("+target.occupation+"). Ya puedes consultar su contacto y conversación.",now);
        }
        String question=topic==Topic.WORK?"¿Tienes trabajo para mí?":"¿Qué servicios hay disponibles?";
        String answer=answer(ledger,player,contact,topic,available);
        return append(player,contact,topic,question,answer,now);
    }
    void reply(UUID player,LinkInboxData.Notice notice,LinkReplies.Choice choice,long tick){
        var contact=LinkPersonalData.Contact.parse(notice.sender());
        if(contact==null||!LinkReplies.offer(notice.channel()))return;
        String question=choice==LinkReplies.Choice.INTERESTED?"Me interesa.":"Ahora no.";
        String answer=choice==LinkReplies.Choice.INTERESTED?"Pásate por mi puesto "+LinkReplies.issuer(notice).toShortString()+". Si sigue disponible, hablamos.":"Entendido. Lo ofreceré a quien pueda venir.";
        append(player,contact,Topic.OFFER,question,answer,tick);
    }
    static String answer(WorkshopLedger l,UUID player,LinkPersonalData.Contact contact,Topic topic,boolean available){
        var g=WorkerCycle.Layout.district();
        String status=available?"Estoy en mi puesto. ":"No estoy atendiendo ahora. ";
        if(topic==Topic.WORK){
            return switch(contact){
                case MARA->status+(l.published()||l.deliveryOffer(player)>0?"Hay demanda de suministros o transporte. Ven a "+g.fixer().toShortString()+" para revisar encargos.":"Ahora no tengo una oferta disponible para ti.");
                case NELA->status+(l.cleanup(CleanupJob.Kind.MARKET)!=null&&l.cleanup(CleanupJob.Kind.MARKET).owner()==null&&l.cleanup(CleanupJob.Kind.MARKET).remaining()>0?"Hay residuos pendientes en el mercado; consulta condiciones en "+g.merchant().toShortString()+".":"No hay limpieza comercial libre en este momento.");
                case IVO->status+(l.kitchenOffer(player)>0?"Hay pedidos de cocina disponibles en "+g.food().toShortString()+".":"No tengo pedidos libres ahora.");
                case TARO->status+(l.mechanicOffer(player)>0?"Hay un pedido de fabricación disponible. Consulta el banco "+g.mechanic().toShortString()+".":"No tengo un pedido de fabricación disponible para ti.");
                case SABLE->status+(!l.chemicalEligible(player)?"No puedo ofrecerte acceso a Q01.":!l.chemicalTrained(player)?"Completa los dos suministros de mantenimiento en Q01.":l.chemicalOffer(player)>0?"Hay un pedido de preparación disponible. Confirma condiciones en Q01.":"No hay un pedido disponible para ti en este momento.");
                default->"No gestiono contratos directamente. Consulta con Mara si buscas trabajo.";
            };
        }
        return switch(contact){
            case MARA->status+"Gestiono suministros, transporte e intervenciones voluntarias. Confianza actual: "+l.trust(player)+". Mi puesto: "+g.fixer().toShortString()+".";
            case NELA->status+"Inventario registrado: "+l.merchantScrap()+" CH, "+l.merchantElectronics()+" EL y "+l.merchantKits()+" kits. Puesto: "+g.merchant().toShortString()+". Confirma existencias al llegar.";
            case TARO->status+"El taller registra "+l.scrap()+" CH, "+l.electronics()+" EL y "+l.workshopKits()+" kits. También fabrico equipo común por encargo, mejoras y suministros con materiales propios. Consulta presencial en "+g.mechanic().toShortString()+".";
            case IVO->status+"Perritos: "+l.rations()+"; pizza: "+l.menuStock(MenuFood.PIZZA)+"; plato fresco: "+l.menuStock(MenuFood.FRESH)+". Comedor: "+g.food().toShortString()+".";
            case VERA->status+(l.home(player)>0?"Tu unidad asignada es la "+l.home(player)+".":"No tienes vivienda asignada. Consulta recepción en "+g.reception().toShortString()+".");
            case SABLE->status+(l.chemicalEligible(player)?"Preparación y mantenimiento en Q01. Existencias de celdas: "+l.chemicalStock()+". Confirma precios y acceso presencialmente.":"El acceso a Q01 está restringido.");
            default->"Puedes encontrar servicios de comercio, vivienda y reparación en los puestos del distrito.";
        };
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider provider){
        var all=new CompoundTag();
        players.forEach((id,contacts)->{
            var account=new CompoundTag();
            contacts.forEach((contact,list)->{
                var rows=new ListTag();
                for(var e:list){
                    var row=new CompoundTag();row.putUUID("Id",e.id());row.putString("Topic",e.topic().name());row.putString("Question",e.question());row.putString("Answer",e.answer());row.putLong("Tick",e.tick());rows.add(row);
                }
                account.put(contact.name(),rows);
            });all.put(id.toString(),account);
        });root.put("Players",all);return root;
    }
    static LinkConversations load(CompoundTag root,HolderLookup.Provider provider){
        var result=new LinkConversations();var all=root.getCompound("Players");
        for(String id:all.getAllKeys()){
            UUID player;try{player=UUID.fromString(id);}catch(IllegalArgumentException ex){continue;}
            var account=all.getCompound(id);
            for(var contact:LinkPersonalData.Contact.values()){
                var rows=account.getList(contact.name(),10);var list=new ArrayList<Exchange>();
                for(int i=Math.max(0,rows.size()-LIMIT);i<rows.size();i++){
                    var row=rows.getCompound(i);
                    try{
                        var e=new Exchange(row.getUUID("Id"),Topic.valueOf(row.getString("Topic")),row.getString("Question"),row.getString("Answer"),row.getLong("Tick"));
                        if(list.stream().noneMatch(old->old.id().equals(e.id())))list.add(e);
                    }catch(IllegalArgumentException malformed){/* ignore invalid entry */}
                }
                if(!list.isEmpty())result.players.computeIfAbsent(player,k->new EnumMap<>(LinkPersonalData.Contact.class)).put(contact,list);
            }
        }return result;
    }
}
