package fr.eriniumgroup.skyzer.client.warehouse;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.math.Axis;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlock;
import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import fr.eriniumgroup.skyzer.warehouse.rack.TankBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.fml.ModList;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Façades des racks : l'objet posé dans sa case, et sa quantité dessous. Un pan de mur de 8 × 8 est préparé une seule fois
 * dans la carte graphique et n'est refait que si son contenu ou sa lumière change : un mur plein coûte quelques appels de
 * dessin, au lieu d'un objet et d'un texte par case à chaque image.
 */
public final class RackMeshes {

    private static final net.minecraft.resources.ResourceLocation PADLOCK = fr.eriniumgroup.skyzer.SkyzerBeyond.id("textures/block/warehouse_padlock.png");
    private static final double DISTANCE = 48, TEXT_DISTANCE = 12;
    /** Entre deux vérifications de la lumière, en ticks. */
    private static final int LIGHT_EVERY = 10;

    private record Key(int x, int y, int z, Direction front) {
        static Key of(BlockPos p, Direction front) {
            return new Key(p.getX() >> 3, p.getY() >> 3, p.getZ() >> 3, front);
        }

        BlockPos origin() {
            return new BlockPos(x << 3, y << 3, z << 3);
        }
    }

    /** Hauteur d'un hublot de Cuve, en blocs. */
    private static final float WINDOW = 0.25F;
    private static final Map<Key, Panel> PANELS = new HashMap<>();
    private static final Map<BlockPos, Key> WHERE = new HashMap<>();
    /** Tampons réutilisés : leur mémoire n'est jamais rendue par le jeu. */
    private static final ArrayDeque<BufferBuilder> SPARE = new ArrayDeque<>();
    private static ClientLevel level;

    static final BooleanSupplier SHADERS = shaders();
    private static final MethodHandle MARK_SPRITE = markSprite();

    private RackMeshes() {}

    /** Un rack est arrivé, a changé ou a disparu. */
    public static void touch(ShelfBlockEntity be) {
        ClientLevel now = Minecraft.getInstance().level;
        if (now == null || be.getLevel() != now) {
            return;
        }
        if (level != now) {
            clear();
            level = now;
        }
        BlockPos pos = be.getBlockPos();
        Key key = be.isRemoved() || !(be.getBlockState().getBlock() instanceof WarehouseBlock) ? null
                : Key.of(pos, be.getBlockState().getValue(WarehouseBlock.FACING));
        Key old = WHERE.get(pos);
        if (old != null && !old.equals(key)) {
            // un autre bloc a déjà pu prendre la place : seul le rack enregistré se retire
            Panel p = PANELS.get(old);
            if (key != null || p.racks.get(pos) == be) {
                WHERE.remove(pos);
                p.racks.remove(pos);
                p.dirty = true;
                if (p.racks.isEmpty()) {
                    p.close();
                    PANELS.remove(old);
                }
            }
        }
        if (key != null) {
            WHERE.put(pos.immutable(), key);
            Panel p = PANELS.computeIfAbsent(key, Panel::new);
            p.racks.put(pos.immutable(), be);
            p.dirty = true;
        }
    }

    public static void clear() {
        PANELS.values().forEach(Panel::close);
        PANELS.clear();
        WHERE.clear();
        level = null;
    }

    /** Textures, modèles ou police rechargés : tout est à refaire. */
    static void reload() {
        PANELS.values().forEach(Panel::close);
    }

