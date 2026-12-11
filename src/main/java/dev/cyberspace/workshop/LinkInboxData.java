package dev.cyberspace.workshop;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** One bounded, private set of notification cursors per player; never stores rewards or contracts. */
final class LinkInboxData extends SavedData {
    enum Channel { FIXER_OFFER, FIXER_ACTIVE, DELIVERY_OFFER, DELIVERY_ACTIVE, MECHANIC_OFFER, MECHANIC_ACTIVE, MARKET_OFFER, MARKET_ACTIVE, INCIDENT_OFFER, INCIDENT_ACTIVE, RECEIPT, DISTRICT_BULLETIN, INTERVENTION_ACTIVE, INTERVENTION_RESULT, DELIVERY_RESULT, CIVIL_RESULT, COOK_ACTIVE, COOK_OFFER, FOOD_REQUEST, FOOD_EMERGENCY, FOOD_ACTIVE, HUNT_ACTIVE, CHEMICAL_ACTIVE, WELCOME_READY, STORY, URBAN_WATER, URBAN_INDUSTRY, URBAN_FOOD, CALDERAS_SHORTAGE, SUBSTATION_DEMAND, SUBSTATION_MAINTENANCE, TRIAGE_SUPPLY, CUSTOMS_HELD, WALKWAY_WORK, PLAYER_ORDER_READY, PLAYER_ORDER_EXPIRED, METRO_LOSS, TRAUMA_SUPPLY, TRAUMA_PREP, NEIGHBORHOOD_BRIDGE, NEIGHBORHOOD_COURT, SOCIAL_EVENING }
    record Notice(Channel channel, String key, String sender, String body) {
        Notice {
            if (channel == null || key == null || key.isBlank() || key.length() > 96 || sender == null || body == null)
                throw new IllegalArgumentException("Invalid notice");
        }
    }
    private record Cursor(String key, boolean read) {}
    private final Map<UUID, EnumMap<Channel, Cursor>> accounts = new HashMap<>();
    private static final Factory<LinkInboxData> FACTORY = new Factory<>(LinkInboxData::new, LinkInboxData::load, null);
    static LinkInboxData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "cyberspace_district_link_inbox");
    }
    private Cursor cursor(UUID player, Channel channel) {
        var account = accounts.get(player);
        return account == null ? null : account.get(channel);
    }
    boolean observe(UUID player, Notice notice) {
        var previous = cursor(player, notice.channel());
        if (previous != null && previous.key().equals(notice.key())) return false;
        accounts.computeIfAbsent(player, ignored -> new EnumMap<>(Channel.class))
                .put(notice.channel(), new Cursor(notice.key(), false));
        setDirty();
        return true;
    }
    boolean unread(UUID player, Notice notice) {
        var previous = cursor(player, notice.channel());
        return previous == null || !previous.key().equals(notice.key()) || !previous.read();
    }
    void read(UUID player, Notice notice) {
        if (!unread(player, notice)) return;
        accounts.computeIfAbsent(player, ignored -> new EnumMap<>(Channel.class))
                .put(notice.channel(), new Cursor(notice.key(), true));
        setDirty();
    }
    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        var players = new CompoundTag();
        accounts.forEach((uuid, channels) -> {
            var account = new CompoundTag();
            channels.forEach((channel, cursor) -> {
                var row = new CompoundTag();
                row.putString("Key", cursor.key());
                row.putBoolean("Read", cursor.read());
                account.put(channel.name(), row);
            });
            players.put(uuid.toString(), account);
        });
        root.put("Players", players);
        return root;
    }
    static LinkInboxData load(CompoundTag root, HolderLookup.Provider registries) {
        var result = new LinkInboxData();
        var players = root.getCompound("Players");
        for (String id : players.getAllKeys()) {
            UUID uuid;
            try { uuid = UUID.fromString(id); } catch (IllegalArgumentException malformed) { continue; }
            var source = players.getCompound(id);
            var account = new EnumMap<Channel, Cursor>(Channel.class);
            for (var channel : Channel.values()) {
                if (!source.contains(channel.name())) continue;
                var row = source.getCompound(channel.name());
                String key = row.getString("Key");
                if (!key.isBlank() && key.length() <= 96) account.put(channel, new Cursor(key, row.getBoolean("Read")));
            }
            if (!account.isEmpty()) result.accounts.put(uuid, account);
        }
        return result;
    }
}
