package fr.eriniumgroup.skyzer.gametest.actionlog;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.actionlog.ActionLogConfig;
import fr.eriniumgroup.skyzer.actionlog.ActionLogService;
import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.actionlog.ActionType;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.Level;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ActionLogServiceGameTest {

    private ActionLogServiceGameTest() {}

    @GameTest(template = "empty3x3x3", batch = "actionlog_enregistrementrelu")
    public static void enregistrementRelu(GameTestHelper h) {
        long now = System.currentTimeMillis();
        ActionRecord r = new ActionRecord(now, ActionType.BLOCK_PLACE, 12_345, 70, -6_789, null, "JournalDirect",
                "minecraft:stone", 1, "");
        ActionLogTestSupport.log(h).record(Level.OVERWORLD, r);
        ActionLogTestSupport.need(h, ActionLogTestSupport.by(h, "JournalDirect", now).contains(r), "enregistrement non relu");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_desactive")
    public static void desactiveNeCreeRien(GameTestHelper h) {
        boolean before = ActionLogConfig.ENABLED.get();
        ActionLogConfig.ENABLED.set(false);
        boolean present;
        try {
            present = ActionLogService.get(h.getLevel().getServer()).isPresent();
        } finally {
            ActionLogConfig.ENABLED.set(before);
        }
        ActionLogTestSupport.need(h, !present, "journal encore actif");
        h.succeed();
    }
}
