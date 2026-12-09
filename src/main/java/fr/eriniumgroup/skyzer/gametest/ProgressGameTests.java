package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.progress.ReputationChangedEvent;
import fr.eriniumgroup.skyzer.core.progress.ReputationService;
import fr.eriniumgroup.skyzer.core.progress.ReputationTiers;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ProgressGameTests {

    private ProgressGameTests() {}

    @GameTest(template = "empty3x3x3")
    public static void ajoutEtLecture(GameTestHelper h) {
        ReputationService s = ReputationService.get(h.getLevel().getServer());
        UUID u = UUID.randomUUID();
        ReputationTiers.set(SkyzerOrder.SEVE, new long[]{100});
        s.add(u, SkyzerOrder.SEVE, 150, "test");
        if (s.get(u, SkyzerOrder.SEVE) != 150) h.fail("valeur != 150");
        if (s.tier(u, SkyzerOrder.SEVE) != 1) h.fail("palier != 1");
        ReputationTiers.set(SkyzerOrder.SEVE, new long[0]);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void evenementPoste(GameTestHelper h) {
        ReputationService s = ReputationService.get(h.getLevel().getServer());
        UUID u = UUID.randomUUID();
        List<ReputationChangedEvent> seen = new ArrayList<>();
        Consumer<ReputationChangedEvent> l = e -> {
            if (e.player().equals(u)) seen.add(e);
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ReputationChangedEvent.class, l);
        s.add(u, SkyzerOrder.ENGRENAGE, 150, "test");
        s.add(u, SkyzerOrder.ETOILES, 0, "rien");
        s.add(u, SkyzerOrder.ETOILES, -5, "plancher");
        MinecraftForge.EVENT_BUS.unregister(l);
        if (seen.size() != 1) h.fail("événements : " + seen.size());
        ReputationChangedEvent e = seen.get(0);
        if (e.oldValue() != 0 || e.newValue() != 150 || !e.reason().equals("test") || e.order() != SkyzerOrder.ENGRENAGE) {
            h.fail("événement incorrect");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void reputationAllerRetourNbt(GameTestHelper h) {
        ReputationService s = ReputationService.get(h.getLevel().getServer());
        UUID u = UUID.randomUUID();
        s.add(u, SkyzerOrder.SEVE, 7, "t");
        s.add(u, SkyzerOrder.ETOILES, 9, "t");
        ReputationService back = ReputationService.load(s.save(new net.minecraft.nbt.CompoundTag()));
        if (back.get(u, SkyzerOrder.SEVE) != 7 || back.get(u, SkyzerOrder.ETOILES) != 9
                || back.get(u, SkyzerOrder.ENGRENAGE) != 0) {
            h.fail("valeurs perdues");
        }
        h.succeed();
    }
}
