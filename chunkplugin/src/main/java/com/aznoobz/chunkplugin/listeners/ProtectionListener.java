package com.aznoobz.chunkplugin.listeners;

import com.aznoobz.chunkplugin.ChunkPlugin;
import com.aznoobz.chunkplugin.models.ClaimedChunk;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;

public class ProtectionListener implements Listener {

    private final ChunkPlugin plugin;

    public ProtectionListener(ChunkPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean isProtected(Player player, Chunk chunk) {
        if (player.hasPermission("chunkplugin.admin")) return false;
        return !plugin.getClaimManager().canBuild(player, chunk);
    }

    private void deny(Cancellable event, Player player) {
        event.setCancelled(true);
        player.sendMessage(plugin.msg("protected"));
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockBreak(BlockBreakEvent e) {
        if (isProtected(e.getPlayer(), e.getBlock().getChunk())) deny(e, e.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockPlace(BlockPlaceEvent e) {
        if (isProtected(e.getPlayer(), e.getBlock().getChunk())) deny(e, e.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getClickedBlock() == null) return;
        Material mat = e.getClickedBlock().getType();

        boolean isInteractable =
                mat.name().contains("DOOR") ||
                mat.name().contains("GATE") ||
                mat.name().contains("TRAPDOOR") ||
                mat.name().contains("CHEST") ||
                mat.name().contains("BARREL") ||
                mat.name().contains("SHULKER") ||
                mat.name().contains("FURNACE") ||
                mat.name().contains("HOPPER") ||
                mat.name().contains("DROPPER") ||
                mat.name().contains("DISPENSER") ||
                mat.name().contains("ANVIL") ||
                mat.name().contains("ENCHANTING") ||
                mat.name().contains("CRAFTING") ||
                mat == Material.LEVER ||
                mat.name().contains("BUTTON") ||
                mat.name().contains("SIGN");

        if (!isInteractable) return;
        if (isProtected(e.getPlayer(), e.getClickedBlock().getChunk())) deny(e, e.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityAttack(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player player)) return;
        Entity target = e.getEntity();

        Chunk chunk = target.getLocation().getChunk();
        ClaimedChunk cc = plugin.getClaimManager().getClaim(chunk);
        if (cc == null) return;

        if (player.hasPermission("chunkplugin.admin")) return;
        if (cc.isOwner(player.getUniqueId()) || cc.isTrusted(player.getUniqueId())) return;

        e.setCancelled(true);
        player.sendMessage(plugin.msg("protected"));
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onContainerOpen(PlayerInteractEvent e) {
        if (e.getClickedBlock() == null) return;
        Material mat = e.getClickedBlock().getType();

        boolean isContainer =
                mat.name().contains("CHEST") ||
                mat.name().contains("BARREL") ||
                mat.name().contains("SHULKER") ||
                mat.name().contains("FURNACE") ||
                mat.name().contains("HOPPER") ||
                mat.name().contains("DROPPER") ||
                mat.name().contains("DISPENSER");

        if (!isContainer) return;
        if (isProtected(e.getPlayer(), e.getClickedBlock().getChunk())) deny(e, e.getPlayer());
    }
}