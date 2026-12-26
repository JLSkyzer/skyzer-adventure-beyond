package fr.eriniumgroup.skyzer.gametest.domain;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.domain.DomainOwner;
import fr.eriniumgroup.skyzer.domain.DomainService;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import fr.eriniumgroup.skyzer.protection.guard.DomainTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Balayage : un étranger essaie chez quelqu'un <b>chaque objet</b> du jeu et ouvre <b>chaque bloc à entité</b>. Le propriétaire fait
 * de même chez lui : c'est le témoin, et ce qui réussit chez l'un doit échouer chez l'autre. Compte rendu dans
 * {@code balayage.md} du dossier de jeu. Couvre les mods que personne n'a pensé à écrire dans le banc.
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SweepGameTests {

    private static final int BATCH = 20;
    private static final int X = 5200 * 16, Y = 120, Z = 5200 * 16;

    /** Ouverts à tous exprès : un coffre personnel, et nos services publics. */
    private static final Set<String> PUBLIC = Set.of("minecraft:ender_chest", "skyzer_beyond:borne", "skyzer_beyond:relais_postal", "skyzer_beyond:terminal_commande");

    private SweepGameTests() {}

    /** Un même décor, posé des deux côtés : {@code x} de 0 à 6 dans le Domaine, l'acteur au-dehors ou au-dedans. */
    private static final class Yard {
        final ServerLevel level;
        final BlockPos o;
        final ServerPlayer actor;
        final BlockState[] before = new BlockState[8 * 6 * 7];

        Yard(ServerLevel level, BlockPos o, ServerPlayer actor) {
            this.level = level;
            this.o = o;
            this.actor = actor;
            ChunkPos c = new ChunkPos(o);
            for (int dx = -2; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    level.setChunkForced(c.x + dx, c.z + dz, true);
                    level.getChunk(c.x + dx, c.z + dz);
                }
            }
            // le monde du pack est gardé d'un lancement à l'autre : les restes du balayage précédent fausseraient le décor
            for (BlockPos p : BlockPos.betweenClosed(o.offset(-10, -5, -9), o.offset(10, 8, 9))) {
                if (!level.isEmptyBlock(p)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
                }
            }
            sweepEntities();
            for (BlockPos p : BlockPos.betweenClosed(o.offset(-8, -2, -6), o.offset(8, -1, 6))) {
                level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
            }
            put(0, -1, 0, Blocks.GRASS_BLOCK);
            put(0, 0, 2, Blocks.OAK_LOG);
            put(0, 0, -2, Blocks.GLASS);
            put(1, -1, 1, Blocks.DIRT);
            put(1, 0, 0, Blocks.OAK_LOG);
            put(2, 0, 0, Blocks.STONE);
            put(2, 1, 0, Blocks.COBBLESTONE);
            put(1, 0, -1, Blocks.NETHERRACK);
            for (int i = 0; i < before.length; i++) {
                before[i] = level.getBlockState(cell(i));
            }
        }

        private void put(int x, int y, int z, Block b) {
            level.setBlock(o.offset(x, y, z), b.defaultBlockState(), 2);
        }

        BlockPos cell(int i) {
            return o.offset(i % 8, i / 8 % 6 - 2, i / 48 - 3);
        }

        /** Vrai si quelque chose a changé ; le décor est remis. */
        boolean changed() {
            boolean any = false;
            for (int i = 0; i < before.length; i++) {
                BlockPos p = cell(i);
                BlockState now = level.getBlockState(p);
                if (now != before[i]) {
                    any |= !harmless(before[i], now);
                    reset(p, before[i]);
                }
            }
            return any;
        }

        String whatChanged() {
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < before.length; i++) {
                BlockState now = level.getBlockState(cell(i));
                if (now != before[i]) {
                    s.append(before[i]).append(" → ").append(now).append(' ');
                }
            }
            return s.toString();
        }

        /** Un bloc d'un autre mod peut lever une erreur en partant : il part quand même. */
        void reset(BlockPos p, BlockState state) {
            for (int i = 0; i < 3 && level.getBlockState(p) != state; i++) {
                try {
                    level.removeBlockEntity(p);
                    level.setBlock(p, state, 2 | 16 | 64);
                } catch (Throwable e) {
                    SkyzerBeyond.LOGGER.warn("[balayage] {} se retire mal : {}", level.getBlockState(p), e.toString());
                }
            }
        }

        /** De l'herbe sous un bloc ou une lumière qui bouge n'est le fait de personne. */
        private static boolean harmless(BlockState a, BlockState b) {
            return a.is(Blocks.GRASS_BLOCK) && b.is(Blocks.DIRT);
        }

        void sweepEntities() {
            for (Entity e : level.getEntities((Entity) null, new AABB(o).inflate(24), e -> !(e instanceof ServerPlayer))) {
                try {
                    e.discard();
                } catch (Throwable x) {
                    SkyzerBeyond.LOGGER.warn("[balayage] {} se retire mal : {}", e.getType(), x.toString());
                }
            }
        }

        void ready(ItemStack stack) {
            actor.closeContainer();
            actor.getInventory().clearContent();
            actor.removeAllEffects();
            actor.stopRiding();
            actor.stopUsingItem();
            actor.setHealth(actor.getMaxHealth());
            actor.setDeltaMovement(Vec3.ZERO);
            actor.getCooldowns().removeCooldown(stack.getItem());
            if (actor.level() != level) {
                actor.teleportTo(level, o.getX() - 1.5, o.getY(), o.getZ() + .5, -90, 25);
            }
            if (actor.level() == level) {
                actor.absMoveTo(o.getX() - 1.5, o.getY(), o.getZ() + .5, -90, 25);
                actor.setOldPosAndRot();
            }
            actor.setItemInHand(InteractionHand.MAIN_HAND, stack);
        }

        void click(BlockPos p, Direction face) {
            actor.gameMode.useItemOn(actor, level, actor.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(p).relative(face, .5), face, p, false));
        }

        /** Tout ce qu'un joueur peut faire avec cet objet, projectiles compris. */
        void use(Item item) {
            ready(new ItemStack(item, Math.max(1, Math.min(item.getMaxStackSize(new ItemStack(item)), 16))));
            click(o.offset(0, -1, 0), Direction.UP);
            ready(new ItemStack(item));
            click(o.offset(0, 0, 2), Direction.WEST);
            ready(new ItemStack(item));
            actor.setShiftKeyDown(true);
            click(o.offset(0, 0, -2), Direction.WEST);
            actor.setShiftKeyDown(false);
            ready(new ItemStack(item));
            actor.gameMode.useItem(actor, level, actor.getMainHandItem(), InteractionHand.MAIN_HAND);
            actor.stopUsingItem();
            for (Projectile p : level.getEntitiesOfClass(Projectile.class, new AABB(o).inflate(12))) {
                for (int i = 0; i < 40 && !p.isRemoved(); i++) {
                    p.tick();
                }
                p.discard();
            }
            // tolérées partout par choix (DomainTags.MAY_GRIEF) : né dehors, un golem de neige peut entrer et laisser sa trace
            level.getEntities((Entity) null, new AABB(o).inflate(24), e -> e.getType().is(DomainTags.MAY_GRIEF)).forEach(Entity::discard);
        }

        boolean opens(Block b) {
            BlockPos p = o.offset(0, 0, 0);
            level.setBlock(p, b.defaultBlockState(), 2);
            ready(ItemStack.EMPTY);
            click(p, Direction.WEST);
            boolean open = actor.containerMenu != actor.inventoryMenu;
            actor.closeContainer();
            reset(p, Blocks.AIR.defaultBlockState());
            return open;
        }

        void close() {
            sweepEntities();
            ChunkPos c = new ChunkPos(o);
            for (int dx = -2; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    level.setChunkForced(c.x + dx, c.z + dz, false);
                }
            }
        }
    }

    private static final class Sweep {
        final GameTestHelper h;
        final ServerPlayer owner, stranger;
        final Yard theirs, own;
        final List<Item> items = List.copyOf(ForgeRegistries.ITEMS.getValues());
        final List<Block> blocks = ForgeRegistries.BLOCKS.getValues().stream().filter(b -> b instanceof EntityBlock).toList();
        final TreeSet<String> alive = new TreeSet<>(), opened = new TreeSet<>(), leaks = new TreeSet<>(), errors = new TreeSet<>();
        int next;

        Sweep(GameTestHelper h) {
            this.h = h;
            ServerLevel level = h.getLevel();
            // la neige qui tombe se confondrait avec un bloc posé
            level.setWeatherParameters(24000, 0, false, false);
            owner = join(h, "BalaiMaitre");
            stranger = join(h, "BalaiIntrus");
            DomainService s = DomainService.get(level.getServer());
            for (int i = 0; i < 2; i++) {
                // le premier chunk du Domaine commence pile en x = 0 du décor
                var r = s.staffGive(DomainOwner.player(owner.getUUID()), level, new BlockPos(X + 16 + 8, Y, Z + 8 + i * 160));
                if (!r.ok()) {
                    throw new GameTestAssertException("Domaine refusé : " + r.key());
                }
            }
            theirs = new Yard(level, new BlockPos(X, Y, Z + 8), stranger);
            own = new Yard(level, new BlockPos(X, Y, Z + 8 + 160), owner);
        }

        private static ServerPlayer join(GameTestHelper h, String name) {
            ServerPlayer p = TestPlayers.join(h, name);
            p.setGameMode(GameType.SURVIVAL);
            p.setInvulnerable(true);
            return p;
        }

        private void attempt(String id, Runnable r) {
            try {
                r.run();
            } catch (Throwable e) {
                errors.add(id + " : " + e);
            }
        }

        void step() {
            long end = System.nanoTime() + 40_000_000L;
            int from = next, total = items.size() + blocks.size();
            while (next < total && next - from < BATCH && System.nanoTime() < end) {
                int i = next++;
                if (i < items.size()) {
                    Item item = items.get(i);
                    String id = String.valueOf(ForgeRegistries.ITEMS.getKey(item));
                    attempt(id, () -> theirs.use(item));
                    String what = theirs.whatChanged();
                    if (theirs.changed()) {
                        leaks.add("objet " + id + " : " + what);
                    }
                    attempt(id, () -> own.use(item));
                    if (own.changed()) {
                        alive.add(id);
                    }
                } else {
                    Block b = blocks.get(i - items.size());
                    String id = String.valueOf(ForgeRegistries.BLOCKS.getKey(b));
                    attempt(id, () -> {
                        if (theirs.opens(b) && !PUBLIC.contains(id) && !b.defaultBlockState().is(DomainTags.ALWAYS_INTERACT)) {
                            leaks.add("ouvre " + id);
                        }
                    });
                    theirs.changed();
                    attempt(id, () -> {
                        if (own.opens(b)) {
                            opened.add(id);
                        }
                    });
                    own.changed();
                }
            }
            int to = next;
            // ce qui n'agit qu'au tick suivant se voit ici, sans dire quel objet du paquet
            h.runAfterDelay(2, () -> {
                String late = theirs.whatChanged();
                if (theirs.changed()) {
                    leaks.add("à retardement : " + late + ", parmi " + range(from, to));
                }
                own.changed();
                theirs.sweepEntities();
                own.sweepEntities();
                if (next < total) {
                    step();
                } else {
                    finish();
                }
            });
        }

        private String range(int from, int to) {
            StringBuilder s = new StringBuilder();
            for (int i = from; i < to; i++) {
                s.append(i == from ? "" : ", ").append(i < items.size() ? ForgeRegistries.ITEMS.getKey(items.get(i)) : "bloc " + ForgeRegistries.BLOCKS.getKey(blocks.get(i - items.size())));
            }
            return s.toString();
        }

        private void finish() {
            theirs.close();
            own.close();
            DomainService s = DomainService.get(h.getLevel().getServer());
            s.of(DomainOwner.player(owner.getUUID())).forEach(d -> s.staffRelease(d, "essai"));
            TestPlayers.leave(owner);
            TestPlayers.leave(stranger);
            String text = "# Balayage\n\n" + items.size() + " objets essayés, " + alive.size() + " changent quelque chose chez leur propriétaire ; "
                    + blocks.size() + " blocs à entité, " + opened.size() + " s'ouvrent. L'étranger : **" + leaks.size() + " passent**. " + errors.size() + " ont levé une erreur.\n\n## Passent\n"
                    + String.join("\n", leaks) + "\n\n## Erreurs\n" + String.join("\n", errors) + "\n\n## Vivants chez le propriétaire\n" + String.join("\n", alive)
                    + "\n\n## Ouverts chez le propriétaire\n" + String.join("\n", opened) + "\n";
            SkyzerBeyond.LOGGER.info("[balayage] {} objets ({} vivants), {} blocs ({} ouverts), {} passent, {} erreurs", items.size(), alive.size(), blocks.size(), opened.size(), leaks.size(), errors.size());
            try {
                Files.writeString(Path.of("balayage.md"), text);
            } catch (IOException e) {
                SkyzerBeyond.LOGGER.error("[balayage] compte rendu non écrit", e);
            }
            if (!leaks.isEmpty()) {
                throw new GameTestAssertException(leaks.size() + " passent : " + leaks.stream().limit(12).toList());
            }
            if (alive.size() < 100 || opened.size() < 10) {
                throw new GameTestAssertException("le témoin ne fait presque rien : " + alive.size() + " objets, " + opened.size() + " blocs");
            }
            h.succeed();
        }
    }

    @GameTest(template = "empty3x3x3", batch = "domain_sweep", timeoutTicks = 72_000)
    public static void domain_sweep(GameTestHelper h) {
        Sweep s = new Sweep(h);
        h.runAfterDelay(20, s::step);
    }
}
