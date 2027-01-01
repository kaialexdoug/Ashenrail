package com.ashenlight.ashenrail;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.PacketDistributor;

// A few words in red in the middle of a player's screen, under the crosshair, which fade after a
// moment: what they have just clicked on does not take what they are holding, or is full (see
// NoticeHud). The server sends it, so that it says what is really so.
public class NoticeMessage {
    public final Component text;

    public NoticeMessage(Component text) {
        this.text = text;
    }

    // (called on both sides by whatever was clicked; only the server's call does anything)
    public static void show(Player player, Component text) {
        if (player instanceof ServerPlayer serverPlayer) {
            NetworkPacket.CHANNEL.send(PacketDistributor.PLAYER.with(() -> serverPlayer), new NoticeMessage(text));
        }
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeComponent(this.text);
    }

    public static NoticeMessage read(FriendlyByteBuf buffer) {
        return new NoticeMessage(buffer.readComponent());
    }
}
