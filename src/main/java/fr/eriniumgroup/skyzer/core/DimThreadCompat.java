package fr.eriniumgroup.skyzer.core;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.config.CoreConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/**
 * DimThread fait tourner chaque dimension sur son propre fil. Les données du mod (argent, colis, séquestres) n'existent
 * que sur le fil serveur : un terminal qui tourne ailleurs arrête le serveur (vu sur le pack complet, 2026-12-11), et
 * plusieurs dimensions qui touchent la même donnée à la fois pourraient la dupliquer ou la perdre. Tant que
 * {@code core.disableDimThread} est vrai, la règle de jeu {@code dimthread_active} est remise à faux.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class DimThreadCompat {

    private static final String RULE = "dimthread_active";
    private static GameRules.Key<GameRules.BooleanValue> key;
    private static boolean searched;

    private DimThreadCompat() {}

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        // avant le tick des mondes, et à chaque tick : la règle peut être remise par une commande
        if (e.phase == TickEvent.Phase.START && ModList.get().isLoaded("dimthread")) {
            apply(e.getServer());
        }
    }

    /** @return vrai si la règle vient d'être coupée. */
    @SuppressWarnings("unchecked")
    public static boolean apply(MinecraftServer server) {
        if (!CoreConfig.DISABLE_DIMTHREAD.get()) {
            return false;
        }
        if (!searched) {
            searched = true;
            GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
                @Override
                public <T extends GameRules.Value<T>> void visit(GameRules.Key<T> k, GameRules.Type<T> type) {
                    if (RULE.equals(k.getId())) {
                        key = (GameRules.Key<GameRules.BooleanValue>) (GameRules.Key<?>) k;
                    }
                }
            });
            if (key == null) {
                SkyzerBeyond.LOGGER.error("[skyzer_beyond] DimThread présent mais règle {} introuvable : le serveur "
                        + "peut s'arrêter. Retirez DimThread du pack.", RULE);
            }
        }
        if (key == null || !server.getGameRules().getBoolean(key)) {
            return false;
        }
        server.getGameRules().getRule(key).set(false, server);
        SkyzerBeyond.LOGGER.warn("[skyzer_beyond] DimThread désactivé ({} = false) : incompatible avec les données "
                + "du mod. Réglage core.disableDimThread.", RULE);
        return true;
    }
}
