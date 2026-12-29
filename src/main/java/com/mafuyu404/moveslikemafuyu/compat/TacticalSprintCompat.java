package com.mafuyu404.moveslikemafuyu.compat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;

public final class TacticalSprintCompat {
    private static final String MOD_ID = "sprinttactiquetacz";
    private static boolean resolved;
    private static Capability<Object> capability;
    private static Method getStamina;
    private static Method getMaxStamina;
    private static Method setStamina;

    private TacticalSprintCompat() {
    }

    public static void refund(ServerPlayer player, double fractionOfMax) {
        if (!ModList.get().isLoaded(MOD_ID) || !resolve()) return;
        player.getCapability(capability).ifPresent(stamina -> {
            try {
                double max = (double) getMaxStamina.invoke(stamina);
                double now = (double) getStamina.invoke(stamina);
                setStamina.invoke(stamina, Math.min(max, now + max * fractionOfMax));
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static boolean resolve() {
        if (resolved) return capability != null;
        resolved = true;
        try {
            Class<?> handler = Class.forName("org.bistroww.sprinttactiquetacz.event.StaminaEventHandler");
            Class<?> stamina = Class.forName("org.bistroww.sprinttactiquetacz.capability.IStamina");
            getStamina = stamina.getMethod("getStamina");
            getMaxStamina = stamina.getMethod("getMaxStamina");
            setStamina = stamina.getMethod("setStamina", double.class);
            capability = (Capability<Object>) handler.getField("STAMINA_CAP").get(null);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            capability = null;
        }
        return capability != null;
    }
}
