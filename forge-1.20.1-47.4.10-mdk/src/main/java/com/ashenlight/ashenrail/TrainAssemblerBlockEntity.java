package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

// What a train assembler knows: the stretch of track it builds on. It looks after that track now and
// then, so that the plates follow it if it is laid differently and are gone while it is.
//
// The train it builds is the one that stands on the plates with its front (see AssembledTrain). It can add
// a car at the rear, take one out, and change their order; each time the cars are lined up behind the
// plates again. It remembers nothing of that train: whatever stands there is the train.
public class TrainAssemblerBlockEntity extends BlockEntity implements MenuProvider {
    // whether it can build now, or why it cannot
    public static final byte READY = 0, TRACK_MISSING = 1, TRACK_OCCUPIED = 2, NO_ROOM = 3, MOVING = 4, NOT_IN_PLACE = 5;

    private static final int CHECK_EVERY = 20;
    // how long it says that there was no room, after someone has tried, in ticks
    private static final int NO_ROOM_SHOWN = 60;

    // The noise it makes: the game's anvil, whose three hits come an octave lower and half as fast when
    // it is played as low as the game can, and, with the last of them, a low puff of steam.
    public static final float LOWEST = 0.5f;
    private static final int STEAM_AFTER = 31;

    private AssemblyTrack track = null;
    private boolean missing = false;

    // what the next train will be called, while there is none
    private String nextName = "";

    private long noRoomUntil = 0L;
    private int steamIn = 0;

    public TrainAssemblerBlockEntity(BlockPos pos, BlockState state) {
        super(AshenRail.TRAIN_ASSEMBLER_BLOCK_ENTITY.get(), pos, state);
    }

    // ---- the ones that are loaded ---------------------------------------------------------------
    //
    // A client draws the plates of all of them (see HazardPlates), and the server looks for the ones a
    // train is coming to (see ZoneStop). (In a game on one's own both are in the same program.)

    private static final Set<TrainAssemblerBlockEntity> ON_CLIENT = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<TrainAssemblerBlockEntity> ON_SERVER = Collections.newSetFromMap(new WeakHashMap<>());

    public static List<TrainAssemblerBlockEntity> loaded(Level level) {
        List<TrainAssemblerBlockEntity> here = new ArrayList<>();
        for (TrainAssemblerBlockEntity assembler : level.isClientSide ? ON_CLIENT : ON_SERVER) {
            if (assembler.level == level && !assembler.isRemoved()) here.add(assembler);
        }
        return here;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        (this.level.isClientSide ? ON_CLIENT : ON_SERVER).add(this);
        this.tellMaps();
    }

