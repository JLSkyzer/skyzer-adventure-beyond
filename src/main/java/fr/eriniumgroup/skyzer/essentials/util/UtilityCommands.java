package fr.eriniumgroup.skyzer.essentials.util;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Formats;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.EssentialsPermissions;
import fr.eriniumgroup.skyzer.essentials.player.PlayerLookup;
import fr.eriniumgroup.skyzer.essentials.player.PlayerRecord;
import fr.eriniumgroup.skyzer.essentials.player.PlayerRecords;
import fr.eriniumgroup.skyzer.sceau.SceauState;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.network.NetworkHooks;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** {@code /hat /craft /enderchest /near /seen /alts /playtime} (la corbeille est un écran hybride : {@code TrashMenu}). */
public final class UtilityCommands {

    private UtilityCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("hat").requires(Perms.command("hat", true)).executes(UtilityCommands::hat));
        d.register(Commands.literal("craft").requires(Perms.command("craft", true)).executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            NetworkHooks.openScreen(p, new SimpleMenuProvider((id, inv, pl) -> new PortableCraftingMenu(id, inv,
                    ContainerLevelAccess.create(p.level(), p.blockPosition())), Component.translatable("container.crafting")));
            return 1;
        }));
        d.register(Commands.literal("enderchest").requires(Perms.command("enderchest", true)).executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            MenuProvider mp = new SimpleMenuProvider((id, inv, pl) -> ChestMenu.threeRows(id, inv, pl.getEnderChestInventory()),
                    Component.translatable("container.enderchest"));
            p.openMenu(mp);
            return 1;
        }));
        d.register(Commands.literal("trash").requires(Perms.command("trash", true)).executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            fr.eriniumgroup.skyzer.web.WebNet.openMenu(p, new SimpleMenuProvider((id, inv, pl) -> new TrashMenu(id, inv),
                    Component.translatable("skyzer_beyond.essentials.trash.title")), buf -> { }, "trash", new com.google.gson.JsonObject(), null);
            return 1;
        }));
        d.register(Commands.literal("near").requires(Perms.command("near", true)).executes(UtilityCommands::near));
        d.register(Commands.literal("seen").requires(Perms.command("seen", true))
                .then(Commands.argument("player", StringArgumentType.word()).executes(UtilityCommands::seen)));
        d.register(Commands.literal("alts").requires(Perms.command("alts", false))
                .then(Commands.argument("player", StringArgumentType.word()).executes(UtilityCommands::alts)));
        d.register(Commands.literal("playtime").requires(Perms.command("playtime", true))
                .executes(c -> playtime(c, c.getSource().getPlayerOrException().getGameProfile().getName()))
                .then(Commands.argument("player", StringArgumentType.word()).executes(c -> playtime(c, StringArgumentType.getString(c, "player")))));
    }

    private static int hat(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        ItemStack head = p.getItemBySlot(EquipmentSlot.HEAD), hand = p.getMainHandItem();
        if (!head.isEmpty() && EnchantmentHelper.getItemEnchantmentLevel(Enchantments.BINDING_CURSE, head) > 0 && !p.isCreative()) {
            c.getSource().sendFailure(Texts.tr("essentials.util.hat_bound"));
            return 0;
        }
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, head.copy());
        p.setItemSlot(EquipmentSlot.HEAD, hand.copy());
        c.getSource().sendSuccess(() -> Texts.tr("essentials.util.hat"), false);
        return 1;
    }

    /** Joueurs proches de la même dimension, du plus proche au plus lointain. */
    public static List<ServerPlayer> nearby(ServerPlayer p, int radius, boolean seeHidden) {
        double r2 = (double) radius * radius;
        return p.server.getPlayerList().getPlayers().stream()
                .filter(o -> o != p && o.level() == p.level() && o.distanceToSqr(p) <= r2)
                .filter(o -> seeHidden || !fr.eriniumgroup.skyzer.essentials.util.Hidden.isHidden(o))
                .sorted(Comparator.comparingDouble(o -> o.distanceToSqr(p))).toList();
    }

    private static int near(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        int radius = Perms.get(p, EssentialsPermissions.NEAR_RADIUS);
        List<ServerPlayer> list = nearby(p, radius, Perms.isStaff(p) || Perms.get(p, EssentialsPermissions.VANISH_SEE));
        if (list.isEmpty()) {
            c.getSource().sendSuccess(() -> Texts.tr("essentials.util.near_none", radius), false);
            return 0;
        }
        StringBuilder sb = new StringBuilder();
        for (ServerPlayer o : list) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(o.getGameProfile().getName()).append(" (").append(Math.round(o.distanceTo(p))).append(" m)");
        }
        c.getSource().sendSuccess(() -> Texts.tr("essentials.util.near", radius, sb.toString()), false);
        return list.size();
    }

    /** Ce joueur, ou null s'il est caché à l'auteur de la commande. */
    @Nullable
    private static ServerPlayer visible(CommandContext<CommandSourceStack> c, @Nullable ServerPlayer target) {
        return target != null && Hidden.isHidden(target) && c.getSource().getEntity() instanceof ServerPlayer viewer && viewer != target
                && !fr.eriniumgroup.skyzer.essentials.inspect.InspectEvents.canSeeHidden(viewer) ? null : target;
    }

    /** Autres comptes venus de la même adresse. */
    private static int alts(CommandContext<CommandSourceStack> c) {
        String name = StringArgumentType.getString(c, "player");
        var server = c.getSource().getServer();
        PlayerRecords records = PlayerRecords.get(server);
        var rec = PlayerLookup.resolve(server, name).flatMap(p -> records.byId(p.getId()));
        if (rec.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("essentials.util.unknown", name));
            return 0;
        }
        Set<String> addresses = new HashSet<>(addresses(rec.get()));
        List<String> others = records.all().stream().filter(r -> !r.id().equals(rec.get().id()) && addresses(r).stream().anyMatch(addresses::contains))
                .map(r -> r.name()).sorted(String.CASE_INSENSITIVE_ORDER).toList();
        c.getSource().sendSuccess(() -> others.isEmpty() ? Texts.tr("essentials.util.no_alts", rec.get().name())
                : Texts.tr("essentials.util.alts", rec.get().name(), String.join(", ", others)), false);
        return others.size();
    }

    /** Dernière adresse du joueur, et celles de son compte (inscription, dernière connexion). */
    private static List<String> addresses(PlayerRecord r) {
        List<String> out = new ArrayList<>(List.of(r.lastIp()));
        if (SceauState.isOpen()) {
            SceauState.get().accounts().byName(r.name()).ifPresent(a -> out.addAll(List.of(a.registrationIp(), a.lastIp())));
        }
        out.removeIf(a -> a.isEmpty() || a.equals("?"));
        return out;
    }

    private static int seen(CommandContext<CommandSourceStack> c) {
        String name = StringArgumentType.getString(c, "player");
        var server = c.getSource().getServer();
        var profile = PlayerLookup.resolve(server, name);
        if (profile.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("essentials.util.unknown", name));
            return 0;
        }
        var rec = PlayerRecords.get(server).byId(profile.get().getId());
        boolean online = visible(c, server.getPlayerList().getPlayer(profile.get().getId())) != null;
        long now = System.currentTimeMillis();
        String pname = profile.get().getName();
        if (online) {
            c.getSource().sendSuccess(() -> Texts.tr("essentials.util.seen_online", pname), false);
        } else if (rec.isPresent()) {
            c.getSource().sendSuccess(() -> Texts.tr("essentials.util.seen_offline", pname, Formats.duration(now - rec.get().lastSeen())), false);
        }
        rec.ifPresent(r -> c.getSource().sendSuccess(() -> Texts.tr("essentials.util.first_join", pname, Formats.duration(now - r.firstJoin())), false));
        boolean allowIp = !(c.getSource().getEntity() instanceof ServerPlayer sp) || Perms.get(sp, EssentialsPermissions.SEEN_IP);
        if (allowIp && rec.isPresent() && !rec.get().lastIp().isEmpty()) {
            c.getSource().sendSuccess(() -> Texts.tr("essentials.util.ip", rec.get().lastIp()), false);
        }
        return 1;
    }

    private static int playtime(CommandContext<CommandSourceStack> c, String name) {
        var server = c.getSource().getServer();
        var profile = PlayerLookup.resolve(server, name);
        if (profile.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("essentials.util.unknown", name));
            return 0;
        }
        ServerPlayer online = visible(c, server.getPlayerList().getPlayer(profile.get().getId()));
        long ticks = online != null ? online.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME))
                : PlayerRecords.get(server).byId(profile.get().getId()).map(r -> r.playTicksAtLogout()).orElse(0L);
        String pname = profile.get().getName();
        c.getSource().sendSuccess(() -> Texts.tr("essentials.util.playtime", pname, Formats.duration(ticks * 50L)), false);
        return 1;
    }
}
