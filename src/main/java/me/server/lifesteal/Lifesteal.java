package me.server.lifesteal;

import io.papermc.paper.ban.BanListType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Date;

public class Lifesteal extends JavaPlugin implements Listener {
    private NamespacedKey heartsKey, itemKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        heartsKey = new NamespacedKey(this, "hearts");
        itemKey = new NamespacedKey(this, "heart_item");
        getServer().getPluginManager().registerEvents(this, this);
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new HeartsPlaceholder(this).register();
        }
    }

    public int getHearts(Player p) {
        return p.getPersistentDataContainer()
                .getOrDefault(heartsKey, PersistentDataType.INTEGER, getConfig().getInt("start-hearts"));
    }

    private void setHearts(Player p, int hearts) {
        hearts = Math.max(1, Math.min(hearts, getConfig().getInt("max-hearts")));
        p.getPersistentDataContainer().set(heartsKey, PersistentDataType.INTEGER, hearts);
        p.getAttribute(Attribute.MAX_HEALTH).setBaseValue(hearts * 2);
        if (p.getHealth() > hearts * 2) p.setHealth(hearts * 2);
    }

    private ItemStack heartItem(int amount) {
        ItemStack item = new ItemStack(Material.NETHER_STAR, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Heart", NamedTextColor.RED));
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    private boolean isHeart(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(itemKey);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        setHearts(e.getPlayer(), getHearts(e.getPlayer()));
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Player killer = victim.getKiller();
        if (killer == victim) killer = null;
        if (killer == null && !getConfig().getBoolean("lose-heart-on-natural-death")) return;

        if (killer != null) {
            if (getHearts(killer) < getConfig().getInt("max-hearts")) {
                setHearts(killer, getHearts(killer) + 1);
            } else {
                victim.getWorld().dropItemNaturally(victim.getLocation(), heartItem(1));
            }
        }

        if (getHearts(victim) > 1) {
            setHearts(victim, getHearts(victim) - 1);
        } else {
            eliminate(victim);
        }
    }

    private void eliminate(Player p) {
        // saved now so they already have the right hearts if revived
        setHearts(p, getConfig().getInt("revive-hearts"));
        Bukkit.getScheduler().runTask(this, () -> {
            Bukkit.getBanList(BanListType.PROFILE)
                    .addBan(p.getPlayerProfile(), "You ran out of hearts!", (Date) null, "Lifesteal");
            p.kick(Component.text("You ran out of hearts!", NamedTextColor.RED));
            Bukkit.broadcast(Component.text(p.getName() + " has been eliminated!", NamedTextColor.RED));
        });
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (!isHeart(e.getItem())) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (getHearts(p) >= getConfig().getInt("max-hearts")) {
            p.sendMessage(Component.text("You are already at max hearts.", NamedTextColor.RED));
            return;
        }
        e.getItem().setAmount(e.getItem().getAmount() - 1);
        setHearts(p, getHearts(p) + 1);
    }

    @EventHandler
    public void onCraft(PrepareItemCraftEvent e) {
        for (ItemStack item : e.getInventory().getMatrix()) {
            if (isHeart(item)) e.getInventory().setResult(null);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        try {
            if (cmd.getName().equals("withdraw")) {
                if (!(sender instanceof Player p)) return true;
                int amount = args.length > 0 ? Integer.parseInt(args[0]) : 1;
                if (amount < 1 || amount >= getHearts(p)) {
                    p.sendMessage(Component.text("You can't withdraw that many.", NamedTextColor.RED));
                    return true;
                }
                setHearts(p, getHearts(p) - amount);
                p.getInventory().addItem(heartItem(amount)).values()
                        .forEach(left -> p.getWorld().dropItemNaturally(p.getLocation(), left));
                return true;
            }
            if (args.length == 3 && args[0].equalsIgnoreCase("set")) {
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) sender.sendMessage("That player isn't online.");
                else {
                    setHearts(target, Integer.parseInt(args[2]));
                    sender.sendMessage(target.getName() + " now has " + getHearts(target) + " hearts.");
                }
                return true;
            }
            if (args.length == 2 && args[0].equalsIgnoreCase("revive")) {
                Bukkit.getBanList(BanListType.PROFILE)
                        .pardon(Bukkit.getOfflinePlayer(args[1]).getPlayerProfile());
                sender.sendMessage("Revived " + args[1]);
                return true;
            }
        } catch (NumberFormatException ex) {
            sender.sendMessage("That isn't a number.");
            return true;
        }
        return false;
    }
}
