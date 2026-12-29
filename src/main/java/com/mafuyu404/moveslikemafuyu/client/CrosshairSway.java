package com.mafuyu404.moveslikemafuyu.client;

import com.mafuyu404.moveslikemafuyu.MovesLikeMafuyu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = MovesLikeMafuyu.MODID, value = Dist.CLIENT)
public final class CrosshairSway {
    private static final double PIXELS_PER_DEGREE_PER_SECOND = 0.016;
    private static final double MAX_PIXELS = 9.0;
    private static final float SIZE = 1.2f;
    private static final double SPRING = 260;
    private static final double DAMPING = 24;

    private static boolean pushed;
    private static boolean started;
    private static long lastNanos;
    private static float lastYaw;
    private static float lastPitch;
    private static double x;
    private static double y;
    private static double vx;
    private static double vy;

    private CrosshairSway() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void before(RenderGuiOverlayEvent.Pre event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id())) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        update(player, event.getPartialTick());
        float cx = event.getWindow().getGuiScaledWidth() / 2f;
        float cy = event.getWindow().getGuiScaledHeight() / 2f;
        event.getGuiGraphics().pose().pushPose();
        event.getGuiGraphics().pose().translate(cx + x, cy + y, 0);
        event.getGuiGraphics().pose().scale(SIZE, SIZE, 1);
        event.getGuiGraphics().pose().translate(-cx, -cy, 0);
        pushed = true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void afterCanceled(RenderGuiOverlayEvent.Pre event) {
        if (!pushed || !event.isCanceled() || !event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id())) return;
        event.getGuiGraphics().pose().popPose();
        pushed = false;
    }

    @SubscribeEvent
    public static void after(RenderGuiOverlayEvent.Post event) {
        if (!pushed || !event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id())) return;
        event.getGuiGraphics().pose().popPose();
        pushed = false;
    }

    private static void update(LocalPlayer player, float partialTick) {
        long now = System.nanoTime();
        float yaw = player.getViewYRot(partialTick);
        float pitch = player.getViewXRot(partialTick);
        if (!started) {
            started = true;
            lastNanos = now;
            lastYaw = yaw;
            lastPitch = pitch;
            return;
        }
        double dt = (now - lastNanos) / 1.0E9;
        if (dt < 1.0E-4) return;
        dt = Math.min(dt, 0.05);
        double yawRate = Mth.wrapDegrees(yaw - lastYaw) / dt;
        double pitchRate = (pitch - lastPitch) / dt;
        lastNanos = now;
        lastYaw = yaw;
        lastPitch = pitch;
        double targetX = clamp(-yawRate * PIXELS_PER_DEGREE_PER_SECOND);
        double targetY = clamp(-pitchRate * PIXELS_PER_DEGREE_PER_SECOND);
        vx += (SPRING * (targetX - x) - DAMPING * vx) * dt;
        vy += (SPRING * (targetY - y) - DAMPING * vy) * dt;
        x = clamp(x + vx * dt);
        y = clamp(y + vy * dt);
    }

    private static double clamp(double value) {
        return Math.max(-MAX_PIXELS, Math.min(MAX_PIXELS, value));
    }
}
