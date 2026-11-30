package menu.matrixdetector;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.ChatColor;

/**
 * Bounded ring buffer of console lines, each with a monotonically increasing
 * sequence so the web panel only receives what it has not seen yet.
 */
final class ConsoleBuffer {

   private final int capacity;
   private final ArrayDeque<Entry> entries = new ArrayDeque<>();
   private long sequence;

   ConsoleBuffer(int capacity) {
      this.capacity = Math.max(16, capacity);
   }

   synchronized void add(String line) {
      if (line == null) {
         return;
      }
      String clean = ChatColor.stripColor(line);
      if (clean == null || clean.isBlank()) {
         return;
      }
      sequence++;
      entries.addLast(new Entry(sequence, clean));
      while (entries.size() > capacity) {
         entries.removeFirst();
      }
   }

   synchronized long sequence() {
      return sequence;
   }

   synchronized List<Entry> since(long after) {
      List<Entry> result = new ArrayList<>();
      for (Entry entry : entries) {
         if (entry.sequence() > after) {
            result.add(entry);
         }
      }
      return result;
   }

   record Entry(long sequence, String line) {
   }
}
