package fr.thomas.questmanager.database;

import fr.thomas.questmanager.Quest;

import java.util.UUID;

/**
 * Association entre un joueur et une quête, avec sa progression courante.
 *
 * Correspond à une ligne dans {@code player_progress}.
 */
public final class ActiveQuest {

    private final UUID playerUuid;
    private final Quest quest;
    private int currentProgress;
    private boolean completed;

    public ActiveQuest(UUID playerUuid, Quest quest, int currentProgress, boolean completed) {
        this.playerUuid = playerUuid;
        this.quest = quest;
        this.currentProgress = currentProgress;
        this.completed = completed;
    }

    // ── Getters ───────────────────────────────────────────────────────────

    public UUID getPlayerUuid() { return playerUuid; }

    public Quest getQuest() { return quest; }

    public int getCurrentProgress() { return currentProgress; }

    public boolean isCompleted() { return completed; }

    // ── Mutators (progression locale avant flush en BDD) ──────────────────

    public void incrementProgress(int amount) {
        this.currentProgress = Math.min(currentProgress + amount, quest.getTargetAmount());
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    /**
     * @return true si la progression a atteint ou dépassé l'objectif
     */
    public boolean isFinished() {
        return currentProgress >= quest.getTargetAmount();
    }
}
