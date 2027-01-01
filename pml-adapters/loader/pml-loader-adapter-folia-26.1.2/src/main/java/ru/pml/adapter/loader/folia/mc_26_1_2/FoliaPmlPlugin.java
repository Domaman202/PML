package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/**
 * Bukkit/Folia plugin entrypoint for PML.
 */
public final class FoliaPmlPlugin extends JavaPlugin {

    private final FoliaPmlLoaderAdapter adapter = new FoliaPmlLoaderAdapter();

    @Override
    public void onEnable() {
        try { adapter.onEnable(this); } catch (Exception e) { throw new RuntimeException("PML onEnable failed", e); }
    }

    @Override
    public void onDisable() {
        try { adapter.onDisable(); } catch (Exception e) { throw new RuntimeException("PML onDisable failed", e); }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        return adapter.onCommand(sender, command, label, args);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return adapter.onTabComplete(sender, command, alias, args);
    }
}
