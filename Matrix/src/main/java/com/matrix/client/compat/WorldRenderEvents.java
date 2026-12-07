package com.matrix.client.compat;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import org.joml.Matrix4f;

/**
 * Experimental 26.1.2 build: world rendering is disabled, so these hooks are recorded but never
 * fired. They keep the call sites source-compatible with the 1.21.11 event shape.
 */
public final class WorldRenderEvents {
   public interface StartMain {
      void onStartMain(WorldRenderContext context);
   }

   public interface EndExtraction {
      void onEndExtraction(WorldRenderContext context);
   }

   public interface EndMain {
      void onEndMain(WorldRenderContext context);
   }

   public interface AfterEntities {
      void onAfterEntities(WorldRenderContext context);
   }

   public interface WorldRenderContext {
      Frustum frustum();

      Matrix4f matrices();

      SubmitNodeCollector commandQueue();
   }

   public static final Event<StartMain> START_MAIN = new Event<>();
   public static final Event<EndExtraction> END_EXTRACTION = new Event<>();
   public static final Event<EndMain> END_MAIN = new Event<>();
   public static final Event<AfterEntities> AFTER_ENTITIES = new Event<>();

   private WorldRenderEvents() {
   }

   public static final class Event<T> {
      public void register(T listener) {
      }
   }
}
