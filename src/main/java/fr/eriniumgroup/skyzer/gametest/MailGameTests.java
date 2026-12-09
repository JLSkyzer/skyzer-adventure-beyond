package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.network.chat.Component;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** UUID aléatoires : le monde de GameTests est sauvegardé d'un lancement à l'autre. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MailGameTests {

    private MailGameTests() {}

    private static Mail simple(String body) {
        return Mail.create(MailKind.MESSAGE, "Essai", Texts.tr("mail.unread", 1), body, List.of(), 0);
    }

    @GameTest(template = "empty3x3x3")
    public static void deliverPuisTake(GameTestHelper h) {
        MailService s = MailService.get(h.getLevel().getServer());
        UUID u = UUID.randomUUID();
        Mail m = simple("a");
        s.deliver(u, m);
        if (s.inbox(u).size() != 1) h.fail("inbox != 1");
        if (s.take(u, m.id()).isEmpty()) h.fail("take vide");
        if (!s.inbox(u).isEmpty()) h.fail("inbox non vide");
        if (s.take(u, m.id()).isPresent()) h.fail("take répété non vide");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void nonLusEtMarquage(GameTestHelper h) {
        MailService s = MailService.get(h.getLevel().getServer());
        UUID u = UUID.randomUUID();
        Mail a = simple("a"), b = simple("b"), c = simple("c");
        s.deliver(u, a); s.deliver(u, b); s.deliver(u, c);
        if (s.unread(u) != 3) h.fail("unread != 3");
        s.markRead(u, a.id());
        if (s.unread(u) != 2) h.fail("unread != 2 après markRead");
        s.take(u, b.id());
        if (s.unread(u) != 1) h.fail("unread != 1 après take d'un non lu");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void courrierAllerRetourNbt(GameTestHelper h) {
        MailService s = MailService.get(h.getLevel().getServer());
        UUID u = UUID.randomUUID();
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(Enchantments.SHARPNESS, 5);
        sword.setHoverName(Component.literal("Lame d'essai"));
        ItemStack iron = new ItemStack(Items.IRON_INGOT, 64);
        Mail m = Mail.create(MailKind.REWARD, "Banque", Texts.tr("mail.unread", 2), "corps", List.of(sword, iron), 123_450);
        s.deliver(u, m);
        MailService back = MailService.load(s.save(new net.minecraft.nbt.CompoundTag()));
        Mail r = back.inbox(u).get(0);
        if (!r.id().equals(m.id()) || r.kind() != m.kind() || !r.senderName().equals(m.senderName())
                || !r.body().equals(m.body()) || r.cents() != 123_450) {
            h.fail("champs différents après relecture");
        }
        if (r.items().size() != 2 || !ItemStack.matches(r.items().get(0), sword) || !ItemStack.matches(r.items().get(1), iron)) {
            h.fail("piles différentes après relecture");
        }
        if (!r.subject().getString().equals(m.subject().getString())) h.fail("sujet différent");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void lesPilesSontCopiees(GameTestHelper h) {
        ItemStack stack = new ItemStack(Items.IRON_INGOT, 10);
        Mail m = Mail.create(MailKind.DELIVERY, "x", Component.empty(), "", List.of(stack), 0);
        stack.setCount(1);
        if (m.items().get(0).getCount() != 10) h.fail("la pile source modifie le courrier");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void montantNegatifRefuse(GameTestHelper h) {
        try {
            Mail.create(MailKind.SYSTEM, "x", Component.empty(), "", List.of(), -1);
            h.fail("montant négatif accepté");
        } catch (IllegalArgumentException expected) {
            h.succeed();
        }
    }
}
