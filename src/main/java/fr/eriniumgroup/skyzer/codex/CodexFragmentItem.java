package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Optional;

/** Un fragment du Codex : NBT {@code Collection} et {@code Index} (à partir de 0). Clic droit : lecture. */
public final class CodexFragmentItem extends Item {

    public static final String COLLECTION = "Collection";
    public static final String INDEX = "Index";

    public record Ref(String collection, int index) {
    }

    public CodexFragmentItem(Properties properties) {
        super(properties);
    }

    public static Optional<Ref> ref(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(COLLECTION, Tag.TAG_STRING) || !tag.contains(INDEX, Tag.TAG_ANY_NUMERIC)) {
            return Optional.empty();
        }
        return Optional.of(new Ref(tag.getString(COLLECTION), tag.getInt(INDEX)));
    }

    @Override
    public Component getName(ItemStack stack) {
        Optional<Ref> ref = ref(stack);
        Optional<CodexIndex.Entry> entry = ref.flatMap(r -> CodexIndex.get(r.collection()));
        if (entry.isEmpty() || ref.get().index() < 0 || ref.get().index() >= entry.get().total()) {
            return super.getName(stack);
        }
        return Component.translatable("item.skyzer_beyond.codex_fragment.named", CodexText.of(entry.get().title()),
                ref.get().index() + 1, entry.get().total());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            if (!CodexConfig.enabled()) {
                sp.sendSystemMessage(Texts.tr("codex.disabled"));
            } else {
                CodexService.get(sp.server).read(sp, stack);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
