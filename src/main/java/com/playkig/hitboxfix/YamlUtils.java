package com.playkig.hitboxfix;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.MemoryConfiguration;

import java.util.List;
import java.util.Map;

public class YamlUtils {
  public static List<ConfigurationSection> getConfigList(ConfigurationSection parent, String key) {
    List<Map<?, ?>> raw = parent.getMapList(key);
    return raw.stream().map(map -> {
      TempSection section = new TempSection();
      section.convertMapsToSections(map, section);
      return (ConfigurationSection) section;
    }).toList();
  }

  private static class TempSection extends MemoryConfiguration {
    // from YamlConfiguration
    private void convertMapsToSections(Map<?, ?> input, ConfigurationSection section) {
      for (Map.Entry<?, ?> item : input.entrySet()) {
        String key = item.getKey().toString();
        Object value = item.getValue();
        if (value instanceof Map<?, ?>) {
          this.convertMapsToSections((Map<?, ?>) value, section.createSection(key));
        } else {
          section.set(key, value);
        }
      }
    }
  }
}
