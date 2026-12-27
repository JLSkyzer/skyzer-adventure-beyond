package fr.eriniumgroup.skyzer.client.warehouse;

import fr.eriniumgroup.skyzer.warehouse.WarehouseSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import java.util.List;

/** « Où est-ce ? » : les blocs montrés battent doucement en orange, visibles à travers les murs, puis s'éteignent. */
final class RackGlow {

    private static final long MILLIS = 12_000;
    private static List<AABB> boxes = List.of();
    private static long until;

    private RackGlow() {}

    static void show(List<BlockPos> blocks) {
        boxes = blocks.stream().map(b -> new AABB(b).inflate(0.02)).toList();
        until = System.currentTimeMillis() + MILLIS;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(WarehouseSounds.LOCATE.get(), 1F, 1F));
    }

    static void clear() {
        boxes = List.of();
    }

    static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != GlowBoxes.STAGE || boxes.isEmpty()) {
            return;
        }
        long left = until - System.currentTimeMillis();
        if (left <= 0) {
            clear();
            return;
        }
        float a = (float) (0.65 + 0.35 * Math.sin(left / 220.0)) * Math.min(1F, left / 1500F);
        GlowBoxes.draw(e, boxes, new GlowBoxes.Style(0xFF7A45, 0.28F * a, a, 3F, true));
    }
}
