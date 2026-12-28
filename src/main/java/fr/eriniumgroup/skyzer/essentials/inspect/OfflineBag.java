package fr.eriniumgroup.skyzer.essentials.inspect;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import top.theillusivec4.curios.api.CuriosApi;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Sac d'un joueur absent, lu dans sa sauvegarde : une copie, jamais réécrite. */
public record OfflineBag(SimpleContainer inventory, SimpleContainer ender, List<ItemStack> worn, int health, int food) {

    public static Optional<OfflineBag> read(MinecraftServer server, UUID id) {
        Path file = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id + ".dat");
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try {
            return Optional.of(of(NbtIo.readCompressed(file.toFile())));
        } catch (IOException | RuntimeException e) {
            fr.eriniumgroup.skyzer.SkyzerBeyond.LOGGER.warn("[skyzer_beyond] could not read the saved bag of {}", id, e);
            return Optional.empty();
        }
    }

    static OfflineBag of(CompoundTag t) {
        SimpleContainer inv = new SimpleContainer(41), ender = new SimpleContainer(27);
        for (Tag x : t.getList("Inventory", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            int s = c.getByte("Slot") & 255;
            // 100 à 103 : armure, des pieds à la tête ; 150 : main secondaire
            int at = s < 36 ? s : s >= 100 && s < 104 ? s - 64 : s == 150 ? 40 : -1;
            if (at >= 0) {
                inv.setItem(at, ItemStack.of(c));
            }
        }
        for (Tag x : t.getList("EnderItems", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            int s = c.getByte("Slot") & 255;
            if (s < 27) {
                ender.setItem(s, ItemStack.of(c));
            }
        }
        List<ItemStack> worn = new ArrayList<>();
        ListTag curios = t.getCompound("ForgeCaps").getCompound("curios:inventory").getList("Curios", Tag.TAG_COMPOUND);
        for (Tag x : curios) {
            for (Tag i : ((CompoundTag) x).getCompound("StacksHandler").getCompound("Stacks").getList("Items", Tag.TAG_COMPOUND)) {
                add(worn, ItemStack.of((CompoundTag) i));
            }
        }
        return new OfflineBag(inv, ender, worn, Math.round(t.getFloat("Health")), t.getInt("foodLevel"));
    }

    /** Objets portés ailleurs que dans l'inventaire (emplacements Curios, combinaison comprise). */
    static List<ItemStack> worn(ServerPlayer p) {
        List<ItemStack> out = new ArrayList<>();
        CuriosApi.getCuriosInventory(p).ifPresent(inv -> inv.getCurios().values().forEach(h -> {
            for (int i = 0; i < h.getStacks().getSlots(); i++) {
                add(out, h.getStacks().getStackInSlot(i));
            }
        }));
        return out;
    }

    private static void add(List<ItemStack> out, ItemStack s) {
        if (!s.isEmpty()) {
            out.add(s);
        }
    }
}
