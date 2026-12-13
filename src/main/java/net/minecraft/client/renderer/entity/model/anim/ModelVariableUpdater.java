package net.minecraft.client.renderer.entity.model.anim;

import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.resources.expression.ExpressionParser;
import net.minecraft.client.resources.expression.IExpressionFloat;
import net.minecraft.client.resources.expression.ParseException;

public class ModelVariableUpdater {
   private String modelVariableName;
   private String expressionText;
   private ModelVariableFloat modelVariable;
   private IExpressionFloat expression;

   public boolean initialize(IModelResolver modelResolver) {
      this.modelVariable = modelResolver.getModelVariable(this.modelVariableName);
      if (this.modelVariable == null) {
         RenderLog.warn("Model variable not found: " + this.modelVariableName);
         return false;
      } else {
         try {
            this.expression = new ExpressionParser(modelResolver).parseFloat(this.expressionText);
            return true;
         } catch (ParseException e) {
            RenderLog.warn("Error parsing expression: " + this.expressionText);
            RenderLog.warn(e.getClass().getName() + ": " + e.getMessage());
            return false;
         }
      }
   }

   public void update() {
      float f = this.expression.eval();
      this.modelVariable.setValue(f);
   }

   public ModelVariableUpdater(String str, String str2) {
      this.modelVariableName = str;
      this.expressionText = str2;
   }
}
