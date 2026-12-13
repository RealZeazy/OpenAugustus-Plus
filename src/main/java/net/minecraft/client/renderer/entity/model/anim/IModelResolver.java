package net.minecraft.client.renderer.entity.model.anim;

import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.resources.expression.IExpressionResolver;

public interface IModelResolver extends IExpressionResolver {
   ModelVariableFloat getModelVariable(String str);

   ModelRenderer getModelRenderer(String str);
}
