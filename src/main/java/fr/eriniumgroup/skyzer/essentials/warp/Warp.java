package fr.eriniumgroup.skyzer.essentials.warp;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportTarget;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** Un warp : destination, icône, image et description par langue (texte d'administration), coût, visibilité. */
public record Warp(String name, TeleportTarget target, ItemStack icon, Optional<String> image, Map<String, String> description,
                   long costCents, boolean isPublic) {

    public static final Pattern NAME = WarpName.PATTERN;
    private static final Pattern IMAGE = Pattern.compile("[a-z0-9_]{1,40}[.]png");

    private static final Codec<String> IMAGE_CODEC = Codec.STRING.flatXmap(
            s -> IMAGE.matcher(s).matches() ? DataResult.success(s) : DataResult.error(() -> "image invalide : " + s),
            s -> DataResult.success(s));

    public static final Codec<Warp> CODEC = RecordCodecBuilder.create(i -> i.group(
            WarpName.CODEC.fieldOf("name").forGetter(Warp::name),
            TeleportTarget.CODEC.fieldOf("target").forGetter(Warp::target),
            ItemStack.CODEC.fieldOf("icon").forGetter(Warp::icon),
            IMAGE_CODEC.optionalFieldOf("image").forGetter(Warp::image),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("description", Map.of()).forGetter(Warp::description),
            Codec.LONG.optionalFieldOf("costCents", 0L).forGetter(Warp::costCents),
            Codec.BOOL.optionalFieldOf("isPublic", true).forGetter(Warp::isPublic)).apply(i, Warp::new));
}
