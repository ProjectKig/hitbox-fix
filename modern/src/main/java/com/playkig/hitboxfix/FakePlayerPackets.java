package com.playkig.hitboxfix;

import com.mojang.authlib.GameProfile;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.PositionPath;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

public class FakePlayerPackets {
  private static final EnumSet<ClientboundPlayerInfoUpdatePacket.Action> INFO_ACTIONS = EnumSet.of(
          ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER,
          ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LISTED
  );
  private static final List<SynchedEntityData.DataValue<?>> ENTITY_DATA = List.of(
          new SynchedEntityData.DataValue<>(0, EntityDataSerializers.BYTE, (byte) 0x20), // invisible
          new SynchedEntityData.DataValue<>(4, EntityDataSerializers.BOOLEAN, true) // silent
  );

  public static void bundleIntoSpawn(Player real, Consumer<Object> bundler) {
    List<UUID> fakeUuids = new ArrayList<>();
    int id = real.getEntityId();
    UUID uuid = real.getUniqueId();
    Vec3 position = ((CraftPlayer) real).getHandle().trackingPosition();
    HitboxFixPlugin.PLAYER_REGISTRY.forEachFake(id, uuid, (fakeId, fakeUuid, template) -> {
      fakeUuids.add(fakeUuid);

      GameProfile profile = new GameProfile(fakeUuid, "");
      ClientboundPlayerInfoUpdatePacket info = new ClientboundPlayerInfoUpdatePacket(INFO_ACTIONS,
              new ClientboundPlayerInfoUpdatePacket.Entry(fakeUuid, profile, false, 0, GameType.SURVIVAL,
                      null, true, 0, null));
      ClientboundAddEntityPacket addEntity = new ClientboundAddEntityPacket(
              fakeId,
              fakeUuid,
              position.x + template.offset().x,
              position.y + template.offset().y,
              position.z + template.offset().z,
              0,
              0,
              EntityTypes.PLAYER,
              0,
              Vec3.ZERO,
              0
      );
      ClientboundSetEntityDataPacket entityData = new ClientboundSetEntityDataPacket(fakeId, ENTITY_DATA);

      bundler.accept(info);
      bundler.accept(addEntity);
      bundler.accept(entityData);
      if (template.scale() != 1.0) {
        AttributeInstance attribute = new AttributeInstance(Attributes.SCALE, _ -> {});
        attribute.setBaseValue(template.scale());
        bundler.accept(new ClientboundUpdateAttributesPacket(fakeId, List.of(attribute)));
      }
    });
    bundler.accept(new ClientboundPlayerInfoRemovePacket(fakeUuids));
  }

  public static Packet<ClientGamePacketListener> wrapDespawn(Player real) {
    IntList list = new IntArrayList();
    HitboxFixPlugin.PLAYER_REGISTRY.forEachFake(real.getEntityId(), null,
            (fakeId, _, _) -> list.add(fakeId));
    return new ClientboundRemoveEntitiesPacket(list);
  }

  public static ClientboundBundlePacket match(ClientboundMoveEntityPacket packet, int realId) {
    if (!packet.hasPosition()) {
      // Ignore rotation-only movements
      return null;
    }
    List<Packet<? super ClientGamePacketListener>> out = new ArrayList<>();
    out.add(packet);
    HitboxFixPlugin.PLAYER_REGISTRY.forEachFake(realId, null, (fakeId, _, _)
            -> out.add(new ClientboundMoveEntityPacket.Pos(fakeId, packet.getPositionDelta(), packet.isOnGround())));
    return new ClientboundBundlePacket(out);
  }

  public static ClientboundBundlePacket match(ClientboundEntityPositionSyncPacket packet) {
    List<Packet<? super ClientGamePacketListener>> out = new ArrayList<>();
    out.add(packet);
    HitboxFixPlugin.PLAYER_REGISTRY.forEachFake(packet.id(), null, (fakeId, _, template) -> {
      out.add(new ClientboundEntityPositionSyncPacket(fakeId, offsetPath(packet.position(), template.offset()),
              packet.yRot(), packet.xRot(), packet.yHeadRot(), packet.onGround()));
    });
    return new ClientboundBundlePacket(out);
  }

  public static void broadcast(Entity entity, Packet<? super ClientGamePacketListener> packet) {
    for (ServerPlayerConnection connection : ((CraftEntity) entity).getHandle().moonrise$getTrackedEntity().seenBy) {
      if (HitboxFixPlugin.PLAYER_REGISTRY.shouldRun(connection.getPlayer().getBukkitEntity())) {
        connection.send(packet);
      }
    }
  }

  public static void replaceBroadcast(Entity entity, Packet<? super ClientGamePacketListener> packet,
                                      Packet<? super ClientGamePacketListener> newPacket) {
    for (ServerPlayerConnection connection : ((CraftEntity) entity).getHandle().moonrise$getTrackedEntity().seenBy) {
      if (HitboxFixPlugin.PLAYER_REGISTRY.shouldRun(connection.getPlayer().getBukkitEntity())) {
        connection.send(newPacket);
      } else {
        connection.send(packet);
      }
    }
  }

  private static PositionPath offsetPath(PositionPath source, Vec3 offset) {
    return switch (source) {
      case PositionPath.Linear _ -> PositionPath.of(source.endPosition().add(offset));
      case PositionPath.Stepped s -> PositionPath.stepped(s.steps().stream()
              .map(x -> x.addDelta(offset)).toList(), s.startImmediately());
    };
  }
}
