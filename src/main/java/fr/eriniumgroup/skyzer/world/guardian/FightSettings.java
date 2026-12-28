package fr.eriniumgroup.skyzer.world.guardian;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;
import java.util.function.Function;
import javax.annotation.Nullable;
import java.util.List;
import java.util.function.BiFunction;

/**
 * Réglages d'un combat (contrat repris par M14 et M17). {@code lootTable} : la table de ce participant, ou {@code null}
 * s'il n'en a pas. {@code extraLoot} reçoit le participant, ou {@code null} s'il
 * n'est plus en ligne : le butin d'un déconnecté part au Relais postal.
 */
public record FightSettings(Component title, BossEvent.BossBarColor color, double radius, ScalingRule scaling,
                            double minDamageShare, Function<UUID, ResourceLocation> lootTable,
                            BiFunction<ServerPlayer, RandomSource, List<ItemStack>> extraLoot) {

    /** La même table pour tous. */
    public FightSettings(Component title, BossEvent.BossBarColor color, double radius, ScalingRule scaling, double minDamageShare,
                         @Nullable ResourceLocation lootTable, BiFunction<ServerPlayer, RandomSource, List<ItemStack>> extraLoot) {
        this(title, color, radius, scaling, minDamageShare, id -> lootTable, extraLoot);
    }
}
