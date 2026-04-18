package fr.thomas.questmanager.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import fr.thomas.questmanager.Quest;
import fr.thomas.questmanager.QuestManager;
import fr.thomas.questmanager.QuestType;

import java.io.File;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Implémentation SQLite de {@link DatabaseProvider}.
 *
 * Utilisée comme fallback quand PostgreSQL n'est pas disponible.
 * Le fichier {@code .db} est stocké dans le dossier du plugin.
 */
public class SQLiteProvider implements DatabaseProvider {

    private final QuestManager plugin;
    private HikariDataSource dataSource;

    public SQLiteProvider(QuestManager plugin) {
        this.plugin = plugin;
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────

    @Override
    public void initialize() throws Exception {
        String fileName = plugin.getConfig().getString("database.sqlite.file", "questmanager.db");
        File dbFile = new File(plugin.getDataFolder(), fileName);
        plugin.getDataFolder().mkdirs();

        HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setJdbcUrl("jdbc:sqlite:" + dbFile.getAbsolutePath());
        hikariConfig.setMaximumPoolSize(1); // SQLite : connexion unique obligatoire
        hikariConfig.setPoolName("QuestManager-SQLite");
        // Activer le WAL pour de meilleures performances en lecture concurrente
        hikariConfig.addDataSourceProperty("journal_mode", "WAL");

        dataSource = new HikariDataSource(hikariConfig);
        createTables();
        plugin.getLogger().info("SQLite initialisé : " + dbFile.getPath());
    }

    @Override
    public void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            plugin.getLogger().info("Pool SQLite fermé.");
        }
    }

    // ── Création des tables ───────────────────────────────────────────────

    private void createTables() throws SQLException {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {

            stmt.executeUpdate("""
                CREATE TABLE IF NOT EXISTS quest_templates (
                    id              INTEGER PRIMARY KEY AUTOINCREMENT,
                    name            TEXT NOT NULL,
                    description     TEXT NOT NULL,
                    quest_type      TEXT NOT NULL,
                    target_material TEXT,
                    target_amount   INTEGER NOT NULL,
                    xp_reward       INTEGER NOT NULL
                )
                """);

            stmt.executeUpdate("""
                CREATE TABLE IF NOT EXISTS player_progress (
                    player_uuid      TEXT    NOT NULL,
                    quest_id         INTEGER NOT NULL REFERENCES quest_templates(id),
                    quest_date       TEXT    NOT NULL,
                    current_progress INTEGER NOT NULL DEFAULT 0,
                    completed        INTEGER NOT NULL DEFAULT 0,
                    completed_at     TEXT,
                    PRIMARY KEY (player_uuid, quest_id, quest_date)
                )
                """);
        }
    }

    // ── Quest templates ───────────────────────────────────────────────────

    @Override
    public List<Quest> getAllQuestTemplates() {
        List<Quest> quests = new ArrayList<>();
        String sql = "SELECT id, name, description, quest_type, target_material, target_amount, xp_reward FROM quest_templates";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                quests.add(mapRow(rs));
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Erreur getAllQuestTemplates (SQLite) : " + e.getMessage());
        }
        return quests;
    }

    @Override
    public void insertQuestTemplate(Quest quest) {
        String sql = """
            INSERT INTO quest_templates (name, description, quest_type, target_material, target_amount, xp_reward)
            VALUES (?, ?, ?, ?, ?, ?)
            """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, quest.getName());
            ps.setString(2, quest.getDescription());
            ps.setString(3, quest.getType().name());
            ps.setString(4, quest.getTargetMaterial());
            ps.setInt(5, quest.getTargetAmount());
            ps.setInt(6, quest.getXpReward());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Erreur insertQuestTemplate (SQLite) : " + e.getMessage());
        }
    }

    // ── Player progress ───────────────────────────────────────────────────

    @Override
    public List<ActiveQuest> getActiveQuests(UUID playerUuid) {
        List<ActiveQuest> result = new ArrayList<>();
        String today = java.time.LocalDate.now().toString();
        String sql = """
            SELECT qt.id, qt.name, qt.description, qt.quest_type,
                   qt.target_material, qt.target_amount, qt.xp_reward,
                   pp.current_progress, pp.completed
            FROM player_progress pp
            JOIN quest_templates qt ON pp.quest_id = qt.id
            WHERE pp.player_uuid = ? AND pp.quest_date = ?
            """;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, playerUuid.toString());
            ps.setString(2, today);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Quest quest = mapRow(rs);
                    int progress = rs.getInt("current_progress");
                    boolean completed = rs.getInt("completed") == 1;
                    result.add(new ActiveQuest(playerUuid, quest, progress, completed));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Erreur getActiveQuests (SQLite) pour " + playerUuid + " : " + e.getMessage());
        }
        return result;
    }

    @Override
    public void assignDailyQuests(UUID playerUuid, List<Quest> quests) {
        String today = java.time.LocalDate.now().toString();
        String sql = """
            INSERT OR IGNORE INTO player_progress (player_uuid, quest_id, quest_date)
            VALUES (?, ?, ?)
            """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (Quest q : quests) {
                ps.setString(1, playerUuid.toString());
                ps.setInt(2, q.getId());
                ps.setString(3, today);
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            plugin.getLogger().severe("Erreur assignDailyQuests (SQLite) : " + e.getMessage());
        }
    }

    @Override
    public void updateProgress(UUID playerUuid, int questId, int progress) {
        String today = java.time.LocalDate.now().toString();
        String sql = """
            UPDATE player_progress
            SET current_progress = ?
            WHERE player_uuid = ? AND quest_id = ? AND quest_date = ?
            """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, progress);
            ps.setString(2, playerUuid.toString());
            ps.setInt(3, questId);
            ps.setString(4, today);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Erreur updateProgress (SQLite) : " + e.getMessage());
        }
    }

    @Override
    public void markCompleted(UUID playerUuid, int questId) {
        String today = java.time.LocalDate.now().toString();
        String sql = """
            UPDATE player_progress
            SET completed = 1, completed_at = datetime('now')
            WHERE player_uuid = ? AND quest_id = ? AND quest_date = ?
            """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, playerUuid.toString());
            ps.setInt(2, questId);
            ps.setString(3, today);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Erreur markCompleted (SQLite) : " + e.getMessage());
        }
    }

    @Override
    public void purgeOldProgress() {
        String sql = "DELETE FROM player_progress WHERE quest_date < date('now', '-30 days')";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            int deleted = ps.executeUpdate();
            if (deleted > 0) {
                plugin.getLogger().info("Purge SQLite : " + deleted + " entrées expirées supprimées.");
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Erreur purgeOldProgress (SQLite) : " + e.getMessage());
        }
    }

    // ── Utilitaires ───────────────────────────────────────────────────────

    private Quest mapRow(ResultSet rs) throws SQLException {
        return new Quest(
                rs.getInt("id"),
                rs.getString("name"),
                rs.getString("description"),
                QuestType.valueOf(rs.getString("quest_type")),
                rs.getString("target_material"),
                rs.getInt("target_amount"),
                rs.getInt("xp_reward")
        );
    }
}
