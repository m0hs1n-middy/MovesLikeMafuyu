package com.mafuyu404.moveslikemafuyu.event;

import com.mafuyu404.moveslikemafuyu.MovesLikeMafuyu;
import com.mafuyu404.moveslikemafuyu.network.MoveStateMessage;
import com.mafuyu404.moveslikemafuyu.network.NetworkHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = MovesLikeMafuyu.MODID, value = Dist.CLIENT)
public class MoveStateSync {
    private static final int INTERVAL_TICKS = 10;
    private static int ticks;

    @SubscribeEvent
    public static void onClientTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Player player = event.player;
        if (!player.isLocalPlayer() || Minecraft.getInstance().getConnection() == null) return;
        if (++ticks < INTERVAL_TICKS) return;
        ticks = 0;
        NetworkHandler.CHANNEL.sendToServer(new MoveStateMessage(player.getTags().contains("slide"), player.getTags().contains("craw")));
    }
}
