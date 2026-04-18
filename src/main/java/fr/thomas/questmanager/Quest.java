package fr.thomas.questmanager;

/**
 * Représente une quête telle qu'elle est stockée dans {@code quest_templates}.
 *
 * Une instance de {@code Quest} est immuable : elle décrit le template.
 * La progression du joueur est gérée séparément dans {@code player_progress}.
 */
public final class Quest {

    private final int id;
    private final String name;
    private final String description;
    private final QuestType type;

    /**
     * Le matériau ou l'entité ciblée par cette quête.
     * Exemples : "STONE", "OAK_LOG", "ZOMBIE", "WHEAT"
     * Null si la quête ne cible pas de matériau/entité précis.
     */
    private final String targetMaterial;

    /** Nombre d'actions à accomplir pour valider la quête. */
    private final int targetAmount;

    /** Expérience accordée à la complétion (en niveaux * 10, par exemple). */
    private final int xpReward;

    public Quest(int id, String name, String description,
                 QuestType type, String targetMaterial,
                 int targetAmount, int xpReward) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.type = type;
        this.targetMaterial = targetMaterial;
        this.targetAmount = targetAmount;
        this.xpReward = xpReward;
    }

    // ── Getters ──────────────────────────────────────────────────────────

    public int getId() { return id; }

    public String getName() { return name; }

    public String getDescription() { return description; }

    public QuestType getType() { return type; }

    public String getTargetMaterial() { return targetMaterial; }

    public int getTargetAmount() { return targetAmount; }

    public int getXpReward() { return xpReward; }

    @Override
    public String toString() {
        return "Quest{id=" + id + ", name='" + name + "', type=" + type
                + ", target=" + targetMaterial + " x" + targetAmount + "}";
    }
}
