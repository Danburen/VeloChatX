package org.nitrowater.waterapi.plugin.bukkit.custom;

import org.bukkit.NamespacedKey;
import org.nitrowater.waterapi.domain.shared.common.RarityLevel;
import org.nitrowater.waterapi.common.ChatColor;
import org.nitrowater.waterapi.utils.Colors;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public abstract class CustomBasicData implements CustomData{
    private final NamespacedKey namespacedKey;
    private final Map<String,Object> data = new HashMap<>();
    protected List<String> Description;
    protected String name;
    protected ChatColor nameColor;
    protected RarityLevel rarity;
    protected String rarityDisplay;
    public CustomBasicData(NamespacedKey key){
        this.namespacedKey = key;
    }

    @Override
    public String getName() {
        return name == null ? getDefaultName():name;
    }

    @Override
    public String getRarityDisplay(){
        return this.getRarityLevel() == null ? RarityLevel.NORMAL.getKey() : this.getRarityLevel().getKey();
    }

    @Override
    public ChatColor getNameColor() {
        return nameColor == null ? getDefaultNameColor():nameColor;
    }

    @Override
    public List<String> getDescription(){
        return Description == null ? List.of("") : Description;
    }

    @Override
    public NamespacedKey getKey(){
        return namespacedKey;
    }

    @Override
    public ChatColor getDefaultNameColor() {
        return this.getRarityLevel() == null ? RarityLevel.NORMAL.getColor() : this.getRarityLevel().getColor();
    }
    @Override
    public RarityLevel getRarityLevel(){
        return rarity == null ? getDefaultRarityLevel() : rarity;
    }

    @Override
    public Map<String,Object> getData(){
        return data;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getDataInfo(String key, T defaultValue){
        try {
            return (T) data.get(key);
        } catch (ClassCastException e){
            return defaultValue;
        }
    }

    @Override
    public Map<String,Object> putData(Map<String,Object> data){
        this.data.putAll(data);
        return data;
    }

    @Override
    public <T> T putData(String key,T data){
        this.data.put(key,data);
        return data;
    }

    @Override
    public String getDisplayName(){
        return Colors.coloredText(this.getName(),getNameColor());
    }
    /**
     * Initial Each data from elsewhere
     * Supper <b> Must pe placed </b> at the last row of override
     */
    public abstract void InitData();
}
