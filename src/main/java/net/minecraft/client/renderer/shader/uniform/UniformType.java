package net.minecraft.client.renderer.shader.uniform;

import java.util.Locale;
import net.minecraft.client.renderer.shader.ProgramUniforms.Type;
import net.minecraft.client.renderer.shader.ProgramUniforms.Uniform;
import net.minecraft.client.resources.expression.ExpressionType;
import net.minecraft.client.resources.expression.IExpression;
import net.minecraft.client.resources.expression.IExpressionBool;
import net.minecraft.client.resources.expression.IExpressionFloat;
import net.minecraft.client.resources.expression.IExpressionFloatArray;

public enum UniformType {
   BOOL(Type.INT, ExpressionType.BOOL),
   INT(Type.INT, ExpressionType.FLOAT),
   FLOAT(Type.FLOAT, ExpressionType.FLOAT),
   VEC2(Type.VEC2, ExpressionType.FLOAT_ARRAY),
   VEC3(Type.VEC3, ExpressionType.FLOAT_ARRAY),
   VEC4(Type.VEC4, ExpressionType.FLOAT_ARRAY);

   final Type storage;
   private final ExpressionType expressionType;

   UniformType(Type storage, ExpressionType expressionType) {
      this.storage = storage;
      this.expressionType = expressionType;
   }

   public static UniformType parse(String name) {
      for (UniformType type : values()) {
         if (type.name().toLowerCase(Locale.ROOT).equals(name)) {
            return type;
         }
      }
      return null;
   }

   public boolean matchesExpressionType(ExpressionType expressionType) {
      return this.expressionType == expressionType;
   }

   public void updateUniform(IExpression expression, Uniform uniform) {
      switch (this) {
         case BOOL:
            uniform.setValue(((IExpressionBool)expression).eval() ? 1 : 0);
            return;
         case INT:
            uniform.setValue((int)((IExpressionFloat)expression).eval());
            return;
         case FLOAT:
            uniform.setValue(((IExpressionFloat)expression).eval());
            return;
         default:
            float[] vector = ((IExpressionFloatArray)expression).eval();
            if (vector.length != this.storage.width) {
               throw new IllegalArgumentException(uniform.getName() + " expects " + this + ", got " + vector.length + " components");
            }
            if (this == VEC2) {
               uniform.setValue(vector[0], vector[1]);
            } else if (this == VEC3) {
               uniform.setValue(vector[0], vector[1], vector[2]);
            } else {
               uniform.setValue(vector[0], vector[1], vector[2], vector[3]);
            }
      }
   }
}
