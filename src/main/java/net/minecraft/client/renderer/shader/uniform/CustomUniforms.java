package net.minecraft.client.renderer.shader.uniform;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.shader.ProgramUniforms;
import net.minecraft.client.resources.expression.IExpressionCached;

public final class CustomUniforms {
   private final ProgramUniforms layout;
   private final CustomUniform[] uniforms;
   private final IExpressionCached[] expressions;

   public CustomUniforms(ProgramUniforms layout, CustomUniform[] uniforms, Map<?, ?> expressions) {
      this.layout = layout;
      this.uniforms = uniforms;
      List<IExpressionCached> cached = new ArrayList<>();
      for (Object expression : expressions.values()) {
         if (expression instanceof IExpressionCached) {
            cached.add((IExpressionCached)expression);
         }
      }
      this.expressions = cached.toArray(new IExpressionCached[cached.size()]);
   }

   public void reset() {
      this.layout.reset();
   }

   public void setProgram(int program) {
      this.layout.setProgram(program);
   }

   public void update() {
      for (IExpressionCached expression : this.expressions) {
         expression.reset();
      }
      for (CustomUniform uniform : this.uniforms) {
         uniform.update();
      }
   }
}
