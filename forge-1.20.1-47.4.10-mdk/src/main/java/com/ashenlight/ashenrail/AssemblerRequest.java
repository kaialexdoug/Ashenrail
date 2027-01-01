package com.ashenlight.ashenrail;

import net.minecraft.SharedConstants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;

// Sent by a player's game to the server when they press something in a train assembler's menu.
//
//   menu    - the number of the open menu
//   what    - what to do
//   number  - for ADD, which car in which colour (see add); for the others, the entity id of a car of the train
//   text    - for NAME, the train's name
public record AssemblerRequest(int menu, What what, int number, String text) {
    public enum What { ADD, REMOVE, FORWARD, BACK, NAME }

    private static final int COLORS = DyeColor.values().length;

    public static AssemblerRequest add(int menu, TrainBlueprint blueprint, DyeColor color) {
        return new AssemblerRequest(menu, What.ADD, blueprint.ordinal() * COLORS + color.getId(), "");
    }

    public static AssemblerRequest of(int menu, What what, int entity) {
        return new AssemblerRequest(menu, what, entity, "");
    }

    public static AssemblerRequest name(int menu, String name) {
        return new AssemblerRequest(menu, What.NAME, 0, name);
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeVarInt(this.menu);
        buffer.writeEnum(this.what);
        buffer.writeVarInt(this.number);
        buffer.writeUtf(this.text, TrainCar.NAME_LENGTH);
    }

    public static AssemblerRequest read(FriendlyByteBuf buffer) {
        return new AssemblerRequest(buffer.readVarInt(), buffer.readEnum(What.class), buffer.readVarInt(), buffer.readUtf(TrainCar.NAME_LENGTH));
    }

    // server: only the one who has that menu open can ask for something in it
    public void handle(Player player) {
        if (player == null || !(player.containerMenu instanceof TrainAssemblerMenu open) || open.containerId != this.menu || !open.stillValid(player)) return;
        TrainAssemblerBlockEntity assembler = open.getAssembler();

        switch (this.what) {
            case ADD -> {
                TrainBlueprint[] blueprints = TrainBlueprint.values();
                int car = this.number / COLORS;
                if (car >= 0 && car < blueprints.length) assembler.add(player, blueprints[car], DyeColor.byId(this.number % COLORS));
            }
            case REMOVE -> assembler.remove(player, this.number);
            case FORWARD -> assembler.move(this.number, -1);
            case BACK -> assembler.move(this.number, 1);
            case NAME -> assembler.name(SharedConstants.filterText(this.text).strip());
        }
        open.lookAgain();
    }
}
