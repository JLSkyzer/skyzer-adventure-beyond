package fr.eriniumgroup.skyzer.relic;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

import java.util.List;

/** Relique portée dans un des trois emplacements {@code relic} ; une même relique une seule fois. */
public class RelicItem extends Item implements ICurioItem {

    private static final String SLOT = "relic";
    private static final int NIGHT_VISION_TICKS = 260;

    private final RelicType type;

    public RelicItem(RelicType type) {
        super(new Properties().stacksTo(1).rarity(type == RelicType.ECHO_CROWN ? Rarity.EPIC : Rarity.RARE).fireResistant());
        this.type = type;
    }

    public RelicType type() {
        return type;
    }

    /** Réglage actif et relique équipée. */
    public static boolean active(LivingEntity entity, RelicType type) {
        return RelicConfig.enabled(type) && CuriosApi.getCuriosInventory(entity)
                .map(h -> h.isEquipped(RelicContent.item(type))).orElse(false);
    }

    @Override
    public boolean canEquip(SlotContext context, ItemStack stack) {
        return SLOT.equals(context.identifier()) && CuriosApi.getCuriosInventory(context.entity())
                .map(h -> h.findCurios(this).stream().noneMatch(r -> SLOT.equals(r.slotContext().identifier())
                        && r.slotContext().index() != context.index()))
                .orElse(true);
    }

    @Override
    public void curioTick(SlotContext context, ItemStack stack) {
        LivingEntity entity = context.entity();
        if (entity.level().isClientSide || entity.tickCount % 20 != 0 || !RelicConfig.enabled(type)) {
            return;
        }
        if (type == RelicType.SEVE_LENS) {
            MobEffectInstance current = entity.getEffect(MobEffects.NIGHT_VISION);
            // sous 200 ticks l'écran clignote : renouvelée avant
            if (current == null || current.getDuration() < NIGHT_VISION_TICKS - 20) {
                entity.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, NIGHT_VISION_TICKS, 0, true, false, true));
            }
        } else if (type == RelicType.SAP_TALISMAN && entity.tickCount % 100 == 0 && RelicEffects.untouched(entity)) {
            entity.heal((float) RelicConfig.value(type, "heal"));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        String key = "item.skyzer_beyond." + type.id() + ".effect";
        Object[] args = new Object[type.defs().length];
        for (int i = 0; i < args.length; i++) {
            args[i] = number(type.defs()[i].name(), RelicConfig.value(type, type.defs()[i].name()));
        }
        lines.add(Component.translatable(key, args).withStyle(ChatFormatting.GRAY));
        if (!RelicConfig.enabled(type)) {
            lines.add(Component.translatable("skyzer_beyond.relic.disabled").withStyle(ChatFormatting.RED));
        }
    }

    /** Les parts et bonus relatifs s'affichent en pour cent. */
    private String number(String name, double v) {
        boolean percent = name.equals("share") || name.equals("resistance") || name.equals("factor")
                || name.equals("bonus");
        double shown = percent ? v * 100 : v;
        return shown == Math.rint(shown) ? Long.toString((long) shown) : String.format(java.util.Locale.ROOT, "%.1f", shown);
    }
}
