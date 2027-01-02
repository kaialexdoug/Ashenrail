package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

// A station: a plate on a track, with a name, which a Station Marker puts there (see StationMarkerItem).
// A station can have several platforms: every one of them has a plate of its own, all with the same name,
// and each with a number.
//
// spot: which track the plate is on, in terms that outlast the track's edges (see TrackEdge)
// place: the middle of the plate. along: the way the track runs there, one block along the ground (and as
// far up or down as the track goes in that block)
// platform: its number, if it is one of several; otherwise it does not count
// color: how it is marked on the maps (see StationMapDots). All platforms of a station have the same one.
public record Station(UUID id, Spot spot, Vec3 place, Vec3 along, String name, boolean platforms, int platform,
                      DyeColor color) {
    public static final int NAME_LENGTH = 32;
    public static final int MOST_PLATFORMS = 999;
    // until somebody chooses another
    public static final DyeColor COLOR = DyeColor.RED;

    // A block of straight track and the way that the track in it runs, or a curve.
    public record Spot(BlockPos pos, TrackShape shape, UUID curve) {
        static Spot of(TrackEdge edge, BlockPos pos) {
            return edge.isCurve() ? new Spot(null, null, edge.curveId) : new Spot(pos.immutable(), edge.shape, null);
        }

        // server: the piece of track that is there now, or null if the track is gone
        TrackEdge edge(TrackGraph graph) {
            return this.curve != null ? graph.curveEdge(this.curve) : graph.straightEdge(this.pos, this.shape);
        }
    }

    // what a player calls it: its name, and the number of the platform if there are several
    public MutableComponent title() {
        return this.platforms ? Component.translatable("gui.ashenrail.station.platform_title", this.name, this.platform) : Component.literal(this.name);
    }

    public Station with(String name, boolean platforms, int platform, DyeColor color) {
        return new Station(this.id, this.spot, this.place, this.along, name, platforms, platform, color);
    }

    // ---- saving and sending ------------------------------------------------------------------------

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Id", this.id);
        if (this.spot.curve != null) {
            tag.putUUID("Curve", this.spot.curve);
        } else {
            tag.put("Pos", NbtUtils.writeBlockPos(this.spot.pos));
            tag.putString("Shape", this.spot.shape.getSerializedName());
        }
        tag.putDouble("X", this.place.x);
        tag.putDouble("Y", this.place.y);
        tag.putDouble("Z", this.place.z);
        tag.putDouble("AlongX", this.along.x);
        tag.putDouble("AlongY", this.along.y);
        tag.putDouble("AlongZ", this.along.z);
        tag.putString("Name", this.name);
        if (this.platforms) tag.putInt("Platform", this.platform);
        tag.putString("Color", this.color.getSerializedName());
        return tag;
    }

    public static Station fromTag(CompoundTag tag) {
        if (!tag.hasUUID("Id")) return null;
        Spot spot = tag.hasUUID("Curve") ? new Spot(null, null, tag.getUUID("Curve"))
                : new Spot(NbtUtils.readBlockPos(tag.getCompound("Pos")), TrackShape.byName(tag.getString("Shape")), null);
        boolean platforms = tag.contains("Platform");
        return new Station(tag.getUUID("Id"), spot, new Vec3(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z")),
                new Vec3(tag.getDouble("AlongX"), tag.getDouble("AlongY"), tag.getDouble("AlongZ")), tag.getString("Name"), platforms, platforms ? tag.getInt("Platform") : 1,
                DyeColor.byName(tag.getString("Color"), COLOR));
    }
}
