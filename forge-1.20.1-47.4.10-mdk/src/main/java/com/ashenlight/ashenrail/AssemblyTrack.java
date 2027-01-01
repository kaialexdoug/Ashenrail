package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

// The stretch of track that a train assembler puts its cars on: as long as a car, with hazard plates
// laid along it (see HazardPlates). `middle` is where the middle of a car goes, `heading` the way its
// nose points, and `points` are places along the track from the back of the stretch to its front, a
// quarter of a block apart.
//
// The item that is linked to it and the block that is placed both keep it, and it is sent to clients
// with them: they draw the plates from the points, and know nothing else of the track. The server
// finds the track itself again from the middle.
public record AssemblyTrack(Vec3 middle, Vec3 heading, List<Vec3> points) {
    public static final int LENGTH = 4;
    public static final int STEPS_IN_BLOCK = 4;
    private static final double STEP = 1.0d / STEPS_IN_BLOCK;
    private static final int MIDDLE = LENGTH * STEPS_IN_BLOCK / 2;

    // how far from it the assembler may stand, in blocks
    public static final double REACH = 15.0d;

    // the track may have moved this little and still be the same one
    private static final double NEAR = 0.3d;
    // A car on the track counts as standing on the plates if its end is nearer to them than this. (Two cars
    // are this far apart when they are coupled: see TrainCar.COUPLER_GAP. So there is room for a car on the
    // plates whenever none stands on them.)
    private static final double BESIDE = TrainCar.COUPLER_GAP - 0.01d;
    // one that lies there derailed is in the way already when it is this near to the middle of the
    // track: it is where the side of the new car would be
    private static final double HALF_CAR = 0.65d;

    // ---- finding it (the server only: clients do not know the tracks) ------------------------

    // The stretch around a clicked place on a track, for a car that is to point the way the player
    // looks. Null if the track there is not long enough for it.
    public static AssemblyTrack clicked(Level level, TrackEdge edge, Vec3 place, Vec3 looking) {
        double distance = edge.project(place);
        return around(level, edge, distance, looking.dot(edge.tangentAt(distance)) >= 0.0d);
    }

    // Near the end of a line the stretch is moved back until all of it is on the track.
    private static AssemblyTrack around(Level level, TrackEdge edge, double distance, boolean facingNodeB) {
        TrackGraph graph = TrackGraph.get(level);
        if (graph == null) return null;

        double ahead = new TrackCursor(edge, distance, facingNodeB).advance(graph, LENGTH / 2.0d);
        TrackCursor cursor = new TrackCursor(edge, distance, facingNodeB);
        cursor.advance(graph, ahead - LENGTH);

        List<Vec3> points = new ArrayList<>(LENGTH * STEPS_IN_BLOCK + 1);
        Vec3 middle = null, heading = null;
        for (int i = 0; i <= LENGTH * STEPS_IN_BLOCK; i++) {
            if (i > 0 && cursor.advance(graph, STEP) < STEP - 1.0e-6d) return null;

            Vec3 point = cursor.edge.positionAt(cursor.distance);
            points.add(point);
            if (i == MIDDLE) {
                middle = point;
                heading = cursor.edge.tangentAt(cursor.distance).scale(cursor.facingNodeB ? 1.0d : -1.0d);
            }
        }
        return new AssemblyTrack(middle, heading, points);
    }

    // the track under the middle, as it is now, or null if there is none any more
    public TrackEdge edge(Level level) {
        TrackGraph graph = TrackGraph.get(level);
        return graph == null ? null : graph.edgeNear(level, this.middle, NEAR, this.heading);
    }

    // whether a car on that edge points toward its node B
    public boolean facesNodeB(TrackEdge edge) {
        return this.heading.dot(edge.tangentAt(edge.project(this.middle))) >= 0.0d;
    }

    // The same stretch as the track runs now, or null if it is gone.
    public AssemblyTrack again(Level level) {
        TrackEdge edge = this.edge(level);
        return edge == null ? null : around(level, edge, edge.project(this.middle), this.facesNodeB(edge));
    }

