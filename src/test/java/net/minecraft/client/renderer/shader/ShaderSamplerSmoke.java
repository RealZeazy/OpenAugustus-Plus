package net.minecraft.client.renderer.shader;

import org.lwjgl.opengl.GL20;

public final class ShaderSamplerSmoke {
   private ShaderSamplerSmoke() {
   }

   public static void check(int program) {
      ProgramUniforms layout = new ProgramUniforms();
      ShaderSamplers samplers = new ShaderSamplers(layout);
      layout.setProgram(program);
      samplers.bind(ProgramStage.SHADOW, false, false, true);
      expect(program, "shadow", 4);
      expect(program, "gaux1", 0);
      expect(program, "noisetex", 15);
      samplers.bind(ProgramStage.GBUFFERS, true, false, true);
      expect(program, "shadow", 5);
      expect(program, "gaux1", 7);
      expect(program, "depthtex1", 11);
      expect(program, "depthtex2", 0);
      samplers.bind(ProgramStage.DEFERRED, false, false, true);
      expect(program, "depthtex2", 12);
      expect(program, "colortex7", 10);
      samplers.bind(ProgramStage.COMPOSITE, true, false, false);
      expect(program, "shadow", 5);
      expect(program, "colortex7", 10);
   }

   private static void expect(int program, String name, int unit) {
      int location = GL20.glGetUniformLocation(program, name);
      if (location < 0 || GL20.glGetUniformi(program, location) != unit) {
         throw new AssertionError(name + " should use texture unit " + unit);
      }
   }
}
