package net.optifine.shaders.uniform;

import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.renderer.shader.ProgramUniforms.Type;
import net.minecraft.client.renderer.shader.ProgramUniforms.Uniform;
import net.minecraft.util.BlockPos;
import net.minecraft.world.biome.BiomeGenBase;
import net.optifine.shaders.Shaders;

public enum ShaderParameterFloat {
   BIOME("biome"),
   TEMPERATURE("temperature"),
   RAINFALL("rainfall"),
   HELD_ITEM_ID(Shaders.uniform_heldItemId),
   HELD_BLOCK_LIGHT_VALUE(Shaders.uniform_heldBlockLightValue),
   HELD_ITEM_ID2(Shaders.uniform_heldItemId2),
   HELD_BLOCK_LIGHT_VALUE2(Shaders.uniform_heldBlockLightValue2),
   WORLD_TIME(Shaders.uniform_worldTime),
   WORLD_DAY(Shaders.uniform_worldDay),
   MOON_PHASE(Shaders.uniform_moonPhase),
   FRAME_COUNTER(Shaders.uniform_frameCounter),
   FRAME_TIME(Shaders.uniform_frameTime),
   FRAME_TIME_COUNTER(Shaders.uniform_frameTimeCounter),
   SUN_ANGLE(Shaders.uniform_sunAngle),
   SHADOW_ANGLE(Shaders.uniform_shadowAngle),
   RAIN_STRENGTH(Shaders.uniform_rainStrength),
   ASPECT_RATIO(Shaders.uniform_aspectRatio),
   VIEW_WIDTH(Shaders.uniform_viewWidth),
   VIEW_HEIGHT(Shaders.uniform_viewHeight),
   NEAR(Shaders.uniform_near),
   FAR(Shaders.uniform_far),
   WETNESS(Shaders.uniform_wetness),
   EYE_ALTITUDE(Shaders.uniform_eyeAltitude),
   EYE_BRIGHTNESS(Shaders.uniform_eyeBrightness, new String[]{"x", "y"}),
   TERRAIN_TEXTURE_SIZE(Shaders.uniform_terrainTextureSize, new String[]{"x", "y"}),
   TERRRAIN_ICON_SIZE(Shaders.uniform_terrainIconSize),
   IS_EYE_IN_WATER(Shaders.uniform_isEyeInWater),
   NIGHT_VISION(Shaders.uniform_nightVision),
   BLINDNESS(Shaders.uniform_blindness),
   SCREEN_BRIGHTNESS(Shaders.uniform_screenBrightness),
   HIDE_GUI(Shaders.uniform_hideGUI),
   CENTER_DEPT_SMOOTH(Shaders.uniform_centerDepthSmooth),
   ATLAS_SIZE(Shaders.uniform_atlasSize, new String[]{"x", "y"}),
   CAMERA_POSITION(Shaders.uniform_cameraPosition, new String[]{"x", "y", "z"}),
   PREVIOUS_CAMERA_POSITION(Shaders.uniform_previousCameraPosition, new String[]{"x", "y", "z"}),
   SUN_POSITION(Shaders.uniform_sunPosition, new String[]{"x", "y", "z"}),
   MOON_POSITION(Shaders.uniform_moonPosition, new String[]{"x", "y", "z"}),
   SHADOW_LIGHT_POSITION(Shaders.uniform_shadowLightPosition, new String[]{"x", "y", "z"}),
   UP_POSITION(Shaders.uniform_upPosition, new String[]{"x", "y", "z"}),
   SKY_COLOR(Shaders.uniform_skyColor, new String[]{"r", "g", "b"}),
   GBUFFER_PROJECTION(Shaders.uniform_gbufferProjection, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"}),
   GBUFFER_PROJECTION_INVERSE(Shaders.uniform_gbufferProjectionInverse, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"}),
   GBUFFER_PREVIOUS_PROJECTION(Shaders.uniform_gbufferPreviousProjection, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"}),
   GBUFFER_MODEL_VIEW(Shaders.uniform_gbufferModelView, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"}),
   GBUFFER_MODEL_VIEW_INVERSE(Shaders.uniform_gbufferModelViewInverse, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"}),
   GBUFFER_PREVIOUS_MODEL_VIEW(Shaders.uniform_gbufferPreviousModelView, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"}),
   SHADOW_PROJECTION(Shaders.uniform_shadowProjection, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"}),
   SHADOW_PROJECTION_INVERSE(Shaders.uniform_shadowProjectionInverse, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"}),
   SHADOW_MODEL_VIEW(Shaders.uniform_shadowModelView, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"}),
   SHADOW_MODEL_VIEW_INVERSE(Shaders.uniform_shadowModelViewInverse, new String[]{"0", "1", "2", "3"}, new String[]{"0", "1", "2", "3"});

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
                  BlockPos cameraPosition = Shaders.getCameraPosition();
                  return (float)Shaders.getCurrentWorld().getBiomeGenForCoords(cameraPosition).biomeID;
               case 2:
                  BlockPos cameraPosition2 = Shaders.getCameraPosition();
                  BiomeGenBase biomeGenForCoords2 = Shaders.getCurrentWorld().getBiomeGenForCoords(cameraPosition2);
                  return biomeGenForCoords2 != null ? biomeGenForCoords2.getFloatTemperature(cameraPosition2) : 0.0F;
               case 3:
                  BlockPos cameraPosition3 = Shaders.getCameraPosition();
                  BiomeGenBase biomeGenForCoords3 = Shaders.getCurrentWorld().getBiomeGenForCoords(cameraPosition3);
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
