package ru.astral.arms.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.astral.arms.AstralArms;
import ru.astral.arms.Net;

import java.util.HashMap;
import java.util.Map;

/** Last known shinobi state of every visible player. Part 2 renders from this. */
@Mod.EventBusSubscriber(modid = AstralArms.ID, value = Dist.CLIENT)
public final class ClientShinobi {
    public record State(Net.ShinobiSync msg, long received) {}

    private static final Map<Integer, State> STATES = new HashMap<>();

    public static void receive(Net.ShinobiSync msg) {
        var level = Minecraft.getInstance().level;
        if (level != null) STATES.put(msg.entity(), new State(msg, level.getGameTime()));
    }

    public static State get(int entityId) { return STATES.get(entityId); }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { STATES.clear(); }
}
