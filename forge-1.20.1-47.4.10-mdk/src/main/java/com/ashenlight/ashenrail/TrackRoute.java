package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.ToDoubleFunction;

// Which way one train goes where the track divides. Every train has one (a car on its own is
// a train of one). Server only.
//
// At a junction the first car to get there takes the way its driver is steering toward: left
// while the key for left is held, right while the key for right is, and otherwise straight on.
// The train then remembers which two pieces of track it runs between there, and every car
// that follows - and each of a car's two bogies - goes the same way, whatever the driver does
// next. It is the same if the train backs out again. A junction is forgotten once the whole
// train is well clear of it; the next time, the steering decides again.
//
// A train that runs by its schedule has its way planned (see Autopilot), and goes by that
// where a driver would steer.
public final class TrackRoute {
    // a junction is remembered while any car of the train is within this many blocks of it
    // (more than the longest gap between the middles of two coupled cars)
    private static final double KEEP = 8.0d;

    // One of the pieces of track that meet at a junction. What it is called has to outlast the
    // edge, which is made again whenever track is laid or broken along its run: a curve goes by
    // its id, and straight track by the way it leaves the junction (there is only one run of
    // track in each direction there).
    record Way(UUID curve, int stepX, int stepZ) {
        // the edge that has its A end (or its B end) at the junction
        static Way of(TrackEdge edge, boolean endA) {
            if (edge.isCurve()) return new Way(edge.curveId, 0, 0);

            int away = endA ? 1 : -1;
            return new Way(null, edge.shape.stepX * away, edge.shape.stepZ * away);
        }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            if (this.curve != null) {
                tag.putUUID("Curve", this.curve);
            } else {
                tag.putInt("X", this.stepX);
                tag.putInt("Z", this.stepZ);
            }
            return tag;
        }

        static Way fromTag(CompoundTag tag) {
            return tag.hasUUID("Curve") ? new Way(tag.getUUID("Curve"), 0, 0) : new Way(null, tag.getInt("X"), tag.getInt("Z"));
        }
    }

    // the two pieces of track a train runs between at one junction
    private record Passage(Way one, Way other) {
        boolean same(Passage passage) {
            return (this.one.equals(passage.one) && this.other.equals(passage.other))
                    || (this.one.equals(passage.other) && this.other.equals(passage.one));
        }
    }

    // a train that comes to the junction `node` on the piece of track `from`
    record Turn(BlockPos node, Way from) {}

    // by junction (see TrackGraph.nodeKey)
    private final Map<BlockPos, Passage> passages = new HashMap<>();

    // the way it is to take at the junctions ahead, if its way is planned
    private Map<Turn, Way> planned = Map.of();

    // what the driver is steering: -1 left, 0 straight on, 1 right - as seen in the direction
    // the train is travelling, which is toward its front or toward its rear
    private int steer = 0;
    private boolean towardFront = true;

    // told every tick, before the train moves
    public void drive(int steer, boolean towardFront) {
        this.steer = steer;
        this.towardFront = towardFront;
    }

    void plan(Map<Turn, Way> ways) {
        this.planned = ways;
    }

    // the way the train goes on over this junction from there, if it remembers that
    Way known(BlockPos node, Way from) {
        Passage known = this.passages.get(node);
        if (known == null) return null;
        return known.one().equals(from) ? known.other() : known.other().equals(from) ? known.one() : null;
    }

    // what it remembers of a junction that it is clear of
    void forget(BlockPos node) {
        this.passages.remove(node);
    }

    public boolean headsTowardFront() {
        return this.towardFront;
    }

    // The way to carry on from the end of `from` that is at the junction `node`, out of `ways`
    // (see TrackGraph.next, which this is the rest of).
    TrackGraph.Connection pick(BlockPos node, TrackEdge from, boolean fromEndA, Vec3 heading, List<TrackGraph.Connection> ways, boolean divides, boolean steered, boolean remember) {
        Way here = Way.of(from, fromEndA);

        TrackGraph.Connection known = find(ways, this.known(node, here));
        if (known != null) return known;

        TrackGraph.Connection chosen = steered ? find(ways, this.planned.get(new Turn(node, here))) : null;
        if (chosen == null) chosen = TrackGraph.choose(ways, heading, steered ? this.steer : 0);
        if (remember && divides) {
            this.passages.put(node.immutable(), new Passage(here, Way.of(chosen.edge(), chosen.entersAtA())));
        }
        return chosen;
    }

    private static TrackGraph.Connection find(List<TrackGraph.Connection> ways, Way wanted) {
        if (wanted == null) return null;
        for (TrackGraph.Connection way : ways) {
            if (Way.of(way.edge(), way.entersAtA()).equals(wanted)) return way;
        }
        return null;
    }

    // forgets the junctions that no car of the train is near any more
    public void forgetBehind(List<TrainCar> cars) {
        this.forgetBeyond(cars, car -> KEEP);
    }

    // forgets all that no car stands on: a train that stands still can go another way over those
    void forgetClear(List<TrainCar> cars) {
        this.forgetBeyond(cars, car -> car.getCouplerReach() + 0.5d);
    }

    private void forgetBeyond(List<TrainCar> cars, ToDoubleFunction<TrainCar> reach) {
        if (this.passages.isEmpty()) return;

        this.passages.keySet().removeIf(node -> {
            // (a junction's key is its position, doubled)
            double x = node.getX() / 2.0d, z = node.getZ() / 2.0d;
            for (TrainCar car : cars) {
                double dx = car.getX() - x, dz = car.getZ() - z, near = reach.applyAsDouble(car);
                if (dx * dx + dz * dz < near * near) return false;
            }
            return true;
        });
    }

    // ---- trains joining and parting --------------------------------------------------------

    // becomes a copy of another train's
    public void copyFrom(TrackRoute other) {
        if (other == this) return;

        this.passages.clear();
        this.passages.putAll(other.passages);
        this.steer = other.steer;
        this.towardFront = other.towardFront;
    }

    // takes in what another train remembers (where both remember a junction, this one's stays)
    public void learn(TrackRoute other) {
        if (other == this) return;
        other.passages.forEach(this.passages::putIfAbsent);
    }

    // false if the two remember going different ways at the same junction: cars that do
    // cannot be parts of one train
    public boolean agreesWith(TrackRoute other) {
        for (Map.Entry<BlockPos, Passage> entry : this.passages.entrySet()) {
            Passage theirs = other.passages.get(entry.getKey());
            if (theirs != null && !theirs.same(entry.getValue())) return false;
        }
        return true;
    }

    // ---- saving ---------------------------------------------------------------------------
    //
    // Each car saves what its train remembers: a train that is saved standing across a
    // junction has to come back the way it was, car for car.

    public ListTag save() {
        ListTag list = new ListTag();
        this.passages.forEach((node, passage) -> {
            CompoundTag tag = new CompoundTag();
            tag.put("Node", NbtUtils.writeBlockPos(node));
            tag.put("One", passage.one().toTag());
            tag.put("Other", passage.other().toTag());
            list.add(tag);
        });
        return list;
    }

    public void load(ListTag list) {
        this.passages.clear();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag tag = list.getCompound(i);
            this.passages.put(NbtUtils.readBlockPos(tag.getCompound("Node")),
                    new Passage(Way.fromTag(tag.getCompound("One")), Way.fromTag(tag.getCompound("Other"))));
        }
    }
}