    // whether the game knows at all what is there now
    public boolean isLoaded(Level level) {
        return level.isLoaded(BlockPos.containing(this.points.get(0))) && level.isLoaded(BlockPos.containing(this.middle))
                && level.isLoaded(BlockPos.containing(this.points.get(this.points.size() - 1)));
    }

    // the cars that stand on it (on their wheels or not)
    public List<TrainCar> carsOn(Level level) {
        List<TrainCar> cars = new ArrayList<>();
        for (TrainCar car : level.getEntitiesOfClass(TrainCar.class, this.bounds().inflate(4.0d, 1.5d, 4.0d))) {
            double yaw = Math.toRadians(car.getYRot());
            double noseX = -Math.sin(yaw), noseZ = Math.cos(yaw);
            double halfLength = car.getCarLength() / 2.0d + (car.isDerailed() ? HALF_CAR : BESIDE);
            double halfWidth = car.getCarWidth() / 2.0d + (car.isDerailed() ? HALF_CAR : 0.0d);

            for (Vec3 point : this.points) {
                double x = point.x - car.getX(), z = point.z - car.getZ();
                if (Math.abs(x * noseX + z * noseZ) < halfLength && Math.abs(x * noseZ - z * noseX) < halfWidth) {
                    cars.add(car);
                    break;
                }
            }
        }
        return cars;
    }

    // the way the arrows point, at the spot on it that is nearest to a place
    public Vec3 headingNear(Vec3 place) {
        int nearest = 0;
        for (int i = 1; i < this.points.size(); i++) {
            if (this.points.get(i).distanceToSqr(place) < this.points.get(nearest).distanceToSqr(place)) nearest = i;
        }
        return this.points.get(Math.min(this.points.size() - 1, nearest + 1)).subtract(this.points.get(Math.max(0, nearest - 1))).normalize();
    }

    public AABB bounds() {
        AABB box = new AABB(this.middle, this.middle);
        for (Vec3 point : this.points) box = box.minmax(new AABB(point, point));
        return box;
    }

    // whether an assembler in this block is near enough
    public boolean isInReach(BlockPos pos) {
        Vec3 from = Vec3.atBottomCenterOf(pos);
        for (Vec3 point : this.points) {
            if (point.distanceToSqr(from) <= REACH * REACH) return true;
        }
        return false;
    }

    public boolean sameAs(AssemblyTrack other) {
        if (other == null || other.points.size() != this.points.size()) return false;
        for (int i = 0; i < this.points.size(); i++) {
            if (this.points.get(i).distanceToSqr(other.points.get(i)) > 1.0e-6d) return false;
        }
        return true;
    }

    // ---- saving -----------------------------------------------------------------------------

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.put("Middle", write(List.of(this.middle)));
        tag.put("Heading", write(List.of(this.heading)));
        tag.put("Points", write(this.points));
        return tag;
    }

    public static AssemblyTrack fromTag(CompoundTag tag) {
        List<Vec3> middle = read(tag, "Middle"), heading = read(tag, "Heading"), points = read(tag, "Points");
        if (middle.size() != 1 || heading.size() != 1 || points.size() != LENGTH * STEPS_IN_BLOCK + 1) return null;
        return new AssemblyTrack(middle.get(0), heading.get(0), points);
    }

    private static ListTag write(List<Vec3> points) {
        ListTag list = new ListTag();
        for (Vec3 point : points) {
            list.add(DoubleTag.valueOf(point.x));
            list.add(DoubleTag.valueOf(point.y));
            list.add(DoubleTag.valueOf(point.z));
        }
        return list;
    }

    private static List<Vec3> read(CompoundTag tag, String name) {
        ListTag list = tag.getList(name, Tag.TAG_DOUBLE);
        List<Vec3> points = new ArrayList<>(list.size() / 3);
        for (int i = 0; i + 2 < list.size(); i += 3) points.add(new Vec3(list.getDouble(i), list.getDouble(i + 1), list.getDouble(i + 2)));
        return points;
    }
}
