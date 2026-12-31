package com.ashenlight.ashenrail;

// A spot on the track together with a sense of "forward": which edge, how far along it, and
// whether forward points toward the edge's node B.
//
// Moving a cursor is how anything travels along the track. Distances are always given in the
// cursor's own terms (positive = forward), so callers never need to know which way the edge
// underneath happens to run - that changes every time the cursor crosses onto the next edge.
public class TrackCursor {
    // a cursor never needs to cross more edges than this in one move
    private static final int MAX_HOPS = 64;

    public TrackEdge edge;
    public double distance;
    public boolean facingNodeB;

    // Where the track divides, the cursor goes the way its train does (see TrackRoute). Without
    // one it goes straight on.
    private TrackRoute route = null;
    // whether the train is travelling the way this cursor calls forward
    private boolean travelsForward = true;
    // whether the way it takes at a junction is remembered for the rest of the train
    private boolean remembers = false;

    public TrackCursor(TrackEdge edge, double distance, boolean facingNodeB) {
        this.edge = edge;
        this.distance = distance;
        this.facingNodeB = facingNodeB;
    }

    // goes the way this train goes at junctions
    public TrackCursor follow(TrackRoute route, boolean travelsForward) {
        this.route = route;
        this.travelsForward = travelsForward;
        return this;
    }

    // For a cursor that stands for something that is really there - a car, or one of its
    // bogies: the way it takes at a junction is the way its train goes there from then on.
    public TrackCursor remember() {
        this.remembers = true;
        return this;
    }

    // whether going forward (or backward) from here leads toward node B of the current edge
    public boolean headsTowardB(boolean forward) {
        return forward == this.facingNodeB;
    }

    // how much of the current edge is left in that direction
    public double room(boolean forward) {
        return headsTowardB(forward) ? this.edge.length - this.distance : this.distance;
    }

    // Steps off the end of the current edge onto whatever carries on from it. Returns false at
    // the end of the line, leaving the cursor at the very end of the edge. Without a graph (on
    // the client) nothing carries on from anywhere.
    public boolean cross(TrackGraph graph, boolean forward) {
        boolean towardB = headsTowardB(forward);
        this.distance = towardB ? this.edge.length : 0.0d;

        TrackGraph.Connection next = (graph == null) ? null
                : graph.next(this.edge, towardB, this.route, forward == this.travelsForward, this.remembers);
        if (next == null) return false;

        this.edge = next.edge();
        this.distance = next.entersAtA() ? 0.0d : this.edge.length;

        // we keep heading the way we were going. coming in at node A means that way is toward
        // node B, so the cursor faces node B if it was going forward, and away if backing up.
        this.facingNodeB = (next.entersAtA() == forward);
        return true;
    }

    // Moves `delta` blocks along the track, following connections from edge to edge, and
    // returns how far it actually got (same sign as delta, never further). It stops short only
    // at the end of the line.
    public double advance(TrackGraph graph, double delta) {
        if (this.edge == null || delta == 0.0d) return 0.0d;

        boolean forward = delta > 0.0d;
        double remaining = Math.abs(delta);

        for (int hop = 0; hop < MAX_HOPS; hop++) {
            double room = Math.max(0.0d, room(forward));

            if (remaining <= room) {
                this.distance += headsTowardB(forward) ? remaining : -remaining;
                remaining = 0.0d;
                break;
            }

            // use up what is left of this edge, then carry on along the next one
            remaining -= room;
            if (!cross(graph, forward)) break;
        }

        double moved = Math.abs(delta) - remaining;
        return forward ? moved : -moved;
    }
}
