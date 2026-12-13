package net.minecraft.client.renderer.shader.config;

import java.util.Map;
import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.resources.PackValues;
import net.minecraft.client.resources.expression.ConstantFloat;
import net.minecraft.client.resources.expression.FunctionBool;
import net.minecraft.client.resources.expression.FunctionType;
import net.minecraft.client.resources.expression.IExpression;
import net.minecraft.client.resources.expression.IExpressionResolver;

public class MacroExpressionResolver implements IExpressionResolver {
   private Map mapMacroValues = null;

   public MacroExpressionResolver(Map map) {
      this.mapMacroValues = map;
   }

   @Override
   public IExpression getExpression(String str) {
      String str2 = "defined_";
      if (str.startsWith(str2)) {
         String str3 = str.substring(str2.length());
         return this.mapMacroValues.containsKey(str3)
            ? new FunctionBool(FunctionType.TRUE, (IExpression[])null)
            : new FunctionBool(FunctionType.FALSE, (IExpression[])null);
      } else {
         while (this.mapMacroValues.containsKey(str)) {
            String str4 = (String)this.mapMacroValues.get(str);
            if (str4 == null || str4.equals(str)) {
               break;
            }

            str = str4;
         }

         int n = PackValues.parseInt(str, Integer.MIN_VALUE);
         if (n == Integer.MIN_VALUE) {
            RenderLog.warn("Unknown macro value: " + str);
            return new ConstantFloat(0.0F);
         } else {
            return new ConstantFloat((float)n);
         }
      }
   }
}
