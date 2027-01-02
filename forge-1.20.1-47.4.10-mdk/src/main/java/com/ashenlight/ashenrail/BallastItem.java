package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

// A block of ballast. Used on a track it goes under that: one block under each block of track, and under a
// curve as many as it is long. Anywhere else, and while sneaking, it is placed like any block.
//
// In the other hand, while tracks are being laid, it goes under those (see TrackItem).
public class BallastItem extends BlockItem {
    private final BallastKind kind;

    public BallastItem(Block block, BallastKind kind, Properties properties) {
        super(block, properties);
        this.kind = kind;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();

        BlockState state = level.getBlockState(pos);
        if (player == null || player.isSecondaryUseActive() || !state.hasProperty(TrackBlock.BALLAST)) return super.useOn(context);
        if (state.getValue(TrackBlock.BALLAST) == this.kind) return InteractionResult.CONSUME;

        if (!level.isClientSide) this.layUnder(level, player, List.of(pos));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // server: the ballast in a player's other hand goes under tracks that they have just laid
    static void layFromOtherHand(Level level, Player player, List<BlockPos> tracks) {
        if (!(player.getOffhandItem().getItem() instanceof BallastItem ballast)) return;
        ballast.layUnder(level, player, tracks.stream().filter(pos -> !TrackBallast.isOn(level.getBlockState(pos))).toList());
    }

    // as far as what the player has of it goes
    private void layUnder(Level level, Player player, List<BlockPos> tracks) {
        BlockPos last = null;
        for (BlockPos pos : tracks) {
            if (!player.isCreative() && !this.take(player, TrackBallast.length(level, pos))) {
                player.displayClientMessage(Component.translatable("message.ashenrail.ballast.not_enough"), true);
                break;
            }
            // (the other kind comes out, if there was some)
            TrackBallast.takeUp(level, pos, player);
            TrackBallast.set(level, pos, this.kind);
            last = pos;
        }
        if (last != null) level.playSound(null, last, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 1.0f, 0.8f);
    }

    // Takes so many blocks from what the player has: first from the stack in their hand, and from that in the
    // other hand last of all, so that it stays there. False, and nothing is taken, if it is not enough.
    private boolean take(Player player, int blocks) {
        ItemStack inHand = player.getMainHandItem();
        List<ItemStack> stacks = new ArrayList<>(List.of(inHand));
        for (ItemStack stack : player.getInventory().items) {
            if (stack != inHand) stacks.add(stack);
        }
        stacks.add(player.getOffhandItem());
        stacks.removeIf(stack -> !stack.is(this));
        if (stacks.stream().mapToInt(ItemStack::getCount).sum() < blocks) return false;

        for (ItemStack stack : stacks) {
            int taken = Math.min(blocks, stack.getCount());
            blocks -= taken;
            stack.shrink(taken);
        }
        return true;
    }
}
