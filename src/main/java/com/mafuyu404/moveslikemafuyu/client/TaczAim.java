package com.mafuyu404.moveslikemafuyu.client;

import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.fml.ModList;

public final class TaczAim {
    private static boolean unavailable;

    private TaczAim() {
    }

    public static float progress(LocalPlayer player, float partialTick) {
        if (unavailable || !ModList.get().isLoaded("tacz")) return 0;
        try {
            if (player instanceof IClientPlayerGunOperator operator) {
                return Math.max(0, Math.min(1, operator.getClientAimingProgress(partialTick)));
            }
        } catch (Throwable ignored) {
            unavailable = true;
        }
        return 0;
    }
}
