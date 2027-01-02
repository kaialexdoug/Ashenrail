package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;

// The track item, for plain track and for powered track. Besides placing track blocks, it
// joins tracks together, with track of its own kind:
//   - right-click a track block: that track is selected. The item glints, and the track is
//     outlined (see TrackSelectionOutline).
//   - then place a track block somewhere, or right-click a second track block: the two are
//     joined, with a line of plain track or with a curve - a slope, if one is higher than the
//     other (see TrackLinker)
//   - while a track is selected, a line of particles shows where that track would run
//   - sneak + right-click, or right-click the selected track again: the selection is dropped
//   - sneak + right-click with nothing selected places a track block as usual, even on a track
//     (on top of a track, looking across it, it is laid across that track: a crossing)
// Whatever is laid gets ballast under it at once, if that is in the player's other hand (see BallastItem).
public class TrackItem extends BlockItem {
    private static final String LINK_START = "LinkStart";
    private static final String LINK_DIMENSION = "LinkDimension";

    // the line of particles that shows a link before it is made: how often it is drawn again,
    // how far above the ground, and its colour: green for a straight line that can be laid, blue
    // for a curve that can, red for what cannot
    private static final int PREVIEW_EVERY = 4;
    private static final double PREVIEW_HEIGHT = 0.3d;
    private static final DustParticleOptions PREVIEW_STRAIGHT = new DustParticleOptions(new Vector3f(0.3f, 1.0f, 0.2f), 0.8f);
    private static final DustParticleOptions PREVIEW_CURVE = new DustParticleOptions(new Vector3f(0.35f, 0.95f, 1.0f), 0.8f);
    private static final DustParticleOptions PREVIEW_IMPOSSIBLE = new DustParticleOptions(new Vector3f(1.0f, 0.2f, 0.15f), 0.8f);

    public TrackItem(Block block, Properties properties) {
        super(block, properties);
    }

    public static boolean hasSelection(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(LINK_START);
    }

    // the track this stack has selected, if it is in this level
    public static BlockPos selection(ItemStack stack, Level level) {
        if (!(stack.getItem() instanceof TrackItem) || !hasSelection(stack)) return null;

        CompoundTag tag = stack.getTag();
        if (!level.dimension().location().toString().equals(tag.getString(LINK_DIMENSION))) return null;
        return NbtUtils.readBlockPos(tag.getCompound(LINK_START));
    }