    // (broken, or unloaded with its chunk)
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level != null) (this.level.isClientSide ? ON_CLIENT : ON_SERVER).remove(this);
    }

    // ---- its track ------------------------------------------------------------------------------

    public void setTrack(AssemblyTrack track) {
        this.track = track;
        this.missing = false;
        if (this.level != null && !this.level.isClientSide) this.tellClients();
    }

    // the track to draw plates on, or null while there is none
    public AssemblyTrack getTrack() {
        return this.missing ? null : this.track;
    }

    public void serverTick() {
        if (this.steamIn > 0 && --this.steamIn == 0) this.makeNoise(AshenRail.ASSEMBLER_STEAM_SOUND.get());

        // (not every assembler in the same tick)
        if ((this.level.getGameTime() + this.worldPosition.asLong()) % CHECK_EVERY == 0) this.lookAtTrack();
    }

    private void lookAtTrack() {
        if (this.track == null || !this.track.isLoaded(this.level)) return;

        AssemblyTrack now = this.track.again(this.level);
        boolean changed = (now == null) != this.missing;
        this.missing = now == null;
        if (now != null && !now.sameAs(this.track)) {
            this.track = now;
            changed = true;
        }
        if (changed) this.tellClients();
    }

    // ---- building -----------------------------------------------------------------------------

    private byte stateFor(AssembledTrain train) {
        if (this.track == null || this.missing || !this.track.isLoaded(this.level) || this.track.edge(this.level) == null) return TRACK_MISSING;
        for (TrainCar car : this.track.carsOn(this.level)) {
            if (car.isDerailed() || !car.onEdge()) return TRACK_OCCUPIED;
        }
        if (!train.inPlace()) return NOT_IN_PLACE;
        if (train.isMoving()) return MOVING;
        return this.level.getGameTime() < this.noRoomUntil ? NO_ROOM : READY;
    }

    private AssembledTrain train() {
        return this.track == null || this.missing ? AssembledTrain.NONE : AssembledTrain.on(this.level, this.track);
    }

    // what is to be seen in its menu
    public AssemblerLook look() {
        AssembledTrain train = this.train();
        byte state = this.stateFor(train);

        List<AssemblerLook.Car> cars = new ArrayList<>();
        for (TrainCar car : train.cars()) {
            TrainBlueprint blueprint = TrainBlueprint.of(car);
            cars.add(new AssemblerLook.Car(car.getId(), (byte) (blueprint == null ? -1 : blueprint.ordinal()), (byte) car.getVariant()));
        }

        // which cars there is room for behind it
        int fits = 0;
        AssembledTrain.Line line = state == READY || state == NO_ROOM ? train.lineUp(this.level, this.track, train.cars(), false) : null;
        if (line != null) {
            Map<Double, Boolean> known = new HashMap<>();
            for (TrainBlueprint blueprint : TrainBlueprint.values()) {
                if (known.computeIfAbsent(blueprint.getCarLength(this.level), length -> line.copy().add(length, true))) fits |= 1 << blueprint.ordinal();
            }
        }
        return new AssemblerLook(state, train.cars().isEmpty() ? this.nextName : train.getName(), cars, CommonConfig.MAX_TRAIN_CARS.get(), fits);
    }

    // Builds a car out of what the player carries, and couples it to the rear of the train; if there is
    // none, the car is the front of a new one. In creative mode nothing is needed for it, and nothing used up.
    public void add(Player player, TrainBlueprint blueprint, int variant) {
        AssembledTrain train = this.train();
        if (this.stateFor(train) != READY || train.cars().size() >= CommonConfig.MAX_TRAIN_CARS.get()) return;

        boolean free = player.getAbilities().instabuild;
        if (!free && !blueprint.isAffordable(player.getInventory(), variant)) return;

        TrainCar car = blueprint.create(this.level);
        if (car == null) return;
        car.setVariant(variant);

        AssembledTrain longer = train.with(car);
        AssembledTrain.Line line = longer.lineUp(this.level, this.track, longer.cars(), true);
        if (line == null) {
            car.discard();
            this.sayNoRoom();
            return;
        }
        String name = train.cars().isEmpty() ? this.nextName : train.getName();
        line.spawn(car);
        longer.take(line);
        car.nameTrain(name);
        this.setNextName("");

        if (!free) blueprint.takeMaterials(player.getInventory(), variant);
        this.makeNoise(AshenRail.ASSEMBLER_HAMMER_SOUND.get());
        this.steamIn = STEAM_AFTER;
    }

    // Takes a car out of the train, and the cars behind it move up. The player gets back what it was made
    // of and what was in it - in creative mode neither.
    public void remove(Player player, int entity) {
        AssembledTrain train = this.train();
        int index = train.indexOf(entity);
        if (index < 0 || this.stateFor(train) != READY) return;

        AssembledTrain rest = train.without(index);
        AssembledTrain.Line line = rest.lineUp(this.level, this.track, train.cars(), false);
        if (line == null) {
            this.sayNoRoom();
            return;
        }
        String name = train.getName();
        TrainCar car = train.cars().get(index);
        TrainBlueprint blueprint = TrainBlueprint.of(car);

        // (emptied before it goes, so that nothing falls out of it)
        List<ItemStack> back = new ArrayList<>(car.takeContents());
        if (blueprint != null) {
            for (TrainBlueprint.Material material : blueprint.materials(car.getVariant())) back.add(new ItemStack(material.item(), material.count()));
        }
        car.discard();

        if (rest.cars().isEmpty()) {
            this.setNextName(name);
        } else {
            rest.take(line);
            rest.cars().get(0).nameTrain(name);
        }
        if (!player.getAbilities().instabuild) back.forEach(stack -> CargoClicks.give(player, stack));
        this.makeNoise(AshenRail.ASSEMBLER_STEAM_SOUND.get());
    }

    // moves a car one place toward the front of the train (-1) or toward its rear (1)
    public void move(int entity, int by) {
        AssembledTrain train = this.train();
        int from = train.indexOf(entity), to = from + by;
        if (from < 0 || to < 0 || to >= train.cars().size() || this.stateFor(train) != READY) return;

        AssembledTrain changed = train.swapped(from, to);
        AssembledTrain.Line line = changed.lineUp(this.level, this.track, train.cars(), false);
        if (line == null) {
            this.sayNoRoom();
            return;
        }
        changed.take(line);
        this.makeNoise(SoundEvents.ANVIL_LAND);
    }

    // names the train that stands there, or the one that is going to be built
    public void name(String name) {
        AssembledTrain train = this.train();
        if (train.cars().isEmpty()) this.setNextName(name);
        else train.cars().get(0).nameTrain(name);
    }

    private void setNextName(String name) {
        if (name.equals(this.nextName)) return;
        this.nextName = name;
        this.setChanged();
    }

    private void sayNoRoom() {
        this.noRoomUntil = this.level.getGameTime() + NO_ROOM_SHOWN;
    }

    private void makeNoise(SoundEvent sound) {
        if (this.track == null) return;
        Vec3 at = this.track.middle();
        this.level.playSound(null, at.x, at.y + 1.0d, at.z, sound, SoundSource.BLOCKS, 1.0f, LOWEST);
    }

    // ---- its menu -------------------------------------------------------------------------------

    @Override
    public Component getDisplayName() {
        return this.getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new TrainAssemblerMenu(id, inventory, this, this.look());
    }

    // ---- saving and sending -----------------------------------------------------------------------

    private void tellClients() {
        this.setChanged();
        if (this.level != null) this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        this.tellMaps();
    }

    // where its plates are, for the players' maps
    private void tellMaps() {
        if (!(this.level instanceof ServerLevel serverLevel) || this.isRemoved()) return;
        AssemblyTrack track = this.getTrack();
        Assemblers.get(serverLevel).put(this.worldPosition, track == null ? null : track.middle());
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (this.track != null) tag.put("Track", this.track.toTag());
        tag.putBoolean("TrackMissing", this.missing);
        if (!this.nextName.isEmpty()) tag.putString("NextName", this.nextName);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.track = tag.contains("Track", Tag.TAG_COMPOUND) ? AssemblyTrack.fromTag(tag.getCompound("Track")) : null;
        this.missing = tag.getBoolean("TrackMissing");
        this.nextName = TrainCar.fittingName(tag.getString("NextName"));
    }

    @Override
    public CompoundTag getUpdateTag() {
        return this.saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
