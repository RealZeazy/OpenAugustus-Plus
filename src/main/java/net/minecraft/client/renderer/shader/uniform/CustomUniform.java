package net.minecraft.client.renderer.shader.uniform;

import net.minecraft.client.renderer.shader.ProgramUniforms.Uniform;
import net.minecraft.client.renderer.shader.ProgramUniforms;
import net.minecraft.client.renderer.shader.SMCLog;
import net.minecraft.client.resources.expression.IExpression;

public class CustomUniform {
   private final String name;
   private final UniformType type;
   private final IExpression expression;
   private final Uniform shaderUniform;

   public void update() {
      if (this.shaderUniform.isDefined()) {
         try {
            this.type.updateUniform(this.expression, this.shaderUniform);
         } catch (RuntimeException e) {
            SMCLog.severe("Error updating custom uniform: " + this.shaderUniform.getName());
            SMCLog.severe(e.getClass().getName() + ": " + e.getMessage());
            this.shaderUniform.disable();
            SMCLog.severe("Custom uniform disabled: " + this.shaderUniform.getName());
         }
      }
   }

   public IExpression getExpression() {
      return this.expression;
   }

   public UniformType getType() {
      return this.type;
   }

   public Uniform getShaderUniform() {
      return this.shaderUniform;
   }

   public String getName() {
      return this.name;
   }

   @Override
   public String toString() {
      return this.type.name().toLowerCase() + " " + this.name;
   }

   public CustomUniform(ProgramUniforms layout, String name, UniformType type, IExpression expression) {
      this.name = name;
      this.type = type;
      this.expression = expression;
      this.shaderUniform = layout.declare(name, type.storage);
   }
}
