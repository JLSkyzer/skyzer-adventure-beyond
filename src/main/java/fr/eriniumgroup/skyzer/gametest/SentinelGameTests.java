package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.world.ruin.RuinKey;
import fr.eriniumgroup.skyzer.world.ruin.RuinTracker;
import fr.eriniumgroup.skyzer.world.sentinel.SentinelBase;
import fr.eriniumgroup.skyzer.world.sentinel.SentinelEntities;
import fr.eriniumgroup.skyzer.world.sentinel.SentinelMarker;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Sentinelles (M13). Chaque test a son lot : un joueur voisin d'un autre test les réveillerait. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SentinelGameTests {

    private SentinelGameTests() {}

    private static <T extends SentinelBase> T spawn(GameTestHelper h, EntityType<T> type, BlockPos rel) {
        T e = h.spawn(type, rel);
        e.setHome(h.absolutePos(rel));
        return e;
    }

    private static ServerPlayer survivor(GameTestHelper h, String name) {
        ServerPlayer p = TestPlayers.join(h, name);
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    @GameTest(template = "empty3x3x3", batch = "m13Neutre", timeoutTicks = 200)
    public static void neutreSansPillage(GameTestHelper h) {
        survivor(h, "m13Passant");
        SentinelBase warden = spawn(h, SentinelEntities.WARDEN.get(), new BlockPos(1, 2, 2));
        h.runAfterDelay(50, () -> {
            boolean calm = warden.getTarget() == null && !warden.isNoAi();
            warden.discard();
            h.assertTrue(calm, "une Sentinelle s'en prend à un passant, ou dort à côté de lui");
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m13Hostile", timeoutTicks = 200)
    public static void hostileApresPillage(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 2);
        RuinKey key = RuinGameTests.install(h, at);
        ServerPlayer p = survivor(h, "m13Voleur");
        RuinTracker.get(h.getLevel().getServer()).markPillaged(key, p.getUUID(), h.getLevel().getGameTime());
        SentinelBase warden = spawn(h, SentinelEntities.WARDEN.get(), at);
        warden.setRuin(key);
        h.runAfterDelay(50, () -> {
            boolean hostile = warden.getTarget() == p;
            warden.discard();
            RuinGameTests.remove(h, key);
            h.assertTrue(hostile, "le pillard n'est pas pris pour cible");
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m13Provocateur", timeoutTicks = 200)
    public static void provocateurCibleAuLoin(GameTestHelper h) {
        ServerPlayer p = survivor(h, "m13Archer");
        SentinelBase warden = spawn(h, SentinelEntities.WARDEN.get(), new BlockPos(1, 2, 1));
        // au-delà de la portée ordinaire (16), en deçà de celle d'un provocateur (32)
        BlockPos far = h.absolutePos(new BlockPos(1, 2, 25));
        p.teleportTo(h.getLevel(), far.getX() + 0.5, far.getY(), far.getZ() + 0.5, 0, 0);
        warden.hurt(h.getLevel().damageSources().playerAttack(p), 1);
        h.runAfterDelay(25, () -> {
            boolean chased = warden.getTarget() == p;
            warden.discard();
            h.assertTrue(chased, "le provocateur à 24 blocs n'est pas pris pour cible");
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m13Sommeil", timeoutTicks = 200)
    public static void dortSansJoueur(GameTestHelper h) {
        SentinelBase warden = spawn(h, SentinelEntities.WARDEN.get(), new BlockPos(1, 2, 1));
        h.runAfterDelay(50, () -> {
            boolean asleep = warden.isNoAi();
            warden.discard();
            h.assertTrue(asleep, "elle ne s'endort pas sans joueur (un joueur d'un autre test traîne-t-il ?)");
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m13Rayon", timeoutTicks = 300)
    public static void rayonTouche(GameTestHelper h) {
        ServerPlayer p = survivor(h, "m13Cible");
        SentinelBase caster = spawn(h, SentinelEntities.SAPCASTER.get(), new BlockPos(1, 2, 2));
        // au-delà de l'invulnérabilité d'arrivée du joueur
        h.runAfterDelay(70, () -> {
            p.setHealth(p.getMaxHealth());
            caster.hurt(h.getLevel().damageSources().playerAttack(p), 1);
        });
        h.succeedWhen(() -> {
            h.assertTrue(h.getTick() > 70 && p.getHealth() < p.getMaxHealth(), "le rayon n'a pas touché");
            caster.discard();
        });
    }

    @GameTest(template = "empty3x3x3")
    public static void pasDApparitionNaturelle(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        var natural = SentinelEntities.WARDEN.get().spawn(h.getLevel(), at, MobSpawnType.NATURAL);
        boolean refused = natural == null || h.getLevel().getEntity(natural.getUUID()) == null;
        if (!refused) {
            natural.discard();
        }
        h.assertTrue(refused, "une Sentinelle est apparue naturellement");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m13Essaim")
    public static void marqueurCreeUnEssaim(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        CompoundTag data = new CompoundTag();
        data.putString("kind", "drone");
        data.putInt("count", 99);
        SentinelMarker.apply(h.getLevel(), at, Rotation.NONE, data, h.getLevel().getRandom());
        List<SentinelBase> made = h.getLevel().getEntitiesOfClass(SentinelBase.class, new AABB(at).inflate(3));
        boolean homed = made.stream().allMatch(s -> at.equals(s.home()) && s.requiresCustomPersistence());
        made.forEach(SentinelBase::discard);
        h.assertTrue(made.size() == 6, "essaim borné à 6 : " + made.size());
        h.assertTrue(homed, "poste ou persistance manquants");
        h.succeed();
    }
}
