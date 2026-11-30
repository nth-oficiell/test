package menu.matrixdetector;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * Taps the server log so the web panel behaves like a real console, including
 * the output of the commands it dispatches. Uses the log4j2 core appender when
 * available (Paper/Spigot) and falls back to a JUL handler.
 */
final class ConsoleTap {

   private final ConsoleBuffer buffer;

   private Object log4jLogger;
   private Object appender;
   private Logger julLogger;
   private Handler julHandler;

   ConsoleTap(ConsoleBuffer buffer) {
      this.buffer = buffer;
   }

   void install() {
      if (installLog4j()) {
         return;
      }
      installJul();
   }

   void uninstall() {
      try {
         if (log4jLogger != null && appender != null) {
            Class<?> appenderClass = Class.forName("org.apache.logging.log4j.core.Appender");
            log4jLogger.getClass().getMethod("removeAppender", appenderClass).invoke(log4jLogger, appender);
         }
      } catch (Throwable ignored) {
         // Logging backend went away, nothing to clean.
      }
      log4jLogger = null;
      appender = null;
      if (julLogger != null && julHandler != null) {
         julLogger.removeHandler(julHandler);
      }
      julLogger = null;
      julHandler = null;
   }

   private boolean installLog4j() {
      try {
         ClassLoader loader = getClass().getClassLoader();
         Class<?> appenderClass = Class.forName("org.apache.logging.log4j.core.Appender", false, loader);
         Class<?> eventClass = Class.forName("org.apache.logging.log4j.core.LogEvent", false, loader);
         Class<?> messageClass = Class.forName("org.apache.logging.log4j.message.Message", false, loader);
         Method getMessage = eventClass.getMethod("getMessage");
         Method getFormattedMessage = messageClass.getMethod("getFormattedMessage");

         Object proxy = Proxy.newProxyInstance(loader, new Class<?>[] {appenderClass}, (self, method, args) -> {
            switch (method.getName()) {
               case "append" -> {
                  if (args != null && args.length == 1 && args[0] != null) {
                     Object message = getMessage.invoke(args[0]);
                     if (message != null) {
                        Object text = getFormattedMessage.invoke(message);
                        if (text instanceof String line) {
                           accept(line);
                        }
                     }
                  }
                  return null;
               }
               case "getName" -> {
                  return "MatrixDetectorPanel";
               }
               case "isStarted" -> {
                  return true;
               }
               case "equals" -> {
                  return self == args[0];
               }
               case "hashCode" -> {
                  return System.identityHashCode(self);
               }
               case "toString" -> {
                  return "MatrixDetectorPanelAppender";
               }
               default -> {
                  Class<?> returnType = method.getReturnType();
                  if (returnType == boolean.class) {
                     return false;
                  }
                  if (returnType == int.class) {
                     return 0;
                  }
                  if (returnType == long.class) {
                     return 0L;
                  }
                  return null;
               }
            }
         });

         Class<?> logManager = Class.forName("org.apache.logging.log4j.LogManager", false, loader);
         Object root = logManager.getMethod("getRootLogger").invoke(null);
         root.getClass().getMethod("addAppender", appenderClass).invoke(root, proxy);
         this.log4jLogger = root;
         this.appender = proxy;
         return true;
      } catch (Throwable t) {
         return false;
      }
   }

   private void installJul() {
      julLogger = Logger.getLogger("Minecraft");
      julHandler = new Handler() {
         @Override
         public void publish(LogRecord record) {
            if (record != null) {
               accept(record.getMessage());
            }
         }

         @Override
         public void flush() {
         }

         @Override
         public void close() {
         }
      };
      julLogger.addHandler(julHandler);
   }

   private void accept(String line) {
      if (line == null || line.startsWith("[panel] /") || line.contains("[MatrixDetector] [panel]")) {
         return;
      }
      buffer.add(line);
   }
}
