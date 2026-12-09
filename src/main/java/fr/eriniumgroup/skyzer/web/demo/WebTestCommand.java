package fr.eriniumgroup.skyzer.web.demo;

import com.mojang.brigadier.arguments.StringArgumentType;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSetup;
import fr.eriniumgroup.skyzer.web.packet.S2CWebOpen;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** {@code /skz webtest [name <texte>|unavailable]} : démonstration du socle web, réservée au staff. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class WebTestCommand {

    private WebTestCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(SkzRoot.literal().then(Commands.literal("webtest")
                .requires(Perms.command("skz.webtest", false))
                .executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    WebNet.open(p, WebTestContent.SCREEN, WebTestContent.state(p.getUUID()), null);
                    return 1;
                })
                .then(Commands.literal("name").then(Commands.argument("texte", StringArgumentType.greedyString()).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    WebTestContent.setHostile(p.getUUID(), StringArgumentType.getString(c, "texte"));
                    WebNet.open(p, WebTestContent.SCREEN, WebTestContent.state(p.getUUID()), null);
                    return 1;
                })))
                .then(Commands.literal("hybrid").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    WebNet.openMenu(p, new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new WebTestMenu(id, inv),
                            net.minecraft.network.chat.Component.translatable("container.skyzer_beyond.webtest")),
                            WebTestMenu::encode, "webtest_hybrid", new com.google.gson.JsonObject(), null);
                    return 1;
                }))
                .then(Commands.literal("unavailable").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    WebSetup.PACKETS.send(p, new S2CWebOpen("webtest_unavailable", "{}", null));
                    return 1;
                }))));
    }
}
