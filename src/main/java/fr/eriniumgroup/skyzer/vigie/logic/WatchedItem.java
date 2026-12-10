package fr.eriniumgroup.skyzer.vigie.logic;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/**
 * Objet surveillé. {@code strict} : seule la variante au NBT identique compte ; sinon toutes les variantes de l'objet.
 * Le NBT voyage en SNBT, borné à {@link #MAX_NBT_CHARS} <b>avant</b> analyse (une chaîne forgée et très imbriquée ferait
 * déborder la pile de l'analyseur).
 */
public record WatchedItem(ResourceLocation item, Optional<CompoundTag> nbt, boolean strict) {

    public static final int MAX_NBT_CHARS = 1024;

    private record Raw(ResourceLocation item, String nbt, boolean strict) {}

    private static final Codec<Raw> RAW = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("item").forGetter(Raw::item),
            Codec.STRING.optionalFieldOf("nbt", "").forGetter(Raw::nbt),
            Codec.BOOL.optionalFieldOf("strict", false).forGetter(Raw::strict)
    ).apply(i, Raw::new));

    public static final Codec<WatchedItem> CODEC = RAW.comapFlatMap(WatchedItem::parse,
            w -> new Raw(w.item(), w.nbt().map(CompoundTag::toString).orElse(""), w.strict()));

    private static DataResult<WatchedItem> parse(Raw raw) {
        if (raw.nbt().isEmpty()) {
            return DataResult.success(new WatchedItem(raw.item(), Optional.empty(), raw.strict()));
        }
        if (raw.nbt().length() > MAX_NBT_CHARS) {
            return DataResult.error(() -> "NBT trop long");
        }
        try {
            return DataResult.success(new WatchedItem(raw.item(), Optional.of(TagParser.parseTag(raw.nbt())), raw.strict()));
        } catch (CommandSyntaxException e) {
            return DataResult.error(() -> "NBT illisible : " + e.getMessage());
        }
    }

    /** Vrai si le NBT tient dans la borne (les réglages, la synchronisation client et la page restent petits). */
    public boolean nbtFits() {
        return nbt.map(t -> t.toString().length() <= MAX_NBT_CHARS).orElse(true);
    }
}
