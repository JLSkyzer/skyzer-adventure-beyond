package fr.eriniumgroup.skyzer.codex.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.codex.CodexCollections;
import fr.eriniumgroup.skyzer.codex.CodexConfig;
import fr.eriniumgroup.skyzer.codex.CodexItems;
import fr.eriniumgroup.skyzer.codex.CodexService;
import fr.eriniumgroup.skyzer.core.network.Guard;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;

/** Ajoute au plus un fragment à une table de coffre, selon la première règle qui correspond. */
public final class CodexLootModifier extends LootModifier {

    public static final Codec<CodexLootModifier> CODEC = RecordCodecBuilder.create(
            i -> codecStart(i).apply(i, CodexLootModifier::new));

    public CodexLootModifier(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (!CodexConfig.enabled()) {
            return loot;
        }
        try {
            ResourceLocation table = context.getQueriedLootTableId();
            CodexLootRule rule = firstMatch(table, context);
            if (rule == null || context.getRandom().nextDouble() >= rule.chance()) {
                return loot;
            }
            Map<String, Integer> sizes = new HashMap<>();
            CodexCollections.all().forEach((id, c) -> sizes.put(id, c.fragments().size()));
            ServerLevel level = context.getLevel();
            Set<String> read = context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof ServerPlayer p
                    && Guard.realPlayer(p) && level.getServer().isSameThread()
                    ? CodexService.get(level.getServer()).readOf(p.getUUID()) : Set.of();
            FragmentPicker.pick(rule.collections(), sizes, read, new SplittableRandom(context.getRandom().nextLong()))
                    .ifPresent(e -> loot.add(CodexItems.fragment(e.getKey(), e.getValue())));
        } catch (RuntimeException e) {
            SkyzerBeyond.LOGGER.error("[Codex] butin : fragment non ajouté", e);
        }
        return loot;
    }

    private static CodexLootRule firstMatch(ResourceLocation table, LootContext context) {
        List<CodexLootRule> rules = CodexLootConfig.rules();
        for (CodexLootRule rule : rules) {
            if (rule.matchesTable(table) || (!rule.structures().isEmpty() && rule.allows(table)
                    && inStructure(rule.structures(), context))) {
                return rule;
            }
        }
        return null;
    }

    /** Seulement sur le thread serveur et dans un chunk chargé : jamais de génération déclenchée par le butin. */
    private static boolean inStructure(List<String> structures, LootContext context) {
        ServerLevel level = context.getLevel();
        Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
        if (origin == null || !level.getServer().isSameThread()) {
            return false;
        }
        BlockPos pos = BlockPos.containing(origin);
        if (!level.hasChunkAt(pos)) {
            return false;
        }
        for (String s : structures) {
            boolean tag = s.startsWith("#");
            ResourceLocation id = ResourceLocation.tryParse(tag ? s.substring(1) : s);
            if (id == null) {
                continue;
            }
            boolean inside = tag
                    ? level.structureManager().getStructureWithPieceAt(pos,
                            TagKey.<Structure>create(Registries.STRUCTURE, id)).isValid()
                    : level.structureManager().getStructureWithPieceAt(pos,
                            ResourceKey.create(Registries.STRUCTURE, id)).isValid();
            if (inside) {
                return true;
            }
        }
        return false;
    }
}
