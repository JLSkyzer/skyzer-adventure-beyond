package fr.eriniumgroup.skyzer.messenger.auto;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** Quand une expédition automatique part : dès que possible, au seuil d'un objet, ou au seuil total. */
public enum ShippingMode implements StringRepresentable {
    ASAP, ITEM_THRESHOLD, TOTAL_THRESHOLD;

    public static final Codec<ShippingMode> CODEC = StringRepresentable.fromEnum(ShippingMode::values);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
