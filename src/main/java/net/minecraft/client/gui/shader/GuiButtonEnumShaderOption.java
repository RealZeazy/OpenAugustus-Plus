package net.minecraft.client.gui.shader;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.client.renderer.shader.config.EnumShaderOption;
import net.minecraft.client.resources.I18n;

public class GuiButtonEnumShaderOption extends GuiButton {
   private EnumShaderOption enumShaderOption = null;

   private static String getButtonText(EnumShaderOption enumShaderOption2) {
      String str = I18n.format(enumShaderOption2.getResourceKey(), new Object[0]) + ": ";
      switch (GuiButtonEnumShaderOptionSwitchMap.ORDINAL_MAP[enumShaderOption2.ordinal()]) {
         case 1:
            return str + GuiShaders.toStringAa(ShaderPipeline.configAntialiasingLevel);
         case 2:
            return str + GuiShaders.toStringOnOff(ShaderPipeline.configNormalMap);
         case 3:
            return str + GuiShaders.toStringOnOff(ShaderPipeline.configSpecularMap);
         case 4:
            return str + GuiShaders.toStringQuality(ShaderPipeline.configRenderResMul);
         case 5:
            return str + GuiShaders.toStringQuality(ShaderPipeline.configShadowResMul);
         case 6:
            return str + GuiShaders.toStringHandDepth(ShaderPipeline.configHandDepthMul);
         case 7:
            return str + GuiShaders.toStringOnOff(ShaderPipeline.configCloudShadow);
         case 8:
            return str + ShaderPipeline.configOldHandLight.getUserValue();
         case 9:
            return str + ShaderPipeline.configOldLighting.getUserValue();
         case 10:
            return str + GuiShaders.toStringOnOff(ShaderPipeline.configShadowClipFrustrum);
         case 11:
            return str + GuiShaders.toStringOnOff(ShaderPipeline.configTweakBlockDamage);
         default:
            return str + ShaderPipeline.getEnumShaderOption(enumShaderOption2);
      }
   }

   public void updateButtonText() {
      this.displayString = getButtonText(this.enumShaderOption);
   }

   public GuiButtonEnumShaderOption(EnumShaderOption enumShaderOption2, int n, int n2, int n3, int n4) {
      super(enumShaderOption2.ordinal(), n, n2, n3, n4, getButtonText(enumShaderOption2));
      this.enumShaderOption = enumShaderOption2;
   }

   public EnumShaderOption getEnumShaderOption() {
      return this.enumShaderOption;
   }
}
