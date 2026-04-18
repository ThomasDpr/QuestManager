package fr.thomas.questmanager.commands;

import fr.thomas.questmanager.QuestManager;
import fr.thomas.questmanager.database.ActiveQuest;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Commande {@code /quest} — affiche les quêtes journalières du joueur.
 *
 * Accessible uniquement en mode Survie.
 */
public class QuestCommand implements CommandExecutor {

    private final QuestManager plugin;

    public QuestCommand(QuestManager plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "Cette commande est réservée aux joueurs.");
            return true;
        }

        // Vérification : uniquement en Survie
        if (player.getGameMode() != GameMode.SURVIVAL) {
            String msg = plugin.getConfig().getString("messages.prefix", "&8[&6Quest&8] &r")
                    + plugin.getConfig().getString("messages.survival-only",
                    "&cLes quêtes ne sont actives qu'en mode Survie.");
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', msg));
            return true;
        }

        List<ActiveQuest> quests = plugin.getActiveQuests(player.getUniqueId());

        String prefix = ChatColor.translateAlternateColorCodes('&',
                plugin.getConfig().getString("messages.prefix", "&8[&6Quest&8] &r"));

        if (quests.isEmpty()) {
            String noQuests = ChatColor.translateAlternateColorCodes('&',
                    plugin.getConfig().getString("messages.no-quests",
                            "&cAucune quête active. Revenez demain !"));
            player.sendMessage(prefix + noQuests);
            return true;
        }

        // En-tête
        player.sendMessage(ChatColor.GOLD + "════ Quêtes du jour ════");

        for (ActiveQuest aq : quests) {
            String statusIcon = aq.isCompleted() ? ChatColor.GREEN + "✔" : ChatColor.YELLOW + "◆";
            String questLine = statusIcon + " " + ChatColor.WHITE + aq.getQuest().getName();
            player.sendMessage(questLine);

            if (!aq.isCompleted()) {
                String progressTpl = plugin.getConfig().getString(
                        "messages.quest-progress", "&7Progression : &f{current}&7/&f{target}");
                String progressMsg = ChatColor.translateAlternateColorCodes('&', progressTpl)
                        .replace("{current}", String.valueOf(aq.getCurrentProgress()))
                        .replace("{target}", String.valueOf(aq.getQuest().getTargetAmount()));
                player.sendMessage("  " + progressMsg);
            } else {
                player.sendMessage("  " + ChatColor.GRAY + aq.getQuest().getDescription());
            }
        }

        player.sendMessage(ChatColor.GOLD + "══════════════════════");
        return true;
    }
}
