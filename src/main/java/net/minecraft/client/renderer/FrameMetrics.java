package net.minecraft.client.renderer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.lighting.DynamicLights;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.util.FrameTimer;
import net.minecraft.util.MathHelper;

public final class FrameMetrics {
   private static String mcDebugLast = null;
   private static int fpsMinLast = 0;

   private FrameMetrics() {
   }

   public static void drawFps() {
      int debugFPS = Minecraft.getDebugFPS();
      String updates = getUpdates(Minecraft.getMinecraft().debug);
      int countActiveRenderers = Minecraft.getMinecraft().renderGlobal.getCountActiveRenderers();
      int countEntitiesRendered = Minecraft.getMinecraft().renderGlobal.getCountEntitiesRendered();
      int n = Minecraft.getMinecraft().renderGlobal.getCountTileEntitiesRendered();
      String str = debugFPS + "/" + getFpsMin() + " fps, C: " + countActiveRenderers + ", E: " + countEntitiesRendered + "+" + n + ", U: " + updates;
      Minecraft.getMinecraft().fontRendererObj.drawString(str, 2, 2, -2039584);
   }

   public static String renderSummary() {
      StringBuffer sb = new StringBuffer(32);
      if (VideoSettings.isDynamicLights()) {
         sb.append("DL: ");
         sb.append(DynamicLights.getCount());
         sb.append(", ");
      }

      sb.append("OpenAugustus Plus");
      String shaderPackName = ShaderPipeline.getShaderPackName();
      if (shaderPackName != null) {
         sb.append(", ");
         sb.append(shaderPackName);
      }

      return sb.toString();
   }

   private static String getUpdates(String str) {
      int n = str.indexOf(40);
      if (n < 0) {
         return "";
      } else {
         int n2 = str.indexOf(32, n);
         return n2 < 0 ? "" : str.substring(n + 1, n2);
      }
   }

   public static int getFpsMin() {
      if (Minecraft.getMinecraft().debug == mcDebugLast) {
         return fpsMinLast;
      } else {
         mcDebugLast = Minecraft.getMinecraft().debug;
         FrameTimer frameTimer2 = Minecraft.getMinecraft().getFrameTimer2();
         long[] frames = frameTimer2.getFrames();
         int index = frameTimer2.getIndex();
         int lastIndex = frameTimer2.getLastIndex();
         if (index == lastIndex) {
            return fpsMinLast;
         } else {
            int debugFPS = Minecraft.getDebugFPS();
            if (debugFPS <= 0) {
               debugFPS = 1;
            }

            long l2 = (long)(1.0 / (double)debugFPS * 1.0E9);
            long l3 = 0L;

            for (int i = MathHelper.normalizeAngle(index - 1, frames.length);
               i != lastIndex && (double)l3 < 1.0E9;
               i = MathHelper.normalizeAngle(i - 1, frames.length)
            ) {
               long l4 = frames[i];
               if (l4 > l2) {
                  l2 = l4;
               }

               l3 += l4;
            }

            double d = (double)l2 / 1.0E9;
            fpsMinLast = (int)(1.0 / d);
            return fpsMinLast;
         }
      }
   }
}
