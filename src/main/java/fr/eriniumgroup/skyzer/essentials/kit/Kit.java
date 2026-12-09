package fr.eriniumgroup.skyzer.essentials.kit;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Un kit : récompenses génériques de M2, délai (-1 : une seule fois, 0 : aucun), permission par défaut. */
public record Kit(String id, Map<String, String> name, ItemStack icon, List<Reward> rewards, long cooldownSeconds,
                  boolean defaultAllowed, boolean starter, int order) {

    public static final Pattern ID = Pattern.compile("[a-z0-9_]{1,32}");

    public static final Codec<Kit> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Kit::id),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("name", Map.of()).forGetter(Kit::name),
            ItemStack.CODEC.optionalFieldOf("icon", new ItemStack(net.minecraft.world.item.Items.CHEST)).forGetter(Kit::icon),
            Reward.CODEC.listOf().fieldOf("rewards").forGetter(Kit::rewards),
            Codec.LONG.optionalFieldOf("cooldownSeconds", 0L).forGetter(Kit::cooldownSeconds),
            Codec.BOOL.optionalFieldOf("defaultAllowed", true).forGetter(Kit::defaultAllowed),
            Codec.BOOL.optionalFieldOf("starter", false).forGetter(Kit::starter),
            Codec.INT.optionalFieldOf("order", 100).forGetter(Kit::order)).apply(i, Kit::new));
}
