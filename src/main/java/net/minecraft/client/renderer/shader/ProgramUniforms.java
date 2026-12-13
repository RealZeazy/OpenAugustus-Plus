package net.minecraft.client.renderer.shader;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.nio.FloatBuffer;
import java.util.Arrays;
import org.lwjgl.opengl.ARBShaderObjects;

public final class ProgramUniforms {
   private final Int2ObjectOpenHashMap<Bindings> programs = new Int2ObjectOpenHashMap<>();
   private int count;
   private int components;
   private Bindings active;

   public enum Type {
      INT(1, true), IVEC2(2, true), IVEC4(4, true),
      FLOAT(1, false), VEC2(2, false), VEC3(3, false), VEC4(4, false), MAT4(16, false);

      public final int width;
      private final boolean integer;

      Type(int width, boolean integer) {
         this.width = width;
         this.integer = integer;
      }
   }

   public Uniform declare(String name, Type type) {
      if (this.active != null) {
         throw new IllegalStateException("Cannot extend a linked uniform layout");
      }
      Uniform uniform = new Uniform(name, type, this.count++, this.components);
      this.components += type.width;
      return uniform;
   }

   public void setProgram(int program) {
      if (this.active != null && this.active.id == program) {
         return;
      }
      Bindings bindings = this.programs.get(program);
      if (bindings == null) {
         bindings = new Bindings(program, this.count, this.components);
         this.programs.put(program, bindings);
      }
      this.active = bindings;
   }

   void release(int program) {
      Bindings removed = this.programs.remove(program);
      if (removed == this.active) this.active = null;
   }

   boolean updateSamplers(ProgramStage stage, boolean waterShadow, boolean auxiliary) {
      Bindings bindings = current();
      if (bindings.id == 0 || (bindings.samplerStage == stage
         && bindings.waterShadow == waterShadow && bindings.auxiliary == auxiliary)) {
         return false;
      }
      bindings.samplerStage = stage;
      bindings.waterShadow = waterShadow;
      bindings.auxiliary = auxiliary;
      return true;
   }

   public void reset() {
      this.programs.clear();
      this.active = null;
   }

   private Bindings current() {
      if (this.active == null) {
         this.setProgram(0);
      }
      return this.active;
   }

   // GL names are opaque. A program owns one compact range of slots, irrespective of its numeric ID.
   private static final class Bindings {
      static final int UNKNOWN = -2;
      final int id;
      final int[] locations;
      final int[] values;
      final boolean[] written;
      ProgramStage samplerStage;
      boolean waterShadow;
      boolean auxiliary;

      Bindings(int id, int count, int components) {
         this.id = id;
         this.locations = new int[count];
         Arrays.fill(this.locations, id == 0 ? -1 : UNKNOWN);
         this.values = new int[components];
         this.written = new boolean[count];
      }
   }

   public final class Uniform {
      private final String name;
      private final Type type;
      private final int slot;
      private final int offset;

      private Uniform(String name, Type type, int slot, int offset) {
         this.name = name;
         this.type = type;
         this.slot = slot;
         this.offset = offset;
      }

      public String getName() {
         return this.name;
      }

      public Type type() {
         return this.type;
      }

      private int location(Bindings bindings) {
         int location = bindings.locations[this.slot];
         if (location == Bindings.UNKNOWN) {
            location = ARBShaderObjects.glGetUniformLocationARB(bindings.id, this.name);
            bindings.locations[this.slot] = location;
         }
         return location;
      }

      public boolean isDefined() {
         return this.location(current()) >= 0;
      }

      public void disable() {
         current().locations[this.slot] = -1;
      }

      private void checkUpload() {
         if (ShaderPipeline.checkGLError(this.name) != 0) {
            this.disable();
         }
      }

      public float component(int row, int column) {
         Bindings bindings = current();
         if (!bindings.written[this.slot]) {
            if (this.type == Type.MAT4) {
               return 0.0F;
            }
            return this.type.integer ? Integer.MIN_VALUE : -Float.MAX_VALUE;
         }
         int index = this.type == Type.MAT4 ? row * 4 + column : this.type.width == 1 ? 0 : row;
         if (index < 0 || index >= this.type.width) {
            throw new IndexOutOfBoundsException(this.name + "[" + index + "]");
         }
         int bits = bindings.values[this.offset + index];
         return this.type.integer ? bits : Float.intBitsToFloat(bits);
      }

