package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** Bounded settlement journal, stored in the same SavedData as the authoritative economy. */
final class LinkReceipts {
    static final int LIMIT=16;
    enum Kind {
        SUPPLY("Mara","Suministros recibidos. Buen trabajo."),
        DELIVERY("Taro","La carga llegó al taller. Gracias por la entrega."),
        MECHANIC("Taro","Los componentes están listos. Buen trabajo en el banco."),
        MARKET("Nela","El mercado quedó limpio. Gracias por tu ayuda."),
        INCIDENT("Mara","La retirada de residuos está confirmada. Buen trabajo."),
        EQUIPMENT_SERVICE("Taro","Servicio de equipamiento entregado.");
        boolean debit(){return this==EQUIPMENT_SERVICE;}
        final String sender, text;
        Kind(String sender,String text){this.sender=sender;this.text=text;}
    }
    record Receipt(UUID id,Kind kind,int credits,long tick){
        Receipt {
            if(id==null||kind==null||credits<0||tick<0)throw new IllegalArgumentException("Invalid receipt");
        }
        LinkInboxData.Notice notice(){
            return new LinkInboxData.Notice(LinkInboxData.Channel.RECEIPT,id.toString(),kind.sender,
                    kind.text+(kind.debit()?" Cargo confirmado: ":" Pago confirmado: ")+credits+" cr.");
        }
    }
    private final Map<UUID,ArrayList<Receipt>> rows=new HashMap<>();
    List<Receipt> forPlayer(UUID player){
        var list=rows.get(player);return list==null?List.of():List.copyOf(list);
    }
    void add(UUID player,Kind kind,int credits,long tick){
        var list=rows.computeIfAbsent(player,ignored->new ArrayList<>());
        list.add(new Receipt(UUID.randomUUID(),kind,credits,tick));
        if(list.size()>LIMIT)list.removeFirst();
    }
    CompoundTag save(){
        var root=new CompoundTag();
        rows.forEach((id,list)->{
            var entries=new ListTag();
            for(var receipt:list){
                var row=new CompoundTag();row.putUUID("Id",receipt.id());row.putString("Kind",receipt.kind().name());
                row.putInt("Credits",receipt.credits());row.putLong("Tick",receipt.tick());entries.add(row);
            }
            root.put(id.toString(),entries);
        });
        return root;
    }
    void load(CompoundTag root,long now){
        rows.clear();
        for(String key:root.getAllKeys()){
            UUID player;try{player=UUID.fromString(key);}catch(IllegalArgumentException ex){continue;}
            var entries=root.getList(key,10);var list=new ArrayList<Receipt>();
            for(int i=Math.max(0,entries.size()-LIMIT);i<entries.size();i++){
                var row=entries.getCompound(i);
                try{
                    var receipt=new Receipt(row.getUUID("Id"),Kind.valueOf(row.getString("Kind")),row.getInt("Credits"),row.getLong("Tick"));
                    if(receipt.tick()<=now&&list.stream().noneMatch(old->old.id().equals(receipt.id())))list.add(receipt);
                }catch(IllegalArgumentException ex){/* discard malformed row */}
            }
            if(!list.isEmpty())rows.put(player,list);
        }
    }
}
