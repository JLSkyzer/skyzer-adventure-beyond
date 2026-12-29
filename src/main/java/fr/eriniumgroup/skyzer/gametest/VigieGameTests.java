package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.vigie.StockEntry;
import fr.eriniumgroup.skyzer.vigie.StockPaging;
import fr.eriniumgroup.skyzer.vigie.StockSource;
import fr.eriniumgroup.skyzer.vigie.VigieBlockEntity;
import fr.eriniumgroup.skyzer.vigie.VigieConfig;
import fr.eriniumgroup.skyzer.vigie.VigieContent;
import fr.eriniumgroup.skyzer.vigie.VigieHandlers;
import fr.eriniumgroup.skyzer.vigie.logic.Combinator;
import fr.eriniumgroup.skyzer.vigie.logic.Comparison;
import fr.eriniumgroup.skyzer.vigie.logic.Condition;
import fr.eriniumgroup.skyzer.vigie.logic.OutputMode;
import fr.eriniumgroup.skyzer.vigie.logic.VigieSettings;
import fr.eriniumgroup.skyzer.vigie.logic.WatchedItem;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Vigie devant une source de stock factice ; avec un vrai Entrepôt : {@link WarehousePortGameTests}.
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VigieGameTests {

    private static final String NS = "skyzer_beyond";
    private static final String TEMPLATE = "empty3x3x3";

    private static final WatchedItem IRON = new WatchedItem(new ResourceLocation("iron_ingot"), Optional.empty(), false);
    private static final WatchedItem GOLD = new WatchedItem(new ResourceLocation("gold_ingot"), Optional.empty(), false);

    private VigieGameTests() {}

    /** Réseau factice : quantités de fer et d'or, nombre de lectures ({@code online()}). */
    private static final class FakeStock implements StockSource {
        long iron, gold;
        boolean up = true;
        int reads;

        @Override
        public boolean online() {
            reads++;
            return up;
        }

        @Override
        public long count(WatchedItem w) {
            return w.item().equals(IRON.item()) ? iron : w.item().equals(GOLD.item()) ? gold : 0;
        }

        @Override
        public List<StockEntry> contents(String filter, int page, int pageSize) {
            List<StockEntry> all = new ArrayList<>();
            all.add(new StockEntry(GOLD.item(), Optional.empty(), gold));
            all.add(new StockEntry(IRON.item(), Optional.empty(), iron));
            return StockPaging.page(all.stream(), filter, page, pageSize);
        }
    }

    private static VigieSettings ironAndGold(int interval) {
        return new VigieSettings(List.of(new Condition(IRON, Comparison.GT, 1000), new Condition(GOLD, Comparison.LT, 64)),
                Combinator.AND, OutputMode.BINARY, Optional.empty(), 0, 1000, interval);
    }

    private static VigieBlockEntity place(GameTestHelper h, BlockPos rel, StockSource stock, VigieSettings settings) {
        h.setBlock(rel, VigieContent.STOCK_WATCHER.get());
        VigieBlockEntity be = (VigieBlockEntity) h.getBlockEntity(rel);
        be.useStockSource(stock);
        be.applySettings(settings);
        return be;
    }

    private static void check(GameTestHelper h, boolean ok, String message) {
        if (!ok) {
            h.fail(message);
        }
    }

    private static boolean lit(GameTestHelper h, BlockPos rel) {
        return h.getBlockState(rel).getValue(RedstoneLampBlock.LIT);
    }

    @GameTest(templateNamespace = NS, template = TEMPLATE, batch = "vigie_lampe", timeoutTicks = 100)
    public static void lampeAllumeeSiFerEtOr(GameTestHelper h) {
        FakeStock stock = new FakeStock();
        stock.iron = 1500;
        stock.gold = 10;
        BlockPos lamp = new BlockPos(0, 1, 1);
        h.setBlock(lamp, Blocks.REDSTONE_LAMP);
        VigieBlockEntity be = place(h, new BlockPos(1, 1, 1), stock, ironAndGold(20));
        h.runAfterDelay(25, () -> {
            check(h, be.signal() == 15, "signal " + be.signal());
            check(h, lit(h, lamp), "lampe éteinte");
            stock.iron = 900;
        });
        h.runAfterDelay(55, () -> {
            check(h, be.signal() == 0, "signal " + be.signal());
            check(h, !lit(h, lamp), "lampe restée allumée");
            h.succeed();
        });
    }

    @GameTest(templateNamespace = NS, template = TEMPLATE, batch = "vigie_analogique", timeoutTicks = 100)
    public static void analogiqueLuParLeVoisin(GameTestHelper h) {
        FakeStock stock = new FakeStock();
        stock.iron = 500;
        BlockPos at = new BlockPos(1, 1, 1);
        place(h, at, stock, new VigieSettings(List.of(), Combinator.AND, OutputMode.ANALOG, Optional.of(IRON), 0, 1000, 20));
        h.runAfterDelay(25, () -> {
            int read = h.getLevel().getSignal(h.absolutePos(at), Direction.EAST);
            check(h, read == 7, "signal lu " + read);
            h.succeed();
        });
    }

    @GameTest(templateNamespace = NS, template = TEMPLATE, batch = "vigie_intervalle", timeoutTicks = 300)
    public static void lectureEspaceeSelonLIntervalle(GameTestHelper h) {
        FakeStock stock = new FakeStock();
        place(h, new BlockPos(1, 1, 1), stock, ironAndGold(40));
        h.runAfterDelay(200, () -> {
            // 5 lectures d'intervalle, plus les relectures immédiates qui suivent un réglage et la mise en réseau
            check(h, stock.reads >= 4 && stock.reads <= 7, "lectures : " + stock.reads);
            h.succeed();
        });
    }

    @GameTest(templateNamespace = NS, template = TEMPLATE, batch = "vigie_horsligne", timeoutTicks = 100)
    public static void horsLigneEmetZero(GameTestHelper h) {
        FakeStock stock = new FakeStock();
        stock.iron = 1500;
        stock.gold = 10;
        VigieBlockEntity be = place(h, new BlockPos(1, 1, 1), stock, ironAndGold(20));
        h.runAfterDelay(25, () -> {
            check(h, be.signal() == 15, "signal " + be.signal());
            stock.up = false;
        });
        h.runAfterDelay(50, () -> {
            check(h, be.signal() == 0 && !be.online(), "hors ligne attendu : signal " + be.signal());
            check(h, be.displayCounts().length == 0, "ancienne quantité encore affichée");
            h.succeed();
        });
    }

    @GameTest(templateNamespace = NS, template = TEMPLATE, batch = "vigie_sauvegarde")
    public static void reglagesConservesApresRechargement(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 1);
        CompoundTagHolder holder = new CompoundTagHolder();
        WatchedItem strict = new WatchedItem(new ResourceLocation("iron_sword"), Optional.of(tag(h, "{Damage:3}")), true);
        VigieSettings settings = new VigieSettings(List.of(new Condition(strict, Comparison.LE, 4_000_000_000L)),
                Combinator.OR, OutputMode.ANALOG, Optional.of(IRON), 5, 90, 33);
        VigieBlockEntity be = place(h, at, new FakeStock(), settings);
        holder.tag = be.saveWithFullMetadata();
        VigieBlockEntity copy = new VigieBlockEntity(h.absolutePos(at), h.getBlockState(at));
        copy.load(holder.tag);
        check(h, copy.settings().equals(settings), "réglages perdus : " + copy.settings());
        // un intervalle forgé hors bornes redonne les réglages d'une Vigie neuve
        holder.tag.getCompound("Settings").putInt("intervalTicks", 0);
        copy.load(holder.tag);
        check(h, copy.settings().conditions().isEmpty(), "réglages forgés acceptés");
        h.succeed();
    }

    private static final class CompoundTagHolder {
        net.minecraft.nbt.CompoundTag tag;
    }

    private static net.minecraft.nbt.CompoundTag tag(GameTestHelper h, String snbt) {
        try {
            return net.minecraft.nbt.TagParser.parseTag(snbt);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    @GameTest(templateNamespace = NS, template = TEMPLATE, batch = "vigie_explosion", timeoutTicks = 40)
    public static void laVigieResisteALExplosion(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 1);
        place(h, at, new FakeStock(), ironAndGold(20));
        Vec3 near = Vec3.atCenterOf(h.absolutePos(new BlockPos(0, 1, 1)));
        h.getLevel().explode(null, near.x, near.y, near.z, 4f, Level.ExplosionInteraction.TNT);
        h.runAfterDelay(2, () -> {
            check(h, h.getBlockState(at).is(VigieContent.STOCK_WATCHER.get()), "Vigie détruite");
            h.succeed();
        });
    }

    @GameTest(templateNamespace = NS, template = TEMPLATE, batch = "vigie_desactivee", timeoutTicks = 200)
    public static void vigieDesactiveeInerte(GameTestHelper h) {
        FakeStock stock = new FakeStock();
        stock.iron = 1500;
        stock.gold = 10;
        BlockPos lamp = new BlockPos(0, 1, 1);
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(lamp, Blocks.REDSTONE_LAMP);
        VigieBlockEntity be = place(h, at, stock, ironAndGold(20));
        ServerPlayer owner = TestPlayers.join(h, "vigie_off");
        be.setOwner(owner);
        int[] reads = new int[1];
        h.runAfterDelay(25, () -> {
            check(h, be.signal() == 15, "signal " + be.signal());
            VigieConfig.ENABLED.set(false);
            reads[0] = stock.reads;
        });
        h.runAfterDelay(85, () -> {
            try {
                check(h, be.signal() == 0, "signal " + be.signal());
                check(h, !lit(h, lamp), "lampe allumée");
                check(h, stock.reads == reads[0], "lectures pendant la désactivation : " + (stock.reads - reads[0]));
                BlockPos abs = h.absolutePos(at);
                h.getBlockState(at).use(h.getLevel(), owner, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
                check(h, WebSessions.current(owner).filter("vigie"::equals).isEmpty(),
                        "écran ouvert sur une Vigie désactivée : " + WebSessions.current(owner));
            } finally {
                VigieConfig.ENABLED.set(true);
            }
        });
        h.runAfterDelay(90, () -> {
            check(h, be.signal() == 15, "pas de relecture à la réactivation : " + be.signal());
            TestPlayers.leave(owner);
            h.succeed();
        });
    }

    private static JsonObject payload(VigieSettings s) {
        JsonObject p = new JsonObject();
        p.add("settings", VigieSettings.CODEC.encodeStart(JsonOps.INSTANCE, s).result().orElseThrow());
        return p;
    }

    @GameTest(templateNamespace = NS, template = TEMPLATE, batch = "vigie_reglages_invalides")
    public static void reglagesInvalidesRefuses(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 1);
        VigieSettings good = ironAndGold(20);
        VigieBlockEntity be = place(h, at, new FakeStock(), good);
        ServerPlayer owner = TestPlayers.join(h, "vigie_forge");
        be.setOwner(owner);
        WebSessions.open(owner, "vigie", h.absolutePos(at));

        List<Condition> nine = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            nine.add(new Condition(IRON, Comparison.GT, i));
        }
        WatchedItem unknown = new WatchedItem(new ResourceLocation("skyzer_beyond", "rien"), Optional.empty(), false);
        List<VigieSettings> bad = List.of(
                new VigieSettings(nine, Combinator.AND, OutputMode.BINARY, Optional.empty(), 0, 1000, 20),
                new VigieSettings(List.of(), Combinator.AND, OutputMode.ANALOG, Optional.of(IRON), 10, 10, 20),
                ironAndGold(0),
                new VigieSettings(List.of(new Condition(IRON, Comparison.GT, -1)), Combinator.AND, OutputMode.BINARY,
                        Optional.empty(), 0, 1000, 20),
                new VigieSettings(List.of(new Condition(unknown, Comparison.GT, 1)), Combinator.AND, OutputMode.BINARY,
                        Optional.empty(), 0, 1000, 20));
        for (VigieSettings s : bad) {
            VigieHandlers.save(owner, payload(s));
            check(h, be.settings().equals(good), "réglage refusé attendu : " + s);
        }
        // structures forgées : rien du tout, un opérateur inconnu, un NBT énorme
        VigieHandlers.save(owner, new JsonObject());
        JsonObject op = payload(good);
        op.getAsJsonObject("settings").getAsJsonArray("conditions").get(0).getAsJsonObject().addProperty("op", "!=");
        VigieHandlers.save(owner, op);
        JsonObject empty = payload(good);
        empty.getAsJsonObject("settings").add("conditions", new JsonArray());
        VigieHandlers.save(owner, empty);
        check(h, be.settings().equals(good), "réglages modifiés par une demande forgée");
        // et une demande valide passe
        VigieHandlers.save(owner, payload(ironAndGold(40)));
        check(h, be.settings().intervalTicks() == 40, "demande valide refusée");
        TestPlayers.leave(owner);
        h.succeed();
    }

    @GameTest(templateNamespace = NS, template = TEMPLATE, batch = "vigie_autrui")
    public static void reglagesRefusesAUnAutreJoueur(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 1);
        VigieSettings good = ironAndGold(20);
        VigieBlockEntity be = place(h, at, new FakeStock(), good);
        ServerPlayer owner = TestPlayers.join(h, "vigie_proprio");
        ServerPlayer other = TestPlayers.join(h, "vigie_voisin");
        be.setOwner(owner);
        // session posée de force : le droit de gestion est revérifié à chaque action
        WebSessions.open(other, "vigie", h.absolutePos(at));
        VigieHandlers.save(other, payload(ironAndGold(40)));
        check(h, be.settings().equals(good), "un autre joueur a modifié la Vigie");
        // propriétaire trop loin
        WebSessions.open(owner, "vigie", h.absolutePos(at));
        owner.teleportTo(owner.getX() + 40, owner.getY(), owner.getZ());
        VigieHandlers.save(owner, payload(ironAndGold(40)));
        check(h, be.settings().equals(good), "réglage accepté à 40 blocs");
        TestPlayers.leave(other);
        TestPlayers.leave(owner);
        h.succeed();
    }

    private static JsonObject query(String source, String text) {
        JsonObject p = new JsonObject();
        p.addProperty("source", source);
        p.addProperty("text", text);
        p.addProperty("page", 0);
        return p;
    }

    private static List<String> ids(JsonObject results) {
        List<String> out = new ArrayList<>();
        results.getAsJsonArray("entries").forEach(e -> out.add(e.getAsJsonObject().get("id").getAsString()));
        return out;
    }

    @GameTest(templateNamespace = NS, template = TEMPLATE, batch = "vigie_recherche_registre")
    public static void rechercheRegistreParNom(GameTestHelper h) {
        VigieBlockEntity be = place(h, new BlockPos(1, 1, 1), new FakeStock(), ironAndGold(20));
        for (String text : List.of("iron", "IRON_ingot", "Iron Ingot")) {
            List<String> found = ids(VigieHandlers.results(be, query("registry", text)).orElseThrow());
            check(h, found.size() <= 30, "plus de 30 résultats");
            check(h, found.contains("minecraft:iron_ingot"), text + " : " + found);
        }
        check(h, VigieHandlers.results(be, query("registry", "a".repeat(65))).isEmpty(), "texte trop long accepté");
        check(h, VigieHandlers.results(be, query("ailleurs", "iron")).isEmpty(), "source inconnue acceptée");
        h.succeed();
    }

    @GameTest(templateNamespace = NS, template = TEMPLATE, batch = "vigie_recherche_reseau")
    public static void rechercheReseauTrieeParQuantite(GameTestHelper h) {
        FakeStock stock = new FakeStock();
        stock.iron = 5;
        stock.gold = 500;
        VigieBlockEntity be = place(h, new BlockPos(1, 1, 1), stock, ironAndGold(20));
        List<String> found = ids(VigieHandlers.results(be, query("network", "")).orElseThrow());
        check(h, found.equals(List.of("skyzer_beyond:watch/fill", "skyzer_beyond:watch/energy", "skyzer_beyond:watch/stuck",
                "minecraft:gold_ingot", "minecraft:iron_ingot")), "ordre : " + found);
        stock.up = false;
        check(h, ids(VigieHandlers.results(be, query("network", "")).orElseThrow()).isEmpty(), "contenu lu hors ligne");
        h.succeed();
    }
}
