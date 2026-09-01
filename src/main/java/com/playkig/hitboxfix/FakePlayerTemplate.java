package com.playkig.hitboxfix;

import org.bukkit.configuration.ConfigurationSection;

public class FakePlayerTemplate {
  private final int id;
  private final double dx;
  private final double dy;
  private final double dz;
  private final double scale;

  public FakePlayerTemplate(int id, ConfigurationSection config) {
    this.id = id;
    this.dx = config.getDouble("x");
    this.dy = config.getDouble("y");
    this.dz = config.getDouble("z");
    this.scale = config.getDouble("scale");
  }

  public int id() {
    return id;
  }

  public double dx() {
    return dx;
  }

  public double dy() {
    return dy;
  }

  public double dz() {
    return dz;
  }

  public double scale() {
    return scale;
  }
}
