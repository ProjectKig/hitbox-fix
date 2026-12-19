package com.playkig.hitboxfix;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketEvent;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.GameProfile;
import com.viaversion.viaversion.api.minecraft.entitydata.EntityData;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.version.Types1_19_4;
import com.viaversion.viaversion.libs.fastutil.ints.IntArrayList;
import com.viaversion.viaversion.libs.fastutil.ints.IntList;
import com.viaversion.viaversion.protocols.v1_19_3to1_19_4.packet.ClientboundPackets1_19_4;
import com.viaversion.viaversion.protocols.v1_19_4to1_20.Protocol1_19_4To1_20;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.UUID;

public class FakePlayerPackets extends PacketAdapter {
  public FakePlayerPackets(Plugin plugin) {
    super(plugin, PacketType.Play.Server.NAMED_ENTITY_SPAWN, PacketType.Play.Server.ENTITY_DESTROY,
            PacketType.Play.Server.REL_ENTITY_MOVE, PacketType.Play.Server.REL_ENTITY_MOVE_LOOK,
            PacketType.Play.Server.ENTITY_TELEPORT, PacketType.Play.Client.USE_ENTITY);
  }

  private void onPlayerSpawn(PacketEvent event, int entityId, UUID uuid, UserConnection connection) {
    List<UUID> toRemove = new ArrayList<>();
    BitSet profileActions = new BitSet(6);
    profileActions.set(0);
    profileActions.set(3);
    List<EntityData> entityData = List.of(
            new EntityData(0, Types1_19_4.ENTITY_DATA_TYPES.byteType, (byte) 0x20), // invisible
            new EntityData(4, Types1_19_4.ENTITY_DATA_TYPES.booleanType, true) // silent
    );
    double posX = event.getPacket().getIntegers().read(1) / 32D;
    double posY = event.getPacket().getIntegers().read(2) / 32D;
    double posZ = event.getPacket().getIntegers().read(3) / 32D;

    List<PacketWrapper> packets = new ArrayList<>();
    HitboxFixPlugin.PLAYER_REGISTRY.forEachFake(entityId, uuid, (fakeId, fakeUuid, template) -> {
      toRemove.add(fakeUuid);

      PacketWrapper playerInfoAdd = PacketWrapper.create(ClientboundPackets1_19_4.PLAYER_INFO_UPDATE, connection);
      playerInfoAdd.write(Types.PROFILE_ACTIONS_ENUM1_19_3, profileActions);
      playerInfoAdd.write(Types.VAR_INT, 1);
      playerInfoAdd.write(Types.UUID, fakeUuid);
      // action 1 - add player
      playerInfoAdd.write(Types.STRING, "");
      playerInfoAdd.write(Types.PROFILE_PROPERTY_ARRAY, new GameProfile.Property[0]);
      // action 2 - set unlisted
      playerInfoAdd.write(Types.BOOLEAN, false);
      packets.add(playerInfoAdd);

      PacketWrapper spawnPlayer = PacketWrapper.create(ClientboundPackets1_19_4.ADD_PLAYER, connection);
      spawnPlayer.write(Types.VAR_INT, fakeId);
      spawnPlayer.write(Types.UUID, fakeUuid);
      spawnPlayer.write(Types.DOUBLE, posX + template.dx());
      spawnPlayer.write(Types.DOUBLE, posY + template.dy());
      spawnPlayer.write(Types.DOUBLE, posZ + template.dz());
      spawnPlayer.write(Types.BYTE, (byte) 0);
      spawnPlayer.write(Types.BYTE, (byte) 0);
      packets.add(spawnPlayer);

      // Set invisible
      PacketWrapper setEntityData = PacketWrapper.create(ClientboundPackets1_19_4.SET_ENTITY_DATA, connection);
      setEntityData.write(Types.VAR_INT, fakeId);
      setEntityData.write(Types.ENTITY_DATA_LIST1_12, entityData);
      packets.add(setEntityData);

      if (template.scale() != 1.0) {
        // Scale attribute
        PacketWrapper attributes = PacketWrapper.create(ClientboundPackets1_19_4.UPDATE_ATTRIBUTES, connection);
        attributes.write(Types.VAR_INT, fakeId);
        attributes.write(Types.VAR_INT, 1);
        attributes.write(Types.STRING, "generic.scale");
        attributes.write(Types.DOUBLE, template.scale());
        attributes.write(Types.VAR_INT, 0);
        packets.add(attributes);
      }
    });

    PacketWrapper playerInfoRemove = PacketWrapper.create(ClientboundPackets1_19_4.PLAYER_INFO_REMOVE, connection);
    playerInfoRemove.write(Types.UUID_ARRAY, toRemove.toArray(new UUID[0]));
    packets.add(playerInfoRemove);

    connection.getChannel().eventLoop().execute(() -> {
      if (!connection.isActive() || connection.isPendingDisconnect()) {
        return;
      }
      PacketWrapper.create(ClientboundPackets1_19_4.BUNDLE_DELIMITER, connection).send(Protocol1_19_4To1_20.class);
      for (PacketWrapper packet : packets) {
        packet.send(Protocol1_19_4To1_20.class);
      }
      PacketWrapper.create(ClientboundPackets1_19_4.BUNDLE_DELIMITER, connection).send(Protocol1_19_4To1_20.class);
    });
  }

