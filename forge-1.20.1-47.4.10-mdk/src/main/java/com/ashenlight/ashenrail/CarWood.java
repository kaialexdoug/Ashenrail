package com.ashenlight.ashenrail;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.Locale;

// The woods that wooden passenger cars are made of. Each looks different: how is in WOODS in
// model_tools/PassengerCarBuilder.java, which paints their textures ("oak_passenger_car_texture.png").
//
// A car is saved with the name of its wood, and sent by its number, so a new one goes at the end. It needs
// a texture, an item model (models/item/<wood>_passenger_car.json) and two names in en_us.json.
public enum CarWood {
    OAK(Items.OAK_PLANKS, 0xB8945F, DyeColor.BROWN),
    SPRUCE(Items.SPRUCE_PLANKS, 0x82613A, DyeColor.BROWN),
    BIRCH(Items.BIRCH_PLANKS, 0xD7C185, DyeColor.YELLOW),
    JUNGLE(Items.JUNGLE_PLANKS, 0xB88764, DyeColor.BROWN),
    ACACIA(Items.ACACIA_PLANKS, 0xBA6337, DyeColor.ORANGE),
    DARK_OAK(Items.DARK_OAK_PLANKS, 0x4F3218, DyeColor.BROWN),
    MANGROVE(Items.MANGROVE_PLANKS, 0x773934, DyeColor.RED),
    CHERRY(Items.CHERRY_PLANKS, 0xE7BAB4, DyeColor.PINK),
    BAMBOO(Items.BAMBOO_PLANKS, 0xE3CC6A, DyeColor.YELLOW),
    CRIMSON(Items.CRIMSON_PLANKS, 0x7E3A56, DyeColor.MAGENTA),
    WARPED(Items.WARPED_PLANKS, 0x398382, DyeColor.CYAN);

    private final String id = this.name().toLowerCase(Locale.ROOT);
    public final Item planks;
    // the colour of the wood, for the strip beside it in the train assembler's list
    public final int rgb;
    // the dye that is most like it: the colour of its box on the map
    public final DyeColor nearest;

    CarWood(Item planks, int rgb, DyeColor nearest) {
        this.planks = planks;
        this.rgb = rgb;
        this.nearest = nearest;
    }

    public String id() {
        return this.id;
    }

    public Component getName() {
        return Component.translatable("wood.ashenrail." + this.id);
    }

    // what the passenger car of this wood is called in the files: its item, and its texture
    public String carId() {
        return this.id + "_passenger_car";
    }

    // (oak, for a number or a name that is not one of them)
    public static CarWood byNumber(int number) {
        return number >= 0 && number < values().length ? values()[number] : OAK;
    }

    public static CarWood byId(String id) {
        for (CarWood wood : values()) {
            if (wood.id.equals(id)) return wood;
        }
        return OAK;
    }
}
