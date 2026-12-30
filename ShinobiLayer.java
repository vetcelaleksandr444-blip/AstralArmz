package ru.astral.arms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import ru.astral.arms.AstralArms;

/** Chakra tails, sage eyes and the rasengan orb on players. */
public class ShinobiLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final int SEGMENTS = 7;
    private static final double SEGMENT_LENGTH = 0.22;

    public ShinobiLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partial, float age, float headYaw, float headPitch) {
        ClientShinobi.State state = ClientShinobi.get(player.getId());
        var level = Minecraft.getInstance().level;
        if (state == null || level == null || player.isInvisible() || !state.msg().headband()) return;

        var msg = state.msg();
        long passed = level.getGameTime() - state.received();
        boolean cloak = msg.cloak() > passed;
        boolean sage = msg.sage() > passed;
        boolean rasengan = msg.rasengan() > 0;
        if (!cloak && !sage && !rasengan) return;

        VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
        if (cloak) tails(pose, vc, Math.min(9, msg.tails()), age);
        if (sage) eyes(pose, vc, age);
        if (rasengan) orb(pose, vc, player.getMainArm(), age);
    }

    // Модель игрока: ось Y смотрит вниз, спина в сторону +Z, 1.0 = один блок
    private void tails(PoseStack pose, VertexConsumer vc, int count, float age) {
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        Matrix4f m = pose.last().pose();
        for (int tail = 0; tail < count; tail++) {
            double fan = (tail - (count - 1) / 2.0) * 0.19;
            Vec3 from = new Vec3(0, 0.65, 0.14);
            for (int s = 0; s < SEGMENTS; s++) {
                double wave = Math.sin(age * 0.12 + tail * 0.63 + s * 0.42) * 0.25 * (0.35 + s * 0.12);
                double yaw = fan + wave;
                double up = 0.1 + s * 0.17 + wave * 0.5;
                Vec3 to = from.add(new Vec3(Math.sin(yaw) * Math.cos(up), -Math.sin(up),
                        Math.cos(yaw) * Math.cos(up)).scale(SEGMENT_LENGTH));
                double width = 0.085 - s * 0.009;
                boolean tip = s >= SEGMENTS - 2;
                Draw.beam(vc, m, from, to, width, 255, tip ? 205 : 115, tip ? 70 : 20, 150);
                from = to;
            }
        }
        pose.popPose();
    }

    private void eyes(PoseStack pose, VertexConsumer vc, float age) {
        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        Matrix4f m = pose.last().pose();
        int alpha = (int) (255 * (0.72 + 0.18 * Math.sin(age * 0.08)));
        double z = -0.29;
        for (double x : new double[]{-0.125, 0.125}) {
            Draw.quad(vc, m, new Vec3(x - 0.06, -0.26, z), new Vec3(x + 0.06, -0.26, z),
                    new Vec3(x + 0.06, -0.2, z), new Vec3(x - 0.06, -0.2, z), 255, 175, 30, alpha);
        }
        pose.popPose();
    }

    private void orb(PoseStack pose, VertexConsumer vc, HumanoidArm arm, float age) {
        pose.pushPose();
        (arm == HumanoidArm.RIGHT ? getParentModel().rightArm : getParentModel().leftArm).translateAndRotate(pose);
        pose.translate(arm == HumanoidArm.RIGHT ? -0.06 : 0.06, 0.8, 0);
        float pulse = 1f + 0.045f * (float) Math.sin(age * 0.35f);
        pose.scale(pulse, pulse, pulse);
        cube(pose, vc, 0.09, 235, 255, 255, 230);
        pose.mulPose(com.mojang.math.Axis.YP.rotation(age * 0.22f));
        cube(pose, vc, 0.15, 70, 180, 255, 90);
        pose.mulPose(com.mojang.math.Axis.XP.rotation(age * 0.22f));
        cube(pose, vc, 0.19, 50, 140, 255, 60);
        pose.popPose();
    }

    private static void cube(PoseStack pose, VertexConsumer vc, double h, int r, int g, int b, int a) {
        Matrix4f m = pose.last().pose();
        Vec3[] p = new Vec3[8];
        for (int i = 0; i < 8; i++)
            p[i] = new Vec3((i & 1) == 0 ? -h : h, (i & 2) == 0 ? -h : h, (i & 4) == 0 ? -h : h);
        int[][] faces = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
        for (int[] f : faces) Draw.quad(vc, m, p[f[0]], p[f[1]], p[f[2]], p[f[3]], r, g, b, a);
    }

    @Mod.EventBusSubscriber(modid = AstralArms.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Register {
        @SubscribeEvent
        public static void addLayers(EntityRenderersEvent.AddLayers e) {
            for (String skin : e.getSkins()) {
                PlayerRenderer renderer = e.getSkin(skin);
                if (renderer != null) renderer.addLayer(new ShinobiLayer(renderer));
            }
        }
    }
}
