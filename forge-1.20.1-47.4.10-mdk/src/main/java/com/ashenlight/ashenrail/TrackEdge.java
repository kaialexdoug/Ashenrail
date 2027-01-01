package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// One piece of track a car can ride along, from node A to node B. It is either a straight run
// of track blocks, or a bezier curve joining the ends of two runs.
//
// Cars only ever ask an edge "where is distance d, and which way does the track point there",
// so the two kinds behave the same from the outside.
public class TrackEdge {
    public final double length;

    public final TrackNode nodeA;
    public final TrackNode nodeB;

    // straight runs only: the block span this edge was built from. TrackEdge instances are
    // never networked, so this is what lets the client rebuild an identical edge from a couple
    // of BlockPos instead of scanning track blocks itself.
    public final BlockPos startPos;
    public final BlockPos endPos;
    public final TrackShape shape;

    // curves only: the four bezier control points, and the id of the curve they belong to
    public final Vec3[] control;
    public final UUID curveId;

    // Set once the graph has dropped this edge (its track was broken, or its run was rebuilt
    // into a different edge). A car still holding it looks for the edge that replaced it.
    public boolean removed = false;

    // curves only: distance travelled at evenly spaced bezier parameters, used to turn a
    // distance into a parameter. Without it cars would speed up and slow down along the curve.
    private final double[] arcLength;

    private final Map<TrainCar, Double> occupiedCars = new HashMap<>();

    private TrackEdge(BlockPos startPos, BlockPos endPos, TrackShape shape) {
        this.startPos = startPos.immutable();
        this.endPos = endPos.immutable();
        this.shape = shape;
        this.control = null;
        this.curveId = null;
        this.arcLength = null;

        this.nodeA = new TrackNode(shape.endA(this.startPos));
        this.nodeB = new TrackNode(shape.endB(this.endPos));
        this.length = this.nodeA.position.distanceTo(this.nodeB.position);
    }

    private TrackEdge(UUID curveId, Vec3[] control) {
        this.startPos = null;
        this.endPos = null;
        this.shape = null;
        this.control = control;
        this.curveId = curveId;

        this.nodeA = new TrackNode(control[0]);
        this.nodeB = new TrackNode(control[3]);

        double rough = control[0].distanceTo(control[1]) + control[1].distanceTo(control[2]) + control[2].distanceTo(control[3]);
        int samples = Mth.clamp((int) Math.ceil(rough * 8.0d), 16, 512);

        this.arcLength = new double[samples + 1];
        Vec3 previous = control[0];
        for (int i = 1; i <= samples; i++) {
            Vec3 point = bezier((double) i / samples);
            this.arcLength[i] = this.arcLength[i - 1] + point.distanceTo(previous);
            previous = point;
        }
        this.length = this.arcLength[samples];
    }

    // a straight run of track blocks, from the A end of startPos to the B end of endPos
    public static TrackEdge straight(BlockPos startPos, BlockPos endPos, TrackShape shape) {
        return new TrackEdge(startPos, endPos, shape);
    }

    public static TrackEdge curve(UUID curveId, Vec3[] control) {
        return new TrackEdge(curveId, control);
    }

    public boolean isCurve() {
        return this.control != null;
    }

    // ---- geometry -------------------------------------------------------------------------

    private Vec3 bezier(double t) {
        double u = 1.0d - t;
        double a = u * u * u;
        double b = 3.0d * u * u * t;
        double c = 3.0d * u * t * t;
        double d = t * t * t;

        return new Vec3(
                a * control[0].x + b * control[1].x + c * control[2].x + d * control[3].x,
                a * control[0].y + b * control[1].y + c * control[2].y + d * control[3].y,
                a * control[0].z + b * control[1].z + c * control[2].z + d * control[3].z
        );
    }

    private Vec3 bezierDerivative(double t) {
        double u = 1.0d - t;
        double a = 3.0d * u * u;
        double b = 6.0d * u * t;
        double c = 3.0d * t * t;

        return new Vec3(
                a * (control[1].x - control[0].x) + b * (control[2].x - control[1].x) + c * (control[3].x - control[2].x),
                a * (control[1].y - control[0].y) + b * (control[2].y - control[1].y) + c * (control[3].y - control[2].y),
                a * (control[1].z - control[0].z) + b * (control[2].z - control[1].z) + c * (control[3].z - control[2].z)
        );
    }

    // the bezier parameter that sits `distance` blocks along the curve
    private double parameterAt(double distance) {
        int samples = this.arcLength.length - 1;
        if (distance <= 0.0d) return 0.0d;
        if (distance >= this.length) return 1.0d;

        int low = 0;
        int high = samples;
        while (high - low > 1) {
            int middle = (low + high) >>> 1;
            if (this.arcLength[middle] <= distance) low = middle; else high = middle;
        }

        double span = this.arcLength[high] - this.arcLength[low];
        double within = span > 0.0d ? (distance - this.arcLength[low]) / span : 0.0d;
        return (low + within) / samples;
    }

    public Vec3 positionAt(double distance) {
        double clamped = Mth.clamp(distance, 0.0d, this.length);

        if (!this.isCurve()) {
            double t = this.length > 0.0d ? clamped / this.length : 0.0d;
            return this.nodeA.position.lerp(this.nodeB.position, t);
        }
        return bezier(parameterAt(clamped));
    }

