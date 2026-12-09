package fr.eriniumgroup.skyzer.protection.zone;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** Règles qu'une zone peut imposer (contrat §3.14). */
public enum ZoneFlag implements StringRepresentable {
    NO_PVP, NO_BUILD, NO_EXPLOSION, NO_FIRE_SPREAD, NO_FLUID_INFLOW, NO_HOSTILE_SPAWN, REPEL_HOSTILES, NO_HOSTILE_TARGET,
    STOP_PROJECTILES, NO_CLAIM, NO_ETAL;

    public static final Codec<ZoneFlag> CODEC = StringRepresentable.fromEnum(ZoneFlag::values);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
