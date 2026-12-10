package fr.eriniumgroup.skyzer.codex.daily;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.chronicles.book.BookTabs;
import fr.eriniumgroup.skyzer.codex.CodexConfig;
import fr.eriniumgroup.skyzer.codex.CodexContent;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.web.HybridMenu;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import javax.annotation.Nullable;
import java.util.Optional;

/** L'écran « Connexion » : onglet du livre, ou ouvert depuis l'Autel des récompenses. */
public final class DailyScreen {

    public static final String SCREEN = "daily";
    private static final double ALTAR_REACH = 8.0;

    private DailyScreen() {}

    public static void register() {
        WebActionRouter.registerOpen(SCREEN, (p, in) -> open(p, null));
        WebActionRouter.register(SCREEN, "init", (p, in) -> {
            if (CodexConfig.dailyEnabled() && Guard.realPlayer(p)) {
                WebNet.push(p, SCREEN, state(p));
            }
        });
        WebActionRouter.register(SCREEN, "claim", (p, in) -> claim(p));
    }

    private static JsonObject state(ServerPlayer p) {
        return BookTabs.decorate(p, SCREEN, DailyService.get(p.server).view(p));
    }

    /** {@code altar} non nul : la réclamation exigera d'être resté près de lui. */
    public static void open(ServerPlayer p, @Nullable BlockPos altar) {
        if (!Guard.realPlayer(p)) {
            return;
        }
        if (!CodexConfig.dailyEnabled()) {
            p.sendSystemMessage(Texts.tr("daily.disabled"));
            return;
        }
        // jamais par-dessus un coffre ; un écran hybride est admis ici (onglet cliqué depuis le Courrier)
        if (p.containerMenu == p.inventoryMenu || p.containerMenu instanceof HybridMenu) {
            WebNet.open(p, SCREEN, state(p), altar);
        }
    }

    /** L'action « claim » de la page : tout est revérifié ici. */
    public static void claim(ServerPlayer p) {
        if (!Guard.realPlayer(p)) {
            return;
        }
        Optional<BlockPos> altar = WebSessions.pos(p);
        if (altar.isPresent() && !(Guard.near(p, altar.get(), ALTAR_REACH)
                && p.level().getBlockState(altar.get()).is(CodexContent.AUTEL.get()))) {
            p.sendSystemMessage(Texts.tr("daily.too_far"));
            return;
        }
        DailyService.DailyResult result = DailyService.get(p.server).claim(p);
        report(p, result);
        if (result == DailyService.DailyResult.OK) {
            altar.ifPresent(pos -> celebrate(p, pos));
        }
        refresh(p);
    }

    public static void report(ServerPlayer p, DailyService.DailyResult result) {
        p.sendSystemMessage(Texts.tr(switch (result) {
            case OK -> "daily.received";
            case ALREADY_CLAIMED -> "daily.already";
            case CLOCK_BACK -> "daily.clock_back";
            case DISABLED -> "daily.disabled";
            case UNAVAILABLE -> "daily.unavailable";
        }));
    }

    /** Met à jour l'écran s'il est ouvert (jamais l'état complet). */
    public static void refresh(ServerPlayer p) {
        if (CodexConfig.dailyEnabled() && WebSessions.current(p).filter(SCREEN::equals).isPresent()) {
            WebNet.patch(p, SCREEN, DailyService.get(p.server).progress(p.getUUID()));
        }
    }

    private static void celebrate(ServerPlayer p, BlockPos pos) {
        if (p.level().getBlockEntity(pos) instanceof AutelRecompensesBlockEntity be) {
            be.triggerAnim(AutelRecompensesBlockEntity.CONTROLLER, AutelRecompensesBlockEntity.CLAIM);
        }
        p.serverLevel().sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 20,
                0.6, 0.6, 0.6, 0.02);
        p.serverLevel().playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 1.0F);
    }
}
