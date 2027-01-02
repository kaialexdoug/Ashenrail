package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.UUID;

// The Station Marker, a red flag: a click on a track puts a plate there and asks for the station's name (see
// StationScreen). It is used up when the station is saved.
//
// (A click on a plate that is there already opens that station instead, whatever the player holds: see
// ClientStations.)
public class StationMarkerItem extends Item {

    public StationMarkerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Block block = level.getBlockState(pos).getBlock();
        if (!(block instanceof TrackBlock) && !(block instanceof TrackFillerBlock)) return InteractionResult.PASS;

        // (only the server knows the tracks)
        if (context.getPlayer() instanceof ServerPlayer player) {
            TrackGraph graph = TrackGraph.get(level);
            TrackEdge edge = TrainCarItem.trackAt(graph, level, pos, context.getClickLocation(),
                    Vec3.directionFromRotation(0.0f, player.getYRot()), block instanceof TrackBlock);
            if (edge == null) return InteractionResult.PASS;

            // the middle of the clicked track block, or the clicked spot on a curve
            Station station = station(UUID.randomUUID(), edge, pos, edge.isCurve() ? context.getClickLocation() : Vec3.atBottomCenterOf(pos));
            if (Stations.get(level).isTaken(station.place())) {
                player.displayClientMessage(Component.translatable("message.ashenrail.station.taken"), true);
                return InteractionResult.FAIL;
            }
            NetworkPacket.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new StationPrompt(station));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // a station with no name yet, at the place on a piece of track that is nearest to the given one
    static Station station(UUID id, TrackEdge edge, BlockPos pos, Vec3 near) {
        double distance = edge.project(near);
        Vec3 way = edge.tangentAt(distance);
        return new Station(id, Station.Spot.of(edge, pos), edge.positionAt(distance),
                way.scale(1.0d / way.horizontalDistance()), "", false, 1, Station.COLOR);
    }
}
