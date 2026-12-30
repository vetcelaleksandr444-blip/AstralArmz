package ru.astral.arms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.astral.arms.AstralArms;
import ru.astral.arms.entity.LightDrone;
import ru.astral.arms.entity.SpaceRift;
import ru.astral.arms.logic.TimeStop;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** JoJo-style visuals: a negative flash, a colour grade, gears, a giant clock, frozen animations. */
@Mod.EventBusSubscriber(modid = AstralArms.ID, value = Dist.CLIENT)
public final class ClientTimeStop {
    private static final ResourceLocation INVERT = new ResourceLocation("shaders/post/invert.json");
    private static final ResourceLocation GEAR = new ResourceLocation(AstralArms.ID, "textures/particle/big_gear.png");
    private static final ResourceLocation CLOCK = new ResourceLocation(AstralArms.ID, "textures/particle/clock.png");

    private static UUID caster;
    private static BlockPos center;
    private static AABB box;
    private static int ticks;
    private static boolean inverted;
    private static int age;             // ticks since the stop began
    private static ResourceLocation applied;
    private static final ResourceLocation GRADE = new ResourceLocation("shaders/post/astralarms_timestop.json");
    private static final Set<Entity> frozen = new HashSet<>();

    public static void receive(UUID who, BlockPos pos, int remaining) {
        if (remaining <= 0) {
            stop();
            return;
        }
        if (ticks <= 0) age = 0;
        caster = who;
        center = pos;
        ticks = remaining;
        int w = TimeStop.HALF_WIDTH, h = TimeStop.HALF_HEIGHT;
        box = new AABB(pos.getX() - w, pos.getY() - h, pos.getZ() - w, pos.getX() + w, pos.getY() + h, pos.getZ() + w);
    }

    private static void stop() {
        ticks = 0;
        frozen.forEach(e -> e.canUpdate(true));
        frozen.clear();
        if (inverted) {
            Minecraft.getInstance().gameRenderer.shutdownEffect();
            inverted = false;
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || ticks <= 0 || mc.level == null || mc.player == null || mc.isPaused()) return;
        if (--ticks <= 0 || !box.intersects(mc.player.getBoundingBox().inflate(64))) {
            stop();
            return;
        }
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof Player || e instanceof SpaceRift || e instanceof LightDrone) continue;
            if (e instanceof Projectile && e.tickCount < 4) continue;
            if (box.contains(e.position()) && frozen.add(e)) e.canUpdate(false);
        }
        boolean inside = box.contains(mc.player.position());
        // A short negative flash while the dome bursts out, then the softer grade.
        ResourceLocation wanted = ++age < 14 ? INVERT : GRADE;
        if (inside && (mc.gameRenderer.currentEffect() == null || !wanted.equals(applied))) {
            mc.gameRenderer.loadEffect(wanted);
            applied = wanted;
            inverted = true;
        } else if (!inside && inverted) {
            mc.gameRenderer.shutdownEffect();
            inverted = false;
        }
        if (inside) {
            var r = mc.level.random;
            for (int i = 0; i < 3; i++) {
                mc.level.addParticle(AstralArms.P_GEAR.get(),
                        mc.player.getX() + (r.nextDouble() - 0.5) * 24,
                        mc.player.getY() + r.nextDouble() * 9,
                        mc.player.getZ() + (r.nextDouble() - 0.5) * 24, 0, 0, 0);
            }
        }
    }

    @SubscribeEvent
    public static void livingTick(LivingEvent.LivingTickEvent e) {
        if (ticks > 0 && e.getEntity().level().isClientSide && frozen.contains(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { stop(); }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (ticks <= 0 || event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        PoseStack pose = event.getPoseStack();
        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        float time = mc.level.getGameTime() + event.getPartialTick();
        float spin = ticks * 1.5f;   // the gears slowly turn backwards

        pose.pushPose();
        pose.translate(center.getX() + 0.5 - cam.x, center.getY() - cam.y, center.getZ() + 0.5 - cam.z);

        // Giant clock in the sky.
        pose.pushPose();
        pose.translate(0, 18, 0);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.mulPose(Axis.ZP.rotationDegrees(spin));
        Draw.texturedSquare(buffers.getBuffer(RenderType.entityTranslucent(CLOCK)), pose.last().pose(), pose.last().normal(), 14, 200);
        pose.popPose();

        Random r = new Random(center.asLong());
        for (int i = 0; i < 22; i++) {
            double angle = i * Math.PI * 2 / 22 + r.nextDouble() * 0.3;
            double dist = 12 + r.nextDouble() * 30;
            pose.pushPose();
            pose.translate(Math.cos(angle) * dist, 2 + r.nextDouble() * 16 + Math.sin(time * 0.02 + i) * 0.2, Math.sin(angle) * dist);
            pose.mulPose(Axis.YP.rotationDegrees((float) (90 - Math.toDegrees(angle))));
            pose.mulPose(Axis.ZP.rotationDegrees(i % 2 == 0 ? spin * 2 : -spin * 2));
            Draw.texturedSquare(buffers.getBuffer(RenderType.entityTranslucent(GEAR)), pose.last().pose(), pose.last().normal(),
                    1.2f + r.nextFloat() * 3f, 220);
            pose.popPose();
        }
        pose.popPose();
        buffers.endBatch(RenderType.entityTranslucent(CLOCK));
        buffers.endBatch(RenderType.entityTranslucent(GEAR));
    }
}
