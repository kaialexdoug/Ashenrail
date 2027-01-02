package com.ashenlight.ashenrail;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.network.chat.Component;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

// Every car the train assembler can build, in the order its menu shows them, and what each is made of.
// To change what a car costs, change its line here. Besides that, every car takes one dye of its colour, and
// a wooden one the planks of its wood.
//
// The colour is the one that has no name of its own in the files (see TrainCar.coloredId). A car without one
// comes in every wood instead (see CarWood): which colour or wood it is, is the variant of a car.
public enum TrainBlueprint {
    STEAM_LOCOMOTIVE("steam_locomotive", ModEntities.STEAM_LOCOMOTIVE, DyeColor.RED,
            of(30, Items.IRON_INGOT), of(8, Items.COPPER_INGOT), of(1, Items.FURNACE), of(1, Items.CAULDRON)),
    TENDER("tender", ModEntities.TENDER, DyeColor.RED,
            of(16, Items.IRON_INGOT), of(1, Items.CHEST), of(1, Items.CAULDRON)),
    ELECTRIC_LOCOMOTIVE("electric_locomotive", ModEntities.ELECTRIC_LOCOMOTIVE, DyeColor.GRAY,
            of(30, Items.IRON_INGOT), of(16, Items.COPPER_INGOT), of(12, Items.REDSTONE), of(6, Items.GLASS_PANE), of(2, Items.REDSTONE_LAMP)),
    DIESEL_LOCOMOTIVE("diesel_locomotive", ModEntities.DIESEL_LOCOMOTIVE, DyeColor.RED,
            of(34, Items.IRON_INGOT), of(4, Items.PISTON), of(8, Items.REDSTONE), of(6, Items.GLASS_PANE), of(1, Items.CAULDRON)),
    ORE_CAR("ore_car", ModEntities.ORE_CAR, DyeColor.GRAY,
            of(16, Items.IRON_INGOT), of(2, Items.CHAIN)),
    BOX_CAR("box_car", ModEntities.BOX_CAR, DyeColor.RED,
            of(20, Items.IRON_INGOT), of(2, Items.CHAIN), of(1, Items.CHEST)),
    TANK_CAR("tank_car", ModEntities.TANK_CAR, DyeColor.BLACK,
            of(20, Items.IRON_INGOT), of(4, Items.COPPER_INGOT), of(2, Items.CAULDRON)),
    IRON_PASSENGER_CAR("iron_passenger_car", ModEntities.IRON_PASSENGER_CAR, DyeColor.RED,
            of(22, Items.IRON_INGOT), of(8, Items.GLASS_PANE), of(6, Items.LEATHER), of(4, Items.GLOWSTONE_DUST)),
    WOODEN_PASSENGER_CAR("wooden_passenger_car", ModEntities.WOODEN_PASSENGER_CAR, null,
            of(12, Items.IRON_INGOT), of(8, Items.GLASS_PANE), of(6, Items.LEATHER), of(4, Items.LANTERN));

    public record Material(Item item, int count) {}

    private static Material of(int count, Item item) {
        return new Material(item, count);
    }

    private static final int PLANKS = 32;
    // no car comes in more variants than this
    public static final int MOST_VARIANTS = 16;

    private final String id;
    private final RegistryObject<? extends EntityType<? extends TrainCar>> type;
    private final DyeColor plain;
    private final List<Material> materials;
    // how long the car is, in blocks (0: nobody has asked yet)
    private double length = 0.0d;

    TrainBlueprint(String id, RegistryObject<? extends EntityType<? extends TrainCar>> type, DyeColor plain, Material... materials) {
        this.id = id;
        this.type = type;
        this.plain = plain;
        this.materials = List.of(materials);
    }

    public Component getName() {
        return this.type.get().getDescription();
    }

    // ---- its variants ---------------------------------------------------------------------------
    //
    // (their numbers are those of TrainCar.getVariant)

    public boolean isWooden() {
        return this.plain == null;
    }

    public int variants() {
        return this.isWooden() ? CarWood.values().length : DyeColor.values().length;
    }

    public Component variantName(int variant) {
        return this.isWooden() ? CarWood.byNumber(variant).getName() : Component.translatable("color.minecraft." + DyeColor.byId(variant).getName());
    }

    // the colour that stands for it in a list
    public int variantColor(int variant) {
        return this.isWooden() ? CarWood.byNumber(variant).rgb : DyeColor.byId(variant).getTextColor();
    }

    // what this variant is called in the files (its texture is named after that)
    public String variantId(int variant) {
        return this.isWooden() ? CarWood.byNumber(variant).carId() : TrainCar.coloredId(this.id, DyeColor.byId(variant), this.plain);
    }

    public TrainCar create(Level level) {
        return this.type.get().create(level);
    }

    // how long the car is, in blocks
    public double getCarLength(Level level) {
        if (this.length == 0.0d) {
            TrainCar one = this.create(level);
            if (one != null) this.length = one.getCarLength();
        }
        return this.length;
    }

    // the one that builds a car like this, or null
    public static TrainBlueprint of(TrainCar car) {
        for (TrainBlueprint blueprint : values()) {
            if (blueprint.type.get() == car.getType()) return blueprint;
        }
        return null;
    }

    // ---- the materials ------------------------------------------------------------------------

    public static int count(Inventory inventory, Item item) {
        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(item)) count += stack.getCount();
        }
        return count;
    }

    // what this variant of the car takes
    public List<Material> materials(int variant) {
        List<Material> all = new ArrayList<>(this.materials);
        if (this.isWooden()) all.add(0, of(PLANKS, CarWood.byNumber(variant).planks));
        else all.add(of(1, DyeItem.byColor(DyeColor.byId(variant))));
        return all;
    }

    public boolean isAffordable(Inventory inventory, int variant) {
        for (Material material : this.materials(variant)) {
            if (count(inventory, material.item) < material.count) return false;
        }
        return true;
    }

    public void takeMaterials(Inventory inventory, int variant) {
        for (Material material : this.materials(variant)) {
            int left = material.count;
            for (int slot = 0; slot < inventory.getContainerSize() && left > 0; slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (stack.is(material.item)) left -= inventory.removeItem(slot, left).getCount();
            }
        }
    }
}
