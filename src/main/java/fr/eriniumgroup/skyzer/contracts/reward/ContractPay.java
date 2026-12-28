package fr.eriniumgroup.skyzer.contracts.reward;

import fr.eriniumgroup.skyzer.contracts.draw.RewardScale;
import fr.eriniumgroup.skyzer.contracts.model.ContractDraft;
import fr.eriniumgroup.skyzer.contracts.model.TargetKind;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/** Ce que paie un Contrat : le barème, ou la valeur des objets demandés quand elle est plus haute. */
public final class ContractPay {

    private ContractPay() {}

    /** {@code table} : centimes du barème ; 0 y veut dire « sans argent » et le reste. */
    public static long eclats(MinecraftServer server, RewardScale rewards, ContractDraft d, long table) {
        double factor = rewards.itemValue(d.type());
        ResourceLocation id = ResourceLocation.tryParse(d.target());
        if (table <= 0 || factor <= 0 || d.kind() != TargetKind.ITEM || id == null) {
            return table;
        }
        ShopService shop = ShopService.get(server);
        Optional<Article> sold = shop.buybackArticle(new ItemStack(BuiltInRegistries.ITEM.get(id)))
                .map(shop.catalog()::buyback);
        double unit = sold.map(a -> a.sellPrice().orElse(0)).orElse(0L) * factor;
        // acheté au Comptoir puis livré, un objet ne rapporte jamais plus que son prix
        for (Article a : shop.catalog().articles()) {
            if (a.item().equals(id) && a.buyable()) {
                unit = Math.min(unit, a.buyPrice().orElse(Long.MAX_VALUE));
            }
        }
        return Math.max(table, Math.round(unit * d.required()));
    }
}
