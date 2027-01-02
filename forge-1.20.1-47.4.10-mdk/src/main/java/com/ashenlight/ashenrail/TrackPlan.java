package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

// The way for a train from where it is to a station, worked out from the track graph, which knows all the
// track there is, loaded or not. It is the shortest way on which the train goes forwards, with a locomotive's
// nose first. Only if there is none does it back up, and as little as it can: a train that stands at a dead
// end backs out of it until it is past a junction, and goes forwards from there.
//
// So a plan is made of legs, and between two of them the train turns back. Distances are those of the middle
// of the car that goes first: that is what comes to rest on a station's plate (see ZoneStop). When the train
// turns back, that is the car at its other end.
//
// To change what counts as the best way, change what the search adds up in `expand`: a closed signal, or
// track with another train on it, could cost extra there.
final class TrackPlan {
    // a block that the train backs up counts as much as this many that it goes forwards, and turning back as
    // this many more
    private static final double BACKING_UP = 10.0d, TURNING_BACK = 100.0d;

    // how far past a junction the last car is when the train turns back behind it, and how far from the end of
    // the line the first one stays, in blocks
    private static final double CLEAR = 1.0d;

    // nearer than this to the first car, in blocks, a junction can be one that the train remembers
    private static final double NEAR = 16.0d;

    // no more pieces of track than this are looked at, for one way
    private static final int MOST_STEPS = 50000;

    // a place the train could go to
    record Goal(Station station, TrackEdge edge, double distance) {}

    // One leg: whether the train goes with its front first, which way it takes where the track divides, the
    // pieces of track it is on, and where it ends: a place on one of them, met when going toward its end B or
    // not. turnAt: the junction that the train goes back over after this leg; null for the last one.
    record Leg(boolean towardFront, Map<TrackRoute.Turn, TrackRoute.Way> ways, Set<TrackEdge> edges,
               TrackEdge edge, double distance, boolean towardB, BlockPos turnAt) {}

    final List<Leg> legs;
    final Goal goal;

    private TrackPlan(List<Leg> legs, Goal goal) {
        this.legs = legs;
        this.goal = goal;
    }

    // ---- the search ---------------------------------------------------------------------------------

    // A piece of track that the train comes onto. walked and cost: up to where it comes onto it. Turned: the
    // train has gone on along `beyond` before, past the junction, and come back.
    private record Step(TrackEdge edge, boolean towardB, boolean towardFront, double walked, double cost, Step before, List<Way> beyond) {
        Way way() {
            return new Way(this.edge, this.towardB);
        }
    }

    private record Way(TrackEdge edge, boolean towardB) {
        BlockPos entry() {
            return TrackGraph.nodeKey(this.towardB ? this.edge.nodeA.position : this.edge.nodeB.position);
        }

        BlockPos exit() {
            return TrackGraph.nodeKey(this.towardB ? this.edge.nodeB.position : this.edge.nodeA.position);
        }

        Way back() {
            return new Way(this.edge, !this.towardB);
        }

        // (as the connections of the graph do, this tells by which end the next piece is entered)
        List<Way> next(TrackGraph graph) {
            Vec3 node = this.towardB ? this.edge.nodeB.position : this.edge.nodeA.position;
            Vec3 heading = this.towardB ? this.edge.tangentAt(this.edge.length) : this.edge.tangentAt(0.0d).scale(-1.0d);
            List<Way> ways = new ArrayList<>(3);
            for (TrackGraph.Connection way : graph.ways(node, heading, this.edge)) ways.add(new Way(way.edge(), way.entersAtA()));
            return ways;
        }
    }

    private record Reached(TrackEdge edge, boolean towardB, boolean towardFront) {}

    private final static class Search {
        final TrackGraph graph;
        final TrackRoute route;
        final List<TrainCar> cars;
        final List<Goal> goals;
        final double least;
        // from the middle of the first car to that of the last; and half of each
        double between = 0.0d;
        final double frontHalf, rearHalf;

