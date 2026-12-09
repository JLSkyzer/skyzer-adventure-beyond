package fr.eriniumgroup.skyzer.essentials.rtp;

import com.mojang.brigadier.CommandDispatcher;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.EssentialsConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

public final class RtpCommand {

    private RtpCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("rtp").requires(Perms.command("rtp", true)).executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            if (!Guard.realPlayer(p)) {
                return 0;
            }
            if (!EssentialsConfig.RTP_DIMENSIONS.get().contains(p.level().dimension().location().toString())) {
                c.getSource().sendFailure(Texts.tr("essentials.rtp.dimension"));
                return 0;
            }
            RtpService.run(p);
            return 1;
        }));
    }
}
