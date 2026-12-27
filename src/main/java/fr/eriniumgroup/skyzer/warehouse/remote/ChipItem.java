package fr.eriniumgroup.skyzer.warehouse.remote;

import fr.eriniumgroup.skyzer.core.text.Texts;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Puce d'Entrepôt (S9.2). Seul son identifiant compte ; le nom et la couleur écrits dessus ne servent qu'à la reconnaître,
 * le serveur garde les vrais.
 */
public final class ChipItem extends Item {

    private static final String ID = "Link", NAME = "Label", COLOR = "Tint";

    public ChipItem(Properties p) {
        super(p);
    }

    /** {@code null} pour une puce vierge. */
    @Nullable
    public static UUID id(ItemStack s) {
        return s.getItem() instanceof ChipItem && s.hasTag() && s.getTag().hasUUID(ID) ? s.getTag().getUUID(ID) : null;
    }

    public static void write(ItemStack s, Link l) {
        s.getOrCreateTag().putUUID(ID, l.id());
        s.getOrCreateTag().putString(NAME, l.name());
        s.getOrCreateTag().putInt(COLOR, l.rgb());
    }

    /** Couleur du bord : gris pour une puce vierge. */
    public static int tint(ItemStack s) {
        return id(s) == null ? 0x64748B : s.getTag().getInt(COLOR);
    }

    @Override
    public Component getName(ItemStack s) {
        String name = id(s) == null ? "" : s.getTag().getString(NAME);
        return name.isEmpty() ? super.getName(s) : Component.literal(name);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Texts.tr(id(s) == null ? "warehouse.chip.blank" : "warehouse.chip.linked").withStyle(ChatFormatting.GRAY));
    }
}
