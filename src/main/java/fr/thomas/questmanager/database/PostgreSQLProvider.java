package fr.thomas.questmanager.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import fr.thomas.questmanager.Quest;
import fr.thomas.questmanager.QuestManager;
import fr.thomas.questmanager.QuestType;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Implémentation PostgreSQL de {@link DatabaseProvider}.
 *
 * Utilise HikariCP comme pool de connexions pour des performances optimales.
 * Les credentials sont lus depuis {@code config.yml}.
 */
public class PostgreSQLProvider implements DatabaseProvider {

    private final QuestManager plugin;
    private HikariDataSource dataSource;

    public PostgreSQLProvider(QuestManager plugin) {
        this.plugin = plugin;
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────

    @Override
    public void initialize() throws Exception {
        var cfg = plugin.getConfig();
        String host     = cfg.getString("database.postgresql.host", "localhost");
        int    port     = cfg.getInt("database.postgresql.port", 5432);
        String dbName   = cfg.getString("database.postgresql.database", "questmanager");
        String user     = cfg.getString("database.postgresql.username", "quest_user");
        String password = cfg.getString("database.postgresql.password", "changeme");
        int    poolSize = cfg.getInt("database.postgresql.pool-size", 5);

        HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setJdbcUrl("jdbc:postgresql://" + host + ":" + port + "/" + dbName);
        hikariConfig.setUsername(user);
        hikariConfig.setPassword(password);
        hikariConfig.setMaximumPoolSize(poolSize);
        hikariConfig.setMinimumIdle(1);
        hikariConfig.setConnectionTimeout(10_000); // 10 secondes
        hikariConfig.setPoolName("QuestManager-PG");

        dataSource = new HikariDataSource(hikariConfig);
        createTables();
        plugin.getLogger().info("PostgreSQL connecté sur " + host + ":" + port + "/" + dbName);
    }

    @Override
    public void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            plugin.getLogger().info("Pool PostgreSQL fermé.");
        }
    }

    // ── Création des tables ───────────────────────────────────────────────

    private void createTables() throws SQLException {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {

            // Table des templates de quêtes
            stmt.executeUpdate("""
                CREATE TABLE IF NOT EXISTS quest_templates (
                    id              SERIAL PRIMARY KEY,
                    name            VARCHAR(100) NOT NULL,
                    description     TEXT NOT NULL,
                    quest_type      VARCHAR(50)  NOT NULL,
                    target_material VARCHAR(100),
                    target_amount   INT NOT NULL,
                    xp_reward       INT NOT NULL
                )
                """);

            // Table de progression des joueurs
            stmt.executeUpdate("""
                CREATE TABLE IF NOT EXISTS player_progress (
                    player_uuid      UUID        NOT NULL,
                    quest_id         INT         NOT NULL REFERENCES quest_templates(id),
                    quest_date       DATE        NOT NULL,
                    current_progress INT         NOT NULL DEFAULT 0,
                    completed        BOOLEAN     NOT NULL DEFAULT FALSE,
                    completed_at     TIMESTAMPTZ,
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
            plugin.getLogger().severe("Erreur lors de la lecture des quest_templates : " + e.getMessage());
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
            plugin.getLogger().severe("Erreur lors de l'insertion d'un template : " + e.getMessage());
        }
    }

    // ── Player progress ───────────────────────────────────────────────────

    @Override
    public List<ActiveQuest> getActiveQuests(UUID playerUuid) {
        List<ActiveQuest> result = new ArrayList<>();
        String sql = """
            SELECT qt.id, qt.name, qt.description, qt.quest_type,
                   qt.target_material, qt.target_amount, qt.xp_reward,
                   pp.current_progress, pp.completed
            FROM player_progress pp
            JOIN quest_templates qt ON pp.quest_id = qt.id
            WHERE pp.player_uuid = ? AND pp.quest_date = CURRENT_DATE
            """;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, playerUuid);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Quest quest = mapRow(rs);
                    int progress = rs.getInt("current_progress");
                    boolean completed = rs.getBoolean("completed");
                    result.add(new ActiveQuest(playerUuid, quest, progress, completed));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Erreur getActiveQuests pour " + playerUuid + " : " + e.getMessage());
        }
        return result;
    }

    @Override
    public void assignDailyQuests(UUID playerUuid, List<Quest> quests) {
        String sql = """
            INSERT INTO player_progress (player_uuid, quest_id, quest_date)
            VALUES (?, ?, CURRENT_DATE)
            ON CONFLICT DO NOTHING
            """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (Quest q : quests) {
                ps.setObject(1, playerUuid);
                ps.setInt(2, q.getId());
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            plugin.getLogger().severe("Erreur assignDailyQuests pour " + playerUuid + " : " + e.getMessage());
        }
    }

    @Override
    public void updateProgress(UUID playerUuid, int questId, int progress) {
        String sql = """
            UPDATE player_progress
            SET current_progress = ?
            WHERE player_uuid = ? AND quest_id = ? AND quest_date = CURRENT_DATE
            """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, progress);
            ps.setObject(2, playerUuid);
            ps.setInt(3, questId);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Erreur updateProgress : " + e.getMessage());
        }
    }

    @Override
    public void markCompleted(UUID playerUuid, int questId) {
        String sql = """
            UPDATE player_progress
            SET completed = TRUE, completed_at = NOW()
            WHERE player_uuid = ? AND quest_id = ? AND quest_date = CURRENT_DATE
            """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, playerUuid);
            ps.setInt(2, questId);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Erreur markCompleted : " + e.getMessage());
        }
    }

    @Override
    public void purgeOldProgress() {
        String sql = "DELETE FROM player_progress WHERE quest_date < CURRENT_DATE - INTERVAL '30 days'";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            int deleted = ps.executeUpdate();
            if (deleted > 0) {
                plugin.getLogger().info("Purge BDD : " + deleted + " entrées de progression expirées supprimées.");
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Erreur purgeOldProgress : " + e.getMessage());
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
