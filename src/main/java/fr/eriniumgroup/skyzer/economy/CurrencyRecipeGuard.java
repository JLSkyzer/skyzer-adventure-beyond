package fr.eriniumgroup.skyzer.economy;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Aucune recette d'un mod ne doit produire d'Éclats : à défaut, on le dit haut et fort au journal. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class CurrencyRecipeGuard {

    private CurrencyRecipeGuard() {}

    /** Nombre de recettes fautives (journalisées). */
    public static int scan(MinecraftServer server) {
        int bad = 0;
        var access = server.registryAccess();
        for (var r : server.getRecipeManager().getRecipes()) {
            if (r.getResultItem(access).getItem() instanceof CurrencyItem) {
                SkyzerBeyond.LOGGER.error("Recette qui produit un Éclat : {} ({})", r.getId(), r.getType());
                bad++;
            }
        }
        return bad;
    }

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent e) {
        scan(e.getServer());
    }
}
