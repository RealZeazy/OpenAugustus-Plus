package net.minecraft.client.renderer.shader.uniform;

import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.renderer.shader.ProgramUniforms.Type;
import net.minecraft.client.renderer.shader.ProgramUniforms.Uniform;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.util.BlockPos;
import net.minecraft.world.biome.BiomeGenBase;

public enum ShaderParameterFloat {
   BIOME("biome"),
   TEMPERATURE("temperature"),
   RAINFALL("rainfall"),
   HELD_ITEM_ID(ShaderPipeline.uniform_heldItemId),
   HELD_BLOCK_LIGHT_VALUE(ShaderPipeline.uniform_heldBlockLightValue),
   HELD_ITEM_ID2(ShaderPipeline.uniform_heldItemId2),
   HELD_BLOCK_LIGHT_VALUE2(ShaderPipeline.uniform_heldBlockLightValue2),
   WORLD_TIME(ShaderPipeline.uniform_worldTime),
   WORLD_DAY(ShaderPipeline.uniform_worldDay),
   MOON_PHASE(ShaderPipeline.uniform_moonPhase),
   FRAME_COUNTER(ShaderPipeline.uniform_frameCounter),
   FRAME_TIME(ShaderPipeline.uniform_frameTime),
   FRAME_TIME_COUNTER(ShaderPipeline.uniform_frameTimeCounter),
   SUN_ANGLE(ShaderPipeline.uniform_sunAngle),
   SHADOW_ANGLE(ShaderPipeline.uniform_shadowAngle),
   RAIN_STRENGTH(ShaderPipeline.uniform_rainStrength),
   ASPECT_RATIO(ShaderPipeline.uniform_aspectRatio),
   VIEW_WIDTH(ShaderPipeline.uniform_viewWidth),
   VIEW_HEIGHT(ShaderPipeline.uniform_viewHeight),
   NEAR(ShaderPipeline.uniform_near),
   FAR(ShaderPipeline.uniform_far),
   WETNESS(ShaderPipeline.uniform_wetness),
   EYE_ALTITUDE(ShaderPipeline.uniform_eyeAltitude),
   EYE_BRIGHTNESS(ShaderPipeline.uniform_eyeBrightness, new String[]{"x", "y"}),
   TERRAIN_TEXTURE_SIZE(ShaderPipeline.uniform_terrainTextureSize, new String[]{"x", "y"}),
   TERRRAIN_ICON_SIZE(ShaderPipeline.uniform_terrainIconSize),
   IS_EYE_IN_WATER(ShaderPipeline.uniform_isEyeInWater),
   NIGHT_VISION(ShaderPipeline.uniform_nightVision),
   BLINDNESS(ShaderPipeline.uniform_blindness),
   SCREEN_BRIGHTNESS(ShaderPipeline.uniform_screenBrightness),
   HIDE_GUI(ShaderPipeline.uniform_hideGUI),
   CENTER_DEPT_SMOOTH(ShaderPipeline.uniform_centerDepthSmooth),
   ATLAS_SIZE(ShaderPipeline.uniform_atlasSize, new String[]{"x", "y"}),
   CAMERA_POSITION(ShaderPipeline.uniform_cameraPosition, new String[]{"x", "y", "z"}),
   PREVIOUS_CAMERA_POSITION(ShaderPipeline.uniform_previousCameraPosition, new String[]{"x", "y", "z"}),
   SUN_POSITION(ShaderPipeline.uniform_sunPosition, new String[]{"x", "y", "z"}),
   MOON_POSITION(ShaderPipeline.uniform_moonPosition, new String[]{"x", "y", "z"}),
   SHADOW_LIGHT_POSITION(ShaderPipeline.uniform_shadowLightPosition, new String[]{"x", "y", "z"}),
   UP_POSITION(ShaderPipeline.uniform_upPosition, new String[]{"x", "y", "z"}),
   SKY_COLOR(ShaderPipeline.uniform_skyColor, new String[]{"r", "g", "b"}),
   GBUFFER_PROJECTION(ShaderPipeline.uniform_gbufferProjection, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"}),
   GBUFFER_PROJECTION_INVERSE(ShaderPipeline.uniform_gbufferProjectionInverse, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"}),
   GBUFFER_PREVIOUS_PROJECTION(ShaderPipeline.uniform_gbufferPreviousProjection, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"}),
   GBUFFER_MODEL_VIEW(ShaderPipeline.uniform_gbufferModelView, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"}),
   GBUFFER_MODEL_VIEW_INVERSE(ShaderPipeline.uniform_gbufferModelViewInverse, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"}),
   GBUFFER_PREVIOUS_MODEL_VIEW(ShaderPipeline.uniform_gbufferPreviousModelView, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"}),
   SHADOW_PROJECTION(ShaderPipeline.uniform_shadowProjection, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"}),
   SHADOW_PROJECTION_INVERSE(ShaderPipeline.uniform_shadowProjectionInverse, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"}),
   SHADOW_MODEL_VIEW(ShaderPipeline.uniform_shadowModelView, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"}),
   SHADOW_MODEL_VIEW_INVERSE(ShaderPipeline.uniform_shadowModelViewInverse, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"});

private String name;
   private Uniform uniform;
   private String[] indexNames1;
   private String[] indexNames2;
public String[] getIndexNames1() {
      return this.indexNames1;
   }

   public String[] getIndexNames2() {
      return this.indexNames2;
   }

   private ShaderParameterFloat(Uniform uniform) {
      this.name = uniform.getName();
      this.uniform = uniform;
      if (uniform.type().width != 1) {
         throw new IllegalArgumentException("Invalid uniform type for enum: " + this + ", uniform: " + uniform.type());
      }
   }

   private ShaderParameterFloat(Uniform uniform, String[] strings, String[] strings2) {
      this.name = uniform.getName();
      this.uniform = uniform;
      this.indexNames1 = strings;
      this.indexNames2 = strings2;
      if (uniform.type() != Type.MAT4) {
         throw new IllegalArgumentException("Invalid uniform type for enum: " + this + ", uniform: " + uniform.type());
      }
   }

   private ShaderParameterFloat(Uniform uniform, String[] strings) {
      this.name = uniform.getName();
      this.uniform = uniform;
      this.indexNames1 = strings;
      if (uniform.type().width < 2 || uniform.type().width > 4) {
         throw new IllegalArgumentException("Invalid uniform type for enum: " + this + ", uniform: " + uniform.type());
      }
   }

   public float eval(int n, int n2) {
      if (this.indexNames1 == null || n >= 0 && n <= this.indexNames1.length) {
         if (this.indexNames2 == null || n2 >= 0 && n2 <= this.indexNames2.length) {
            switch (ShaderParameterFloatSwitchMap.ORDINAL_MAP[this.ordinal()]) {
               case 1:
                  BlockPos cameraPosition = ShaderPipeline.getCameraPosition();
                  return (float)ShaderPipeline.getCurrentWorld().getBiomeGenForCoords(cameraPosition).biomeID;
               case 2:
                  BlockPos cameraPosition2 = ShaderPipeline.getCameraPosition();
                  BiomeGenBase biomeGenForCoords2 = ShaderPipeline.getCurrentWorld().getBiomeGenForCoords(cameraPosition2);
                  return biomeGenForCoords2 != null ? biomeGenForCoords2.getFloatTemperature(cameraPosition2) : 0.0F;
               case 3:
                  BlockPos cameraPosition3 = ShaderPipeline.getCameraPosition();
                  BiomeGenBase biomeGenForCoords3 = ShaderPipeline.getCurrentWorld().getBiomeGenForCoords(cameraPosition3);
                  return biomeGenForCoords3 != null ? biomeGenForCoords3.getFloatRainfall() : 0.0F;
               default:
                  return this.uniform.component(n, n2);
            }
         } else {
            RenderLog.warn("Invalid index2, parameter: " + this + ", index: " + n2);
            return 0.0F;
         }
      } else {
         RenderLog.warn("Invalid index1, parameter: " + this + ", index: " + n);
         return 0.0F;
      }
   }

   private ShaderParameterFloat(String str) {
      this.name = str;
   }

   public Uniform getUniform() {
      return this.uniform;
   }

   public String getName() {
      return this.name;
   }
}
