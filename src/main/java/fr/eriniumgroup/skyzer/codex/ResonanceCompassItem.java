package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;

/** La Boussole de résonance (§14 ter) : NBT {@code Target} et {@code Filter} ; jamais de coordonnées dans le chat. */
public final class ResonanceCompassItem extends Item {

    public static final String TARGET = "Target";
    public static final String FILTER = "Filter";

    public ResonanceCompassItem(Properties properties) {
        super(properties);
    }

    @Nullable
    public static GlobalPos target(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TARGET, Tag.TAG_COMPOUND)) {
            return null;
        }
        CompoundTag t = tag.getCompound(TARGET);
        ResourceLocation dimension = ResourceLocation.tryParse(t.getString("dimension"));
        return dimension == null ? null : GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dimension),
                BlockPos.of(t.getLong("pos")));
    }

    private static List<String> filters() {
        List<String> list = ResonanceCompass.locator().map(ResonanceLocator::filters).orElse(List.of("all"));
        return list.isEmpty() ? List.of("all") : list;
    }

    private static String filter(ItemStack stack) {
        String f = stack.getTag() == null ? "" : stack.getTag().getString(FILTER);
        List<String> all = filters();
        return all.contains(f) ? f : all.get(0);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp && Guard.realPlayer(sp)) {
            if (sp.isShiftKeyDown()) {
                cycle(sp, stack);
            } else if (!sp.getCooldowns().isOnCooldown(this)) {
                sp.getCooldowns().addCooldown(this, CodexConfig.get(CodexConfig.COMPASS_COOLDOWN_TICKS, 100));
                search(sp, stack);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static void cycle(ServerPlayer p, ItemStack stack) {
        List<String> all = filters();
        String next = all.get((all.indexOf(filter(stack)) + 1) % all.size());
        stack.getOrCreateTag().putString(FILTER, next);
        stack.getOrCreateTag().remove(TARGET);
        p.sendSystemMessage(Texts.tr("codex.compass.filter", Texts.tr("codex.compass.filter." + next)));
    }

    private static void search(ServerPlayer p, ItemStack stack) {
        Optional<ResonanceLocator> locator = ResonanceCompass.locator();
        if (locator.isEmpty()) {
            answer(p, stack, Optional.empty());
            return;
        }
        boolean[] answered = {false};
        try {
            locator.get().locate(p, stack, filter(stack), found -> {
                answered[0] = true;
                // partie entre-temps, ou plus sur elle : la réponse se perd
                if (!p.hasDisconnected() && p.getInventory().contains(stack)) {
                    answer(p, stack, found);
                }
            });
        } catch (RuntimeException e) {
            SkyzerBeyond.LOGGER.error("[Codex] resonance search failed", e);
            answer(p, stack, Optional.empty());
            return;
        }
        if (!answered[0]) {
            p.displayClientMessage(Texts.tr("codex.compass.listening"), true);
        }
    }

    private static void answer(ServerPlayer p, ItemStack stack, Optional<GlobalPos> found) {
        if (found.isEmpty()) {
            stack.getOrCreateTag().remove(TARGET);
            p.sendSystemMessage(Texts.tr("codex.compass.silent"));
            return;
        }
        GlobalPos pos = found.get();
        CompoundTag t = new CompoundTag();
        t.putString("dimension", pos.dimension().location().toString());
        t.putLong("pos", pos.pos().asLong());
        stack.getOrCreateTag().put(TARGET, t);
        // distance horizontale à la centaine, au moins 100 : jamais la position exacte
        double dx = pos.pos().getX() - p.getX();
        double dz = pos.pos().getZ() - p.getZ();
        long rounded = Math.max(100, Math.round(Math.sqrt(dx * dx + dz * dz) / 100) * 100);
        p.sendSystemMessage(Texts.tr("codex.compass.found", rounded));
        ResonanceCompass.locator().flatMap(l -> l.describe(p, pos)).ifPresent(p::sendSystemMessage);
    }
}
