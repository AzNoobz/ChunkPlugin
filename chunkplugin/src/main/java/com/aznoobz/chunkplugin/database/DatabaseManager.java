package com.aznoobz.chunkplugin.database;

import com.aznoobz.chunkplugin.ChunkPlugin;
import com.aznoobz.chunkplugin.models.ClaimedChunk;

import java.sql.*;
import java.util.*;

public class DatabaseManager {

    private final ChunkPlugin plugin;
    private Connection connection;

    public DatabaseManager(ChunkPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean connect() {
        String host = plugin.getConfig().getString("database.host");
        int port = plugin.getConfig().getInt("database.port");
        String name = plugin.getConfig().getString("database.name");
        String user = plugin.getConfig().getString("database.user");
        String password = plugin.getConfig().getString("database.password");
        String url = "jdbc:mariadb://" + host + ":" + port + "/" + name + "?autoReconnect=true";
        try {
            connection = DriverManager.getConnection(url, user, password);
            plugin.getLogger().info("Connected to MariaDB.");
            return true;
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to connect to MariaDB: " + e.getMessage());
            return false;
        }
    }

    public void createTables() {
        String claims = "CREATE TABLE IF NOT EXISTS chunk_claims (" +
                "id INT AUTO_INCREMENT PRIMARY KEY," +
                "owner_uuid VARCHAR(36) NOT NULL," +
                "owner_name VARCHAR(16) NOT NULL," +
                "world VARCHAR(64) NOT NULL," +
                "chunk_x INT NOT NULL," +
                "chunk_z INT NOT NULL," +
                "UNIQUE KEY unique_chunk (world, chunk_x, chunk_z))";

        String trusted = "CREATE TABLE IF NOT EXISTS chunk_trusted (" +
                "claim_id INT NOT NULL," +
                "trusted_uuid VARCHAR(36) NOT NULL," +
                "trusted_name VARCHAR(16) NOT NULL," +
                "PRIMARY KEY (claim_id, trusted_uuid)," +
                "FOREIGN KEY (claim_id) REFERENCES chunk_claims(id) ON DELETE CASCADE)";

        try (Statement stmt = connection.createStatement()) {
            stmt.execute(claims);
            stmt.execute(trusted);
            plugin.getLogger().info("Tables ready.");
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to create tables: " + e.getMessage());
        }
    }

    private void ensureConnection() {
        try {
            if (connection == null || connection.isClosed() || !connection.isValid(2)) {
                plugin.getLogger().info("Reconnecting to MariaDB...");
                connect();
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Connection check failed: " + e.getMessage());
            connect();
        }
    }

    public List<ClaimedChunk> loadAllClaims() {
        ensureConnection();
        Map<Integer, ClaimedChunk> claims = new LinkedHashMap<>();

        String sql = "SELECT c.id, c.owner_uuid, c.owner_name, c.world, c.chunk_x, c.chunk_z, t.trusted_uuid " +
                     "FROM chunk_claims c LEFT JOIN chunk_trusted t ON c.id = t.claim_id";

        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int id = rs.getInt("id");
                UUID ownerUUID = UUID.fromString(rs.getString("owner_uuid"));
                String ownerName = rs.getString("owner_name");
                String world = rs.getString("world");
                int chunkX = rs.getInt("chunk_x");
                int chunkZ = rs.getInt("chunk_z");

                ClaimedChunk chunk = claims.get(id);
                if (chunk == null) {
                    chunk = new ClaimedChunk(id, ownerUUID, ownerName, world, chunkX, chunkZ);
                    claims.put(id, chunk);
                }

                String trustedUUID = rs.getString("trusted_uuid");
                if (trustedUUID != null) {
                    chunk.addTrusted(UUID.fromString(trustedUUID));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to load claims: " + e.getMessage());
        }

        return new ArrayList<>(claims.values());
    }

    public int insertClaim(UUID ownerUUID, String ownerName, String world, int chunkX, int chunkZ) {
        ensureConnection();
        String sql = "INSERT INTO chunk_claims (owner_uuid, owner_name, world, chunk_x, chunk_z) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, ownerUUID.toString());
            ps.setString(2, ownerName);
            ps.setString(3, world);
            ps.setInt(4, chunkX);
            ps.setInt(5, chunkZ);
            ps.executeUpdate();
            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()) return keys.getInt(1);
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to insert claim: " + e.getMessage());
        }
        return -1;
    }

    public void deleteClaim(int claimId) {
        ensureConnection();
        String sql = "DELETE FROM chunk_claims WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, claimId);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to delete claim: " + e.getMessage());
        }
    }

    public void deleteAllClaimsForPlayer(UUID ownerUUID) {
        ensureConnection();
        String sql = "DELETE FROM chunk_claims WHERE owner_uuid = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, ownerUUID.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to delete player claims: " + e.getMessage());
        }
    }

    public void insertTrusted(int claimId, UUID trustedUUID, String trustedName) {
        ensureConnection();
        String sql = "INSERT IGNORE INTO chunk_trusted (claim_id, trusted_uuid, trusted_name) VALUES (?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, claimId);
            ps.setString(2, trustedUUID.toString());
            ps.setString(3, trustedName);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to insert trusted: " + e.getMessage());
        }
    }

    public void deleteTrusted(int claimId, UUID trustedUUID) {
        ensureConnection();
        String sql = "DELETE FROM chunk_trusted WHERE claim_id = ? AND trusted_uuid = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, claimId);
            ps.setString(2, trustedUUID.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to delete trusted: " + e.getMessage());
        }
    }

    public void close() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to close connection: " + e.getMessage());
        }
    }
}