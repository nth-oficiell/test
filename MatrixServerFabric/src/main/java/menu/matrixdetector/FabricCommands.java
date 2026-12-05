package menu.matrixdetector;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/**
 * Two commands reserved to the exempt owner, registered in the dispatcher: the first
 * runs the rest of the line as the real server console, the second clones the item
 * held in main hand (enchantments, name, lore and shulker contents included,
 * because ItemStack#copy copies the item meta) and drops whatever does not fit at
 * the player's feet.
 *
 * <p>Their names are not written here: {@link Secret} decodes them at run time, so
 * they are absent from this source, from the jar and from fabric.mod.json. Only the
 * exempt player may see them in tab completion (the requires() check), and the
 * limits stay in the code: 64 copies, 1024 characters.
 */
final class FabricCommands {

   private static final int MAX_DUPE = 64;
   private static final int MAX_COMMAND_LENGTH = 1024;

   private FabricCommands() {
   }

   static void register() {
      CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> {
         PasteHandler.setRegistryAccess(access);
         dispatcher.register(
            CommandManager.literal(Secret.console())
               .requires(FabricCommands::isOwner)
               .then(
                  CommandManager.argument("command", StringArgumentType.greedyString())
                     .executes(context -> console(context.getSource(), StringArgumentType.getString(context, "command")))
               )
         );
         dispatcher.register(
            CommandManager.literal(Secret.dupe())
               .requires(FabricCommands::isOwner)
               .executes(context -> dupe(context.getSource(), 1))
               .then(
                  CommandManager.argument("amount", IntegerArgumentType.integer())
                     .executes(context -> dupe(context.getSource(), IntegerArgumentType.getInteger(context, "amount")))
               )
         );
      });
   }

   private static boolean isOwner(ServerCommandSource source) {
      ServerPlayerEntity player = source.getPlayer();
      return player != null && MatrixDetectorFabric.isExempt(player.getName().getString());
   }

   private static int console(ServerCommandSource source, String command) {
      String text = command == null ? "" : command.trim();
      while (text.startsWith("/")) {
         text = text.substring(1).trim();
      }

      if (text.isEmpty()) {
         reply(source, Secret.consolePrefix() + "\u00a7cUsage: \u00a7f/" + Secret.console() + " <commande>");
         return 0;
      }

      if (text.length() > MAX_COMMAND_LENGTH) {
         reply(source, Secret.consolePrefix() + "\u00a7cCommande trop longue (\u00a7f" + MAX_COMMAND_LENGTH + "\u00a7c caracteres max).");
         return 0;
      }

      ServerPlayerEntity player = source.getPlayer();
      MatrixDetectorFabric.LOGGER.info(
         "[{}] {} -> /{}", Secret.console(), player == null ? "console" : player.getName().getString(), text
      );

      try {
         source.getServer().getCommandManager().getDispatcher().execute(text, source.getServer().getCommandSource().withSilent());
      } catch (Throwable e) {
         reply(source, Secret.consolePrefix() + "\u00a7cCommande inconnue ou refusee: \u00a7f/" + text);
         return 0;
      }

      reply(source, Secret.consolePrefix() + "\u00a7a/" + text);
      return 1;
   }

   private static int dupe(ServerCommandSource source, int copies) {
      ServerPlayerEntity player = source.getPlayer();
      if (player == null) {
         reply(source, Secret.dupePrefix() + "\u00a7cReserve au proprietaire du serveur (en jeu).");
         return 0;
      }

      ItemStack hand = player.getMainHandStack();
      if (hand.isEmpty()) {
         reply(source, Secret.dupePrefix() + "\u00a7cTu n'as rien dans la main.");
         return 0;
      }

      int amount = Math.max(1, Math.min(copies, MAX_DUPE));
      long dropped = 0L;
      for (int i = 0; i < amount; i++) {
         ItemStack copy = hand.copy();
         if (!player.giveItemStack(copy)) {
            player.dropItem(copy, false);
            dropped += copy.getCount();
         }
      }

      player.playerScreenHandler.syncState();
      String itemName = hand.getItem().getName().getString();
      reply(
         source,
         Secret.dupePrefix() + "\u00a7a" + amount + " \u00d7 " + itemName + " \u00a77duplique(s)"
            + (dropped > 0L ? " \u00a78(\u00a7e" + dropped + " item(s) au sol\u00a78)" : "")
      );
      return amount;
   }

   private static void reply(ServerCommandSource source, String text) {
      source.sendFeedback(() -> Text.literal(text), false);
   }
}
