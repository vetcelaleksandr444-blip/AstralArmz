package ru.astral.arms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import ru.astral.arms.AstralArms;
import ru.astral.arms.Net;
import ru.astral.arms.logic.Fx;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Temporary world effects requested by the server: domes, chains, water, sand. */
@Mod.EventBusSubscriber(modid = AstralArms.ID, value = Dist.CLIENT)
public final class ClientFx {
    private static final class Active {
        final Net.FxMsg m;
        int age;
        Active(Net.FxMsg m) { this.m = m; }
    }

    private static final List<Active> LIST = new ArrayList<>();

    public static void receive(Net.FxMsg m) {
        if (m.duration() <= 0) {
            LIST.removeIf(a -> a.m.type() == m.type() && a.m.entity() == m.entity());
            return;
        }
        if (m.type() == Fx.Type.ANCHOR || m.type() == Fx.Type.ORBS) {
            LIST.removeIf(a -> a.m.type() == m.type() && a.m.entity() == m.entity());
        }
        LIST.add(new Active(m));
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { LIST.clear(); }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        var mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null || mc.isPaused()) return;
        var r = mc.level.random;
        LIST.removeIf(a -> ++a.age >= a.m.duration());
        for (Active a : LIST) {
            Vec3 c = a.m.from();
            switch (a.m.type()) {
                case STORM -> {
                    var sand = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState());
                    for (int i = 0; i < 40; i++) {
                        double ang = r.nextDouble() * Math.PI * 2, d = 1 + r.nextDouble() * (a.m.radius() - 1);
                        mc.level.addParticle(sand, c.x + Math.cos(ang) * d, c.y + r.nextDouble() * 4, c.z + Math.sin(ang) * d,
                                -Math.sin(ang) * 4, 1, Math.cos(ang) * 4);
                    }
                }
                case STRIP -> {
                    var dust = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState());
                    for (int i = 0; i < 6; i++) {
                        Vec3 p = c.lerp(a.m.to(), r.nextDouble());
                        mc.level.addParticle(dust, p.x + r.nextGaussian() * 0.25, p.y + 0.3, p.z + r.nextGaussian() * 0.25, 0, 0, 0);
                    }
                }
                case WATERFALL -> {
                    for (int i = 0; i < 25; i++) {
                        mc.level.addParticle(ParticleTypes.SPLASH, c.x + r.nextGaussian() * 0.6, c.y + r.nextDouble() * 3.5,
                                c.z + r.nextGaussian() * 0.6, 0, -0.2, 0);
                    }
                }
                case PORTAL -> {
                    for (int i = 0; i < 12; i++) {
                        mc.level.addParticle(ParticleTypes.PORTAL, c.x, c.y - 0.5, c.z, r.nextGaussian(), r.nextGaussian(), r.nextGaussian());
                    }
                }
                default -> {}
            }
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (LIST.isEmpty() || event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        PoseStack pose = event.getPoseStack();
        Vec3 cam = event.getCamera().getPosition();
        float partial = event.getPartialTick();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        for (Active a : LIST) draw(mc, a, pose, buffers, partial);
        pose.popPose();
        buffers.endBatch();
    }

    private static void draw(Minecraft mc, Active a, PoseStack pose, MultiBufferSource buffers, float partial) {
        Net.FxMsg m = a.m;
        float age = a.age + partial;
        float left = Mth.clamp(1 - age / m.duration(), 0, 1);
        Entity bound = m.entity() >= 0 ? mc.level.getEntity(m.entity()) : null;
        Matrix4f mat = pose.last().pose();
        switch (m.type()) {
            case TIME_DOME -> {
                // Bursts out of the caster, overshoots, then settles as a faint shell at the border.
                float grow = Mth.clamp(age / 24f, 0, 1);
                float radius = m.radius() * (1 - (1 - grow) * (1 - grow) * (1 - grow));
                int alpha = (int) Mth.lerp(Mth.clamp((age - 18) / 25f, 0, 1), 150, 22);
                VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
                sphere(vc, mat, m.from(), radius, 32, 16, 110, 150, 255, alpha / 2);
                wire(vc, mat, m.from(), radius * 1.002f, 16, 9, 0.05 + 0.25 * (1 - grow), 210, 190, 255, Math.min(255, alpha * 2), age * 0.01);
                if (age < 30) sphere(vc, mat, m.from(), radius * 0.72f, 24, 12, 255, 225, 150, (int) (90 * (1 - age / 30f)));
            }
            case WEB -> {
                VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
                float radius = m.radius() * Mth.clamp(age / 6f, 0, 1);
                Vec3 c = m.from();
                wire(vc, mat, c, radius, 14, 8, 0.03, 170, 80, 255, 200, age * 0.03);
                for (int i = 0; i < 10; i++) {
                    double ang = i * Math.PI / 5 + age * 0.02;
                    Draw.beam(vc, mat, c.add(0, 0.1, 0), c.add(Math.cos(ang) * radius, 0.1 + (i % 3) * 1.5, Math.sin(ang) * radius), 0.02, 255, 200, 90, 180);
                }
            }
            case CHAIN -> {
                Vec3 from = bound == null ? m.from() : handOf(bound, partial);
                float k = age / m.duration();
                float reach = k < 0.35f ? k / 0.35f : k > 0.7f ? (1 - k) / 0.3f : 1;
                Vec3 to = from.lerp(m.to(), Mth.clamp(reach, 0, 1));
                Vec3 d = to.subtract(from);
                int links = Math.max(1, (int) (d.length() / 0.35));
                for (int i = 0; i < links; i++) {
                    Vec3 p = from.add(d.scale((i + 0.5) / links));
                    oriented(mc, pose, buffers, AstralArms.LINK_MODEL.get(), p, d, i % 2 * 90, 0.55f);
                }
                oriented(mc, pose, buffers, AstralArms.CORE_MODEL.get(), to, d, age * 30, 0.8f);
                Draw.beam(buffers.getBuffer(RenderType.lightning()), pose.last().pose(), from, to, 0.025, 150, 70, 255, 160);
            }
            case ARC -> {
                Vec3 c = bound == null ? m.to() : bound.getPosition(partial).add(0, 1, 0);
                float yaw = bound == null ? 0 : bound.getViewYRot(partial);
                double base = Math.toRadians(yaw + 90);
                double head = base - 1.4 + 2.8 * Mth.clamp(age / (m.duration() * 0.8f), 0, 1);
                VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
                Vec3 prev = null;
                for (double ang = base - 1.4; ang <= head; ang += 0.18) {
                    Vec3 p = c.add(Math.cos(ang) * m.radius(), Math.sin((ang - base) * 2) * 0.3, Math.sin(ang) * m.radius());
                    if (prev != null) Draw.beam(vc, mat, prev, p, 0.09, 180, 100, 255, (int) (220 * left));
                    prev = p;
                }
                Vec3 tip = c.add(Math.cos(head) * m.radius(), Math.sin((head - base) * 2) * 0.3, Math.sin(head) * m.radius());
                oriented(mc, pose, buffers, AstralArms.CORE_MODEL.get(), tip, new Vec3(0, 1, 0), age * 40, 0.8f);
                Draw.beam(buffers.getBuffer(RenderType.lightning()), pose.last().pose(), c, tip, 0.03, 150, 70, 255, 200);
            }
            case ANCHOR -> {
                if (bound == null || !bound.isAlive()) return;
                Vec3 p = bound.getPosition(partial).add(0, bound.getBbHeight() + 0.45, 0);
                oriented(mc, pose, buffers, AstralArms.CORE_MODEL.get(), p, new Vec3(0, 1, 0), age * 12, 0.3f);
                ring(buffers.getBuffer(RenderType.lightning()), pose.last().pose(), p.add(0, -bound.getBbHeight() * 0.5 - 0.45, 0),
                        bound.getBbWidth() * 0.75f, 0.035, 170, 80, 255, 190);
            }
            case ORBS -> {
                if (bound == null) return;
                Vec3 c = bound.getPosition(partial);
                for (int i = 0; i < 5; i++) {
                    double ang = age * 0.13 + i * Math.PI * 2 / 5;
                    Vec3 p = c.add(Math.cos(ang) * m.radius(), 0.8 + Math.sin(age * 0.11 + i * 1.7) * 0.4, Math.sin(ang) * m.radius());
                    oriented(mc, pose, buffers, AstralArms.ORB_MODEL.get(), p, new Vec3(0, 1, 0), age * 9 + i * 40, 0.55f);
                }
            }
            case WAVE -> {
                VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
                float radius = 0.4f + m.radius() * (1 - left);
                ring(vc, mat, m.from(), radius, 0.12, 60, 160, 255, (int) (220 * left));
                ring(vc, mat, m.from().add(0, 0.25, 0), radius * 0.7f, 0.05, 200, 240, 255, (int) (220 * left));
            }
            case WATERFALL -> {
                VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
                Random r = new Random(a.hashCode());
                for (int i = 0; i < 26; i++) {
                    double ang = r.nextDouble() * Math.PI * 2, d = r.nextDouble() * m.radius();
                    double top = 4 - ((age * 0.35 + r.nextDouble() * 4) % 4);
                    Vec3 p = m.from().add(Math.cos(ang) * d, top, Math.sin(ang) * d);
                    Draw.beam(vc, mat, p, p.add(0, Math.max(-1.1, -top), 0), 0.07, 70, 170, 255, (int) (200 * Math.min(1, left * 3)));
                }
                ring(vc, mat, m.from().add(0, 0.1, 0), m.radius() * (1.8f - left), 0.1, 200, 240, 255, (int) (230 * left));
            }
            case BURST -> {
                VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
                float radius = m.radius() * (1 - left * left);
                sphere(vc, mat, m.from(), radius, 20, 10, 140, 60, 255, (int) (120 * left));
                wire(vc, mat, m.from(), radius * 1.05f, 8, 6, 0.05, 255, 210, 110, (int) (255 * left), age * 0.1);
            }
            case PORTAL -> {
                VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
                for (int i = 0; i < 4; i++) {
                    ring(vc, mat, m.from().add(0, -0.9 + i * 0.6, 0), m.radius() * left * (0.6f + 0.15f * i), 0.06, 170, 90, 255, 220);
                }
            }
            case STORM -> {
                VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
                for (int i = 0; i < 5; i++) {
                    ring(vc, mat, m.from().add(0, 0.2 + i * 0.8, 0), m.radius() * (0.35f + 0.16f * i), 0.08, 160, 120, 50, 90);
                }
                for (int i = 0; i < 24; i++) {
                    double ang = age * (0.25 - (i % 3) * 0.04) + i * 1.9, d = 1.2 + (i % 6);
                    Vec3 p = m.from().add(Math.cos(ang) * d, 0.3 + (i % 8) * 0.5, Math.sin(ang) * d);
                    oriented(mc, pose, buffers, AstralArms.SHARD_MODEL.get(), p, new Vec3(1, 1, 0), age * 25 + i * 30, 0.6f);
                }
            }
            default -> {}
        }
    }

    private static Vec3 handOf(Entity e, float partial) {
        Vec3 look = e.getViewVector(partial);
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        return e.getEyePosition(partial).add(look.scale(0.6)).add(right.scale(0.35)).add(0, -0.35, 0);
    }

    /** Draws a prop model whose +Y axis points along dir. */
    private static void oriented(Minecraft mc, PoseStack pose, MultiBufferSource buffers, Item item, Vec3 at, Vec3 dir, float roll, float scale) {
        float yaw = (float) (Math.atan2(-dir.x, dir.z) * 180 / Math.PI);
        float pitch = (float) (-Math.atan2(dir.y, dir.horizontalDistance()) * 180 / Math.PI);
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.mulPose(Axis.XP.rotationDegrees(pitch + 90));
        pose.mulPose(Axis.YP.rotationDegrees(roll));
        pose.scale(scale, scale, scale);
        mc.getItemRenderer().renderStatic(new ItemStack(item), ItemDisplayContext.FIXED, 0xF000F0, OverlayTexture.NO_OVERLAY,
                pose, buffers, mc.level, 0);
        pose.popPose();
    }

    private static Vec3 point(Vec3 c, double r, double lon, double lat) {
        return c.add(Math.cos(lat) * Math.cos(lon) * r, Math.sin(lat) * r, Math.cos(lat) * Math.sin(lon) * r);
    }

    private static void sphere(VertexConsumer vc, Matrix4f m, Vec3 c, float r, int lons, int lats, int red, int g, int b, int alpha) {
        for (int i = 0; i < lons; i++) {
            for (int j = 0; j < lats; j++) {
                double a0 = i * 2 * Math.PI / lons, a1 = (i + 1) * 2 * Math.PI / lons;
                double b0 = -Math.PI / 2 + j * Math.PI / lats, b1 = -Math.PI / 2 + (j + 1) * Math.PI / lats;
                Draw.quad(vc, m, point(c, r, a0, b0), point(c, r, a1, b0), point(c, r, a1, b1), point(c, r, a0, b1), red, g, b, alpha);
            }
        }
    }

    private static void wire(VertexConsumer vc, Matrix4f m, Vec3 c, float r, int lons, int lats, double width,
                             int red, int g, int b, int alpha, double spin) {
        for (int i = 0; i < lons; i++) {
            for (int j = 0; j < lats; j++) {
                double a0 = i * 2 * Math.PI / lons + spin, a1 = (i + 1) * 2 * Math.PI / lons + spin;
                double b0 = -Math.PI / 2 + j * Math.PI / lats, b1 = -Math.PI / 2 + (j + 1) * Math.PI / lats;
                Draw.beam(vc, m, point(c, r, a0, b0), point(c, r, a0, b1), width, red, g, b, alpha);
                if (j > 0) Draw.beam(vc, m, point(c, r, a0, b0), point(c, r, a1, b0), width, red, g, b, alpha);
            }
        }
    }

    private static void ring(VertexConsumer vc, Matrix4f m, Vec3 c, float r, double width, int red, int g, int b, int alpha) {
        for (int i = 0; i < 24; i++) {
            double a0 = i * Math.PI / 12, a1 = (i + 1) * Math.PI / 12;
            Draw.beam(vc, m, point(c, r, a0, 0), point(c, r, a1, 0), width, red, g, b, alpha);
        }
    }
}