  private void onMobSpawn() {

  }

  @Override
  public void onPacketSending(PacketEvent event) {
    if (!HitboxFixPlugin.PLAYER_REGISTRY.shouldRun(event.getPlayer())) {
      return;
    }
    PacketType packetType = event.getPacketType();

    if (packetType == PacketType.Play.Server.ENTITY_DESTROY) {
      // Despawn the fake players when the real player is despawned.
      int[] ids = event.getPacket().getIntegerArrays().read(0);
      IntList newIds = null;
      for (int id : ids) {
        Entity entity = event.getPlayer().getWorld().getEntityById(id);
        if (entity instanceof Player) {
          if (newIds == null) {
            newIds = new IntArrayList();
            newIds.addElements(0, ids);
          }
          IntList finalNewIds = newIds;
          HitboxFixPlugin.PLAYER_REGISTRY.forEachFake(id, null,
                  (fakeId, $, $$) -> finalNewIds.add(fakeId));
        }
      }
      if (newIds != null) {
        event.setPacket(event.getPacket().deepClone());
        event.getPacket().getIntegerArrays().write(0, newIds.toIntArray());
      }
      return;
    }

    int entityId = event.getPacket().getIntegers().read(0);
    Entity entity = event.getPlayer().getWorld().getEntityById(entityId);
    UserConnection conn = Via.getManager().getConnectionManager().getServerConnection(event.getPlayer().getUniqueId());
    if (conn == null || !conn.isActive() || conn.isPendingDisconnect()) {
      return;
    }
    if (packetType == PacketType.Play.Server.NAMED_ENTITY_SPAWN) {
      UUID uuid = event.getPacket().getUUIDs().read(0);
      onPlayerSpawn(event, entityId, uuid, conn);
      return;
    }
    if (!(entity instanceof Player)) {
      return;
    }
    double posX, posY, posZ;
    if (packetType == PacketType.Play.Server.ENTITY_TELEPORT) {
      posX = event.getPacket().getIntegers().read(1) / 32D;
      posY = event.getPacket().getIntegers().read(2) / 32D;
      posZ = event.getPacket().getIntegers().read(3) / 32D;
    } else {
      posX = event.getPacket().getBytes().read(0);
      posY = event.getPacket().getBytes().read(1);
      posZ = event.getPacket().getBytes().read(2);
    }
    boolean onGround = event.getPacket().getBooleans().read(0);
    conn.getChannel().eventLoop().execute(() -> {
      if (!conn.isActive() || conn.isPendingDisconnect()) {
        return;
      }
      PacketWrapper.create(ClientboundPackets1_19_4.BUNDLE_DELIMITER, conn).send(Protocol1_19_4To1_20.class);
      HitboxFixPlugin.PLAYER_REGISTRY.forEachFake(entityId, null, (fakeId, fakeUuid, template) -> {
        // For teleport, change both id and coordinates
        if (packetType == PacketType.Play.Server.ENTITY_TELEPORT) {
          // We need a higher precision packet here
          PacketWrapper teleport = PacketWrapper.create(ClientboundPackets1_19_4.TELEPORT_ENTITY, conn);
          teleport.write(Types.VAR_INT, fakeId);
          teleport.write(Types.DOUBLE, posX + template.dx());
          teleport.write(Types.DOUBLE, posY + template.dy());
          teleport.write(Types.DOUBLE, posZ + template.dz());
          teleport.write(Types.BYTE, (byte) 0);
          teleport.write(Types.BYTE, (byte) 0);
          teleport.write(Types.BOOLEAN, onGround);
          teleport.send(Protocol1_19_4To1_20.class);
        } else {
          // For relative move, use the same values and just change the entity id
          PacketWrapper relMove = PacketWrapper.create(ClientboundPackets1_19_4.MOVE_ENTITY_POS, conn);
          relMove.write(Types.VAR_INT, fakeId);
          relMove.write(Types.SHORT, (short) (posX * 128));
          relMove.write(Types.SHORT, (short) (posY * 128));
          relMove.write(Types.SHORT, (short) (posZ * 128));
          relMove.write(Types.BOOLEAN, onGround);
          relMove.send(Protocol1_19_4To1_20.class);
        }
      });
      PacketWrapper.create(ClientboundPackets1_19_4.BUNDLE_DELIMITER, conn).send(Protocol1_19_4To1_20.class);
    });

  }

  @Override
  public void onPacketReceiving(PacketEvent event) {
    if (!HitboxFixPlugin.PLAYER_REGISTRY.shouldRun(event.getPlayer())
            || event.getPacketType() != PacketType.Play.Client.USE_ENTITY) {
      return;
    }
    int entityId = event.getPacket().getIntegers().read(0);
    if (HitboxFixPlugin.PLAYER_REGISTRY.isFakePlayer(entityId)) {
      // Replace fake entity ID with real player ID
      int realId = HitboxFixPlugin.PLAYER_REGISTRY.fakeToReal(entityId);
      event.getPacket().getIntegers().write(0, realId);
    }
  }
}
