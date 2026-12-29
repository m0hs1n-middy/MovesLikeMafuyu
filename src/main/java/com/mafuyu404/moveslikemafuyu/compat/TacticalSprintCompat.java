package com.mafuyu404.moveslikemafuyu.compat;

import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.UUID;

public final class TacticalSprintCompat {
    private static final String MOD_ID = "sprinttactiquetacz";
    private static final UUID MODIFIER = UUID.fromString("a1b2c3d4-e5f6-7890-abcd-ef1234567890");
    private static final double DEFAULT_MULTIPLIER = 1.5;
    private static final double MIN_STAMINA_SHARE = 0.05;
    private static boolean resolved;
    private static Capability<Object> capability;
    private static Method getStamina;
    private static Method getMaxStamina;
    private static Method setStamina;
    private static ForgeConfigSpec.DoubleValue multiplier;

    private TacticalSprintCompat() {
    }

    public static boolean active(Player player) {
        AttributeInstance attribute = player.getAttribute(Attributes.MOVEMENT_SPEED);
        return attribute != null && attribute.getModifier(MODIFIER) != null;
    }

    public static double multiplier() {
        if (!ModList.get().isLoaded(MOD_ID) || !resolve() || multiplier == null) return DEFAULT_MULTIPLIER;
        try {
            return multiplier.get();
        } catch (RuntimeException e) {
            return DEFAULT_MULTIPLIER;
        }
    }

    public static boolean hasStamina(Player player) {
        if (!ModList.get().isLoaded(MOD_ID)) return false;
        if (!resolve()) return true;
        boolean[] enough = {true};
        player.getCapability(capability).ifPresent(stamina -> {
            try {
                double max = (double) getMaxStamina.invoke(stamina);
                enough[0] = (double) getStamina.invoke(stamina) > max * MIN_STAMINA_SHARE;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        });
        return enough[0];
    }

    public static void refund(Player player, double fractionOfMax) {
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
            Object value = Class.forName("org.bistroww.sprinttactiquetacz.Config").getField("SPRINT_SPEED_MULTIPLIER").get(null);
            if (value instanceof ForgeConfigSpec.DoubleValue doubleValue) multiplier = doubleValue;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            if (getStamina == null) capability = null;
        }
        return capability != null;
    }
}
