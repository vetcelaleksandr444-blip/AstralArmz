package ru.astral.arms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import ru.astral.arms.logic.Fx;

/** First person animations of the new weapons. */
public final class HandAnim {
    private static Fx.Anim current;
    private static long start;

    public static void start(int entityId, Fx.Anim anim) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.player.getId() != entityId) return;
        current = anim;
        start = mc.level.getGameTime();
    }

    public static boolean apply(PoseStack pose, LocalPlayer player, HumanoidArm arm, float partial, float equip) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.translate(side * 0.56, -0.52 - equip * 0.6, -0.72);
        if (current == null || arm != player.getMainArm()) return true;
        int length = switch (current) {
            case CHOP, SLAM -> 9;
            case SWEEP, FLIP -> 8;
            default -> 6;
        };
        float t = (player.level().getGameTime() - start + partial) / length;
        if (t >= 1) return true;
        float wave = Mth.sin(t * Mth.PI);
        switch (current) {
            case CHOP -> {          // raise high, then bring down hard
                float angle = t < 0.35f ? 70 * (t / 0.35f) : t < 0.65f ? 70 - 180 * ((t - 0.35f) / 0.3f) : -110 * (1 - (t - 0.65f) / 0.35f);
                pose.translate(-side * 0.25 * wave, 0.25 * wave, 0);
                pose.mulPose(Axis.XP.rotationDegrees(angle));
            }
            case THRUST, JAB -> {
                pose.translate(-side * 0.25 * wave, 0.12 * wave, -0.6 * wave);
                pose.mulPose(Axis.XP.rotationDegrees(-60 * wave));
            }
            case SWEEP -> {
                pose.translate(side * Mth.cos(t * Mth.PI) * 0.6 - side * 0.4, 0.15 * wave, -0.25 * wave);
                pose.mulPose(Axis.ZP.rotationDegrees(side * 80 * wave));
                pose.mulPose(Axis.YP.rotationDegrees(side * (60 - 140 * t) * wave));
            }
            case SLAM -> {
                pose.translate(-side * 0.3 * wave, 0.3 * Mth.sin(t * Mth.TWO_PI), -0.7 * wave);
                pose.mulPose(Axis.XP.rotationDegrees(t < 0.4f ? 60 * t / 0.4f : -100 * wave));
            }
            case FLICK -> {
                pose.translate(-side * 0.2 * wave, 0.1 * wave, -0.2 * wave);
                pose.mulPose(Axis.ZP.rotationDegrees(side * 130 * wave));
            }
            case SHOVE -> pose.translate(-side * 0.35 * wave, 0.15 * wave, -0.85 * wave);
            case FLIP -> pose.mulPose(Axis.ZP.rotationDegrees(side * 360 * t));
        }
        return true;
    }
}