      private int update(Type expected, int x, int y, int z, int w) {
         if (this.type != expected) {
            throw new IllegalArgumentException(this.name + " expects " + this.type + ", got " + expected);
         }
         Bindings bindings = current();
         int[] values = bindings.values;
         int start = this.offset;
         int size = this.type.width;
         if (bindings.written[this.slot] && values[start] == x && (size < 2 || values[start + 1] == y)
            && (size < 3 || values[start + 2] == z) && (size < 4 || values[start + 3] == w)) {
            return -1;
         }
         bindings.written[this.slot] = true;
         values[start] = x;
         if (size >= 2) {
            values[start + 1] = y;
         }
         if (size >= 3) {
            values[start + 2] = z;
         }
         if (size == 4) {
            values[start + 3] = w;
         }
         return this.location(bindings);
      }

      public void setValue(int x) {
         int location = this.update(Type.INT, x, 0, 0, 0);
         if (location >= 0) {
            ARBShaderObjects.glUniform1iARB(location, x);
            this.checkUpload();
         }
      }

      public void setValue(int x, int y) {
         int location = this.update(Type.IVEC2, x, y, 0, 0);
         if (location >= 0) {
            ARBShaderObjects.glUniform2iARB(location, x, y);
            this.checkUpload();
         }
      }

      public void setValue(int x, int y, int z, int w) {
         int location = this.update(Type.IVEC4, x, y, z, w);
         if (location >= 0) {
            ARBShaderObjects.glUniform4iARB(location, x, y, z, w);
            this.checkUpload();
         }
      }

      public void setValue(float x) {
         int location = this.update(Type.FLOAT, Float.floatToRawIntBits(x), 0, 0, 0);
         if (location >= 0) {
            ARBShaderObjects.glUniform1fARB(location, x);
            this.checkUpload();
         }
      }

      public void setValue(float x, float y) {
         int location = this.update(Type.VEC2, Float.floatToRawIntBits(x), Float.floatToRawIntBits(y), 0, 0);
         if (location >= 0) {
            ARBShaderObjects.glUniform2fARB(location, x, y);
            this.checkUpload();
         }
      }

      public void setValue(float x, float y, float z) {
         int location = this.update(Type.VEC3, Float.floatToRawIntBits(x), Float.floatToRawIntBits(y), Float.floatToRawIntBits(z), 0);
         if (location >= 0) {
            ARBShaderObjects.glUniform3fARB(location, x, y, z);
            this.checkUpload();
         }
      }

      public void setValue(float x, float y, float z, float w) {
         int location = this.update(Type.VEC4, Float.floatToRawIntBits(x), Float.floatToRawIntBits(y),
            Float.floatToRawIntBits(z), Float.floatToRawIntBits(w));
         if (location >= 0) {
            ARBShaderObjects.glUniform4fARB(location, x, y, z, w);
            this.checkUpload();
         }
      }

      public void setValue(boolean transpose, FloatBuffer matrix) {
         if (this.type != Type.MAT4 || matrix.remaining() != 16) {
            throw new IllegalArgumentException("Expected one mat4 for " + this.name);
         }
         Bindings bindings = current();
         boolean changed = !bindings.written[this.slot];
         for (int i = 0; i < 16; i++) {
            int index = transpose ? (i & 3) * 4 + i / 4 : i;
            int bits = Float.floatToRawIntBits(matrix.get(matrix.position() + index));
            changed |= bindings.values[this.offset + i] != bits;
            bindings.values[this.offset + i] = bits;
         }
         if (changed) {
            bindings.written[this.slot] = true;
            int location = this.location(bindings);
            if (location >= 0) {
               ARBShaderObjects.glUniformMatrix4fvARB(location, transpose, matrix);
               this.checkUpload();
            }
         }
      }
   }
}
