package com.playkig.hitboxfix;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public class HitboxFixPlugin extends JavaPlugin {
  public static FakePlayerRegistry PLAYER_REGISTRY;
  public static HitboxFixPlugin INSTANCE;

  @Override
  public void onEnable() {
    INSTANCE = this;

    getConfig().options().copyHeader(true);
    getConfig().options().copyDefaults(true);
    saveConfig();

    PLAYER_REGISTRY = new FakePlayerRegistry(getConfig());
    Bukkit.getPluginManager().registerEvents(new FakePlayerListener(), this);
  }
}