    // unit vector along the track at `distance`, pointing from node A toward node B
    public Vec3 tangentAt(double distance) {
        if (!this.isCurve()) {
            return this.nodeB.position.subtract(this.nodeA.position).normalize();
        }

        Vec3 derivative = bezierDerivative(parameterAt(Mth.clamp(distance, 0.0d, this.length)));
        if (derivative.lengthSqr() < 1.0e-12d) {
            return this.nodeB.position.subtract(this.nodeA.position).normalize();
        }
        return derivative.normalize();
    }

    // how tight the track is at `distance`: the radius of the circle it follows there, in
    // blocks. Straight track has no radius, so that is infinitely large.
    public double radiusAt(double distance) {
        if (!this.isCurve()) return Double.POSITIVE_INFINITY;

        double t = parameterAt(Mth.clamp(distance, 0.0d, this.length));
        double u = 1.0d - t;

        // first and second derivative of the bezier, flattened onto the ground
        Vec3 first = bezierDerivative(t);
        double ddx = 6.0d * u * (control[2].x - 2.0d * control[1].x + control[0].x) + 6.0d * t * (control[3].x - 2.0d * control[2].x + control[1].x);
        double ddz = 6.0d * u * (control[2].z - 2.0d * control[1].z + control[0].z) + 6.0d * t * (control[3].z - 2.0d * control[2].z + control[1].z);

        double speed = Math.sqrt(first.x * first.x + first.z * first.z);
        double cross = Math.abs(first.x * ddz - first.z * ddx);
        if (cross < 1.0e-9d) return Double.POSITIVE_INFINITY;
        return speed * speed * speed / cross;
    }

    // the distance along this edge that is closest to `point`
    public double project(Vec3 point) {
        if (!this.isCurve()) {
            Vec3 direction = this.nodeB.position.subtract(this.nodeA.position).normalize();
            return Mth.clamp(point.subtract(this.nodeA.position).dot(direction), 0.0d, this.length);
        }

        int steps = Math.max(8, (int) Math.ceil(this.length * 4.0d));
        double best = 0.0d;
        double bestDistance = Double.MAX_VALUE;
        for (int i = 0; i <= steps; i++) {
            double candidate = this.length * i / steps;
            double distance = positionAt(candidate).distanceToSqr(point);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }

        // narrow in around the best sample
        double window = this.length / steps;
        for (int i = 0; i < 12; i++) {
            window *= 0.5d;
            double before = Math.max(0.0d, best - window);
            double after = Math.min(this.length, best + window);
            double distanceBefore = positionAt(before).distanceToSqr(point);
            double distanceAfter = positionAt(after).distanceToSqr(point);
            if (distanceBefore < bestDistance && distanceBefore <= distanceAfter) {
                bestDistance = distanceBefore;
                best = before;
            } else if (distanceAfter < bestDistance) {
                bestDistance = distanceAfter;
                best = after;
            }
        }
        return best;
    }

    // ---- saving and syncing ---------------------------------------------------------------
    //
    // The tag holds everything needed to rebuild an equal edge with pure math: no level access,
    // no scanning. It is what cars save, and what they send to clients.

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();

        if (this.isCurve()) {
            tag.putUUID("Curve", this.curveId);
            tag.put("Points", writePoints(this.control));
        } else {
            tag.put("Start", NbtUtils.writeBlockPos(this.startPos));
            tag.put("End", NbtUtils.writeBlockPos(this.endPos));
            tag.putString("Shape", this.shape.getSerializedName());
        }
        return tag;
    }

    public static TrackEdge fromTag(CompoundTag tag) {
        if (tag.hasUUID("Curve") && tag.contains("Points", Tag.TAG_LIST)) {
            Vec3[] points = readPoints(tag.getList("Points", Tag.TAG_DOUBLE));
            return points == null ? null : curve(tag.getUUID("Curve"), points);
        }
        if (tag.contains("Start") && tag.contains("End")) {
            return straight(
                    NbtUtils.readBlockPos(tag.getCompound("Start")),
                    NbtUtils.readBlockPos(tag.getCompound("End")),
                    TrackShape.byName(tag.getString("Shape"))
            );
        }
        return null;
    }

    public static ListTag writePoints(Vec3[] points) {
        ListTag list = new ListTag();
        for (Vec3 point : points) {
            list.add(DoubleTag.valueOf(point.x));
            list.add(DoubleTag.valueOf(point.y));
            list.add(DoubleTag.valueOf(point.z));
        }
        return list;
    }

    public static Vec3[] readPoints(ListTag list) {
        if (list.size() != 12) return null;

        Vec3[] points = new Vec3[4];
        for (int i = 0; i < 4; i++) {
            points[i] = new Vec3(list.getDouble(i * 3), list.getDouble(i * 3 + 1), list.getDouble(i * 3 + 2));
        }
        return points;
    }

    // true if `other` describes the same piece of track, even if it is a different object
    public boolean sameTrack(TrackEdge other) {
        if (other == null || this.isCurve() != other.isCurve()) return false;
        if (this.isCurve()) return this.curveId.equals(other.curveId);
        return this.shape == other.shape && this.startPos.equals(other.startPos) && this.endPos.equals(other.endPos);
    }

    // ---- cars on this edge ----------------------------------------------------------------

    public void addTrainCar(TrainCar car) {
        updateCarPosition(car);
    }

    public void updateCarPosition(TrainCar car) {
        if (car == null) return;
        occupiedCars.put(car, car.getDistanceAlongEdge());
    }

    public void removeTrainCar(TrainCar car) {
        occupiedCars.remove(car);
    }

    public Set<TrainCar> getTrainCars() {
        return occupiedCars.keySet();
    }
}
