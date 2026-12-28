package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.protection.zone.Zone;
import fr.eriniumgroup.skyzer.protection.zone.ZoneFlag;
import fr.eriniumgroup.skyzer.protection.zone.ZoneRules;
import fr.eriniumgroup.skyzer.protection.zone.ZoneService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.function.BooleanSupplier;

/** Règles des zones protégées (M12bis, tâche 12). Chaque essai travaille sur une plateforme à y = 150, loin des autres tests. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ZoneGameTests {

    private static final int Y0 = 150, HALF = 3, FLOOR = 12;

    private ZoneGameTests() {}

    private static BlockPos centre(GameTestHelper h) {
        BlockPos a = h.absolutePos(new BlockPos(1, 0, 1));
        return new BlockPos(a.getX(), Y0, a.getZ());
    }

    /** Plateforme de pierre 25 × 25 sous y = Y0, air au-dessus. */
    private static void scene(GameTestHelper h) {
        BlockPos c = centre(h);
        for (int dx = -FLOOR; dx <= FLOOR; dx++) {
            for (int dz = -FLOOR; dz <= FLOOR; dz++) {
                h.getLevel().setBlock(c.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 2);
                for (int dy = 0; dy <= 8; dy++) {
                    h.getLevel().setBlock(c.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }

    private static void nettoyer(GameTestHelper h) {
        BlockPos c = centre(h);
        for (int dx = -FLOOR; dx <= FLOOR; dx++) {
            for (int dz = -FLOOR; dz <= FLOOR; dz++) {
                for (int dy = -1; dy <= 9; dy++) {
                    h.getLevel().setBlock(c.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(c).inflate(FLOOR + 2, 12, FLOOR + 2),
                e -> !(e instanceof ServerPlayer)).forEach(net.minecraft.world.entity.Entity::discard);
    }

    private static Zone poser(GameTestHelper h, ZoneFlag... flags) {
        BlockPos c = centre(h);
        Zone z = new Zone("test_" + System.nanoTime(), Level.OVERWORLD,
                new BoundingBox(c.getX() - HALF, c.getY() - 5, c.getZ() - HALF, c.getX() + HALF, c.getY() + 10, c.getZ() + HALF),
                EnumSet.copyOf(Arrays.asList(flags)));
        ZoneService.get(h.getLevel().getServer()).put(z);
        return z;
    }

    private static void fin(GameTestHelper h, Zone z, boolean ok, String message) {
        ZoneService.get(h.getLevel().getServer()).remove(z.id());
        nettoyer(h);
        if (ok) {
            h.succeed();
        } else {
            h.fail(message);
        }
    }

    private static void apres(GameTestHelper h, Zone z, int ticks, BooleanSupplier ok, java.util.function.Supplier<String> message) {
        h.runAfterDelay(ticks, () -> fin(h, z, ok.getAsBoolean(), message.get()));
    }

    private static ServerPlayer joueur(GameTestHelper h, String prefix, BlockPos at) {
        ServerPlayer p = TestPlayers.join(h, prefix + Integer.toString(new java.util.Random().nextInt(1_000_000), 36));
        p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        return p;
    }

    // ------------------------------------------------------------------ NO_BUILD

    @GameTest(template = "empty3x3x3", batch = "zone_cassagerefuse")
    public static void cassageRefuse(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.NO_BUILD);
        BlockPos c = centre(h);
        h.getLevel().setBlock(c, Blocks.STONE.defaultBlockState(), 2);
        ServerPlayer p = joueur(h, "Zb", c.offset(0, 0, -6));
        boolean casse = p.gameMode.destroyBlock(c);
        boolean intact = h.getLevel().getBlockState(c).is(Blocks.STONE);
        TestPlayers.leave(p);
        fin(h, z, !casse && intact, "cassage dans la zone : " + casse + ", bloc " + h.getLevel().getBlockState(c));
    }

    @GameTest(template = "empty3x3x3", batch = "zone_poserefusee")
    public static void poseRefusee(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.NO_BUILD);
        BlockPos c = centre(h);
        ServerPlayer p = joueur(h, "Zp", c.offset(0, 0, -6));
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE));
        p.gameMode.useItemOn(p, h.getLevel(), p.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(c.below()), Direction.UP, c.below(), false));
        boolean pose = !h.getLevel().getBlockState(c).isAir();
        TestPlayers.leave(p);
        fin(h, z, !pose, "bloc posé dans la zone : " + h.getLevel().getBlockState(c));
    }

    @GameTest(template = "empty3x3x3", batch = "zone_contournementpermet")
    public static void contournementPermet(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.NO_BUILD);
        BlockPos c = centre(h);
        h.getLevel().setBlock(c, Blocks.STONE.defaultBlockState(), 2);
        ServerPlayer p = joueur(h, "Zc", c.offset(0, 0, -6));
        TestPlayers.op(p);
        boolean casse = p.gameMode.destroyBlock(c);
        TestPlayers.leave(p);
        fin(h, z, casse, "un op avec le contournement ne peut pas casser dans la zone");
    }

    @GameTest(template = "empty3x3x3", batch = "zone_fauxjoueurrefuse")
    public static void fauxJoueurRefuse(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.NO_BUILD);
        BlockPos c = centre(h);
        h.getLevel().setBlock(c, Blocks.STONE.defaultBlockState(), 2);
        var faux = FakePlayerFactory.getMinecraft(h.getLevel());
        faux.setPos(c.getX() + 0.5, c.getY(), c.getZ() - 5.5);
        boolean casse = faux.gameMode.destroyBlock(c);
        fin(h, z, !casse && h.getLevel().getBlockState(c).is(Blocks.STONE), "un faux joueur (déployeur, foreuse…) a cassé dans la zone");
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 100, batch = "zone_pistonrefuse")
    public static void pistonRefuse(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.NO_BUILD);
        BlockPos c = centre(h);
        BlockPos piston = c.offset(HALF + 1, 0, 0), pousse = c.offset(HALF, 0, 0);
        h.getLevel().setBlock(pousse, Blocks.STONE.defaultBlockState(), 2);
        h.getLevel().setBlock(piston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.WEST), 2);
        h.getLevel().setBlock(piston.east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        apres(h, z, 20, () -> h.getLevel().getBlockState(pousse).is(Blocks.STONE) && h.getLevel().getBlockState(pousse.west()).isAir(),
                () -> "le piston a déplacé un bloc de la zone : " + h.getLevel().getBlockState(pousse) + " / " + h.getLevel().getBlockState(pousse.west()));
    }

    // ------------------------------------------------------------------ NO_PVP

    @GameTest(template = "empty3x3x3", batch = "zone_pvpannule")
    public static void pvpAnnule(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.NO_PVP);
        BlockPos c = centre(h);
        ServerPlayer a = joueur(h, "Za", c.offset(-1, 0, 0)), b = joueur(h, "Zv", c.offset(1, 0, 0));
        float avant = b.getHealth();
        a.attack(b);
        boolean intact = b.getHealth() >= avant;
        TestPlayers.leave(a);
        TestPlayers.leave(b);
        fin(h, z, intact, "la victime a perdu de la santé dans la zone NO_PVP");
    }

    @GameTest(template = "empty3x3x3", batch = "zone_pvpdetourne")
    public static void pvpDetourneAnnule(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.NO_PVP);
        BlockPos c = centre(h);
        ServerPlayer a = joueur(h, "Zd", c.offset(-1, 0, 0)), b = joueur(h, "Ze", c.offset(1, 0, 0));
        float avant = b.getHealth();
        var arrow = EntityType.ARROW.create(h.getLevel());
        arrow.setOwner(a);
        b.hurt(h.getLevel().damageSources().arrow(arrow, a), 3);
        var wolf = EntityType.WOLF.create(h.getLevel());
        wolf.tame(a);
        wolf.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
        b.hurt(h.getLevel().damageSources().mobAttack(wolf), 3);
        b.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200), a);
        boolean intact = b.getHealth() >= avant && !b.hasEffect(net.minecraft.world.effect.MobEffects.POISON);
        TestPlayers.leave(a);
        TestPlayers.leave(b);
        fin(h, z, intact, "flèche, loup ou poison passés dans la zone NO_PVP");
    }

    // ------------------------------------------------------------------ NO_EXPLOSION

    @GameTest(template = "empty3x3x3", timeoutTicks = 100, batch = "zone_tntsansdegats")
    public static void tntSansDegats(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.NO_EXPLOSION);
        BlockPos c = centre(h);
        h.getLevel().setBlock(c.offset(2, 0, 0), Blocks.STONE.defaultBlockState(), 2);
        PrimedTnt tnt = new PrimedTnt(h.getLevel(), c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5, null);
        tnt.setFuse(5);
        h.getLevel().addFreshEntity(tnt);
        apres(h, z, 30, () -> h.getLevel().getBlockState(c.offset(2, 0, 0)).is(Blocks.STONE), () -> "la TNT a détruit un bloc de la zone");
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 100, batch = "zone_creepersansdegats")
    public static void creeperSansDegats(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.NO_EXPLOSION);
        BlockPos c = centre(h);
        h.getLevel().setBlock(c.offset(2, 0, 0), Blocks.STONE.defaultBlockState(), 2);
        Creeper creeper = EntityType.CREEPER.create(h.getLevel());
        creeper.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
        creeper.setNoAi(true);
        h.getLevel().addFreshEntity(creeper);
        creeper.ignite();
        creeper.setSwellDir(1);
        apres(h, z, 50, () -> h.getLevel().getBlockState(c.offset(2, 0, 0)).is(Blocks.STONE), () -> "le creeper a détruit un bloc de la zone");
    }

    // ------------------------------------------------------------------ feu et liquides (mixins)

    @GameTest(template = "empty3x3x3", timeoutTicks = 200, batch = "zone_feunesepropagepas")
    public static void feuNeSePropagePas(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.NO_FIRE_SPREAD);
        BlockPos c = centre(h);
        BlockPos planches = c.offset(HALF, 0, 0);
        h.getLevel().setBlock(planches, Blocks.OAK_PLANKS.defaultBlockState(), 2);
        h.getLevel().setBlock(c.offset(HALF + 1, 0, 0), Blocks.FIRE.defaultBlockState(), 3);
        apres(h, z, 140, () -> h.getLevel().getBlockState(planches).is(Blocks.OAK_PLANKS),
                () -> "les planches de la zone ont brûlé : " + h.getLevel().getBlockState(planches));
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 200, batch = "zone_eaunentrepas")
    public static void eauNEntrePas(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.NO_FLUID_INFLOW);
        BlockPos c = centre(h);
        h.getLevel().setBlock(c.offset(HALF + 1, 0, 0), Blocks.WATER.defaultBlockState(), 3);
        apres(h, z, 100, () -> {
            for (int dx = -HALF; dx <= HALF; dx++) {
                for (int dz = -HALF; dz <= HALF; dz++) {
                    if (!h.getLevel().getFluidState(c.offset(dx, 0, dz)).isEmpty()) {
                        return false;
                    }
                }
            }
            return true;
        }, () -> "de l'eau est entrée dans la zone");
    }

    // ------------------------------------------------------------------ hostiles et projectiles

    @GameTest(template = "empty3x3x3", batch = "zone_pasdapparitionhostile")
    public static void pasDApparitionHostile(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.NO_HOSTILE_SPAWN);
        BlockPos c = centre(h);
        Mob naturel = (Mob) EntityType.ZOMBIE.create(h.getLevel());
        naturel.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
        // le contrôle d'emplacement est celui de NaturalSpawner : refusé = pas d'apparition ; le chemin FinalizeSpawn annule aussi
        boolean positionRefusee = !net.minecraftforge.event.ForgeEventFactory.checkSpawnPosition(naturel, h.getLevel(), MobSpawnType.NATURAL);
        boolean refuse = positionRefusee;
        var verif = new net.minecraftforge.event.entity.living.MobSpawnEvent.PositionCheck(naturel, h.getLevel(), MobSpawnType.NATURAL, null);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(verif);
        String diag = " [zone " + ZoneService.hasFlag(h.getLevel(), naturel.blockPosition(), ZoneFlag.NO_HOSTILE_SPAWN) + " en " + naturel.blockPosition()
                + ", résultat " + verif.getResult() + ", ennemi " + (naturel instanceof net.minecraft.world.entity.monster.Enemy) + "]";
        var autorise = EntityType.ZOMBIE.spawn(h.getLevel(), c.offset(0, 0, 2), MobSpawnType.COMMAND);
        boolean commandeOk = autorise != null && !autorise.isRemoved();
        fin(h, z, refuse && commandeOk, "position d'apparition naturelle refusée : " + positionRefusee + diag + ", par commande autorisée : " + commandeOk);
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 100, batch = "zone_zombierepousse")
    public static void zombieRepousse(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.REPEL_HOSTILES);
        BlockPos c = centre(h);
        ServerPlayer p = joueur(h, "Zr", c.offset(0, 0, -9));
        Mob husk = (Mob) EntityType.HUSK.create(h.getLevel());
        husk.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
        husk.setNoAi(true);
        husk.setPersistenceRequired();
        h.getLevel().addFreshEntity(husk);
        apres(h, z, 40, () -> {
            boolean dehors = !z.box().isInside(husk.blockPosition());
            TestPlayers.leave(p);
            return dehors && !husk.isRemoved();
        }, () -> "hostile resté dans la zone en " + husk.blockPosition() + " (supprimé : " + husk.isRemoved() + ")");
    }

    @GameTest(template = "empty3x3x3", batch = "zone_pasdecible")
    public static void pasDeCible(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.NO_HOSTILE_TARGET);
        BlockPos c = centre(h);
        ServerPlayer p = joueur(h, "Zt", c);
        Mob husk = (Mob) EntityType.HUSK.create(h.getLevel());
        husk.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 8.5, 0, 0);
        husk.setNoAi(true);
        h.getLevel().addFreshEntity(husk);
        husk.setTarget(p);
        LivingEntity cible = husk.getTarget();
        TestPlayers.leave(p);
        fin(h, z, cible == null, "le hostile a pris pour cible le joueur de la zone : " + cible);
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 100, batch = "zone_flechearretee")
    public static void flecheArretee(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.STOP_PROJECTILES);
        BlockPos c = centre(h);
        ServerPlayer p = joueur(h, "Zf", c);
        Mob tireur = (Mob) EntityType.SKELETON.create(h.getLevel());
        tireur.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 9.5, 0, 0);
        tireur.setNoAi(true);
        h.getLevel().addFreshEntity(tireur);
        Arrow fleche = new Arrow(h.getLevel(), tireur);
        fleche.setPos(c.getX() + 0.5, c.getY() + 1.5, c.getZ() + 8.5);
        fleche.pickup = AbstractArrow.Pickup.DISALLOWED;
        fleche.shoot(0, 0, -1, 2.0f, 0);
        h.getLevel().addFreshEntity(fleche);
        float vie = p.getHealth();
        apres(h, z, 40, () -> {
            boolean intact = p.getHealth() >= vie;
            TestPlayers.leave(p);
            return intact;
        }, () -> "la flèche a blessé le joueur de la zone");
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 100, batch = "zone_bouledefeudeghastsansdegats")
    public static void bouleDeFeuDeGhastSansDegats(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.NO_EXPLOSION, ZoneFlag.NO_FIRE_SPREAD, ZoneFlag.STOP_PROJECTILES);
        BlockPos c = centre(h);
        for (int dy = 0; dy <= 2; dy++) {
            h.getLevel().setBlock(c.offset(HALF, dy, 0), Blocks.STONE.defaultBlockState(), 2);
        }
        Mob tireur = (Mob) EntityType.BLAZE.create(h.getLevel());
        tireur.moveTo(c.getX() + 8.5, c.getY(), c.getZ() + 0.5, 0, 0);
        tireur.setNoAi(true);
        h.getLevel().addFreshEntity(tireur);
        LargeFireball boule = new LargeFireball(h.getLevel(), tireur, -1, 0, 0, 1);
        boule.setPos(c.getX() + 6.5, c.getY() + 0.5, c.getZ() + 0.5);
        h.getLevel().addFreshEntity(boule);
        apres(h, z, 60, () -> {
            for (int dy = 0; dy <= 2; dy++) {
                if (!h.getLevel().getBlockState(c.offset(HALF, dy, 0)).is(Blocks.STONE)) {
                    return false;
                }
            }
            return true;
        }, () -> "la boule de feu a abîmé le mur de la zone");
    }

    /** Un feu allumé juste dehors ne saute pas dans la zone, même pour s'y éteindre aussitôt. */
    @GameTest(template = "empty3x3x3", timeoutTicks = 100, batch = "zone_feududehorsnesautepas")
    public static void feuDuDehorsNeSautePas(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.NO_FIRE_SPREAD);
        BlockPos dedans = centre(h).offset(HALF, 0, 0), dehors = dedans.east();
        h.getLevel().setBlock(dedans.above(), Blocks.OAK_PLANKS.defaultBlockState(), 2);
        h.getLevel().setBlock(dehors.below(), Blocks.NETHERRACK.defaultBlockState(), 2);
        boolean entre = false;
        for (int i = 0; i < 2000 && !entre; i++) {
            h.getLevel().setBlock(dehors, Blocks.FIRE.defaultBlockState(), 2);
            h.getLevel().getBlockState(dehors).tick(h.getLevel(), dehors, h.getLevel().random);
            entre = h.getLevel().getBlockState(dedans).is(Blocks.FIRE);
        }
        h.getLevel().removeBlock(dehors, false);
        fin(h, z, !entre, "le feu du dehors a sauté dans la zone");
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 100, batch = "zone_bouledefeudeblazesansfeu")
    public static void bouleDeFeuDeBlazeSansFeu(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.NO_FIRE_SPREAD, ZoneFlag.STOP_PROJECTILES);
        BlockPos c = centre(h);
        BlockPos planches = c.offset(HALF, 0, 0);
        h.getLevel().setBlock(planches, Blocks.OAK_PLANKS.defaultBlockState(), 2);
        Mob tireur = (Mob) EntityType.BLAZE.create(h.getLevel());
        tireur.moveTo(c.getX() + 8.5, c.getY(), c.getZ() + 0.5, 0, 0);
        tireur.setNoAi(true);
        h.getLevel().addFreshEntity(tireur);
        SmallFireball boule = new SmallFireball(h.getLevel(), tireur, -1, 0, 0);
        boule.setPos(c.getX() + 6.5, c.getY() + 0.5, c.getZ() + 0.5);
        h.getLevel().addFreshEntity(boule);
        apres(h, z, 80, () -> {
            if (!h.getLevel().getBlockState(planches).is(Blocks.OAK_PLANKS)) {
                return false;
            }
            for (int dx = -HALF; dx <= HALF; dx++) {
                for (int dz = -HALF; dz <= HALF; dz++) {
                    if (h.getLevel().getBlockState(c.offset(dx, 0, dz)).is(Blocks.FIRE)) {
                        return false;
                    }
                }
            }
            return true;
        }, () -> "du feu ou une modification dans la zone après la boule de feu de Blaze");
    }

    @GameTest(template = "empty3x3x3", batch = "zone_etaltoujoursrefuse")
    public static void etalToujoursRefuse(GameTestHelper h) {
        scene(h);
        Zone z = poser(h, ZoneFlag.NO_ETAL);
        BlockPos c = centre(h);
        boolean zone = ZoneService.get(h.getLevel().getServer()).has(h.getLevel(), c, ZoneFlag.NO_ETAL);
        boolean contournable = ZoneRules.bypass(true, ZoneFlag.NO_ETAL);
        fin(h, z, zone && !contournable, "NO_ETAL : zone " + zone + ", contournable " + contournable);
    }
}
