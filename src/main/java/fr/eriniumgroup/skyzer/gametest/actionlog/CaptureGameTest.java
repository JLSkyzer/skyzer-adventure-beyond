package fr.eriniumgroup.skyzer.gametest.actionlog;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.actionlog.ActionType;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static fr.eriniumgroup.skyzer.gametest.actionlog.ActionLogTestSupport.need;

@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CaptureGameTest {

    private CaptureGameTest() {}

    @GameTest(template = "empty3x3x3", batch = "actionlog_poseetcassage")
    public static void poseEtCassage(GameTestHelper h) {
        long since = System.currentTimeMillis();
        ServerPlayer p = ActionLogTestSupport.player(h, "LogPose");
        h.setBlock(new BlockPos(0, 1, 0), Blocks.DIRT);
        BlockPos at = h.absolutePos(new BlockPos(0, 2, 0));
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 4));
        ActionLogTestSupport.use(p, at.below());
        p.gameMode.destroyBlock(at);
        List<ActionRecord> records = ActionLogTestSupport.by(h, "LogPose", since);
        for (ActionType type : new ActionType[]{ActionType.BLOCK_PLACE, ActionType.BLOCK_BREAK}) {
            need(h, ActionLogTestSupport.of(records, type).stream().anyMatch(r -> r.x() == at.getX()
                    && r.y() == at.getY() && r.z() == at.getZ() && r.target().equals("minecraft:stone")),
                    "ligne manquante : " + type + " " + records);
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_explosion", timeoutTicks = 200)
    public static void explosionAvecCause(GameTestHelper h) {
        long since = System.currentTimeMillis();
        ServerPlayer p = ActionLogTestSupport.player(h, "LogTnt");
        // Loin au-dessus du modèle : l'explosion ne touche ni le joueur ni les structures voisines.
        BlockPos floor = new BlockPos(1, 30, 1);
        h.setBlock(floor, Blocks.DIRT);
        BlockPos at = h.absolutePos(floor.above());
        PrimedTnt tnt = new PrimedTnt(h.getLevel(), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, p);
        tnt.setFuse(2);
        h.getLevel().addFreshEntity(tnt);
        h.runAfterDelay(20, () -> {
            List<ActionRecord> records = ActionLogTestSupport.of(ActionLogTestSupport.by(h, "LogTnt", since), ActionType.EXPLOSION);
            need(h, records.stream().anyMatch(r -> r.target().equals("minecraft:dirt") && r.extra().equals("#minecraft:tnt")),
                    "explosion non attribuée : " + records);
            TestPlayers.leave(p);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_mort")
    public static void mortAvecTueur(GameTestHelper h) {
        long since = System.currentTimeMillis();
        ServerPlayer p = ActionLogTestSupport.player(h, "LogMort");
        Zombie zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        // die() et non hurt() : un joueur fraîchement connecté est invulnérable.
        p.die(p.damageSources().mobAttack(zombie));
        List<ActionRecord> records = ActionLogTestSupport.of(ActionLogTestSupport.by(h, "LogMort", since), ActionType.PLAYER_DEATH);
        need(h, records.size() == 1 && records.get(0).target().equals("#minecraft:zombie"), "mort non journalisée : " + records);
        zombie.discard();
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_commandes")
    public static void commandeStaff(GameTestHelper h) {
        long since = System.currentTimeMillis();
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer staff = ActionLogTestSupport.player(h, "LogStaff");
        ServerPlayer simple = ActionLogTestSupport.player(h, "LogSimple");
        TestPlayers.op(staff);
        server.getCommands().performPrefixedCommand(staff.createCommandSourceStack(), "time query daytime");
        server.getCommands().performPrefixedCommand(simple.createCommandSourceStack(), "home");
        server.getCommands().performPrefixedCommand(simple.createCommandSourceStack(), "time query daytime");
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time query gametime");
        need(h, ActionLogTestSupport.by(h, "LogStaff", since).stream()
                .anyMatch(r -> r.type() == ActionType.STAFF_COMMAND && r.target().equals("time query daytime")),
                "commande du staff absente");
        need(h, ActionLogTestSupport.of(ActionLogTestSupport.by(h, "LogSimple", since), ActionType.STAFF_COMMAND).isEmpty(),
                "commande d'un joueur ordinaire journalisée");
        need(h, ActionLogTestSupport.by(h, "#console", since).stream()
                .anyMatch(r -> r.target().equals("time query gametime")), "commande de console absente");
        TestPlayers.leave(staff);
        TestPlayers.leave(simple);
        h.succeed();
    }

    private static long count(List<ActionRecord> records, ActionType type, String target, BlockPos at) {
        return ActionLogTestSupport.of(records, type).stream().filter(r -> r.target().equals(target)
                && r.x() == at.getX() && r.y() == at.getY() && r.z() == at.getZ()).count();
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_seaudelave")
    public static void seauDeLavePoseEtRamasse(GameTestHelper h) {
        long since = System.currentTimeMillis();
        ActionLogTestSupport.clear(h);
        h.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        ServerPlayer p = ActionLogTestSupport.player(h, "LogSeau");
        ActionLogTestSupport.lookDown(h, p);
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
        ActionLogTestSupport.useItem(p);
        need(h, h.getLevel().getBlockState(at).is(Blocks.LAVA), "lave non posée");
        ActionLogTestSupport.useItem(p);
        need(h, h.getLevel().getBlockState(at).isAir(), "lave non ramassée");
        List<ActionRecord> records = ActionLogTestSupport.by(h, "LogSeau", since);
        need(h, count(records, ActionType.BLOCK_PLACE, "minecraft:lava", at) == 1, "pose non journalisée : " + records);
        need(h, count(records, ActionType.BLOCK_BREAK, "minecraft:lava", at) == 1, "ramassage non journalisé : " + records);
        TestPlayers.leave(p);
        ActionLogTestSupport.clear(h);
        h.succeed();
    }

    /** La case visée ne peut pas recevoir le liquide : il va à côté, et une seule ligne le dit. */
    @GameTest(template = "empty3x3x3", batch = "actionlog_seauvoisin")
    public static void seauReporteSurLaVoisine(GameTestHelper h) {
        long since = System.currentTimeMillis();
        ActionLogTestSupport.clear(h);
        h.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        ServerPlayer p = ActionLogTestSupport.player(h, "LogSeauVoisin");
        BlockPos aimed = h.absolutePos(new BlockPos(1, 1, 1));
        ((BucketItem) Items.WATER_BUCKET).emptyContents(p, h.getLevel(), aimed,
                new BlockHitResult(Vec3.atCenterOf(aimed), Direction.UP, aimed, false), null);
        List<ActionRecord> records = ActionLogTestSupport.by(h, "LogSeauVoisin", since);
        need(h, ActionLogTestSupport.of(records, ActionType.BLOCK_PLACE).size() == 1
                && count(records, ActionType.BLOCK_PLACE, "minecraft:water", aimed.above()) == 1,
                "une ligne attendue sur la voisine : " + records);
        TestPlayers.leave(p);
        ActionLogTestSupport.clear(h);
        h.succeed();
    }
}
