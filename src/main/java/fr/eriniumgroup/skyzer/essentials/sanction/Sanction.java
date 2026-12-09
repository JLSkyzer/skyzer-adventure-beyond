package fr.eriniumgroup.skyzer.essentials.sanction;

import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Une ligne de l'historique : jamais purgée. {@code expiresAt} 0 = définitif. */
public record Sanction(UUID id, SanctionType type, UUID target, String targetName, String staffName, String reason,
                       long createdAt, long expiresAt, @Nullable String ip, boolean active) {

    public boolean isActive(long now) {
        return active && (expiresAt == 0 || expiresAt > now);
    }

    public Sanction withActive(boolean a) {
        return new Sanction(id, type, target, targetName, staffName, reason, createdAt, expiresAt, ip, a);
    }

    public CompoundTag toTag() {
        CompoundTag t = new CompoundTag();
        t.putUUID("id", id);
        t.putString("type", type.name());
        t.putUUID("target", target);
        t.putString("targetName", targetName);
        t.putString("staff", staffName);
        t.putString("reason", reason);
        t.putLong("created", createdAt);
        t.putLong("expires", expiresAt);
        if (ip != null) {
            t.putString("ip", ip);
        }
        t.putBoolean("active", active);
        return t;
    }

    public static Sanction fromTag(CompoundTag t) {
        return new Sanction(t.getUUID("id"), SanctionType.valueOf(t.getString("type")), t.getUUID("target"), t.getString("targetName"),
                t.getString("staff"), t.getString("reason"), t.getLong("created"), t.getLong("expires"),
                t.contains("ip") ? t.getString("ip") : null, t.getBoolean("active"));
    }
}
