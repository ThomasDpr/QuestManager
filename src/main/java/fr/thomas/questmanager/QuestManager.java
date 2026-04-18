package fr.thomas.questmanager;

import fr.thomas.questmanager.commands.QuestAdminCommand;
import fr.thomas.questmanager.commands.QuestCommand;
import fr.thomas.questmanager.database.ActiveQuest;
import fr.thomas.questmanager.database.DatabaseProvider;
import fr.thomas.questmanager.database.PostgreSQLProvider;
import fr.thomas.questmanager.database.SQLiteProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

/**
 * Classe principale du plugin QuestManager.
 *
 * Responsabilités :
 * <ul>
 *   <li>Initialiser la base de données (PostgreSQL ou SQLite)</li>
 *   <li>Enregistrer les listeners et commandes</li>
 *   <li>Exposer le cache de quêtes actives des joueurs</li>
 * </ul>
 */
public final class QuestManager extends JavaPlugin {

    // ── Singleton ─────────────────────────────────────────────────────────

    private static QuestManager instance;

    public static QuestManager getInstance() { return instance; }

    // ── State ─────────────────────────────────────────────────────────────

    private DatabaseProvider database;

    /**
     * Cache en mémoire : UUID → quêtes actives du jour.
     * Invalidé quand la progression est mise à jour.
     */
    private final Map<UUID, List<ActiveQuest>> questCache = new HashMap<>();

    /** Pool de tous les templates disponibles, chargé au démarrage. */
    private List<Quest> allTemplates = new ArrayList<>();

    // ── Lifecycle ─────────────────────────────────────────────────────────

    @Override
    public void onEnable() {
        instance = this;

        // Sauvegarde du config.yml par défaut si absent
        saveDefaultConfig();

        // Initialisation BDD
        try {
            database = createDatabaseProvider();
            database.initialize();
            database.purgeOldProgress();
        } catch (Exception e) {
            getLogger().severe("Impossible d'initialiser la base de données : " + e.getMessage());
            getLogger().severe("Désactivation du plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        // Chargement des templates en mémoire
        allTemplates = database.getAllQuestTemplates();
        getLogger().info("Templates chargés : " + allTemplates.size() + " quête(s) disponible(s).");

        if (allTemplates.isEmpty()) {
            getLogger().warning("Aucun template de quête trouvé ! Insère des entrées dans quest_templates.");
        }

        // Enregistrement du listener
        getServer().getPluginManager().registerEvents(new QuestListener(this), this);

        // Enregistrement des commandes
        var questCmd = getCommand("quest");
        if (questCmd != null) questCmd.setExecutor(new QuestCommand(this));

        var adminCmd = getCommand("questadmin");
        if (adminCmd != null) adminCmd.setExecutor(new QuestAdminCommand(this));

        getLogger().info("QuestManager activé !");
    }

    @Override
    public void onDisable() {
        if (database != null) {
            database.close();
        }
        questCache.clear();
        getLogger().info("QuestManager désactivé.");
    }

    // ── Factory BDD ───────────────────────────────────────────────────────

    private DatabaseProvider createDatabaseProvider() {
        String type = getConfig().getString("database.type", "sqlite").toLowerCase();
        return switch (type) {
            case "postgresql" -> {
                getLogger().info("Fournisseur BDD : PostgreSQL");
                yield new PostgreSQLProvider(this);
            }
            default -> {
                getLogger().info("Fournisseur BDD : SQLite (fallback)");
                yield new SQLiteProvider(this);
            }
        };
    }

    // ── API publique ──────────────────────────────────────────────────────

    /**
     * Retourne le fournisseur de base de données actif.
     */
    public DatabaseProvider getDatabase() {
        return database;
    }

    /**
     * Retourne les quêtes actives du joueur pour aujourd'hui.
     * Si aucune n'existe, en assigne automatiquement de nouvelles.
     *
     * @param playerUuid UUID du joueur
     * @return liste des quêtes actives (jamais null)
     */
    public List<ActiveQuest> getActiveQuests(UUID playerUuid) {
        // Vérifier le cache
        if (questCache.containsKey(playerUuid)) {
            return questCache.get(playerUuid);
        }

        // Charger depuis la BDD
        List<ActiveQuest> quests = database.getActiveQuests(playerUuid);

        // Si aucune quête pour aujourd'hui, en assigner de nouvelles
        if (quests.isEmpty() && !allTemplates.isEmpty()) {
            List<Quest> assigned = pickRandomQuests();
            database.assignDailyQuests(playerUuid, assigned);
            quests = database.getActiveQuests(playerUuid);
        }

        questCache.put(playerUuid, quests);
        return quests;
    }

    /**
     * Invalide le cache d'un joueur (après une mise à jour de progression).
     */
    public void invalidateQuestCache(UUID playerUuid) {
        questCache.remove(playerUuid);
    }

    /**
     * Retourne tous les templates disponibles.
     */
    public List<Quest> getAllTemplates() {
        return Collections.unmodifiableList(allTemplates);
    }

    /**
     * Recharge les templates depuis la BDD et vide le cache.
     */
    public void reloadTemplates() {
        allTemplates = database.getAllQuestTemplates();
        questCache.clear();
        getLogger().info("Templates rechargés : " + allTemplates.size() + " quête(s).");
    }

    // ── Utilitaires ───────────────────────────────────────────────────────

    /**
     * Sélectionne aléatoirement N quêtes parmi les templates disponibles.
     * N est défini par {@code quests.daily-count} dans config.yml (défaut : 3).
     */
    private List<Quest> pickRandomQuests() {
        int count = getConfig().getInt("quests.daily-count", 3);
        List<Quest> shuffled = new ArrayList<>(allTemplates);
        Collections.shuffle(shuffled);
        return shuffled.subList(0, Math.min(count, shuffled.size()));
    }
}
