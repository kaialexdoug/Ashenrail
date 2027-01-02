package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.ashenlight.ashenrail.AshenRail.*;
import static com.ashenlight.ashenrail.TrainCarRenderer.*;

public class TrainCar extends Entity {

    private static final EntityDataAccessor<Float> DISTANCE_ALONG_EDGE = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> WHEEL_ROTATION = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> IS_REVERSED = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.BOOLEAN);
    // how much power a locomotive is putting down right now: 0 = none, 1 = everything it has
    public static final EntityDataAccessor<Float> THROTTLE = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.FLOAT);
    public static final EntityDataAccessor<Float> SPEED = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.FLOAT);
    // where a locomotive's driving lever stands: 1 to LEVER_STEPS are the power steps, 0 is
    // neutral, -1 to -LEVER_STEPS the brake steps
    private static final EntityDataAccessor<Integer> LEVER = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.INT);
    // how hard the brakes of the train this car is in are on: 0 = off, 1 = as hard as they go.
    // every car of the train is told, because every car's wheels are braked.
    private static final EntityDataAccessor<Float> BRAKING = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.FLOAT);

    // TrackEdge itself is never networked. Instead we ship a small description of the edge the
    // car is on (a block span for a straight run, four control points for a curve), which is
    // exact, tiny, and lets the client rebuild an identical edge with pure math. An empty tag
    // means the car is not on an edge. It is one value so that it can never arrive half-updated.
    private static final EntityDataAccessor<CompoundTag> EDGE = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.COMPOUND_TAG);
    // which way the car points along its edge: true if its nose is toward node B
    private static final EntityDataAccessor<Boolean> FACING_NODE_B = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.BOOLEAN);

    // Cars on bogies only (see measureBogies). Both are measured against the track under the
    // middle of the car, so they are small numbers that stay the same on straight track.
    //   BODY_SHIFT: where the body is - x = blocks to the left of the track, y = blocks ahead
    //               along it, z = degrees the body is turned away from it
    //   BOGIE_TURN: x = degrees the front bogie is turned against the body, y = the rear one
    private static final EntityDataAccessor<Vector3f> BODY_SHIFT = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> BOGIE_TURN = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.VECTOR3);
    // The same where the track climbs. (Up and down the way the game has it: degrees downward.)
    //   BODY_RISE: x = blocks the body is above the track, y = degrees its nose points further down
    //   BOGIE_TILT: x = degrees the front bogie points further down than the body, y = the rear one
    private static final EntityDataAccessor<Vector3f> BODY_RISE = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> BOGIE_TILT = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.VECTOR3);

    // Which seat each rider is in: four bits per rider, in the order of getPassengers(), each
    // holding the seat's number plus one. Zero means a client has not been told yet - it
    // hears who the riders are and where they sit in two separate messages.
    private static final EntityDataAccessor<Integer> SEATS = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.INT);

    // which dye colour the car is painted (see "colour" below)
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.INT);
    // whether the lights inside it are on (see "the lights inside" below)
    private static final EntityDataAccessor<Boolean> INTERIOR_LIGHTS = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.BOOLEAN);
    // how its light switch is set: off, on or auto (the number of a LightMode)
    private static final EntityDataAccessor<Byte> INTERIOR_LIGHT_MODE = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.BYTE);
    // how the light switches of its whole train are set (see getTrainLights)
    private static final EntityDataAccessor<Byte> TRAIN_LIGHTS = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.BYTE);
    // whether its horn is sounding (see "the horn" below)
    private static final EntityDataAccessor<Boolean> HORN = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.BOOLEAN);
    // whether a locomotive is switched on (see "the power switch" below)
    private static final EntityDataAccessor<Boolean> POWERED = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.BOOLEAN);
    // whether it has what it needs to be switched on, where it stands (the same)
    private static final EntityDataAccessor<Boolean> SUPPLIED = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.BOOLEAN);
    // the cars coupled to this one at its nose and at its tail: their entity ids, or -1 for
    // none. Clients turn the two couplers toward each other by these (see getCouplerPose).
    private static final EntityDataAccessor<Integer> FRONT_COUPLED = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> REAR_COUPLED = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.INT);
    // whether the car has come off the track (see "derailing" below)
    private static final EntityDataAccessor<Boolean> DERAILED = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.BOOLEAN);
    // Where a car is that has left the track altogether: its place and its yaw. An empty tag means
    // that it is on a track. It is one value, as the edge is, and it is exact.
    private static final EntityDataAccessor<CompoundTag> LOOSE = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.COMPOUND_TAG);
    // what its train is called (see "the train's name" below). Empty: it has no name.
    private static final EntityDataAccessor<String> TRAIN_NAME = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.STRING);
    // locomotives: how fast the train is to go at most, in km/h. 0: as fast as it can.
    private static final EntityDataAccessor<Integer> SPEED_LIMIT = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.INT);
    // locomotives: how far off the plates of a train assembler are, in blocks, and what its driver is
    // told about them (see ZoneStop)
    private static final EntityDataAccessor<Float> ZONE_DISTANCE = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Byte> ZONE_NOTICE = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Component> ZONE_STATION = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.COMPONENT);

    private static final Logger log = LoggerFactory.getLogger(TrainCar.class);

    public TrainCar(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DISTANCE_ALONG_EDGE, 0.0f);
        this.entityData.define(EDGE, new CompoundTag());
        this.entityData.define(FACING_NODE_B, true);
        this.entityData.define(BODY_SHIFT, new Vector3f());
        this.entityData.define(BOGIE_TURN, new Vector3f());
        this.entityData.define(BODY_RISE, new Vector3f());
        this.entityData.define(BOGIE_TILT, new Vector3f());
        this.entityData.define(SEATS, 0);
        this.entityData.define(WHEEL_ROTATION, 0.0f);
        this.entityData.define(IS_REVERSED, false);
        this.entityData.define(THROTTLE, 0.0f);
        this.entityData.define(SPEED, 0.0f);
        this.entityData.define(LEVER, 0);
        this.entityData.define(BRAKING, 0.0f);
        this.entityData.define(COLOR, this.getPlainColor() == null ? 0 : this.getPlainColor().getId());
        this.entityData.define(INTERIOR_LIGHTS, false);
        this.entityData.define(INTERIOR_LIGHT_MODE, LightMode.OFF.id());
        this.entityData.define(TRAIN_LIGHTS, (byte) TRAIN_LIGHTS_NONE);
        this.entityData.define(HORN, false);
        this.entityData.define(POWERED, false);
        this.entityData.define(SUPPLIED, true);
        this.entityData.define(FRONT_COUPLED, -1);
        this.entityData.define(REAR_COUPLED, -1);
        this.entityData.define(DERAILED, false);
        this.entityData.define(LOOSE, new CompoundTag());
        this.entityData.define(TRAIN_NAME, "");
        this.entityData.define(SPEED_LIMIT, 0);
        this.entityData.define(ZONE_DISTANCE, 0.0f);
        this.entityData.define(ZONE_NOTICE, ZoneStop.NONE);
        this.entityData.define(ZONE_STATION, Component.empty());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compoundTag) {
        // (the switch before the lever: the lever cannot stand on power with the switch off)
        this.setPowered(compoundTag.getBoolean("Powered"));
        this.setLever(compoundTag.getInt("Lever"));
        this.entityData.set(IS_REVERSED, compoundTag.getBoolean("Reversed"));
        this.entityData.set(TRAIN_NAME, fittingName(compoundTag.getString("TrainName")));
        this.entityData.set(SPEED_LIMIT, compoundTag.getInt("SpeedLimit"));
        if (compoundTag.contains("Autopilot", Tag.TAG_COMPOUND)) this.autopilot().load(compoundTag.getCompound("Autopilot"));

        // couplers that were let go with the railroad pole, and not yet parted
        this.frontReleased = compoundTag.getBoolean("FrontReleased");
        this.rearReleased = compoundTag.getBoolean("RearReleased");
        // a car that had come off the track is still off it
        this.entityData.set(DERAILED, compoundTag.getBoolean("Derailed"));
        // (the trains that come back with the world couple up again without a sound)
        this.quietCoupling = QUIET_AFTER_LOADING;

        // (cars saved before there were colours have none, and stay the plain one)
        if (this.getPlainColor() != null && compoundTag.contains("Color", Tag.TAG_STRING)) {
            this.setColor(DyeColor.byName(compoundTag.getString("Color"), this.getPlainColor()));
        }
        this.setInteriorLightMode(LightMode.byId(compoundTag.getByte("InteriorLights")));

        this.riderSeats.clear();
        ListTag seats = compoundTag.getList("Seats", Tag.TAG_COMPOUND);
        for (int i = 0; i < seats.size(); i++) {
            CompoundTag entry = seats.getCompound(i);
            if (entry.hasUUID("Rider")) this.riderSeats.put(entry.getUUID("Rider"), entry.getInt("Seat"));
        }

        // (before the car is put on its track: its bogies go by this)
        this.ownRoute.load(compoundTag.getList("Route", Tag.TAG_COMPOUND));

        // a car that had left the track stands where it was, and has no track to look for
        if (compoundTag.contains("Loose", Tag.TAG_COMPOUND)) {
            this.entityData.set(LOOSE, compoundTag.getCompound("Loose").copy());
            this.slide = new CarSlide(this, Vec3.ZERO);
            if (this.getBogieOffset() > 0.0d) this.entityData.set(BOGIE_TURN, this.askewBogies());
            this.placeLoose();
            return;
        }

        TrackEdge saved = null;

        if (compoundTag.contains("Edge", Tag.TAG_COMPOUND)) {
            saved = TrackEdge.fromTag(compoundTag.getCompound("Edge"));
        } else if (compoundTag.contains("EdgeStart") && compoundTag.contains("EdgeEnd")) {
            // cars saved before diagonal track existed: a block span and an axis (0 = x, 1 = z)
            saved = TrackEdge.straight(
                    NbtUtils.readBlockPos(compoundTag.getCompound("EdgeStart")),
                    NbtUtils.readBlockPos(compoundTag.getCompound("EdgeEnd")),
                    compoundTag.getInt("EdgeAxis") == 0 ? TrackShape.X : TrackShape.Z
            );
        }
        if (saved == null) return;

        // Prefer the graph's own copy of the edge, because only that one is connected to the
        // rest of the track. If the track has changed since the car was saved, ride the saved
        // shape for now; being flagged as removed makes the first tick look for what is there.
        TrackGraph graph = TrackGraph.get(this.level());
        TrackEdge known = (graph != null) ? graph.findMatching(saved) : null;
        if (known == null) saved.removed = true;

        this.currentEdge = (known != null) ? known : saved;

        this.distanceAlongEdge = Mth.clamp(compoundTag.getDouble("DistanceAlongEdge"), 0.0d, this.currentEdge.length);
        this.prevDistanceAlongEdge = this.distanceAlongEdge;

        if (compoundTag.contains("FacingNodeB")) {
            this.facingNodeB = compoundTag.getBoolean("FacingNodeB");
        } else {
            // older saves only have the yaw, which is already loaded by the time we get here
            this.facingNodeB = forwardFromYaw(this.getYRot()).dot(this.currentEdge.tangentAt(this.distanceAlongEdge)) > 0.0d;
        }

        this.currentEdge.addTrainCar(this);
        measureBogies();
        publishEdgeToClients();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compoundTag) {
        // where the driving lever and the reverser were left, and whether the locomotive was
        // switched on
        if (this.isLocomotive()) {
            compoundTag.putInt("Lever", this.getLever());
            compoundTag.putBoolean("Powered", this.isPowered());
            compoundTag.putBoolean("Reversed", this.isReversed());
            if (this.getSpeedLimit() > 0) compoundTag.putInt("SpeedLimit", this.getSpeedLimit());
            if (!this.autopilot().isBlank()) compoundTag.put("Autopilot", this.autopilot().save());
        }
        if (!this.getTrainName().isEmpty()) compoundTag.putString("TrainName", this.getTrainName());

        if (this.getPlainColor() != null) compoundTag.putString("Color", this.getColor().getName());
        if (this.hasInteriorLights()) compoundTag.putByte("InteriorLights", this.getInteriorLightMode().id());

        if (this.frontReleased) compoundTag.putBoolean("FrontReleased", true);
        if (this.rearReleased) compoundTag.putBoolean("RearReleased", true);
        if (this.isDerailed()) compoundTag.putBoolean("Derailed", true);
        if (this.isLoose()) compoundTag.put("Loose", this.entityData.get(LOOSE).copy());

        if (this.currentEdge != null) {
            compoundTag.put("Edge", this.currentEdge.toTag());
            compoundTag.putDouble("DistanceAlongEdge", this.distanceAlongEdge);
            compoundTag.putBoolean("FacingNodeB", this.facingNodeB);
        }

        // the way its train goes at the junctions it is standing across
        ListTag route = this.route().save();
        if (!route.isEmpty()) compoundTag.put("Route", route);

        // who sits where, so that riders saved with the car come back to their own seat
        if (!this.riderSeats.isEmpty()) {
            ListTag seats = new ListTag();
            this.riderSeats.forEach((rider, seat) -> {
                CompoundTag entry = new CompoundTag();
                entry.putUUID("Rider", rider);
                entry.putInt("Seat", seat);
                seats.add(entry);
            });
            compoundTag.put("Seats", seats);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void setYRot(float yRot) {
        super.setYRot(yRot);
        this.setBoundingBox(this.makeBoundingBox(this.getX(), this.getY(), this.getZ()));
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isInvulnerableTo(source)) {
            return false;
        }

        // Nothing that is shot or thrown does anything to a car. (An arrow that is refused
        // like this bounces off, and a snowball breaks on it, as they do on anything they
        // cannot hurt.)
        if (source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile) {
            return false;
        }

        if (!this.level().isClientSide && !this.isRemoved()) {
            this.level().playSound(null, this.getX(), this.getY() + 1.0d, this.getZ(), CAR_BREAK_SOUND.get(), SoundSource.NEUTRAL, 1.0f, TrainAssemblerBlockEntity.LOWEST);
            this.discard();

            if (!source.isCreativePlayer()) dropCarItem();
        }

        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        InteractionResult poled = this.pole(player, hand);
        if (poled != null) return poled;

        InteractionResult dyed = this.dye(player, hand);
        if (dyed != null) return dyed;

        InteractionResult filled = this.fill(player, hand);
        if (filled != null) return filled;

        // (a car with no seats is not one to get on, and nor is a wreck)
        if (player.isSecondaryUseActive() || this.getSeatCount() <= 0 || this.isDerailed()) {
            return InteractionResult.PASS;
        }

        boolean isClientSide = this.level().isClientSide;

        if (!isClientSide) {
            if (player.startRiding(this)) {
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }

        return InteractionResult.SUCCESS;
    }

    // A click with something that goes into the car, or that it has to say no to: coal into a
    // tender, water into a boiler. Returns null when the click is not that. (Only cars with one
    // seat or none ask this: a car with more answers a click in interactAt.)
    protected InteractionResult fill(Player player, InteractionHand hand) {
        return null;
    }

    // Server: empties a full bucket into the tank that the car runs on, if it has one, this is the
    // liquid for it and there is any room. Returns what is then held in the bucket's place.
    public ItemStack pour(Player player, ItemStack bucket) {
        return bucket;
    }

    // VARIANT RELATED STUFF

    public String getTextureId() {
        return "default";
    }

    public String getModelId() {
        return "default";
    }

    // ---- colour ---------------------------------------------------------------------------
    //
    // Locomotives, ore cars and tenders come in the sixteen dye colours. The colour belongs to the car:
    // it is saved with it, and known on clients, which pick the texture by it. There is an item
    // for each colour, and a car on the track takes the colour of a dye it is clicked with. The
    // colour a car had before the others were added keeps the plain names ("steam_locomotive",
    // for its item and for its texture), and the others have their colour in front
    // ("blue_steam_locomotive").

    // the colour that has the plain names, or null for a car that does not come in colours
    public DyeColor getPlainColor() {
        return null;
    }

    public DyeColor getColor() {
        return DyeColor.byId(this.entityData.get(COLOR));
    }

    public void setColor(DyeColor color) {
        this.entityData.set(COLOR, color.getId());
    }

    // Which of its looks a car has: for most cars that is their colour, by the number the game has for it. A
    // car that comes in something else than colours says so here (see WoodenPassengerCar), and so does
    // one that comes in more than one form (see ElectricLocomotive). The train assembler and the cars' items go by this.
    public int getVariant() {
        return this.getColor().getId();
    }

    public void setVariant(int variant) {
        this.setColor(DyeColor.byId(variant));
    }

    // the colour of its box on the map, or null for the one of cars without any
    public DyeColor getMapColor() {
        return this.getPlainColor() == null ? null : this.getColor();
    }

    // A car that comes in colours takes the colour of a dye it is clicked with, as a sheep
    // does, and the dye is used up (not in creative mode). Returns null when the click is not
    // that - there is no dye in that hand, or the car has that colour already - and so means
    // what a click means otherwise.
    private InteractionResult dye(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (this.getPlainColor() == null || !(held.getItem() instanceof DyeItem dye)) return null;
        if (dye.getDyeColor() == this.getColor()) return null;

        if (!this.level().isClientSide) {
            this.setColor(dye.getDyeColor());
            this.level().playSound(null, this, SoundEvents.DYE_USE, SoundSource.PLAYERS, 1.0f, 1.0f);
            if (!player.getAbilities().instabuild) held.shrink(1);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    // A click with the railroad pole picks the car out instead of getting on it: two cars
    // picked one after the other are uncoupled from each other. Crouching, the click turns the
    // car around (see RailroadPoleItem). Returns null when the click is not that.
    private InteractionResult pole(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!(held.getItem() instanceof RailroadPoleItem)) return null;

        if (!this.level().isClientSide) {
            if (player.isSecondaryUseActive()) RailroadPoleItem.turn(player, this);
            else RailroadPoleItem.click(held, player, this);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    // the name of a car in a colour: of its item, and of its texture
    public static String coloredId(String car, DyeColor color, DyeColor plain) {
        return color == plain ? car : color.getName() + "_" + car;
    }

    // ---- the lights inside ----------------------------------------------------------------
    //
    // A car with a room in it - a locomotive's cab, a passenger car - has lamps on its ceiling.
    // (Not the steam locomotive's, which is open, and has its fire.)
    // Anyone riding it can set its light switch in the train menu: on, off, or auto, which
    // leaves the lamps to the daylight - they come on when it gets dark round the car, at night
    // or in a tunnel, and go out when it is light again. The menu can also set the switch of
    // every car of the train at once. In a car that has no power switch, the power key throws
    // the switch over as well. The lights have nothing to do with the power switch, or with
    // live track: they work wherever the car stands. They are off when a car is put on the
    // track, and go out for good when it derails. The server keeps the switch and says whether
    // the lamps are lit, and clients are told both, and how the switches of the whole train are set: they draw the inside of the
    // car lit (see InteriorLights), and show the switches in the menu.

    public boolean hasInteriorLights() {
        return false;
    }

    // whether the lamps are lit now
    public boolean areInteriorLightsOn() {
        return this.entityData.get(INTERIOR_LIGHTS);
    }

    public LightMode getInteriorLightMode() {
        return LightMode.byId(this.entityData.get(INTERIOR_LIGHT_MODE));
    }

    // server: sets the switch. On auto the lamps are lit or not by how dark it is now. (A car
    // that is still being read from its save cannot look yet: it does on its first tick, and
    // does not wait then.)
    public void setInteriorLightMode(LightMode mode) {
        if (!this.hasInteriorLights() || this.isDerailed()) mode = LightMode.OFF;
        boolean here = this.isAddedToWorld();
        this.entityData.set(INTERIOR_LIGHT_MODE, mode.id());
        this.entityData.set(INTERIOR_LIGHTS, mode == LightMode.ON || (mode == LightMode.AUTO && here && this.isDarkAround()));
        this.autoLightsWait = here ? 0 : AUTO_LIGHTS_OFF_AFTER;
    }

    // server: the switch set to on or to off (not to auto: the lamps stay as this leaves them)
    public void setInteriorLights(boolean on) {
        this.setInteriorLightMode(on ? LightMode.ON : LightMode.OFF);
    }

    // On auto, the lamps are lit while the light round the car is below this. (That light is
    // the brighter of the sky's, as dim as the hour and the weather make it, and that of the
    // lamps and torches near by: a clear night under the open sky is 4.)
    public static final int AUTO_LIGHTS_BELOW = 5;
    // A car sees to its lights every half second. On auto, its lamps come on once it has been
    // dark for a second, and go out once it has been light for three: a train running past the
    // torches of a tunnel does not flick them.
    private static final int LIGHTS_LOOK = 10;
    private static final int AUTO_LIGHTS_ON_AFTER = 20;
    private static final int AUTO_LIGHTS_OFF_AFTER = 60;
    // server, on auto: for how many ticks the light round the car has disagreed with its lamps
    private int autoLightsWait = 0;

    // (the block the body of the car is in, over the track)
    private boolean isDarkAround() {
        net.minecraft.core.BlockPos inside = net.minecraft.core.BlockPos.containing(this.getX(), this.getY() + 1.0d, this.getZ());
        return this.level().getMaxLocalRawBrightness(inside) < AUTO_LIGHTS_BELOW;
    }

    // (The game calls this once a tick, from tick(). Only the lights use it.)
    @Override
    public void baseTick() {
        super.baseTick();
        if (this.level().isClientSide || this.tickCount % LIGHTS_LOOK != 0) return;

        // (somebody may have been sitting in a wreck when the world was saved, before they were
        // thrown out of them)
        if (this.isDerailed() && this.isVehicle()) this.throwOutRiders();

        // (cars join and leave a train, and a switch can be set from elsewhere)
        this.entityData.set(TRAIN_LIGHTS, this.trainLights());

        if (this.getInteriorLightMode() != LightMode.AUTO) return;
        boolean lit = this.areInteriorLightsOn();
        if (this.isDarkAround() == lit) {
            this.autoLightsWait = 0;
            return;
        }
        this.autoLightsWait += LIGHTS_LOOK;
        if (this.autoLightsWait >= (lit ? AUTO_LIGHTS_OFF_AFTER : AUTO_LIGHTS_ON_AFTER)) {
            this.entityData.set(INTERIOR_LIGHTS, !lit);
            this.autoLightsWait = 0;
        }
    }

    // A light switch is smaller than the power switch, and clicks higher and more quietly.
    private static final float LIGHTS_ON_PITCH = 1.3f;
    private static final float LIGHTS_OFF_PITCH = 1.15f;

    private void clickLightSwitch(LightMode mode) {
        this.level().playSound(null, this.getX(), this.getY() + 1.0d, this.getZ(),
                SoundEvents.LEVER_CLICK, SoundSource.NEUTRAL, 0.35f, mode == LightMode.OFF ? LIGHTS_OFF_PITCH : LIGHTS_ON_PITCH);
    }

    // server: sets this car's light switch, with the click of it
    public void switchInteriorLights(LightMode mode) {
        if (!this.hasInteriorLights()) return;
        this.setInteriorLightMode(mode);
        this.clickLightSwitch(mode);
        this.tellTrainLights();
    }

    // server: sets the light switch of every car of this car's train (a car with no lights has
    // none to set), with one click, here
    public void switchTrainInteriorLights(LightMode mode) {
        boolean any = false;
        for (TrainCar car : this.getGroupCars()) {
            if (!car.hasInteriorLights()) continue;
            car.setInteriorLightMode(mode);
            any = true;
        }
        if (any) this.clickLightSwitch(mode);
        this.tellTrainLights();
    }

    // How the light switches of this car's whole train are set, for the train menu: the number
    // of a LightMode if every car of it that has lights is at that setting, TRAIN_LIGHTS_MIXED
    // if they are at different ones, TRAIN_LIGHTS_NONE if no car of it has lights. The server
    // works it out and clients are told: they do not know all of a long train.
    public static final int TRAIN_LIGHTS_MIXED = -1;
    public static final int TRAIN_LIGHTS_NONE = -2;

    public int getTrainLights() {
        return this.entityData.get(TRAIN_LIGHTS);
    }

    private byte trainLights() {
        LightMode shared = null;
        for (TrainCar car : this.getGroupCars()) {
            if (!car.hasInteriorLights()) continue;
            LightMode mode = car.getInteriorLightMode();
            if (shared == null) shared = mode;
            else if (shared != mode) return TRAIN_LIGHTS_MIXED;
        }
        return shared == null ? TRAIN_LIGHTS_NONE : shared.id();
    }

    // server: a switch has just been set - every car of the train says so at once (the menu of
    // someone in another car shows it without waiting)
    private void tellTrainLights() {
        byte now = this.trainLights();
        for (TrainCar car : this.getGroupCars()) car.entityData.set(TRAIN_LIGHTS, now);
    }

    // ---- the horn -------------------------------------------------------------------------
    //
    // A locomotive's horn sounds for as long as someone riding it holds the horn key - if the
    // locomotive is switched on: one that is switched off has no horn (see "the power switch").
    // The server only keeps whether it is on. The sound itself (HornSounds), and the steam
    // locomotive's jet of steam, are made by each client that can see the locomotive.

    // what the horn of this car sounds like, or null if it has none
    public SoundEvent getHornSound() {
        return null;
    }

    // How far under its note this car's horn starts and ends, as a share of the note (0.14 is
    // a little more than two semitones). 0: it stays on its note, and only swells and fades.
    public float getHornFlat() {
        return 0.0f;
    }

    public boolean isHornOn() {
        return this.entityData.get(HORN);
    }

    // who is holding the horn key (server only)
    private Entity hornBlower = null;

    // called on the server when a rider presses the horn key or lets go of it
    public void blowHorn(Entity rider, boolean on) {
        if (on) {
            if (this.getHornSound() == null || !this.isPowered()) return;
            this.hornBlower = rider;
            this.entityData.set(HORN, true);
        } else if (rider == this.hornBlower) {
            this.hornBlower = null;
            this.entityData.set(HORN, false);
        }
    }

    public Vec3 getSeatOffset() {
        return new Vec3(0.0d, 0.6d, 0.0d);
    }

    // Cars with more than one seat say how many, where each one is, and which of them look
    // back down the train. A rider picks a seat by right-clicking the part of the car it is in.
    public int getSeatCount() {
        return 1;
    }

    public Vec3 getSeatOffset(int seat) {
        return this.getSeatOffset();
    }

    public boolean seatFacesBackward(int seat) {
        return false;
    }

    // How far each bogie's pin is from the middle of the car, in blocks. 0 means the car has
    // no bogies: it sits on the track at one point and points along the track there.
    public double getBogieOffset() {
        return 0.0d;
    }

    // Where the axles are: how far each one is from the middle of the car, toward its front,
    // in blocks. (The sparks come from under them.)
    public double[] getAxleOffsets() {
        return new double[0];
    }

    // The same for the rear bogie's pin, for a car whose two bogies are not the same distance
    // from its middle. getBogieOffset() is then the front one.
    public double getRearBogieOffset() {
        return this.getBogieOffset();
    }

    public double getWheelRadius() {
        return DEFAULT_WHEEL_RADIUS;
    }

    public static final double DEFAULT_LENGTH = 4.0d;
    public static final double  DEFAULT_WIDTH = 1.5d;
    public static final double DEFAULT_WHEEL_RADIUS = 3.0d;

    public double getCarLength() {
        return DEFAULT_LENGTH;
    }

    public double getCarWidth() {
        return DEFAULT_WIDTH;
    }

    // how high the top of the car is above the bottom of the track it stands on, in blocks
    // ---- what keeps the rain off -----------------------------------------------------------

    // A part of a car that rain and snow do not fall through: its roof, over a room, or the top
    // of something solid. It reaches from `from` to `to` along the car (forward of the middle
    // of it, toward its nose), `halfWidth` to either side, and is `height` over the track - in
    // blocks. The weather ends on it (see WeatherOverCars).
    public record Cover(double from, double to, double halfWidth, double height) {
        // in the units the models are made in, 16 to the block
        public static Cover ofModel(double from, double to, double halfWidth, double height) {
            return new Cover(from / 16.0d, to / 16.0d, halfWidth / 16.0d, height / 16.0d);
        }
    }

    // (none: an open car, which it rains into)
    public List<Cover> getCovers() {
        return List.of();
    }

    public double getCarHeight() {
        return 2.5d;
    }

    // The same two for the car as it is now: one that lies on its side (see "on its side") is wider
    // than it is high. `getHeightNow` is above the car's own place, as the height is.
    public double getWidthNow() {
        double over = Math.toRadians(Math.abs(this.tipped));
        return this.getCarWidth() * Math.cos(over) + (this.getCarHeight() - WHEELS) * Math.sin(over);
    }

    public double getHeightNow() {
        double over = Math.toRadians(Math.abs(this.tipped));
        return WHEELS + this.getCarWidth() * Math.sin(over) + (this.getCarHeight() - WHEELS) * Math.cos(over);
    }

    // what the rain falls on of the car as it is now
    public List<Cover> getCoversNow() {
        if (this.tipped == 0.0f) return this.getCovers();
        return List.of(new Cover(-this.getCarLength() / 2.0d, this.getCarLength() / 2.0d, this.getWidthNow() / 2.0d, this.getHeightNow()));
    }

    public boolean isLocomotive() {
        return false;
    }

    // true for cars with a motor sound (played on the client by EngineSounds)
    public boolean hasEngineSound() {
        return false;
    }

    // the recordings of this car's engine, for a car with a motor sound
    public EngineSet getEngineSet() {
        return null;
    }

    // What a car with an engine sounds like for as long as it is switched on, whatever its
    // lever is doing: the sound's name, how loud it is at the normal setting (1 is the sound
    // file at full volume), and how much of that is left while the engine is heard working
    // (1: it does not change). These are the electric locomotive's buzz.
    public String getIdleSound() {
        return "engine/electric_idle";
    }

    public float getIdleVolume() {
        return 0.3f;
    }

    public float getIdleUnderEngine() {
        return 1.0f;
    }

    // ---- the power switch -----------------------------------------------------------------
    //
    // A locomotive has a switch, which its driver throws with the power key. Switched on, its
    // lamps are lit and its engine is heard: idling, and working when the lever asks for it.
    // Switched off it is dark, its engine and its horn are silent, and its lever gives no
    // power: it cannot be moved above neutral. (The brakes work either way, so that a train
    // can always be stopped.) A locomotive is switched off when it is put on the track. The server keeps the
    // switch, and clients are told.
    //
    // (The steam locomotive has no switch. It counts as switched on for as long as it has what it
    // needs to run: see SteamLocomotive.)

    public boolean hasPowerSwitch() {
        return this.isLocomotive();
    }

    public boolean isPowered() {
        return this.entityData.get(POWERED);
    }

    public void setPowered(boolean powered) {
        this.entityData.set(POWERED, powered);
        // a lever left on power goes back to neutral, and a horn that is sounding stops
        if (!powered && this.getLever() > 0) this.setLever(0);
        if (!powered && this.isHornOn()) {
            this.hornBlower = null;
            this.entityData.set(HORN, false);
        }
    }

    // The switch is a small one: it clicks higher than the reverser, and higher going on than
    // going off.
    private static final float SWITCH_ON_PITCH = 0.9f;
    private static final float SWITCH_OFF_PITCH = 0.75f;

    // server: throws the switch, with the click of it
    public void switchPower(boolean on) {
        // (a derailed locomotive has no power: see "derailing")
        if (on && this.isDerailed()) return;

        this.setPowered(on);
        this.level().playSound(null, this.getX(), this.getY() + 1.0d, this.getZ(),
                SoundEvents.LEVER_CLICK, SoundSource.NEUTRAL, 0.5f, on ? SWITCH_ON_PITCH : SWITCH_OFF_PITCH);
    }

    // Server: whether the locomotive has what it needs to be switched on, where it stands. (An
    // electric locomotive needs live powered track, a steam locomotive water and something to
    // burn: see ElectricLocomotive and SteamLocomotive.)
    public boolean hasPowerSupply() {
        return true;
    }

    // why it cannot be switched on, while it cannot
    public Component getNoPowerMessage() {
        return Component.translatable(this.isDerailed() ? "message.ashenrail.power.derailed" : "message.ashenrail.power.none");
    }

    // The same, as it was when the locomotive last ticked. Clients are told this one: the
    // driver's display says so when there is no power to be had (see LeverHud).
    public boolean isSupplied() {
        return this.entityData.get(SUPPLIED);
    }

    // Server: whether any of the track the car stands on - under its middle, or under either
    // of its bogies - is powered track with power on it.
    public boolean touchesLiveTrack() {
        TrackGraph graph = TrackGraph.get(this.level());
        if (graph == null || this.currentEdge == null) return false;

        for (double offset : new double[]{0.0d, this.getBogieOffset(), -this.getRearBogieOffset()}) {
            TrackCursor cursor = this.cursor();
            cursor.advance(graph, offset);
            if (graph.isLiveAt(this.level(), cursor.edge, cursor.distance)) return true;
        }
        return false;
    }

    // drops the item the car was put on the track with (each kind of car has its own)
    public void dropCarItem() {
    }

    // takes everything out of the car that is an item, in stacks (a car that is taken apart gives it
    // back: see TrainAssemblerBlockEntity)
    public List<ItemStack> takeContents() {
        return List.of();
    }

    // so many pieces of one thing, as stacks
    protected static List<ItemStack> inStacks(ItemStack piece, int count) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int left = count; left > 0 && !piece.isEmpty(); left -= piece.getMaxStackSize()) {
            stacks.add(piece.copyWithCount(Math.min(left, piece.getMaxStackSize())));
        }
        return stacks;
    }

    // ---- junctions ------------------------------------------------------------------------
    //
    // Where the track divides, a train goes the way its driver steers: to the left while the
    // key for left is held, to the right while the key for right is, and otherwise straight on
    // - left and right as seen in the direction the train is travelling. The first car to reach
    // the junction decides, and the rest of the train follows it (see TrackRoute). The server
    // keeps the steering, as it keeps the lever.

    // the route of a car that is on its own (a car in a train goes by the train's)
    private final TrackRoute ownRoute = new TrackRoute();

    public TrackRoute route() {
        return this.assembly == null ? this.ownRoute : this.assembly.route;
    }

    // what this locomotive's driver is steering: -1 left, 0 straight on, 1 right
    private int steer = 0;
    // who is holding the key (server only)
    private Entity steerer = null;

    public int getSteer() {
        return this.steer;
    }

    // called on the server when the driver presses a steering key or lets go of it
    public void steer(Entity driver, int steer) {
        this.steer = Mth.clamp(steer, -1, 1);
        this.steerer = this.steer == 0 ? null : driver;
    }


    // ---- seats ----------------------------------------------------------------------------

    // server only: the seat of each rider, by the rider's UUID
    private final Map<UUID, Integer> riderSeats = new HashMap<>();
    // server only: the seat asked for by the click that is being handled right now (-1 = any)
    private int wantedSeat = -1;
    // Riders that have already been turned to face the way their seat does. It is tidied up
    // in tick() rather than when a rider leaves, because a client takes every rider off and
    // puts them back on whenever anyone gets on or off, and the ones who stay must not be
    // turned again.
    private final Set<Integer> turnedRiders = new HashSet<>();

    private boolean hasPassengerWithId(int id) {
        for (Entity passenger : this.getPassengers()) {
            if (passenger.getId() == id) return true;
        }
        return false;
    }

    // the seat a rider is in, or -1 while that is not known yet. works on both sides.
    private int findSeatOf(Entity passenger) {
        int index = this.getPassengers().indexOf(passenger);
        if (index < 0 || index > 7) return -1;

        int seat = ((this.entityData.get(SEATS) >> (index * 4)) & 0xF) - 1;
        return Math.min(seat, this.getSeatCount() - 1);
    }

    // the seat a rider is in. works on both sides.
    public int getSeatOf(Entity passenger) {
        return Math.max(findSeatOf(passenger), 0);
    }

    private boolean isSeatTaken(int seat) {
        for (Entity passenger : this.getPassengers()) {
            Integer taken = this.riderSeats.get(passenger.getUUID());
            if (taken != null && taken == seat) return true;
        }
        return false;
    }

    // tells clients who sits where
    private void publishSeats() {
        int packed = 0;
        List<Entity> passengers = this.getPassengers();
        for (int i = 0; i < passengers.size() && i < 8; i++) {
            packed |= ((this.riderSeats.getOrDefault(passengers.get(i).getUUID(), 0) + 1) & 0xF) << (i * 4);
        }
        this.entityData.set(SEATS, packed);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return !this.isDerailed() && this.getPassengers().size() < this.getSeatCount();
    }

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (this.level().isClientSide) return;

        // The seat that was clicked, or the one the rider was saved in, if it is free;
        // otherwise the first free one.
        Integer seat = this.wantedSeat >= 0 ? Integer.valueOf(this.wantedSeat) : this.riderSeats.get(passenger.getUUID());
        this.riderSeats.remove(passenger.getUUID());
        if (seat == null || seat >= this.getSeatCount() || isSeatTaken(seat)) {
            seat = 0;
            while (seat < this.getSeatCount() - 1 && isSeatTaken(seat)) seat++;
        }

        this.riderSeats.put(passenger.getUUID(), seat);
        publishSeats();
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (this.level().isClientSide) return;

        // (someone who leaves the game comes back to their seat: see TrainYard)
        if (passenger.getUUID().equals(this.leaving)) this.leaving = null;
        else this.riderSeats.remove(passenger.getUUID());
        publishSeats();
    }

    // server only: the rider who is just leaving the game
    private UUID leaving = null;

    void keepSeat(Entity rider) {
        this.leaving = rider.getUUID();
    }

    boolean keepsSeatOf(Entity rider) {
        return this.riderSeats.containsKey(rider.getUUID());
    }

    void giveUpSeatOf(Entity rider) {
        this.riderSeats.remove(rider.getUUID());
    }

    // (The game takes what somebody rides out of the world when they leave, and keeps it with them. This
    // stays with its train.)
    @Override
    public boolean hasExactlyOnePlayerPassenger() {
        return false;
    }

    // Right-clicking a car with several seats puts the player in the seat nearest to where
    // they clicked. (Cars with one seat are handled by interact, below.)
    @Override
    public InteractionResult interactAt(Player player, Vec3 hit, InteractionHand hand) {
        // (a click with the railroad pole picks the car out, whichever of its seats is nearest)
        InteractionResult poled = this.pole(player, hand);
        if (poled != null) return poled;

        // (a click with a dye paints the car, whichever of its seats is nearest)
        InteractionResult dyed = this.dye(player, hand);
        if (dyed != null) return dyed;

        if (this.getSeatCount() <= 1 || player.isSecondaryUseActive() || this.isDerailed()) {
            return InteractionResult.PASS;
        }
        if (this.level().isClientSide) {
            return InteractionResult.SUCCESS;
        }

        // `hit` is measured from the car's position; how far toward the nose is it?
        double along = hit.dot(forwardFromYaw(this.getYRot()));

        int best = -1;
        for (int seat = 0; seat < this.getSeatCount(); seat++) {
            if (isSeatTaken(seat)) continue;
            if (best < 0 || Math.abs(this.getSeatOffset(seat).z - along) < Math.abs(this.getSeatOffset(best).z - along)) {
                best = seat;
            }
        }
        if (best < 0) return InteractionResult.PASS;

        this.wantedSeat = best;
        boolean riding = player.startRiding(this);
        this.wantedSeat = -1;
        return riding ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    @Override
    public void positionRider(Entity passenger, Entity.MoveFunction moveFunction) {
        // called once per tick from Entity.rideTick(), never from the renderer - the passenger
        // gets its own xOld -> x frame interpolation exactly like the car does.
        if (this.hasPassenger(passenger)) {
            int seat = this.getSeatOf(passenger);
            Vec3 offset = this.getSeatOffset(seat);

            // someone who has just sat down in a car with cabs looks out of their own
            // cab's windscreen to begin with
            if (this.getSeatCount() > 1 && findSeatOf(passenger) >= 0 && this.turnedRiders.add(passenger.getId())) {
                float facing = this.getYRot() + (this.seatFacesBackward(seat) ? 180.0f : 0.0f);
                passenger.setYRot(facing);
                passenger.setYHeadRot(facing);
                passenger.yRotO = facing;
            }

            // (a rider sits upright on a slope as well: it is their eyes that stay where they are in the car)
            double eyes = passenger.getEyeHeight();
            Vec3 place = this.spotOn(offset.add(0.0d, eyes, 0.0d));
            moveFunction.accept(passenger, place.x, place.y - eyes, place.z);

            // turn the rider with the car, the way a boat does, so going round a curve does
            // not leave them looking out of the side window
            if (this.turnedAround) {
                // (all at once, as the car is: they are not seen to fly round through it)
                passenger.setYRot(passenger.getYRot() + this.yawChange);
                passenger.setYHeadRot(passenger.getYHeadRot() + this.yawChange);
                passenger.setOldPosAndRot();
                passenger.xo = passenger.xOld = passenger.getX() - (this.getX() - this.xo);
                passenger.zo = passenger.zOld = passenger.getZ() - (this.getZ() - this.zo);
                if (passenger instanceof LivingEntity living) {
                    living.yHeadRotO = living.yHeadRot;
                    living.yBodyRot += this.yawChange;
                    living.yBodyRotO = living.yBodyRot;
                }
            } else if (Math.abs(this.yawChange) < 45.0f) {
                passenger.setYRot(passenger.getYRot() + this.yawChange);
                passenger.setYHeadRot(passenger.getYHeadRot() + this.yawChange);
            }
        }
    }

    // ---- places on the car ------------------------------------------------------------------
    //
    // Measured from its position, which is on the ground under the middle of it, in its own terms:
    // across it (to the right of someone who faces its tail), up, and toward its nose. In the world
    // the car is turned, and tilted where the track climbs.

    // something in the car's own terms, as it is in the world
    public Vec3 inWorld(Vec3 own) {
        double yaw = Math.toRadians(this.getYRot()), pitch = Math.toRadians(-this.getXRot());
        double flat = own.z * Math.cos(pitch) - own.y * Math.sin(pitch);
        return new Vec3(own.x * Math.cos(yaw) - flat * Math.sin(yaw),
                own.y * Math.cos(pitch) + own.z * Math.sin(pitch),
                own.x * Math.sin(yaw) + flat * Math.cos(yaw));
    }

    // and the other way round
    public Vec3 inOwnTerms(Vec3 world) {
        double yaw = Math.toRadians(this.getYRot()), pitch = Math.toRadians(-this.getXRot());
        double flat = -world.x * Math.sin(yaw) + world.z * Math.cos(yaw);
        return new Vec3(world.x * Math.cos(yaw) + world.z * Math.sin(yaw),
                world.y * Math.cos(pitch) - flat * Math.sin(pitch),
                world.y * Math.sin(pitch) + flat * Math.cos(pitch));
    }

    // where a place on the car is in the world
    public Vec3 spotOn(Vec3 own) {
        return this.position().add(this.inWorld(own));
    }

    // how much higher the car stands this far from its middle toward its nose, in blocks along the ground
    public double getRiseAt(double along) {
        double half = this.getCarLength() / 2.0d;
        return Mth.clamp(along, -half, half) * Math.tan(Math.toRadians(-this.getXRot()));
    }

    // how far the car turned during its last tick, in degrees
    private float yawChange = 0.0f;
    // true if that was because it was turned around where it was (see turnAround)
    private boolean turnedAround = false;

    // ---- leaning in curves ----------------------------------------------------------------
    //
    // A car's body rides on springs. In a curve it is thrown outward and leans that way - the
    // tighter the curve and the faster the car, the further. It does not jump to its lean or
    // back out of it: it swings there, a little past, and settles. When the curve ends, or
    // the car stops in the middle of one, it sways back upright the same way.
    //
    // This is only how the car looks, so every client works it out for itself.

    // How far the body leans for how hard it is thrown outward (see updateLean): this many
    // degrees for each block per tick per tick, while the lean is small. The harder it is
    // thrown the less each bit more adds, and it never settles past MOST_LEAN degrees.
    public static final double LEAN_PER_PUSH = 110.0d;
    public static final double MOST_LEAN = 3.0d;
    // The springs: how strongly the body is pulled toward where it should lean, and how much
    // of its swing it loses each tick. With these it swings once in 1.2 seconds, and each
    // swing past the middle is a third of the one before.
    public static final float LEAN_SPRING = 0.0685f;
    public static final float LEAN_DAMPING = 0.173f;
    // a car that turns more than this in one tick, in degrees, was not carried round a curve:
    // it was put down or moved
    private static final float LEAN_TURN_LIMIT = 20.0f;

    // client: the lean this tick and last tick, and how fast it is swinging, in degrees
    private float lean = 0.0f;
    private float prevLean = 0.0f;
    private float leanSwing = 0.0f;

    // how far the body leans, in degrees: positive toward the car's left, negative toward its right
    public float getLean(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevLean, this.lean);
    }

    // client: moves the lean on by one tick
    private void updateLean() {
        // How hard the car is thrown outward: its speed times how fast it turns, which is its
        // speed squared over the radius of the curve. A car that backs round a curve has a
        // negative speed and turns the other way, so the sign is the side the outside of the
        // curve is on whichever way the car travels: positive is its left.
        double push = Math.abs(this.yawChange) < LEAN_TURN_LIMIT ? this.speed * Math.toRadians(this.yawChange) : 0.0d;
        float wanted = (float) (MOST_LEAN * Math.tanh(push * LEAN_PER_PUSH / MOST_LEAN));

        this.prevLean = this.lean;
        this.leanSwing += (wanted - this.lean) * LEAN_SPRING - this.leanSwing * LEAN_DAMPING;
        this.lean += this.leanSwing;

        // upright and at rest, near enough
        if (wanted == 0.0f && Math.abs(this.lean) < 0.001f && Math.abs(this.leanSwing) < 0.001f) {
            this.lean = 0.0f;
            this.leanSwing = 0.0f;
        }
    }

    // how tight the track under the car is: the radius of the curve, in blocks (infinitely
    // large on straight track). Works on the client too.
    public double getTrackRadius() {
        if (this.currentEdge == null) return Double.POSITIVE_INFINITY;
        return this.currentEdge.radiusAt(this.distanceAlongEdge);
    }

    protected AABB makeBoundingBox(double x, double y, double z) {
        // The box cannot turn with the car, so it is the smallest upright box the turned car
        // fits in: exactly the car when it runs north-south or east-west, wider on a diagonal.
        double yawRad = Math.toRadians(this.getYRot());
        double sin = Math.abs(Math.sin(yawRad));
        double cos = Math.abs(Math.cos(yawRad));

        double width = this.getWidthNow();
        double halfX = (sin * this.getCarLength() + cos * width) / 2.0d;
        double halfZ = (cos * this.getCarLength() + sin * width) / 2.0d;

        double yOffset = this.tipped == 0.0f ? 0.5d : WHEELS;
        double height = this.tipped == 0.0f ? 2.0d : this.getHeightNow() - yOffset;
        // (on a slope one end of it is higher than the other)
        double rise = Math.abs(this.getRiseAt(this.getCarLength() / 2.0d));

        return new AABB(
                x - halfX, y + yOffset - rise, z - halfZ,
                x + halfX, y + yOffset + height + rise, z + halfZ
        );
    }

    // coupling

    public static final double COUPLER_GAP = 0.5d;

    // Two cars are touching when their couplers are no further apart than this, in blocks
    // (a sixtieth of a pixel: nothing that can be seen).
    public static final double TOUCHING = 1.0e-3d;

    private TrainCar frontCoupledCar = null;
    private TrainCar rearCoupledCar = null;

    // A coupler that was let go with the railroad pole stays open for as long as the car it
    // held is still up against it. Once that car has moved off, it couples again like any
    // other - to that car too, when it comes back.
    private boolean frontReleased = false;
    private boolean rearReleased = false;

    // for a moment after a car comes back with the world, coupling it makes no sound
    private static final int QUIET_AFTER_LOADING = 40;
    private int quietCoupling = 0;

    // the game time at which this car last took its step along the track
    private long lastMoved = -1L;

    // From the middle of the car to the face its couplers pull on, in blocks: a quarter of a
    // block past the end of the car, at both ends, for every car. Two coupled cars stand
    // this far apart, added up - which is where their two knuckles are closed round each
    // other (see the couplers in the model tools).
    public double getCouplerReach() {
        return this.getCarLength() / 2.0d + COUPLER_GAP / 2.0d;
    }

    // Where another car is, measured along the track from this one.
    //   ahead        - it is in front of this car's nose (otherwise behind its tail)
    //   distance     - how much track lies between the two car centres
    //   noseTowardUs - the other car's nose points back at this car (otherwise its tail does)
    //   scout        - the way the walk went at the junctions it crossed (see findAlongTrack)
    private record Contact(boolean ahead, double distance, boolean noseTowardUs, TrackRoute scout) {}

    // Looks for `other` by walking the track out from this car's nose, then from its tail,
    // following the same connections a moving car would. Null if it is not within `reach`
    // blocks of track - which is also what keeps cars on a neighbouring line from coupling,
    // however close together they are in the world.
    //
    // Where the track divides on the way, the walk goes as this car's train would, and keeps
    // the way it took in a route of its own (the scout): if the two cars couple, that is how
    // their train lies across the junction.
    private Contact findAlongTrack(TrainCar other, double reach) {
        if (this.currentEdge == null || other.currentEdge == null) return null;

        TrackGraph graph = TrackGraph.get(this.level());

        for (int pass = 0; pass < 2; pass++) {
            boolean ahead = (pass == 0);
            TrackRoute scout = new TrackRoute();
            scout.copyFrom(this.route());
            TrackCursor cursor = this.cursor(scout).remember();
            double walked = 0.0d;

            for (int hop = 0; hop < 16 && walked <= reach; hop++) {
                boolean towardB = cursor.headsTowardB(ahead);

                if (other.currentEdge == cursor.edge) {
                    double gap = (other.distanceAlongEdge - cursor.distance) * (towardB ? 1.0d : -1.0d);
                    if (gap >= 0.0d) {
                        if (walked + gap > reach) break;
                        return new Contact(ahead, walked + gap, other.facingNodeB != towardB, scout);
                    }
                }

                walked += cursor.room(ahead);
                if (!cursor.cross(graph, ahead)) break;
            }
        }
        return null;
    }

    public boolean hasOpenCoupler() {
        return this.frontCoupledCar == null || this.rearCoupledCar == null;
    }

    public TrainCar getFrontCoupledCar() { return frontCoupledCar; }
    public TrainCar getRearCoupledCar() { return rearCoupledCar; }

    public void setFrontCoupledCar(TrainCar car) {
        this.frontCoupledCar = car;
        this.entityData.set(FRONT_COUPLED, car == null ? -1 : car.getId());
    }

    public void setRearCoupledCar(TrainCar car) {
        this.rearCoupledCar = car;
        this.entityData.set(REAR_COUPLED, car == null ? -1 : car.getId());
    }

    private boolean isReleased(boolean front) {
        return front ? this.frontReleased : this.rearReleased;
    }

    // Where `other` is along the track from this car, if it is within `reach` blocks and the
    // two trains do not go different ways at a junction that lies between them. Where the
    // track divides in front of this car, looking from here may lead up the other branch;
    // from the other car there is only one way back, so it is looked from too.
    private Contact contactWith(TrainCar other, double reach) {
        Contact contact = this.findAlongTrack(other, reach);
        if (contact != null && contact.scout().agreesWith(other.route())) return contact;

        Contact seen = other.findAlongTrack(this, reach);
        if (seen == null || !seen.scout().agreesWith(this.route())) return null;

        // (the same contact, as this car would have seen it)
        return new Contact(seen.noseTowardUs(), seen.distance(), seen.ahead(), seen.scout());
    }

    // ---- running up against other cars ----------------------------------------------------

    // What a car that is in the way leaves of a step, and whether the two will couple when
    // they meet; which car that is (null: none), how fast the two are closing on each other,
    // in blocks per tick, and how much of that is the other one's doing (negative: it is
    // going the same way as this one, only slower).
    public record Room(double step, boolean couples, TrainCar blocker, double closing, double oncoming) {
        // true if the two meet too fast for their couplers (see "derailing")
        public boolean crashes() {
            return this.blocker != null && this.closing > COUPLING_SPEED_LIMIT;
        }
    }

    // How much of `step` (positive = nose first) this car can travel before its coupler meets
    // the coupler of a car that is on the line in front of it. This is what makes coupling
    // exact with nothing ever being moved into place: a train stops with its coupler against
    // the other one, and is coupled there. Cars of this car's own train do not count, and
    // neither does a car on a track that only crosses this one.
    public Room clampToCars(double step) {
        if (step == 0.0d || this.currentEdge == null) return new Room(step, false, null, 0.0d, 0.0d);

        boolean ahead = step > 0.0d;
        double wanted = Math.abs(step);
        boolean couples = false;
        TrainCar blocker = null;
        double closing = 0.0d;
        double oncoming = 0.0d;
        long now = this.level().getGameTime();

        AABB searchBox = this.getBoundingBox().inflate(wanted + 1.5d);
        for (TrainCar other : this.level().getEntitiesOfClass(TrainCar.class, searchBox)) {
            // (a car that has left the track is in the way if it lies across it)
            if (other.isLoose()) {
                Vec3 way = CarCollision.forward(this).scale(ahead ? 1.0d : -1.0d);
                double along = other.groundSpeed().dot(way);
                double room = Math.max(0.0d, CarSlide.room(this, other, way, COUPLER_GAP) + (other.hasMovedThisTick() ? 0.0d : Math.max(0.0d, along)));
                if (room < wanted) {
                    wanted = room;
                    couples = false;
                    blocker = other;
                    oncoming = -along;
                    closing = Math.abs(step) + oncoming;
                }
                continue;
            }
            if (other == this || !other.onEdge() || (this.assembly != null && other.assembly == this.assembly)) continue;

            double spacing = getSpacingBetweenCars(this, other);
            Contact contact = this.findAlongTrack(other, spacing + wanted + MAX_SPEED);
            if (contact == null || contact.ahead() != ahead) continue;

            double room = contact.distance() - spacing;

            // a car that has yet to take its step this tick, and is going the same way, will
            // have made that much more room by the time this one gets there
            if (other.lastMoved != now) {
                double coming = other.comingStep();
                room += Math.max(0.0d, contact.noseTowardUs() ? -coming : coming);
            }

            room = Math.max(0.0d, room);
            if (room < wanted) {
                wanted = room;
                couples = canCouple(ahead, contact.noseTowardUs(), this, other)
                        && !this.isReleased(ahead) && !other.isReleased(contact.noseTowardUs())
                        && contact.scout().agreesWith(other.route())
                        && !other.isDerailed();

                // how fast the two come at each other: this car's own speed, and however
                // fast the other one is coming to meet it (less, if it is going the same way)
                blocker = other;
                oncoming = other.ownSpeed() * (contact.noseTowardUs() ? 1.0d : -1.0d);
                closing = Math.abs(step) + oncoming;
            }
        }
        return new Room(ahead ? wanted : -wanted, couples, blocker, closing, oncoming);
    }

    // the step this car is about to take, going by how fast its train is going now (positive
    // = nose first)
    private double comingStep() {
        return this.clampStep(this.ownSpeed());
    }

    // how fast this car's train is going, in the car's own terms (positive = nose first)
    private double ownSpeed() {
        return this.isAlone() ? this.speed : this.assembly.assemblySpeed * this.getTrainFacing();
    }

    // Called for a car that is being put on the track, before it is in the world. A car that
    // would stand inside another one is put down with its coupler against that car's instead.
    // False if there is no room for it there.
    public boolean makeRoomWhenPlaced() {
        if (this.currentEdge == null) return true;

        for (int attempt = 0; attempt < 2; attempt++) {
            Contact nearest = null;
            double overlap = 0.0d;

            AABB searchBox = this.getBoundingBox().inflate(1.5d);
            for (TrainCar other : this.level().getEntitiesOfClass(TrainCar.class, searchBox)) {
                // (nor is there room where a car lies that has left the track)
                if (other.isLoose() && CarSlide.overlap(this, other)) return false;
                if (other == this || !other.onEdge()) continue;

                double spacing = getSpacingBetweenCars(this, other);
                Contact contact = this.findAlongTrack(other, spacing - TOUCHING);
                if (contact != null && spacing - contact.distance() > overlap) {
                    overlap = spacing - contact.distance();
                    nearest = contact;
                }
            }

            if (nearest == null) return true;
            // (moved once already, and now it is inside the car on its other side)
            if (attempt > 0) return false;

            double step = nearest.ahead() ? -overlap : overlap;
            if (Math.abs(this.clampStep(step) - step) > 1.0e-9d) return false;

            this.travel(step);
            this.pendingRoll = 0.0d;
            this.updatePosition();
            this.prevDistanceAlongEdge = this.distanceAlongEdge;
            this.setOldPosAndRot();
        }
        return false;
    }

    // A coupler that was let go is free again once no car is up against it.
    private void checkReleasedCouplers(List<TrainCar> nearbyCars) {
        boolean frontHeld = false;
        boolean rearHeld = false;

        for (TrainCar other : nearbyCars) {
            if (other == this || !other.onEdge()) continue;

            Contact contact = this.contactWith(other, getSpacingBetweenCars(this, other) + TOUCHING);
            if (contact == null) continue;

            if (contact.ahead()) frontHeld = true;
            else rearHeld = true;
        }

        if (!frontHeld) this.frontReleased = false;
        if (!rearHeld) this.rearReleased = false;
    }

    // Lets go of the coupling between this car and `other`, and of nothing else: the train
    // becomes two. Both couplers stay open until the cars have parted. False if the two cars
    // are not coupled to each other.
    public boolean decoupleFrom(TrainCar other) {
        if (other == null || other == this) return false;

        boolean byFront = (this.frontCoupledCar == other);
        boolean byRear = (this.rearCoupledCar == other);
        if (!byFront && !byRear) return false;

        TrainAssembly train = this.assembly;

        if (byFront) {
            this.setFrontCoupledCar(null);
            this.frontReleased = true;
        } else {
            this.setRearCoupledCar(null);
            this.rearReleased = true;
        }

        if (other.frontCoupledCar == this) {
            other.setFrontCoupledCar(null);
            other.frontReleased = true;
        } else if (other.rearCoupledCar == this) {
            other.setRearCoupledCar(null);
            other.rearReleased = true;
        }

        if (train != null) {
            train.splitBetween(this, other);
            settleName(this, other);
        }
        return true;
    }

    // whether another car is coupled right to this one. Known on clients too.
    public boolean isCoupledTo(TrainCar other) {
        return other != null && (this.getCoupledCar(true) == other || this.getCoupledCar(false) == other);
    }

    // server: lets go of the car that is coupled at this car's nose, or at its tail, with the
    // sound of it (for the train menu: see DecoupleButton). False if there is none.
    public boolean decoupleEnd(boolean nose) {
        TrainCar other = nose ? this.frontCoupledCar : this.rearCoupledCar;
        if (!this.decoupleFrom(other)) return false;

        this.playDecoupling(other);
        return true;
    }

    // server: the pin lifting out of the knuckles between this car and another
    public void playDecoupling(TrainCar other) {
        Vec3 between = this.position().add(other.position()).scale(0.5d);
        this.level().playSound(null, between.x, between.y + 0.6d, between.z,
                SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.NEUTRAL, 0.6f, 0.8f);
    }

    // ---- being turned around --------------------------------------------------------------
    //
    // A click with the railroad pole turns a car around where it is, if whoever clicks is
    // crouching: its nose then points the way its tail did (see RailroadPoleItem). A car's
    // couplers reach as far in front of its middle as behind it, so nothing has to move for
    // that. In a train it stays coupled to the cars on both sides of it, to each by its other
    // coupler, and a car that is rolling rolls on the same way over the ground. Whoever rides
    // it is turned with it.

    // server: false if the car cannot be turned around, because it has derailed
    public boolean turnAround() {
        if (this.currentEdge == null || this.isDerailed()) return false;

        this.facingNodeB = !this.facingNodeB;

        // what was at its nose is at its tail now
        TrainCar atNose = this.frontCoupledCar;
        this.setFrontCoupledCar(this.rearCoupledCar);
        this.setRearCoupledCar(atNose);

        boolean noseReleased = this.frontReleased;
        this.frontReleased = this.rearReleased;
        this.rearReleased = noseReleased;

        if (this.isAlone()) {
            // (a car on its own is the front of its own train, whichever way it points: here
            // it is the train that turns, and so goes the other way)
            this.ownRoute.drive(this.steer, !this.ownRoute.headsTowardFront());
        } else {
            this.facingTrainFront = !this.facingTrainFront;
        }

        // (its speed is in its own terms)
        if (this.speed != 0.0d) this.speed = -this.speed;

        // (clients are told which way it points in the same update as what it is coupled to)
        this.entityData.set(FACING_NODE_B, this.facingNodeB);
        this.measureBogies();
        return true;
    }

    // While the button is held down the game clicks again every few ticks. That is still the
    // one click: this is how many ticks there have to be without any before the next counts.
    private static final int TURN_CLICKS_APART = 10;
    private long lastTurnClick = -TURN_CLICKS_APART;

    // server: whether a click that is to turn the car around is a new one
    public boolean isNewTurnClick() {
        long now = this.level().getGameTime();
        boolean isNew = now - this.lastTurnClick >= TURN_CLICKS_APART;
        this.lastTurnClick = now;
        return isNew;
    }

    // ---- derailing ------------------------------------------------------------------------
    //
    // A car comes off the track when its train runs into another car faster than couplers
    // can take, runs off the end of the line, or takes a curve too fast (see TrainCrash, which also
    // makes the noise and the smoke of it). One that ran off the end of the line goes on off it until
    // it comes to rest, and so does one that went over in a curve (see CarSlide). A derailed car stays where it came to rest, coupled to nothing.
    // It cannot move, nothing can couple to it, a locomotive has no power, and its bogies
    // stand askew. Its lights are out, and nobody can ride it: whoever did is thrown out. What an
    // ore car or a tank car holds is spilt (see CargoSpill). It is still in the way of whatever
    // comes down the line - which derails in its turn, if it comes too fast. All that is left to do with it is to break it.

    // the fastest two cars can meet and still couple, in blocks per tick: 2 blocks a second
    public static final double COUPLING_SPEED_LIMIT = 0.1d;

    public boolean isDerailed() {
        return this.entityData.get(DERAILED);
    }

    // server: takes the car off the track
    public void derail() {
        if (this.isDerailed()) return;

        this.throwOutRiders();
        if (this.autopilot != null) this.autopilot.wrecked();
        // it is coupled to nothing any more, and what is left of its train goes on without it
        this.uncoupleAll();
        if (this.assembly != null) this.assembly.removeCar(this);

        this.entityData.set(DERAILED, true);

        this.speed = 0.0d;
        this.effort = 0.0d;
        this.entityData.set(SPEED, 0.0f);
        this.entityData.set(THROTTLE, 0.0f);
        this.setBraking(0.0d);
        this.steer(null, 0);
        if (this.isLocomotive()) {
            this.setPowered(false);
            this.setLever(0);
            this.entityData.set(SUPPLIED, false);
        }
        this.setInteriorLightMode(LightMode.OFF);

        this.measureBogies();
    }

    // How whoever is in a car that derails is thrown out: with this much of the speed it has, and this
    // fast up and aside, in blocks per tick; to land this far from its wall.
    private static final double THROWN_ON = 0.5d, THROWN_UP = 0.35d, THROWN_ASIDE = 0.25d;
    private static final double THROWN_CLEAR = 0.6d;

    // (In a curve it is toward the inside: the car falls to the other side.)
    private void throwOutRiders() {
        if (this.level().isClientSide || !this.isVehicle()) return;
        Vec3 aside = CarCollision.left(CarCollision.forward(this)).scale(this.currentEdge == null ? 1.0d : -CurveDerail.outside(this));
        Vec3 on = this.groundSpeed().scale(THROWN_ON);

        for (Entity rider : List.copyOf(this.getPassengers())) {
            double along = this.getSeatOffset(this.getSeatOf(rider)).z;
            rider.stopRiding();

            // (to the other side, or a block higher, if there is something in the way. Where there is no
            // room at all, they are on top of the car.)
            Vec3 middle = this.position().add(CarCollision.forward(this).scale(along));
            Vec3 speed = on;
            for (int way = 0; way < 4; way++) {
                Vec3 to = way < 2 ? aside : aside.reverse();
                Vec3 place = middle.add(to.scale(this.getCarWidth() / 2.0d + THROWN_CLEAR)).add(0.0d, 0.1d + way % 2, 0.0d);
                if (!this.level().noCollision(rider, rider.getBoundingBox().move(place.subtract(rider.position())))) continue;
                rider.teleportTo(place.x, place.y, place.z);
                speed = on.add(to.scale(THROWN_ASIDE));
                break;
            }
            rider.setDeltaMovement(speed.x, THROWN_UP, speed.z);
            rider.hurtMarked = true;
        }
    }

    // server: how the car goes on after it has left the track, or null while it is on one
    private CarSlide slide = null;

    // Whether the car has left the track altogether. (One that derailed in a collision has not: it
    // stands on the track where the two met. Nor has one whose train went over in a curve without it.)
    public boolean isLoose() {
        return !this.entityData.get(LOOSE).isEmpty();
    }

    // Server: a derailed car leaves the track where it is, and goes straight on at this speed, in
    // its own terms (positive = nose first).
    public void leaveTrack(double speed) {
        if (this.level().isClientSide || this.isRemoved() || this.isLoose() || !this.isDerailed() || this.currentEdge == null) return;

        // (from where its last step on the track brought it)
        this.setPositionFromEdge();
        this.setEdge(null);
        this.entityData.set(EDGE, new CompoundTag());
        this.standLoose(this.getX(), this.getY(), this.getZ());

        this.slide = new CarSlide(this, CarCollision.forward(this).scale(speed));
        this.speed = speed;
    }

    // server: takes what is left of this tick's step, in blocks, once it has left the track
    public void finishStep(double left) {
        if (this.slide != null && this.speed != 0.0d) this.slide.slide(Mth.clamp(left / this.speed, 0.0d, 1.0d));
    }

    // server: a car that slides over the ground has run into this derailed one
    public void shove(Vec3 by) {
        if (this.slide == null) this.leaveTrack(0.0d);
        if (this.slide != null) this.slide.shove(by);
    }

    // server: puts a car that has left the track somewhere
    public void standLoose(double x, double y, double z) {
        CompoundTag where = new CompoundTag();
        where.putDouble("X", x);
        where.putDouble("Y", y);
        where.putDouble("Z", z);
        where.putFloat("Yaw", this.getYRot());
        if (this.tipped != 0.0f) where.putFloat("Tipped", this.tipped);
        this.entityData.set(LOOSE, where);
        this.placeLoose();
    }

    // both sides: where that is
    private void placeLoose() {
        CompoundTag where = this.entityData.get(LOOSE);
        float yaw = this.getYRot();
        this.setYRot(yaw + Mth.wrapDegrees(where.getFloat("Yaw") - yaw));
        // (it comes down flat, if the track was a slope: who sees that, sees it do so)
        this.setXRot(this.level().isClientSide && this.tickCount > 0 ? Mth.approach(this.getXRot(), 0.0f, COMES_DOWN) : 0.0f);
        this.tipped = where.getFloat("Tipped");
        this.setPos(where.getDouble("X"), where.getDouble("Y"), where.getDouble("Z"));
        this.setBoundingBox(this.makeBoundingBox(this.getX(), this.getY(), this.getZ()));
    }

    // in degrees per tick
    private static final float COMES_DOWN = 1.5f;

    // ---- on its side ----
    //
    // A car that took a curve too fast falls over as it leaves the track (see CurveDerail), and
    // slides on lying on its side. How far over it is goes with its place, in LOOSE. Its place stays
    // under the middle of it, and `WHEELS` under the ground, as it is for a car that stands on its
    // wheels: a car that falls moves sideways as far as falling over the edge of its floor takes it
    // (see CarSlide).

    // A car's wheels run on top of the rails, this far above its own place, which is where the track
    // lies. Off the track they are what it stands on.
    public static final double WHEELS = 3.0d / 16.0d;

    // how far over it is, in degrees: 0 upright, 90 on its left side, -90 on its right side
    private float tipped = 0.0f;
    // client: the same a tick ago
    private float prevTipped = 0.0f;

    public float getTipped() {
        return this.tipped;
    }

    public float getTipped(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevTipped, this.tipped);
    }

    // server: puts it this far over, where it is when it is next put somewhere
    public void setTipped(float tipped) {
        this.tipped = tipped;
    }

    // how much higher the middle of a car is that is this far over, than upright, in blocks
    public double getTippedLift(float tipped) {
        double over = Math.toRadians(Math.abs(tipped));
        double halfHeight = (this.getCarHeight() - WHEELS) / 2.0d;
        return this.getCarWidth() / 2.0d * Math.sin(over) + halfHeight * (Math.cos(over) - 1.0d);
    }

    // how high the line is that the car is turned about, when it goes over: the middle of it
    public double getTippedCentre() {
        return (WHEELS + this.getCarHeight()) / 2.0d;
    }

    // server: how near the car is to going over in the curve it is in, 0 to 1 (see CurveDerail)
    double goingOver = 0.0d;

    // server: a car that has just left the track goes over to this side (1 its left, -1 its right)
    public void tipOver(int side) {
        if (this.slide != null) this.slide.tipOver(side);
    }

    // Server: the cars of a train that derailed in a curve, and did not go over themselves, stay on
    // the track: for as long as the others are still sliding, those do not shove them off it.
    private static final int STANDS_FAST_FOR = 100;
    private long standsFastUntil = 0L;

    void standFast() {
        this.standsFastUntil = this.level().getGameTime() + STANDS_FAST_FOR;
    }

    boolean standsFast() {
        return !this.isLoose() && this.level().getGameTime() < this.standsFastUntil;
    }

    // server: whether a wreck moves no more
    public boolean isAtRest() {
        return this.slide == null || this.slide.isAtRest();
    }

    // (lava that a tank car has spilt would burn up the whole train)
    @Override
    public boolean fireImmune() {
        return true;
    }

    // server: how the car moves over the ground, in blocks per tick
    public Vec3 groundSpeed() {
        return this.slide != null ? this.slide.speed() : CarCollision.forward(this).scale(this.ownSpeed());
    }

    // server: whether the car has taken its step for this tick
    public boolean hasMovedThisTick() {
        return this.lastMoved == this.level().getGameTime();
    }

    public void markMoved() {
        this.lastMoved = this.level().getGameTime();
    }

    // server: its wheels turn by this much as well, in blocks, when they are next turned
    public void rollWheels(double by) {
        this.pendingRoll += by;
    }

    // How far the bogies of a derailed car are turned out of line: each by this much at
    // least and at most, in degrees, one way or the other.
    private static final float BOGIE_ASKEW_LEAST = 12.0f;
    private static final float BOGIE_ASKEW_MOST = 35.0f;

    private Vector3f askew = null;

    // The turn of a derailed car's two bogies (as BOGIE_TURN has it). It is picked at random,
    // but by the car itself, so that it is the same again when the car comes back with the
    // world.
    private Vector3f askewBogies() {
        if (this.askew == null) {
            java.util.Random random = new java.util.Random(this.getUUID().getLeastSignificantBits());
            float[] turn = new float[2];
            for (int bogie = 0; bogie < 2; bogie++) {
                float by = BOGIE_ASKEW_LEAST + random.nextFloat() * (BOGIE_ASKEW_MOST - BOGIE_ASKEW_LEAST);
                turn[bogie] = random.nextBoolean() ? by : -by;
            }
            this.askew = new Vector3f(turn[0], turn[1], 0.0f);
        }
        return this.askew;
    }

    // ---- how the couplers are drawn ------------------------------------------------------
    //
    // A coupler turns about a pin at the end of its car, COUPLER_LENGTH back from the face
    // it couples on. On straight track the two couplers of coupled cars point at each other
    // by themselves. In a curve the cars stand at an angle, and their ends are a little
    // further apart: there each coupler is turned to point at the other one's pin, and drawn
    // out of its car by half of what the gap has grown, so that the knuckles still meet.

    public static final double COUPLER_LENGTH = 0.25d;

    // how high that pin is (see model_tools/coupler.txt)
    private static final double COUPLER_HEIGHT = 9.0d / 16.0d;

    // the most a coupler turns to the side, and up or down (radians), and the most it moves in and
    // out (blocks)
    private static final float COUPLER_MOST_TURN = 0.7f;
    private static final float COUPLER_MOST_TILT = 0.3f;
    private static final float COUPLER_MOST_IN = 1.0f / 16.0f;
    private static final float COUPLER_MOST_OUT = 2.0f / 16.0f;

    private static final float[] COUPLER_AT_REST = {0.0f, 0.0f, 0.0f};

    // client: the car coupled at this car's nose (or tail), if it is in sight
    public TrainCar getCoupledCar(boolean front) {
        if (!this.level().isClientSide) return front ? this.frontCoupledCar : this.rearCoupledCar;

        int id = front ? this.frontCoupledId : this.rearCoupledId;
        return id >= 0 && this.level().getEntity(id) instanceof TrainCar car ? car : null;
    }

    // client: the ids of those cars. They are taken over once a tick, together with the way the
    // car points, so that a car that is turned around is never drawn with its couplers swapped
    // and itself not turned yet.
    private int frontCoupledId = -1;
    private int rearCoupledId = -1;

    // where the pin of one of this car's couplers is, part of the way through a tick
    private Vec3 couplerPin(boolean front, float partialTicks) {
        float yaw = Mth.lerp(partialTicks, this.yRotO, this.getYRot());
        double pitch = Math.toRadians(-Mth.lerp(partialTicks, this.xRotO, this.getXRot()));
        double out = (this.getCouplerReach() - COUPLER_LENGTH) * (front ? 1.0d : -1.0d);
        double flat = out * Math.cos(pitch) - COUPLER_HEIGHT * Math.sin(pitch);
        Vec3 forward = forwardFromYaw(yaw);
        return new Vec3(
                Mth.lerp(partialTicks, this.xo, this.getX()) + forward.x * flat,
                Mth.lerp(partialTicks, this.yo, this.getY()) + COUPLER_HEIGHT * Math.cos(pitch) + out * Math.sin(pitch),
                Mth.lerp(partialTicks, this.zo, this.getZ()) + forward.z * flat);
    }

    // How the coupler at this car's nose (or tail) is drawn: {how far it is turned to the
    // side, as a change of yaw in radians; how far it is drawn out of the car, in blocks; how far
    // it points up from the car, in radians}.
    public float[] getCouplerPose(boolean front, float partialTicks) {
        TrainCar other = this.getCoupledCar(front);
        if (other == null) return COUPLER_AT_REST;

        // which of the other car's couplers holds this one
        boolean otherFront = (other.getCoupledCar(true) == this);
        if (!otherFront && other.getCoupledCar(false) != this) return COUPLER_AT_REST;

        Vec3 between = other.couplerPin(otherFront, partialTicks).subtract(this.couplerPin(front, partialTicks));
        double length = between.length();
        if (length < 1.0e-4d) return COUPLER_AT_REST;

        float yaw = Mth.lerp(partialTicks, this.yRotO, this.getYRot()) + (front ? 0.0f : 180.0f);
        float turn = Mth.wrapDegrees(yawOf(between) - yaw) * Mth.DEG_TO_RAD;
        float out = (float) (length / 2.0d - COUPLER_LENGTH);
        float down = Mth.lerp(partialTicks, this.xRotO, this.getXRot()) * (front ? 1.0f : -1.0f);
        float up = (down - pitchOf(between)) * Mth.DEG_TO_RAD;

        return new float[]{
                Mth.clamp(turn, -COUPLER_MOST_TURN, COUPLER_MOST_TURN),
                Mth.clamp(out, -COUPLER_MOST_IN, COUPLER_MOST_OUT),
                Mth.clamp(up, -COUPLER_MOST_TILT, COUPLER_MOST_TILT)};
    }

    // the clank of two couplers closing on each other: an anvil's, played as low as it goes
    private static void playCouplingSound(TrainCar one, TrainCar other) {
        Vec3 between = one.position().add(other.position()).scale(0.5d);
        one.level().playSound(null, between.x, between.y + 0.6d, between.z,
                SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.45f, 0.5f);
    }

    // Couples this car to `other` if their couplers have met. Nothing is moved to make them
    // meet: a train runs up against another one (see clampToCars) and is coupled where it
    // stands, and for as long as there is any gap between two cars they stay apart.
    public void tryCoupleWith(TrainCar other) {
        if (other == this) return;
        // (a derailed car is coupled to nothing, and nothing couples to it)
        if (this.isDerailed() || other.isDerailed()) return;
        if (!this.hasOpenCoupler() || !other.hasOpenCoupler()) return;

        TrainCar anchor = determineAnchor(other);
        if (anchor != this) return; // the anchor's own tick drives the coupling, not ours

        TrainCar nonAnchor = other;

        double targetCenterDistance = getSpacingBetweenCars(anchor, nonAnchor);

        // Both cars have to be on the same line of track, with their couplers touching, and
        // their trains must not go different ways at a junction that lies between them.
        Contact contact = anchor.contactWith(nonAnchor, targetCenterDistance + TOUCHING);
        if (contact == null) return;

        // which coupler on each car is the one doing the touching
        boolean anchorTouchesFront = contact.ahead();
        boolean nonAnchorTouchesFront = contact.noseTowardUs();

        // determining if coupled to front or back for both cars
        if (!canCouple(anchorTouchesFront, nonAnchorTouchesFront, anchor, nonAnchor)) {
            return; // abort because slots are occupied.
        }

        // a coupler that was let go stays open until the two cars have parted
        if (anchor.isReleased(anchorTouchesFront) || nonAnchor.isReleased(nonAnchorTouchesFront)) return;

        // Cars that stand closer together than their couplers allow are eased apart first.
        // That only happens to trains saved before the couplers had their length: running, a
        // car cannot get that close. The anchor's train stays put and the other one moves, as
        // one rigid unit, so that nothing changes inside it.
        //
        // `away` is how far the incoming car has to back off from the anchor. Backing off is
        // forward for a car touching with its tail, and reverse for one touching with its
        // nose; the train's sense of forward then turns that into one shift for the group.
        double away = targetCenterDistance - contact.distance();
        if (away > TOUCHING) {
            double carShift = nonAnchorTouchesFront ? -away : away;
            double shift = carShift * nonAnchor.getTrainFacing();
            List<TrainCar> incoming = new ArrayList<>(nonAnchor.getGroupCars());

            // (where there is no track left to back off onto, they stay as they are)
            if (canShiftGroup(incoming, shift)) shiftGroup(incoming, shift);
        }

        boolean quiet = anchor.quietCoupling > 0 || nonAnchor.quietCoupling > 0;

        connectCouplers(anchorTouchesFront, nonAnchorTouchesFront, anchor, nonAnchor);

        // integrating Train Assembly
        reconcileAssembly(anchorTouchesFront, nonAnchorTouchesFront, anchor, nonAnchor);

        // the train now lies across the junctions that were between the two
        anchor.route().learn(contact.scout());

        if (!quiet) playCouplingSound(anchor, nonAnchor);
    }

    // ---- the train's name -----------------------------------------------------------------
    //
    // A train can be given a name, at a train assembler. Every car of it knows the name and saves
    // it, so that it is there again whichever of them comes back with the world first. Two trains
    // that couple up go by the name of the longer one, or by the only name there is. A train that
    // is parted keeps its name on one side: the one with the locomotive.

    public static final int NAME_LENGTH = 32;

    // known on clients too
    public String getTrainName() {
        return this.entityData.get(TRAIN_NAME);
    }

    // server: names the whole train that this car is in
    public void nameTrain(String name) {
        String fits = fittingName(name);
        for (TrainCar car : this.getGroupCars()) car.entityData.set(TRAIN_NAME, fits);
    }

    // (a longer one could not be sent to anyone)
    static String fittingName(String name) {
        return name.length() <= NAME_LENGTH ? name : name.substring(0, NAME_LENGTH);
    }

    private static boolean hasLocomotive(List<TrainCar> cars) {
        for (TrainCar car : cars) {
            if (car.isLocomotive()) return true;
        }
        return false;
    }

    // server: these two cars were in one train, and are in two now. (If both have a locomotive, or
    // neither does, the longer one stays what it was.)
    private static void settleName(TrainCar one, TrainCar other) {
        List<TrainCar> cars = one.getGroupCars(), others = other.getGroupCars();
        boolean pulled = hasLocomotive(cars), othersPulled = hasLocomotive(others);
        boolean keeps = pulled != othersPulled ? pulled : cars.size() >= others.size();
        (keeps ? other : one).nameTrain("");
    }

    // ---- being put in a line --------------------------------------------------------------

    // server: makes one train of these cars, from its front to its rear, which stands where it is
    // told: each car's middle at its place, its nose toward the front of the train or not. Whatever
    // they were coupled to before, they are coupled to each other and to nothing else. (Places are
    // cursors whose forward is toward the front of the train; way: how it lies across junctions.)
    static void lineUp(List<TrainCar> cars, List<TrackCursor> places, List<Boolean> noses, TrackRoute way) {
        for (TrainCar car : cars) {
            car.uncoupleAll();
            car.frontReleased = false;
            car.rearReleased = false;
            car.speed = 0.0d;
        }

        if (cars.size() > 1) {
            new TrainAssembly(cars).route.copyFrom(way);
        } else {
            cars.get(0).setAssembly(null);
            cars.get(0).ownRoute.copyFrom(way);
        }

        for (int i = 0; i < cars.size(); i++) {
            TrainCar car = cars.get(i);
            TrackCursor place = places.get(i);
            boolean nose = noses.get(i);

            // (a car on its own is the front of its own train, whichever way it points)
            car.facingTrainFront = cars.size() == 1 || nose;
            car.setEdge(place.edge);
            car.distanceAlongEdge = place.distance;
            car.facingNodeB = place.facingNodeB == nose;
            if (i > 0) connectCouplers(!noses.get(i - 1), nose, cars.get(i - 1), car);
        }
        for (TrainCar car : cars) {
            car.updatePosition();
            car.publishEdgeToClients();
        }
    }

    // ---- group helpers: a lone car is an assembly of one ----------------------------------

    public int getGroupSize() {
        return this.isAlone() ? 1 : this.assembly.size();
    }

    public TrainCar getGroupLead() {
        return this.isAlone() ? this : this.assembly.getLead();
    }

    public List<TrainCar> getGroupCars() {
        return this.isAlone() ? List.of(this) : this.assembly.getCars();
    }

    // `shift` is in the group's own terms: positive moves every car toward the front of its
    // train. Each car turns that into its own forward or reverse (see getTrainFacing).
    public static boolean canShiftGroup(List<TrainCar> cars, double shift) {
        for (TrainCar car : cars) {
            double wanted = shift * car.getTrainFacing();
            if (Math.abs(car.clampStep(wanted) - wanted) > 1.0e-9d) return false;
        }
        return true;
    }

    public static void shiftGroup(List<TrainCar> cars, double shift) {
        for (TrainCar car : cars) {
            car.travel(shift * car.getTrainFacing());
            car.setPositionFromEdge();
        }
    }

    // Builds the merged consist. Index 0 is the FRONT of the train, so the incoming cars are
    // spliced onto whichever end of the anchor's list they actually touched. The incoming list
    // is reversed when the trains met nose-to-nose (or tail-to-tail), because in that case its
    // own front-to-rear order runs backwards relative to the combined train.
    //
    // Indexes come from the anchor: its list keeps its order and direction, and the incoming
    // cars are renumbered around it. Coupling [0 1 2 3] onto the front of [0..7] gives [0..11]
    // as (0 1 2 3 | 0 1 2 3 4 5 6 7); if that first train met nose-to-nose it becomes
    // (3 2 1 0 | 0 1 2 3 4 5 6 7) - still [0..11], just walked the other way.
    public static void reconcileAssembly(boolean anchorTouchesFront, boolean nonAnchorTouchesFront, TrainCar anchor, TrainCar nonAnchor) {
        // read the anchor's speed before anything is rewired - the merged train inherits it.
        // a lone car always faces the front of its own one-car train, so its speed already
        // means the same thing as an assembly's.
        double mergedSpeed = anchor.isAlone() ? anchor.speed : anchor.getAssembly().assemblySpeed;

        List<TrainCar> anchorCars = new ArrayList<>(anchor.getGroupCars());
        List<TrainCar> incoming = new ArrayList<>(nonAnchor.getGroupCars());

        List<TrainCar> merged = new ArrayList<>();

        // "Touches front" is about each car's own nose. What decides the order is which end of
        // each TRAIN is touching, and a car can sit in its train either way round.
        boolean atAnchorTrainFront = (anchorTouchesFront == anchor.facingTrainFront);
        boolean atIncomingTrainFront = (nonAnchorTouchesFront == nonAnchor.facingTrainFront);

        // Two fronts (or two rears) meeting means the incoming train runs the other way round.
        // Reversing its list also turns its idea of "front" around, so every car in it now
        // faces the other way relative to the train it is joining.
        if (atAnchorTrainFront == atIncomingTrainFront) {
            Collections.reverse(incoming);
            for (TrainCar car : incoming) {
                car.facingTrainFront = !car.facingTrainFront;
            }
        }

        if (atAnchorTrainFront) {
            // incoming train sits ahead, so nonAnchor has to end up adjacent to the anchor
            merged.addAll(incoming);
            merged.addAll(anchorCars);
        } else {
            // incoming train sits behind, so nonAnchor has to lead the spliced-on section
            merged.addAll(anchorCars);
            merged.addAll(incoming);
        }

        // reuse the anchor's assembly where there is one so its state survives the merge; the
        // non-anchor's assembly is left unreferenced once its cars are re-pointed.
        TrainAssembly target = anchor.getAssembly() != null ? anchor.getAssembly() : nonAnchor.getAssembly();

        if (target == null) {
            target = new TrainAssembly(merged);
        } else {
            target.setCars(merged);
        }

        target.assemblySpeed = mergedSpeed;

        String name = anchor.getTrainName().isEmpty() ? nonAnchor.getTrainName() : anchor.getTrainName();
        anchor.nameTrain(name);
    }

    public static boolean canCouple(boolean anchorTouchesFront, boolean nonAnchorTouchesFront, TrainCar anchor, TrainCar nonAnchor) {
        TrainCar anchorTargetSlot = anchorTouchesFront ? anchor.getFrontCoupledCar() : anchor.getRearCoupledCar();
        TrainCar nonAnchorTargetSlot = nonAnchorTouchesFront ? nonAnchor.getFrontCoupledCar() : nonAnchor.getRearCoupledCar();

        return anchorTargetSlot == null && nonAnchorTargetSlot == null;
    }

    public static void connectCouplers(boolean anchorTouchesFront, boolean nonAnchorTouchesFront, TrainCar anchor, TrainCar nonAnchor) {
        updateFrontRearCoupling(anchorTouchesFront, anchor, nonAnchor);
        updateFrontRearCoupling(nonAnchorTouchesFront, nonAnchor, anchor);
    }

    public static void updateFrontRearCoupling(boolean carTouchesFront, TrainCar car, TrainCar otherCar) {
        if (carTouchesFront) {
            car.setFrontCoupledCar(otherCar);
        } else {
            car.setRearCoupledCar(otherCar);
        }
    }

    // The anchor is the train that stays put and supplies the merged indexing, so the shorter
    // train should always be the one that does the moving: longer group first, then faster, then
    // lowest lead-car entity id as a stable tiebreak.
    public TrainCar determineAnchor(TrainCar other) {
        int thisSize = this.getGroupSize();
        int otherSize = other.getGroupSize();
        if (thisSize != otherSize) {
            return (thisSize > otherSize) ? this : other;
        }

        double thisAbsSpeed = this.getAbsSpeed();
        double otherAbsSpeed = other.getAbsSpeed();
        if (thisAbsSpeed != otherAbsSpeed) {
            return (thisAbsSpeed > otherAbsSpeed) ? this : other;
        }

        return (this.getGroupLead().getId() <= other.getGroupLead().getId()) ? this : other;
    }

    // how far apart the middles of two coupled cars are
    public static double getSpacingBetweenCars(TrainCar carA, TrainCar carB) {
        return carA.getCouplerReach() + carB.getCouplerReach();
    }

    public void uncoupleAll() {
        if (this.frontCoupledCar != null) {
            this.frontCoupledCar.uncouple(this);
            this.setFrontCoupledCar(null);
        }
        if (this.rearCoupledCar != null) {
            this.rearCoupledCar.uncouple(this);
            this.setRearCoupledCar(null);
        }
    }

    public void uncouple(TrainCar car) {
        if (this.frontCoupledCar == car) {
            this.setFrontCoupledCar(null);
        }
        if (this.rearCoupledCar == car) {
            this.setRearCoupledCar(null);
        }
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        TrainCar front = this.frontCoupledCar, rear = this.rearCoupledCar;
        if (this.autopilot != null && reason.shouldDestroy()) this.autopilot.wrecked();
        this.uncoupleAll();

        if (this.currentEdge != null) {
            this.currentEdge.removeTrainCar(this);
        }

        if (this.assembly != null) {
            this.assembly.removeCar(this);
            // (not when the cars are only unloaded: they will be one train again)
            if (reason.shouldDestroy() && front != null && rear != null) settleName(front, rear);
        }

        if (this.level() instanceof ServerLevel level) TrainYard.get(level).forget(this);
        super.remove(reason);
    }

    // ---- away from the world --------------------------------------------------------------
    //
    // Server: a car whose chunk is not loaded is out of the world, but not gone. It is still on its
    // track and in its train, and moves with it (see TrainYard, which also saves it).

    private boolean away = false;
    // the game time at which it last ticked
    private long lastTick = -1L;

    public boolean isAway() {
        return this.away;
    }

    boolean hasTicked() {
        return this.lastTick == this.level().getGameTime();
    }

    boolean carriesPlayer() {
        for (Entity rider : this.getPassengers()) {
            if (rider instanceof Player) return true;
        }
        return false;
    }

    // it has been read from the save, and is not in the world yet
    void startAway() {
        this.away = true;
    }

    // (whoever rides it, a villager say, goes with it)
    void goAway() {
        List<Entity> riders = List.copyOf(this.getPassengers());
        Map<UUID, Integer> seats = new HashMap<>(this.riderSeats);
        for (Entity rider : riders) rider.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        this.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        this.away = true;

        // (the game has made them get off)
        this.riderSeats.putAll(seats);
        for (Entity rider : riders) rider.startRiding(this, true);
    }

    void comeBack(ServerLevel level) {
        this.revive();
        this.setOldPosAndRot();
        this.away = !level.addFreshEntity(this);
        if (this.away) return;

        for (Entity rider : List.copyOf(this.getPassengers())) {
            rider.revive();
            this.positionRider(rider);
            rider.setOldPosAndRot();
            level.addFreshEntity(rider);
        }
    }

    // one tick, when it is not the world that ticks it
    void tickAlone() {
        this.setOldPosAndRot();
        this.tickCount++;
        this.tick();
        for (Entity rider : this.getPassengers()) this.positionRider(rider);
    }

    // looks for its track again, if that was changed
    void followTrack() {
        if (this.currentEdge != null && this.currentEdge.removed) this.findReplacementEdge();
    }

    // it does not count as standing on its track any more
    void forgetTrack() {
        this.setEdge(null);
    }

    // (see TrainYard)
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    // puts the cars of a train together as they were when they were saved, from its front to its rear.
    // noses: whether each points toward the front
    static void rejoin(List<TrainCar> cars, List<Boolean> noses) {
        if (cars.size() == 1) return;
        new TrainAssembly(cars);
        for (int i = 0; i < cars.size(); i++) {
            cars.get(i).facingTrainFront = noses.get(i);
            if (i > 0) connectCouplers(!noses.get(i - 1), noses.get(i), cars.get(i - 1), cars.get(i));
        }
    }

    // train assembly

    private TrainAssembly assembly = null;

    public TrainAssembly getAssembly() {
        return this.assembly;
    }

    public void setAssembly(TrainAssembly assembly) {
        // on its own again, a car is the front of its own one-car train, and still goes the way
        // its train went at the junctions it is near
        if (assembly == null) {
            if (this.assembly != null) this.ownRoute.copyFrom(this.assembly.route);
            this.facingTrainFront = true;
        }
        this.assembly = assembly;
    }

    // Whether this car's nose points toward the front of its train (index 0 of the assembly).
    // Cars can be coupled either way round, and each sits on its own stretch of track, so this
    // is what turns "the train moves forward" into forward or reverse for one car.
    private boolean facingTrainFront = true;

    public double getTrainFacing() {
        return this.facingTrainFront ? 1.0d : -1.0d;
    }

    public boolean isAlone() {
        return this.getAssembly() == null;
    }

    public boolean isLeadCar() {
        if (this.isAlone()) return false;
        return this.assembly.getLead() == this;
    }

    public boolean isRearCar() {
        if (this.isAlone()) return false;
        return this.assembly.getRear() == this;
    }

    public TrainCar getNext() {
        if (this.isAlone() || this.isRearCar()) return null;
        return this.assembly.getCars().get(this.assembly.getIndex(this) + 1);
    }

    public TrainCar getPrev() {
        if (this.isAlone() || this.isLeadCar()) return null;
        return this.assembly.getCars().get(this.assembly.getIndex(this) - 1);
    }

    // animation

    private double prevWheelRotation = 0.0d;
    private double wheelRotation = 0.0d;

    // how far the car has rolled forward (nose first) since its wheels were last turned
    private double pendingRoll = 0.0d;

    private void rotateWheel(double step) {
        this.wheelRotation -= step / this.getWheelRadius();
    }

    public double getWheelRotation() {
        return this.wheelRotation;
    }

    public double getPrevWheelRotation() {
        return this.prevWheelRotation;
    }

    // Client: the clacks of a rolling car over a joint in the rails, two for each of its bogies. There is
    // a joint every so many blocks, so they come more often the faster the car is: every three seconds
    // at 30 km/h. Only how often they come changes with the speed, never how high they sound.
    //
    // The cars of a train do not clack all at once but one after the other, each a quarter of the way
    // to the next joint later than the car in front of it.
    private static final double JOINT_EVERY = 25.0d;
    private static final int CARS_IN_TURN = 4;

    // how many joints the car has come to, and the last one it has clacked over
    private double joints = 0.0d;
    private long lastJoint = 0;

    private void playTrackClack() {
        if (this.speed == 0 || this.isLoose()) return;

        // (whole ticks from one car to the next: a sound can only start on a tick, and the rhythm would
        // be uneven otherwise)
        long behind = Math.max(1, Math.round(JOINT_EVERY / this.getAbsSpeed() / CARS_IN_TURN));
        long every = behind * CARS_IN_TURN;
        this.joints += 1.0d / every;

        // the first car of the train, the way it is going, and how many cars there are before this one
        TrainCar first = this;
        int ahead = 0;
        boolean nose = this.speed > 0;
        for (TrainCar next = this.getCoupledCar(nose); next != null && next != this; next = first.getCoupledCar(nose)) {
            nose = next.getCoupledCar(true) != first;
            first = next;
            ahead++;
        }
        long joint = Mth.lfloor(first.joints - (double) ahead / CARS_IN_TURN + 1.0e-6d), before = this.lastJoint;
        this.lastJoint = joint;
        // (any other step is not a joint: the train has another first car than before)
        if (joint != before + 1) return;

        SoundEvent clacks = (every < 39 ? TRACK_CLACK_FAST_SOUND : every < 52 ? TRACK_CLACK_BRISK_SOUND
                : every < 76 ? TRACK_CLACK_SOUND : TRACK_CLACK_SLOW_SOUND).get();
        // (fainter while the car is slow)
        float volume = (float) Math.min(1.0d, this.getAbsSpeed() / 0.2d);
        RollingSound.clack(this, clacks, volume);
    }

    // node system integration

    private TrackEdge currentEdge;
    private double distanceAlongEdge;
    private double prevDistanceAlongEdge;

    public boolean onEdge() {
        return this.currentEdge != null;
    }

    // true if the car's nose points toward node B of the edge it is on. This is the car's
    // whole sense of direction: its yaw is worked out from it, never the other way round.
    private boolean facingNodeB = true;

    public void spawnOnEdge(TrackEdge edge, Vec3 spawnPos, boolean facingNodeB) {
        if (edge == null) return;

        this.currentEdge = edge;

        // project onto the edge rather than measuring straight-line distance to node A, so the
        // block-centre spawn offset (and the 1/16 y nudge) doesn't leak into the distance.
        this.distanceAlongEdge = edge.project(spawnPos);
        this.prevDistanceAlongEdge = this.distanceAlongEdge;
        this.facingNodeB = facingNodeB;

        this.currentEdge.addTrainCar(this);
        measureBogies();
        setPositionFromEdge();
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();

        publishEdgeToClients();
    }

    public boolean isFacingNodeB() {
        return this.currentEdge != null && this.facingNodeB;
    }

    // the way a car with this yaw points, flat on the ground
    static Vec3 forwardFromYaw(float yaw) {
        double yawRad = Math.toRadians(yaw);
        return new Vec3(-Math.sin(yawRad), 0.0d, Math.cos(yawRad));
    }

    // where this car is on the track, as something that can be walked along it. Where the
    // track divides, it goes the way this car's train does.
    public TrackCursor cursor() {
        return this.cursor(this.route());
    }

    // the same, going by a route that is not the train's own
    TrackCursor cursor(TrackRoute route) {
        // (the route knows whether the train is going toward its front; the cursor has to know
        // whether that is the way this car's nose points)
        return new TrackCursor(this.currentEdge, this.distanceAlongEdge, this.facingNodeB)
                .follow(route, route.headsTowardFront() == this.facingTrainFront);
    }

    private void setEdge(TrackEdge edge) {
        if (edge == this.currentEdge) return;

        if (this.currentEdge != null) this.currentEdge.removeTrainCar(this);
        this.currentEdge = edge;
        if (edge != null) edge.addTrainCar(this);
    }

    // The edge under this car was broken or rebuilt (track laid, removed or linked nearby).
    // Whatever track is at the same spot now takes over, with the car pointing the same way.
    // If there is none the car stays put on the old shape, exactly as it would at a buffer.
    private void findReplacementEdge() {
        TrackGraph graph = TrackGraph.get(this.level());
        if (graph == null || this.currentEdge == null) return;

        Vec3 here = this.currentEdge.positionAt(this.distanceAlongEdge);
        Vec3 forward = this.currentEdge.tangentAt(this.distanceAlongEdge).scale(this.facingNodeB ? 1.0d : -1.0d);

        // (track that runs the way this car points: where tracks cross, the other one is there too)
        TrackEdge replacement = graph.edgeNear(this.level(), here, 0.75d, forward);
        if (replacement == null) return;

        setEdge(replacement);
        this.distanceAlongEdge = replacement.project(here);
        this.prevDistanceAlongEdge = this.distanceAlongEdge;
        this.facingNodeB = forward.dot(replacement.tangentAt(this.distanceAlongEdge)) > 0.0d;

        publishEdgeToClients();
    }

    // ---- client-side edge resolution ---------------------------------------------------
    //
    // The client can't share the server's TrackEdge instances, so it is handed a description
    // of the edge and rebuilds an equal one locally. This is pure arithmetic: no level access,
    // no scanning, nothing that scales with segment length.

    private void publishEdgeToClients() {
        if (this.currentEdge == null) return;

        this.entityData.set(EDGE, this.currentEdge.toTag());
        this.entityData.set(FACING_NODE_B, this.facingNodeB);
        this.entityData.set(DISTANCE_ALONG_EDGE, (float) this.distanceAlongEdge);
    }

    private void rebuildEdgeFromSyncedData() {
        boolean hadEdge = (this.currentEdge != null);

        CompoundTag tag = this.entityData.get(EDGE);
        this.currentEdge = tag.isEmpty() ? null : TrackEdge.fromTag(tag);

        // Moving from one edge onto the next needs nothing more: the two edges meet at the
        // same spot, so the next tick carries on smoothly from wherever the car already is.
        if (this.currentEdge == null || hadEdge) return;

        // The first edge after spawning is different: land on the exact edge position
        // immediately, and clear the interpolation history so the first rendered frame doesn't
        // slide in from wherever the spawn packet put us.
        this.distanceAlongEdge = this.entityData.get(DISTANCE_ALONG_EDGE);
        this.prevDistanceAlongEdge = this.distanceAlongEdge;
        this.facingNodeB = this.entityData.get(FACING_NODE_B);
        this.readBogies();
        this.prevBogies = this.bogies;
        setPositionFromEdge();
        this.setOldPosAndRot();
    }

    // The values of one packet are handed over one at a time, in no useful order: the track
    // comes before the distance along it, the facing and the bogies' turn. Placing the car the
    // moment its track arrived put a new car at the start of its track, facing the default way,
    // and it then flew to its real place during its first tick. This is called once the whole
    // packet is in, so everything the placing reads is there.
    @Override
    public void onSyncedDataUpdated(List<SynchedEntityData.DataValue<?>> values) {
        super.onSyncedDataUpdated(values);

        if (!this.level().isClientSide) return;

        for (SynchedEntityData.DataValue<?> value : values) {
            if (value.id() == EDGE.getId()) {
                rebuildEdgeFromSyncedData();
                break;
            }
        }

        // (and one that has left the track is where it is from the first frame on)
        if (this.tickCount == 0 && this.isLoose()) {
            this.readBogies();
            this.prevBogies = this.bogies;
            this.placeLoose();
            this.prevTipped = this.tipped;
            this.setOldPosAndRot();
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        // Entity's default lerpTo is a hard snap to the last position packet (only LivingEntity
        // actually interpolates), and those packets land between ticks, every updateInterval
        // ticks. That snap is what causes the rubberbanding: it fights the position we derive
        // from the edge and wrecks the renderer's xOld -> x lerp. The edge is authoritative
        // whenever we have one - for the yaw as well, which is worked out from the direction of
        // the track every tick and would otherwise jerk back every few ticks on a curve. Fall
        // back to vanilla behaviour only if we somehow don't have an edge. (A car that has left
        // the track is told where it is in the same way: see LOOSE.)
        if (this.currentEdge == null && !this.isLoose()) {
            this.setPos(x, y, z);
            this.setYRot(yaw);
            this.setXRot(pitch);
        }
    }

    public void setPositionFromEdge() {
        setPositionFromEdge(this.distanceAlongEdge);
    }

    // ---- bogies ---------------------------------------------------------------------------
    //
    // A car on bogies is carried by two pins, one over each bogie, and each pin follows the
    // track by itself. The body is the straight line between the two pins: in a curve it cuts
    // the corner a little, and it starts to turn as soon as its leading bogie does. The bogies
    // themselves point along the track under them, so they turn against the body.
    //
    // The server works all of this out, because only it knows what the track does beyond the
    // edge the car is on, and hands the result to clients as BODY_SHIFT and BOGIE_TURN. On a slope
    // it is the same: the body tilts as the line between the pins does (BODY_RISE), and each bogie
    // as the track does under it (BOGIE_TILT).

    // the yaw of something pointing along `direction`
    private static float yawOf(Vec3 direction) {
        return (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
    }

    // and how far down it points, in degrees
    private static float pitchOf(Vec3 direction) {
        return (float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance()));
    }

    // the same direction along the ground, one block long
    private static Vec3 level(Vec3 direction) {
        return new Vec3(direction.x, 0.0d, direction.z).normalize();
    }

    // Where the track is `offset` blocks from the middle of the car (positive = toward the
    // nose), and which way it points there, as {position, forward}. Past the end of the line
    // the track is taken to carry straight on.
    private Vec3[] trackAt(TrackGraph graph, double offset) {
        // (a bogie is on the track for real: the way it takes at a junction is the train's)
        TrackCursor cursor = this.cursor().remember();
        double moved = cursor.advance(graph, offset);

        Vec3 forward = cursor.edge.tangentAt(cursor.distance).scale(cursor.facingNodeB ? 1.0d : -1.0d);
        Vec3 position = cursor.edge.positionAt(cursor.distance).add(forward.scale(offset - moved));
        return new Vec3[]{position, forward};
    }

    // synced numbers are rounded a little, so that the tiny arithmetic differences between one
    // tick and the next on straight track do not count as a change that has to be sent
    private static float rounded(double value, double steps) {
        return (float) (Math.round(value * steps) / steps);
    }

    // server: works out where the body and the bogies are for the spot the car is on now
    private void measureBogies() {
        double frontOffset = this.getBogieOffset();
        double rearOffset = this.getRearBogieOffset();
        if (frontOffset <= 0.0d || rearOffset <= 0.0d || this.currentEdge == null || this.level().isClientSide) return;

        TrackGraph graph = TrackGraph.get(this.level());
        Vec3 centre = this.currentEdge.positionAt(this.distanceAlongEdge);
        Vec3 forward = this.currentEdge.tangentAt(this.distanceAlongEdge).scale(this.facingNodeB ? 1.0d : -1.0d);
        Vec3 ahead = level(forward), left = new Vec3(ahead.z, 0.0d, -ahead.x);

        Vec3[] front = trackAt(graph, frontOffset);
        Vec3[] rear = trackAt(graph, -rearOffset);

        // the middle of the car is on the line between the two pins, rearOffset from the rear one
        Vec3 middle = rear[0].add(front[0].subtract(rear[0]).scale(rearOffset / (frontOffset + rearOffset)));
        Vec3 shift = middle.subtract(centre);
        float bodyYaw = yawOf(front[0].subtract(rear[0])), bodyPitch = pitchOf(front[0].subtract(rear[0]));

        this.entityData.set(BODY_SHIFT, new Vector3f(
                rounded(shift.dot(left), 4096.0d),
                rounded(shift.dot(ahead), 4096.0d),
                rounded(Mth.wrapDegrees(bodyYaw - yawOf(forward)), 64.0d)));
        // (the bogies of a derailed car are off the track, and stand askew)
        this.entityData.set(BOGIE_TURN, this.isDerailed() ? this.askewBogies() : new Vector3f(
                rounded(Mth.wrapDegrees(yawOf(front[1]) - bodyYaw), 64.0d),
                rounded(Mth.wrapDegrees(yawOf(rear[1]) - bodyYaw), 64.0d),
                0.0f));
        this.entityData.set(BODY_RISE, new Vector3f(rounded(shift.y, 4096.0d), rounded(bodyPitch - pitchOf(forward), 64.0d), 0.0f));
        this.entityData.set(BOGIE_TILT, this.isDerailed() ? new Vector3f() : new Vector3f(
                rounded(pitchOf(front[1]) - bodyPitch, 64.0d), rounded(pitchOf(rear[1]) - bodyPitch, 64.0d), 0.0f));
    }

    // client: how the bogies stood last tick and stand this tick, for the renderer to blend between:
    // the turn of the front one and of the rear one, and then the tilt of each
    private float[] bogies = new float[4];
    private float[] prevBogies = new float[4];

    private void readBogies() {
        Vector3f turn = this.entityData.get(BOGIE_TURN), tilt = this.entityData.get(BOGIE_TILT);
        this.prevBogies = this.bogies;
        this.bogies = new float[] {turn.x(), turn.y(), tilt.x(), tilt.y()};
    }

    // how far a bogie is turned against the body, in degrees (0 = the front bogie, 1 = the rear)
    public float getBogieTurn(int bogie, float partialTicks) {
        return Mth.lerp(partialTicks, this.prevBogies[bogie], this.bogies[bogie]);
    }

    // and how far down it points against it
    public float getBogieTilt(int bogie, float partialTicks) {
        return Mth.lerp(partialTicks, this.prevBogies[bogie + 2], this.bogies[bogie + 2]);
    }

    public void setPositionFromEdge(double distance) {
        if (this.currentEdge == null) return;

        Vec3 targetPos = this.currentEdge.positionAt(distance);
        Vec3 forward = this.currentEdge.tangentAt(distance).scale(this.facingNodeB ? 1.0d : -1.0d);
        float yaw = yawOf(forward), pitch = pitchOf(forward);

        // a car on bogies sits where its two pins put it, not on the track under its middle
        if (this.getBogieOffset() > 0.0d) {
            Vector3f shift = this.entityData.get(BODY_SHIFT), rise = this.entityData.get(BODY_RISE);
            Vec3 ahead = level(forward);
            targetPos = targetPos.add(ahead.z * shift.x() + ahead.x * shift.y(), rise.x(), -ahead.x * shift.x() + ahead.z * shift.y());
            yaw += shift.z();
            pitch += rise.y();
        }
        this.setXRot(pitch);

        // Point the car that way. The yaw is always moved the short way round from
        // where it was, and allowed to run past 360, so the renderer (which blends plainly
        // from last tick's yaw to this one's) never sees 359 -> 0 and spins the car around.
        float previousYaw = this.getYRot();
        this.setYRot(previousYaw + Mth.wrapDegrees(yaw - previousYaw));

        // (a car that is in the world has the game load the chunk it moves into, there and then: it leaves first)
        if (!this.level().isClientSide && this.isAddedToWorld() && !this.isVehicle()
                && !this.level().hasChunk(Mth.floor(targetPos.x) >> 4, Mth.floor(targetPos.z) >> 4)) this.goAway();

        this.setPos(targetPos.x, targetPos.y, targetPos.z);

        this.setBoundingBox(this.makeBoundingBox(this.getX(), this.getY(), this.getZ()));
    }

    public double getPrevDistanceAlongEdge() {
        return this.prevDistanceAlongEdge;
    }

    public TrackEdge getCurrentEdge() {
        return this.currentEdge;
    }

    public double getDistanceAlongEdge() {
        return this.distanceAlongEdge;
    }

    // movement
    //
    // A car's speed is in its own terms: positive is nose first, negative is backing up. Which
    // way that is along the edge underneath changes from edge to edge, so nothing here looks
    // at the edge's direction - the cursor takes care of that.

    // one kilometer per hour, in blocks per tick (a block is a meter, and there are 20 ticks in a second)
    public static final double KMH = 1.0d / 3.6d / 20.0d;
    // the fastest that anything goes on the tracks. (How fast a locomotive can pull a train is
    // its own: see getTopSpeed.)
    public static final double MAX_SPEED = 60.0d * KMH;
    // The speed that the sounds and the sparks of the wheels are measured by, whatever pulls the
    // car: a car that goes this fast (29 km/h), or faster, makes as much of them as there is.
    public static final double BRISK_SPEED = 0.4d;
    public double speed = 0.0d;

    // ---- the driving lever ----------------------------------------------------------------
    //
    // A locomotive is driven with one lever. Pushed up from neutral it has LEVER_STEPS steps
    // of power, pulled down it has LEVER_STEPS steps of brake. The lever moves in steps, but
    // the train never does: the lever only says how hard to pull or to brake, the locomotive
    // eases its effort toward that, and the effort changes the speed a little every tick.
    //
    // (All of these are per tick: blocks per tick for speeds, blocks per tick per tick for
    // how fast a speed changes. There are 20 ticks in a second.)

    public static final int LEVER_STEPS = 5;

    // how fast the speed rises on the top power step, and how fast it falls on the top brake step
    public static final double POWER_ACCELERATION = 0.004d;
    public static final double BRAKE_DECELERATION = 0.008d;
    // what a train loses while it rolls with the power off: a little always, and a little more
    // the faster it goes. from 30 km/h it rolls for about 40 seconds.
    public static final double ROLLING_RESISTANCE = 0.0003d;
    public static final double AIR_RESISTANCE = 0.001d;
    // power fades out over the last part of the way to top speed (this share of it), so the
    // train eases into its top speed and does not run into it
    public static final double TOP_SPEED_EASE = 0.2d;
    // how fast the effort follows the lever: from nothing to everything in a second
    public static final double EFFORT_RATE = 1.0d / 20.0d;
    // The engine sounds take a change of speed bigger than two fifths of this for speeding up
    // or slowing down. It is set so that the first power step counts as speeding up, and
    // rolling with the power off does not count as slowing down.
    public static final double TYPICAL_ACCELERATION = 0.0019d;

    // what the locomotive is really doing, on its way to what the lever asks for:
    // 0 to 1 is power, 0 to -1 is brake
    private double effort = 0.0d;

    public int getLever() {
        return this.entityData.get(LEVER);
    }

    public void setLever(int lever) {
        // (a locomotive that is switched off has no power steps: see "the power switch")
        this.entityData.set(LEVER, Mth.clamp(lever, -LEVER_STEPS, this.isPowered() ? LEVER_STEPS : 0));
    }

    // only the rider in the first seat drives
    public boolean isDriver(Entity rider) {
        return this.isLocomotive() && rider != null && this.getFirstPassenger() == rider;
    }

    // moves the effort one tick closer to what the lever asks for
    public void easeEffort() {
        this.effort = eased(this.effort, this.isLocomotive() ? this.getLever() / (double) LEVER_STEPS : 0.0d);
        this.entityData.set(THROTTLE, (float) Math.max(0.0d, this.effort));

        double over = this.getSpeedLimit() == 0 ? 0.0d : Math.abs(this.speed) - this.getSpeedLimit() * KMH;
        this.holdingBack = eased(this.holdingBack, Mth.clamp(over / LIMIT_EASE, 0.0d, LIMIT_BRAKE));
    }

    // an effort, one tick closer to what is wanted
    static double eased(double effort, double wanted) {
        return effort + Mth.clamp(wanted - effort, -EFFORT_RATE, EFFORT_RATE);
    }

    // what the locomotive is really doing: 0 to 1 is power, 0 to -1 is brake
    public double getEffort() {
        return this.effort;
    }

    // server: sets the effort itself, and the lever to the step that is nearest to it, in place of
    // what the lever asks for (see ZoneStop, which drives the train while the driver lets it)
    void driveAt(double effort) {
        this.effort = effort;
        this.holdingBack = 0.0d;
        this.setLever((int) Math.round(effort * LEVER_STEPS));
        this.entityData.set(THROTTLE, (float) Math.max(0.0d, effort));
    }

    // ---- the speed limit ------------------------------------------------------------------
    //
    // Each locomotive's menu has a speed limit for the train, from LEAST_SPEED_LIMIT up to what that
    // locomotive can do. The locomotive pulls no faster than that, and a train that is going faster
    // than its limit is slowed down to it, gently. All the locomotives of a train have the same one.

    public static final int LEAST_SPEED_LIMIT = 5;
    // the brake goes on all the way to this while the train is this much too fast, and less when less
    private static final double LIMIT_BRAKE = 0.6d;
    private static final double LIMIT_EASE = 4.0d * KMH;

    // how hard the locomotive brakes to keep to the limit, 0 to 1
    private double holdingBack = 0.0d;

    // in km/h. 0: there is none. Known on clients too.
    public int getSpeedLimit() {
        return this.entityData.get(SPEED_LIMIT);
    }

    public int getTopSpeedKmh() {
        return (int) Math.round(this.getTopSpeed() / KMH);
    }

    // server: sets it for the whole train. (As much as this locomotive can do, or more, is no limit.)
    public void limitTrainSpeed(int kmh) {
        int limit = kmh >= this.getTopSpeedKmh() ? 0 : Math.max(LEAST_SPEED_LIMIT, kmh);
        for (TrainCar car : this.getGroupCars()) car.setSpeedLimit(limit);
    }

    void setSpeedLimit(int kmh) {
        if (this.isLocomotive()) this.entityData.set(SPEED_LIMIT, kmh);
    }

    // the fastest this locomotive pulls now, in blocks per tick
    public double getCruisingSpeed() {
        int limit = this.getSpeedLimit();
        return limit == 0 ? this.getTopSpeed() : Math.min(this.getTopSpeed(), limit * KMH);
    }

    // ---- stopping at a train assembler or a station (see ZoneStop) ------------------------

    // (only a locomotive that someone drives has one)
    private ZoneStop zoneStop = null;

    ZoneStop zoneStop() {
        if (this.zoneStop == null) this.zoneStop = new ZoneStop(this);
        return this.zoneStop;
    }

    // ---- running by a schedule (see Autopilot) --------------------------------------------

    private Autopilot autopilot = null;

    Autopilot autopilot() {
        if (this.autopilot == null) this.autopilot = new Autopilot(this);
        return this.autopilot;
    }

    // what the driver is told: one of the numbers in ZoneStop, how far it is, in blocks, and the name of the
    // station, if it is one (or nothing, for the plates of a train assembler)
    public byte getZoneNotice() {
        return this.entityData.get(ZONE_NOTICE);
    }

    public float getZoneDistance() {
        return this.entityData.get(ZONE_DISTANCE);
    }

    public Component getZoneStation() {
        return this.entityData.get(ZONE_STATION);
    }

    void tellZone(byte notice, double distance) {
        this.tellZone(notice, distance, Component.empty());
    }

    void tellZone(byte notice, double distance, Component station) {
        this.entityData.set(ZONE_NOTICE, notice);
        this.entityData.set(ZONE_STATION, station);
        // (rounded, so that it is not sent again for every tiny change)
        this.entityData.set(ZONE_DISTANCE, Math.round(distance * 10.0d) / 10.0f);
    }

    // how hard the locomotive is pulling: -1 to 1, in its own terms (positive = nose first)
    public double getPower() {
        return this.effort > 0.0d ? this.effort * (this.isReversed() ? -1.0d : 1.0d) : 0.0d;
    }

    // The fastest this locomotive can pull a train, in blocks per tick. (Where several pull
    // together, the train goes as fast as the fastest of them pulls it.)
    public double getTopSpeed() {
        return MAX_SPEED;
    }

    // the same as getPower at a speed, in its own terms: nothing when it already goes faster that
    // way than this locomotive can pull (a faster one is pulling it along, or was)
    public double getPowerAt(double speed) {
        double power = this.getPower();
        return speed * Math.signum(power) > this.getCruisingSpeed() ? 0.0d : power;
    }

    // how hard the locomotive is braking, for its lever or its speed limit: 0 to 1
    public double getBrake() {
        return Math.max(Math.max(0.0d, -this.effort), this.holdingBack);
    }

    // how hard the brakes of this car's train are on, 0 to 1. known on clients too.
    public float getBraking() {
        return this.entityData.get(BRAKING);
    }

    public void setBraking(double braking) {
        // rounded, so that it is not sent again for every tiny change
        this.entityData.set(BRAKING, (float) (Math.round(braking * 20.0d) / 20.0d));
    }

    // true while the brakes are on as hard as they go
    public boolean isBrakingHard() {
        return this.getBraking() >= 0.95f;
    }

    // What a speed becomes one tick later. `power` is how hard the train is being pulled, -1 to
    // 1 (its sign is the way it is pulled), `brake` how hard it is being braked, 0 to 1, and
    // `topSpeed` the fastest that what pulls it can go. Used for a lone locomotive and for a whole
    // train alike.
    public static double nextSpeed(double speed, double power, double brake, double topSpeed) {
        if (power != 0.0d) {
            // how fast it already goes the way it is being pulled
            double along = speed * Math.signum(power);
            double headroom = Mth.clamp((topSpeed - along) / (topSpeed * TOP_SPEED_EASE), 0.0d, 1.0d);
            speed += power * POWER_ACCELERATION * headroom;
        }

        double drag = brake * BRAKE_DECELERATION;
        if (power == 0.0d) drag += ROLLING_RESISTANCE + AIR_RESISTANCE * Math.abs(speed);

        // drag can bring the train to a stand, but never push it the other way
        if (Math.abs(speed) <= drag) speed = 0.0d;
        else speed -= Math.signum(speed) * drag;

        return Mth.clamp(speed, -MAX_SPEED, MAX_SPEED);
    }

    public void toggleReversed() {
        this.entityData.set(IS_REVERSED, !this.entityData.get(IS_REVERSED));
    }

    public boolean isReversed() {
        return this.entityData.get(IS_REVERSED);
    }

    // a lone car with no engine loses this share of its speed, and so rolls to a stand quickly
    public static final double FRICTION = 0.98d;

    public void applyCoastingFriction() {
        if (this.speed != 0) {
            this.speed *= FRICTION;
            if (Math.abs(this.speed) < 0.01d) {
                this.speed = 0.0d;
            }
        }
    }

    public double getAbsSpeed() {
        return Math.abs(this.speed);
    }

    // How much of `step` this car can actually travel before it runs out of track. Returns a
    // value with the same sign as `step` and never larger in magnitude, so callers can ask
    // "what is the most everyone can move?" WITHOUT moving anything yet. Direction aware on
    // purpose: a car parked against a buffer is not blocked when it is asked to back away.
    public double clampStep(double step) {
        if (this.currentEdge == null) return 0.0d;
        return this.cursor().advance(TrackGraph.get(this.level()), step);
    }

    // Moves the car `step` blocks along the track (positive = nose first), crossing onto the
    // next piece of track where there is one. Returns how far it really went.
    public double travel(double step) {
        if (this.currentEdge == null) return 0.0d;

        TrackCursor cursor = this.cursor().remember();
        double moved = cursor.advance(TrackGraph.get(this.level()), step);

        boolean changedEdge = (cursor.edge != this.currentEdge);
        setEdge(cursor.edge);
        this.distanceAlongEdge = cursor.distance;
        this.facingNodeB = cursor.facingNodeB;
        this.pendingRoll += moved;
        this.lastMoved = this.level().getGameTime();

        // clients are told which edge and which way round in the same update as the distance
        if (changedEdge) publishEdgeToClients();

        return moved;
    }

    public void updatePosition() {
        this.prevDistanceAlongEdge = this.distanceAlongEdge;
        this.prevWheelRotation = this.wheelRotation;

        this.entityData.set(FACING_NODE_B, this.facingNodeB);
        this.entityData.set(DISTANCE_ALONG_EDGE, (float) this.distanceAlongEdge);
        this.entityData.set(WHEEL_ROTATION, (float) this.wheelRotation);

        this.currentEdge.updateCarPosition(this);
        measureBogies();
        setPositionFromEdge();
    }

    @Override
    public void tick() {
        this.lastTick = this.level().getGameTime();
        // (where nothing is loaded there is nothing around it)
        boolean alone = !this.level().isClientSide && (this.away || !this.level().isLoaded(this.blockPosition()));
        if (!alone) super.tick();

        float yawBefore = this.getYRot();
        boolean wasOnEdge = this.onEdge();

        if (!this.level().isClientSide) {
            // SERVER SIDE
            // the horn stops when whoever was sounding it gets off, or leaves the game
            if (this.hornBlower != null && this.hornBlower.getVehicle() != this) {
                blowHorn(this.hornBlower, false);
            }
            // and the steering goes back to straight on when the driver does
            if (this.steerer != null && !this.isDriver(this.steerer)) {
                this.steer(null, 0);
            }

            if (this.slide != null) {
                // it has left the track, and goes on without one
                this.slide.tick();
                this.speed = this.slide.speed().dot(CarCollision.forward(this));
                this.entityData.set(SPEED, (float) this.speed);
                this.rotateWheel(this.pendingRoll);
                this.pendingRoll = 0.0d;
                this.entityData.set(WHEEL_ROTATION, (float) this.wheelRotation);
            } else if (this.onEdge()) {
                // track was laid, broken or linked under the car: move over to what is there now
                if (this.currentEdge.removed) {
                    findReplacementEdge();
                }

                // movement
                if (this.isDerailed()) {
                    // (off the track: it goes nowhere)
                    this.speed = 0.0d;
                } else if (this.isAlone()) {
                    if (this.isLocomotive()) {
                        // (one that runs by its schedule drives itself)
                        Autopilot pilot = this.autopilot().isRunning() ? this.autopilot() : null;
                        if (pilot != null) {
                            pilot.drive(List.of(this), this.speed);
                        } else {
                            this.ownRoute.plan(Map.of());
                            if (!this.zoneStop().drive()) this.easeEffort();
                        }
                        this.speed = nextSpeed(this.speed, this.getPowerAt(this.speed), this.getBrake(), this.getCruisingSpeed());
                        this.speed = pilot != null ? pilot.settle(this.speed) : this.zoneStop().settle(this.speed);
                        this.setBraking(this.getBrake());
                    } else {
                        // (the friction is taken off twice a tick, as it always was)
                        applyCoastingFriction();
                        applyCoastingFriction();
                        this.setBraking(0.0d);
                    }

                    // where the track divides: the way the driver is steering, as seen in the
                    // direction the car is going (standing, the one its reverser is set to)
                    this.ownRoute.drive(this.steer, this.speed != 0.0d ? this.speed > 0.0d : !this.isReversed());
                    this.ownRoute.forgetBehind(List.of(this));

                    // Move only as far as the track allows: a car that runs out of track has
                    // run off the end of the line, derails, and goes on off it. A car in the way is run up
                    // against and no further: coupled to, if their couplers will take each
                    // other; if not, this car goes no faster than it. If it came at that car
                    // too fast for couplers, the two derail.
                    Room room = this.clampToCars(this.speed);
                    double moved = travel(room.step());
                    if (moved != room.step()) {
                        TrainCrash.runOff(List.of(this), this, this.speed, room.step() - moved);
                    } else if (room.crashes()) {
                        TrainCrash.collide(List.of(this), this, room);
                    } else {
                        if (moved != this.speed && !room.couples()) this.speed = moved;
                        // (and a curve that is too tight for how fast it goes throws it off)
                        CurveDerail.check(List.of(this), moved);
                    }
                } else if (!this.assembly.hasMovedThisTick()) {
                    this.assembly.tickAssembly();
                }

                this.entityData.set(SPEED, (float) this.speed);
                this.rotateWheel(this.pendingRoll);
                this.pendingRoll = 0.0d;

                // updating position to the server (if it has not just left the track)
                if (this.onEdge()) updatePosition();

                // coupling listener
                if (this.quietCoupling > 0) this.quietCoupling--;
                if (!alone && this.hasOpenCoupler() && !this.isDerailed()) {
                    AABB searchBox = this.getBoundingBox().inflate(1.5d);
                    List<TrainCar> nearbyCars = this.level().getEntitiesOfClass(TrainCar.class, searchBox);

                    if (this.frontReleased || this.rearReleased) this.checkReleasedCouplers(nearbyCars);

                    for (TrainCar nearbyCar : nearbyCars) {
                        if (nearbyCar != this && (this.getAssembly() == null || this.getAssembly() != nearbyCar.getAssembly()) && nearbyCar.hasOpenCoupler()) {
                            this.tryCoupleWith(nearbyCar);
                        }
                    }
                }
            }

            // nothing walks through the car, and it strikes what it runs into
            if (!alone) CarCollision.tick(this);

            if (this.isLocomotive()) this.entityData.set(SUPPLIED, this.hasPowerSupply() && !this.isDerailed());

            // the players' maps show where it is
            TrainMapSync.seen(this);
        } else {
            // CLIENT SIDE
            // The server sends DISTANCE_ALONG_EDGE every tick it changes (SynchedEntityData is
            // flushed whenever it's dirty). Turn that into a world position exactly ONCE per
            // tick, here - ClientLevel calls setOldPosAndRot() immediately before tick(), so
            // the renderer gets a free, correct xOld -> x lerp across the frames in between.
            // Never do this from the renderer: render() runs after the frame transform is
            // computed and many times per tick, which is what caused the flickering.
            if (this.currentEdge == null) {
                rebuildEdgeFromSyncedData();
            }

            this.prevDistanceAlongEdge = this.distanceAlongEdge;
            this.distanceAlongEdge = this.entityData.get(DISTANCE_ALONG_EDGE);
            this.facingNodeB = this.entityData.get(FACING_NODE_B);
            this.frontCoupledId = this.entityData.get(FRONT_COUPLED);
            this.rearCoupledId = this.entityData.get(REAR_COUPLED);
            this.prevWheelRotation = this.wheelRotation;
            this.wheelRotation = this.entityData.get(WHEEL_ROTATION);
            this.speed = this.entityData.get(SPEED);

            this.readBogies();

            this.prevTipped = this.tipped;
            if (this.isLoose()) {
                placeLoose();
            } else if (this.currentEdge != null) {
                setPositionFromEdge();
            }

            this.playTrackClack();
        }

        this.yawChange = this.getYRot() - yawBefore;

        // No track turns a car this far in a tick: it was turned around (see turnAround). It is
        // drawn that way from now on, and not seen to swing round.
        this.turnedAround = wasOnEdge && Math.abs(this.yawChange) > 90.0f;
        if (this.turnedAround) {
            this.yRotO = this.getYRot();
            this.xRotO = this.getXRot();
            this.prevBogies = this.bogies;
        }

        if (this.level().isClientSide) updateLean();

        if (!this.turnedRiders.isEmpty()) {
            this.turnedRiders.removeIf(id -> !hasPassengerWithId(id));
        }

        // The yaw is left to run past 360 so that it never jumps (see setPositionFromEdge).
        // Wind it back now and then, moving last tick's value with it so nothing shows.
        if (Math.abs(this.getYRot()) > 720.0f) {
            float turns = 360.0f * Math.round(this.getYRot() / 360.0f);
            this.setYRot(this.getYRot() - turns);
            this.yRotO -= turns;
        }
    }
}
