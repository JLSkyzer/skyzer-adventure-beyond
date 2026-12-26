package fr.eriniumgroup.skyzer.dev;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.codex.CodexCollection;
import fr.eriniumgroup.skyzer.codex.CodexCollections;
import fr.eriniumgroup.skyzer.codex.CodexContent;
import fr.eriniumgroup.skyzer.codex.CodexItems;
import fr.eriniumgroup.skyzer.codex.CodexService;
import fr.eriniumgroup.skyzer.codex.ResonanceCompass;
import fr.eriniumgroup.skyzer.codex.loot.CodexLootConfig;
import fr.eriniumgroup.skyzer.contracts.profile.CosmeticService;
import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.contracts.block.ContractsContent;
import fr.eriniumgroup.skyzer.contracts.block.OrderPlaqueBlock;
import fr.eriniumgroup.skyzer.contracts.block.PlaqueOrder;
import fr.eriniumgroup.skyzer.contracts.collect.ContractPoolCache;
import fr.eriniumgroup.skyzer.contracts.gen.ContractPools;
import fr.eriniumgroup.skyzer.contracts.model.Contract;
import fr.eriniumgroup.skyzer.contracts.model.ContractDraft;
import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import fr.eriniumgroup.skyzer.contracts.model.ContractType;
import fr.eriniumgroup.skyzer.contracts.model.Difficulty;
import fr.eriniumgroup.skyzer.contracts.model.TargetKind;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.exchange.ExchangeContent;
import fr.eriniumgroup.skyzer.exchange.order.OrderService;
import fr.eriniumgroup.skyzer.exchange.stall.OfferMode;
import fr.eriniumgroup.skyzer.exchange.stall.StallBlock;
import fr.eriniumgroup.skyzer.exchange.stall.StallBlockEntity;
import fr.eriniumgroup.skyzer.exchange.stall.StallOffer;
import fr.eriniumgroup.skyzer.exchange.trade.TradeMenu;
import fr.eriniumgroup.skyzer.exchange.trade.TradeService;
import fr.eriniumgroup.skyzer.exchange.trade.TradeSession;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import fr.eriniumgroup.skyzer.spawn.board.PantheonBlock;
import fr.eriniumgroup.skyzer.spawn.board.PantheonBlockEntity;
import fr.eriniumgroup.skyzer.vigie.VigieContent;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.AttributeKey;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Préparation côté serveur des films (développement seulement, {@code -Pfilm} sur runServer) : {@code /skzfilm <étape>}
 * pose le décor, remplit les données par l'API du mod et pilote des joueurs seconds. Ces joueurs sont de vrais
 * {@link ServerPlayer} branchés sur un {@link EmbeddedChannel} (comme dans les GameTests). Une étape qui attend
 * quelque chose (pools, réseau AE2, verrou d'échange) est réessayée à chaque tick, puis accusée à {@link FilmAcks}.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class FilmServer {

    static final String ACK = "[film] ok ";
    private static final Logger LOG = LogManager.getLogger("skyzer-film");
    private static final String LYRA = "Lyra";
    private static final String ORIN = "Orin";
    private static final int FLOOR = -60;

    private record Task(ServerPlayer player, String name, BooleanSupplier run) {}

    private static final List<Task> TASKS = new ArrayList<>();
    private static final Map<String, ServerPlayer> BOTS = new LinkedHashMap<>();

    private FilmServer() {}

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        if (System.getProperty("skyzer.film") == null) {
            return;
        }
        e.getDispatcher().register(Commands.literal("skzfilm").requires(s -> s.hasPermission(2))
                .then(Commands.argument("etape", StringArgumentType.word()).executes(c -> {
                    CommandSourceStack source = c.getSource();
                    ServerPlayer p = source.getPlayerOrException();
                    String name = StringArgumentType.getString(c, "etape");
                    TASKS.add(new Task(p, name, step(p, name)));
                    return 1;
                })));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        // les paquets envoyés aux joueurs seconds ne sont lus par personne
        for (ServerPlayer bot : BOTS.values()) {
            if (bot.connection.connection.channel() instanceof EmbeddedChannel ch) {
                ch.outboundMessages().clear();
            }
        }
        for (Task t : List.copyOf(TASKS)) {
            try {
                if (t.run().getAsBoolean()) {
                    TASKS.remove(t);
                    t.player().displayClientMessage(Component.literal(ACK + t.name()), true);
                }
            } catch (RuntimeException | LinkageError ex) {
                TASKS.remove(t);
                LOG.error("[film] étape serveur {} en échec", t.name(), ex);
            }
        }
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent e) {
        TASKS.clear();
        for (ServerPlayer bot : BOTS.values()) {
            e.getServer().getPlayerList().remove(bot);
        }
        BOTS.clear();
    }

    // ---------------------------------------------------------------- étapes

    private static BooleanSupplier step(ServerPlayer dev, String name) {
        return switch (name) {
            case "monde" -> once(() -> world(dev));
            case "poches" -> once(() -> pockets(dev));
            case "demande" -> once(() -> requestTrade(dev));
            case "offre" -> () -> offer(dev);
            case "valider" -> () -> validate(dev);
            case "etals" -> once(() -> stalls(dev));
            case "main_etal" -> once(() -> hold(dev, new ItemStack(ExchangeContent.STALL_ITEM.get())));
            case "courrier" -> once(() -> mail(dev));
            case "ordres" -> once(() -> orders(dev));
            case "contrats" -> () -> contracts(dev);
            case "panneaux" -> once(() -> panels(dev.serverLevel()));
            case "classements" -> () -> leaderboards(dev);
            case "reseau" -> once(() -> network(dev));
            case "lampe" -> once(() -> dev.serverLevel().setBlockAndUpdate(Lot4Plan.LAMPE,
                    Blocks.REDSTONE_LAMP.defaultBlockState()));
            case "stock" -> () -> Ae2Film.insert(dev.serverLevel(), Lot4Plan.COFFRE_ME, Map.of(
                    Items.IRON_INGOT, 1500L, Items.GOLD_INGOT, 640L, Items.REDSTONE, 320L, Items.DIAMOND, 96L));
            case "retrait" -> () -> Ae2Film.extract(dev.serverLevel(), Lot4Plan.COFFRE_ME, Items.IRON_INGOT, 1000);
            case "depot" -> () -> Ae2Film.insert(dev.serverLevel(), Lot4Plan.COFFRE_ME, Map.of(Items.IRON_INGOT, 1000L));
            case "calme" -> once(() -> quiet(dev));
            case "butin" -> once(() -> loot(dev.serverLevel()));
            case "fragments" -> once(() -> remainingFragments(dev));
            case "boussole" -> once(() -> hold(dev, new ItemStack(CodexContent.RESONANCE_COMPASS.get())));
            case "cible" -> once(() -> compassTarget(dev));
            case "autel" -> once(() -> dev.serverLevel().setBlockAndUpdate(Lot5Plan.AUTEL,
                    CodexContent.AUTEL.get().defaultBlockState()));
            case "cadres" -> once(() -> frames(dev));
            default -> {
                if (name.startsWith("l6_")) {
                    yield Lot6Server.step(dev, name);
                }
                if (name.startsWith("l7_")) {
                    yield Lot7Server.step(dev, name);
                }
                if (name.startsWith("l8_")) {
                    yield Lot8Server.step(dev, name);
                }
                if (name.startsWith("l9_")) {
                    yield Lot9Server.step(dev, name);
                }
                if (name.startsWith("l10_")) {
                    yield Lot10Server.step(dev, name);
                }
                throw new IllegalArgumentException("étape de film inconnue : " + name);
            }
        };
    }

    private static BooleanSupplier once(Runnable r) {
        return () -> {
            r.run();
            return true;
        };
    }

    private static void world(ServerPlayer dev) {
        MinecraftServer server = dev.server;
        ServerLevel level = dev.serverLevel();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        level.setDayTime(6000);
        level.setWeatherParameters(1_000_000, 0, false, false);
        for (String name : List.of(LYRA, ORIN)) {
            ServerPlayer bot = BOTS.computeIfAbsent(name, n -> join(level, n));
            EconomyService.get(server).credit(bot.getUUID(), 500_000, TxType.REWARD, "film");
        }
        place(BOTS.get(LYRA), 3.5, 389.5, 0);
        place(BOTS.get(ORIN), 9.5, 389.5, 0);
    }

    static ServerPlayer bot(ServerLevel level, String name) {
        return BOTS.computeIfAbsent(name, n -> join(level, n));
    }

    private static ServerPlayer join(ServerLevel level, String name) {
        MinecraftServer server = level.getServer();
        UUID id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
        ServerPlayer p = new ServerPlayer(server, level, new GameProfile(id, name));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection).attr(AttributeKey.<String>valueOf("fml:netversion")).set("FML3");
        server.getPlayerList().placeNewPlayer(connection, p);
        return p;
    }

    private static void place(ServerPlayer bot, double x, double z, float yaw) {
        bot.teleportTo(bot.serverLevel(), x, FLOOR, z, yaw, 0);
        bot.setYHeadRot(yaw);
    }

    private static void pockets(ServerPlayer dev) {
        dev.getInventory().clearContent();
        dev.getInventory().setItem(9, new ItemStack(Items.EMERALD, 16));
        dev.getInventory().setItem(10, new ItemStack(Items.IRON_INGOT, 64));
        dev.getInventory().setItem(11, new ItemStack(Items.GOLD_INGOT, 24));
        dev.inventoryMenu.broadcastChanges();
    }

    private static void hold(ServerPlayer dev, ItemStack stack) {
        dev.getInventory().setItem(0, stack);
        dev.inventoryMenu.broadcastChanges();
    }

    private static void requestTrade(ServerPlayer dev) {
        ServerPlayer lyra = BOTS.get(LYRA);
        place(lyra, 3.5, 397.5, 180);
        TradeService.RequestResult r = TradeService.get(dev.server).request(lyra, dev);
        if (r != TradeService.RequestResult.SENT) {
            throw new IllegalStateException("demande d'échange refusée : " + r);
        }
    }

    private static boolean offer(ServerPlayer dev) {
        ServerPlayer lyra = BOTS.get(LYRA);
        TradeService trade = TradeService.get(dev.server);
        if (!(lyra.containerMenu instanceof TradeMenu menu) || trade.sessionOf(lyra.getUUID()).isEmpty()) {
            return false;
        }
        menu.getSlot(0).set(new ItemStack(Items.DIAMOND, 4));
        menu.getSlot(1).set(new ItemStack(Items.ENDER_PEARL, 8));
        menu.getSlot(2).set(new ItemStack(Items.GOLDEN_APPLE, 2));
        trade.setMoney(lyra, "25");
        return true;
    }

    /** Vrai dès que la validation passe : refusée pendant le verrou, ou tant que Dev n'est pas prêt. */
    private static boolean validate(ServerPlayer dev) {
        ServerPlayer lyra = BOTS.get(LYRA);
        TradeService trade = TradeService.get(dev.server);
        TradeSession s = trade.sessionOf(lyra.getUUID()).orElseThrow();
        return trade.validate(lyra, s.revision());
    }

    private static void chest(ServerLevel level, BlockPos pos, ItemStack... stacks) {
        level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity c) {
            for (int i = 0; i < stacks.length; i++) {
                c.setItem(i, stacks[i]);
            }
        }
    }

    private static void stall(ServerPlayer owner, BlockPos pos, String title, StallOffer... offers) {
        ServerLevel level = owner.serverLevel();
        level.setBlockAndUpdate(pos, ExchangeContent.STALL.get().defaultBlockState()
                .setValue(StallBlock.FACING, Direction.NORTH));
        StallBlockEntity be = (StallBlockEntity) level.getBlockEntity(pos);
        be.setOwner(owner);
        be.rename(title);
        for (StallOffer o : offers) {
            be.addOffer(o);
        }
    }

    private static StallOffer offer(ItemStack item, int lot, long cents, OfferMode mode) {
        return new StallOffer(item, false, lot, cents, mode);
    }

    private static void stalls(ServerPlayer dev) {
        ServerLevel level = dev.serverLevel();
        chest(level, Lot4Plan.ETAL_LYRA.south(), new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.IRON_INGOT, 64),
                new ItemStack(Items.REDSTONE, 64));
        stall(BOTS.get(LYRA), Lot4Plan.ETAL_LYRA, "Chez Lyra",
                offer(new ItemStack(Items.IRON_INGOT), 8, 400, OfferMode.SELL),
                offer(new ItemStack(Items.REDSTONE), 16, 250, OfferMode.SELL),
                offer(new ItemStack(Items.WHEAT), 32, 150, OfferMode.BUY));
        chest(level, Lot4Plan.ETAL_ORIN.south(), new ItemStack(Items.OAK_LOG, 64), new ItemStack(Items.BREAD, 48));
        stall(BOTS.get(ORIN), Lot4Plan.ETAL_ORIN, "La réserve d'Orin",
                offer(new ItemStack(Items.OAK_LOG), 16, 320, OfferMode.SELL),
                offer(new ItemStack(Items.BREAD), 4, 120, OfferMode.SELL));
        // le coffre de l'Étal que Dev pose à la main
        chest(level, Lot4Plan.ETAL_DEV.south(), new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.COAL, 48),
                new ItemStack(Items.COPPER_INGOT, 32));
    }

    private static void mail(ServerPlayer dev) {
        MailService.get(dev.server).deliver(dev.getUUID(), Mail.create(MailKind.MESSAGE, LYRA,
                Texts.tr("mail.message_from", LYRA), "Merci pour l'échange ! Voici les pommes dorées promises.",
                List.of(new ItemStack(Items.GOLDEN_APPLE, 3), new ItemStack(Items.NAME_TAG)), 1_500));
    }

    private static void orders(ServerPlayer dev) {
        List<OrderService.Result> results = List.of(
                OrderService.create(BOTS.get(ORIN), new ItemStack(Items.IRON_INGOT), false, 128, 250),
                OrderService.create(BOTS.get(LYRA), new ItemStack(Items.GOLD_INGOT), false, 64, 600),
                OrderService.create(BOTS.get(LYRA), new ItemStack(Items.OAK_LOG), false, 256, 40));
        if (results.stream().anyMatch(r -> r != OrderService.Result.OK)) {
            throw new IllegalStateException("ordres refusés : " + results);
        }
    }

    // ---------------------------------------------------------------- contrats

    private static ContractDraft delivery(String item, long required, SkyzerOrder order) {
        return new ContractDraft(order, ContractPeriod.DAILY, ContractType.DELIVERY, TargetKind.ITEM, item, required,
                Difficulty.EASY, false, 1);
    }

    private static void giveTarget(ServerPlayer p, Contract c) {
        var item = BuiltInRegistries.ITEM.get(new ResourceLocation(c.target));
        long left = c.required - c.progress;
        for (int i = 0; i < 6 && left > 0; i++) {
            int n = (int) Math.min(left, item.getDefaultInstance().getMaxStackSize());
            p.getInventory().add(new ItemStack(item, n));
            left -= n;
        }
    }

    /** Attend les pools, tire les Contrats de Dev et lui donne de quoi en livrer un. */
    private static boolean contracts(ServerPlayer dev) {
        if (ContractPoolCache.pools() == ContractPools.EMPTY) {
            return false;
        }
        ContractService service = ContractService.get(dev.server);
        Contract target = service.contractsOf(dev).stream()
                .filter(c -> c.type == ContractType.DELIVERY && c.period == ContractPeriod.DAILY && !c.completed)
                .findFirst().orElse(null);
        if (target == null) {
            target = service.addForTest(dev, delivery("minecraft:iron_ingot", 32, SkyzerOrder.ENGRENAGE), 3);
        }
        giveTarget(dev, target);
        dev.inventoryMenu.broadcastChanges();
        return true;
    }

    private static void panels(ServerLevel level) {
        for (int x = Lot4Plan.TABLEAU.getX() - 2; x <= Lot4Plan.PLAQUE.getX() + 2; x++) {
            for (int y = FLOOR; y <= FLOOR + 2; y++) {
                level.setBlockAndUpdate(new BlockPos(x, y, Lot4Plan.TABLEAU.getZ() + 1),
                        Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            }
        }
        level.setBlockAndUpdate(Lot4Plan.TABLEAU, ContractsContent.TABLEAU_CONTRATS.get().defaultBlockState());
        level.setBlockAndUpdate(Lot4Plan.PLAQUE, ContractsContent.PLAQUE_ORDRE.get().defaultBlockState()
                .setValue(OrderPlaqueBlock.ORDER, PlaqueOrder.SEVE));
    }

    /** Les joueurs seconds livrent des Contrats par l'API, puis le Panthéon est bâti et rafraîchi. */
    private static boolean leaderboards(ServerPlayer dev) {
        if (ContractPoolCache.pools() == ContractPools.EMPTY) {
            return false;
        }
        ContractService service = ContractService.get(dev.server);
        Map<String, Integer> counts = Map.of(LYRA, 4, ORIN, 2);
        counts.forEach((name, n) -> {
            ServerPlayer bot = BOTS.get(name);
            for (int i = 0; i < n; i++) {
                Contract c = service.addForTest(bot, delivery("minecraft:bread", 8, SkyzerOrder.SEVE), 3 + i);
                giveTarget(bot, c);
                service.deliver(bot, c.id);
            }
        });
        PantheonBlock.build(dev.serverLevel(), Lot4Plan.PANTHEON, Direction.NORTH);
        if (dev.serverLevel().getBlockEntity(Lot4Plan.PANTHEON) instanceof PantheonBlockEntity be) {
            be.refreshIfDue(dev.server, System.currentTimeMillis());
        }
        return true;
    }

    // ---------------------------------------------------------------- lot5 : Codex, Boussole, cadres

    /** Inventaire vide, recettes connues d'avance (pas de toast de recette en plein plan), annonces coupées. */
    private static void quiet(ServerPlayer dev) {
        MinecraftServer server = dev.server;
        server.getGameRules().getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, server);
        server.getGameRules().getRule(GameRules.RULE_SENDCOMMANDFEEDBACK).set(false, server);
        dev.awardRecipes(server.getRecipeManager().getRecipes());
        dev.getInventory().clearContent();
        dev.inventoryMenu.broadcastChanges();
    }

    /** Deux coffres à table de donjon, et la règle du Codex portée à 100 % pour cette table (en mémoire seulement). */
    private static void loot(ServerLevel level) {
        CodexLootConfig.setForTest(CodexLootConfig.parse("{\"rules\":[{\"tables\":[\"minecraft:chests/simple_dungeon\"],"
                + "\"chance\":1,\"collections\":{\"" + Lot5Plan.COLLECTION + "\":1}}]}"));
        for (BlockPos pos : List.of(Lot5Plan.COFFRE_1, Lot5Plan.COFFRE_2)) {
            level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
            RandomizableContainerBlockEntity.setLootTable(level, level.getRandom(), pos,
                    new ResourceLocation("minecraft", "chests/simple_dungeon"));
        }
    }

    /** Les fragments pas encore lus, dans les premières cases libres de la barre rapide. */
    private static void remainingFragments(ServerPlayer dev) {
        CodexCollection c = CodexCollections.get(Lot5Plan.COLLECTION).orElseThrow();
        Set<String> read = CodexService.get(dev.server).readOf(dev.getUUID());
        int slot = 0;
        for (int i = 0; i < c.fragments().size(); i++) {
            if (!read.contains(c.id() + "#" + i)) {
                while (!dev.getInventory().getItem(slot).isEmpty()) {
                    slot++;
                }
                dev.getInventory().setItem(slot, CodexItems.fragment(c.id(), i));
            }
        }
        dev.inventoryMenu.broadcastChanges();
    }

    /** M15 n'est pas livré : une arène d'essai à 600 blocs à l'est, pour voir l'aiguille et le message. */
    private static void compassTarget(ServerPlayer dev) {
        GlobalPos target = GlobalPos.of(dev.level().dimension(), dev.blockPosition().east(600));
        ResonanceCompass.setLocatorForTest((player, compass, filter) -> Optional.of(target));
    }

    private static void frames(ServerPlayer dev) {
        CosmeticService cosmetics = CosmeticService.get(dev.server);
        Map.of(dev.getUUID(), "frame_etoiles", BOTS.get(LYRA).getUUID(), "frame_seve").forEach((who, frame) -> {
            cosmetics.unlock(who, frame);
            if (!cosmetics.setActiveFrame(who, frame)) {
                throw new IllegalStateException("cadre refusé : " + frame);
            }
        });
    }

    // ---------------------------------------------------------------- Vigie

    private static void network(ServerPlayer dev) {
        if (!ModList.get().isLoaded("ae2")) {
            throw new IllegalStateException("AE2 absent : lancer avec -PsansOptionnels -PavecAe2");
        }
        Ae2Film.build(dev.serverLevel(), Lot4Plan.ENERGIE, Lot4Plan.COFFRE_ME);
        hold(dev, new ItemStack(VigieContent.STOCK_WATCHER_ITEM.get()));
    }
}
