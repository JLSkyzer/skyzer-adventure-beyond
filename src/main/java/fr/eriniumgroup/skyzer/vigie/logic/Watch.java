package fr.eriniumgroup.skyzer.vigie.logic;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** Ce qu'une Vigie peut surveiller de l'Entrepôt lui-même. Il se choisit comme un objet, sous un identifiant à part. */
public enum Watch {
    /** Racks remplis, en pour cent. */
    FILL("warehouse_rack", Comparison.GE, 90),
    /** Énergie des Garages, en pour cent. */
    ENERGY("warehouse_garage", Comparison.LT, 20),
    /** Fabrications bloquées. */
    STUCK("warehouse_craft_station", Comparison.GE, 1);

    public final ResourceLocation id, icon;
    public final Comparison op;
    public final long threshold;

    /** @param op réglage proposé, à changer librement */
    Watch(String icon, Comparison op, long threshold) {
        this.id = SkyzerBeyond.id("watch/" + name().toLowerCase(Locale.ROOT));
        this.icon = SkyzerBeyond.id(icon);
        this.op = op;
        this.threshold = threshold;
    }

    @Nullable
    public static Watch of(ResourceLocation id) {
        for (Watch w : values()) {
            if (w.id.equals(id)) {
                return w;
            }
        }
        return null;
    }

    /** L'objet à montrer pour cet identifiant : lui-même, s'il s'agit d'un vrai objet. */
    public static ResourceLocation shown(ResourceLocation id) {
        Watch w = of(id);
        return w == null ? id : w.icon;
    }
}
