package com.playkig.hitboxfix;

import com.google.common.base.Preconditions;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class FakePlayerRegistry {
  private final ProtocolVersion minVersion;
  private final List<FakePlayerTemplate> templates;
  private final int idMultiplier;
  private final int idMask;

  FakePlayerRegistry(ConfigurationSection config) {
    this.minVersion = ProtocolVersion.getClosest(config.getString("min-version"));
    Preconditions.checkNotNull(this.minVersion, "version not found");
    Preconditions.checkArgument(this.minVersion.newerThanOrEqualTo(ProtocolVersion.v1_19_4),
            "version must be at least 1.19.4");
    this.idMultiplier = config.getInt("fake-id.multiplier");
    this.idMask = 1 << config.getInt("fake-id.bit");
    List<ConfigurationSection> offsets = YamlUtils.getConfigList(config, "player-templates");
    this.templates = new ArrayList<>();
    for (int i = 0; i < offsets.size(); i++) {
      this.templates.add(new FakePlayerTemplate(i, offsets.get(i)));
    }
    Preconditions.checkState(this.templates.size() < 15, "only up to 14 templates are supported");
  }

  public boolean shouldRun(Player player) {
    return Via.getAPI().getPlayerProtocolVersion(player.getUniqueId()).newerThanOrEqualTo(this.minVersion);
  }

  public boolean isFakePlayer(int playerId) {
    return (playerId & idMask) != 0;
  }

  public void forEachFake(int realPlayerId, UUID realPlayerUuid, FakeEntityConsumer callback) {
    int base = baseIdForFake(realPlayerId);
    long msb = realPlayerUuid != null ? realPlayerUuid.getMostSignificantBits() : 0;
    long lsb = realPlayerUuid != null ? realPlayerUuid.getLeastSignificantBits() : 0;
    for (FakePlayerTemplate template : templates) {
      // same uuid as real player, with version field changed
      UUID uuid = null;
      if (realPlayerUuid != null) {
        int version = template.id();
        if (version == realPlayerUuid.version()) {
          version = 0xf;
        }
        uuid = new UUID((msb & ~(0xf << 12)) | ((long) version << 12), lsb);
      }
      callback.accept(base + template.id(), uuid, template);
    }
  }

  public int baseIdForFake(int realPlayerId) {
    return (realPlayerId * idMultiplier) | idMask;
  }

  public int fakeToReal(int fakePlayerId) {
    int multiplied = fakePlayerId & ~idMask;
    return multiplied / idMultiplier;
  }
}
