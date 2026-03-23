package com.aznoobz.chunkplugin;

import com.aznoobz.chunkplugin.commands.ChunkCommand;
import com.aznoobz.chunkplugin.database.DatabaseManager;
import com.aznoobz.chunkplugin.listeners.ProtectionListener;
import com.aznoobz.chunkplugin.managers.ClaimManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.plugin.java.JavaPlugin;

public class ChunkPlugin extends JavaPlugin {

    private DatabaseManager databaseManager;
    private ClaimManager claimManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        databaseManager = new DatabaseManager(this);
        try {
            Class.forName("com.aznoobz.chunkplugin.libs.mariadb.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            getLogger().severe("MariaDB driver not found: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (!databaseManager.connect()) {
            getLogger().severe("Could not connect to database. Disabling.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        databaseManager.createTables();

        claimManager = new ClaimManager(this);
        claimManager.loadAll();

        getServer().getPluginManager().registerEvents(new ProtectionListener(this), this);
        getCommand("chunk").setExecutor(new ChunkCommand(this));

        getLogger().info("ChunkPlugin enabled.");
    }

    @Override
    public void onDisable() {
        if (databaseManager != null)
            databaseManager.close();
        getLogger().info("ChunkPlugin disabled.");
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    public ClaimManager getClaimManager() {
        return claimManager;
    }

    public Component msg(String key) {
        return msg(key, new String[0]);
    }

    public Component msg(String key, String... replacements) {
        String prefix = getConfig().getString("messages.prefix", "&8[&6Chunk&8] &r");
        String raw = getConfig().getString("messages." + key, "&cMissing message: " + key);
        String full = prefix + raw;
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            full = full.replace(replacements[i], replacements[i + 1]);
        }
        return LegacyComponentSerializer.legacyAmpersand().deserialize(full);
    }
}