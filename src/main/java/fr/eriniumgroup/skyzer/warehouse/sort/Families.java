package fr.eriniumgroup.skyzer.warehouse.sort;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraftforge.common.Tags;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Famille d'un objet : ses étiquettes d'abord, puis ce qu'il est, puis le mod d'où il vient. */
public final class Families {

    private static final Set<String> MAGIC = Set.of("botania", "ars_nouveau", "bloodmagic", "forbidden_arcanus", "irons_spellbooks", "hexcasting", "occultism",
            "eidolon", "mahoutsukai", "naturesaura", "theurgy");
    private static final Set<String> MACHINES = Set.of("create", "mekanism", "mekanismgenerators", "mekanismtools", "immersiveengineering", "immersivepetroleum",
            "ad_astra", "thermal", "enderio", "industrialforegoing", "powah", "oc2r", "refinedstorage", "ae2", "computercraft", "pneumaticcraft", "createaddition");

    private static final List<TagKey<Item>> ORES = List.of(Tags.Items.ORES, Tags.Items.INGOTS, Tags.Items.NUGGETS, Tags.Items.GEMS, Tags.Items.DUSTS, Tags.Items.RAW_MATERIALS,
            Tags.Items.STORAGE_BLOCKS, tag("plates"), tag("rods"), tag("wires"), tag("gears"), ItemTags.COALS);
    private static final List<TagKey<Item>> NATURE = List.of(Tags.Items.SEEDS, Tags.Items.CROPS, ItemTags.SAPLINGS, ItemTags.FLOWERS, ItemTags.LEAVES, Tags.Items.DYES,
            Tags.Items.MUSHROOMS, Tags.Items.EGGS, Tags.Items.FEATHERS, Tags.Items.LEATHER, Tags.Items.STRING, Tags.Items.BONES, Tags.Items.SLIMEBALLS);
    private static final List<TagKey<Item>> BUILDING = List.of(ItemTags.LOGS, ItemTags.PLANKS, ItemTags.WOOL, Tags.Items.STONE, Tags.Items.COBBLESTONE, Tags.Items.SAND,
            Tags.Items.GRAVEL, Tags.Items.GLASS, Tags.Items.SANDSTONE);

    private static final Map<ItemKey, Family> SEEN = new HashMap<>();

    private Families() {}

    private static TagKey<Item> tag(String name) {
        return TagKey.create(Registries.ITEM, new ResourceLocation("forge", name));
    }

    /** Étiquettes rechargées. */
    public static void forget() {
        SEEN.clear();
    }

    /** Fil du serveur seulement. */
    public static Family of(ItemKey key) {
        if (SEEN.size() > 20_000) {
            SEEN.clear(); // des objets aux données toujours différentes
        }
        return SEEN.computeIfAbsent(key, k -> read(k.stack(1)));
    }

    private static boolean any(ItemStack s, List<TagKey<Item>> tags) {
        return tags.stream().anyMatch(s::is);
    }

    private static Family read(ItemStack s) {
        Item i = s.getItem();
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(i);
        String mod = id == null ? "" : id.getNamespace();
        if (i instanceof PotionItem || i instanceof EnchantedBookItem) {
            return Family.MAGIC;
        }
        if (i instanceof TieredItem || i instanceof SwordItem || i instanceof ArmorItem || i instanceof ProjectileWeaponItem || i instanceof ShieldItem
                || i instanceof ShearsItem || s.is(Tags.Items.TOOLS) || s.is(Tags.Items.ARMORS) || s.is(ItemTags.ARROWS)) {
            return Family.TOOLS;
        }
        if (i.isEdible()) {
            return Family.FOOD;
        }
        if (any(s, ORES)) {
            return Family.ORES;
        }
        if (any(s, NATURE) || i instanceof BoneMealItem) {
            return Family.NATURE;
        }
        if (any(s, BUILDING)) {
            return Family.BUILDING;
        }
        if (MAGIC.contains(mod)) {
            return Family.MAGIC;
        }
        if (MACHINES.contains(mod)) {
            return Family.MACHINES;
        }
        if (i instanceof BlockItem b) {
            if (b.getBlock() instanceof BushBlock || b.getBlock() instanceof LeavesBlock) {
                return Family.NATURE;
            }
            return b.getBlock() instanceof EntityBlock ? Family.MACHINES : Family.BUILDING;
        }
        return s.is(Tags.Items.DUSTS_REDSTONE) ? Family.MACHINES : Family.OTHER;
    }
}
