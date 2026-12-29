package ru.astral.arms.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

final class Draw {
    /** Double-sided coloured quad for the lightning render type. */
    static void quad(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int r, int g, int bl, int al) {
        for (Vec3 v : new Vec3[]{a, b, c, d, d, c, b, a}) {
            vc.vertex(m, (float) v.x, (float) v.y, (float) v.z).color(r, g, bl, al).endVertex();
        }
    }

    static void beam(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, double w, int r, int g, int bl, int al) {
        Vec3 dir = b.subtract(a).normalize();
        Vec3 s = dir.cross(Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize().scale(w);
        Vec3 t = dir.cross(s).normalize().scale(w);
        quad(vc, m, a.add(s), b.add(s), b.subtract(s), a.subtract(s), r, g, bl, al);
        quad(vc, m, a.add(t), b.add(t), b.subtract(t), a.subtract(t), r, g, bl, al);
    }

    static void texturedSquare(VertexConsumer vc, Matrix4f m, Matrix3f n, float h, int alpha) {
        float[][] p = {{-h, -h, 0, 1}, {h, -h, 1, 1}, {h, h, 1, 0}, {-h, h, 0, 0}};
        for (float[] v : p) {
            vc.vertex(m, v[0], v[1], 0).color(255, 255, 255, alpha).uv(v[2], v[3])
                    .overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                    .uv2(0xF000F0).normal(n, 0, 0, 1).endVertex();
        }
    }
}
