package com.aznoobz.chunkplugin.commands;

import com.aznoobz.chunkplugin.ChunkPlugin;
import com.aznoobz.chunkplugin.managers.ClaimManager.*;
import com.aznoobz.chunkplugin.models.ClaimedChunk;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public class ChunkCommand implements CommandExecutor {

    private final ChunkPlugin plugin;

    public ChunkCommand(ChunkPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }

        if (args.length == 0) {
            player.sendMessage(plugin.msg("usage"));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "claim" -> handleClaim(player);
            case "unclaim" -> {
                if (args.length > 1 && args[1].equalsIgnoreCase("all")) {
                    handleUnclaimAll(player);
                } else {
                    handleUnclaim(player);
                }
            }
            case "trust" -> {
                if (args.length < 2) { player.sendMessage(plugin.msg("usage")); return true; }
                handleTrust(player, args[1]);
            }
            case "untrust" -> {
                if (args.length < 2) { player.sendMessage(plugin.msg("usage")); return true; }
                handleUntrust(player, args[1]);
            }
            case "info" -> handleInfo(player);
            case "admin" -> {
                if (!player.hasPermission("chunkplugin.admin")) {
                    player.sendMessage(plugin.msg("no-permission"));
                    return true;
                }
                if (args.length < 3 || !args[1].equalsIgnoreCase("unclaim")) {
                    player.sendMessage(plugin.msg("usage"));
                    return true;
                }
                handleAdminUnclaim(player, args[2]);
            }
            default -> player.sendMessage(plugin.msg("usage"));
        }

        return true;
    }

    private void handleClaim(Player player) {
        if (!player.hasPermission("chunkplugin.claim")) {
            player.sendMessage(plugin.msg("no-permission"));
            return;
        }
        Chunk chunk = player.getLocation().getChunk();
        ClaimResult result = plugin.getClaimManager().claim(player, chunk);
        switch (result) {
            case SUCCESS -> player.sendMessage(plugin.msg("claimed"));
            case ALREADY_YOURS -> player.sendMessage(plugin.msg("already-claimed-self"));
            case CLAIMED_OTHER -> {
                ClaimedChunk cc = plugin.getClaimManager().getClaim(chunk);
                player.sendMessage(plugin.msg("already-claimed-other",
                        "%player%", cc != null ? cc.getOwnerName() : "someone"));
            }
            case LIMIT_REACHED -> player.sendMessage(plugin.msg("limit-reached"));
            case DB_ERROR -> player.sendMessage(plugin.msg("no-permission"));
        }
    }

    private void handleUnclaim(Player player) {
        Chunk chunk = player.getLocation().getChunk();
        UnclaimResult result = plugin.getClaimManager().unclaim(player, chunk);
        switch (result) {
            case SUCCESS -> player.sendMessage(plugin.msg("unclaimed"));
            case NOT_CLAIMED -> player.sendMessage(plugin.msg("not-claimed"));
            case NOT_OWNER -> player.sendMessage(plugin.msg("not-owner"));
        }
    }

    private void handleUnclaimAll(Player player) {
        int count = plugin.getClaimManager().unclaimAll(player.getUniqueId());
        if (count == 0) {
            player.sendMessage(plugin.msg("not-claimed"));
        } else {
            player.sendMessage(plugin.msg("unclaim-all"));
        }
    }

    private void handleTrust(Player player, String targetName) {
        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            player.sendMessage(plugin.msg("player-not-found"));
            return;
        }
        Chunk chunk = player.getLocation().getChunk();
        TrustResult result = plugin.getClaimManager().trust(player, chunk, target);
        switch (result) {
            case SUCCESS -> player.sendMessage(plugin.msg("trusted", "%player%", target.getName()));
            case NOT_CLAIMED -> player.sendMessage(plugin.msg("not-claimed"));
            case NOT_OWNER -> player.sendMessage(plugin.msg("not-owner"));
            case ALREADY_TRUSTED -> player.sendMessage(plugin.msg("already-trusted", "%player%", target.getName()));
            default -> {}
        }
    }

    private void handleUntrust(Player player, String targetName) {
        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            player.sendMessage(plugin.msg("player-not-found"));
            return;
        }
        Chunk chunk = player.getLocation().getChunk();
        TrustResult result = plugin.getClaimManager().untrust(player, chunk, target);
        switch (result) {
            case SUCCESS -> player.sendMessage(plugin.msg("untrusted", "%player%", target.getName()));
            case NOT_CLAIMED -> player.sendMessage(plugin.msg("not-claimed"));
            case NOT_OWNER -> player.sendMessage(plugin.msg("not-owner"));
            case NOT_TRUSTED -> player.sendMessage(plugin.msg("not-trusted", "%player%", target.getName()));
            default -> {}
        }
    }

    private void handleInfo(Player player) {
        Chunk chunk = player.getLocation().getChunk();
        ClaimedChunk cc = plugin.getClaimManager().getClaim(chunk);
        if (cc == null) {
            player.sendMessage(plugin.msg("chunk-info-unclaimed"));
            return;
        }
        player.sendMessage(plugin.msg("chunk-info-owner", "%player%", cc.getOwnerName()));

        Set<UUID> trusted = cc.getTrusted();
        if (trusted.isEmpty()) {
            player.sendMessage(plugin.msg("chunk-info-none"));
        } else {
            String names = trusted.stream()
                    .map(uuid -> {
                        Player p = Bukkit.getPlayer(uuid);
                        return p != null ? p.getName() : uuid.toString().substring(0, 8);
                    })
                    .collect(Collectors.joining(", "));
            player.sendMessage(plugin.msg("chunk-info-trusted", "%players%", names));
        }
    }

    private void handleAdminUnclaim(Player admin, String targetName) {
        Player target = Bukkit.getPlayerExact(targetName);
        UUID targetUUID = null;
        String displayName = targetName;

        if (target != null) {
            targetUUID = target.getUniqueId();
            displayName = target.getName();
        } else {
            @SuppressWarnings("deprecation")
            var offlinePlayer = Bukkit.getOfflinePlayer(targetName);
            if (offlinePlayer.hasPlayedBefore()) {
                targetUUID = offlinePlayer.getUniqueId();
                displayName = offlinePlayer.getName() != null ? offlinePlayer.getName() : targetName;
            }
        }

        if (targetUUID == null) {
            admin.sendMessage(plugin.msg("player-not-found"));
            return;
        }

        int count = plugin.getClaimManager().unclaimAll(targetUUID);
        if (count == 0) {
            admin.sendMessage(plugin.msg("admin-player-none", "%player%", displayName));
        } else {
            admin.sendMessage(plugin.msg("admin-unclaimed", "%player%", displayName));
        }
    }
}