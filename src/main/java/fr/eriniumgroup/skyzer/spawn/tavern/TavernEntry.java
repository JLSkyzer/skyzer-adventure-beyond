package fr.eriniumgroup.skyzer.spawn.tavern;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

/** Une ligne du catalogue de la taverne : boisson ou plat, prix en centimes, effets bornés par {@link TavernEffectRules}. */
public record TavernEntry(String id, Map<String, String> name, String kind, long priceCents, int nutrition, float saturation, List<EffectSpec> effects) {

    public record EffectSpec(ResourceLocation effect, int amplifier, int durationTicks) {
        public static final Codec<EffectSpec> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("effect").forGetter(EffectSpec::effect),
                Codec.INT.optionalFieldOf("amplifier", 0).forGetter(EffectSpec::amplifier),
                Codec.INT.fieldOf("durationTicks").forGetter(EffectSpec::durationTicks)).apply(i, EffectSpec::new));

        public TavernEffectRules.EffectSpec rule() {
            return new TavernEffectRules.EffectSpec(effect, amplifier, durationTicks);
        }
    }

    public static final java.util.regex.Pattern ID = java.util.regex.Pattern.compile("[a-z0-9_]{1,32}");

    public static final Codec<TavernEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(TavernEntry::id),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).fieldOf("name").forGetter(TavernEntry::name),
            Codec.STRING.optionalFieldOf("kind", "drink").forGetter(TavernEntry::kind),
            Codec.LONG.fieldOf("priceCents").forGetter(TavernEntry::priceCents),
            Codec.INT.optionalFieldOf("nutrition", 2).forGetter(TavernEntry::nutrition),
            Codec.FLOAT.optionalFieldOf("saturation", 0.3f).forGetter(TavernEntry::saturation),
            EffectSpec.CODEC.listOf().optionalFieldOf("effects", List.of()).forGetter(TavernEntry::effects)).apply(i, TavernEntry::new));

    public static final Codec<List<TavernEntry>> LIST_CODEC = CODEC.listOf().fieldOf("entries").codec();

    public boolean drink() {
        return kind.equals("drink");
    }
}
