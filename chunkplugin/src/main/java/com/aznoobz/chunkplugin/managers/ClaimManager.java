package com.aznoobz.chunkplugin.managers;

import com.aznoobz.chunkplugin.ChunkPlugin;
import com.aznoobz.chunkplugin.models.ClaimedChunk;
import org.bukkit.Chunk;
import org.bukkit.entity.Player;

import java.util.*;

public class ClaimManager {

    private final ChunkPlugin plugin;
    // key = "world:chunkX:chunkZ"
    private final Map<String, ClaimedChunk> claimsByLocation = new HashMap<>();
    // key = ownerUUID
    private final Map<UUID, List<ClaimedChunk>> claimsByPlayer = new HashMap<>();

    public ClaimManager(ChunkPlugin plugin) {
        this.plugin = plugin;
    }

    public void loadAll() {
        List<ClaimedChunk> all = plugin.getDatabaseManager().loadAllClaims();
        for (ClaimedChunk cc : all) {
            claimsByLocation.put(cc.getKey(), cc);
            claimsByPlayer.computeIfAbsent(cc.getOwnerUUID(), k -> new ArrayList<>()).add(cc);
        }
        plugin.getLogger().info("Loaded " + all.size() + " claimed chunks.");
    }

    public ClaimedChunk getClaim(Chunk chunk) {
        return claimsByLocation.get(ClaimedChunk.makeKey(chunk.getWorld().getName(), chunk.getX(), chunk.getZ()));
    }

    public List<ClaimedChunk> getPlayerClaims(UUID uuid) {
        return claimsByPlayer.getOrDefault(uuid, new ArrayList<>());
    }

    public int getPlayerClaimCount(UUID uuid) {
        return getPlayerClaims(uuid).size();
    }

    public int getLimit(Player player) {
        if (player.hasPermission("chunkplugin.chunks.member")) {
            return plugin.getConfig().getInt("limits.member", 24);
        }
        return plugin.getConfig().getInt("limits.default", 12);
    }

    public ClaimResult claim(Player player, Chunk chunk) {
        String key = ClaimedChunk.makeKey(chunk.getWorld().getName(), chunk.getX(), chunk.getZ());

        if (claimsByLocation.containsKey(key)) {
            ClaimedChunk existing = claimsByLocation.get(key);
            if (existing.isOwner(player.getUniqueId())) {
                return ClaimResult.ALREADY_YOURS;
            }
            return ClaimResult.CLAIMED_OTHER;
        }

        if (getPlayerClaimCount(player.getUniqueId()) >= getLimit(player)) {
            return ClaimResult.LIMIT_REACHED;
        }

        int id = plugin.getDatabaseManager().insertClaim(
                player.getUniqueId(), player.getName(),
                chunk.getWorld().getName(), chunk.getX(), chunk.getZ()
        );

        if (id == -1) return ClaimResult.DB_ERROR;

        ClaimedChunk cc = new ClaimedChunk(id, player.getUniqueId(), player.getName(),
                chunk.getWorld().getName(), chunk.getX(), chunk.getZ());
        claimsByLocation.put(key, cc);
        claimsByPlayer.computeIfAbsent(player.getUniqueId(), k -> new ArrayList<>()).add(cc);

        return ClaimResult.SUCCESS;
    }

    public UnclaimResult unclaim(Player player, Chunk chunk) {
        ClaimedChunk cc = getClaim(chunk);
        if (cc == null) return UnclaimResult.NOT_CLAIMED;
        if (!cc.isOwner(player.getUniqueId())) return UnclaimResult.NOT_OWNER;

        removeClaim(cc);
        return UnclaimResult.SUCCESS;
    }

    public int unclaimAll(UUID uuid) {
        List<ClaimedChunk> claims = new ArrayList<>(getPlayerClaims(uuid));
        if (claims.isEmpty()) return 0;

        plugin.getDatabaseManager().deleteAllClaimsForPlayer(uuid);
        for (ClaimedChunk cc : claims) {
            claimsByLocation.remove(cc.getKey());
        }
        claimsByPlayer.remove(uuid);
        return claims.size();
    }

    public TrustResult trust(Player owner, Chunk chunk, Player target) {
        ClaimedChunk cc = getClaim(chunk);
        if (cc == null) return TrustResult.NOT_CLAIMED;
        if (!cc.isOwner(owner.getUniqueId())) return TrustResult.NOT_OWNER;
        if (cc.isTrusted(target.getUniqueId())) return TrustResult.ALREADY_TRUSTED;

        cc.addTrusted(target.getUniqueId());
        plugin.getDatabaseManager().insertTrusted(cc.getId(), target.getUniqueId(), target.getName());
        return TrustResult.SUCCESS;
    }

    public TrustResult untrust(Player owner, Chunk chunk, Player target) {
        ClaimedChunk cc = getClaim(chunk);
        if (cc == null) return TrustResult.NOT_CLAIMED;
        if (!cc.isOwner(owner.getUniqueId())) return TrustResult.NOT_OWNER;
        if (!cc.isTrusted(target.getUniqueId())) return TrustResult.NOT_TRUSTED;

        cc.removeTrusted(target.getUniqueId());
        plugin.getDatabaseManager().deleteTrusted(cc.getId(), target.getUniqueId());
        return TrustResult.SUCCESS;
    }

    public boolean canBuild(Player player, Chunk chunk) {
        ClaimedChunk cc = getClaim(chunk);
        if (cc == null) return true;
        return cc.isOwner(player.getUniqueId()) || cc.isTrusted(player.getUniqueId());
    }

    private void removeClaim(ClaimedChunk cc) {
        plugin.getDatabaseManager().deleteClaim(cc.getId());
        claimsByLocation.remove(cc.getKey());
        List<ClaimedChunk> playerList = claimsByPlayer.get(cc.getOwnerUUID());
        if (playerList != null) {
            playerList.remove(cc);
            if (playerList.isEmpty()) claimsByPlayer.remove(cc.getOwnerUUID());
        }
    }

    public enum ClaimResult { SUCCESS, ALREADY_YOURS, CLAIMED_OTHER, LIMIT_REACHED, DB_ERROR }
    public enum UnclaimResult { SUCCESS, NOT_CLAIMED, NOT_OWNER }
    public enum TrustResult { SUCCESS, NOT_CLAIMED, NOT_OWNER, ALREADY_TRUSTED, NOT_TRUSTED }
}
