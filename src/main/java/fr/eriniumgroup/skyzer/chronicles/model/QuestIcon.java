package fr.eriniumgroup.skyzer.chronicles.model;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Objet qui sert d'icône ; résolu contre les registres à l'affichage seulement. */
public record QuestIcon(ResourceLocation item, Optional<CompoundTag> nbt) {

    public static final Codec<QuestIcon> CODEC = RecordCodecBuilder.<QuestIcon>mapCodec(i -> i.group(
            ResourceLocation.CODEC.fieldOf("item").forGetter(QuestIcon::item),
            ChronicleCodecs.opt(ChronicleCodecs.SNBT, "nbt").forGetter(QuestIcon::nbt)).apply(i, QuestIcon::new)).codec();
}
