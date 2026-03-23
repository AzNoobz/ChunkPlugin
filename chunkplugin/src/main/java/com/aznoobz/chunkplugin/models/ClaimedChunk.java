package com.aznoobz.chunkplugin.models;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class ClaimedChunk {

    private final int id;
    private final UUID ownerUUID;
    private final String ownerName;
    private final String world;
    private final int chunkX;
    private final int chunkZ;
    private final Set<UUID> trusted;

    public ClaimedChunk(int id, UUID ownerUUID, String ownerName, String world, int chunkX, int chunkZ) {
        this.id = id;
        this.ownerUUID = ownerUUID;
        this.ownerName = ownerName;
        this.world = world;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.trusted = new HashSet<>();
    }

    public int getId() { return id; }
    public UUID getOwnerUUID() { return ownerUUID; }
    public String getOwnerName() { return ownerName; }
    public String getWorld() { return world; }
    public int getChunkX() { return chunkX; }
    public int getChunkZ() { return chunkZ; }
    public Set<UUID> getTrusted() { return trusted; }

    public void addTrusted(UUID uuid) { trusted.add(uuid); }
    public void removeTrusted(UUID uuid) { trusted.remove(uuid); }
    public boolean isTrusted(UUID uuid) { return trusted.contains(uuid); }
    public boolean isOwner(UUID uuid) { return ownerUUID.equals(uuid); }

    public String getKey() {
        return world + ":" + chunkX + ":" + chunkZ;
    }

    public static String makeKey(String world, int chunkX, int chunkZ) {
        return world + ":" + chunkX + ":" + chunkZ;
    }
}
