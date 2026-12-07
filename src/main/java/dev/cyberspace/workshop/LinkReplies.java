package dev.cyberspace.workshop;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** A response is a private statement of interest, not a reservation or transaction. */
final class LinkReplies extends SavedData {
    enum Choice { INTERESTED, LATER }
    enum Result { OK, UNCHANGED, INVALID, STALE }
    record Reply(String key,Choice choice) {}
    private final Map<UUID,EnumMap<LinkInboxData.Channel,Reply>> accounts=new HashMap<>();
    private static final Factory<LinkReplies> FACTORY=new Factory<>(LinkReplies::new,LinkReplies::load,null);
    static LinkReplies get(ServerLevel level){return level.getDataStorage().computeIfAbsent(FACTORY,"cyberspace_link_replies");}
    static boolean offer(LinkInboxData.Channel c){
        return c!=null&&switch(c){
            case FIXER_OFFER,DELIVERY_OFFER,MECHANIC_OFFER,MARKET_OFFER,INCIDENT_OFFER,COOK_OFFER,FOOD_REQUEST,FOOD_EMERGENCY->true;
            default->false;
        };
    }
    static BlockPos issuer(LinkInboxData.Notice notice){
        if(notice.channel()==LinkInboxData.Channel.FIXER_OFFER&&"Taro".equals(notice.sender()))return WorkerCycle.Layout.district().mechanic();
        return issuer(notice.channel());
    }
    static BlockPos issuer(LinkInboxData.Channel c){
        var g=WorkerCycle.Layout.district();
        return switch(c){
            case FIXER_OFFER,INCIDENT_OFFER,FOOD_EMERGENCY->g.fixer();
            case DELIVERY_OFFER,MECHANIC_OFFER->g.mechanic();
            case MARKET_OFFER->g.merchant();case COOK_OFFER,FOOD_REQUEST->g.food();
            default->throw new IllegalArgumentException("Not an offer");
        };
    }
    Reply reply(UUID player,LinkInboxData.Notice n){
        var account=accounts.get(player);var reply=account==null?null:account.get(n.channel());
        return reply!=null&&reply.key().equals(n.key())?reply:null;
    }
    Result choose(WorkshopLedger ledger,LinkPersonalData personal,UUID player,LinkInboxData.Channel channel,String key,Choice choice){
        if(!offer(channel)||key==null||choice==null)return Result.INVALID;
        var n=DistrictInboxService.reachableNotices(ledger,personal,player).stream()
                .filter(v->v.channel()==channel&&v.key().equals(key)).findFirst().orElse(null);
        if(n==null)return Result.STALE;
        if(channel!=LinkInboxData.Channel.FOOD_EMERGENCY&&!personal.known(player,LinkPersonalData.Contact.parse(n.sender())))return Result.INVALID;
        var old=reply(player,n);
        if(old!=null&&old.choice()==choice)return Result.UNCHANGED;
        accounts.computeIfAbsent(player,ignored->new EnumMap<>(LinkInboxData.Channel.class)).put(channel,new Reply(key,choice));
        setDirty();return Result.OK;
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider registries){
        var all=new CompoundTag();
        accounts.forEach((id,channels)->{
            var account=new CompoundTag();
            channels.forEach((channel,reply)->{
                var row=new CompoundTag();row.putString("Key",reply.key());row.putString("Choice",reply.choice().name());account.put(channel.name(),row);
            });all.put(id.toString(),account);
        });root.put("Players",all);return root;
    }
    static LinkReplies load(CompoundTag root,HolderLookup.Provider registries){
        var result=new LinkReplies();var all=root.getCompound("Players");
        for(String id:all.getAllKeys()){
            UUID player;try{player=UUID.fromString(id);}catch(IllegalArgumentException ex){continue;}
            var account=all.getCompound(id);
            for(var c:LinkInboxData.Channel.values()){
                if(!offer(c)||!account.contains(c.name()))continue;
                var row=account.getCompound(c.name());var key=row.getString("Key");
                if(key.isBlank()||key.length()>96)continue;
                try{
                    var choice=Choice.valueOf(row.getString("Choice"));
                    result.accounts.computeIfAbsent(player,ignored->new EnumMap<>(LinkInboxData.Channel.class)).put(c,new Reply(key,choice));
                }catch(IllegalArgumentException ex){/* skip invalid reply */}
            }
        }
        return result;
    }
}
