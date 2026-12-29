package com.playkig.hitboxfix;

import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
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

    ProtocolManager protocolManager = ProtocolLibrary.getProtocolManager();
    protocolManager.addPacketListener(new FakePlayerPackets(this));
  }
}
