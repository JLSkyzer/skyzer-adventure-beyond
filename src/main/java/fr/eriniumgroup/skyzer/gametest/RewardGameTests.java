package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.reward.*;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

/** Récompenses génériques (M2, tâche 10). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RewardGameTests {

    private RewardGameTests() {}

    private static ServerPlayer player(GameTestHelper h, String prefix) {
        return TestPlayers.join(h, prefix + Integer.toString(new java.util.Random().nextInt(1_000_000), 36));
    }

    @GameTest(template = "empty3x3x3")
    public static void eclatsEtXp(GameTestHelper h) {
        ServerPlayer p = player(h, "Rw");
        EconomyService e = EconomyService.get(h.getLevel().getServer());
        long before = e.balance(p.getUUID());
        int levels = p.experienceLevel;
        RewardGranter.grant(p, List.of(new EclatsReward(1_000), new XpReward(0, 2)), "test:eclats_xp");
        if (e.balance(p.getUUID()) != before + 1_000 || p.experienceLevel != levels + 2) {
            h.fail("solde " + e.balance(p.getUUID()) + ", niveau " + p.experienceLevel);
        }
        if (e.history(p.getUUID()).get(0).type() != fr.eriniumgroup.skyzer.economy.TxType.REWARD) {
            h.fail("ligne REWARD absente de l'historique");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void creatifInventairePleinVersCourrier(GameTestHelper h) {
        ServerPlayer p = player(h, "Cr");
        p.getAbilities().instabuild = true;
        for (int i = 0; i < 36; i++) {
            p.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        }
        RewardGranter.grant(p, List.of(new ItemReward(new ResourceLocation("minecraft:bread"), 16, Optional.empty())), "test:creatif");
        int bread = MailService.get(p.server).inbox(p.getUUID()).stream().filter(m -> m.kind() == MailKind.REWARD)
                .flatMap(m -> m.items().stream()).filter(s -> s.is(Items.BREAD)).mapToInt(ItemStack::getCount).sum();
        if (bread != 16) {
            h.fail("pains au courrier : " + bread);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void commandeRemplaceLeJoueur(GameTestHelper h) {
        ServerPlayer p = player(h, "Cm");
        RewardGranter.grant(p, List.of(new CommandReward("tag {player} add recu")), "test:commande");
        if (!p.getTags().contains("recu")) {
            h.fail("étiquette absente");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void tableDeButin(GameTestHelper h) {
        ServerPlayer p = player(h, "Lt");
        p.getInventory().clearContent();
        RewardGranter.grant(p, List.of(new LootTableReward(new ResourceLocation("minecraft:chests/simple_dungeon"), 3)), "test:butin");
        boolean inInv = !p.getInventory().isEmpty();
        boolean inMail = MailService.get(p.server).inbox(p.getUUID()).stream().anyMatch(m -> !m.items().isEmpty());
        if (!inInv && !inMail) {
            h.fail("aucun objet reçu de la table de butin");
        }
        h.succeed();
    }
}
