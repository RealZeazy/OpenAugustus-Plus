package net.minecraft.client.renderer;

public class RenderTimer {
   public long timeStartNano = 0L;
   public long timeNano = 0L;

   public void start() {
      if (FrameTimings.active && this.timeStartNano == 0L) {
         this.timeStartNano = System.nanoTime();
      }
   }

   private void reset() {
      this.timeNano = 0L;
      this.timeStartNano = 0L;
   }

   public void end() {
      if (FrameTimings.active && this.timeStartNano != 0L) {
         this.timeNano = this.timeNano + (System.nanoTime() - this.timeStartNano);
         this.timeStartNano = 0L;
      }
   }

   public static void reset(RenderTimer lagometerTimerNano) {
      lagometerTimerNano.reset();
   }
}
