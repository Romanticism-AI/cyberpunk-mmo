package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Private bounded contact book and chronological message archive. Never authorizes a transaction. */
final class LinkPersonalData extends SavedData {
    static final int LIMIT = 32;
    enum Contact {
        MARA("Mara", "Fixer"), NELA("Nela", "Comerciante"), TARO("Taro", "Mecánico"),
        IVO("Ivo", "Comedor"), VERA("Vera", "Recepción"), ADA("Ada", "Auxiliar de taller"),
        ROOK("Rook", "Repartidor"), SIMA("Sima", "Recolectora"), LIO("Lio", "Recolector"),
        SABLE("Dra. Selene Voss", "Laboratorio Q01"), LONJA("Lonja", "Comercio de Calderas");
        final String label, occupation;
        Contact(String label, String occupation) { this.label = label; this.occupation = occupation; }
        static Contact parse(String value) {
            if (value == null) return null;
            if (SABLE.label.equalsIgnoreCase(value)) return SABLE;
            try { return valueOf(value.toUpperCase(java.util.Locale.ROOT)); }
            catch (IllegalArgumentException ex) { return null; }
        }
    }
    record ContactState(boolean met, boolean muted, boolean introduced) {}
    record Entry(LinkInboxData.Notice notice, long tick) {}
    private static final class Account {
        final EnumMap<Contact, ContactState> contacts = new EnumMap<>(Contact.class);
        final ArrayList<Entry> history = new ArrayList<>();
    }
    private final Map<UUID, Account> players = new HashMap<>();
    private static final Factory<LinkPersonalData> FACTORY = new Factory<>(LinkPersonalData::new, LinkPersonalData::load, null);
    static LinkPersonalData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "cyberspace_link_personal");
    }
    private Account account(UUID player) { return players.computeIfAbsent(player, ignored -> new Account()); }
    Map<Contact, ContactState> contacts(UUID player) {
        var a = players.get(player);
        return a == null ? Map.of() : Map.copyOf(a.contacts);
    }
    List<Entry> history(UUID player) {
        var a = players.get(player);
        return a == null ? List.of() : List.copyOf(a.history);
    }
    boolean discover(UUID player, Contact contact, boolean met) {
        if (contact == null) return false;
        var a = account(player);
        var previous = a.contacts.get(contact);
        if (previous != null && (met ? previous.met() : previous.introduced())) return false;
        a.contacts.put(contact, new ContactState(met || previous != null && previous.met(), previous != null && previous.muted(), !met || previous != null && previous.introduced()));
        setDirty();
        return true;
    }
    boolean mute(UUID player, Contact contact, boolean muted) {
        var a = players.get(player);
        if (a == null || !known(player,contact)) return false;
        var previous = a.contacts.get(contact);
        if (previous.muted() != muted) {
            a.contacts.put(contact, new ContactState(previous.met(), muted, previous.introduced()));
            setDirty();
        }
        return true;
    }
    boolean known(UUID player, Contact contact) {
        var a = players.get(player);
        var state = a == null || contact == null ? null : a.contacts.get(contact);
        return state != null && (state.met() || state.introduced());
    }
    boolean muted(UUID player, Contact contact) {
        var a = players.get(player);
        var state = a == null || contact == null ? null : a.contacts.get(contact);
        return state != null && state.muted();
    }
    static boolean same(LinkInboxData.Notice a, LinkInboxData.Notice b) {
        return a.channel() == b.channel() && a.key().equals(b.key());
    }
    boolean record(UUID player, LinkInboxData.Notice notice, long tick) {
        if (tick < 0) return false;
        var contact = Contact.parse(notice.sender());
        if (contact == null || notice.body().length() > 512) return false;
        discover(player, contact, false);
        var a = account(player);
        if (a.history.stream().anyMatch(e -> same(e.notice(), notice))) return false;
        a.history.add(new Entry(notice, tick));
        if (a.history.size() > LIMIT) a.history.remove(0);
        setDirty();
        return true;
    }
    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        var all = new CompoundTag();
        players.forEach((id, a) -> {
            var row = new CompoundTag();
            var contacts = new CompoundTag();
            a.contacts.forEach((contact, state) -> {
                var value = new CompoundTag();
                value.putBoolean("Met", state.met()); value.putBoolean("Muted", state.muted()); value.putBoolean("Introduced", state.introduced());
                contacts.put(contact.name(), value);
            });
            row.put("Contacts", contacts);
            var entries = new net.minecraft.nbt.ListTag();
            for (var entry : a.history) {
                var value = new CompoundTag(); var n = entry.notice();
                value.putString("Channel", n.channel().name()); value.putString("Key", n.key());
                value.putString("Sender", n.sender()); value.putString("Body", n.body()); value.putLong("Tick", entry.tick());
                entries.add(value);
            }
            row.put("History", entries);
            all.put(id.toString(), row);
        });
        root.put("Players", all);
        return root;
    }
    static LinkPersonalData load(CompoundTag root, HolderLookup.Provider registries) {
        var result = new LinkPersonalData();
        var all = root.getCompound("Players");
        for (String key : all.getAllKeys()) {
            UUID id;
            try { id = UUID.fromString(key); } catch (IllegalArgumentException ex) { continue; }
            var row = all.getCompound(key); var a = result.account(id);
            var contacts = row.getCompound("Contacts");
            for (var c : Contact.values()) if (contacts.contains(c.name())) {
                var value = contacts.getCompound(c.name());
                a.contacts.put(c, new ContactState(value.getBoolean("Met"), value.getBoolean("Muted"), value.getBoolean("Introduced")));
            }
            var entries = row.getList("History", 10);
            for (int i = Math.max(0, entries.size() - LIMIT); i < entries.size(); i++) {
                var value = entries.getCompound(i);
                try {
                    var n = new LinkInboxData.Notice(LinkInboxData.Channel.valueOf(value.getString("Channel")),
                            value.getString("Key"), value.getString("Sender"), value.getString("Body"));
                    long tick = value.getLong("Tick");
                    var contact = Contact.parse(n.sender());
                    if (tick >= 0 && contact != null && n.body().length() <= 512
                            && a.history.stream().noneMatch(e -> same(e.notice(), n))) {
                        a.history.add(new Entry(n, tick));
                        a.contacts.putIfAbsent(contact, new ContactState(false, false, false));
                    }
                } catch (IllegalArgumentException malformed) { /* skip corrupt archive row */ }
            }
        }
        return result;
    }
}
