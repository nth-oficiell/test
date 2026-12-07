package com.matrix.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The Auto Builder's schematic session, remembered between launches: where the
 * origin was, the rotation and mirror in use, the schematic that was selected
 * and the build queue.
 *
 * Without it every restart dropped the origin back on the player's feet, so a
 * build resumed on the wrong spot and a queue of schematics was lost. The file
 * lives next to the module config (config/matrixclient/autobuilder-schematic.json).
 */
public final class SchematicSessionState {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final String FILE_NAME = "autobuilder-schematic.json";

   private final Path file;
   private final List<String> queue = new ArrayList<>();
   private boolean hasOrigin;
   private int originX;
   private int originY;
   private int originZ;
   private int rotation;
   private int mirror;
   private String loadedFile = "";
   private String lastWritten;

   private SchematicSessionState(Path file) {
      this.file = file;
   }

   public static SchematicSessionState load() {
      Path directory = configDirectory();
      SchematicSessionState state = new SchematicSessionState(directory.resolve(FILE_NAME));
      try {
         if (!Files.exists(state.file)) {
            return state;
         }
         JsonElement rootElement = JsonParser.parseString(Files.readString(state.file, StandardCharsets.UTF_8));
         if (!rootElement.isJsonObject()) {
            return state;
         }
         JsonObject root = rootElement.getAsJsonObject();
         if (root.has("origin") && root.get("origin").isJsonObject()) {
            JsonObject origin = root.getAsJsonObject("origin");
            state.hasOrigin = true;
            state.originX = intOr(origin, "x", 0);
            state.originY = intOr(origin, "y", 0);
            state.originZ = intOr(origin, "z", 0);
         }
         state.rotation = Math.max(0, Math.min(3, intOr(root, "rotation", 0)));
         state.mirror = Math.max(0, Math.min(2, intOr(root, "mirror", 0)));
         if (root.has("loaded") && root.get("loaded").isJsonPrimitive()) {
            state.loadedFile = root.get("loaded").getAsString();
         }
         if (root.has("queue") && root.get("queue").isJsonArray()) {
            JsonArray names = root.getAsJsonArray("queue");
            for (JsonElement name : names) {
               if (name.isJsonPrimitive()) {
                  state.enqueue(name.getAsString());
               }
            }
         }
      } catch (Exception ignored) {
         // A damaged file just means a fresh session; never block the client on it.
      }
      return state;
   }

   private static Path configDirectory() {
      try {
         return FabricLoader.getInstance().getConfigDir().resolve("matrixclient");
      } catch (Throwable e) {
         return Path.of(System.getProperty("user.dir"), "config", "matrixclient");
      }
   }

   private static int intOr(JsonObject object, String key, int fallback) {
      try {
         return object.has(key) && object.get(key).isJsonPrimitive() ? object.get(key).getAsInt() : fallback;
      } catch (Exception e) {
         return fallback;
      }
   }

   public void save() {
      try {
         JsonObject root = new JsonObject();
         if (this.hasOrigin) {
            JsonObject origin = new JsonObject();
            origin.addProperty("x", this.originX);
            origin.addProperty("y", this.originY);
            origin.addProperty("z", this.originZ);
            root.add("origin", origin);
         }
         root.addProperty("rotation", this.rotation);
         root.addProperty("mirror", this.mirror);
         root.addProperty("loaded", this.loadedFile);
         JsonArray names = new JsonArray();
         for (String name : this.queue) {
            names.add(name);
         }
         root.add("queue", names);
         String text = GSON.toJson(root);
         if (text.equals(this.lastWritten)) {
            return;
         }
         Files.createDirectories(this.file.getParent());
         Files.writeString(this.file, text, StandardCharsets.UTF_8);
         this.lastWritten = text;
      } catch (Exception ignored) {
      }
   }

   public boolean hasOrigin() {
      return this.hasOrigin;
   }

   public int originX() {
      return this.originX;
   }

   public int originY() {
      return this.originY;
   }

   public int originZ() {
      return this.originZ;
   }

   public void setOrigin(int originX, int originY, int originZ) {
      this.hasOrigin = true;
      this.originX = originX;
      this.originY = originY;
      this.originZ = originZ;
   }

   public int rotation() {
      return this.rotation;
   }

   public void setRotation(int rotation) {
      this.rotation = rotation;
   }

   public int mirror() {
      return this.mirror;
   }

   public void setMirror(int mirror) {
      this.mirror = mirror;
   }

   public String loadedFile() {
      return this.loadedFile;
   }

   public void setLoadedFile(String loadedFile) {
      this.loadedFile = loadedFile == null ? "" : loadedFile;
   }

   public void enqueue(String name) {
      if (name != null && !name.isBlank() && !this.queue.contains(name)) {
         this.queue.add(name);
      }
   }

   /** Drops the current schematic and returns the next queued name, or null when the queue runs dry. */
   public String pollNext(String current) {
      while (!this.queue.isEmpty()) {
         String next = this.queue.remove(0);
         if (current != null && next.equals(current)) {
            continue;
         }
         return next;
      }
      return null;
   }

   public int queueSize() {
      return this.queue.size();
   }

   public List<String> queue() {
      return List.copyOf(this.queue);
   }

   public void clearQueue() {
      this.queue.clear();
   }
}
