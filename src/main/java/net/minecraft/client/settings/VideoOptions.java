package net.minecraft.client.settings;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.minecraft.util.MathHelper;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

final class VideoOptions {
   private static final Logger LOGGER = LogManager.getLogger(VideoOptions.class);

   private VideoOptions() {
   }

   static void load(GameSettings settings, Path path) throws IOException {
      String zoom = "key_" + settings.ofKeyBindZoom.getKeyDescription();
      try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
         String line;
         while ((line = reader.readLine()) != null) {
            int separator = line.indexOf(':');
            if (separator < 1 || separator == line.length() - 1) {
               continue;
            }
            String key = line.substring(0, separator);
            String value = line.substring(separator + 1);
            try {
               if (key.equals(zoom)) {
                  settings.ofKeyBindZoom.setKeyCode(Integer.parseInt(value));
               } else {
                  apply(settings, key, value);
               }
            } catch (NumberFormatException invalid) {
               LOGGER.warn("Ignoring invalid video option: {}", key);
            }
         }
      }
   }

   private static void apply(GameSettings settings, String key, String value) {
      switch (key) {
         case "ofRenderDistanceChunks":
            settings.renderDistanceChunks = MathHelper.clamp_int(Integer.parseInt(value), 2, 1024);
            break;
         case "ofFogType":
            settings.ofFogType = MathHelper.clamp_int(Integer.parseInt(value), 1, 3);
            break;
         case "ofFogStart":
            float start = Float.parseFloat(value);
            settings.ofFogStart = start > 0.81F ? 0.8F : Math.max(0.2F, start);
            break;
         case "ofMipmapType":
            settings.ofMipmapType = MathHelper.clamp_int(Integer.parseInt(value), 0, 3);
            break;
         case "ofOcclusionFancy":
            settings.ofOcclusionFancy = Boolean.parseBoolean(value);
            break;
         case "ofSmoothFps":
            settings.ofSmoothFps = Boolean.parseBoolean(value);
            break;
         case "ofSmoothWorld":
            settings.ofSmoothWorld = Boolean.parseBoolean(value);
            break;
         case "ofAoLevel":
            settings.ofAoLevel = MathHelper.clamp_float(Float.parseFloat(value), 0.0F, 1.0F);
            break;
         case "ofClouds":
            settings.ofClouds = MathHelper.clamp_int(Integer.parseInt(value), 0, 3);
            settings.updateRenderClouds();
            break;
         case "ofCloudsHeight":
            settings.ofCloudsHeight = MathHelper.clamp_float(Float.parseFloat(value), 0.0F, 1.0F);
            break;
         case "ofTrees":
            settings.ofTrees = GameSettings.treeMode(Integer.parseInt(value));
            break;
         case "ofDroppedItems":
            settings.ofDroppedItems = MathHelper.clamp_int(Integer.parseInt(value), 0, 2);
            break;
         case "ofRain":
            settings.ofRain = MathHelper.clamp_int(Integer.parseInt(value), 0, 3);
            break;
         case "ofAnimatedWater":
            settings.ofAnimatedWater = MathHelper.clamp_int(Integer.parseInt(value), 0, 2);
            break;
         case "ofAnimatedLava":
            settings.ofAnimatedLava = MathHelper.clamp_int(Integer.parseInt(value), 0, 2);
            break;
         case "ofAnimatedFire":
            settings.ofAnimatedFire = Boolean.parseBoolean(value);
            break;
         case "ofAnimatedPortal":
            settings.ofAnimatedPortal = Boolean.parseBoolean(value);
            break;
         case "ofAnimatedRedstone":
            settings.ofAnimatedRedstone = Boolean.parseBoolean(value);
            break;
         case "ofAnimatedExplosion":
            settings.ofAnimatedExplosion = Boolean.parseBoolean(value);
            break;
         case "ofAnimatedFlame":
            settings.ofAnimatedFlame = Boolean.parseBoolean(value);
            break;
         case "ofAnimatedSmoke":
            settings.ofAnimatedSmoke = Boolean.parseBoolean(value);
            break;
         case "ofVoidParticles":
            settings.ofVoidParticles = Boolean.parseBoolean(value);
            break;
         case "ofWaterParticles":
            settings.ofWaterParticles = Boolean.parseBoolean(value);
            break;
         case "ofPortalParticles":
            settings.ofPortalParticles = Boolean.parseBoolean(value);
            break;
         case "ofPotionParticles":
            settings.ofPotionParticles = Boolean.parseBoolean(value);
            break;
         case "ofFireworkParticles":
            settings.ofFireworkParticles = Boolean.parseBoolean(value);
            break;
         case "ofDrippingWaterLava":
            settings.ofDrippingWaterLava = Boolean.parseBoolean(value);
            break;
         case "ofAnimatedTerrain":
            settings.ofAnimatedTerrain = Boolean.parseBoolean(value);
            break;
         case "ofAnimatedTextures":
            settings.ofAnimatedTextures = Boolean.parseBoolean(value);
            break;
         case "ofRainSplash":
            settings.ofRainSplash = Boolean.parseBoolean(value);
            break;
         case "ofLagometer":
            settings.ofLagometer = Boolean.parseBoolean(value);
            break;
         case "ofShowFps":
            settings.ofShowFps = Boolean.parseBoolean(value);
            break;
         case "ofAutoSaveTicks":
            settings.ofAutoSaveTicks = MathHelper.clamp_int(Integer.parseInt(value), 40, 40000);
            break;
         case "ofBetterGrass":
            settings.ofBetterGrass = MathHelper.clamp_int(Integer.parseInt(value), 1, 3);
            break;
         case "ofConnectedTextures":
            settings.ofConnectedTextures = MathHelper.clamp_int(Integer.parseInt(value), 1, 3);
            break;
         case "ofWeather":
            settings.ofWeather = Boolean.parseBoolean(value);
            break;
         case "ofSky":
            settings.ofSky = Boolean.parseBoolean(value);
            break;
         case "ofStars":
            settings.ofStars = Boolean.parseBoolean(value);
            break;
         case "ofSunMoon":
            settings.ofSunMoon = Boolean.parseBoolean(value);
            break;
         case "ofVignette":
            settings.ofVignette = MathHelper.clamp_int(Integer.parseInt(value), 0, 2);
            break;
         case "ofChunkUpdates":
            settings.ofChunkUpdates = MathHelper.clamp_int(Integer.parseInt(value), 1, 5);
            break;
         case "ofChunkUpdatesDynamic":
            settings.ofChunkUpdatesDynamic = Boolean.parseBoolean(value);
            break;
         case "ofTime":
            settings.ofTime = MathHelper.clamp_int(Integer.parseInt(value), 0, 2);
            break;
         case "ofClearWater":
            settings.ofClearWater = Boolean.parseBoolean(value);
            settings.updateWaterOpacity();
            break;
         case "ofAaLevel":
            settings.ofAaLevel = MathHelper.clamp_int(Integer.parseInt(value), 0, 16);
            break;
         case "ofAfLevel":
            settings.ofAfLevel = MathHelper.clamp_int(Integer.parseInt(value), 1, 16);
            break;
         case "ofProfiler":
            settings.ofProfiler = Boolean.parseBoolean(value);
            break;
         case "ofBetterSnow":
            settings.ofBetterSnow = Boolean.parseBoolean(value);
            break;
         case "ofSwampColors":
            settings.ofSwampColors = Boolean.parseBoolean(value);
            break;
         case "ofRandomEntities":
            settings.ofRandomEntities = Boolean.parseBoolean(value);
            break;
         case "ofSmoothBiomes":
            settings.ofSmoothBiomes = Boolean.parseBoolean(value);
            break;
         case "ofCustomFonts":
            settings.ofCustomFonts = Boolean.parseBoolean(value);
            break;
         case "ofCustomColors":
            settings.ofCustomColors = Boolean.parseBoolean(value);
            break;
         case "ofCustomItems":
            settings.ofCustomItems = Boolean.parseBoolean(value);
            break;
         case "ofCustomSky":
            settings.ofCustomSky = Boolean.parseBoolean(value);
            break;
         case "ofShowCapes":
            settings.ofShowCapes = Boolean.parseBoolean(value);
            break;
         case "ofNaturalTextures":
            settings.ofNaturalTextures = Boolean.parseBoolean(value);
            break;
         case "ofEmissiveTextures":
            settings.ofEmissiveTextures = Boolean.parseBoolean(value);
            break;
         case "ofLazyChunkLoading":
            settings.ofLazyChunkLoading = Boolean.parseBoolean(value);
            break;
         case "ofRenderRegions":
            settings.ofRenderRegions = Boolean.parseBoolean(value);
            break;
         case "ofSmartAnimations":
            settings.ofSmartAnimations = Boolean.parseBoolean(value);
            break;
         case "ofDynamicFov":
            settings.ofDynamicFov = Boolean.parseBoolean(value);
            break;
         case "ofAlternateBlocks":
            settings.ofAlternateBlocks = Boolean.parseBoolean(value);
            break;
         case "ofDynamicLights":
            settings.ofDynamicLights = GameSettings.dynamicLightMode(Integer.parseInt(value));
            break;
         case "ofScreenshotSize":
            settings.ofScreenshotSize = MathHelper.clamp_int(Integer.parseInt(value), 1, 4);
            break;
         case "ofCustomEntityModels":
            settings.ofCustomEntityModels = Boolean.parseBoolean(value);
            break;
         case "ofCustomGuis":
            settings.ofCustomGuis = Boolean.parseBoolean(value);
            break;
         case "ofShowGlErrors":
            settings.ofShowGlErrors = Boolean.parseBoolean(value);
            break;
         case "ofFullscreenMode":
            settings.ofFullscreenMode = value;
            break;
         case "ofFastMath":
            settings.ofFastMath = Boolean.parseBoolean(value);
            MathHelper.fastMath = settings.ofFastMath;
            break;
         case "ofFastRender":
            settings.ofFastRender = Boolean.parseBoolean(value);
            break;
         case "ofTranslucentBlocks":
            settings.ofTranslucentBlocks = MathHelper.clamp_int(Integer.parseInt(value), 0, 2);
            break;
      }
   }

   static void save(GameSettings settings, Path path) throws IOException {
      Path temporary = Files.createTempFile(path.toAbsolutePath().getParent(), "video-options-", ".tmp");
      try {
         try (BufferedWriter writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
            write(settings, writer);
         }
         try {
            Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
         } catch (AtomicMoveNotSupportedException unsupported) {
            Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
         }
      } finally {
         Files.deleteIfExists(temporary);
      }
   }

   private static void write(GameSettings settings, BufferedWriter writer) throws IOException {
      String newline = System.lineSeparator();
      writer.write("ofFogType:" + settings.ofFogType + newline);
      writer.write("ofFogStart:" + settings.ofFogStart + newline);
      writer.write("ofMipmapType:" + settings.ofMipmapType + newline);
      writer.write("ofOcclusionFancy:" + settings.ofOcclusionFancy + newline);
      writer.write("ofSmoothFps:" + settings.ofSmoothFps + newline);
      writer.write("ofSmoothWorld:" + settings.ofSmoothWorld + newline);
      writer.write("ofAoLevel:" + settings.ofAoLevel + newline);
      writer.write("ofClouds:" + settings.ofClouds + newline);
      writer.write("ofCloudsHeight:" + settings.ofCloudsHeight + newline);
      writer.write("ofTrees:" + settings.ofTrees + newline);
      writer.write("ofDroppedItems:" + settings.ofDroppedItems + newline);
      writer.write("ofRain:" + settings.ofRain + newline);
      writer.write("ofAnimatedWater:" + settings.ofAnimatedWater + newline);
      writer.write("ofAnimatedLava:" + settings.ofAnimatedLava + newline);
      writer.write("ofAnimatedFire:" + settings.ofAnimatedFire + newline);
      writer.write("ofAnimatedPortal:" + settings.ofAnimatedPortal + newline);
      writer.write("ofAnimatedRedstone:" + settings.ofAnimatedRedstone + newline);
      writer.write("ofAnimatedExplosion:" + settings.ofAnimatedExplosion + newline);
      writer.write("ofAnimatedFlame:" + settings.ofAnimatedFlame + newline);
      writer.write("ofAnimatedSmoke:" + settings.ofAnimatedSmoke + newline);
      writer.write("ofVoidParticles:" + settings.ofVoidParticles + newline);
      writer.write("ofWaterParticles:" + settings.ofWaterParticles + newline);
      writer.write("ofPortalParticles:" + settings.ofPortalParticles + newline);
      writer.write("ofPotionParticles:" + settings.ofPotionParticles + newline);
      writer.write("ofFireworkParticles:" + settings.ofFireworkParticles + newline);
      writer.write("ofDrippingWaterLava:" + settings.ofDrippingWaterLava + newline);
      writer.write("ofAnimatedTerrain:" + settings.ofAnimatedTerrain + newline);
      writer.write("ofAnimatedTextures:" + settings.ofAnimatedTextures + newline);
      writer.write("ofRainSplash:" + settings.ofRainSplash + newline);
      writer.write("ofLagometer:" + settings.ofLagometer + newline);
      writer.write("ofShowFps:" + settings.ofShowFps + newline);
      writer.write("ofAutoSaveTicks:" + settings.ofAutoSaveTicks + newline);
      writer.write("ofBetterGrass:" + settings.ofBetterGrass + newline);
      writer.write("ofConnectedTextures:" + settings.ofConnectedTextures + newline);
      writer.write("ofWeather:" + settings.ofWeather + newline);
      writer.write("ofSky:" + settings.ofSky + newline);
      writer.write("ofStars:" + settings.ofStars + newline);
      writer.write("ofSunMoon:" + settings.ofSunMoon + newline);
      writer.write("ofVignette:" + settings.ofVignette + newline);
      writer.write("ofChunkUpdates:" + settings.ofChunkUpdates + newline);
      writer.write("ofChunkUpdatesDynamic:" + settings.ofChunkUpdatesDynamic + newline);
      writer.write("ofTime:" + settings.ofTime + newline);
      writer.write("ofClearWater:" + settings.ofClearWater + newline);
      writer.write("ofAaLevel:" + settings.ofAaLevel + newline);
      writer.write("ofAfLevel:" + settings.ofAfLevel + newline);
      writer.write("ofProfiler:" + settings.ofProfiler + newline);
      writer.write("ofBetterSnow:" + settings.ofBetterSnow + newline);
      writer.write("ofSwampColors:" + settings.ofSwampColors + newline);
      writer.write("ofRandomEntities:" + settings.ofRandomEntities + newline);
      writer.write("ofSmoothBiomes:" + settings.ofSmoothBiomes + newline);
      writer.write("ofCustomFonts:" + settings.ofCustomFonts + newline);
      writer.write("ofCustomColors:" + settings.ofCustomColors + newline);
      writer.write("ofCustomItems:" + settings.ofCustomItems + newline);
      writer.write("ofCustomSky:" + settings.ofCustomSky + newline);
      writer.write("ofShowCapes:" + settings.ofShowCapes + newline);
      writer.write("ofNaturalTextures:" + settings.ofNaturalTextures + newline);
      writer.write("ofEmissiveTextures:" + settings.ofEmissiveTextures + newline);
      writer.write("ofLazyChunkLoading:" + settings.ofLazyChunkLoading + newline);
      writer.write("ofRenderRegions:" + settings.ofRenderRegions + newline);
      writer.write("ofSmartAnimations:" + settings.ofSmartAnimations + newline);
      writer.write("ofDynamicFov:" + settings.ofDynamicFov + newline);
      writer.write("ofAlternateBlocks:" + settings.ofAlternateBlocks + newline);
      writer.write("ofDynamicLights:" + settings.ofDynamicLights + newline);
      writer.write("ofScreenshotSize:" + settings.ofScreenshotSize + newline);
      writer.write("ofCustomEntityModels:" + settings.ofCustomEntityModels + newline);
      writer.write("ofCustomGuis:" + settings.ofCustomGuis + newline);
      writer.write("ofShowGlErrors:" + settings.ofShowGlErrors + newline);
      writer.write("ofFullscreenMode:" + settings.ofFullscreenMode + newline);
      writer.write("ofFastMath:" + settings.ofFastMath + newline);
      writer.write("ofFastRender:" + settings.ofFastRender + newline);
      writer.write("ofTranslucentBlocks:" + settings.ofTranslucentBlocks + newline);
      writer.write("key_" + settings.ofKeyBindZoom.getKeyDescription() + ":" + settings.ofKeyBindZoom.getKeyCode() + newline);
   }
}
