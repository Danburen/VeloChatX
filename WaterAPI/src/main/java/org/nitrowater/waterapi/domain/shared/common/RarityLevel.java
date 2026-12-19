package org.nitrowater.waterapi.domain.shared.common;

import lombok.Getter;
import org.nitrowater.waterapi.common.ChatColor;

import java.util.Map;

/**
 * <h3>An enum that representing things value</h3>
 * this contains <b>2 attributes</b>
 * <p>1. the worth</p>
 * <p>2. the {@link String} key</p>
 * @since 1.0.3
 * @author Danburen
 */
@Getter
public enum RarityLevel {
    NORMAL(0,"normal", ChatColor.GRAY),
    ADVANCE(1,"advance", ChatColor.GREEN),
    RARE(2,"rare", ChatColor.AQUA),
    EPIC(3,"epic", ChatColor.DARK_PURPLE),
    LEGEND(4,"legend", ChatColor.GOLD),
    MYTHIC(5,"mythic", ChatColor.RED);
    private final int worth;
    private final String key;
    private final ChatColor color;
    RarityLevel(int worth, String key, ChatColor color) {
        this.worth = worth;
        this.key = key;
        this.color = color;
    }

    public static RarityLevel getRarityLevel(String strRarityLevel){
        strRarityLevel = strRarityLevel.toLowerCase();
        return switch (strRarityLevel){
            case "common","normal" -> RarityLevel.NORMAL;
            case "advance" -> RarityLevel.ADVANCE;
            case "rare" -> RarityLevel.RARE;
            case "epic" -> RarityLevel.EPIC;
            case "legend" -> RarityLevel.LEGEND;
            default -> RarityLevel.NORMAL;
        };
    }
    public static RarityLevel getRarityLevel(int rarityLevel){
        return switch (rarityLevel) {
            case 1 -> RarityLevel.ADVANCE;
            case 2 -> RarityLevel.EPIC;
            case 3 -> RarityLevel.LEGEND;
            case 4 -> RarityLevel.MYTHIC;
            default -> RarityLevel.NORMAL;
        };
    }
    public static Map<String,String> getRarityLevelDisplayMap(){
        return Map.of(
                NORMAL.key,NORMAL.key,
                ADVANCE.key,ADVANCE.key,
                RARE.key,RARE.key,
                EPIC.key,EPIC.key,
                LEGEND.key,LEGEND.key,
                MYTHIC.key,MYTHIC.key
        );
    }
}
