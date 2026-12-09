package fr.eriniumgroup.skyzer.shop.catalog;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;

/** Réputation requise auprès d'un Ordre : {@code {"order":"seve","tier":2}}. */
public record RepRequirement(SkyzerOrder order, int tier) {

    private static final Codec<SkyzerOrder> ORDER = Codec.STRING.comapFlatMap(
            s -> SkyzerOrder.byId(s).map(DataResult::success).orElseGet(() -> DataResult.error(() -> "Ordre inconnu : " + s)),
            SkyzerOrder::id);

    public static final Codec<RepRequirement> CODEC = RecordCodecBuilder.create(i -> i.group(
            ORDER.fieldOf("order").forGetter(RepRequirement::order),
            Codec.intRange(0, 10).fieldOf("tier").forGetter(RepRequirement::tier)
    ).apply(i, RepRequirement::new));
}
