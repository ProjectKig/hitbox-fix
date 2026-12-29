package com.playkig.hitboxfix;

import net.minecraft.world.phys.Vec3;
import org.bukkit.configuration.ConfigurationSection;

public class FakePlayerTemplate {
  private final int id;
  private final Vec3 offset;
  private final double scale;

  public FakePlayerTemplate(int id, ConfigurationSection config) {
    this.id = id;
    double dx = config.getDouble("x");
    double dy = config.getDouble("y");
    double dz = config.getDouble("z");
    this.offset = new Vec3(dx, dy, dz);
    this.scale = config.getDouble("scale");
  }

  public int id() {
    return id;
  }

  public Vec3 offset() {
    return offset;
  }

  public double scale() {
    return scale;
  }
}
