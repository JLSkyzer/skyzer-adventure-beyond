package fr.eriniumgroup.skyzer.actionlog.capture;

import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.context.ParsedCommandNode;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.actionlog.ActionLogConfig;
import fr.eriniumgroup.skyzer.actionlog.ActionLogService;
import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.actionlog.ActionType;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Commandes staff : celles d'un membre du staff, les commandes sensibles de {@code staffCommands} quel que soit leur
 * auteur, et la console (ou RCON). Les blocs de commande ne sont pas journalisés. Une commande que son auteur n'a pas
 * le droit de voir n'est pas reconnue par Brigadier, donc pas journalisée.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class CommandCapture {

    private CommandCapture() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCommand(CommandEvent e) {
        ParseResults<CommandSourceStack> parse = e.getParseResults();
        List<ParsedCommandNode<CommandSourceStack>> nodes = parse.getContext().getNodes();
        if (e.getException() != null || nodes.isEmpty()) {
            return;
        }
        CommandSourceStack source = parse.getContext().getSource();
        ActionLogService.get(source.getServer()).ifPresent(log -> {
            long start = System.nanoTime();
            Entity entity = source.getEntity();
            Actors.Actor actor = null;
            if (entity instanceof ServerPlayer p) {
                if (Guard.realPlayer(p)
                        && (ActionLogConfig.LOG_ALL_COMMANDS_OF_STAFF.get() && Perms.isStaff(p)
                        || ActionLogConfig.STAFF_COMMANDS.get().contains(nodes.get(0).getNode().getName()))) {
                    actor = Actors.of(p);
                }
            } else if (entity == null && ("Server".equals(source.getTextName()) || "Rcon".equals(source.getTextName()))) {
                actor = new Actors.Actor(null, "#console", false);
            }
            if (actor != null) {
                String command = parse.getReader().getString();
                BlockPos at = BlockPos.containing(source.getPosition());
                log.record(source.getLevel().dimension(), new ActionRecord(System.currentTimeMillis(),
                        ActionType.STAFF_COMMAND, at.getX(), at.getY(), at.getZ(), actor.id(), actor.name(),
                        command.startsWith("/") ? command.substring(1) : command, 1, ""));
            }
            log.metrics().add(System.nanoTime() - start);
        });
    }
}
