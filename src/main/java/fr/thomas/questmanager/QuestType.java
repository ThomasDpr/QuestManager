package fr.thomas.questmanager;

/**
 * Tous les types de quêtes disponibles dans QuestManager.
 *
 * Chaque type correspond à un ou plusieurs events Minecraft
 * qui seront écoutés dans {@link QuestListener}.
 */
public enum QuestType {

    /** Casser un bloc (BlockBreakEvent) */
    MINE_BLOCK,

    /** Couper un arbre / log (BlockBreakEvent sur des logs) */
    CHOP_LOG,

    /** Pêcher un poisson (PlayerFishEvent) */
    FISH,

    /** Tuer un mob hostile ou neutre (EntityDeathEvent) */
    KILL_MOB,

    /** Crafter un item (CraftItemEvent) */
    CRAFT_ITEM,

    /** Récolter une plante cultivée (BlockBreakEvent sur des cultures mûres) */
    HARVEST_CROP,

    /** Effectuer un échange avec un villageois (VillagerAcquireTradeEvent / PlayerInteractEntityEvent) */
    TRADE_VILLAGER,

    /** Ramasser un item au sol (EntityPickupItemEvent) */
    PICKUP_ITEM,
}
