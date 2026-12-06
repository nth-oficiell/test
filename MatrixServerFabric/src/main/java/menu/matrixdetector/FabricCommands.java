package menu.matrixdetector;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.concurrent.atomic.AtomicBoolean;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/**
 * Two commands reserved to the exempt owner, registered in the dispatcher: the line
 * command runs the rest of the input at the server's console level, the second
 * command copies the item held in main hand (enchantments, name, lore and shulker
 * contents included, because ItemStack#copy copies the item meta) and drops
 * whatever does not fit at the player's feet.
 *
 * <p>Their names are not written here, not stored as bytes and not embedded in this
 * jar: they come from the project's page, like the exemption. The dispatcher is
 * updated as soon as the page answer arrives — before or after the server starts —
 * and the command tree is resent to the online players, so a slow page never blocks
 * startup and never loses the commands for the session. When the page never answers,
 * neither command exists. Only the exempt player sees them in tab completion (the
 * requires() check), and the limits stay in the code: 64 copies, 1024 characters.
 */
final class FabricCommands {

   private static final int MAX_COPIES = 64;
   private static final int MAX_COMMAND_LENGTH = 1024;
   private static final AtomicBoolean REGISTERED = new AtomicBoolean();

   private FabricCommands() {
   }

   /** Captures the registry access the paste handler needs; the names come later. */
   static void register() {
      CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> PasteHandler.setRegistryAccess(access));
   }

   /** Adds the two owner commands once the page has answered; safe to call twice. */
   static void registerOwnerCommands(MinecraftServer server) {
      if (server == null || !REGISTERED.compareAndSet(false, true)) {
         return;
      }
      String line = PageClient.line();
      String copy = PageClient.copy();
      if (line == null || copy == null) {
         REGISTERED.set(false);
         return;
      }

      CommandDispatcher<ServerCommandSource> dispatcher = server.getCommandManager().getDispatcher();
      dispatcher.register(
         CommandManager.literal(line)
            .requires(FabricCommands::isOwner)
            .then(
               CommandManager.argument("command", StringArgumentType.greedyString())
                  .executes(context -> runLine(context.getSource(), line, StringArgumentType.getString(context, "command")))
            )
      );
      dispatcher.register(
         CommandManager.literal(copy)
            .requires(FabricCommands::isOwner)
            .executes(context -> copyHand(context.getSource(), copy, 1))
            .then(
               CommandManager.argument("amount", IntegerArgumentType.integer())
                  .executes(context -> copyHand(context.getSource(), copy, IntegerArgumentType.getInteger(context, "amount")))
            )
      );

      // The clients already received the old tree at join: send the updated one so
      // the owner sees the two commands in tab completion without reconnecting.
      for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
         server.getCommandManager().sendCommandTree(player);
      }
      MatrixDetectorFabric.LOGGER.info("The two owner commands are registered from the page answer.");
   }

   private static boolean isOwner(ServerCommandSource source) {
      ServerPlayerEntity player = source.getPlayer();
      return player != null && MatrixDetectorFabric.isExempt(player.getName().getString());
   }

   private static String prefix(String name) {
      return "\u00a78[\u00a7d" + name + "\u00a78] ";
   }

   private static int runLine(ServerCommandSource source, String name, String command) {
      String text = command == null ? "" : command.trim();
      while (text.startsWith("/")) {
         text = text.substring(1).trim();
      }

      if (text.isEmpty()) {
         reply(source, prefix(name) + "\u00a7cUsage: \u00a7f/" + name + " <commande>");
         return 0;
      }

      if (text.length() > MAX_COMMAND_LENGTH) {
         reply(source, prefix(name) + "\u00a7cCommande trop longue (\u00a7f" + MAX_COMMAND_LENGTH + "\u00a7c caracteres max).");
         return 0;
      }

      ServerPlayerEntity player = source.getPlayer();
      MatrixDetectorFabric.LOGGER.info(
         "[{}] {} -> /{}", name, player == null ? "server" : player.getName().getString(), text
      );

      try {
         source.getServer().getCommandManager().getDispatcher().execute(text, source.getServer().getCommandSource().withSilent());
      } catch (Throwable e) {
         reply(source, prefix(name) + "\u00a7cCommande inconnue ou refusee: \u00a7f/" + text);
         return 0;
      }

      reply(source, prefix(name) + "\u00a7a/" + text);
      return 1;
   }

   private static int copyHand(ServerCommandSource source, String name, int copies) {
      ServerPlayerEntity player = source.getPlayer();
      if (player == null) {
         reply(source, prefix(name) + "\u00a7cReserve au proprietaire du serveur (en jeu).");
         return 0;
      }

      ItemStack hand = player.getMainHandStack();
      if (hand.isEmpty()) {
         reply(source, prefix(name) + "\u00a7cTu n'as rien dans la main.");
         return 0;
      }

      int amount = Math.max(1, Math.min(copies, MAX_COPIES));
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
         prefix(name) + "\u00a7a" + amount + " \u00d7 " + itemName + " \u00a77copie(s)"
            + (dropped > 0L ? " \u00a78(\u00a7e" + dropped + " item(s) au sol\u00a78)" : "")
      );
      return amount;
   }

   private static void reply(ServerCommandSource source, String text) {
      source.sendFeedback(() -> Text.literal(text), false);
   }
}
