package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

// What a train assembler knows: the stretch of track it builds on. It looks after that track now and
// then, so that the plates follow it if it is laid differently and are gone while it is.
public class TrainAssemblerBlockEntity extends BlockEntity implements MenuProvider {
    // whether it can build now, or why it cannot
    public static final int READY = 0, TRACK_MISSING = 1, TRACK_OCCUPIED = 2, NO_ROOM = 3;

    private static final int CHECK_EVERY = 20;
    // how long it says that there was no room, after someone has tried, in ticks
    private static final int NO_ROOM_SHOWN = 60;

    // The noise it makes: the game's anvil, whose three hits come an octave lower and half as fast when
    // it is played as low as the game can, and, with the last of them, a low puff of steam.
    private static final float LOWEST = 0.5f;
    private static final int STEAM_AFTER = 31;

    private AssemblyTrack track = null;
    private boolean missing = false;

    private long noRoomUntil = 0L;
    private int steamIn = 0;

    public TrainAssemblerBlockEntity(BlockPos pos, BlockState state) {
        super(AshenRail.TRAIN_ASSEMBLER_BLOCK_ENTITY.get(), pos, state);
    }

    public void setTrack(AssemblyTrack track) {
        this.track = track;
        this.missing = false;
        this.tellClients();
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

    public int getState() {
        if (this.track == null || this.missing || !this.track.isLoaded(this.level) || this.track.edge(this.level) == null) return TRACK_MISSING;
        if (this.track.isOccupied(this.level)) return TRACK_OCCUPIED;
        return this.level.getGameTime() < this.noRoomUntil ? NO_ROOM : READY;
    }

    // Builds a car out of what the player carries, and puts it on the track. In creative mode nothing
    // is needed for it, and nothing used up.
    public void assemble(Player player, TrainBlueprint blueprint, DyeColor color) {
        if (this.getState() != READY) return;

        boolean free = player.getAbilities().instabuild;
        if (!free && !blueprint.isAffordable(player.getInventory())) return;

        TrainCar car = blueprint.create(this.level);
        if (car == null) return;
        car.setColor(color);

        TrackEdge edge = this.track.edge(this.level);
        car.spawnOnEdge(edge, this.track.middle(), this.track.facesNodeB(edge));
        // (a car that stands just beside the plates may be in its way: it is put against that one's
        // coupler then, if there is room)
        if (!car.makeRoomWhenPlaced()) {
            car.discard();
            this.noRoomUntil = this.level.getGameTime() + NO_ROOM_SHOWN;
            return;
        }
        this.level.addFreshEntity(car);

        if (!free) blueprint.takeMaterials(player.getInventory());
        this.makeNoise(AshenRail.ASSEMBLER_HAMMER_SOUND.get());
        this.steamIn = STEAM_AFTER;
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
        return new TrainAssemblerMenu(id, inventory, this);
    }

    // ---- saving and sending -----------------------------------------------------------------------

    private void tellClients() {
        this.setChanged();
        if (this.level != null) this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (this.track != null) tag.put("Track", this.track.toTag());
        tag.putBoolean("TrackMissing", this.missing);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.track = tag.contains("Track", Tag.TAG_COMPOUND) ? AssemblyTrack.fromTag(tag.getCompound("Track")) : null;
        this.missing = tag.getBoolean("TrackMissing");
    }

    @Override
    public CompoundTag getUpdateTag() {
        return this.saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // it draws the plates, which are to be seen when the block itself is not
    @Override
    public AABB getRenderBoundingBox() {
        AABB block = new AABB(this.worldPosition);
        return this.track == null ? block : block.minmax(this.track.bounds().inflate(1.0d));
    }
}
