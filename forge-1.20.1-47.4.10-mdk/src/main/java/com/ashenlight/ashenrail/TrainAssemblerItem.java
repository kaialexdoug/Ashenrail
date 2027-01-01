package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

// The train assembler in the hand. It is linked to a stretch of track before it is placed:
//   - right-click a track: hazard plates appear on it, pointing the way the player looks, which is the
//     way the cars that are built there will point. The item glints. Another track, or the same one
//     from another side, links it to that instead.
//   - then place it, no further than 15 blocks from the plates
//   - sneak + right-click drops the link
public class TrainAssemblerItem extends BlockItem {
    private static final String LINK = "LinkedTrack";
    private static final String DIMENSION = "LinkDimension";

    // how often the track it is linked to is looked at, to see whether it is still there
    private static final int CHECK_EVERY = 20;

    public TrainAssemblerItem(Block block, Properties properties) {
        super(block, properties);
    }

    public static boolean isLinked(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(LINK);
    }

    // the track this stack is linked to, if it is an assembler's and the track is in this level
    public static AssemblyTrack link(ItemStack stack, Level level) {
        if (!(stack.getItem() instanceof TrainAssemblerItem) || !isLinked(stack)) return null;

        CompoundTag tag = stack.getTag();
        if (!level.dimension().location().toString().equals(tag.getString(DIMENSION))) return null;
        return AssemblyTrack.fromTag(tag.getCompound(LINK));
    }

    private static void setLink(ItemStack stack, Level level, AssemblyTrack track) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.put(LINK, track.toTag());
        tag.putString(DIMENSION, level.dimension().location().toString());
    }

    private static void clearLink(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) return;

        tag.remove(LINK);
        tag.remove(DIMENSION);
        // (an empty tag would stop this stack merging with others)
        if (tag.isEmpty()) stack.setTag(null);
    }

    private static void tell(Level level, Player player, String message) {
        if (!level.isClientSide && player != null) player.displayClientMessage(Component.translatable("message.ashenrail.assembler." + message), true);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return isLinked(stack) || super.isFoil(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();

        if (isLinked(stack) && player != null && player.isSecondaryUseActive()) {
            clearLink(stack);
            tell(level, player, "unlinked");
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        Block block = level.getBlockState(pos).getBlock();
        if (!(block instanceof TrackBlock) && !(block instanceof TrackFillerBlock)) return super.useOn(context);

        // (only the server knows the tracks: the item's tag, and with it the plates, comes from there)
        if (!level.isClientSide) {
            float yaw = player != null ? player.getYRot() : context.getHorizontalDirection().toYRot();
            Vec3 looking = Vec3.directionFromRotation(0.0f, yaw);

            TrackGraph graph = TrackGraph.get(level);
            TrackEdge edge = graph == null ? null
                    : TrainCarItem.trackAt(graph, level, pos, context.getClickLocation(), looking, block instanceof TrackBlock);
            if (edge == null) return InteractionResult.PASS;

            // the middle of the clicked track block, or the clicked spot on a curve
            Vec3 place = edge.isCurve() ? context.getClickLocation() : Vec3.atBottomCenterOf(pos);
            AssemblyTrack track = AssemblyTrack.clicked(level, edge, place, looking);
            if (track == null) {
                tell(level, player, "too_short");
                return InteractionResult.FAIL;
            }
            setLink(stack, level, track);
            tell(level, player, "linked");
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        Level level = context.getLevel();
        ItemStack stack = context.getItemInHand();

        AssemblyTrack track = link(stack, level);
        if (track == null) {
            tell(level, context.getPlayer(), "not_linked");
            return InteractionResult.FAIL;
        }
        if (!track.isInReach(context.getClickedPos())) {
            tell(level, context.getPlayer(), "too_far");
            return InteractionResult.FAIL;
        }

        // (the block takes the link over from the stack: see TrainAssemblerBlock.setPlacedBy)
        InteractionResult result = super.place(context);
        if (result.consumesAction()) clearLink(stack);
        return result;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (isLinked(stack) && player.isSecondaryUseActive()) {
            clearLink(stack);
            tell(level, player, "unlinked");
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return super.use(level, player, hand);
    }

    // while it is in hand, and its plates are to be seen, they follow what happens to the track
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slot, isSelected);
        if (level.isClientSide || !isLinked(stack) || level.getGameTime() % CHECK_EVERY != 0) return;

        boolean inHand = isSelected || (entity instanceof LivingEntity living && living.getOffhandItem() == stack);
        AssemblyTrack track = inHand ? link(stack, level) : null;
        if (track == null || !track.isLoaded(level)) return;

        AssemblyTrack now = track.again(level);
        if (now == null) {
            clearLink(stack);
            if (entity instanceof Player player) tell(level, player, "gone");
        } else if (!now.sameAs(track)) {
            setLink(stack, level, now);
        }
    }
}
