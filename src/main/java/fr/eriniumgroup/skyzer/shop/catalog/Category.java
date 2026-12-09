package fr.eriniumgroup.skyzer.shop.catalog;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Catégorie du Comptoir ; {@code icon} est un id d'objet. */
public record Category(String id, CatalogText name, int order, String icon) {

    public static final Codec<Category> CODEC = RecordCodecBuilder.create(i -> i.group(
            Article.ID.fieldOf("id").forGetter(Category::id),
            CatalogText.CODEC.optionalFieldOf("name", CatalogText.EMPTY).forGetter(Category::name),
            Codec.INT.optionalFieldOf("order", 0).forGetter(Category::order),
            Codec.STRING.optionalFieldOf("icon", "minecraft:chest").forGetter(Category::icon)
    ).apply(i, Category::new));
}
