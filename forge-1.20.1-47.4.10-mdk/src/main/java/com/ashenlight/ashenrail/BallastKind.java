package com.ashenlight.ashenrail;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.RegistryObject;

// What is under a track: nothing, or one of the two kinds of ballast (see TrackBallast).
//
// (There was one kind at first, and tracks were saved as having it or not: that is what the first two are
// still called in the files, so that those tracks keep theirs.)
public enum BallastKind implements StringRepresentable {
    NONE("false", null),
    STONE("true", AshenRail.RAILROAD_BALLAST),
    DEEPSLATE("deepslate", AshenRail.DEEPSLATE_RAILROAD_BALLAST);

    private final String id;
    private final RegistryObject<Block> block;

    BallastKind(String id, RegistryObject<Block> block) {
        this.id = id;
        this.block = block;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    // so many blocks of it
    public ItemStack stack(int count) {
        return this.block == null ? ItemStack.EMPTY : new ItemStack(this.block.get(), count);
    }

    public static BallastKind byName(String name) {
        for (BallastKind kind : values()) {
            if (kind.id.equals(name)) return kind;
        }
        return NONE;
    }
}
