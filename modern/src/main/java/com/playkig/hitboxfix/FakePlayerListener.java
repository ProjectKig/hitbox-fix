package com.playkig.hitboxfix;

import com.destroystokyo.paper.event.player.PlayerUseUnknownEntityEvent;
import com.playkig.kigpaper.event.EntityMovementPacketEvent;
import com.playkig.kigpaper.event.PlayerPairEntityEvent;
import io.papermc.paper.event.player.PlayerUntrackEntityEvent;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

public class FakePlayerListener implements Listener {
  @EventHandler
  public void onPair(PlayerPairEntityEvent event) {
    if (!(event.getEntity() instanceof Player player) || !HitboxFixPlugin.PLAYER_REGISTRY.shouldRun(event.getPlayer())) {
      return;
    }
    FakePlayerPackets.bundleIntoSpawn(player, event::addPacket);
  }

  @EventHandler
  public void onUntrack(PlayerUntrackEntityEvent event) {
    if (!(event.getEntity() instanceof Player player) || !HitboxFixPlugin.PLAYER_REGISTRY.shouldRun(event.getPlayer())) {
      return;
    }
    ((CraftPlayer) event.getPlayer()).getHandle().connection.send(FakePlayerPackets.wrapDespawn(player));
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onAttackUnknown(PlayerUseUnknownEntityEvent event) {
    if (!event.isAttack() || !HitboxFixPlugin.PLAYER_REGISTRY.isFakePlayer(event.getEntityId())) {
      return;
    }
    int real = HitboxFixPlugin.PLAYER_REGISTRY.fakeToReal(event.getEntityId());
    // Make sure entity exists to avoid refiring event
    if (((CraftWorld) event.getPlayer().getWorld()).getHandle().getEntity(real) == null) {
      return;
    }
    // note: may cause issues with anticheats that consider this a second click
    ServerboundAttackPacket realPacket = new ServerboundAttackPacket(real);
    ((CraftPlayer) event.getPlayer()).getHandle().connection.handleAttack(realPacket);
  }

  @EventHandler
  public void onMovePacketSend(EntityMovementPacketEvent event) {
    if (!(event.getEntity() instanceof Player player)) {
      return;
    }
    if (event.getPacket() instanceof ClientboundEntityPositionSyncPacket sync) {
      event.setCancelled(true);
      FakePlayerPackets.replaceBroadcast(player, sync, FakePlayerPackets.match(sync));
    } else if (event.getPacket() instanceof ClientboundMoveEntityPacket move && move.hasPosition()) {
      event.setCancelled(true);
      FakePlayerPackets.replaceBroadcast(player, move, FakePlayerPackets.match(move, player.getEntityId()));
    }
  }
}
