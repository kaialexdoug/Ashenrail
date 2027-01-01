package com.ashenlight.ashenrail.traincarvariants;

import com.ashenlight.ashenrail.NoticeMessage;
import com.ashenlight.ashenrail.TenderParts;
import com.ashenlight.ashenrail.TrainCar;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

import static com.ashenlight.ashenrail.AshenRail.TENDER_ITEMS;

// The steam locomotive's tender: it carries coal, and feeds it to the locomotive in front of it.
//
// It is loaded by clicking it with coal or charcoal, a unit for each, or with blocks of coal, nine
// units for each. What is in it can be seen: one of nine layers, each a little higher than the
// last (see TenderModel). Coupled right behind a steam locomotive, with its chute toward it, it
// gives the fire a unit whenever that needs one (see SteamLocomotive) - while the chute is open. A
// click on the chute opens and closes it, from the ground or from the locomotive's cab.
public class Tender extends TrainCar {
    // the most coal it holds, in units, and how many layers of it there are to see
    public static final int MAX_COAL = 81;
    public static final int COAL_LAYERS = 9;
    // how many units a block of coal is
    private static final int UNITS_IN_BLOCK = 9;

    private static final EntityDataAccessor<Integer> COAL = SynchedEntityData.defineId(Tender.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<Boolean> CHUTE_OPEN = SynchedEntityData.defineId(Tender.class, EntityDataSerializers.BOOLEAN);

    private static final Component FULL = Component.translatable("message.ashenrail.tender.full");
    private static final Component NO_ROOM_FOR_BLOCK = Component.translatable("message.ashenrail.tender.no_room_for_block");
    private static final Component INVALID = Component.translatable("message.ashenrail.tender.invalid");

    public Tender(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(COAL, 0);
        this.entityData.define(CHUTE_OPEN, true);
    }

    // ---- the coal -------------------------------------------------------------------------

    public int getCoal() {
        return this.entityData.get(COAL);
    }

    public void setCoal(int units) {
        this.entityData.set(COAL, Mth.clamp(units, 0, MAX_COAL));
    }

    // which layer of coal is seen: 0 for none, 1 for 1 to 9 units, 2 for 10 to 18, up to 9
    public int getCoalLayer() {
        return Mth.ceil(this.getCoal() * COAL_LAYERS / (float) MAX_COAL);
    }

    // server: takes one unit out, if there is one
    public boolean takeCoal() {
        if (this.getCoal() <= 0) return false;
        this.setCoal(this.getCoal() - 1);
        return true;
    }

    // how many units one of these is, or 0 for something the tender does not take
    private static int unitsOf(ItemStack stack) {
        if (stack.is(Items.COAL) || stack.is(Items.CHARCOAL)) return 1;
        if (stack.is(Items.COAL_BLOCK)) return UNITS_IN_BLOCK;
        return 0;
    }

    public static boolean isCoal(ItemStack stack) {
        return unitsOf(stack) > 0;
    }

    // how low the gravel that is heard when coal goes in is played (half is as low as the game goes)
    private static final float COAL_PITCH = 0.5f;

    // A click with coal puts one of it in. A click with anything else that is held in the main
    // hand says that it does not go in there. (Whoever sits in the locomotive in front can also
    // just use the coal, without turning round to the tender: see ServerEvents.)
    @Override
    public InteractionResult fill(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        int units = unitsOf(held);
        if (units == 0 && (held.isEmpty() || hand == InteractionHand.OFF_HAND)) return null;

        Component refused = units == 0 ? INVALID
                : this.getCoal() >= MAX_COAL ? FULL
                : this.getCoal() + units > MAX_COAL ? NO_ROOM_FOR_BLOCK
                : null;
        if (refused != null) {
            NoticeMessage.show(player, refused);
            return InteractionResult.CONSUME;
        }

        if (!this.level().isClientSide) {
            this.setCoal(this.getCoal() + units);
            if (!player.getAbilities().instabuild) held.shrink(1);
            this.level().playSound(null, this.getX(), this.getY() + 1.5d, this.getZ(),
                    SoundEvents.GRAVEL_PLACE, SoundSource.NEUTRAL, 1.0f, COAL_PITCH);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compoundTag) {
        super.addAdditionalSaveData(compoundTag);
        compoundTag.putInt("Coal", this.getCoal());
        compoundTag.putBoolean("ChuteOpen", this.isChuteOpen());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compoundTag) {
        super.readAdditionalSaveData(compoundTag);
        this.setCoal(compoundTag.getInt("Coal"));
        if (compoundTag.contains("ChuteOpen")) this.entityData.set(CHUTE_OPEN, compoundTag.getBoolean("ChuteOpen"));
    }

    // ---- the chute -------------------------------------------------------------------------

    // Where a click counts as one on the chute, in pixels: half as wide as it is, from what height
    // to what height, and from the front wall of the tender to how far out of it - open, and
    // folded up into its opening.
    private static final double CHUTE_HALF_WIDTH = 4.0d, CHUTE_LOW = 13.5d, CHUTE_HIGH = 24.0d;
    private static final double FRONT_WALL = 18.0d, OPEN_REACH = 5.0d, CLOSED_REACH = 1.0d;
    // how far someone can click from, in blocks, and a bit
    private static final double SIGHT = 8.0d;
    // the tender's body, for what is in front of the chute
    private static final AABB BODY = new AABB(-8.0d, 10.0d, -FRONT_WALL, 8.0d, 30.0d, FRONT_WALL);

    public boolean isChuteOpen() {
        return this.entityData.get(CHUTE_OPEN);
    }

    // server: opens or closes it, with the sound of an iron hatch
    public void setChuteOpen(boolean open) {
        if (open == this.isChuteOpen()) return;
        this.entityData.set(CHUTE_OPEN, open);
        this.level().playSound(null, this, open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.NEUTRAL, 0.8f, 0.8f);
    }

    // The chute sticks out of the front of the tender. The box that the crosshair finds the tender
    // by reaches as far, so that it can be clicked between the tender and the locomotive.
    @Override
    protected AABB makeBoundingBox(double x, double y, double z) {
        double yawRad = Math.toRadians(this.getYRot()), reach = OPEN_REACH / 16.0d;
        return super.makeBoundingBox(x, y, z).expandTowards(-Math.sin(yawRad) * reach, 0.0d, Math.cos(yawRad) * reach);
    }

    // A click on the chute opens or closes it, whatever is in the hand - but coal goes into the
    // tender wherever it is clicked.
    @Override
    public InteractionResult interactAt(Player player, Vec3 hit, InteractionHand hand) {
        InteractionResult result = super.interactAt(player, hit, hand);
        if (result != InteractionResult.PASS || hand != InteractionHand.MAIN_HAND || player.isSecondaryUseActive()
                || isCoal(player.getItemInHand(hand)) || !this.isChuteInSight(player)) return result;

        if (!this.level().isClientSide) this.setChuteOpen(!this.isChuteOpen());
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    // Whether a player looks at the chute: the line of their sight meets it before it meets the body
    // of the tender. (That line is taken from the player and not from the spot that was clicked:
    // on a moving train that spot is a little behind, and the chute is small.)
    private boolean isChuteInSight(Player player) {
        Vec3 from = this.eyesOf(player), on = this.endOfSight(player);
        Optional<Vec3> met = this.chuteBox().clip(from, on);
        if (met.isEmpty()) return false;
        Optional<Vec3> body = BODY.clip(from, on);
        return body.isEmpty() || from.distanceToSqr(met.get()) <= from.distanceToSqr(body.get()) + 1.0e-6d;
    }

    // Whoever drives the locomotive in front sits right before the tender. The box that the crosshair
    // finds the tender by cannot turn with it, and on a diagonal it is so much wider than the tender
    // that the driver's eyes are inside it: it would catch every click, wherever they look, and no
    // water would get into the boiler. So for them the tender is only where they really see it.
    @Override
    public boolean isPickable() {
        if (this.level().isClientSide && this.getCoupledCar(true) instanceof SteamLocomotive locomotive) {
            for (Entity rider : locomotive.getPassengers()) {
                if (!(rider instanceof Player player) || !player.isLocalPlayer()) continue;

                Vec3 from = this.eyesOf(player), on = this.endOfSight(player);
                if (BODY.clip(from, on).isEmpty() && this.chuteBox().clip(from, on).isEmpty()) return false;
            }
        }
        return super.isPickable();
    }

    private AABB chuteBox() {
        return new AABB(-CHUTE_HALF_WIDTH, CHUTE_LOW, FRONT_WALL, CHUTE_HALF_WIDTH, CHUTE_HIGH,
                FRONT_WALL + (this.isChuteOpen() ? OPEN_REACH : CLOSED_REACH));
    }

    // the line of a player's sight, in the tender's own terms: where it begins, and where it ends
    private Vec3 eyesOf(Player player) {
        return this.inPixels(player.getEyePosition().subtract(this.position()));
    }

    private Vec3 endOfSight(Player player) {
        return this.eyesOf(player).add(this.inPixels(player.getLookAngle().scale(SIGHT)));
    }

    // something measured from the tender's position, in the tender's own terms: across it, up, and
    // toward its nose, in pixels
    private Vec3 inPixels(Vec3 offset) {
        double yawRad = Math.toRadians(this.getYRot());
        double sin = Math.sin(yawRad), cos = Math.cos(yawRad);
        return new Vec3(offset.x * cos + offset.z * sin, offset.y, -offset.x * sin + offset.z * cos).scale(16.0d);
    }

    // client: how far the chute is open, 0 to 1, a tick ago and now. It takes half a second to swing,
    // and it gets going and comes to rest gently.
    private static final float CHUTE_SWING = 1.0f / 10.0f;
    private float prevChuteSwing = -1.0f;
    private float chuteSwing = -1.0f;

    public float getChuteSwing(float partialTicks) {
        if (this.chuteSwing < 0.0f) return this.isChuteOpen() ? 1.0f : 0.0f;
        float swing = Mth.lerp(partialTicks, this.prevChuteSwing, this.chuteSwing);
        return swing * swing * (3.0f - 2.0f * swing);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide) return;

        float wanted = this.isChuteOpen() ? 1.0f : 0.0f;
        // (a tender that has just come into sight is not seen to swing it)
        if (this.chuteSwing < 0.0f) this.chuteSwing = wanted;
        this.prevChuteSwing = this.chuteSwing;
        this.chuteSwing = Mth.approach(this.chuteSwing, wanted, CHUTE_SWING);
    }

    // the coal in it falls out with it: as many blocks as it makes, and the rest in pieces
    @Override
    public void dropCarItem() {
        this.spawnAtLocation(new ItemStack(TENDER_ITEMS.get(this.getColor()).get()));
        this.takeContents().forEach(this::spawnAtLocation);
    }

    @Override
    public List<ItemStack> takeContents() {
        int coal = this.getCoal();
        List<ItemStack> stacks = inStacks(new ItemStack(Items.COAL_BLOCK), coal / UNITS_IN_BLOCK);
        stacks.addAll(inStacks(new ItemStack(Items.COAL), coal % UNITS_IN_BLOCK));
        this.setCoal(0);
        return stacks;
    }

    // ---- what it is ------------------------------------------------------------------------

    // red is its plain colour, as it is the steam locomotive's
    @Override
    public DyeColor getPlainColor() {
        return DyeColor.RED;
    }

    @Override
    public String getTextureId() {
        return coloredId("tender", this.getColor(), this.getPlainColor());
    }

    @Override
    public String getModelId() {
        return "tender";
    }

    // nobody rides in it
    @Override
    public int getSeatCount() {
        return 0;
    }

    @Override
    public double getWheelRadius() {
        return TenderParts.WHEEL_RADIUS;
    }

    @Override
    public double getBogieOffset() {
        return TenderParts.BOGIE_OFFSET;
    }

    @Override
    public double[] getAxleOffsets() {
        return TenderParts.AXLE_OFFSETS;
    }

    // three quarters of the steam locomotive
    @Override
    public double getCarLength() {
        return 2.25d;
    }

    @Override
    public double getCarHeight() {
        return 1.85d;
    }

    @Override
    public double getCarWidth() {
        return 1.5d;
    }

    @Override
    public boolean isLocomotive() {
        return false;
    }
}
