package fr.eriniumgroup.skyzer.gametest.exchange;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.essentials.chat.IgnoreService;
import fr.eriniumgroup.skyzer.exchange.common.ExchangeDelivery;
import fr.eriniumgroup.skyzer.exchange.common.ItemMatcher;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import fr.eriniumgroup.skyzer.mail.relay.MailMenu;
import fr.eriniumgroup.skyzer.mail.relay.MailScreens;
import fr.eriniumgroup.skyzer.mail.relay.MailSend;
import fr.eriniumgroup.skyzer.mail.relay.PostalConfig;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

import static fr.eriniumgroup.skyzer.gametest.exchange.Exchanges.count;
import static fr.eriniumgroup.skyzer.gametest.exchange.Exchanges.money;
import static fr.eriniumgroup.skyzer.gametest.exchange.Exchanges.need;

/** Relais postal (§9.5), ajouts au cœur du courrier et correspondance d'objets. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PostalGameTests {

    private PostalGameTests() {}

    private static void action(ServerPlayer p, String action, String json) {
        WebActionRouter.dispatch(p, new C2SWebAction("mail", action, json));
    }

    @GameTest(template = "empty3x3x3", batch = "m6mail1")
    public static void retirerUneFoisSeulement(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "MailP1");
        MailService mail = MailService.get(p.server);
        Mail m = Mail.create(MailKind.DELIVERY, "x", Component.literal("colis"), "",
                List.of(new ItemStack(Items.DIAMOND, 5)), 700);
        mail.deliver(p.getUUID(), m);
        long before = money(h, p);
        MailScreens.open(p);
        need(h, p.containerMenu instanceof MailMenu, "écran non ouvert");
        String id = "{\"id\":\"" + m.id() + "\"}";
        action(p, "select", id);
        need(h, !mail.delete(p.getUUID(), m.id()), "suppression avec contenu");
        p.containerMenu.clicked(0, 0, ClickType.QUICK_MOVE, p);
        p.containerMenu.clicked(0, 0, ClickType.QUICK_MOVE, p);
        p.containerMenu.clicked(0, 0, ClickType.PICKUP, p);
        need(h, count(p, Items.DIAMOND) == 5, "diamants : " + count(p, Items.DIAMOND));
        need(h, p.containerMenu.getCarried().isEmpty(), "objet resté en main");
        action(p, "take_cents", id);
        action(p, "take_cents", id);
        need(h, money(h, p) == before + 700, "argent : " + (money(h, p) - before));
        need(h, mail.get(p.getUUID(), m.id()).isEmpty() || mail.delete(p.getUUID(), m.id()), "courrier indélébile");
        p.closeContainer();
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6mail2")
    public static void boiteDUnAutreInaccessible(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "MailP2");
        UUID other = UUID.randomUUID();
        MailService mail = MailService.get(p.server);
        Mail m = Mail.create(MailKind.DELIVERY, "x", Component.literal("colis"), "",
                List.of(new ItemStack(Items.DIAMOND, 5)), 700);
        mail.deliver(other, m);
        long before = money(h, p);
        MailScreens.open(p);
        String id = "{\"id\":\"" + m.id() + "\"}";
        action(p, "select", id);
        p.containerMenu.clicked(0, 0, ClickType.QUICK_MOVE, p);
        action(p, "take_cents", id);
        action(p, "delete", id);
        need(h, count(p, Items.DIAMOND) == 0 && money(h, p) == before, "courrier d'un autre retiré");
        need(h, mail.get(other, m.id()).isPresent(), "courrier d'un autre supprimé");
        p.closeContainer();
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6mail3")
    public static void envoiDeMessages(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, "MailA3");
        ServerPlayer b = TestPlayers.join(h, "MailB3");
        MailService mail = MailService.get(a.server);
        int before = mail.inbox(b.getUUID()).size();
        int delay = PostalConfig.MESSAGE_DELAY.get();
        PostalConfig.MESSAGE_DELAY.set(0);
        need(h, MailSend.send(a, "MailB3", "salut") == MailSend.Result.SENT, "envoi refusé");
        need(h, mail.inbox(b.getUUID()).size() == before + 1, "message absent");
        need(h, MailSend.send(a, "MailA3", "salut") == MailSend.Result.SELF, "à soi-même");
        need(h, MailSend.send(a, "Personne_9", "salut") == MailSend.Result.UNKNOWN_PLAYER, "joueur inconnu");
        need(h, MailSend.send(a, "MailB3", " ") == MailSend.Result.INVALID_TEXT, "message vide");
        IgnoreService.get(a.server).toggle(b.getUUID(), a.getUUID());
        need(h, MailSend.send(a, "MailB3", "encore") == MailSend.Result.SENT, "ignoré visible");
        need(h, mail.inbox(b.getUUID()).size() == before + 1, "message d'un ignoré livré");
        IgnoreService.get(a.server).toggle(b.getUUID(), a.getUUID());
        PostalConfig.MESSAGE_DELAY.set(delay);
        TestPlayers.leave(a);
        TestPlayers.leave(b);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6mail4")
    public static void ajoutAUnCourrierEtRetraitPartiel(GameTestHelper h) {
        MailService mail = MailService.get(h.getLevel().getServer());
        UUID u = UUID.randomUUID();
        Mail m = Mail.create(MailKind.ORDER, "x", Component.empty(), "",
                List.of(new ItemStack(Items.IRON_INGOT, 60)), 0);
        mail.deliver(u, m);
        mail.markRead(u, m.id());
        need(h, mail.appendItems(u, m.id(), List.of(new ItemStack(Items.IRON_INGOT, 10))), "ajout refusé");
        var items = mail.get(u, m.id()).orElseThrow().items();
        need(h, items.size() == 2 && items.get(0).getCount() == 64 && items.get(1).getCount() == 6, "piles : " + items);
        need(h, mail.unread(u) == 1, "non relu");
        need(h, mail.takeItem(u, m.id(), 0, 10).getCount() == 10, "retrait partiel");
        need(h, mail.get(u, m.id()).orElseThrow().items().get(0).getCount() == 54, "reste");
        need(h, !mail.appendItems(u, UUID.randomUUID(), List.of(new ItemStack(Items.IRON_INGOT))), "courrier absent");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6mail5")
    public static void surplusDUnCreatifAuCourrier(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "MailP5");
        p.getAbilities().instabuild = true;
        for (int i = 0; i < 36; i++) {
            p.getInventory().items.set(i, new ItemStack(Items.STONE, 64));
        }
        ExchangeDelivery.give(p, new ItemStack(Items.DIAMOND, 2), MailKind.DELIVERY, Component.literal("colis"), "");
        need(h, MailService.get(p.server).inbox(p.getUUID()).stream().anyMatch(m -> m.items().stream()
                .anyMatch(i -> i.is(Items.DIAMOND) && i.getCount() == 2)), "objets perdus");
        need(h, p.getAbilities().instabuild, "mode créatif non rétabli");
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void correspondanceDObjets(GameTestHelper h) {
        ItemStack template = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack used = new ItemStack(Items.DIAMOND_SWORD);
        used.setDamageValue(3);
        ItemStack enchanted = new ItemStack(Items.DIAMOND_SWORD);
        enchanted.enchant(Enchantments.SHARPNESS, 1);
        need(h, ItemMatcher.matches(template, false, new ItemStack(Items.DIAMOND_SWORD)), "neuf refusé");
        need(h, !ItemMatcher.matches(template, false, used), "abîmé accepté");
        need(h, !ItemMatcher.matches(template, false, enchanted), "enchanté accepté");
        need(h, ItemMatcher.matches(ItemMatcher.template(enchanted, true), true, enchanted), "données exactes");
        need(h, !ItemMatcher.matches(ItemMatcher.template(enchanted, true), true, template), "données différentes");
        ItemStack full = new ItemStack(Items.SHULKER_BOX);
        full.getOrCreateTagElement("BlockEntityTag").putString("Lock", "");
        need(h, !ItemMatcher.matches(new ItemStack(Items.SHULKER_BOX), false, full), "contenant rempli accepté");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6mail6")
    public static void delaiEtNonLusParExpediteur(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, "MailA6");
        ServerPlayer b = TestPlayers.join(h, "MailB6");
        MailService mail = MailService.get(a.server);
        int delay = PostalConfig.MESSAGE_DELAY.get(), max = PostalConfig.MAX_UNREAD.get();
        try {
            PostalConfig.MESSAGE_DELAY.set(3600);
            need(h, MailSend.send(a, "MailB6", "un") == MailSend.Result.SENT, "envoi refusé");
            need(h, MailSend.send(a, "MailB6", "deux") == MailSend.Result.TOO_FAST, "délai ignoré");
            PostalConfig.MESSAGE_DELAY.set(0);
            PostalConfig.MAX_UNREAD.set(2);
            need(h, MailSend.send(a, "MailB6", "deux") == MailSend.Result.SENT, "second refusé");
            need(h, MailSend.send(a, "MailB6", "trois") == MailSend.Result.TOO_MANY_UNREAD, "limite ignorée");
            mail.inbox(b.getUUID()).forEach(m -> mail.markRead(b.getUUID(), m.id()));
            need(h, MailSend.send(a, "MailB6", "trois") == MailSend.Result.SENT, "refusé après lecture");
        } finally {
            PostalConfig.MESSAGE_DELAY.set(delay);
            PostalConfig.MAX_UNREAD.set(max);
        }
        TestPlayers.leave(a);
        TestPlayers.leave(b);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void sansDonneesExactesSeulUnObjetCommeNeuf(GameTestHelper h) {
        ItemStack water = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER);
        ItemStack healing = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.HEALING);
        need(h, !ItemMatcher.matches(new ItemStack(Items.POTION), false, water), "potion sans modèle exact");
        need(h, !ItemMatcher.matches(ItemMatcher.template(healing, true), true, water), "eau pour une potion");
        need(h, ItemMatcher.matches(ItemMatcher.template(healing, true), true, healing), "potion exacte refusée");
        ItemStack tagged = new ItemStack(Items.IRON_INGOT);
        tagged.getOrCreateTag().putInt("energie", 1000);
        need(h, !ItemMatcher.matches(new ItemStack(Items.IRON_INGOT), false, tagged), "objet chargé accepté");
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.getOrCreateTag().putInt("Damage", 0);
        need(h, ItemMatcher.matches(new ItemStack(Items.DIAMOND_SWORD), false, sword), "Damage:0 refusé");
        need(h, ItemMatcher.matches(new ItemStack(Items.WATER_BUCKET), false, new ItemStack(Items.WATER_BUCKET)),
                "seau d'eau refusé");
        h.succeed();
    }
}
