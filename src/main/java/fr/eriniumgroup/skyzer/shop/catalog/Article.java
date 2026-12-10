package fr.eriniumgroup.skyzer.shop.catalog;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.regex.Pattern;

/** Article du Comptoir (§7.2). Prix en centimes ; absent ou {@code null} = désactivé. */
public record Article(String id, ResourceLocation item, Optional<CompoundTag> nbt, ItemMatch match,
                      OptionalLong buyPrice, OptionalLong sellPrice, OptionalLong stock, OptionalInt dailyLimit,
                      Optional<RepRequirement> reputation, String category, int order, CatalogText name,
                      CatalogText description, boolean acceptDamaged, boolean acceptEnchanted,
                      Optional<ArticleMarket> market) {

    /** Article sans réglage de marché propre. */
    public Article(String id, ResourceLocation item, Optional<CompoundTag> nbt, ItemMatch match, OptionalLong buyPrice,
                   OptionalLong sellPrice, OptionalLong stock, OptionalInt dailyLimit, Optional<RepRequirement> reputation,
                   String category, int order, CatalogText name, CatalogText description, boolean acceptDamaged,
                   boolean acceptEnchanted) {
        this(id, item, nbt, match, buyPrice, sellPrice, stock, dailyLimit, reputation, category, order, name, description,
                acceptDamaged, acceptEnchanted, Optional.empty());
    }

    private static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9_.\\-]{1,48}");

    /** Identifiant d'article ou de catégorie. */
    static final Codec<String> ID = Codec.STRING.comapFlatMap(
            s -> ID_PATTERN.matcher(s).matches() ? DataResult.success(s) : DataResult.error(() -> "identifiant invalide : " + s),
            s -> s);

    private static final Codec<CompoundTag> SNBT = Codec.STRING.comapFlatMap(s -> {
        try {
            return DataResult.success(TagParser.parseTag(s));
        } catch (CommandSyntaxException e) {
            return DataResult.error(() -> "NBT illisible : " + e.getMessage());
        }
    }, CompoundTag::toString);

    /** Montant en centimes, positif ou nul, borné pour éviter tout dépassement dans les totaux. */
    private static final Codec<Long> CENTS = Codec.LONG.comapFlatMap(
            v -> v >= 0 && v <= Long.MAX_VALUE / 4 ? DataResult.success(v) : DataResult.error(() -> "montant hors bornes : " + v),
            v -> v);

    public static final Codec<Article> CODEC = RecordCodecBuilder.create(i -> i.group(
            ID.fieldOf("id").forGetter(Article::id),
            ResourceLocation.CODEC.fieldOf("item").forGetter(Article::item),
            SNBT.optionalFieldOf("nbt").forGetter(Article::nbt),
            ItemMatch.CODEC.optionalFieldOf("match", ItemMatch.STRICT).forGetter(Article::match),
            optLong("buyPrice").forGetter(Article::buyPrice),
            optLong("sellPrice").forGetter(Article::sellPrice),
            optLong("stock").forGetter(Article::stock),
            Codec.intRange(1, 1_000_000).optionalFieldOf("dailyLimit").xmap(
                    o -> o.map(OptionalInt::of).orElse(OptionalInt.empty()),
                    o -> o.isPresent() ? Optional.of(o.getAsInt()) : Optional.<Integer>empty()).forGetter(Article::dailyLimit),
            RepRequirement.CODEC.optionalFieldOf("reputation").forGetter(Article::reputation),
            ID.fieldOf("category").forGetter(Article::category),
            Codec.INT.optionalFieldOf("order", 0).forGetter(Article::order),
            CatalogText.CODEC.optionalFieldOf("name", CatalogText.EMPTY).forGetter(Article::name),
            CatalogText.CODEC.optionalFieldOf("description", CatalogText.EMPTY).forGetter(Article::description),
            Codec.BOOL.optionalFieldOf("acceptDamaged", false).forGetter(Article::acceptDamaged),
            Codec.BOOL.optionalFieldOf("acceptEnchanted", false).forGetter(Article::acceptEnchanted),
            ArticleMarket.CODEC.optionalFieldOf("market").forGetter(Article::market)
    ).apply(i, Article::new));

    private static com.mojang.serialization.MapCodec<OptionalLong> optLong(String field) {
        return CENTS.optionalFieldOf(field).xmap(
                o -> o.map(OptionalLong::of).orElse(OptionalLong.empty()),
                o -> o.isPresent() ? Optional.of(o.getAsLong()) : Optional.<Long>empty());
    }

    public boolean buyable() {
        return buyPrice.isPresent();
    }

    public boolean sellable() {
        return sellPrice.isPresent();
    }

    /** Rachat plus cher que l'achat : acheter puis revendre en boucle crée de l'argent sans fin. */
    public Article withSellPrice(long cents) {
        return new Article(id, item, nbt, match, buyPrice, OptionalLong.of(cents), stock, dailyLimit, reputation, category,
                order, name, description, acceptDamaged, acceptEnchanted, market);
    }

    public boolean sellsAboveBuy() {
        return buyPrice.isPresent() && sellPrice.isPresent() && sellPrice.getAsLong() > buyPrice.getAsLong();
    }
}
