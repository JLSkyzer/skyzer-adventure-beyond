package fr.eriniumgroup.skyzer.essentials.teleport;

import com.mojang.brigadier.CommandDispatcher;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.player.PlayerRecords;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** {@code /back} : dernier lieu quitté par une téléportation du mod, ou lieu de la dernière mort. */
public final class BackCommand {

    private BackCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("back").requires(Perms.command("back", true)).executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            var rec = PlayerRecords.get(p.server).byId(p.getUUID());
            if (rec.isEmpty() || rec.get().backPos() == null) {
                c.getSource().sendFailure(Texts.tr("essentials.back.none"));
                return 0;
            }
            var r = rec.get();
            var pos = r.backPos().pos();
            TeleportTarget t = new TeleportTarget(r.backPos().dimension(), new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5), r.backYaw(), r.backPitch());
            return TeleportService.start(p, t, "back", true) ? 1 : 0;
        }));
    }
}
