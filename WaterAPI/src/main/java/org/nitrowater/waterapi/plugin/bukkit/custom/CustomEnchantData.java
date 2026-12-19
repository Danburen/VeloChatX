package org.nitrowater.waterapi.plugin.bukkit.custom;

import org.nitrowater.waterapi.domain.shared.common.RarityLevel;
import org.nitrowater.waterapi.common.ChatColor;

import java.util.List;

public interface CustomEnchantData extends CustomData {
    /**
     * Return the min level of enchant
     * @return min level
     */
    int getDefaultMinLevel();
    /**
     * Return the max level of enchant
     * @return max level
     */
    int getDefaultMaxLevel();
    String getDefaultDisplay();
    List<String> getDefaultDescription();
    RarityLevel getDefaultRarityLevel();
    ChatColor getDefaultNameColor();

    RarityLevel getRarityLevel();
    int getMinLevel();
    int getMaxLevel();
    String getDisplay();
    default List<String> getDescription(){
        return List.of("");
    }
    ChatColor getNameColor();
    List<String> getAllowEnchantItems();
}
