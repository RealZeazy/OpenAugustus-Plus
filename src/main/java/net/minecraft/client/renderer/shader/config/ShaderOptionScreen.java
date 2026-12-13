package net.minecraft.client.renderer.shader.config;

import net.minecraft.client.renderer.shader.ShaderPipeline;

public class ShaderOptionScreen extends ShaderOption {

   @Override
   public String getDescriptionText() {
      return ShaderPipeline.translate("screen." + this.getName() + ".comment", (String)null);
   }

   public ShaderOptionScreen(String str) {
      super(str, (String)null, (String)null, new String[0], (String)null, (String)null);
   }

   @Override
   public String getNameText() {
      return ShaderPipeline.translate("screen." + this.getName(), this.getName());
   }
}
