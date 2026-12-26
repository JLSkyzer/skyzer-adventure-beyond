package fr.eriniumgroup.skyzer.contracts.web;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Les articles du Comptoir réservés à un Ordre. */
final class PlaqueShop {

    private static final int MAX = 24;

    record Line(ItemStack stack, int tier) {}

    private PlaqueShop() {}

    static List<Line> reserved(MinecraftServer server, SkyzerOrder order) {
        List<Line> out = new ArrayList<>();
        try {
            for (Article a : ShopService.get(server).catalog().articles()) {
                if (a.reputation().isEmpty() || a.reputation().get().order() != order) {
                    continue;
                }
                Item item = ForgeRegistries.ITEMS.getValue(a.item());
                if (item == null || item == Items.AIR) {
                    continue;
                }
                ItemStack stack = new ItemStack(item);
                a.nbt().ifPresent(n -> stack.setTag(n.copy()));
                out.add(new Line(stack, a.reputation().get().tier()));
            }
        } catch (RuntimeException e) {
            SkyzerBeyond.LOGGER.warn("[Contracts] could not read the Counter catalog for the plaque: {}", e.toString());
        }
        out.sort(Comparator.comparingInt(Line::tier));
        return out.size() > MAX ? out.subList(0, MAX) : out;
    }
}
