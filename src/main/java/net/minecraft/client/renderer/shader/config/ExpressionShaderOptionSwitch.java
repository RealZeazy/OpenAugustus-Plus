package net.minecraft.client.renderer.shader.config;

import net.minecraft.client.resources.expression.ExpressionType;
import net.minecraft.client.resources.expression.IExpressionBool;

public class ExpressionShaderOptionSwitch implements IExpressionBool {
   private ShaderOptionSwitch shaderOption;

   @Override
   public boolean eval() {
      return ShaderOptionSwitch.isTrue(this.shaderOption.getValue());
   }

   @Override
   public String toString() {
      return "" + this.shaderOption;
   }

   public ExpressionShaderOptionSwitch(ShaderOptionSwitch shaderOptionSwitch) {
      this.shaderOption = shaderOptionSwitch;
   }

   @Override
   public ExpressionType getFloatValue() {
      return ExpressionType.BOOL;
   }
}