        Search(TrackGraph graph, TrackRoute route, List<TrainCar> cars, List<Goal> goals, double least) {
            this.graph = graph;
            this.route = route;
            this.cars = cars;
            this.goals = goals;
            this.least = least;
            for (int i = 1; i < cars.size(); i++) this.between += TrainCar.getSpacingBetweenCars(cars.get(i - 1), cars.get(i));
            this.frontHalf = cars.get(0).getCarLength() / 2.0d;
            this.rearHalf = cars.get(cars.size() - 1).getCarLength() / 2.0d;
        }

        // where the train is now, going one way or the other
        private Step start(boolean towardFront, double weight) {
            TrainCar first = towardFront ? this.cars.get(0) : this.cars.get(this.cars.size() - 1);
            TrackCursor cursor = first.cursor();
            boolean towardB = cursor.headsTowardB(towardFront == first.getTrainFacing() > 0.0d);
            double gone = towardB ? cursor.distance : cursor.edge.length - cursor.distance;
            return new Step(cursor.edge, towardB, towardFront, -gone, -gone * weight, null, null);
        }

        // noses: whether a locomotive points toward the front, and whether one does toward the rear. onlyWay:
        // the way that the train is going already, or null if it stands
        TrackPlan find(boolean[] noses, Boolean onlyWay, boolean backing) {
            double forwards = noses[0] ? 1.0d : BACKING_UP, rearwards = noses[1] ? 1.0d : BACKING_UP;
            PriorityQueue<Step> next = new PriorityQueue<>(Comparator.comparingDouble(Step::cost));
            if (onlyWay != Boolean.FALSE && (backing || noses[0])) next.add(this.start(true, forwards));
            if (onlyWay != Boolean.TRUE && (backing || noses[1])) next.add(this.start(false, rearwards));

            Set<Reached> reached = new HashSet<>();
            Step best = null;
            Goal goal = null;
            double bestCost = Double.POSITIVE_INFINITY;
            for (int steps = 0; !next.isEmpty() && steps < MOST_STEPS; steps++) {
                Step step = next.poll();
                if (step.cost >= bestCost) break;
                // (the piece that the train is on now can be come onto again, from its end)
                if (step.before != null && !reached.add(new Reached(step.edge, step.towardB, step.towardFront))) continue;

                double weight = step.towardFront ? forwards : rearwards;
                for (Goal one : this.goals) {
                    if (one.edge != step.edge) continue;
                    double along = step.towardB ? one.distance : step.edge.length - one.distance;
                    double way = step.walked + along, cost = step.cost + along * weight;
                    if (way < this.least - Approach.THERE || cost >= bestCost) continue;
                    best = step;
                    goal = one;
                    bestCost = cost;
                }
                this.expand(step, weight, step.towardFront ? rearwards : forwards, backing, next);
            }
            return best == null ? null : this.plan(best, goal);
        }

        private void expand(Step step, double weight, double otherWeight, boolean backing, PriorityQueue<Step> next) {
            double length = step.edge.length;
            List<Way> ways = step.way().next(this.graph);
            // (at a junction that the train is on, or was on a moment ago, it goes the way it went: see TrackRoute)
            if (step.walked + length < NEAR && ways.size() > 1) {
                TrackRoute.Way known = this.route.known(step.way().exit(), TrackRoute.Way.of(step.edge, !step.towardB));
                if (known != null) ways.removeIf(way -> !TrackRoute.Way.of(way.edge, way.towardB).equals(known));
            }
            for (Way way : ways) {
                next.add(new Step(way.edge, way.towardB, step.towardFront, step.walked + length, step.cost + length * weight, step, null));
            }

            // Or it goes on only until its last car is past the junction that it came over onto this piece, and
            // back over it from there, another way.
            if (!backing || step.before == null) return;
            List<Way> others = step.way().back().next(this.graph);
            others.removeIf(way -> way.edge == step.before.edge);
            if (others.isEmpty()) return;

            double firstHalf = step.towardFront ? this.frontHalf : this.rearHalf, lastHalf = step.towardFront ? this.rearHalf : this.frontHalf;
            double past = this.between + lastHalf + CLEAR;
            List<Way> beyond = this.beyond(step.way(), past + firstHalf + CLEAR);
            if (beyond == null) return;

            double walked = step.walked + past, cost = step.cost + past * weight + TURNING_BACK + (lastHalf + CLEAR) * otherWeight;
            // (not while it is too late to stop there)
            if (walked < this.least) return;
            for (Way way : others) next.add(new Step(way.edge, way.towardB, !step.towardFront, walked + lastHalf + CLEAR, cost, step, beyond));
        }