    static void onRender(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || PANELS.isEmpty() || mc.level != level) {
            return;
        }
        Vec3 cam = e.getCamera().getPosition();
        List<Panel> seen = new ArrayList<>();
        for (Panel p : PANELS.values()) {
            if (p.faces(cam) && p.distance(cam) < DISTANCE && e.getFrustum().isVisible(p.box)) {
                seen.add(p);
            }
        }
        if (seen.isEmpty()) {
            return;
        }
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        if (SHADERS.getAsBoolean()) {
            // un shader remplace les formats du jeu : on repasse par ses tampons à lui
            for (Panel p : seen) {
                pose.pushPose();
                p.toOrigin(pose, cam);
                p.items(pose, buffers, x -> true);
                if (p.distance(cam) < TEXT_DISTANCE) {
                    p.texts(pose, buffers);
                }
                pose.popPose();
            }
            buffers.endBatch();
            return;
        }
        for (Panel p : seen) {
            p.refresh();
        }
        // les sommets préparés sont dans le repère du monde : la lumière et le brouillard aussi
        Matrix3f view = new Matrix3f(RenderSystem.getInverseViewRotationMatrix());
        RenderSystem.setInverseViewRotationMatrix(new Matrix3f());
        lights(level, new Matrix4f());
        for (Panel p : seen) {
            pose.pushPose();
            p.toOrigin(pose, cam);
            Matrix4f m = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose.last().pose());
            draw(p.items, m);
            if (p.distance(cam) < TEXT_DISTANCE) {
                draw(p.texts, m);
            }
            pose.popPose();
        }
        VertexBuffer.unbind();
        lights(level, pose.last().pose());
        RenderSystem.setInverseViewRotationMatrix(view);
        boolean live = false;
        for (Panel p : seen) {
            p.sprites.forEach(RackMeshes::mark);
            if (!p.live.isEmpty()) {
                live = true;
                pose.pushPose();
                p.toOrigin(pose, cam);
                p.items(pose, buffers, p.live::contains);
                pose.popPose();
            }
        }
        if (live) {
            buffers.endBatch();
        }
    }

    static void lights(ClientLevel level, Matrix4f m) {
        if (level.effects().constantAmbientLight()) {
            Lighting.setupNetherLevel(m);
        } else {
            Lighting.setupLevel(m);
        }
    }

    static void draw(Map<RenderType, VertexBuffer> meshes, Matrix4f m) {
        meshes.forEach((type, vb) -> {
            type.setupRenderState();
            vb.bind();
            vb.drawWithShader(m, RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
            type.clearRenderState();
        });
    }

    /** Dessine une fois dans des tampons gardés par la carte graphique. */
    static void bake(Map<RenderType, VertexBuffer> into, Consumer<MultiBufferSource> what) {
        into.values().forEach(VertexBuffer::close);
        into.clear();
        Map<RenderType, BufferBuilder> open = new LinkedHashMap<>();
        what.accept(type -> open.computeIfAbsent(type, x -> {
            BufferBuilder b = SPARE.isEmpty() ? new BufferBuilder(1 << 15) : SPARE.pop();
            b.begin(type.mode(), type.format());
            return b;
        }));
        open.forEach((type, b) -> {
            BufferBuilder.RenderedBuffer done = b.endOrDiscardIfEmpty();
            if (done != null) {
                VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
                vb.bind();
                vb.upload(done);
                into.put(type, vb);
            }
            SPARE.push(b);
        });
        VertexBuffer.unbind();
    }

    /** Le nombre écrit sous une case ; un fluide se compte en seaux. */
    private static String label(ShelfBlockEntity be, int slot) {
        long n = be.shownCount(slot);
        return !DropItem.is(be.shownKey(slot)) ? shortCount(n) : n < 1_000_000 ? DropItem.buckets(n) : shortCount(n / 1000);
    }

    /** 999, 1.2k, 34k, 1.5M : trois chiffres au plus. */
    static String shortCount(long n) {
        if (n < 1000) {
            return Long.toString(n);
        }
        String unit = n < 1_000_000 ? "k" : "M";
        long tenth = n / (n < 1_000_000 ? 100 : 100_000);
        return (tenth < 100 && tenth % 10 != 0 ? tenth / 10 + "." + tenth % 10 : Long.toString(tenth / 10)) + unit;
    }

    /** Une case occupée d'un rack du pan. */
    private record Spot(BlockPos rack, int slot) {}

    private static final class Panel {
        final BlockPos origin;
        final Direction front;
        final Map<BlockPos, ShelfBlockEntity> racks = new LinkedHashMap<>();
        final Map<RenderType, VertexBuffer> items = new LinkedHashMap<>(), texts = new LinkedHashMap<>();
        /** Objets qui se dessinent eux-mêmes ou bougent : ils restent dessinés à chaque image. */
        final Set<Spot> live = new HashSet<>();
        /** Textures animées du pan : Embeddium n'anime que celles qu'on lui signale. */
        final Set<TextureAtlasSprite> sprites = new HashSet<>();
        AABB box;
        boolean dirty = true;
        long nextLight;
        /** Ce que montrent les objets, puis les nombres, du dernier dessin préparé. */
        List<Object> shownItems, shownTexts;

        Panel(Key key) {
            origin = key.origin();
            front = key.front();
            box = new AABB(origin, origin.offset(8, 8, 8));
        }

        void close() {
            items.values().forEach(VertexBuffer::close);
            texts.values().forEach(VertexBuffer::close);
            items.clear();
            texts.clear();
            shownItems = shownTexts = null;
            dirty = true;
        }

        /** La caméra voit-elle au moins une façade de face ? */
        boolean faces(Vec3 cam) {
            Direction.Axis a = front.getAxis();
            return front.getAxisDirection() == Direction.AxisDirection.POSITIVE ? cam.get(a) > box.min(a) + 0.95 : cam.get(a) < box.max(a) - 0.95;
        }

        double distance(Vec3 cam) {
            double x = Math.max(0, Math.max(box.minX - cam.x, cam.x - box.maxX)), y = Math.max(0, Math.max(box.minY - cam.y, cam.y - box.maxY)),
                    z = Math.max(0, Math.max(box.minZ - cam.z, cam.z - box.maxZ));
            return Math.sqrt(x * x + y * y + z * z);
        }

        void toOrigin(PoseStack pose, Vec3 cam) {
            pose.translate(origin.getX() - cam.x, origin.getY() - cam.y, origin.getZ() - cam.z);
        }

        void refresh() {
            long now = level.getGameTime();
            if (!dirty && now < nextLight) {
                return;
            }
            dirty = false;
            nextLight = now + LIGHT_EVERY;
            List<Object> i = new ArrayList<>(), t = new ArrayList<>();
            AABB b = null;
            for (var e : racks.entrySet()) {
                ShelfBlockEntity s = e.getValue();
                b = b == null ? new AABB(e.getKey()) : b.minmax(new AABB(e.getKey()));
                i.add(e.getKey());
                i.add(light(e.getKey()));
                t.add(e.getKey());
                for (int k = 0; k < ShelfBlockEntity.SHOWN; k++) {
                    i.add(s.shownKey(k) == null ? "" : s.shownKey(k));
                    if (s instanceof TankBlockEntity tank) {
                        i.add(tank.level(k));
                    }
                    t.add(s.shownKey(k) == null ? "" : (s.shownLocked(k) ? "*" : "") + label(s, k));
                }
            }
            box = b == null ? box : b;
            if (!i.equals(shownItems)) {
                shownItems = i;
                live.clear();
                sprites.clear();
                sort();
                build(items, buffers -> items(new PoseStack(), buffers, x -> !live.contains(x)));
            }
            if (!t.equals(shownTexts)) {
                shownTexts = t;
                build(texts, buffers -> texts(new PoseStack(), buffers));
            }
        }

        private int light(BlockPos rack) {
            return LevelRenderer.getLightColor(level, rack.relative(front));
        }

        /** Met de côté les objets qu'on ne peut pas figer, et relève les textures animées des autres. */
        private void sort() {
            var renderer = Minecraft.getInstance().getItemRenderer();
            RandomSource random = RandomSource.create(42);
            racks.forEach((pos, be) -> {
                for (int k = 0; k < ShelfBlockEntity.SHOWN; k++) {
                    if (be.shownKey(k) == null) {
                        continue;
                    }
                    ItemStack stack = be.shownKey(k).stack(1);
                    BakedModel model = renderer.getModel(stack, level, null, 0);
                    if (model.isCustomRenderer() || stack.is(Items.CLOCK) || stack.is(Items.COMPASS) || stack.is(Items.RECOVERY_COMPASS)) {
                        live.add(new Spot(pos, k));
                        continue;
                    }
                    for (int d = -1; d < 6; d++) {
                        for (var q : model.getQuads(null, d < 0 ? null : Direction.from3DDataValue(d), random)) {
                            if (q.getSprite().contents().getUniqueFrames().count() > 1) {
                                sprites.add(q.getSprite());
                            }
                        }
                    }
                }
            });
        }

        private void build(Map<RenderType, VertexBuffer> into, Consumer<MultiBufferSource> what) {
            bake(into, what);
        }

        /** Repère d'une case : +X à droite pour qui regarde la façade, +Z vers lui. */
        private void toSlot(PoseStack pose, BlockPos rack, ShelfBlockEntity be, int slot) {
            pose.translate(rack.getX() - origin.getX() + 0.5, rack.getY() - origin.getY() + 0.5, rack.getZ() - origin.getZ() + 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(-front.toYRot()));
            pose.translate(be.wide(slot) ? 0 : slot % 2 == 0 ? -0.225 : 0.225, slot < 2 ? 0.225 : -0.225, 0);
        }

        void items(PoseStack pose, MultiBufferSource buffers, Predicate<Spot> which) {
            racks.forEach((pos, be) -> {
                int light = light(pos);
                for (int k = 0; k < ShelfBlockEntity.SHOWN; k++) {
                    ItemKey key = be.shownKey(k);
                    if (key == null || !which.test(new Spot(pos, k))) {
                        continue;
                    }
                    pose.pushPose();
                    toSlot(pose, pos, be, k);
                    if (be instanceof TankBlockEntity tank) { // le fluide monte du bas du hublot
                        float high = WINDOW * tank.level(k) / 8;
                        pose.translate(0, high / 2 - 0.069, 0.395);
                        pose.scale(0.36F, high, 0.32F);
                    } else {
                        pose.translate(0, 0.045, 0.405);
                        pose.scale(0.5F, 0.5F, 0.32F);
                    }
                    // FIXED montre l'objet de dos : on le retourne vers le joueur
                    pose.mulPose(Axis.YP.rotationDegrees(180));
                    Minecraft.getInstance().getItemRenderer().renderStatic(key.stack(1), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY,
                            pose, buffers, level, 0);
                    pose.popPose();
                }
            });
        }

        /** Cadenas d'une case réservée, au coin de sa niche. */
        private void padlock(PoseStack pose, MultiBufferSource buffers, BlockPos rack, ShelfBlockEntity be, int slot) {
            pose.pushPose();
            toSlot(pose, rack, be, slot);
            pose.translate(0.12, 0.12, 0.475);
            Matrix4f m = pose.last().pose();
            var vc = buffers.getBuffer(RenderType.text(PADLOCK));
            float r = 0.055F;
            vc.vertex(m, -r, -r, 0).color(-1).uv(0, 1).uv2(LightTexture.FULL_BRIGHT).endVertex();
            vc.vertex(m, r, -r, 0).color(-1).uv(1, 1).uv2(LightTexture.FULL_BRIGHT).endVertex();
            vc.vertex(m, r, r, 0).color(-1).uv(1, 0).uv2(LightTexture.FULL_BRIGHT).endVertex();
            vc.vertex(m, -r, r, 0).color(-1).uv(0, 0).uv2(LightTexture.FULL_BRIGHT).endVertex();
            pose.popPose();
        }

        void texts(PoseStack pose, MultiBufferSource buffers) {
            Font font = Minecraft.getInstance().font;
            racks.forEach((pos, be) -> {
                for (int k = 0; k < ShelfBlockEntity.SHOWN; k++) {
                    if (be.shownKey(k) == null) {
                        continue;
                    }
                    String n = label(be, k);
                    pose.pushPose();
                    toSlot(pose, pos, be, k);
                    pose.translate(0, -0.108, 0.47);
                    float z = Math.min(0.0125F, 0.36F / Math.max(1, font.width(n)));
                    pose.scale(z, -z, z);
                    font.drawInBatch(n, -font.width(n) / 2F, 0, 0xFFFFE3B0, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0,
                            LightTexture.FULL_BRIGHT);
                    pose.popPose();
                    if (be.shownLocked(k)) {
                        padlock(pose, buffers, pos, be, k);
                    }
                }
            });
        }
    }

    // --- Oculus et Embeddium, présents ou non ---

    private static BooleanSupplier shaders() {
        if (!ModList.get().isLoaded("oculus")) {
            return () -> false;
        }
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object iris = api.getMethod("getInstance").invoke(null);
            MethodHandle inUse = MethodHandles.publicLookup().findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class)).bindTo(iris);
            return () -> {
                try {
                    return (boolean) inUse.invoke();
                } catch (Throwable t) {
                    return true;
                }
            };
        } catch (ReflectiveOperationException e) {
            return () -> true; // le chemin du jeu marche partout
        }
    }

    private static MethodHandle markSprite() {
        try {
            return MethodHandles.publicLookup().findStatic(Class.forName("me.jellysquid.mods.sodium.client.render.texture.SpriteUtil"), "markSpriteActive",
                    MethodType.methodType(void.class, TextureAtlasSprite.class));
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    static void mark(TextureAtlasSprite s) {
        if (MARK_SPRITE != null) {
            try {
                MARK_SPRITE.invoke(s);
            } catch (Throwable t) {
                // l'animation d'un objet ne vaut pas un plantage
            }
        }
    }
}
