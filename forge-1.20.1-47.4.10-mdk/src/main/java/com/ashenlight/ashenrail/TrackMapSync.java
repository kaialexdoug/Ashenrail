package com.ashenlight.ashenrail;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

// Tells the players' games where the tracks are, so that their maps can draw them (see
// TrackMapLines). The track graph is only on the server; this sends each dimension's tracks as
// plain lines: to a player who joins, and to everyone a moment after the tracks have changed.
public class TrackMapSync {
    // the tracks are not sent again sooner than this after they were last sent, in ticks: track
    // that is being laid changes many times a second
    private static final int AT_MOST_EVERY = 20;

    // one message carries about this many numbers at most (a line is two numbers a point)
    private static final int NUMBERS_A_MESSAGE = 12000;

    // for each graph: {the revision that was last sent, the game time it was sent at}
    private static final Map<TrackGraph, long[]> SENT = new WeakHashMap<>();

    // every tick, for every dimension (see ServerEvents)
    public static void tick(ServerLevel level, TrackGraph graph) {
        long[] sent = SENT.computeIfAbsent(graph, key -> new long[]{graph.getRevision(), 0L});
        if (sent[0] == graph.getRevision() || level.getGameTime() - sent[1] < AT_MOST_EVERY) return;

        sent[0] = graph.getRevision();
        sent[1] = level.getGameTime();
        send(PacketDistributor.ALL.noArg(), level, graph);
    }

    // a player has joined: they are told the tracks of every dimension that has any
    public static void sendAll(ServerPlayer player) {
        for (ServerLevel level : player.server.getAllLevels()) {
            TrackGraph graph = TrackGraph.get(level);
            if (graph != null && graph.hasTrack()) send(PacketDistributor.PLAYER.with(() -> player), level, graph);
        }
    }

    private static void send(PacketDistributor.PacketTarget to, ServerLevel level, TrackGraph graph) {
        // the lines, shared out over as many messages as it takes
        List<List<float[]>> parts = new ArrayList<>();
        List<float[]> part = new ArrayList<>();
        int numbers = 0;
        for (float[] line : graph.mapLines()) {
            if (numbers > 0 && numbers + line.length > NUMBERS_A_MESSAGE) {
                parts.add(part);
                part = new ArrayList<>();
                numbers = 0;
            }
            part.add(line);
            numbers += line.length;
        }
        // (a dimension with no track left is sent too, as one empty part: its lines go)
        parts.add(part);

        for (int i = 0; i < parts.size(); i++) {
            NetworkPacket.CHANNEL.send(to, new TrackMapMessage(level.dimension().location(), i, parts.size(), parts.get(i)));
        }
    }
}
