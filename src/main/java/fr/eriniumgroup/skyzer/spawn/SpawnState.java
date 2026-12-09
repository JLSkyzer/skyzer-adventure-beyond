package fr.eriniumgroup.skyzer.spawn;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.spawn.site.SiteResult;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** État du spawn : site choisi, puis posé (reprise possible après un arrêt en cours de pose). */
public final class SpawnState extends SavedData {

    public enum Phase { NONE, SITE_CHOSEN, PLACED }

    private Phase phase = Phase.NONE;
    private BlockPos anchor = BlockPos.ZERO;
    private boolean valid;
    private boolean water;
    private int relief;
    private String reason = "";
    private long placedAt;

    public static SpawnState get(MinecraftServer server) {
        return SkyzerData.get(server, "spawn", SpawnState::load, SpawnState::new);
    }

    public Phase phase() { return phase; }
    public BlockPos anchor() { return anchor; }
    public long placedAt() { return placedAt; }

    public SiteResult site() {
        return new SiteResult(anchor.getX(), anchor.getZ(), anchor.getY(), relief, valid, water, reason);
    }

    public void chooseSite(SiteResult site) {
        this.anchor = new BlockPos(site.x(), site.baseY(), site.z());
        this.valid = site.valid();
        this.water = site.water();
        this.relief = site.relief();
        this.reason = site.reason();
        this.phase = Phase.SITE_CHOSEN;
        this.placedAt = 0;
        setDirty();
    }

    public void markPlaced(long gameTime) {
        this.phase = Phase.PLACED;
        this.placedAt = gameTime;
        setDirty();
    }

    /** Remet l'état à zéro (commande {@code /skz spawn regenerate}). */
    public void reset() {
        this.phase = Phase.NONE;
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putString("Phase", phase.name());
        tag.put("Anchor", NbtUtils.writeBlockPos(anchor));
        tag.putBoolean("Valid", valid);
        tag.putBoolean("Water", water);
        tag.putInt("Relief", relief);
        tag.putString("Reason", reason);
        tag.putLong("PlacedAt", placedAt);
        return tag;
    }

    static SpawnState load(CompoundTag tag) {
        SpawnState s = new SpawnState();
        try {
            s.phase = Phase.valueOf(tag.getString("Phase"));
        } catch (IllegalArgumentException e) {
            s.phase = Phase.NONE;
        }
        s.anchor = NbtUtils.readBlockPos(tag.getCompound("Anchor"));
        s.valid = tag.getBoolean("Valid");
        s.water = tag.getBoolean("Water");
        s.relief = tag.getInt("Relief");
        s.reason = tag.getString("Reason");
        s.placedAt = tag.getLong("PlacedAt");
        return s;
    }
}
