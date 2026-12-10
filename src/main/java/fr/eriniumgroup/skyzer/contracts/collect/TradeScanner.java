package fr.eriniumgroup.skyzer.contracts.collect;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Objets vendus par les villageois et le marchand ambulant. */
public final class TradeScanner {

    private static final int DRAWS = 8;

    private TradeScanner() {}

    public static Set<String> scan(ServerLevel level) {
        Set<String> out = new LinkedHashSet<>();
        // villageois jamais ajouté au monde : il ne sert qu'à demander les offres
        Villager villager = EntityType.VILLAGER.create(level);
        if (villager == null) {
            return out;
        }
        List<VillagerTrades.ItemListing[]> all = new ArrayList<>();
        VillagerTrades.TRADES.values().forEach(byLevel -> all.addAll(byLevel.values()));
        all.addAll(VillagerTrades.WANDERING_TRADER_TRADES.values());
        int failures = 0;
        for (VillagerTrades.ItemListing[] listings : all) {
            for (VillagerTrades.ItemListing listing : listings) {
                // les cartes d'explorateur cherchent une structure : coûteux, et ce n'est qu'une carte
                if (listing.getClass().getName().contains("TreasureMap")) {
                    continue;
                }
                for (int i = 0; i < DRAWS; i++) {
                    try {
                        MerchantOffer offer = listing.getOffer(villager, level.random);
                        if (offer != null) {
                            ItemStack result = offer.getResult();
                            if (!result.isEmpty()) {
                                out.add(BuiltInRegistries.ITEM.getKey(result.getItem()).toString());
                            }
                        }
                    } catch (RuntimeException | LinkageError e) {
                        failures++;
                        break;
                    }
                }
            }
        }
        if (failures > 0) {
            SkyzerBeyond.LOGGER.warn("[Contrats] {} offre(s) de marchand illisible(s)", failures);
        }
        return out;
    }
}
