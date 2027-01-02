package com.ashenlight.ashenrail;

import com.ashenlight.ashenrail.traincarvariants.SteamLocomotive;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ExperienceBottleItem;
import net.minecraft.world.item.HoneyBottleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.SolidBucketItem;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.registries.ForgeRegistries;

// What is in a tank car, and how it gets there and out again.
//
// There are two kinds of it. Water, lava and the liquids of other mods are fluids of the game:
// they are the same whatever they came in. But a potion is not one, nor is milk: the game only
// knows the bottle or the bucket with it in. Such a liquid is kept as a full one of those, and
// what comes out of the tank is a full one again.
//
// It is measured in the units of the steam locomotive's boiler: 20 to a bucket, and 4 to a
// bottle, a fifth of that.
public final class TankLiquid {
    public static final int UNITS_IN_BUCKET = SteamLocomotive.UNITS_IN_BUCKET;
    public static final int UNITS_IN_BOTTLE = UNITS_IN_BUCKET / 5;
    // the game measures fluids by the thousandth of a bucket
    private static final int AMOUNT_IN_BUCKET = 1000;
    private static final int AMOUNT_IN_UNIT = AMOUNT_IN_BUCKET / UNITS_IN_BUCKET;

    // mods that have honey as a fluid mark it with this. A bottle of honey is that fluid then.
    private static final TagKey<Fluid> HONEY = FluidTags.create(new ResourceLocation("forge", "honey"));

    public static final TankLiquid NONE = new TankLiquid(FluidStack.EMPTY, ItemStack.EMPTY);

    // (only one of the two is not empty)
    private final FluidStack fluid;
    private final ItemStack full;

    private TankLiquid(FluidStack fluid, ItemStack full) {
        this.fluid = fluid;
        this.full = full;
    }

    // What is poured out of something: how much of what, and what is left in the hand.
    public record Poured(TankLiquid liquid, int units, ItemStack left) {}

    // What something takes out of the tank: how much, and what it is then. (No units: it is for
    // this liquid, but there is not enough of it left to fill it.)
    public record Drawn(int units, ItemStack full) {}

    // (only one of the two is not empty)
    public FluidStack getFluid() {
        return this.fluid;
    }

    public ItemStack getFull() {
        return this.full;
    }

    public boolean isNone() {
        return this.fluid.isEmpty() && this.full.isEmpty();
    }

    public boolean isSame(TankLiquid other) {
        return this.fluid.isEmpty() ? other.fluid.isEmpty() && ItemStack.isSameItemSameTags(this.full, other.full)
                : this.fluid.isFluidEqual(other.fluid);
    }

    // ---- pouring in ------------------------------------------------------------------------

    private static Poured pouredFluid(FluidStack fluid, int units, ItemStack left) {
        FluidStack one = fluid.copy();
        one.setAmount(1);
        return new Poured(new TankLiquid(one, ItemStack.EMPTY), units, left);
    }

    private static Poured pouredFull(ItemStack full, int units, ItemStack left) {
        ItemStack one = full.copyWithCount(1);
        // (a name or a price it was given on an anvil does not make it another liquid)
        one.removeTagKey("display");
        one.removeTagKey("RepairCost");
        return new Poured(new TankLiquid(FluidStack.EMPTY, one), units, left);
    }

    private static Poured bottle(ItemStack full) {
        return pouredFull(full, UNITS_IN_BOTTLE, new ItemStack(Items.GLASS_BOTTLE));
    }

    private static Poured bucket(ItemStack full) {
        return pouredFull(full, UNITS_IN_BUCKET, new ItemStack(Items.BUCKET));
    }

    // What one of these has in it, or null when it is nothing that can be poured. (It is only
    // looked at: nothing happens to the stack.)
    public static Poured pour(ItemStack stack) {
        if (stack.isEmpty()) return null;
        ItemStack one = stack.copyWithCount(1);
        // (there is a fish in it)
        if (one.getItem() instanceof MobBucketItem) return null;

        if (one.getItem() instanceof PotionItem) {
            boolean water = PotionUtils.getPotion(one) == Potions.WATER && PotionUtils.getCustomEffects(one).isEmpty();
            return water ? pouredFluid(new FluidStack(Fluids.WATER, 1), UNITS_IN_BOTTLE, new ItemStack(Items.GLASS_BOTTLE)) : bottle(one);
        }
        if (one.getItem() instanceof HoneyBottleItem) {
            Fluid honey = honey();
            return honey == null ? bottle(one) : pouredFluid(new FluidStack(honey, 1), UNITS_IN_BOTTLE, new ItemStack(Items.GLASS_BOTTLE));
        }

        // whatever says itself that it holds a fluid: buckets, and the bottles and tanks of other mods
        Poured fluid = pourFluid(one);
        if (fluid != null) return fluid;

        // whatever leaves an empty bucket or bottle when it is used up, like milk
        ItemStack left = one.getCraftingRemainingItem();
        if (left.is(Items.BUCKET)) return bucket(one);
        if (left.is(Items.GLASS_BOTTLE)) return bottle(one);

        if (one.getItem() instanceof BucketItem filled && filled.getFluid() != Fluids.EMPTY) {
            return pouredFluid(new FluidStack(filled.getFluid(), 1), UNITS_IN_BUCKET, new ItemStack(Items.BUCKET));
        }
        if (one.getItem() instanceof SolidBucketItem) return bucket(one);
        if (one.getItem() instanceof ExperienceBottleItem) return bottle(one);
        return null;
    }

