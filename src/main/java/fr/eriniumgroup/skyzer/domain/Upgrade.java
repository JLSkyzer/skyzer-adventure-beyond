package fr.eriniumgroup.skyzer.domain;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;

/** Améliorations de la Balise (E4.6). Chaque niveau coûte des Éclats et des matériaux des trois Ordres. */
public enum Upgrade {
    /** Alerte d'intrusion, puis registre des visites. */
    WATCH(cost(25_000, "botania:manasteel_ingot", 4, "create:brass_ingot", 8, "ad_astra:steel_ingot", 4),
            cost(60_000, "botania:mana_diamond", 2, "create:electron_tube", 8, "ad_astra:steel_ingot", 8)),
    /** Garde des chunks chargés. */
    ANCHOR(cost(100_000, "botania:manasteel_ingot", 8, "create:precision_mechanism", 2, "ad_astra:steel_ingot", 16),
            cost(250_000, "botania:terrasteel_ingot", 1, "create:precision_mechanism", 6, "ad_astra:desh_ingot", 8),
            cost(500_000, "botania:terrasteel_ingot", 4, "create:precision_mechanism", 12, "ad_astra:ostrum_ingot", 8)),
    /** Pas d'apparition naturelle de monstres dans les chunks choisis. */
    VEIL(cost(80_000, "botania:mana_pearl", 4, "create:brass_ingot", 16, "ad_astra:steel_ingot", 8)),
    /** Message d'accueil et point d'arrivée. */
    THRESHOLD(cost(20_000, "botania:mana_powder", 8, "create:andesite_alloy", 16, "ad_astra:steel_ingot", 4)),
    /** Un Domaine de plus. */
    OUTPOST(cost(200_000, "botania:terrasteel_ingot", 1, "create:precision_mechanism", 4, "ad_astra:desh_ingot", 4),
            cost(400_000, "botania:terrasteel_ingot", 3, "create:precision_mechanism", 8, "ad_astra:calorite_ingot", 4));

    public record Part(ResourceLocation id, int count) {

        /** {@link Items#AIR} si le mod ne l'a plus : cette part n'est alors pas demandée. */
        public Item item() {
            Item i = ForgeRegistries.ITEMS.getValue(id);
            return i == null ? Items.AIR : i;
        }
    }

    public record Cost(long cents, List<Part> parts) {}

    /** Chunks chargés par niveau d'Ancrage. */
    private static final int[] ANCHORED = {0, 4, 9, 16};

    private final List<Cost> costs;

    Upgrade(Cost... costs) {
        this.costs = List.of(costs);
    }

    private static Cost cost(long cents, String a, int na, String b, int nb, String c, int nc) {
        return new Cost(cents, List.of(new Part(new ResourceLocation(a), na), new Part(new ResourceLocation(b), nb), new Part(new ResourceLocation(c), nc)));
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public int max() {
        return costs.size();
    }

    /** Coût du passage à ce niveau, de 1 à {@link #max()}. */
    public Cost cost(int level) {
        return costs.get(level - 1);
    }

    public static int anchored(int level) {
        return ANCHORED[Math.max(0, Math.min(ANCHORED.length - 1, level))];
    }

    @Nullable
    public static Upgrade byId(String id) {
        for (Upgrade u : values()) {
            if (u.id().equals(id)) {
                return u;
            }
        }
        return null;
    }
}
