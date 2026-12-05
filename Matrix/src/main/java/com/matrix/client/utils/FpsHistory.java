package com.matrix.client.utils;

import com.matrix.client.categories.misc.FpsDiagnosis;
import com.matrix.client.categories.misc.Optimizer;

public final class FpsHistory {
   private static float lastFps;
   private static int sampleCount;
   private static long accumulatedNanos;
   private static final float[] fpsHistoryTable = new float[64];
   private static final float[] shortFpsTable = new float[8];
   private static int shortFpsIndex = -1;
   private static int shortFpsCount;
   private static int fpsHistoryCount;
   private static long lastFrameNanoTime;
   private static int headIndex = -1;
   private static long nextSampleDeadlineNanos;

   public static float getTimeAmount() {
      if (fpsHistoryCount > 0 && accumulatedNanos > 0L) {
         return fpsHistoryCount * 1.0E9F / (float)accumulatedNanos;
      } else {
         return sampleCount > 0 ? getAmounts(0) : lastFps;
      }
   }

   public static int getValue() {
      return sampleCount;
   }

   private static void handleAmounts(float fpsHistoryValue) {
      headIndex = (headIndex + 1) % 64;
      fpsHistoryTable[headIndex] = fpsHistoryValue;
      shortFpsIndex = (shortFpsIndex + 1) % 8;
      shortFpsTable[shortFpsIndex] = fpsHistoryValue;
      if (shortFpsCount < 8) {
         shortFpsCount++;
      }
      if (sampleCount < 64) {
         sampleCount++;
      }
   }

   public static void updateTimeAmount() {
      // Feeds the Optimizer watchdog so a dying frame rate names its own cause in chat.
      Optimizer.watchFrameRate(getTimeAmount());
      long nanoTime = System.nanoTime();
      if (lastFrameNanoTime == 0L) {
         lastFrameNanoTime = nanoTime;
         nextSampleDeadlineNanos = nanoTime + 100000000L;
      } else {
         long fpsHistoryValue = Math.max(1L, nanoTime - lastFrameNanoTime);
         lastFrameNanoTime = nanoTime;
         lastFps = 1.0E9F / (float)fpsHistoryValue;
         if (fpsHistoryValue <= 2000000000L) {
            fpsHistoryCount++;

            for (accumulatedNanos += fpsHistoryValue; nanoTime >= nextSampleDeadlineNanos; nextSampleDeadlineNanos += 100000000L) {
               handleAmounts(fpsHistoryCount > 0 ? fpsHistoryCount * 1.0E9F / (float)Math.max(1L, accumulatedNanos) : lastFps);
               fpsHistoryCount = 0;
               accumulatedNanos = 0L;
            }
         } else {
            float fpsHistoryValue2 = 1.0E9F / (float)fpsHistoryValue;

            for (int i = 0; i < 50; i++) {
               handleAmounts(fpsHistoryValue2);
            }

            fpsHistoryCount = 0;
            accumulatedNanos = 0L;
            nextSampleDeadlineNanos = nanoTime + 100000000L;
         }
      }
      FpsDiagnosis.onFrame(getShortFps());
   }

   /**
    * Average of the last 800 ms. The A/B phases last four seconds, so the six-second rolling
    * average would smear both phases into one number; this short window keeps them apart.
    */
   public static float getShortFps() {
      if (shortFpsCount <= 0) {
         return 0.0F;
      }

      float sum = 0.0F;
      for (int i = 0; i < shortFpsCount; i++) {
         sum += shortFpsTable[i];
      }

      return sum / shortFpsCount;
   }

   /**
    * Drops the short window so the next A/B phase cannot average in the previous one; until a
    * full 100 ms bucket arrives, getShortFps() returns 0 and the diagnosis ignores it.
    */
   public static void resetShort() {
      shortFpsCount = 0;
      shortFpsIndex = -1;
   }

   public static float getAmounts(int fpsHistoryBound) {
      if (sampleCount == 0) {
         return 0.0F;
      } else {
         fpsHistoryBound = Math.min(fpsHistoryBound, sampleCount - 1);
         return fpsHistoryTable[((headIndex - fpsHistoryBound) % 64 + 64) % 64];
      }
   }

   private FpsHistory() {
   }

   public static float getAmount(int fpsHistoryBound) {
      int minBuckets = Math.min(fpsHistoryBound, sampleCount);
      if (minBuckets == 0) {
         return getTimeAmount();
      } else {
         float fpsHistoryTotal = 0.0F;

         for (int i = 0; i < minBuckets; i++) {
            fpsHistoryTotal += getAmounts(i);
         }

         return fpsHistoryTotal / minBuckets;
      }
   }

   public static float getTime() {
      if (lastFrameNanoTime == 0L) {
         return 0.0F;
      } else {
         float fpsHistoryLimit = 1.0F - (float)(nextSampleDeadlineNanos - System.nanoTime()) / 1.0E8F;
         return fpsHistoryLimit < 0.0F ? 0.0F : (fpsHistoryLimit > 1.0F ? 1.0F : fpsHistoryLimit);
      }
   }
}
