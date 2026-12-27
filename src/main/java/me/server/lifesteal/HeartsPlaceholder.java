package me.server.lifesteal;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;

public class HeartsPlaceholder extends PlaceholderExpansion {
    private final Lifesteal plugin;

    public HeartsPlaceholder(Lifesteal plugin) { this.plugin = plugin; }

    @Override public String getIdentifier() { return "lifesteal"; }
    @Override public String getAuthor() { return "server"; }
    @Override public String getVersion() { return "1.0"; }
    @Override public boolean persist() { return true; }

    @Override
    public String onPlaceholderRequest(Player p, String id) {
        if (p == null) return "";
        if (id.equals("hearts")) return String.valueOf(plugin.getHearts(p));
        if (id.equals("max_hearts")) return String.valueOf(plugin.getConfig().getInt("max-hearts"));
        return null;
    }
}
