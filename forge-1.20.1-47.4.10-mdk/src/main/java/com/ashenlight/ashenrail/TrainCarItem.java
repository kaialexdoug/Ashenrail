package com.ashenlight.ashenrail;

import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Consumer;

public class TrainCarItem extends Item {
    private final RegistryObject<? extends EntityType<? extends TrainCar>> registryObject;
    // the colour of the car this item puts on the track, or null for a car without colours
    private final DyeColor color;

    public TrainCarItem(RegistryObject<? extends EntityType<? extends TrainCar>> registryObject, DyeColor color, Properties properties) {
        super(properties);
        this.registryObject = registryObject;
        this.color = color;
    }

    // The item is drawn as the car itself, in three dimensions (see TrainCarItemRenderer; its
    // model, models/item/train_car.json, is of the kind that asks for this).
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return TrainCarItemRenderer.get();
            }
        });
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();

        // straight track, or the invisible blocks under a curve
        Block block = level.getBlockState(pos).getBlock();
        boolean onTrack = block instanceof TrackBlock || block instanceof TrackFillerBlock;

        if (onTrack && !level.isClientSide) {
            // the way the player is looking, flat on the ground
            float yaw = (player != null) ? player.getYRot() : context.getHorizontalDirection().toYRot();
            double yawRad = Math.toRadians(yaw);
            Vec3 looking = new Vec3(-Math.sin(yawRad), 0.0d, Math.cos(yawRad));

            TrackGraph graph = TrackGraph.get(level);
            TrackEdge edge = (graph == null) ? null
                    : trackAt(graph, level, pos, context.getClickLocation(), looking, block instanceof TrackBlock);

            if (edge != null) {
                TrainCar trainCar = registryObject.get().create(level);

                if (trainCar == null) return InteractionResult.PASS;
                if (this.color != null) trainCar.setColor(this.color);

                // the middle of the clicked track block, or the clicked spot on a curve
                Vec3 spawnPos = edge.isCurve() ? context.getClickLocation() : Vec3.atBottomCenterOf(pos);

                // the car points whichever way along the track is closest to where the player looks
                boolean facingNodeB = looking.dot(edge.tangentAt(edge.project(spawnPos))) >= 0.0d;

                trainCar.spawnOnEdge(edge, spawnPos, facingNodeB);

                // a car put down where it would stand inside another one is put against that
                // car's coupler instead, if there is room for it
                if (!trainCar.makeRoomWhenPlaced()) {
                    trainCar.discard();
                    if (player != null) player.displayClientMessage(Component.translatable("message.ashenrail.car.no_room"), true);
                    return InteractionResult.FAIL;
                }

                level.addFreshEntity(trainCar);
                return InteractionResult.SUCCESS;
            }
        }

        return InteractionResult.PASS;
    }

    // The track a car goes on when it is put down on this block. On a track block it is the
    // block's own track - where two cross, the one that runs more the way the player is
    // looking. On a block of a curve it is the curve that passes closest to the clicked spot
    // (where curves cross, more than one runs over a block).
    private static TrackEdge trackAt(TrackGraph graph, Level level, BlockPos pos, Vec3 clicked, Vec3 looking, boolean onTrackBlock) {
        TrackEdge best = null;
        double bestScore = -Double.MAX_VALUE;

        for (TrackEdge edge : graph.edgesAt(level, pos)) {
            if (edge.isCurve() == onTrackBlock) continue;

            double along = edge.project(clicked);
            double score = onTrackBlock
                    ? Math.abs(looking.dot(edge.tangentAt(along)))
                    : -edge.positionAt(along).distanceToSqr(clicked);
            if (score > bestScore) {
                bestScore = score;
                best = edge;
            }
        }
        return best;
    }
}
