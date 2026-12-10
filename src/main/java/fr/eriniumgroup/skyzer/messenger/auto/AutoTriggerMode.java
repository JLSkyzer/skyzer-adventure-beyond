package fr.eriniumgroup.skyzer.messenger.auto;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** Ce qui fait partir un achat automatique. */
public enum AutoTriggerMode implements StringRepresentable {
    REDSTONE_RISING, REDSTONE_LEVEL, STORAGE_THRESHOLD, COMPUTER;

    public static final Codec<AutoTriggerMode> CODEC = StringRepresentable.fromEnum(AutoTriggerMode::values);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
