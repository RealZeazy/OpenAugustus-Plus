package net.minecraft.client.renderer.texture;

import java.io.IOException;
import net.minecraft.client.renderer.shader.MultiTexID;
import net.minecraft.client.resources.IResourceManager;

public interface ITextureObject {
   int getGlTextureId();

   void restoreLastBlurMipmap();

   void loadTexture(IResourceManager resourceManager) throws IOException;

   void setBlurMipmap(boolean flag, boolean flag2);

   MultiTexID getMultiTexID();
}
