package net.minecraft.client.renderer.shader;

public interface ICustomTexture {
   int getTextureId();

   void deleteTexture();

   int getTarget();

   int getTextureUnit();
}
