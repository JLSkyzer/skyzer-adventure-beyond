package fr.eriniumgroup.skyzer.essentials.inspect;

import fr.eriniumgroup.skyzer.contracts.profile.AvatarJson;
import com.mojang.brigadier.CommandDispatcher;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.EssentialsPermissions;
import fr.eriniumgroup.skyzer.essentials.player.PlayerLookup;
import fr.eriniumgroup.skyzer.essentials.player.PlayerRecords;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;

/** {@code /ecsee /vanish /spyprivate /god /fly /heal /feed} (l'inventaire /invsee est un écran hybride). */
public final class InspectCommands {

    private InspectCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("ecsee").requires(Perms.command("ecsee", false))
                .then(anyone().executes(InspectCommands::ecsee)));
        d.register(Commands.literal("invsee").requires(Perms.command("invsee", false))
                .then(anyone().executes(InspectCommands::invsee)));
        d.register(Commands.literal("vanish").requires(Perms.command("vanish", false)).executes(InspectCommands::vanish));
        d.register(Commands.literal("spyprivate").requires(Perms.command("spyprivate", false)).executes(InspectCommands::spy));
        d.register(Commands.literal("god").requires(Perms.command("god", false)).executes(c -> flag(c, FlagsData.Flag.GOD)));
        d.register(Commands.literal("fly").requires(Perms.command("fly", false)).executes(c -> flag(c, FlagsData.Flag.FLY)));
        d.register(Commands.literal("heal").requires(Perms.command("heal", false)).executes(c -> heal(c, c.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player()).executes(c -> heal(c, EntityArgument.getPlayer(c, "player")))));
        d.register(Commands.literal("feed").requires(Perms.command("feed", false)).executes(c -> feed(c, c.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player()).executes(c -> feed(c, EntityArgument.getPlayer(c, "player")))));
    }

    /** Un joueur en ligne, ou un pseudo connu du serveur. */
    private static RequiredArgumentBuilder<CommandSourceStack, String> anyone() {
        return Commands.argument("player", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(c.getSource().getOnlinePlayerNames(), b));
    }

    /** Le sac d'un absent, ou vide avec un message. */
    private static Optional<OfflineBag> absent(CommandContext<CommandSourceStack> c, String name) {
        var server = c.getSource().getServer();
        Optional<OfflineBag> bag = PlayerLookup.resolve(server, name).flatMap(p -> OfflineBag.read(server, p.getId()));
        if (bag.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("essentials.util.unknown", name));
        }
        return bag;
    }

    /** Coffre de l'End d'un autre joueur ; sans {@code ecsee.modify} ou s'il est absent, les cases du coffre refusent prise et dépôt. */
    private static int ecsee(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer staff = c.getSource().getPlayerOrException();
        String name = StringArgumentType.getString(c, "player");
        ServerPlayer target = staff.server.getPlayerList().getPlayerByName(name);
        Container chest;
        if (target != null) {
            chest = target.getEnderChestInventory();
        } else {
            Optional<OfflineBag> bag = absent(c, name);
            if (bag.isEmpty()) {
                return 0;
            }
            chest = bag.get().ender();
        }
        boolean modify = target != null && Perms.get(staff, EssentialsPermissions.ECSEE_MODIFY);
        staff.openMenu(new SimpleMenuProvider((id, inv, pl) -> new ReadOnlyChestMenu(id, inv, chest, target, modify),
                Component.translatable("skyzer_beyond.essentials.ecsee.title", target != null ? target.getGameProfile().getName() : name)));
        return 1;
    }

    /** Menu de coffre sur le coffre de l'End de la cible. */
    public static final class ReadOnlyChestMenu extends ChestMenu {
        private final boolean modify;
        @Nullable private final ServerPlayer target;

        public ReadOnlyChestMenu(int id, Inventory inv, Container chest, @Nullable ServerPlayer target, boolean modify) {
            super(net.minecraft.world.inventory.MenuType.GENERIC_9x3, id, inv, chest, 3);
            this.modify = modify;
            this.target = target;
        }

        @Override
        public void clicked(int slot, int button, ClickType type, Player player) {
            if (!modify && (slot < 27 && slot >= 0 || type == ClickType.QUICK_MOVE || type == ClickType.QUICK_CRAFT || type == ClickType.PICKUP_ALL || type == ClickType.SWAP)) {
                return;
            }
            super.clicked(slot, button, type, player);
        }

        @Override
        public ItemStack quickMoveStack(Player p, int index) {
            return modify ? super.quickMoveStack(p, index) : ItemStack.EMPTY;
        }

        @Override
        public boolean stillValid(Player p) {
            return target == null || !target.hasDisconnected();
        }
    }

    private static int invsee(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer staff = c.getSource().getPlayerOrException();
        String typed = StringArgumentType.getString(c, "player");
        ServerPlayer target = staff.server.getPlayerList().getPlayerByName(typed);
        if (staff == target) {
            c.getSource().sendFailure(Texts.tr("essentials.invsee.self"));
            return 0;
        }
        OfflineBag bag = target == null ? absent(c, typed).orElse(null) : null;
        if (target == null && bag == null) {
            return 0;
        }
        var profile = target != null ? target.getGameProfile() : PlayerLookup.resolve(staff.server, typed).orElseThrow();
        boolean modify = target != null && Perms.get(staff, EssentialsPermissions.INVSEE_MODIFY);
        JsonObject init = new JsonObject();
        init.addProperty("name", profile.getName());
        init.addProperty("health", target != null ? Math.round(target.getHealth()) : bag.health());
        init.addProperty("food", target != null ? target.getFoodData().getFoodLevel() : bag.food());
        init.addProperty("modify", modify);
        init.addProperty("absent", target == null);
        JsonArray worn = new JsonArray();
        (target != null ? OfflineBag.worn(target) : bag.worn()).forEach(i -> worn.add(WebJson.item(i)));
        init.add("worn", worn);
        init.add("avatar", AvatarJson.of(staff.server, profile.getId()));
        Container box = target != null ? target.getInventory() : bag.inventory();
        WebNet.openMenu(staff, new SimpleMenuProvider((id, inv, pl) -> new InvseeMenu(id, inv, target, box, modify),
                Component.literal(profile.getName())), buf -> buf.writeBoolean(modify), "invsee", init, null);
        return 1;
    }

    private static int vanish(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        boolean now = FlagsData.get(p.server).toggle(FlagsData.Flag.VANISH, p.getUUID());
        PlayerRecords.get(p.server).seenNow(p.getUUID());
        show(p, !now);
        c.getSource().sendSuccess(() -> Texts.tr(now ? "essentials.inspect.vanish_on" : "essentials.inspect.vanish_off"), false);
        return 1;
    }

    /** Annonce l'arrivée ou le départ apparent d'un joueur devenu visible ou invisible. */
    static void show(ServerPlayer p, boolean visible) {
        boolean now = !visible;
        Component fake = Component.translatable(now ? "multiplayer.player.left" : "multiplayer.player.joined", p.getDisplayName()).withStyle(ChatFormatting.YELLOW);
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
            if (o == p || InspectEvents.canSeeHidden(o)) {
                continue;
            }
            if (now) {
                o.connection.send(new ClientboundPlayerInfoRemovePacket(List.of(p.getUUID())));
            } else {
                o.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(p)));
            }
            o.sendSystemMessage(fake);
        }
    }

    private static int spy(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        boolean now = FlagsData.get(p.server).toggle(FlagsData.Flag.SPY, p.getUUID());
        c.getSource().sendSuccess(() -> Texts.tr(now ? "essentials.inspect.spy_on" : "essentials.inspect.spy_off"), true);
        return 1;
    }

    private static int flag(CommandContext<CommandSourceStack> c, FlagsData.Flag f) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        boolean now = FlagsData.get(p.server).toggle(f, p.getUUID());
        if (f == FlagsData.Flag.GOD) {
            p.getAbilities().invulnerable = now || p.isCreative() || p.isSpectator();
        } else if (!p.isCreative() && !p.isSpectator()) {
            p.getAbilities().mayfly = now;
            if (!now) {
                p.getAbilities().flying = false;
            }
        }
        p.onUpdateAbilities();
        c.getSource().sendSuccess(() -> Texts.tr((f == FlagsData.Flag.GOD ? "essentials.inspect.god_" : "essentials.inspect.fly_") + (now ? "on" : "off")), false);
        return 1;
    }

    private static int heal(CommandContext<CommandSourceStack> c, ServerPlayer t) {
        t.setHealth(t.getMaxHealth());
        t.clearFire();
        t.getFoodData().setFoodLevel(20);
        t.getFoodData().setSaturation(20f);
        for (MobEffectInstance e : List.copyOf(t.getActiveEffects())) {
            if (e.getEffect().getCategory() == MobEffectCategory.HARMFUL) {
                t.removeEffect(e.getEffect());
            }
        }
        c.getSource().sendSuccess(() -> Texts.tr("essentials.inspect.healed", t.getGameProfile().getName()), false);
        return 1;
    }

    private static int feed(CommandContext<CommandSourceStack> c, ServerPlayer t) {
        t.getFoodData().setFoodLevel(20);
        t.getFoodData().setSaturation(20f);
        c.getSource().sendSuccess(() -> Texts.tr("essentials.inspect.fed", t.getGameProfile().getName()), false);
        return 1;
    }

    @SuppressWarnings("unused")
    private static void unused(Slot s, BiPredicate<Integer, Integer> b) {}
}
