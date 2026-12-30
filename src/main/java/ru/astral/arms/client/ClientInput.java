package ru.astral.arms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.astral.arms.AstralArms;
import ru.astral.arms.Net;
import ru.astral.arms.item.AstralWeapon;

/** Turns mouse buttons and Z into packets while one of the weapons is held. */
@Mod.EventBusSubscriber(modid = AstralArms.ID, value = Dist.CLIENT)
public final class ClientInput {
    private static boolean useHeld;

    private static void send(Net.Action action) {
        Net.CHANNEL.sendToServer(new Net.Press(action));
    }

    @SubscribeEvent
    public static void click(InputEvent.InteractionKeyMappingTriggered e) {
        var player = Minecraft.getInstance().player;
        if (player == null || !(player.getMainHandItem().getItem() instanceof AstralWeapon w)) return;
        if (e.isAttack() && w.customAttack()) {
            send(Net.Action.PRIMARY);
        } else if (e.isUseItem() && w.customUse()) {
            if (e.getHand() == InteractionHand.MAIN_HAND && !useHeld) {
                useHeld = true;
                send(Net.Action.SECONDARY);
            }
        } else if (e.isPickBlock() && w.customPick()) {
            send(Net.Action.MIDDLE);
        } else {
            return;
        }
        e.setSwingHand(false);
        e.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.player == null) return;
        if (!mc.options.keyUse.isDown()) useHeld = false;
        while (ClientSetup.ABILITY.consumeClick()) send(Net.Action.ABILITY);
    }
}
