package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

// The crate of ballast. Used on a track it puts ballast under it: under that block of track, or under the
// whole of a curve. Anywhere else, and while sneaking, it is placed like any block.
//
// A crate is used up bit by bit, and has a bar that shows how much is left, like a tool. Crates stack all the
// same: it is the first of the stack that is being used, and when that is empty the next one is begun.
public class BallastCrateItem extends BlockItem {
    public BallastCrateItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();

        BlockState state = level.getBlockState(pos);
        boolean sneaking = player != null && player.isSecondaryUseActive();
        if (sneaking || !state.hasProperty(TrackBlock.BALLAST)) return super.useOn(context);
        if (TrackBallast.isOn(state)) return InteractionResult.CONSUME;

        if (!level.isClientSide) {
            if (player != null && !player.isCreative() && !take(player, context.getItemInHand(), TrackBallast.length(level, pos))) {
                player.displayClientMessage(Component.translatable("message.ashenrail.ballast.not_enough"), true);
                return InteractionResult.CONSUME;
            }
            TrackBallast.set(level, pos, true);
            level.playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 1.0f, 0.8f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // ---- what is left in it ----------------------------------------------------------------

    // How much of the first crate of a stack is gone. (It is kept where the game looks for the state of the
    // block an item places, and so a crate that is set down and taken up again is no fuller.)
    private static int used(ItemStack stack) {
        CompoundTag block = stack.getTagElement(BLOCK_STATE_TAG);
        return block == null ? 0 : BallastCrateBlock.USED.getValue(block.getString(BallastCrateBlock.USED.getName())).orElse(0);
    }

    private static void setUsed(ItemStack stack, int used) {
        // (a full crate has no tag at all: it would not stack with new ones)
        if (used == 0) stack.removeTagKey(BLOCK_STATE_TAG);
        else stack.getOrCreateTagElement(BLOCK_STATE_TAG).putString(BallastCrateBlock.USED.getName(), String.valueOf(used));
    }

    private static int left(ItemStack stack) {
        return stack.getCount() * BallastCrateBlock.CAPACITY - used(stack);
    }

    // Takes ballast for so many blocks of track from the crates in hand, and then from the others the player
    // has. False, and nothing is taken, if it is not enough.
    private static boolean take(Player player, ItemStack inHand, int blocks) {
        List<ItemStack> crates = new ArrayList<>(List.of(inHand));
        for (ItemStack stack : player.getInventory().items) {
            if (stack != inHand && stack.is(inHand.getItem())) crates.add(stack);
        }
        if (crates.stream().mapToInt(BallastCrateItem::left).sum() < blocks) return false;

        for (ItemStack stack : crates) {
            int taken = Math.min(blocks, left(stack)), used = used(stack) + taken;
            blocks -= taken;
            stack.shrink(used / BallastCrateBlock.CAPACITY);
            if (!stack.isEmpty()) setUsed(stack, used % BallastCrateBlock.CAPACITY);
        }
        return true;
    }

    // Set down, it is the first crate of the stack that goes: the ones left are full.
    @Override
    public InteractionResult place(BlockPlaceContext context) {
        ItemStack stack = context.getItemInHand();
        int before = stack.getCount();
        InteractionResult result = super.place(context);
        if (stack.getCount() < before && !stack.isEmpty()) setUsed(stack, 0);
        return result;
    }

    private static float full(ItemStack stack) {
        return 1.0f - (float) used(stack) / BallastCrateBlock.CAPACITY;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return used(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0f * full(stack));
    }

    // (green to red, as on tools)
    @Override
    public int getBarColor(ItemStack stack) {
        return Mth.hsvToRgb(full(stack) / 3.0f, 1.0f, 1.0f);
    }
}
