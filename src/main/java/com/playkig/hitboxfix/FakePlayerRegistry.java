package com.playkig.hitboxfix;

import com.google.common.base.Preconditions;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class FakePlayerRegistry {
  private final List<FakePlayerTemplate> templates;
  private final int idMultiplier;
  private final int idMask;

  FakePlayerRegistry(ConfigurationSection config) {
    this.idMultiplier = config.getInt("id-multiplier");
    this.idMask = 1 << config.getInt("id-bit");
    List<ConfigurationSection> offsets = YamlUtils.getConfigList(config, "player-templates");
    this.templates = new ArrayList<>();
    for (int i = 0; i < offsets.size(); i++) {
      this.templates.add(new FakePlayerTemplate(i, offsets.get(i)));
    }
    Preconditions.checkState(this.templates.size() < 15, "only up to 14 templates are supported");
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
