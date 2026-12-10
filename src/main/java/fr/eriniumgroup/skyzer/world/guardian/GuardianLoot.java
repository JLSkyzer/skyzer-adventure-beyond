package fr.eriniumgroup.skyzer.world.guardian;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.codex.CodexItems;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.relic.RelicContent;
import fr.eriniumgroup.skyzer.relic.RelicType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Réglages et butin d'un combat de Gardien : Cœur, relique selon la chance, fragment du Codex. */
public final class GuardianLoot {

    /** Collection du Codex dont chaque Gardien donne un fragment. */
    public static final String CODEX_COLLECTION = "rupture";

    private GuardianLoot() {}

    public static FightSettings settings(GuardianEntity g) {
        SkyzerOrder order = g.order();
        return new FightSettings(g.getDisplayName(), color(order), GuardianConfig.ARENA_RADIUS.get(),
                GuardianConfig.scaling(), GuardianConfig.MIN_DAMAGE_SHARE.get(),
                SkyzerBeyond.id("entities/guardian_" + order.id()), (p, random) -> extra(order, random));
    }

    private static BossEvent.BossBarColor color(SkyzerOrder order) {
        return switch (order) {
            case SEVE -> BossEvent.BossBarColor.GREEN;
            case ENGRENAGE -> BossEvent.BossBarColor.YELLOW;
            case ETOILES -> BossEvent.BossBarColor.PURPLE;
        };
    }

    private static RelicType relic(SkyzerOrder order) {
        return switch (order) {
            case SEVE -> RelicType.SAP_TALISMAN;
            case ENGRENAGE -> RelicType.GEAR_BRACER;
            case ETOILES -> RelicType.BROKEN_ASTROLABE;
        };
    }

    public static List<ItemStack> extra(SkyzerOrder order, RandomSource random) {
        List<ItemStack> out = new ArrayList<>();
        out.add(new ItemStack(HeartItem.of(order)));
        if (random.nextDouble() < GuardianConfig.RELIC_CHANCE.get()) {
            out.add(new ItemStack(RelicContent.item(relic(order))));
        }
        out.add(CodexItems.fragment(CODEX_COLLECTION, order.ordinal()));
        return out;
    }
}
