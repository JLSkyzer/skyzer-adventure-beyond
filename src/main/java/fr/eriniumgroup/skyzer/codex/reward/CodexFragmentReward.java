package fr.eriniumgroup.skyzer.codex.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.codex.CodexCollection;
import fr.eriniumgroup.skyzer.codex.CodexCollections;
import fr.eriniumgroup.skyzer.codex.CodexConfig;
import fr.eriniumgroup.skyzer.codex.CodexItems;
import fr.eriniumgroup.skyzer.codex.CodexService;
import fr.eriniumgroup.skyzer.codex.CodexText;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.economy.reward.RewardContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;
import java.util.Optional;

/** Récompense {@code codex_fragment} : un fragment précis, ou un fragment non lu au hasard. */
public record CodexFragmentReward(String collection, Optional<Integer> index) implements Reward {

    public static final Codec<CodexFragmentReward> CODEC = RecordCodecBuilder.<CodexFragmentReward>mapCodec(i -> i.group(
            Codec.STRING.fieldOf("collection").forGetter(CodexFragmentReward::collection),
            Codec.INT.optionalFieldOf("index").forGetter(CodexFragmentReward::index))
            .apply(i, CodexFragmentReward::new))
            .flatXmap(r -> r.index().isEmpty() || (r.index().get() >= 0 && r.index().get() < CodexCollection.MAX_FRAGMENTS)
                    ? DataResult.success(r) : DataResult.error(() -> "index de fragment hors de 0..63"),
                    DataResult::success).codec();

    @Override
    public String type() {
        return "codex_fragment";
    }

    @Override
    public void apply(ServerPlayer player, RewardContext ctx) {
        if (!CodexConfig.enabled()) {
            SkyzerBeyond.LOGGER.warn("[Codex] désactivé : fragment non donné ({})", ctx.ref());
            return;
        }
        CodexCollection c = CodexCollections.get(collection).orElse(null);
        if (c == null) {
            SkyzerBeyond.LOGGER.warn("[Codex] récompense : collection inconnue {}", collection);
            return;
        }
        int n = index.orElseGet(() -> CodexService.get(player.server).pickIndex(player.getUUID(), c, player.getRandom()));
        if (n >= c.fragments().size()) {
            SkyzerBeyond.LOGGER.warn("[Codex] récompense : fragment {} absent de {}", n, collection);
            return;
        }
        ctx.giveItem(CodexItems.fragment(collection, n));
    }

    /** Codex désactivé : « disponible », pour que le reste de la récompense qui le contient soit donné. */
    @Override
    public boolean available(MinecraftServer server) {
        if (!CodexConfig.enabled()) {
            return true;
        }
        CodexCollection c = CodexCollections.get(collection).orElse(null);
        return c != null && (index.isEmpty() || index.get() < c.fragments().size());
    }

    @Override
    public Component describe(Locale locale) {
        Component name = CodexCollections.get(collection).map(c -> CodexText.of(c.title()))
                .orElseGet(() -> Component.literal(collection));
        return Component.translatable("skyzer_beyond.codex.reward.fragment", name);
    }

    @Override
    public ItemStack icon() {
        return CodexItems.fragment(collection, index.orElse(0));
    }
}
