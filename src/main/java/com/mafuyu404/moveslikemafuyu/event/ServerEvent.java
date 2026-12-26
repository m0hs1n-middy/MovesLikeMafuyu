package com.mafuyu404.moveslikemafuyu.event;

import com.mafuyu404.moveslikemafuyu.Config;
import com.mafuyu404.moveslikemafuyu.MovesLikeMafuyu;
import com.mafuyu404.moveslikemafuyu.capability.MoveAttribute;
import com.mafuyu404.moveslikemafuyu.capability.MoveAttributeResolver;
import com.mafuyu404.moveslikemafuyu.compat.TaczCompat;
import com.mafuyu404.moveslikemafuyu.util.PoseHelper;
import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = MovesLikeMafuyu.MODID)
public class ServerEvent {
    private static final Set<UUID> rollInvulnerablePlayers = new HashSet<>();
    private static final Map<UUID, Integer> slideTicks = new HashMap<>();
    private static final int MAX_SLIDE_TICKS = 80;
    private static final org.slf4j.Logger LOG = LogUtils.getLogger();

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        Player player = event.getEntity();
        if (player.isLocalPlayer()) return;
        // 清理可能残留在实体上的动作状态
        player.removeTag("slide");
        player.removeTag("craw");
        player.removeTag("roll");
    }
    @SubscribeEvent
    public static void serverSwim(TickEvent.PlayerTickEvent event) {
        // 服务端同步才能改玩家碰撞箱
        Player player = event.player;
        if (player.isLocalPlayer()) return;
        if (event.phase == TickEvent.Phase.END) expireSlide(player);
        if (player.isSpectator()) return;

        if (player.getTags().contains("roll") && Config.enable("RollInvulnerability")) {
            rollInvulnerablePlayers.add(player.getUUID());
            player.invulnerableTime = Math.max(player.invulnerableTime, MoveAttributeResolver.getInt(player, MoveAttribute.ROLL_DURATION));
        } else if (rollInvulnerablePlayers.remove(player.getUUID()) && player.invulnerableTime <= MoveAttributeResolver.getInt(player, MoveAttribute.ROLL_DURATION)) {
            player.invulnerableTime = 0;
        }

        if (player.getTags().contains("craw")) {
            PoseHelper.forcePose(player, Pose.SWIMMING);
            TaczCompat.syncCrawling(player, true);
            return;
        }
        if (Config.enable("ShallowSwimming") && player.isInWater() && player.isSprinting()) {
            PoseHelper.forcePose(player, Pose.SWIMMING);
            return;
        }
        if (player.getForcedPose() == Pose.SWIMMING) {
            PoseHelper.clearForcedPose(player);
            TaczCompat.syncCrawling(player, false);
        }
    }

    private static void expireSlide(Player player) {
        if (!player.getTags().contains("slide")) {
            slideTicks.remove(player.getUUID());
            return;
        }
        int ticks = slideTicks.merge(player.getUUID(), 1, Integer::sum);
        if (ticks > MAX_SLIDE_TICKS || player.isSpectator() || !player.isAlive()) {
            player.removeTag("slide");
            slideTicks.remove(player.getUUID());
            LOG.info("Cleared a stuck slide state for {}", player.getScoreboardName());
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        Player player = event.getEntity();
        if (player.isLocalPlayer()) return;
        player.removeTag("craw");
        player.removeTag("roll");
        player.removeTag("slide");
        slideTicks.remove(player.getUUID());
        rollInvulnerablePlayers.remove(player.getUUID());
        if (player.invulnerableTime <= MoveAttributeResolver.getInt(player, MoveAttribute.ROLL_DURATION)) player.invulnerableTime = 0;
        PoseHelper.clearForcedPose(player);
        TaczCompat.syncCrawling(player, false);
    }
}
