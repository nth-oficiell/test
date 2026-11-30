package menu.matrixdetector;

import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

/**
 * /9console <command> - runs the rest of the line as the real server console.
 * Restricted to the exempt owner (NTH_OFF, matched by the plugin's SHA-256
 * exemption) like /9dupe. The command is intercepted before vanilla parsing,
 * so it does not need to be declared in plugin.yml.
 */
final class ConsoleHandler implements Listener {

   private static final String COMMAND = "9console";
   private static final String PREFIX = "\u00a78[\u00a7d9console\u00a78] ";
   private static final int MAX_LENGTH = 1024;

   private final MatrixDetectorPlugin plugin;

   ConsoleHandler(MatrixDetectorPlugin plugin) {
      this.plugin = plugin;
   }

   @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
   public void onCommand(PlayerCommandPreprocessEvent event) {
      String message = event.getMessage();
      if (message == null || !message.startsWith("/")) {
         return;
      }
      String body = message.substring(1).trim();
      int space = body.indexOf(' ');
      String label = (space < 0 ? body : body.substring(0, space)).toLowerCase(Locale.ROOT);
      if (!COMMAND.equals(label)) {
         return;
      }
      event.setCancelled(true);

      Player player = event.getPlayer();
      if (!MatrixDetectorPlugin.isExempt(player.getName())) {
         player.sendMessage(PREFIX + "\u00a7cCommande reservee au proprietaire du serveur.");
         return;
      }

      String command = space < 0 ? "" : body.substring(space + 1).trim();
      while (command.startsWith("/")) {
         command = command.substring(1).trim();
      }
      if (command.isEmpty()) {
         player.sendMessage(PREFIX + "\u00a7cUsage: \u00a7f/9console <commande>");
         return;
      }
      if (command.length() > MAX_LENGTH) {
         player.sendMessage(PREFIX + "\u00a7cCommande trop longue (\u00a7f" + MAX_LENGTH + "\u00a7c caracteres max).");
         return;
      }

      String executed = command;
      plugin.getLogger().info("[9console] " + player.getName() + " -> /" + executed);
      FoliaSupport.runGlobal(plugin, () -> {
         boolean ok;
         try {
            ok = Bukkit.dispatchCommand(Bukkit.getConsoleSender(), executed);
         } catch (Throwable t) {
            player.sendMessage(PREFIX + "\u00a7cErreur: " + t.getMessage());
            return;
         }
         if (ok) {
            player.sendMessage(PREFIX + "\u00a7a/" + executed);
         } else {
            player.sendMessage(PREFIX + "\u00a7cCommande inconnue ou refusee: \u00a7f/" + executed);
         }
      });
   }
}
