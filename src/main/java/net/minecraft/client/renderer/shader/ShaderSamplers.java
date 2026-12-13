package net.minecraft.client.renderer.shader;

import net.minecraft.client.renderer.shader.ProgramUniforms.Type;
import net.minecraft.client.renderer.shader.ProgramUniforms.Uniform;

final class ShaderSamplers {
   private final ProgramUniforms layout;
   private final Uniform[] surface;
   private final Uniform[] screen;
   private final Uniform[] colors;
   private final Uniform[] extraColors;
   private final Uniform[] auxiliary;
   private final Uniform[] shadowDepth;
   private final Uniform[] shadowColors;
   private final Uniform tex;
   private final Uniform shadow;
   private final Uniform waterShadow;
   private final Uniform depth;
   private final Uniform depth0;
   private final Uniform depth1;
   private final Uniform depth2;
   private final Uniform shadowColor;

   ShaderSamplers(ProgramUniforms layout) {
      this.layout = layout;
      this.surface = group("texture", "lightmap", "normals", "specular");
      this.screen = group("gcolor", "gdepth", "gnormal", "composite");
      this.colors = group("colortex0", "colortex1", "colortex2", "colortex3");
      this.extraColors = group("colortex4", "colortex5", "colortex6", "colortex7");
      this.auxiliary = group("gaux1", "gaux2", "gaux3", "gaux4");
      this.shadowDepth = group("shadowtex0", "shadowtex1");
      this.shadowColors = group("shadowcolor0", "shadowcolor1", "noisetex");
      this.tex = layout.declare("tex", Type.INT);
      this.shadow = layout.declare("shadow", Type.INT);
      this.waterShadow = layout.declare("watershadow", Type.INT);
      this.depth = layout.declare("gdepthtex", Type.INT);
      this.depth0 = layout.declare("depthtex0", Type.INT);
      this.depth1 = layout.declare("depthtex1", Type.INT);
      this.depth2 = layout.declare("depthtex2", Type.INT);
      this.shadowColor = layout.declare("shadowcolor", Type.INT);
   }

   private Uniform[] group(String... names) {
      Uniform[] group = new Uniform[names.length];
      for (int i = 0; i < names.length; ++i) {
         group[i] = this.layout.declare(names[i], Type.INT);
      }
      return group;
   }

   private static void assign(Uniform[] group, int unit) {
      for (Uniform uniform : group) uniform.setValue(unit++);
   }

   void bind(ProgramStage stage, boolean water, boolean custom, boolean deferred) {
      if (stage == ProgramStage.NONE) return;
      boolean screenPass = stage == ProgramStage.COMPOSITE || stage == ProgramStage.DEFERRED;
      boolean useAux = screenPass || custom || (stage == ProgramStage.GBUFFERS && deferred);
      // Validation can run before the last program has established the pack's buffer requirements.
      if (!this.layout.updateSamplers(stage, water, useAux)) return;

      if (screenPass) {
         assign(this.screen, 0);
         assign(this.colors, 0);
         assign(this.extraColors, 7);
         this.depth.setValue(6);
         this.depth2.setValue(12);
      } else {
         assign(this.surface, 0);
      }
      if (stage == ProgramStage.SHADOW) {
         this.tex.setValue(0);
      } else {
         this.depth0.setValue(6);
         this.depth1.setValue(11);
      }
      if (useAux) assign(this.auxiliary, 7);
      this.shadow.setValue(water ? 5 : 4);
      this.waterShadow.setValue(4);
      assign(this.shadowDepth, 4);
      this.shadowColor.setValue(13);
      assign(this.shadowColors, 13);
   }
}
