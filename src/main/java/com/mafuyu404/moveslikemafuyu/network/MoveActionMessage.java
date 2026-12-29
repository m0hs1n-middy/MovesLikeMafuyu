package com.mafuyu404.moveslikemafuyu.network;

import com.mafuyu404.moveslikemafuyu.compat.TacticalSprintCompat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public class MoveActionMessage {
    public static final int SLIDE_CANCEL = 1;
    private static final double SLIDE_CANCEL_STAMINA = 0.2;
    private static final long MIN_TICKS_BETWEEN = 10;
    private static final Map<UUID, Long> LAST_ACTION = new ConcurrentHashMap<>();

    private final int action;

    public MoveActionMessage(int action) {
        this.action = action;
    }

    public static void encode(MoveActionMessage msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.action);
    }

    public static MoveActionMessage decode(FriendlyByteBuf buf) {
        return new MoveActionMessage(buf.readVarInt());
    }

    public static void handle(MoveActionMessage msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || msg.action != SLIDE_CANCEL) return;
            long now = player.level().getGameTime();
            Long last = LAST_ACTION.get(player.getUUID());
            if (last != null && now - last < MIN_TICKS_BETWEEN && now >= last) return;
            LAST_ACTION.put(player.getUUID(), now);
            TacticalSprintCompat.refund(player, SLIDE_CANCEL_STAMINA);
        });
        ctx.get().setPacketHandled(true);
    }
}
