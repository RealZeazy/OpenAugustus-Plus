package net.minecraft.client.resources.expression;

public class Parameters implements IParameters {
   private ExpressionType[] parameterTypes;

   public Parameters(ExpressionType[] expressionTypes) {
      this.parameterTypes = expressionTypes;
   }

   @Override
   public ExpressionType[] getParameterTypes(IExpression[] expressions) {
      return this.parameterTypes;
   }
}
