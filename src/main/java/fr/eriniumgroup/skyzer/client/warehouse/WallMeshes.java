package fr.eriniumgroup.skyzer.client.warehouse;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.net.S2CPorters;
import fr.eriniumgroup.skyzer.warehouse.net.S2CWall;
import fr.eriniumgroup.skyzer.warehouse.porter.Pose;
import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import fr.eriniumgroup.skyzer.warehouse.screen.ScreenBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.screen.WallView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Écrans muraux : leur image est préparée une fois dans la carte graphique et refaite seulement quand son contenu change. */
public final class WallMeshes {

    /** Points par bloc : une ligne de texte fait un sixième de bloc. */
    private static final int U = 48;
    private static final double DISTANCE = 40;
    private static final int BACK = 0xFF0A1322, EDGE = 0xFFC98A3A, CELL = 0xFF101B30, BED = 0xFF18233C, RAIL = 0xFF8FA3C4, RACK = 0xFF33406A, FULL = 0xFFFBBF24,
            TEXT = 0xFFFFE3B0, SOFT = 0xFF8FA3C4, LOW = 0xFFFF7A6B, DONE = 0xFF34D399, HELD = 0xFFFB923C, PORTER = 0xFFFF7A45;
    /** Les couleurs du Panneau (plan.js) : Hub, Garage, Importeur, Exporteur, Station, Coupleur, Terminal, Enregistreur. */
    private static final int[] BLOCKS = {0xFF2DD4BF, 0xFFFB923C, 0xFF60A5FA, 0xFFE879F9, 0xFFFBBF24, 0xFFC084FC, 0xFF38BDF8, 0xFF34D399};

    private static final Map<BlockPos, Wall> WALLS = new HashMap<>();
    private static ClientLevel level;

    private WallMeshes() {}

    public static void apply(S2CWall m) {
        ClientLevel now = Minecraft.getInstance().level;
        if (now == null) {
            return;
        }
        if (level != now) {
            clear();
            level = now;
        }
        Wall old = WALLS.put(m.pos(), new Wall(m.pos(), m.view()));
        if (old != null) {
            old.close();
        }
    }

    public static void clear() {
        WALLS.values().forEach(Wall::close);
        WALLS.clear();
        level = null;
    }

    static void reload() {
        WALLS.values().forEach(Wall::close);
    }

