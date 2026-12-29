package ru.astral.arms.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import ru.astral.arms.AstralArms;

@Mod.EventBusSubscriber(modid = AstralArms.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    public static final KeyMapping ABILITY = new KeyMapping("key.astralarms.ability",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, "key.categories.astralarms");

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent e) { e.register(ABILITY); }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(AstralArms.RIFT.get(), Renderers.Rift::new);
        e.registerEntityRenderer(AstralArms.BOLT.get(), Renderers.Bolt::new);
        e.registerEntityRenderer(AstralArms.DRONE.get(), Renderers.Drone::new);
        e.registerEntityRenderer(AstralArms.PIKE.get(), Renderers.Pike::new);
    }

    @SubscribeEvent
    public static void particles(RegisterParticleProvidersEvent e) {
        e.registerSpriteSet(AstralArms.P_GEAR.get(), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                new Particles.Gear(level, x, y, z, sprites));
        e.registerSpriteSet(AstralArms.P_SLASH.get(), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                new Particles.Slash(level, x, y, z, sprites));
        e.registerSpriteSet(AstralArms.P_FLAME.get(), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                new Particles.Flame(level, x, y, z, dx, dy, dz, sprites));
    }
}
