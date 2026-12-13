package net.minecraft.client.renderer.shader;

import net.minecraft.client.renderer.shader.config.ShaderMacros;
import org.junit.Test;

import static org.junit.Assert.*;

public class ShaderContextTest {
   @Test
   public void replacesDriverDefinesAndExtensionsWithoutGlCalls() {
      try {
         String[] names = {"GL_EXT_first"};
         ShaderMacros.setContext("4.6.0 Driver", "4.60", "NVIDIA Corporation", "GeForce", names);
         names[0] = "changed";
         String first = ShaderMacros.getFixedMacroLines();
         assertTrue(first.startsWith("#define MC_VERSION 10809\n#define MC_GL_VERSION 460\n#define MC_GLSL_VERSION 460\n"));
         assertTrue(first.contains("#define MC_GL_RENDERER_GEFORCE\n"));
         assertEquals("MC_GL_EXT_first", ShaderMacros.getExtensions()[0].getName());

         ShaderMacros.setContext("3.3.12 Mesa", "1.20", "Intel", "Mesa", new String[0]);
         String second = ShaderMacros.getFixedMacroLines();
         assertTrue(second.contains("#define MC_GL_VERSION 339\n#define MC_GLSL_VERSION 120\n"));
         assertTrue(second.contains("#define MC_GL_VENDOR_INTEL\n"));
         assertFalse(second.contains("GEFORCE"));
         assertEquals(0, ShaderMacros.getExtensions().length);
      } finally {
         ShaderMacros.setContext(null, null, null, null, new String[0]);
      }
   }
}
