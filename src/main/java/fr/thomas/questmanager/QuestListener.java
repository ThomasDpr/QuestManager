package fr.thomas.questmanager;

import fr.thomas.questmanager.database.ActiveQuest;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;

import java.util.List;
import java.util.UUID;

/**
 * Écoute les events Minecraft et met à jour la progression des quêtes.
 *
 * <b>Règle fondamentale :</b> aucun event ne doit être comptabilisé si
 * le joueur n'est pas en mode {@link GameMode#SURVIVAL}.
 */
public class QuestListener implements Listener {

    private final QuestManager plugin;

    public QuestListener(QuestManager plugin) {
        this.plugin = plugin;
    }

    // ── Vérification Survie ───────────────────────────────────────────────

    /**
     * Vérifie que le joueur est bien en Survie.
     * Retourne false si le joueur est en Créatif, Spectateur ou Aventure.
     */
    private boolean isSurvival(Player player) {
        return player.getGameMode() == GameMode.SURVIVAL;
    }

    // ── MINE_BLOCK & CHOP_LOG ─────────────────────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();

        // ⚠ Pas en survie → on ignore totalement
        if (!isSurvival(player)) return;

        // ⚠ Le bloc doit dropper quelque chose (bon outil utilisé)
        // isDropItems() retourne false si le bloc a été cassé à la main
        // sans pouvoir dropper (ex : obsidienne sans pic en diamant).
        if (!event.isDropItems()) return;

        String blockType = event.getBlock().getType().name();
        handleQuestProgress(player.getUniqueId(), blockType, QuestType.MINE_BLOCK, 1);
        handleQuestProgress(player.getUniqueId(), blockType, QuestType.CHOP_LOG, 1);
    }

    // ── KILL_MOB ──────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDeath(EntityDeathEvent event) {
        // Seuls les kills par un joueur comptent
        if (!(event.getEntity().getKiller() instanceof Player player)) return;

        if (!isSurvival(player)) return;

        String entityType = event.getEntityType().name();
        handleQuestProgress(player.getUniqueId(), entityType, QuestType.KILL_MOB, 1);
    }

    // ── FISH ──────────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;

        Player player = event.getPlayer();
        if (!isSurvival(player)) return;

        // Pour la pêche, target_material peut être null (toute prise compte)
        handleQuestProgress(player.getUniqueId(), null, QuestType.FISH, 1);
    }

    // ── CRAFT_ITEM ────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCraftItem(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        if (!isSurvival(player)) return;

        String resultType = event.getRecipe().getResult().getType().name();
        handleQuestProgress(player.getUniqueId(), resultType, QuestType.CRAFT_ITEM, 1);
    }

    // ── TRADE_VILLAGER ────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onVillagerTrade(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        if (!isSurvival(player)) return;

        // Vérifier que l'entité est bien un villageois
        if (!(event.getRightClicked() instanceof org.bukkit.entity.Villager)) return;

        handleQuestProgress(player.getUniqueId(), "VILLAGER", QuestType.TRADE_VILLAGER, 1);
    }

    // ── Logique commune de progression ───────────────────────────────────

    /**
     * Met à jour la progression pour toutes les quêtes actives du joueur
     * qui correspondent au type et au matériau ciblé.
     *
     * @param playerUuid  UUID du joueur
     * @param material    matériau/entité impliqué dans l'action (peut être null = n'importe lequel)
     * @param type        type de quête correspondant à l'action
     * @param amount      nombre d'actions réalisées (généralement 1)
     */
    private void handleQuestProgress(UUID playerUuid, String material, QuestType type, int amount) {
        List<ActiveQuest> activeQuests = plugin.getActiveQuests(playerUuid);

        for (ActiveQuest aq : activeQuests) {
            if (aq.isCompleted()) continue;

            Quest quest = aq.getQuest();
            if (quest.getType() != type) continue;

            // Si la quête a un matériau cible, vérifier la correspondance
            String target = quest.getTargetMaterial();
            if (target != null && material != null && !target.equalsIgnoreCase(material)) continue;

            // Incrémenter localement
            aq.incrementProgress(amount);

            // Persister en BDD (async pour ne pas bloquer le thread principal)
            plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
                plugin.getDatabase().updateProgress(playerUuid, quest.getId(), aq.getCurrentProgress());

                if (aq.isFinished() && !aq.isCompleted()) {
                    aq.setCompleted(true);
                    plugin.getDatabase().markCompleted(playerUuid, quest.getId());

                    // Récompense XP — doit être exécuté sur le thread principal
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        var onlinePlayer = plugin.getServer().getPlayer(playerUuid);
                        if (onlinePlayer != null && onlinePlayer.isOnline()) {
                            onlinePlayer.giveExp(quest.getXpReward());
                            String msg = plugin.getConfig()
                                    .getString("messages.prefix", "&8[&6Quest&8] &r")
                                    + plugin.getConfig()
                                    .getString("messages.quest-completed", "&aQuête complétée !")
                                    .replace("{quest_name}", quest.getName())
                                    .replace("{xp}", String.valueOf(quest.getXpReward()));
                            onlinePlayer.sendMessage(org.bukkit.ChatColor.translateAlternateColorCodes('&', msg));
                        }
                    });
                }
            });

            // Màj locale : on invalide le cache pour forcer un rechargement au prochain accès
            plugin.invalidateQuestCache(playerUuid);
        }
    }
}
