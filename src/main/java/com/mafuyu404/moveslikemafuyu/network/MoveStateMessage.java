package com.mafuyu404.moveslikemafuyu.network;

import com.mafuyu404.moveslikemafuyu.compat.TaczCompat;
import com.mafuyu404.moveslikemafuyu.util.PoseHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class MoveStateMessage {
    private final boolean slide;
    private final boolean craw;

    public MoveStateMessage(boolean slide, boolean craw) {
        this.slide = slide;
        this.craw = craw;
    }

    public static void encode(MoveStateMessage msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.slide);
        buf.writeBoolean(msg.craw);
    }

    public static MoveStateMessage decode(FriendlyByteBuf buf) {
        return new MoveStateMessage(buf.readBoolean(), buf.readBoolean());
    }

    public static void handle(MoveStateMessage msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            if (!msg.slide) player.removeTag("slide");
            if (!msg.craw && player.getTags().contains("craw")) {
                player.removeTag("craw");
                PoseHelper.clearForcedPose(player);
                TaczCompat.syncCrawling(player, false);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
