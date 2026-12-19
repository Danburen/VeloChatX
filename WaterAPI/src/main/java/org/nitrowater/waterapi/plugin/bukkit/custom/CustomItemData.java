package org.nitrowater.waterapi.plugin.bukkit.custom;

import org.bukkit.Material;
import org.nitrowater.waterapi.domain.shared.common.RarityLevel;
import org.nitrowater.waterapi.common.ChatColor;

import java.util.List;

public interface CustomItemData extends CustomData {
    RarityLevel getDefaultRarityLevel();
    List<String> getDefaultDescription();
    ChatColor getDefaultNameColor();
    Material getDefaultMaterial();

    RarityLevel getRarityLevel();
    default public List<String> getDescription(){ return List.of(""); }
    ChatColor getNameColor();
    Material getMaterial();
}
