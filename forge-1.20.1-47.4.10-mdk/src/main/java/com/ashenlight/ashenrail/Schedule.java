package com.ashenlight.ashenrail;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

// What a train is to do by itself: routes, one after the other, and in each of them stops, one after the
// other. With loop on it begins again after the last. Every locomotive of a train has the same one (see
// Autopilot, which drives the train by it), and the driver writes it in ScheduleScreen.
public final class Schedule {
    public static final int MOST_ROUTES = 32, MOST_STOPS = 64;
    public static final int NAME_LENGTH = 32;
    // how long a train waits at a stop, in seconds: to begin with, and at most
    public static final int WAIT = 10, LONGEST_WAIT = 3600;

    public static final class Route {
        public String name;
        public final List<Stop> stops = new ArrayList<>();

        public Route(String name) {
            this.name = name;
        }

        // for another train: with the same stops, but those are its own
        public Route copy() {
            Route copy = new Route(this.name);
            for (Stop stop : this.stops) {
                Stop other = new Stop();
                other.station = stop.station;
                other.name = stop.name;
                other.any = stop.any;
                other.wait = stop.wait;
                copy.stops.add(other);
            }
            return copy;
        }
    }

    // A stop: one station, or any platform of a station that has several. Until a station has been chosen for
    // it there is none, and the train passes the stop over.
    public static final class Stop {
        // tells this stop from every other, so that a train that is on its way to it still is when the
        // schedule has been changed
        public final UUID key;
        public UUID station = null;
        // the station's name, in case it is gone, and because all its platforms have the same one
        public String name = "";
        public boolean any = false;
        public int wait = WAIT;

        public Stop() {
            this(UUID.randomUUID());
        }

        private Stop(UUID key) {
            this.key = key;
        }

        public void choose(Station station, boolean any) {
            this.station = station.id();
            this.name = station.name();
            this.any = any;
        }

        public boolean isChosen() {
            return this.station != null;
        }

        // the plates that count as this stop, out of every station there is; none if they are all gone
        public List<Station> plates(Collection<Station> all) {
            List<Station> plates = new ArrayList<>();
            if (this.station == null) return plates;

            Station known = null;
            for (Station station : all) {
                if (station.id().equals(this.station)) known = station;
            }
            if (!this.any || known != null && !known.platforms()) {
                if (known != null) plates.add(known);
                return plates;
            }

            for (Station station : all) {
                if (station.platforms() && station.name().equals(this.name)) plates.add(station);
            }
            // (the station has another name now)
            if (plates.isEmpty() && known != null) {
                for (Station station : all) {
                    if (station.platforms() && station.name().equals(known.name())) plates.add(station);
                }
            }
            return plates;
        }

        // what it is called. plates: as above
        public Component title(List<Station> plates) {
            if (plates.isEmpty()) return Component.literal(this.name);
            Station first = plates.get(0);
            return this.any && first.platforms() ? anyPlatform(first.name()) : first.title();
        }
    }

    public static Component anyPlatform(String name) {
        return Component.translatable("gui.ashenrail.station.any_title", name);
    }

    public final List<Route> routes = new ArrayList<>();
    public boolean loop = false;

    public boolean isEmpty() {
        return this.routes.isEmpty();
    }

    // every stop of every route, in the order that the train goes to them
    public List<Stop> stops() {
        List<Stop> stops = new ArrayList<>();
        for (Route route : this.routes) stops.addAll(route.stops);
        return stops;
    }

    // ---- saving and sending ------------------------------------------------------------------------

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Loop", this.loop);
        ListTag list = new ListTag();
        for (Route route : this.routes) {
            CompoundTag routeTag = new CompoundTag();
            routeTag.putString("Name", route.name);
            ListTag stops = new ListTag();
            for (Stop stop : route.stops) {
                CompoundTag stopTag = new CompoundTag();
                stopTag.putUUID("Key", stop.key);
                if (stop.station != null) stopTag.putUUID("Station", stop.station);
                stopTag.putString("Name", stop.name);
                stopTag.putBoolean("Any", stop.any);
                stopTag.putInt("Wait", stop.wait);
                stops.add(stopTag);
            }
            routeTag.put("Stops", stops);
            list.add(routeTag);
        }
        tag.put("Routes", list);
        return tag;
    }

    // (what is too much or too long is left out: it can come from anyone's game)
    public static Schedule fromTag(CompoundTag tag) {
        Schedule schedule = new Schedule();
        schedule.loop = tag.getBoolean("Loop");
        ListTag list = tag.getList("Routes", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(MOST_ROUTES, list.size()); i++) {
            CompoundTag routeTag = list.getCompound(i);
            Route route = new Route(shortened(routeTag.getString("Name")));
            ListTag stops = routeTag.getList("Stops", Tag.TAG_COMPOUND);
            for (int j = 0; j < Math.min(MOST_STOPS, stops.size()); j++) {
                CompoundTag stopTag = stops.getCompound(j);
                Stop stop = stopTag.hasUUID("Key") ? new Stop(stopTag.getUUID("Key")) : new Stop();
                if (stopTag.hasUUID("Station")) stop.station = stopTag.getUUID("Station");
                stop.name = shortened(stopTag.getString("Name"));
                stop.any = stopTag.getBoolean("Any");
                stop.wait = Math.max(0, Math.min(LONGEST_WAIT, stopTag.getInt("Wait")));
                route.stops.add(stop);
            }
            schedule.routes.add(route);
        }
        return schedule;
    }

    private static String shortened(String name) {
        return name.length() <= NAME_LENGTH + 8 ? name : name.substring(0, NAME_LENGTH + 8);
    }
}