    static void onRender(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || WALLS.isEmpty() || mc.level != level) {
            return;
        }
        Vec3 cam = e.getCamera().getPosition();
        List<Wall> seen = new ArrayList<>();
        WALLS.values().removeIf(w -> {
            if (!w.there()) {
                w.close();
                return true;
            }
            if (w.faces(cam) && w.box.distanceToSqr(cam) < DISTANCE * DISTANCE && e.getFrustum().isVisible(w.box)) {
                seen.add(w);
            }
            return false;
        });
        if (seen.isEmpty()) {
            return;
        }
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        boolean shaders = RackMeshes.SHADERS.getAsBoolean();
        if (!shaders) {
            seen.forEach(Wall::refresh);
            Matrix3f view = new Matrix3f(RenderSystem.getInverseViewRotationMatrix());
            RenderSystem.setInverseViewRotationMatrix(new Matrix3f());
            RackMeshes.lights(level, new Matrix4f());
            for (Wall w : seen) {
                pose.pushPose();
                pose.translate(w.pos.getX() - cam.x, w.pos.getY() - cam.y, w.pos.getZ() - cam.z);
                RackMeshes.draw(w.meshes, new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose.last().pose()));
                pose.popPose();
            }
            VertexBuffer.unbind();
            RackMeshes.lights(level, pose.last().pose());
            RenderSystem.setInverseViewRotationMatrix(view);
        }
        for (Wall w : seen) {
            pose.pushPose();
            pose.translate(w.pos.getX() - cam.x, w.pos.getY() - cam.y, w.pos.getZ() - cam.z);
            w.toFace(pose);
            if (shaders) {
                w.paint(pose, buffers, false);
            }
            w.moving(pose, buffers, ClientPorters.now(level, e.getPartialTick()));
            pose.popPose();
        }
        buffers.endBatch();
    }

    private static final class Wall {
        final BlockPos pos;
        final CompoundTag view;
        final int w, h;
        final Direction front;
        final AABB box;
        final Map<RenderType, VertexBuffer> meshes = new LinkedHashMap<>();
        boolean ready;
        /** Plan : échelle, coin, et cases de rail. */
        float tile, left, top;
        int minX, minZ;
        final Set<Long> cells = new HashSet<>();

        Wall(BlockPos pos, CompoundTag view) {
            this.pos = pos;
            this.view = view;
            w = Math.max(1, view.getInt("W"));
            h = Math.max(1, view.getInt("H"));
            front = level.getBlockEntity(pos) instanceof ScreenBlockEntity s ? s.front() : Direction.NORTH;
            Direction right = ScreenBlockEntity.rightOf(front);
            box = new AABB(pos).minmax(new AABB(pos.relative(right, w - 1).above(h - 1)));
        }

        /** Le bloc est toujours là, et l'écran a toujours cette taille. */
        boolean there() {
            return level.getBlockEntity(pos) instanceof ScreenBlockEntity s && s.master() && s.front() == front && s.width() == w && s.height() == h;
        }

        boolean faces(Vec3 cam) {
            Direction.Axis a = front.getAxis();
            return front.getAxisDirection() == Direction.AxisDirection.POSITIVE ? cam.get(a) > box.min(a) : cam.get(a) < box.max(a);
        }

        void close() {
            meshes.values().forEach(VertexBuffer::close);
            meshes.clear();
            ready = false;
        }

        void refresh() {
            if (!ready) {
                ready = true;
                RackMeshes.bake(meshes, buffers -> {
                    PoseStack p = new PoseStack();
                    toFace(p);
                    paint(p, buffers, true);
                });
            }
        }

        /** Repère de l'écran : coin en haut à gauche, x à droite, y vers le bas. Les normales gardent celui du monde. */
        void toFace(PoseStack pose) {
            pose.translate(0.5, 0.5, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(-front.toYRot()));
            pose.translate(-0.5, h - 0.5, -0.3095);
            pose.mulPoseMatrix(new Matrix4f().scaling(1F / U, -1F / U, 1F / U));
        }

        /** @param baked vrai : les objets qui se dessinent eux-mêmes attendent {@link #moving} */
        void paint(PoseStack pose, MultiBufferSource buffers, boolean baked) {
            float width = w * U, high = h * U;
            rect(pose, buffers, 0, 0, width, high, 0, EDGE);
            rect(pose, buffers, 1.5F, 1.5F, width - 1.5F, high - 1.5F, 1, BACK);
            int energy = view.getInt("Energy");
            rect(pose, buffers, 3, high - 4, width - 3, high - 3, 2, CELL);
            rect(pose, buffers, 3, high - 4, 3 + (width - 6) * energy / 100, high - 3, 3, energy < 15 ? LOW : HELD);
            ListTag items = view.getList("Items", Tag.TAG_COMPOUND);
            switch (view.getString("Mode")) {
                case "stock" -> stock(pose, buffers, items, baked);
                case "orders" -> orders(pose, buffers, items, baked);
                default -> plan(pose, buffers);
            }
        }

        private void stock(PoseStack pose, MultiBufferSource buffers, ListTag items, boolean baked) {
            if (items.isEmpty()) {
                centered(pose, buffers, "warehouse.ui.empty");
                return;
            }
            float cw = (w * U - 6F) / (WallView.CELLS * w), ch = (h * U - 9F) / (WallView.CELLS * h);
            for (int i = 0; i < items.size(); i++) {
                CompoundTag t = items.getCompound(i);
                float x = 3 + i % (WallView.CELLS * w) * cw, y = 3 + i / (WallView.CELLS * w) * ch;
                rect(pose, buffers, x + .5F, y + .5F, x + cw - .5F, y + ch - .5F, 2, CELL);
                item(pose, buffers, ItemStack.of(t.getCompound("Item")), x + cw / 2, y + 8.5F, 13, baked);
                String n = count(ItemStack.of(t.getCompound("Item")), t.getLong("N"));
                text(pose, buffers, n, x + cw / 2, y + ch - 6.2F, Math.min(.68F, (cw - 3) / Math.max(1, font().width(n))), .5F, t.getLong("N") == 0 ? LOW : TEXT);
            }
        }

        private void orders(PoseStack pose, MultiBufferSource buffers, ListTag items, boolean baked) {
            if (items.isEmpty()) {
                centered(pose, buffers, "warehouse.order.nothing");
                return;
            }
            float rh = (h * U - 9F) / (WallView.ROWS * h), end = w * U - 3;
            for (int i = 0; i < items.size(); i++) {
                CompoundTag t = items.getCompound(i);
                ItemStack made = ItemStack.of(t.getCompound("Item"));
                float y = 3 + i * rh, x = 3 + rh;
                boolean held = t.getBoolean("Held");
                rect(pose, buffers, 3, y + .5F, end, y + rh - .5F, 2, CELL);
                item(pose, buffers, made, 3 + rh / 2, y + rh / 2, rh - 3, baked);
                String n = RackMeshes.shortCount(t.getLong("N")) + " / " + RackMeshes.shortCount(t.getLong("Of"));
                float size = Math.min(.68F, (end - x - 2) / font().width(n));
                text(pose, buffers, n, x, y + 1.8F, size, 0, held ? HELD : TEXT);
                if (w > 1) { // la place d'un nom
                    float from = x + 34;
                    text(pose, buffers, font().plainSubstrByWidth(made.getHoverName().getString(), (int) ((end - from - 2) / .68F)), from, y + 1.8F, .68F, 0, SOFT);
                }
                rect(pose, buffers, x, y + rh - 4, end - 2, y + rh - 2, 3, BED);
                rect(pose, buffers, x, y + rh - 4, x + (end - 2 - x) * t.getLong("N") / Math.max(1, t.getLong("Of")), y + rh - 2, 4, held ? HELD : DONE);
            }
        }

        private void plan(PoseStack pose, MultiBufferSource buffers) {
            int[] t = view.getIntArray("Tiles");
            if (t.length < 3) {
                centered(pose, buffers, "warehouse.ui.empty");
                return;
            }
            int maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
            minX = minZ = Integer.MAX_VALUE;
            cells.clear();
            for (int i = 0; i + 2 < t.length; i += 3) {
                minX = Math.min(minX, t[i]);
                minZ = Math.min(minZ, t[i + 1]);
                maxX = Math.max(maxX, t[i]);
                maxZ = Math.max(maxZ, t[i + 1]);
                if ((t[i + 2] & 15) == 0 || (t[i + 2] & 15) == 3) {
                    cells.add(cell(t[i], t[i + 1]));
                }
            }
            tile = Math.min(U / 3F, Math.min((w * U - 10F) / (maxX - minX + 1), (h * U - 13F) / (maxZ - minZ + 1)));
            left = (w * U - tile * (maxX - minX + 1)) / 2;
            top = (h * U - 3 - tile * (maxZ - minZ + 1)) / 2;
            for (int i = 0; i + 2 < t.length; i += 3) {
                float x = left + (t[i] - minX) * tile, y = top + (t[i + 1] - minZ) * tile, m = tile * .1F, a = tile * .4F, b = tile * .6F;
                int kind = t[i + 2] & 15;
                if (kind == 0) {
                    rect(pose, buffers, x, y, x + tile, y + tile, 2, BED);
                    for (Direction d : Direction.Plane.HORIZONTAL) {
                        if (cells.contains(cell(t[i] + d.getStepX(), t[i + 1] + d.getStepZ()))) {
                            rect(pose, buffers, d == Direction.WEST ? x : x + a, d == Direction.NORTH ? y : y + a, d == Direction.EAST ? x + tile : x + b, d == Direction.SOUTH ? y + tile : y + b, 3, RAIL);
                        }
                    }
                } else if (kind == 1) {
                    rect(pose, buffers, x + m, y + m, x + tile - m, y + tile - m, 2, RACK);
                    rect(pose, buffers, x + 2 * m, y + 2 * m, x + tile - 2 * m, y + tile - 2 * m, 3, BACK);
                    float up = (tile - 4 * m) * (t[i + 2] >> 4) / 8;
                    if (up > 0) {
                        rect(pose, buffers, x + 2 * m, y + tile - 2 * m - up, x + tile - 2 * m, y + tile - 2 * m, 4, FULL);
                    }
                } else {
                    rect(pose, buffers, x + m, y + m, x + tile - m, y + tile - m, 2, BLOCKS[Math.min(BLOCKS.length - 1, kind - 2)]);
                }
            }
            if (!view.getString("Name").isEmpty()) {
                text(pose, buffers, view.getString("Name"), 4, 4, .8F, 0, TEXT);
            }
        }

        private static long cell(int x, int z) {
            return (long) x << 32 | z & 0xFFFFFFFFL;
        }

        /** Ce qui bouge à chaque image : les Porteurs sur le plan, et les objets animés. */
        void moving(PoseStack pose, MultiBufferSource buffers, double now) {
            if (view.getString("Mode").equals("plan")) {
                int y = view.getInt("Y"), next = view.getInt("Next");
                for (S2CPorters.Track t : ClientPorters.tracks().values()) {
                    Pose p = t.motion().at(now);
                    if (p.y() < y - .5 || p.y() >= next - .5 || !cells.contains(cell((int) Math.floor(p.x()), (int) Math.floor(p.z())))) {
                        continue;
                    }
                    float x = left + (float) (p.x() - minX) * tile, z = top + (float) (p.z() - minZ) * tile, r = tile * .42F;
                    rect(pose, buffers, x - r, z - r, x + r, z + r, 5, PORTER);
                    rect(pose, buffers, x - r / 2, z - r / 2, x + r / 2, z + r / 2, 6, 0xFFFFFFFF);
                }
                return;
            }
            boolean stock = view.getString("Mode").equals("stock");
            ListTag items = view.getList("Items", Tag.TAG_COMPOUND);
            float cw = (w * U - 6F) / (WallView.CELLS * w), ch = (h * U - 9F) / (WallView.CELLS * h), rh = (h * U - 9F) / (WallView.ROWS * h);
            for (int i = 0; i < items.size(); i++) {
                ItemStack s = ItemStack.of(items.getCompound(i).getCompound("Item"));
                if (alive(s)) {
                    if (stock) {
                        item(pose, buffers, s, 3 + (i % (WallView.CELLS * w) + .5F) * cw, 3 + i / (WallView.CELLS * w) * ch + 8.5F, 13, false);
                    } else {
                        item(pose, buffers, s, 3 + rh / 2, 3 + (i + .5F) * rh, rh - 3, false);
                    }
                }
            }
        }

        private void centered(PoseStack pose, MultiBufferSource buffers, String key) {
            String s = Texts.tr(key).getString();
            float size = Math.min(1, (w * U - 8F) / Math.max(1, font().width(s)));
            text(pose, buffers, s, w * U / 2F, h * U / 2F - 4 * size, size, .5F, SOFT);
        }
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    private static String count(ItemStack s, long n) {
        return DropItem.is(ItemKey.of(s)) ? n < 1_000_000 ? DropItem.buckets(n) : RackMeshes.shortCount(n / 1000) : RackMeshes.shortCount(n);
    }

    private static boolean alive(ItemStack s) {
        return !s.isEmpty() && Minecraft.getInstance().getItemRenderer().getModel(s, level, null, 0).isCustomRenderer();
    }

    private static void rect(PoseStack pose, MultiBufferSource buffers, float x0, float y0, float x1, float y1, int layer, int argb) {
        VertexConsumer vc = buffers.getBuffer(RenderType.textBackground());
        Matrix4f m = pose.last().pose();
        float z = layer * .16F;
        vc.vertex(m, x0, y0, z).color(argb).uv2(LightTexture.FULL_BRIGHT).endVertex();
        vc.vertex(m, x0, y1, z).color(argb).uv2(LightTexture.FULL_BRIGHT).endVertex();
        vc.vertex(m, x1, y1, z).color(argb).uv2(LightTexture.FULL_BRIGHT).endVertex();
        vc.vertex(m, x1, y0, z).color(argb).uv2(LightTexture.FULL_BRIGHT).endVertex();
    }

    /** @param align 0 : commence à x ; 0,5 : centré sur x */
    private static void text(PoseStack pose, MultiBufferSource buffers, String s, float x, float y, float size, float align, int argb) {
        pose.pushPose();
        pose.translate(x, y, .9F);
        pose.mulPoseMatrix(new Matrix4f().scaling(size, size, 1));
        font().drawInBatch(s, -font().width(s) * align, 0, argb, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** L'icône de l'inventaire, à plat sur l'écran. */
    private static void item(PoseStack pose, MultiBufferSource buffers, ItemStack s, float x, float y, float size, boolean baked) {
        if (s.isEmpty() || baked && alive(s)) {
            return;
        }
        pose.pushPose();
        pose.translate(x, y, .8F);
        pose.mulPoseMatrix(new Matrix4f().scaling(size, -size, .02F * size));
        Minecraft.getInstance().getItemRenderer().renderStatic(s, ItemDisplayContext.GUI, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
        pose.popPose();
    }
}