    private static void select(ItemStack stack, Level level, BlockPos pos) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.put(LINK_START, NbtUtils.writeBlockPos(pos));
        tag.putString(LINK_DIMENSION, level.dimension().location().toString());
    }

    private static void clearSelection(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) return;

        tag.remove(LINK_START);
        tag.remove(LINK_DIMENSION);
        // an empty tag would stop this stack merging with untouched track items
        if (tag.isEmpty()) stack.setTag(null);
    }

    private static void tell(Player player, Component message) {
        if (player != null) player.displayClientMessage(message, true);
    }

    // the selected track is what makes the item glint
    @Override
    public boolean isFoil(ItemStack stack) {
        return hasSelection(stack) || super.isFoil(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();

        boolean selected = hasSelection(stack);

        if (selected && player != null && player.isSecondaryUseActive()) {
            clearSelection(stack);
            if (!level.isClientSide) tell(player, Component.translatable("message.ashenrail.track.cleared"));
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // anything that is not a track is just somewhere to put a track block. sneaking does
        // the same on a track, for building against one without selecting it.
        boolean sneaking = player != null && player.isSecondaryUseActive();
        if (sneaking || !(level.getBlockState(pos).getBlock() instanceof TrackBlock)) {
            return super.useOn(context);
        }

        if (!selected) {
            select(stack, level, pos);
            if (!level.isClientSide) tell(player, Component.translatable("message.ashenrail.track.selected"));
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        CompoundTag tag = stack.getTag();
        BlockPos start = NbtUtils.readBlockPos(tag.getCompound(LINK_START));
        boolean sameDimension = level.dimension().location().toString().equals(tag.getString(LINK_DIMENSION));

        if (!sameDimension || start.equals(pos)) {
            clearSelection(stack);
            if (!level.isClientSide) tell(player, Component.translatable("message.ashenrail.track.cleared"));
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // the server decides whether the link works. a link that fails keeps the selection, so
        // a different second track can be tried straight away.
        if (!level.isClientSide && player != null) {
            TrackLinker.Result result = TrackLinker.link(level, player, start, pos, this);
            if (result.success()) clearSelection(stack);
            tell(player, result.message());
            BallastItem.layFromOtherHand(level, player, result.laid());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // A track block placed while a track is selected is joined to it there and then.
    @Override
    public InteractionResult place(BlockPlaceContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();

        // (read first: placing the last track of a stack empties it)
        BlockPos start = selection(stack, level);

        InteractionResult result = super.place(context);
        if (!result.consumesAction() || level.isClientSide || player == null) return result;

        BlockPos placed = context.getClickedPos();
        BallastItem.layFromOtherHand(level, player, List.of(placed));
        if (start == null) return result;

        // Forge holds a placed block's onPlace back until the item has finished being used, so
        // the track graph has not heard of the new track yet. Looking it up makes the graph
        // take it in: without that, a track put down against the selected one was not seen to
        // be part of the same run.
        TrackGraph graph = TrackGraph.get(level);
        if (graph != null) graph.edgesAt(level, placed);

        TrackLinker.Result linked = TrackLinker.link(level, player, start, placed, this);

        // "already": the new track went down against the selected one and is part of it. That
        // is all there was to do, and nothing needs saying. Any other failure keeps the
        // selection, so the track can be taken up and put down differently.
        boolean joined = linked.success() || linked.reason().equals("already");
        if (joined) clearSelection(stack);
        if (!linked.reason().equals("already")) tell(player, linked.message());
        BallastItem.layFromOtherHand(level, player, linked.laid());
        return result;
    }

    // Shows the player where the track would run if they clicked now: from the selected track
    // to the track they are looking at, or to the track block they would place. The server
    // works it out, with the same rules that lay it, and only this player is sent the particles.
    private static void showPreview(ServerPlayer player, ItemStack stack, InteractionHand hand) {
        ServerLevel level = player.serverLevel();
        BlockPos start = selection(stack, level);
        // (sneaking, a click drops the selection)
        if (start == null || player.isSecondaryUseActive()) return;

        HitResult hit = player.pick(player.getBlockReach(), 1.0f, false);
        if (hit.getType() != HitResult.Type.BLOCK || !(hit instanceof BlockHitResult blockHit)) return;

        BlockPos target = blockHit.getBlockPos();
        TrackShape placing = null;

        if (!(level.getBlockState(target).getBlock() instanceof TrackBlock)) {
            // a track block would be placed: where, and which way round
            BlockPlaceContext context = new BlockPlaceContext(player, hand, stack, blockHit);
            if (!context.canPlace()) return;

            BlockState state = ((TrackItem) stack.getItem()).getBlock().getStateForPlacement(context);
            if (state == null || !state.canSurvive(level, context.getClickedPos())) return;

            target = context.getClickedPos();
            placing = state.getValue(TrackBlock.SHAPE);
        }
        if (target.equals(start)) return;

        TrackLinker.Preview preview = TrackLinker.preview(level, start, target, placing);
        if (preview == null) return;

        DustParticleOptions dust = !preview.possible() ? PREVIEW_IMPOSSIBLE : preview.straight() ? PREVIEW_STRAIGHT : PREVIEW_CURVE;
        for (Vec3 point : preview.path()) {
            // (true: also drawn further than 32 blocks away - the far end of a long curve is)
            level.sendParticles(player, dust, true, point.x, point.y + PREVIEW_HEIGHT, point.z, 1, 0.0d, 0.0d, 0.0d, 0.0d);
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (hasSelection(stack) && player.isSecondaryUseActive()) {
            clearSelection(stack);
            if (!level.isClientSide) tell(player, Component.translatable("message.ashenrail.track.cleared"));
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return super.use(level, player, hand);
    }

    // a selection only lasts while the item is in hand
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slot, isSelected);

        if (level.isClientSide || !hasSelection(stack)) return;

        boolean inHand = isSelected || (entity instanceof LivingEntity living && living.getOffhandItem() == stack);
        if (!inHand) {
            clearSelection(stack);
        } else if (entity instanceof ServerPlayer player && level.getGameTime() % PREVIEW_EVERY == 0) {
            showPreview(player, stack, isSelected ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        }
    }
}
