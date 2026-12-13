package net.minecraft.client.renderer.texture;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.Map.Entry;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.zip.CRC32;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.renderer.StitcherException;
import net.minecraft.client.renderer.block.model.BetterGrass;
import net.minecraft.client.renderer.block.model.ConnectedTextures;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.client.renderer.shader.ShaderTextures;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.PackIndex;
import net.minecraft.client.resources.PackValues;
import net.minecraft.client.resources.RenderResources;
import net.minecraft.client.resources.data.AnimationMetadataSection;
import net.minecraft.client.resources.data.TextureMetadataSection;
import net.minecraft.client.resources.model.CustomItems;
import net.minecraft.client.resources.util.CounterInt;
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.crash.CrashReport;
import net.minecraft.crash.CrashReportCategory;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ReportedException;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class TextureMap extends AbstractTexture implements ITickableTextureObject {
   private static final boolean SKIP_FIRST = Boolean.parseBoolean(System.getProperty("fml.skipFirstTextureLoad", "true"));
   private static final Logger LOGGER = LogManager.getLogger();
   public static final ResourceLocation LOCATION_MISSING_TEXTURE = new ResourceLocation("missingno");
   public static final ResourceLocation locationBlocksTexture = new ResourceLocation("textures/atlas/blocks.png");
   private final List listAnimatedSprites;
   private final Map<String, TextureAtlasSprite> mapRegisteredSprites;
   private final Map<String, TextureAtlasSprite> mapUploadedSprites;
   private final Map<Integer, int[]> flatNormals = Maps.newHashMap();
   private final Map<Integer, int[]> flatSpeculars = Maps.newHashMap();
   private final String basePath;
   private final IIconCreator iconCreator;
   private int mipmapLevels;
   private final TextureAtlasSprite missingImage;
   private boolean skipFirst = false;
   private TextureAtlasSprite[] iconGrid = null;
   private int iconGridSize = -1;
   private int iconGridCountX = -1;
   private int iconGridCountY = -1;
   private CounterInt counterIndexInMap = new CounterInt(0);
   public int atlasWidth = 0;
   public int atlasHeight = 0;
   private int countAnimationsActive;
   private int frameCountAnimations;

   public boolean isBound() {
      return GlStateManager.getBoundTexture() == this.getGlTextureId();
   }

   public int getMipmapLevels() {
      return this.mipmapLevels;
   }

   public int getCountAnimationsActive() {
      return this.countAnimationsActive;
   }

   private int detectMinimumSpriteSize(Map<?, TextureAtlasSprite> sprites, IResourceManager resources, int percentile) {
      SpriteSizes sizes = new SpriteSizes();
      for (TextureAtlasSprite sprite : sprites.values()) {
         ResourceLocation location = new ResourceLocation(sprite.getIconName());
         if (sprite.hasCustomLoader(resources, location)) {
            continue;
         }
         try {
            IResource resource = resources.getResource(this.completeResourceLocation(location));
            if (resource != null) {
               try (InputStream stream = resource.getInputStream()) {
                  if (stream != null) {
                     sizes.add(stream);
                  }
               }
            }
         } catch (IOException | RuntimeException ignored) {
            // Only a size estimate. The real load reports missing or damaged sprites.
         }
      }
      return sizes.select(percentile);
   }

   static final class SpriteSizes {
      private final ByteBuffer header = ByteBuffer.allocate(33);
      private final CRC32 checksum = new CRC32();
      private final int[] counts = new int[31];
      private int total;

      void add(InputStream stream) throws IOException {
         byte[] bytes = header.array();
         int offset = 0;
         while (offset < bytes.length) {
            int n = stream.read(bytes, offset, bytes.length - offset);
            if (n <= 0) {
               return;
            }
            offset += n;
         }
         // Eight-byte PNG signature, then IHDR (13 bytes) and its CRC, all big endian.
         if (header.getLong(0) != 0x89504E470D0A1A0AL || header.getInt(8) != 13 || header.getInt(12) != 0x49484452) {
            return;
         }
         checksum.reset();
         checksum.update(bytes, 12, 17);
         int width = header.getInt(16);
         if ((int)checksum.getValue() != header.getInt(29) || width <= 0 || width > 1 << 30 || header.getInt(20) <= 0) {
            return;
         }
         ++counts[32 - Integer.numberOfLeadingZeros(width - 1)];
         ++total;
      }

      int select(int percentile) {
         long skip = (long)total * percentile / 100;
         int size = 16;
         for (int level = 0; level < counts.length; ++level) {
            if (counts[level] != 0) {
               size = Math.max(size, 1 << level);
               if ((skip -= counts[level]) < 0) {
                  break;
               }
            }
         }
         return size;
      }
   }

   public TextureAtlasSprite getAtlasSprite(String str) {
      TextureAtlasSprite textureAtlasSprite = this.mapUploadedSprites.get(str);
      if (textureAtlasSprite == null) {
         textureAtlasSprite = this.missingImage;
      }

      return textureAtlasSprite;
   }

   public int getCountRegisteredSprites() {
      return this.counterIndexInMap.getValue();
   }

   public void updateAnimations() {
      boolean flag = false;
      boolean flag2 = false;
      TextureUtil.bindTexture(this.getGlTextureId());
      int n = 0;

      for (TextureAtlasSprite textureAtlasSprite : (Iterable<TextureAtlasSprite>)(this.listAnimatedSprites)) {
         if (this.isTerrainAnimationActive(textureAtlasSprite)) {
            textureAtlasSprite.updateAnimation();
            if (textureAtlasSprite.isAnimationActive()) {
               n++;
            }

            if (textureAtlasSprite.spriteNormal != null) {
               flag = true;
            }

            if (textureAtlasSprite.spriteSpecular != null) {
               flag2 = true;
            }
         }
      }

      if (VideoSettings.isMultiTexture()) {
         for (TextureAtlasSprite textureAtlasSprite2 : (Iterable<TextureAtlasSprite>)(this.listAnimatedSprites)) {
            if (this.isTerrainAnimationActive(textureAtlasSprite2)) {
               TextureAtlasSprite spriteSingle = textureAtlasSprite2.spriteSingle;
               if (spriteSingle != null) {
                  spriteSingle.updateCompanion(textureAtlasSprite2);
                  if (spriteSingle.isAnimationActive()) {
                     n++;
                  }
               }
            }
         }

         TextureUtil.bindTexture(this.getGlTextureId());
      }

      if (ShaderPipeline.shaderPackLoaded) {
         if (flag) {
            TextureUtil.bindTexture(this.getMultiTexID().norm);

            for (TextureAtlasSprite textureAtlasSprite3 : (Iterable<TextureAtlasSprite>)(this.listAnimatedSprites)) {
               if (textureAtlasSprite3.spriteNormal != null && this.isTerrainAnimationActive(textureAtlasSprite3)) {
                  textureAtlasSprite3.spriteNormal.updateCompanion(textureAtlasSprite3);
                  if (textureAtlasSprite3.spriteNormal.isAnimationActive()) {
                     n++;
                  }
               }
            }
         }

         if (flag2) {
            TextureUtil.bindTexture(this.getMultiTexID().spec);

            for (TextureAtlasSprite textureAtlasSprite4 : (Iterable<TextureAtlasSprite>)(this.listAnimatedSprites)) {
               if (textureAtlasSprite4.spriteSpecular != null && this.isTerrainAnimationActive(textureAtlasSprite4)) {
                  textureAtlasSprite4.spriteSpecular.updateCompanion(textureAtlasSprite4);
                  if (textureAtlasSprite4.spriteSpecular.isAnimationActive()) {
                     n++;
                  }
               }
            }
         }

         if (flag || flag2) {
            TextureUtil.bindTexture(this.getGlTextureId());
         }
      }

      int frameCount = Minecraft.getMinecraft().entityRenderer.frameCount;
      if (frameCount != this.frameCountAnimations) {
         this.countAnimationsActive = n;
         this.frameCountAnimations = frameCount;
      }

      if (SmartAnimations.isActive()) {
         SmartAnimations.resetSpritesRendered();
      }
   }

   public TextureAtlasSprite getRegisteredSprite(ResourceLocation location) {
      return this.mapRegisteredSprites.get(location.toString());
   }

   @Override
   public void loadTexture(IResourceManager resourceManager) throws IOException {
      if (this.iconCreator != null) {
         this.loadSprites(resourceManager, this.iconCreator);
      }
   }

   private int getMinSpriteSize() {
      int n = 1 << this.mipmapLevels;
      if (n < 8) {
         n = 8;
      }

      return n;
   }

   public TextureAtlasSprite getMissingSprite() {
      return this.missingImage;
   }

   public TextureAtlasSprite getSpriteSafe(String str) {
      ResourceLocation location = new ResourceLocation(str);
      return this.mapRegisteredSprites.get(location.toString());
   }

   public ResourceLocation completeResourceLocation(ResourceLocation location) {
      return this.completeResourceLocation(location, 0);
   }

   public void loadSprites(IResourceManager resourceManager, IIconCreator iconCreator2) {
      SmartAnimations.resetSpritesRendered();
      SmartAnimations.resetTexturesRendered();
      this.deleteGlTexture();
      this.mapRegisteredSprites.clear();
      this.counterIndexInMap.reset();
      iconCreator2.registerSprites(this);
      if (this.mipmapLevels >= 4) {
         this.mipmapLevels = this.detectMaxMipmapLevel(this.mapRegisteredSprites, resourceManager);
         RenderLog.log("Mipmap levels: " + this.mipmapLevels);
      }

      this.initMissingImage();
      this.loadTextureAtlas(resourceManager);
   }

   private void updateIconGrid(int width, int height) {
      this.iconGrid = null;
      if (this.iconGridSize <= 0) {
         return;
      }
      int cols = width / this.iconGridSize;
      int rows = height / this.iconGridSize;
      if (cols == 0 || rows == 0) {
         return;
      }
      TextureAtlasSprite[] grid = new TextureAtlasSprite[cols * rows];
      double halfU = 0.5 / width;
      double halfV = 0.5 / height;
      for (TextureAtlasSprite sprite : this.mapUploadedSprites.values()) {
         int left = Math.max(0, (int)((Math.min(sprite.getMinU(), sprite.getMaxU()) + halfU) * cols));
         int top = Math.max(0, (int)((Math.min(sprite.getMinV(), sprite.getMaxV()) + halfV) * rows));
         int right = Math.min(cols - 1, (int)((Math.max(sprite.getMinU(), sprite.getMaxU()) - halfU) * cols));
         int bottom = Math.min(rows - 1, (int)((Math.max(sprite.getMinV(), sprite.getMaxV()) - halfV) * rows));
         for (int y = top; y <= bottom; y++) {
            for (int x = left; x <= right; x++) {
               grid[y * cols + x] = sprite;
            }
         }
      }
      this.iconGridCountX = cols;
      this.iconGridCountY = rows;
      this.iconGrid = grid;
   }

   public boolean setTextureEntry(String str, TextureAtlasSprite textureAtlasSprite) {
      if (!this.mapRegisteredSprites.containsKey(str)) {
         this.mapRegisteredSprites.put(str, textureAtlasSprite);
         textureAtlasSprite.updateIndexInMap(this.counterIndexInMap);
         return true;
      } else {
         return false;
      }
   }

   public void setMipmapLevels(int n) {
      this.mipmapLevels = n;
   }

   public TextureAtlasSprite getIconByUV(double u, double v) {
      if (this.iconGrid == null || !(u >= 0.0 && u < 1.0 && v >= 0.0 && v < 1.0)) {
         return null;
      }
      int x = (int)(u * this.iconGridCountX);
      int y = (int)(v * this.iconGridCountY);
      return this.iconGrid[y * this.iconGridCountX + x];
   }

   public TextureMap(String str, IIconCreator iconCreator2, boolean flag) {
      this.listAnimatedSprites = Lists.newArrayList();
      this.mapRegisteredSprites = Maps.newHashMap();
      this.mapUploadedSprites = Maps.newHashMap();
      this.missingImage = new TextureAtlasSprite("missingno");
      this.basePath = str;
      this.iconCreator = iconCreator2;
      this.skipFirst = flag && SKIP_FIRST;
   }

   private boolean isAbsoluteLocation(ResourceLocation location) {
      return this.isAbsoluteLocationPath(location.getResourcePath());
   }

   @Override
   public void tick() {
      this.updateAnimations();
   }

   public int getCountAnimations() {
      return this.listAnimatedSprites.size();
   }

   private int[] makeMissingImageData(int n) {
      BufferedImage image = new BufferedImage(16, 16, 2);
      image.setRGB(0, 0, 16, 16, TextureUtil.missingTextureData, 0, 16);
      BufferedImage image2 = TextureUtils.scaleImage(image, n);
      int[] ints = new int[n * n];
      image2.getRGB(0, 0, n, n, ints, 0, n);
      return ints;
   }

   private void checkEmissive(ResourceLocation location, TextureAtlasSprite textureAtlasSprite) {
      String suffixEmissive = EmissiveTextures.getSuffixEmissive();
      if (suffixEmissive != null && !location.getResourcePath().endsWith(suffixEmissive)) {
         ResourceLocation location2 = new ResourceLocation(location.getResourceDomain(), location.getResourcePath() + suffixEmissive);
         if (RenderResources.hasResource(this.completeResourceLocation(location2))) {
            TextureAtlasSprite textureAtlasSprite2 = this.registerSprite(location2);
            textureAtlasSprite2.isEmissive = true;
            textureAtlasSprite.spriteEmissive = textureAtlasSprite2;
         }
      }
   }

   public TextureMap(String str, boolean flag) {
      this(str, (IIconCreator)null, flag);
   }

   public TextureMap(String str, IIconCreator iconCreator2) {
      this(str, iconCreator2, false);
   }

   public ResourceLocation completeResourceLocation(ResourceLocation location, int n) {
      return this.isAbsoluteLocation(location)
         ? new ResourceLocation(location.getResourceDomain(), location.getResourcePath() + ".png")
         : (
            n == 0
               ? new ResourceLocation(location.getResourceDomain(), String.format("%s/%s%s", this.basePath, location.getResourcePath(), ".png"))
               : new ResourceLocation(location.getResourceDomain(), String.format("%s/mipmaps/%s.%d%s", this.basePath, location.getResourcePath(), n, ".png"))
         );
   }

   public TextureAtlasSprite getTextureEntry(String str) {
      return this.mapRegisteredSprites.get(str);
   }

   public String getBasePath() {
      return this.basePath;
   }

   @Override
   public void deleteGlTexture() {
      this.clearUploadedSprites();
      super.deleteGlTexture();
   }

   private void clearUploadedSprites() {
      // Only stitched sprites own GL names. Failed registrations borrow missingno's name.
      int missingId = this.missingImage.glSpriteTextureId;
      if (missingId >= 0) {
         for (TextureAtlasSprite sprite : this.mapRegisteredSprites.values()) {
            if (sprite != this.missingImage && sprite.glSpriteTextureId == missingId) {
               sprite.glSpriteTextureId = -1;
            }
         }
      }
      for (TextureAtlasSprite sprite : this.mapUploadedSprites.values()) {
         sprite.deleteSpriteTexture();
         sprite.spriteNormal = null;
         sprite.spriteSpecular = null;
      }
      this.flatNormals.clear();
      this.flatSpeculars.clear();
      this.mapUploadedSprites.clear();
      this.listAnimatedSprites.clear();
      this.countAnimationsActive = 0;
      this.frameCountAnimations = -1;
      this.iconGrid = null;
   }

   private TextureAtlasSprite loadShaderSprite(IResourceManager resources, TextureAtlasSprite owner, String suffix) {
      String name = owner.getIconName() + suffix;
      ResourceLocation location = this.completeResourceLocation(new ResourceLocation(name));
      if (!PackIndex.contains(resources, location)) {
         return null;
      }

      try {
         IResource resource = resources.getResource(location);
         BufferedImage image = TextureUtil.readBufferedImage(resource.getInputStream());
         int size = owner.getIconWidth();
         if (image == null || image.getWidth() != size || image.getHeight() < size || owner.getIconHeight() != size) {
            return null;
         }

         if (image.getHeight() > size) {
            if (owner.hasAnimationMetadata()) {
               try {
                  AnimationMetadataSection animation = (AnimationMetadataSection)resource.getMetadata("animation");
                  TextureAtlasSprite sprite = owner.makeShaderSprite(name, image, animation, this.mipmapLevels);
                  sprite.copyFrom(owner);
                  return sprite;
               } catch (IOException | RuntimeException e) {
                  LOGGER.warn("Invalid shader animation " + location + ", using first tile", e);
               }
            }
            image = image.getSubimage(0, 0, size, size);
         }
         return owner.makeShaderSprite(name, image, null, this.mipmapLevels);
      } catch (IOException | RuntimeException e) {
         LOGGER.warn("Unable to load shader map " + location, e);
         return null;
      }
   }

   public int[][] getShaderFrame(TextureAtlasSprite sprite, boolean normal) {
      TextureAtlasSprite map = normal ? sprite.spriteNormal : sprite.spriteSpecular;
      if (map != null) {
         return map.getInitialFrameData();
      }

      // Missing channels share read-only, constant planes for the duration of the stitch.
      Map<Integer, int[]> cache = normal ? this.flatNormals : this.flatSpeculars;
      int[][] levels = new int[this.mipmapLevels + 1][];
      for (int i = 0; i < levels.length; i++) {
         int size = Math.max(1, sprite.getIconWidth() >> i) * Math.max(1, sprite.getIconHeight() >> i);
         int[] pixels = cache.get(size);
         if (pixels == null) {
            pixels = new int[size];
            if (normal) {
               Arrays.fill(pixels, ShaderTextures.defNormTexColor);
            }
            cache.put(size, pixels);
         }
         levels[i] = pixels;
      }
      return levels;
   }

   public void loadTextureAtlas(IResourceManager resourceManager) {
      RenderLog.debug("Multitexture: " + VideoSettings.isMultiTexture());
      if (!this.mapUploadedSprites.isEmpty()) {
         this.clearUploadedSprites();
      }

      ConnectedTextures.updateIcons(this);
      CustomItems.updateIcons(this);
      BetterGrass.updateIcons(this);
      int glMaximumTextureSize = TextureUtils.getGLMaximumTextureSize();
      Stitcher stitcher = new Stitcher(glMaximumTextureSize, glMaximumTextureSize, true, 0, this.mipmapLevels);
      int maxvalue = Integer.MAX_VALUE;
      int minSpriteSize = this.getMinSpriteSize();
      this.iconGridSize = minSpriteSize;
      int n = 1 << this.mipmapLevels;
      int n2 = 0;
      int n3 = 0;

      for (TextureAtlasSprite value : this.mapRegisteredSprites.values()) {
         if (!this.skipFirst) {
            ResourceLocation location = new ResourceLocation(value.getIconName());
            ResourceLocation location2 = this.completeResourceLocation(location, 0);
            value.updateIndexInMap(this.counterIndexInMap);
            if (value.hasCustomLoader(resourceManager, location)) {
               if (!value.load(resourceManager, location)) {
                  maxvalue = Math.min(maxvalue, Math.min(value.getIconWidth(), value.getIconHeight()));
                  stitcher.addSprite(value);
                  RenderLog.detail("Custom loader (skipped): " + value);
                  n3++;
               }

               RenderLog.detail("Custom loader: " + value);
               n2++;
            } else {
               try {
                  IResource resource = resourceManager.getResource(location2);
                  BufferedImage[] images = new BufferedImage[1 + this.mipmapLevels];
                  images[0] = TextureUtil.readBufferedImage(resource.getInputStream());
                  int width = images[0].getWidth();
                  int height = images[0].getHeight();
                  if (width < 1 || height < 1) {
                     RenderLog.warn("Invalid sprite size: " + value);
                     continue;
                  }

                  if (width < minSpriteSize || this.mipmapLevels > 0) {
                     int n4 = this.mipmapLevels > 0 ? TextureUtils.scaleToGrid(width, minSpriteSize) : TextureUtils.scaleToMin(width, minSpriteSize);
                     if (n4 != width) {
                        if (!TextureUtils.isPowerOfTwo(width)) {
                           RenderLog.log("Scaled non power of 2: " + value.getIconName() + ", " + width + " -> " + n4);
                        } else {
                           RenderLog.log("Scaled too small texture: " + value.getIconName() + ", " + width + " -> " + n4);
                        }

                        int n5 = height * n4 / width;
                        images[0] = TextureUtils.scaleImage(images[0], n4);
                     }
                  }

                  TextureMetadataSection metadata = (TextureMetadataSection)resource.getMetadata("texture");
                  if (metadata != null) {
                     List listMipmaps = metadata.getListMipmaps();
                     if (!listMipmaps.isEmpty()) {
                        int width2 = images[0].getWidth();
                        int height2 = images[0].getHeight();
                        if (MathHelper.roundUpToPowerOfTwo(width2) != width2 || MathHelper.roundUpToPowerOfTwo(height2) != height2) {
                           throw new RuntimeException("Unable to load extra miplevels, source-texture is not power of two");
                        }
                     }

                     for (int n6 : (Iterable<Integer>)(listMipmaps)) {
                        if (n6 > 0 && n6 < images.length && images[n6] == null) {
                           ResourceLocation location3 = this.completeResourceLocation(location, n6);

                           try {
                              images[n6] = TextureUtil.readBufferedImage(resourceManager.getResource(location3).getInputStream());
                           } catch (IOException e) {
                              LOGGER.error("Unable to load miplevel {} from: {}", new Object[]{n6, location3, e});
                           }
                        }
                     }
                  }

                  value.loadSprite(images, (AnimationMetadataSection)resource.getMetadata("animation"));
               } catch (RuntimeException e2) {
                  LOGGER.error("Unable to parse metadata from " + location2, e2);
                  continue;
               } catch (IOException e3) {
                  LOGGER.error("Using missing texture, unable to load " + location2 + ", " + e3.getClass().getName());
                  continue;
               }

               maxvalue = Math.min(maxvalue, Math.min(value.getIconWidth(), value.getIconHeight()));
               int n7 = Math.min(Integer.lowestOneBit(value.getIconWidth()), Integer.lowestOneBit(value.getIconHeight()));
               if (n7 < n) {
                  LOGGER.warn(
                     "Texture {} with size {}x{} limits mip level from {} to {}",
                     new Object[]{
                        location2, value.getIconWidth(), value.getIconHeight(), MathHelper.calculateLogBaseTwo(n), MathHelper.calculateLogBaseTwo(n7)
                     }
                  );
                  n = n7;
               }

               stitcher.addSprite(value);
            }
            continue;
         }
         break;
      }

      if (n2 > 0) {
         RenderLog.debug("Custom loader sprites: " + n2);
      }

      if (n3 > 0) {
         RenderLog.debug("Custom loader sprites (skipped): " + n3);
      }

      int n8 = Math.min(maxvalue, n);
      int n9 = MathHelper.calculateLogBaseTwo(n8);
      if (n9 < 0) {
         n9 = 0;
      }

      if (n9 < this.mipmapLevels) {
         LOGGER.warn("{}: dropping miplevel from {} to {}, because of minimum power of two: {}", new Object[]{this.basePath, this.mipmapLevels, n9, n8});
         this.mipmapLevels = n9;
      }

      for (TextureAtlasSprite textureAtlasSprite2 : (Iterable<TextureAtlasSprite>)(this.mapRegisteredSprites.values())) {
         if (this.skipFirst) {
            break;
         }

         try {
            textureAtlasSprite2.generateMipmaps(this.mipmapLevels);
         } catch (Throwable e4) {
            CrashReport crashReport = CrashReport.makeCrashReport(e4, "Applying mipmap");
            CrashReportCategory crashReportCategory = crashReport.makeCategory("Sprite being mipmapped");
            crashReportCategory.addCrashSectionCallable("Sprite name", new TextureMap.ValueCallable(this, textureAtlasSprite2));
            crashReportCategory.addCrashSectionCallable("Sprite size", new TextureMap.ValueCallable2(this, textureAtlasSprite2));
            crashReportCategory.addCrashSectionCallable("Sprite frames", new TextureMap.ValueCallable3(this, textureAtlasSprite2));
            crashReportCategory.addCrashSection("Mipmap levels", this.mipmapLevels);
            throw new ReportedException(crashReport);
         }
      }

      this.missingImage.generateMipmaps(this.mipmapLevels);
      stitcher.addSprite(this.missingImage);
      this.skipFirst = false;

      try {
         stitcher.doStitch();
      } catch (StitcherException e5) {
         throw e5;
      }

      LOGGER.info("Created: {}x{} {}-atlas", new Object[]{stitcher.getCurrentWidth(), stitcher.getCurrentHeight(), this.basePath});
      if (ShaderPipeline.shaderPackLoaded) {
         ShaderTextures.allocateTextureMap(this.getGlTextureId(), this.mipmapLevels, stitcher.getCurrentWidth(), stitcher.getCurrentHeight(), stitcher, this);
      } else {
         TextureUtil.allocateTextureImpl(this.getGlTextureId(), this.mipmapLevels, stitcher.getCurrentWidth(), stitcher.getCurrentHeight());
      }

      List<TextureAtlasSprite> stitched = stitcher.getStichSlots();

      for (TextureAtlasSprite textureAtlasSprite3 : stitched) {
         String iconName = textureAtlasSprite3.getIconName();
         this.mapUploadedSprites.put(iconName, textureAtlasSprite3);

         try {
            if (ShaderPipeline.shaderPackLoaded) {
               textureAtlasSprite3.spriteNormal = ShaderPipeline.configNormalMap ? this.loadShaderSprite(resourceManager, textureAtlasSprite3, "_n") : null;
               textureAtlasSprite3.spriteSpecular = ShaderPipeline.configSpecularMap ? this.loadShaderSprite(resourceManager, textureAtlasSprite3, "_s") : null;
               ShaderTextures.uploadTexSubForLoadAtlas(
                  this,
                  textureAtlasSprite3.getIconName(),
                  textureAtlasSprite3.getInitialFrameData(),
                  textureAtlasSprite3.getIconWidth(),
                  textureAtlasSprite3.getIconHeight(),
                  textureAtlasSprite3.getOriginX(),
                  textureAtlasSprite3.getOriginY(),
                  false,
                  false
               );
            } else {
               TextureUtil.uploadTextureMipmap(
                  textureAtlasSprite3.getInitialFrameData(), textureAtlasSprite3.getIconWidth(), textureAtlasSprite3.getIconHeight(), textureAtlasSprite3.getOriginX(), textureAtlasSprite3.getOriginY(), false, false
               );
            }
         } catch (Throwable e6) {
            CrashReport crashReport2 = CrashReport.makeCrashReport(e6, "Stitching texture atlas");
            CrashReportCategory crashReportCategory2 = crashReport2.makeCategory("Texture being stitched together");
            crashReportCategory2.addCrashSection("Atlas path", this.basePath);
            crashReportCategory2.addCrashSection("Sprite", textureAtlasSprite3);
            throw new ReportedException(crashReport2);
         }

         if (textureAtlasSprite3.spriteNormal != null && !textureAtlasSprite3.spriteNormal.hasAnimationMetadata()) {
            textureAtlasSprite3.spriteNormal = null;
         }
         if (textureAtlasSprite3.spriteSpecular != null && !textureAtlasSprite3.spriteSpecular.hasAnimationMetadata()) {
            textureAtlasSprite3.spriteSpecular = null;
         }
         if (textureAtlasSprite3.hasAnimationMetadata()) {
            textureAtlasSprite3.setAnimationIndex(this.listAnimatedSprites.size());
            this.listAnimatedSprites.add(textureAtlasSprite3);
         }
      }

      this.flatNormals.clear();
      this.flatSpeculars.clear();
      RenderLog.log("Animated sprites: " + this.listAnimatedSprites.size());
      if (VideoSettings.isMultiTexture()) {
         int currentWidth = stitcher.getCurrentWidth();
         int currentHeight = stitcher.getCurrentHeight();

         for (TextureAtlasSprite sprite : stitched) {
            sprite.sheetWidth = currentWidth;
            sprite.sheetHeight = currentHeight;
            sprite.mipmapLevels = this.mipmapLevels;
            TextureAtlasSprite single = sprite.getOrCreateSpriteSingle();
            if (single.getIconWidth() <= 0) {
               single.setIconWidth(sprite.getIconWidth());
               single.setIconHeight(sprite.getIconHeight());
               single.initSprite(sprite.getIconWidth(), sprite.getIconHeight(), 0, 0, false);
               single.setFramesTextureData(sprite.getFramesTextureData());
               single.setAnimationMetadata(sprite.getAnimationMetadata());
            }

            single.sheetWidth = currentWidth;
            single.sheetHeight = currentHeight;
            single.mipmapLevels = this.mipmapLevels;
            single.setAnimationIndex(sprite.getAnimationIndex());
            sprite.bindSpriteTexture();
            try {
               TextureUtil.uploadTextureMipmap(
                  single.getInitialFrameData(), single.getIconWidth(), single.getIconHeight(), single.getOriginX(), single.getOriginY(), false, true
               );
            } catch (Exception e) {
               LOGGER.error("Error uploading sprite single: " + single + ", parent: " + sprite, e);
            }
         }

         Minecraft.getMinecraft().getTextureManager().bindTexture(locationBlocksTexture);
      }

      // Copy fallback UVs and the optional single-texture ID only after its upload.
      for (Entry<String, TextureAtlasSprite> entry : this.mapRegisteredSprites.entrySet()) {
         if (!this.mapUploadedSprites.containsKey(entry.getKey())) {
            entry.getValue().copyFrom(this.missingImage);
         }
      }
      this.updateIconGrid(stitcher.getCurrentWidth(), stitcher.getCurrentHeight());
      if (PackValues.equals(System.getProperty("saveTextureMap"), "true")) {
         RenderLog.debug("Exporting texture map: " + this.basePath);
         TextureUtils.saveGlTexture(
            "debug/" + this.basePath.replaceAll("/", "_"), this.getGlTextureId(), this.mipmapLevels, stitcher.getCurrentWidth(), stitcher.getCurrentHeight()
         );
      }
   }

   public TextureMap(String str) {
      this(str, (IIconCreator)null);
   }

   public TextureAtlasSprite registerSprite(ResourceLocation location) {
      if (location == null) {
         throw new IllegalArgumentException("Location cannot be null!");
      } else {
         TextureAtlasSprite textureAtlasSprite = this.mapRegisteredSprites.get(location.toString());
         if (textureAtlasSprite == null) {
            textureAtlasSprite = TextureAtlasSprite.makeAtlasSprite(location);
            this.mapRegisteredSprites.put(location.toString(), textureAtlasSprite);
            textureAtlasSprite.updateIndexInMap(this.counterIndexInMap);
            if (VideoSettings.current().ofEmissiveTextures) {
               this.checkEmissive(location, textureAtlasSprite);
            }
         }

         return textureAtlasSprite;
      }
   }

   public boolean setTextureEntry(TextureAtlasSprite textureAtlasSprite) {
      return this.setTextureEntry(textureAtlasSprite.getIconName(), textureAtlasSprite);
   }

   private boolean isAbsoluteLocationPath(String str) {
      String str2 = str.toLowerCase();
      return str2.startsWith("mcpatcher/") || str2.startsWith("optifine/");
   }

   private void initMissingImage() {
      int minSpriteSize = this.getMinSpriteSize();
      int[] ints = this.makeMissingImageData(minSpriteSize);
      this.missingImage.setIconWidth(minSpriteSize);
      this.missingImage.setIconHeight(minSpriteSize);
      int[][] intsArr = new int[this.mipmapLevels + 1][];
      intsArr[0] = ints;
      this.missingImage.setFramesTextureData(Lists.newArrayList(new int[][][]{intsArr}));
      this.missingImage.setIndexInMap(this.counterIndexInMap.nextValue());
   }

   private int detectMaxMipmapLevel(Map map, IResourceManager resourceManager) {
      int n = this.detectMinimumSpriteSize(map, resourceManager, 20);
      if (n < 16) {
         n = 16;
      }

      n = MathHelper.roundUpToPowerOfTwo(n);
      if (n > 16) {
         RenderLog.log("Sprite size: " + n);
      }

      int n2 = MathHelper.calculateLogBaseTwo(n);
      if (n2 < 4) {
         n2 = 4;
      }

      return n2;
   }

   private boolean isTerrainAnimationActive(TextureAtlasSprite textureAtlasSprite) {
      return textureAtlasSprite == TextureUtils.iconWaterStill || textureAtlasSprite == TextureUtils.iconWaterFlow
         ? VideoSettings.isAnimatedWater()
         : (
            textureAtlasSprite == TextureUtils.iconLavaStill || textureAtlasSprite == TextureUtils.iconLavaFlow
               ? VideoSettings.isAnimatedLava()
               : (
                  textureAtlasSprite == TextureUtils.iconFireLayer0 || textureAtlasSprite == TextureUtils.iconFireLayer1
                     ? VideoSettings.current().ofAnimatedFire
                     : (textureAtlasSprite == TextureUtils.iconPortal ? VideoSettings.current().ofAnimatedPortal : (textureAtlasSprite != TextureUtils.iconClock && textureAtlasSprite != TextureUtils.iconCompass ? VideoSettings.current().ofAnimatedTerrain : true))
               )
         );
   }

   public static class ValueCallable implements Callable {
      public final TextureAtlasSprite sprite;
      public final TextureMap textureMap;

      @Override
      public Object call() throws Exception {
         return this.getSpriteName();
      }

      public String getSpriteName() throws Exception {
         return this.sprite.getIconName();
      }

      public ValueCallable(TextureMap textureMap2, TextureAtlasSprite textureAtlasSprite) {
         this.textureMap = textureMap2;
         this.sprite = textureAtlasSprite;
      }
   }

   public static class ValueCallable2 implements Callable {
      public final TextureAtlasSprite sprite;
      public final TextureMap textureMap;

      public String getSpriteSize() throws Exception {
         return this.sprite.getIconWidth() + " x " + this.sprite.getIconHeight();
      }

      public ValueCallable2(TextureMap textureMap2, TextureAtlasSprite textureAtlasSprite) {
         this.textureMap = textureMap2;
         this.sprite = textureAtlasSprite;
      }

      @Override
      public Object call() throws Exception {
         return this.getSpriteSize();
      }
   }

   public static class ValueCallable3 implements Callable {
      public final TextureAtlasSprite sprite;
      public final TextureMap textureMap;

      public String getSpriteFrames() throws Exception {
         return this.sprite.getFrameCount() + " frames";
      }

      public ValueCallable3(TextureMap textureMap2, TextureAtlasSprite textureAtlasSprite) {
         this.textureMap = textureMap2;
         this.sprite = textureAtlasSprite;
      }

      @Override
      public Object call() throws Exception {
         return this.getSpriteFrames();
      }
   }
}