    private static Poured pourFluid(ItemStack one) {
        IFluidHandlerItem container = FluidUtil.getFluidHandler(one).orElse(null);
        if (container == null) return null;

        // (at most a bucket at a time, and a whole number of units)
        int units = container.drain(AMOUNT_IN_BUCKET, FluidAction.SIMULATE).getAmount() / AMOUNT_IN_UNIT;
        if (units <= 0) return null;
        FluidStack drained = container.drain(AMOUNT_IN_BUCKET, FluidAction.SIMULATE).getAmount() == units * AMOUNT_IN_UNIT
                ? container.drain(AMOUNT_IN_BUCKET, FluidAction.EXECUTE)
                : container.drain(units * AMOUNT_IN_UNIT, FluidAction.EXECUTE);
        if (drained.isEmpty()) return null;

        // (mods do not agree on how much is in a bottle. Here it is always the same.)
        ItemStack left = container.getContainer();
        return pouredFluid(drained, left.is(Items.GLASS_BOTTLE) ? UNITS_IN_BOTTLE : units, left);
    }

    private static Fluid honey() {
        var tags = ForgeRegistries.FLUIDS.tags();
        if (tags == null) return null;
        // (not the flowing one)
        return tags.getTag(HONEY).stream().filter(fluid -> fluid.isSource(fluid.defaultFluidState())).findFirst().orElse(null);
    }

    // ---- taking out ------------------------------------------------------------------------

    // What one of these becomes when it is filled with this liquid, of which there are so many
    // units. Null when it is nothing that this liquid goes into.
    public Drawn draw(ItemStack stack, int units) {
        if (stack.isEmpty() || this.isNone()) return null;

        if (!this.full.isEmpty()) {
            Poured whole = pour(this.full);
            if (whole == null || !stack.is(whole.left().getItem())) return null;
            return units < whole.units() ? new Drawn(0, ItemStack.EMPTY) : new Drawn(whole.units(), this.full.copy());
        }

        if (stack.is(Items.GLASS_BOTTLE)) {
            boolean water = this.fluid.getFluid() == Fluids.WATER;
            if (!water && !this.fluid.getFluid().is(HONEY)) return null;
            if (units < UNITS_IN_BOTTLE) return new Drawn(0, ItemStack.EMPTY);
            return new Drawn(UNITS_IN_BOTTLE, water ? PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER) : new ItemStack(Items.HONEY_BOTTLE));
        }

        IFluidHandlerItem container = FluidUtil.getFluidHandler(stack.copyWithCount(1)).orElse(null);
        if (container == null) return null;
        int room = container.fill(new FluidStack(this.fluid, AMOUNT_IN_BUCKET), FluidAction.SIMULATE) / AMOUNT_IN_UNIT;
        if (room <= 0) return null;
        int drawn = container.fill(new FluidStack(this.fluid, Math.min(room, units) * AMOUNT_IN_UNIT), FluidAction.EXECUTE) / AMOUNT_IN_UNIT;
        return drawn <= 0 ? new Drawn(0, ItemStack.EMPTY) : new Drawn(drawn, container.getContainer());
    }

    // ---- what it is called -----------------------------------------------------------------

    // (the game has names for the buckets and bottles, not for what is in them. Client: the name
    // is in the player's language.)
    public Component getName() {
        if (!this.fluid.isEmpty()) return this.fluid.getDisplayName();
        if (this.full.is(Items.MILK_BUCKET)) return Component.translatable("gui.ashenrail.liquid.milk");
        if (this.full.is(Items.HONEY_BOTTLE)) return Component.translatable("gui.ashenrail.liquid.honey");

        String name = this.full.getHoverName().getString();
        for (String container : new String[]{" Bucket", " Bottle"}) {
            if (name.endsWith(container)) return Component.literal(name.substring(0, name.length() - container.length()));
        }
        return this.full.getHoverName();
    }

    // ---- saving, and telling clients -------------------------------------------------------

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (!this.fluid.isEmpty()) tag.put("Fluid", this.fluid.writeToNBT(new CompoundTag()));
        else if (!this.full.isEmpty()) tag.put("Full", this.full.save(new CompoundTag()));
        return tag;
    }

    public static TankLiquid load(CompoundTag tag) {
        FluidStack fluid = FluidStack.loadFluidStackFromNBT(tag.getCompound("Fluid"));
        if (!fluid.isEmpty()) return new TankLiquid(fluid, ItemStack.EMPTY);
        // (poured in again: with another mod in the game it may have become a fluid since)
        Poured poured = pour(ItemStack.of(tag.getCompound("Full")));
        return poured == null ? NONE : poured.liquid();
    }
}
