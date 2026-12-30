package ru.astral.arms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import ru.astral.arms.AstralArms;
import ru.astral.arms.entity.DirtBolt;
import ru.astral.arms.entity.HolyPike;
import ru.astral.arms.entity.LightDrone;
import ru.astral.arms.entity.SpaceRift;
import ru.astral.arms.entity.ThrownTrident;

import java.util.Random;

public final class Renderers {

    private abstract static class Base<T extends Entity> extends EntityRenderer<T> {
        final ItemRenderer items;

        Base(EntityRendererProvider.Context ctx) {
            super(ctx);
            items = ctx.getItemRenderer();
        }

        @Override
        public ResourceLocation getTextureLocation(T entity) { return InventoryMenu.BLOCK_ATLAS; }

        void item(Item item, Entity e, PoseStack pose, MultiBufferSource buffers, int light) {
            items.renderStatic(new ItemStack(item), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY,
                    pose, buffers, e.level(), e.getId());
        }
    }

    /** A jagged tear: a starry void inside, glowing violet and white edges. */
    public static class Rift extends Base<SpaceRift> {
        public Rift(EntityRendererProvider.Context ctx) { super(ctx); }

        @Override
        public boolean shouldRender(SpaceRift e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
            return f.isVisible(e.getBoundingBox().inflate(18));
        }

        @Override
        public void render(SpaceRift e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = e.tickCount + partial;
            float open = Mth.clamp(age / 4f, 0, 1);
            float close = Mth.clamp((SpaceRift.LIFE - age) / 12f, 0, 1);
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-e.getYRot()));
            pose.mulPose(Axis.XP.rotationDegrees(e.getXRot()));
            Matrix4f m = pose.last().pose();
            int n = 24;
            Vec3[] top = new Vec3[n + 1];
            Vec3[] bottom = new Vec3[n + 1];
            Random r = new Random(e.getId());
            for (int i = 0; i <= n; i++) {
                double t = (double) i / n;
                double jag = (i == 0 || i == n) ? 0 : (r.nextDouble() - 0.5) * 0.45;
                double width = Math.sin(Math.PI * t) * 0.8 * close * (0.6 + r.nextDouble() * 0.8);
                // from just ahead of the player out to 16 blocks, opening near to far
                Vec3 mid = new Vec3(jag, -1.2 + t * 0.7 + jag * 0.4, 1.5 + t * 14.5 * open);
                top[i] = mid.add(width, 0, 0);
                bottom[i] = mid.add(-width, 0, 0);
            }
            VertexConsumer hole = buffers.getBuffer(RenderType.endPortal());
            for (int i = 0; i < n; i++) {
                for (Vec3 v : new Vec3[]{bottom[i], bottom[i + 1], top[i + 1], top[i], top[i], top[i + 1], bottom[i + 1], bottom[i]}) {
                    hole.vertex(m, (float) v.x, (float) v.y, (float) v.z).endVertex();
                }
            }
            VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
            int a = (int) (230 * close);
            for (int i = 0; i < n; i++) {   // the upright blade of the cut
                Vec3 m1 = top[i].add(bottom[i]).scale(0.5), m2 = top[i + 1].add(bottom[i + 1]).scale(0.5);
                double h1 = top[i].distanceTo(bottom[i]) * 0.55, h2 = top[i + 1].distanceTo(bottom[i + 1]) * 0.55;
                Draw.quad(glow, m, m1.add(0, h1, 0), m2.add(0, h2, 0), m2.add(0, -h2, 0), m1.add(0, -h1, 0), 120, 60, 230, a / 2);
            }
            for (int i = 0; i < n; i++) {
                Draw.beam(glow, m, top[i], top[i + 1], 0.07, 170, 90, 255, a);
                Draw.beam(glow, m, bottom[i], bottom[i + 1], 0.07, 170, 90, 255, a);
                Draw.beam(glow, m, top[i], top[i + 1], 0.02, 255, 255, 255, a);
                if (i % 5 == 2) {   // cracks spreading from the tear
                    Vec3 tip = top[i].add(0.5 + r.nextDouble(), r.nextDouble() * 1.4, (r.nextDouble() - 0.5) * 2);
                    Draw.beam(glow, m, top[i], tip, 0.025, 220, 200, 255, a);
                    Vec3 low = bottom[i].add(-0.5 - r.nextDouble(), r.nextDouble() * 1.4, (r.nextDouble() - 0.5) * 2);
                    Draw.beam(glow, m, bottom[i], low, 0.025, 220, 200, 255, a);
                }
            }
            pose.popPose();
        }
    }

    public static class Bolt extends Base<DirtBolt> {
        public Bolt(EntityRendererProvider.Context ctx) { super(ctx); }

        @Override
        public void render(DirtBolt e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = e.tickCount + partial;
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(age * 37));
            pose.mulPose(Axis.XP.rotationDegrees(age * 23));
            pose.scale(0.9f, 0.9f, 0.9f);
            item(Items.DIRT, e, pose, buffers, light);
            pose.popPose();
            VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
            Matrix4f m = pose.last().pose();
            Random r = new Random(e.getId() * 31L + e.tickCount);
            for (int k = 0; k < 5; k++) {
                Vec3 from = Vec3.ZERO;
                for (int j = 0; j < 3; j++) {
                    Vec3 to = from.add(r.nextGaussian() * 0.2, r.nextGaussian() * 0.2, r.nextGaussian() * 0.2);
                    Draw.beam(glow, m, from, to, 0.015, 120, 220, 255, 255);
                    from = to;
                }
            }
        }
    }

    public static class Drone extends Base<LightDrone> {
        public Drone(EntityRendererProvider.Context ctx) { super(ctx); }

        @Override
        public boolean shouldRender(LightDrone e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
            return f.isVisible(new AABB(e.position(), e.position()).inflate(24));
        }

        @Override
        public void render(LightDrone e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            pose.translate(0, 0.25, 0);
            pose.mulPose(Axis.YP.rotationDegrees((e.tickCount + partial) * 4));
            pose.scale(0.75f, 0.75f, 0.75f);
            item(AstralArms.DRONE_MODEL.get(), e, pose, buffers, 0xF000F0);
            pose.popPose();
            Entity target = e.beamTarget();
            if (target != null) {
                Vec3 from = new Vec3(0, 0.1, 0);
                Vec3 to = target.getPosition(partial).add(0, target.getBbHeight() / 2, 0).subtract(e.getPosition(partial));
                VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
                Matrix4f m = pose.last().pose();
                Draw.beam(glow, m, from, to, 0.18, 255, 214, 110, 120);
                Draw.beam(glow, m, from, to, 0.05, 255, 255, 240, 255);
            }
        }
    }

    public static class Trident extends Base<ThrownTrident> {
        public Trident(EntityRendererProvider.Context ctx) { super(ctx); }

        @Override
        public void render(ThrownTrident e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-e.getViewYRot(partial)));
            pose.mulPose(Axis.XP.rotationDegrees(e.getViewXRot(partial) + 90));
            item(AstralArms.LAGONSER.get(), e, pose, buffers, 0xF000F0);
            pose.popPose();
        }
    }

    public static class Pike extends Base<HolyPike> {
        public Pike(EntityRendererProvider.Context ctx) { super(ctx); }

        @Override
        public void render(HolyPike e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-e.getViewYRot(partial)));
            pose.mulPose(Axis.XP.rotationDegrees(e.getViewXRot(partial) + 90));
            pose.scale(0.7f, 0.7f, 0.7f);
            item(AstralArms.PIKE_MODEL.get(), e, pose, buffers, 0xF000F0);
            pose.popPose();
        }
    }
}
