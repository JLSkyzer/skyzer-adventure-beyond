package fr.eriniumgroup.skyzer.messenger.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.messenger.MessengerContent;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.world.ForgeChunkManager;

/** {@code /skz messenger chunks} (nœud {@code skyzer_beyond.command.skz.messenger}) : relevé des chunks forcés (critère 13). */
public final class MessengerCommands {

    private MessengerCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(SkzRoot.literal().then(Commands.literal("messenger").requires(Perms.command("skz.messenger", false))
                .then(Commands.literal("chunks").executes(MessengerCommands::chunks))));
        d.register(SkzRoot.literal().then(Commands.literal("terminal").requires(Perms.command("skz.terminal", false))
                .then(Commands.literal("public").executes(MessengerCommands::givePublicTerminal))));
    }

    /** Donne au staff un terminal de commande « public » : sans propriétaire ni tampon, livraison au Relais postal. */
    private static int givePublicTerminal(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        net.minecraft.server.level.ServerPlayer p = c.getSource().getPlayerOrException();
        net.minecraft.world.item.ItemStack st = new net.minecraft.world.item.ItemStack(MessengerContent.ORDER_TERMINAL_ITEM.get());
        net.minecraft.nbt.CompoundTag be = new net.minecraft.nbt.CompoundTag();
        be.putBoolean("Public", true);
        st.getOrCreateTag().put("BlockEntityTag", be);
        if (!p.getInventory().add(st)) {
            p.drop(st, false);
        }
        c.getSource().sendSuccess(() -> Texts.tr("messenger.terminal.public_given"), false);
        return 1;
    }

    /** Lecture seule : ne charge aucun chunk. Aucun chunk forcé, par vanilla ou par un ticket Forge, dans aucune dimension. */
    private static int chunks(CommandContext<CommandSourceStack> c) {
        MinecraftServer server = c.getSource().getServer();
        int flights = MessengerService.get(server).flightCount();
        int concerned = 0;
        for (ServerLevel level : server.getAllLevels()) {
            int vanilla = level.getForcedChunks().size();
            boolean forge = ForgeChunkManager.hasForcedChunks(level);
            SkyzerBeyond.LOGGER.debug("[skyzer_beyond] chunks forcés dans {} : vanilla {}, tickets Forge {}",
                    level.dimension().location(), vanilla, forge);
            if (vanilla > 0 || forge) {
                concerned++;
                c.getSource().sendSuccess(() -> Texts.tr("messenger.chunks.forced", level.dimension().location().toString(),
                        vanilla, Texts.tr(forge ? "messenger.chunks.yes" : "messenger.chunks.no")), false);
            }
        }
        if (concerned == 0) {
            c.getSource().sendSuccess(() -> Texts.tr("messenger.chunks.none", flights), false);
        }
        return concerned;
    }
}
