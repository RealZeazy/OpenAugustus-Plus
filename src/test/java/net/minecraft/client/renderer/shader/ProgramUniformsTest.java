package net.minecraft.client.renderer.shader;

import java.nio.FloatBuffer;
import net.minecraft.client.renderer.shader.ProgramUniforms.Type;
import net.minecraft.client.renderer.shader.ProgramUniforms.Uniform;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class ProgramUniformsTest {
   @Test
   public void samplersFollowTheProgramAndItsLinkLifetime() {
      ProgramUniforms layout = new ProgramUniforms();
      layout.setProgram(7);
      assertTrue(layout.updateSamplers(ProgramStage.GBUFFERS, false, false));
      assertFalse(layout.updateSamplers(ProgramStage.GBUFFERS, false, false));
      layout.setProgram(91);
      assertTrue(layout.updateSamplers(ProgramStage.GBUFFERS, false, false));
      layout.setProgram(7);
      assertFalse(layout.updateSamplers(ProgramStage.GBUFFERS, false, false));
      assertTrue(layout.updateSamplers(ProgramStage.GBUFFERS, false, true));
      assertTrue(layout.updateSamplers(ProgramStage.GBUFFERS, true, true));
      assertTrue(layout.updateSamplers(ProgramStage.SHADOW, true, true));
      layout.release(7);
      assertFalse(layout.updateSamplers(ProgramStage.SHADOW, true, true));
      layout.setProgram(7);
      assertTrue(layout.updateSamplers(ProgramStage.SHADOW, true, true));
      layout.reset();
      layout.setProgram(91);
      assertTrue(layout.updateSamplers(ProgramStage.GBUFFERS, false, false));
   }

   @Test
   public void keepsValuesSeparateForSparseProgramNamesAndClearsOnRelink() {
      ProgramUniforms layout = new ProgramUniforms();
      Uniform light = layout.declare("light", Type.FLOAT);
      Uniform position = layout.declare("position", Type.IVEC2);
      Uniform color = layout.declare("color", Type.VEC4);
      Uniform matrix = layout.declare("projection", Type.MAT4);
      if (light.isDefined()) {
         throw new AssertionError("program 0 has no uniforms");
      }
      for (int id : new int[]{1, Integer.MAX_VALUE, 2, -5}) {
         layout.setProgram(id);
         light.disable();
         position.disable();
         color.disable();
         matrix.disable();
         light.setValue((float)id);
         color.setValue(1.25F, -0.0F, 2.0F, -4.25F);
         position.setValue(id, -12);
         FloatBuffer buffer = FloatBuffer.allocate(19);
         buffer.position(3);
         for (int i = 0; i < 16; i++) {
            buffer.put(i + 3, id + i);
         }
         matrix.setValue(id == 2, buffer);
         if (buffer.position() != 3) {
            throw new AssertionError("matrix moved the source cursor");
         }
         buffer.put(5, -17.0F);
      }
      for (int id : new int[]{-5, 1, 2, Integer.MAX_VALUE, 1}) {
         layout.setProgram(id);
         expect(light.component(0, 0), id);
         expect(position.component(0, 0), id);
         expect(position.component(1, 0), -12);
         expect(color.component(1, 0), -0.0F);
         expect(color.component(3, 0), -4.25F);
         expect(matrix.component(0, 2), id + (id == 2 ? 8 : 2));
         expect(matrix.component(2, 1), id + (id == 2 ? 6 : 9));
      }
      layout.reset();
      layout.setProgram(Integer.MAX_VALUE);
      expect(light.component(0, 0), -Float.MAX_VALUE);
      expect(matrix.component(2, 1), 0.0F);
   }

   private static void expect(float actual, float expected) {
      if (Float.floatToRawIntBits(actual) != Float.floatToRawIntBits(expected)) {
         throw new AssertionError(actual + " instead of " + expected);
      }
   }
}
