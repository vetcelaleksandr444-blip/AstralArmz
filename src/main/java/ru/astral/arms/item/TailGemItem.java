package ru.astral.arms.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import ru.astral.arms.logic.Combat;
import ru.astral.arms.shinobi.ShinobiCapability;
import ru.astral.arms.shinobi.ShinobiData;
import ru.astral.arms.shinobi.ShinobiSkills;

/** Opens one more tail, up to 8 gems (9 tails). Needs the headband. */
public class TailGemItem extends Item {
    public TailGemItem() { super(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant()); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.consume(stack);
        ShinobiData d = ShinobiCapability.get(p).orElse(null);
        if (d == null) return InteractionResultHolder.fail(stack);
        if (!d.headband) {
            ShinobiSkills.message(p, "msg.astralarms.no_headband");
            return InteractionResultHolder.fail(stack);
        }
        if (d.gems >= ShinobiData.MAX_GEMS) {
            ShinobiSkills.message(p, "msg.astralarms.all_tails");
            return InteractionResultHolder.fail(stack);
        }
        d.gems++;
        if (!p.isCreative()) stack.shrink(1);
        p.displayClientMessage(Component.translatable("msg.astralarms.tails", d.tails()), true);
        Combat.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 2f, 0.6f);
        ShinobiSkills.sync(p);
        return InteractionResultHolder.consume(stack);
    }
}
