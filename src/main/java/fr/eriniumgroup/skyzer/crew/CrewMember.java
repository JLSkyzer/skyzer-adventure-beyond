package fr.eriniumgroup.skyzer.crew;

import net.minecraft.nbt.CompoundTag;

import java.util.UUID;

/** Un membre. Modifié par {@link CrewService} seulement. */
public final class CrewMember {

    private final UUID id;
    private final long joinedAt;
    String name;
    CrewRank rank;
    /** Jour (depuis l'époque, fuseau du serveur) du dernier retrait, et total retiré ce jour-là. */
    long withdrawDay;
    long withdrawnCents;
    boolean shareLocation = true;

    CrewMember(UUID id, String name, CrewRank rank, long joinedAt) {
        this.id = id;
        this.name = name;
        this.rank = rank;
        this.joinedAt = joinedAt;
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public CrewRank rank() {
        return rank;
    }

    public long joinedAt() {
        return joinedAt;
    }

    public long withdrawnOn(long day) {
        return withdrawDay == day ? withdrawnCents : 0;
    }

    public boolean shareLocation() {
        return shareLocation;
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("id", id);
        t.putString("name", name);
        t.putString("rank", rank.id());
        t.putLong("joined", joinedAt);
        t.putLong("day", withdrawDay);
        t.putLong("withdrawn", withdrawnCents);
        t.putBoolean("share", shareLocation);
        return t;
    }

    static CrewMember load(CompoundTag t) {
        CrewRank rank = CrewRank.byId(t.getString("rank"));
        CrewMember m = new CrewMember(t.getUUID("id"), t.getString("name"), rank == null ? CrewRank.RECRUIT : rank, t.getLong("joined"));
        m.withdrawDay = t.getLong("day");
        m.withdrawnCents = t.getLong("withdrawn");
        m.shareLocation = !t.contains("share") || t.getBoolean("share");
        return m;
    }
}