        // a way on from the beginning of a piece of track that is this long, or null if all of them end before
        private List<Way> beyond(Way from, double length) {
            record Try(Way way, double long_, List<Way> before) {}
            Deque<Try> open = new ArrayDeque<>();
            Set<Way> seen = new HashSet<>();
            open.push(new Try(from, 0.0d, List.of()));
            while (!open.isEmpty()) {
                Try now = open.pop();
                if (!seen.add(now.way)) continue;
                List<Way> ways = new ArrayList<>(now.before);
                ways.add(now.way);
                double gone = now.long_ + now.way.edge.length;
                if (gone >= length) return ways;
                for (Way way : now.way.next(this.graph)) open.push(new Try(way, gone, ways));
            }
            return null;
        }

        // ---- from the steps to the legs --------------------------------------------------------------

        private TrackPlan plan(Step last, Goal goal) {
            List<Step> steps = new ArrayList<>();
            for (Step step = last; step != null; step = step.before) steps.add(step);
            Collections.reverse(steps);

            List<Leg> legs = new ArrayList<>();
            Map<TrackRoute.Turn, TrackRoute.Way> ways = new HashMap<>();
            Set<TrackEdge> edges = new HashSet<>();
            edges.add(steps.get(0).edge);
            for (int i = 1; i < steps.size(); i++) {
                Step before = steps.get(i - 1), step = steps.get(i);
                if (step.beyond == null) {
                    passes(ways, before.way(), step.way());
                } else {
                    // on past the junction, as far as the train has to
                    double left = this.between + (before.towardFront ? this.rearHalf : this.frontHalf) + CLEAR;
                    Way end = null;
                    for (int j = 0; j < step.beyond.size(); j++) {
                        Way way = step.beyond.get(j);
                        if (j > 0) passes(ways, step.beyond.get(j - 1), way);
                        edges.add(way.edge);
                        if (end == null && left <= way.edge.length) end = way;
                        if (end == null) left -= way.edge.length;
                    }
                    legs.add(new Leg(before.towardFront, ways, edges, end.edge, end.towardB ? left : end.edge.length - left, end.towardB, before.way().entry()));

                    // and back
                    ways = new HashMap<>();
                    edges = new HashSet<>();
                    for (int j = step.beyond.size() - 1; j >= 0; j--) {
                        edges.add(step.beyond.get(j).edge);
                        if (j > 0) passes(ways, step.beyond.get(j).back(), step.beyond.get(j - 1).back());
                    }
                    passes(ways, before.way().back(), step.way());
                }
                edges.add(step.edge);
            }
            legs.add(new Leg(last.towardFront, ways, edges, goal.edge, goal.distance, last.towardB, null));
            return new TrackPlan(legs, goal);
        }

        private static void passes(Map<TrackRoute.Turn, TrackRoute.Way> ways, Way from, Way to) {
            ways.put(new TrackRoute.Turn(from.exit(), TrackRoute.Way.of(from.edge, !from.towardB)), TrackRoute.Way.of(to.edge, to.towardB));
        }
    }

    // The best way to one of these places, or null if there is none.
    //
    // onlyWay: null if the train stands. TRUE or FALSE if it is rolling, toward its front or its rear: then it
    // is a way on which it goes on like that, and never backs up. least: how far it goes before it can
    // stand, in blocks.
    static TrackPlan find(TrackGraph graph, TrackRoute route, List<TrainCar> cars, List<Goal> goals, Boolean onlyWay, double least) {
        if (goals.isEmpty()) return null;
        boolean[] noses = {false, false};
        for (TrainCar car : cars) {
            if (car.isLocomotive()) noses[car.getTrainFacing() > 0.0d ? 0 : 1] = true;
        }

        Search search = new Search(graph, route, cars, goals, least);
        TrackPlan plan = search.find(noses, onlyWay, false);
        return plan != null || onlyWay != null ? plan : search.find(noses, null, true);
    }
}
