package net.minecraft.client.renderer.texture;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.client.renderer.shader.ShaderTextures;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.data.TextureMetadataSection;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class SimpleTexture extends AbstractTexture {
   private static final Logger LOGGER = LogManager.getLogger();
   public final ResourceLocation textureLocation;
   public ResourceLocation locationEmissive;
   public boolean isEmissive;
   public final boolean useResourceManager;

   public SimpleTexture(ResourceLocation location, boolean flag) {
      this.textureLocation = location;
      this.useResourceManager = flag;
   }

   @Override
   public void loadTexture(IResourceManager resourceManager) throws IOException {
      this.deleteGlTexture();
      this.locationEmissive = null;
      this.isEmissive = false;
      IResource resource = this.useResourceManager ? resourceManager.getResource(this.textureLocation) : null;
      InputStream input = this.useResourceManager ? resource.getInputStream()
            : this.getClass().getResourceAsStream("/assets/" + this.textureLocation.getResourceDomain() + "/" + this.textureLocation.getResourcePath());
      BufferedImage image = TextureUtil.readBufferedImage(input);
      if (image == null) {
         throw new IOException("Invalid texture: " + this.textureLocation);
      }

      boolean blur = false;
      boolean clamp = false;
      if (resource != null && resource.hasMetadata()) {
         try {
            TextureMetadataSection metadata = (TextureMetadataSection)resource.getMetadata("texture");
            if (metadata != null) {
               blur = metadata.getTextureBlur();
               clamp = metadata.getTextureClamp();
            }
         } catch (RuntimeException e) {
            LOGGER.warn("Failed reading metadata of: " + this.textureLocation, e);
         }
      }
      if (ShaderPipeline.shaderPackLoaded) {
         ShaderTextures.loadSimpleTexture(this.getGlTextureId(), image, blur, clamp, resourceManager, this.textureLocation, this.getMultiTexID());
      } else {
         TextureUtil.uploadTextureImageAllocate(this.getGlTextureId(), image, blur, clamp);
      }
      if (EmissiveTextures.isActive()) {
         EmissiveTextures.loadTexture(this.textureLocation, this, resourceManager);
      }
   }
}
