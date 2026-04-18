package fr.thomas.questmanager.database;

import fr.thomas.questmanager.Quest;

import java.util.List;
import java.util.UUID;

/**
 * Contrat commun pour tous les fournisseurs de base de données.
 *
 * Deux implémentations existent :
 * <ul>
 *   <li>{@link PostgreSQLProvider} — recommandée pour la production</li>
 *   <li>{@link SQLiteProvider} — fallback local sans configuration externe</li>
 * </ul>
 */
public interface DatabaseProvider {

    /**
     * Initialise la connexion et crée les tables si elles n'existent pas encore.
     *
     * @throws Exception si la connexion ou la migration échoue
     */
    void initialize() throws Exception;

    /**
     * Ferme proprement le pool de connexions.
     */
    void close();

    // ── Quest templates ───────────────────────────────────────────────────

    /**
     * Retourne tous les templates de quêtes disponibles.
     */
    List<Quest> getAllQuestTemplates();

    /**
     * Insère un template de quête (utilisé lors de la migration initiale).
     */
    void insertQuestTemplate(Quest quest);

    // ── Player progress ───────────────────────────────────────────────────

    /**
     * Retourne les quêtes actives du joueur pour la date du jour.
     * Si aucune quête n'existe pour aujourd'hui, retourne une liste vide.
     *
     * @param playerUuid UUID du joueur
     * @return liste des quêtes actives (peut être vide, jamais null)
     */
    List<ActiveQuest> getActiveQuests(UUID playerUuid);

    /**
     * Assigne {@code count} quêtes aléatoires au joueur pour aujourd'hui.
     * Appelé automatiquement si le joueur n'a pas encore de quête ce jour.
     *
     * @param playerUuid UUID du joueur
     * @param quests     quêtes à assigner
     */
    void assignDailyQuests(UUID playerUuid, List<Quest> quests);

    /**
     * Met à jour la progression du joueur sur une quête donnée.
     *
     * @param playerUuid UUID du joueur
     * @param questId    identifiant de la quête
     * @param progress   nouvelle valeur de progression (pas un delta)
     */
    void updateProgress(UUID playerUuid, int questId, int progress);

    /**
     * Marque une quête comme complétée pour un joueur.
     *
     * @param playerUuid UUID du joueur
     * @param questId    identifiant de la quête
     */
    void markCompleted(UUID playerUuid, int questId);

    /**
     * Supprime toutes les entrées de progression expirées (quêtes passées).
     * Appelé au démarrage du plugin pour garder la BDD propre.
     */
    void purgeOldProgress();
}
