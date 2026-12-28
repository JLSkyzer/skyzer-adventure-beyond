package fr.eriniumgroup.skyzer.essentials.transfer;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.persistence.AtomicFiles;
import fr.eriniumgroup.skyzer.core.persistence.WorldPaths;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.player.PlayerLookup;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * {@code /skz transfer <ancien> <nouveau>}, à la console : tout ce que possède l'ancien pseudo passe au nouveau au prochain
 * démarrage, avant que quoi que ce soit ne soit lu. {@code /skz transfer cancel} vide la liste.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class TransferCommands {

    private static final String FILE = "transfers.json";

    private TransferCommands() {}

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(SkzRoot.literal().then(Commands.literal("transfer").requires(s -> s.getEntity() == null && s.hasPermission(4))
                .then(Commands.literal("cancel").executes(TransferCommands::cancel))
                .then(Commands.argument("old", StringArgumentType.word()).then(Commands.argument("new", StringArgumentType.word()).executes(TransferCommands::plan)))));
    }

    private static int plan(CommandContext<CommandSourceStack> c) {
        MinecraftServer server = c.getSource().getServer();
        String from = StringArgumentType.getString(c, "old"), to = StringArgumentType.getString(c, "new");
        var old = PlayerLookup.resolve(server, from);
        if (old.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("essentials.util.unknown", from));
            return 0;
        }
        // le nouveau pseudo peut n'être jamais venu
        UUID next = PlayerLookup.resolve(server, to).map(GameProfile::getId).orElseGet(() -> UUIDUtil.createOfflinePlayerUUID(to));
        if (next.equals(old.get().getId()) || !to.matches("[A-Za-z0-9_]{3,16}")) {
            c.getSource().sendFailure(Texts.tr("essentials.transfer.bad_name", to));
            return 0;
        }
        try {
            Path file = file(server);
            JsonArray list = Files.isRegularFile(file) ? JsonParser.parseString(Files.readString(file)).getAsJsonArray() : new JsonArray();
            JsonObject o = new JsonObject();
            o.addProperty("old", old.get().getId().toString());
            o.addProperty("new", next.toString());
            o.addProperty("names", old.get().getName() + " > " + to);
            list.add(o);
            AtomicFiles.write(file, list.toString());
        } catch (IOException | RuntimeException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] could not plan a transfer", e);
            c.getSource().sendFailure(Texts.tr("essentials.transfer.failed"));
            return 0;
        }
        c.getSource().sendSuccess(() -> Texts.tr("essentials.transfer.planned", old.get().getName(), to), true);
        return 1;
    }

    private static int cancel(CommandContext<CommandSourceStack> c) {
        try {
            Files.deleteIfExists(file(c.getSource().getServer()));
        } catch (IOException e) {
            c.getSource().sendFailure(Texts.tr("essentials.transfer.failed"));
            return 0;
        }
        c.getSource().sendSuccess(() -> Texts.tr("essentials.transfer.cancelled"), true);
        return 1;
    }

    private static Path file(MinecraftServer server) {
        return WorldPaths.root(server).resolve(FILE);
    }

    /** Avant Erinium, le Sceau et le chargement du monde. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAboutToStart(ServerAboutToStartEvent e) {
        Path file = file(e.getServer());
        if (!Files.isRegularFile(file)) {
            return;
        }
        Path world = e.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        String stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss").format(LocalDateTime.now());
        try {
            int n = 0;
            for (JsonElement x : JsonParser.parseString(Files.readString(file)).getAsJsonArray()) {
                JsonObject o = x.getAsJsonObject();
                Path backup = WorldPaths.root(e.getServer()).toAbsolutePath().normalize().resolve("transfers").resolve(stamp + "_" + ++n);
                int files = WorldTransfer.run(world, UUID.fromString(o.get("old").getAsString()), UUID.fromString(o.get("new").getAsString()), backup);
                SkyzerBeyond.LOGGER.info("[skyzer_beyond] player transfer done: {} ({} files, backup in {})", o.get("names").getAsString(), files, backup);
            }
            Files.delete(file);
        } catch (IOException | RuntimeException ex) {
            // jamais rejoué tout seul : un échange à moitié fait se corrige avec la copie, pas en recommençant
            try {
                Files.move(file, file.resolveSibling(FILE + ".failed-" + stamp));
            } catch (IOException io) {
                ex.addSuppressed(io);
            }
            throw new IllegalStateException("player transfer failed, server not started: restore the files in skyzer_beyond/transfers", ex);
        }
    }
}
