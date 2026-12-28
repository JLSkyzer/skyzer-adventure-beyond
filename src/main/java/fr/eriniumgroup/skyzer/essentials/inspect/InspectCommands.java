package fr.eriniumgroup.skyzer.essentials.inspect;

import fr.eriniumgroup.skyzer.contracts.profile.AvatarJson;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.EssentialsPermissions;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.BiPredicate;

/** {@code /ecsee /vanish /god /fly /heal /feed} (l'inventaire /invsee est un écran hybride). */
public final class InspectCommands {

    private InspectCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("ecsee").requires(Perms.command("ecsee", false))
                .then(Commands.argument("player", EntityArgument.player()).executes(InspectCommands::ecsee)));
        d.register(Commands.literal("invsee").requires(Perms.command("invsee", false))
                .then(Commands.argument("player", EntityArgument.player()).executes(InspectCommands::invsee)));
        d.register(Commands.literal("vanish").requires(Perms.command("vanish", false)).executes(InspectCommands::vanish));
        d.register(Commands.literal("god").requires(Perms.command("god", false)).executes(c -> flag(c, FlagsData.Flag.GOD)));
        d.register(Commands.literal("fly").requires(Perms.command("fly", false)).executes(c -> flag(c, FlagsData.Flag.FLY)));
        d.register(Commands.literal("heal").requires(Perms.command("heal", false)).executes(c -> heal(c, c.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player()).executes(c -> heal(c, EntityArgument.getPlayer(c, "player")))));
        d.register(Commands.literal("feed").requires(Perms.command("feed", false)).executes(c -> feed(c, c.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player()).executes(c -> feed(c, EntityArgument.getPlayer(c, "player")))));
    }

    /** Coffre de l'End d'un autre joueur ; sans {@code ecsee.modify}, les cases du coffre refusent prise et dépôt. */
    private static int ecsee(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer staff = c.getSource().getPlayerOrException(), target = EntityArgument.getPlayer(c, "player");
        boolean modify = Perms.get(staff, EssentialsPermissions.ECSEE_MODIFY);
        MenuProvider mp = new SimpleMenuProvider((id, inv, pl) -> new ReadOnlyChestMenu(id, inv, target, modify),
                Component.translatable("skyzer_beyond.essentials.ecsee.title", target.getGameProfile().getName()));
        staff.openMenu(mp);
        return 1;
    }

    /** Menu de coffre sur le coffre de l'End de la cible. */
    public static final class ReadOnlyChestMenu extends ChestMenu {
        private final boolean modify;
        private final ServerPlayer target;

        public ReadOnlyChestMenu(int id, Inventory inv, ServerPlayer target, boolean modify) {
            super(net.minecraft.world.inventory.MenuType.GENERIC_9x3, id, inv, target.getEnderChestInventory(), 3);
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
            return !target.hasDisconnected();
        }
    }

    private static int invsee(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer staff = c.getSource().getPlayerOrException(), target = EntityArgument.getPlayer(c, "player");
        if (staff == target) {
            c.getSource().sendFailure(Texts.tr("essentials.invsee.self"));
            return 0;
        }
        boolean modify = Perms.get(staff, EssentialsPermissions.INVSEE_MODIFY);
        com.google.gson.JsonObject init = new com.google.gson.JsonObject();
        init.addProperty("name", target.getGameProfile().getName());
        init.addProperty("health", Math.round(target.getHealth()));
        init.addProperty("food", target.getFoodData().getFoodLevel());
        init.addProperty("modify", modify);
        init.add("avatar", AvatarJson.of(staff.server, target.getUUID()));
        fr.eriniumgroup.skyzer.web.WebNet.openMenu(staff, new SimpleMenuProvider((id, inv, pl) -> new InvseeMenu(id, inv, target, modify),
                Component.literal(target.getGameProfile().getName())), buf -> buf.writeBoolean(modify), "invsee", init, null);
        return 1;
    }

    private static int vanish(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        boolean now = FlagsData.get(p.server).toggle(FlagsData.Flag.VANISH, p.getUUID());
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
        c.getSource().sendSuccess(() -> Texts.tr(now ? "essentials.inspect.vanish_on" : "essentials.inspect.vanish_off"), false);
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
