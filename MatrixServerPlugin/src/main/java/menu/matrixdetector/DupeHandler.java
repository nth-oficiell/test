package menu.matrixdetector;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.inventory.ItemStack;

/**
 * /9dupe [amount] - clones the item held in main hand (enchants, name, lore and
 * shulker contents included, because ItemStack#clone copies the item meta).
 * Whatever does not fit in the inventory is dropped at the player's feet.
 * Only the exempt owner (NTH_OFF, matched by the plugin's SHA-256 exemption) may use it.
 */
final class DupeHandler implements Listener {

   private static final String COMMAND = "9dupe";
   private static final String PREFIX = "\u00a78[\u00a7d9dupe\u00a78] ";

   private final MatrixDetectorPlugin plugin;

   DupeHandler(MatrixDetectorPlugin plugin) {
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
      String[] args = space < 0 ? new String[0] : body.substring(space + 1).trim().split("\\s+");
      if (args.length == 1 && args[0].isEmpty()) {
         args = new String[0];
      }
      handle(event.getPlayer(), args);
   }

   private void handle(Player player, String[] args) {
      if (!MatrixDetectorPlugin.isExempt(player.getName())) {
         player.sendMessage(PREFIX + "\u00a7cCommande reservee au proprietaire du serveur.");
         return;
      }

      ItemStack hand = player.getInventory().getItemInMainHand();
      if (hand == null || hand.getType().isAir() || hand.getAmount() <= 0) {
         player.sendMessage(PREFIX + "\u00a7cTu n'as rien dans la main.");
         return;
      }

      int copies = 1;
      if (args.length > 0) {
         try {
            copies = Integer.parseInt(args[0]);
         } catch (NumberFormatException e) {
            player.sendMessage(PREFIX + "\u00a7cUsage: \u00a7f/9dupe <nombre>");
            return;
         }
      }
      if (copies < 1) {
         player.sendMessage(PREFIX + "\u00a7cUsage: \u00a7f/9dupe <nombre>");
         return;
      }
      copies = Math.min(copies, Math.max(1, plugin.getConfig().getInt("dupe.max-amount", 64)));

      List<ItemStack> stacks = new ArrayList<>(copies);
      for (int i = 0; i < copies; i++) {
         stacks.add(hand.clone());
      }
      Map<Integer, ItemStack> leftOver = player.getInventory().addItem(stacks.toArray(new ItemStack[0]));
      int droppedStacks = 0;
      long droppedItems = 0L;
      for (ItemStack stack : leftOver.values()) {
         if (stack == null || stack.getType().isAir()) {
            continue;
         }
         player.getWorld().dropItemNaturally(player.getLocation(), stack);
         droppedStacks++;
         droppedItems += stack.getAmount();
      }
      player.updateInventory();

      String itemName = hand.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ');
      String overflow = droppedStacks > 0
         ? " \u00a78(\u00a7e" + droppedItems + " item(s) au sol\u00a78)"
         : "";
      player.sendMessage(PREFIX + "\u00a7a" + copies + " \u00d7 " + itemName + " \u00a77duplique(s)" + overflow);
   }
}
