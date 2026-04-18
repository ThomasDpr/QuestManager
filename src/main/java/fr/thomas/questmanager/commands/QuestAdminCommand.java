package fr.thomas.questmanager.commands;

import fr.thomas.questmanager.Quest;
import fr.thomas.questmanager.QuestManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Commande {@code /questadmin} — outils de développement et d'administration.
 *
 * Sous-commandes :
 * <ul>
 *   <li>{@code reload}          — recharge la config et les templates</li>
 *   <li>{@code reset <joueur>}  — supprime les quêtes du jour du joueur (nouveau tirage au prochain accès)</li>
 *   <li>{@code shuffle <joueur>} — force un nouveau tirage aléatoire pour le joueur</li>
 *   <li>{@code list}            — liste tous les templates disponibles</li>
 * </ul>
 *
 * Nécessite la permission {@code questmanager.admin} (op par défaut).
 */
public class QuestAdminCommand implements CommandExecutor, TabCompleter {

    private final QuestManager plugin;

    public QuestAdminCommand(QuestManager plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("questmanager.admin")) {
            sender.sendMessage(ChatColor.RED + "Permission refusée.");
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        return switch (args[0].toLowerCase()) {
            case "reload"  -> handleReload(sender);
            case "reset"   -> handleReset(sender, args);
            case "shuffle" -> handleShuffle(sender, args);
            case "list"    -> handleList(sender);
            default        -> { sendHelp(sender); yield true; }
        };
    }

    // ── Sous-commandes ────────────────────────────────────────────────────

    private boolean handleReload(CommandSender sender) {
        plugin.reloadConfig();
        plugin.reloadTemplates();
        sender.sendMessage(ChatColor.GREEN + "[QuestAdmin] Config et templates rechargés.");
        return true;
    }

    private boolean handleReset(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage : /questadmin reset <joueur>");
            return true;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Joueur introuvable ou hors ligne : " + args[1]);
            return true;
        }

        // Invalider le cache — au prochain accès, de nouvelles quêtes seront assignées
        plugin.invalidateQuestCache(target.getUniqueId());

        sender.sendMessage(ChatColor.GREEN + "[QuestAdmin] Cache de " + target.getName()
                + " invalidé. Ses quêtes seront réassignées à son prochain accès.");
        return true;
    }

    private boolean handleShuffle(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage : /questadmin shuffle <joueur>");
            return true;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Joueur introuvable ou hors ligne : " + args[1]);
            return true;
        }

        // Invalider le cache pour forcer un nouveau tirage
        plugin.invalidateQuestCache(target.getUniqueId());

        // Forcer le chargement immédiat (déclenche l'assignation)
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            plugin.getActiveQuests(target.getUniqueId());
            plugin.getServer().getScheduler().runTask(plugin, () ->
                    sender.sendMessage(ChatColor.GREEN + "[QuestAdmin] Nouvelles quêtes assignées à "
                            + target.getName() + "."));
        });

        return true;
    }

    private boolean handleList(CommandSender sender) {
        List<Quest> templates = plugin.getAllTemplates();
        if (templates.isEmpty()) {
            sender.sendMessage(ChatColor.YELLOW + "[QuestAdmin] Aucun template de quête dans la BDD.");
            return true;
        }

        sender.sendMessage(ChatColor.GOLD + "═══ Templates de quêtes (" + templates.size() + ") ═══");
        for (Quest q : templates) {
            sender.sendMessage(ChatColor.GRAY + "#" + q.getId() + " " + ChatColor.WHITE + q.getName()
                    + ChatColor.GRAY + " [" + q.getType() + "]"
                    + " — cible: " + (q.getTargetMaterial() != null ? q.getTargetMaterial() : "any")
                    + " x" + q.getTargetAmount()
                    + " → " + q.getXpReward() + " XP");
        }
        return true;
    }

    // ── Aide ──────────────────────────────────────────────────────────────

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "═══ QuestAdmin ═══");
        sender.sendMessage(ChatColor.YELLOW + "/questadmin reload"            + ChatColor.GRAY + " — Recharge config & templates");
        sender.sendMessage(ChatColor.YELLOW + "/questadmin reset <joueur>"    + ChatColor.GRAY + " — Réinitialise les quêtes du joueur");
        sender.sendMessage(ChatColor.YELLOW + "/questadmin shuffle <joueur>"  + ChatColor.GRAY + " — Nouveau tirage aléatoire");
        sender.sendMessage(ChatColor.YELLOW + "/questadmin list"              + ChatColor.GRAY + " — Liste tous les templates");
    }

    // ── Tab Completion ────────────────────────────────────────────────────

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("questmanager.admin")) return List.of();

        if (args.length == 1) {
            return List.of("reload", "reset", "shuffle", "list")
                    .stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase()))
                    .toList();
        }

        if (args.length == 2 && (args[0].equalsIgnoreCase("reset") || args[0].equalsIgnoreCase("shuffle"))) {
            List<String> players = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                    players.add(p.getName());
                }
            }
            return players;
        }

        return List.of();
    }
}
