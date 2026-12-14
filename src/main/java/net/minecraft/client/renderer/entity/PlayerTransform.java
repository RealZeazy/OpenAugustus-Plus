package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemTransformVec3f;

/** The three affine rows consumed by the player shader. */
final class PlayerTransform {
   final float[] rows = new float[12];

   void player(double x, double y, double z, float yaw) {
      float angle = (float)Math.toRadians(180.0F - yaw);
      float s = (float)Math.sin(angle) * 0.9375F;
      float c = (float)Math.cos(angle) * 0.9375F;
      float[] m = this.rows;
      m[0] = -c; m[1] = 0; m[2] = s; m[3] = (float)x;
      m[4] = 0; m[5] = -0.9375F; m[6] = 0; m[7] = (float)y + 0.9375F * 1.5078125F;
      m[8] = s; m[9] = 0; m[10] = c; m[11] = (float)z;
   }

   void part(PlayerTransform root, ModelRenderer part, float armOffset) {
      this.attach(root, root, part, armOffset);
      this.rotate(0, 1, part.rotateAngleZ);
      this.rotate(2, 0, part.rotateAngleY);
      this.rotate(1, 2, part.rotateAngleX);
   }

   // Equipment shares the joint rotation, but slim sleeves, armor and the hand have different pivots.
   void attach(PlayerTransform root, PlayerTransform joint, ModelRenderer part, float armOffset) {
      if (this != joint) System.arraycopy(joint.rows, 0, this.rows, 0, 12);
      float x = (part.rotationPointX + armOffset) * 0.0625F;
      float y = part.rotationPointY * 0.0625F;
      float z = part.rotationPointZ * 0.0625F;
      float[] m = root.rows;
      for (int i = 0; i < 12; i += 4) {
         this.rows[i + 3] = m[i + 3] + (m[i] * x + m[i + 1] * y + m[i + 2] * z);
      }
   }

   void heldItem(ItemTransformVec3f transform) {
      this.translate(-0.0625F, 0.4375F, 0.0625F);
      // The item renderer scales 3D models by two; preTransform does the same for flat ones.
      this.scale(2, 2, 2);
      if (transform != ItemTransformVec3f.DEFAULT) {
         this.translate(transform.translation.x + ItemCameraTransforms.offsetTranslateX,
            transform.translation.y + ItemCameraTransforms.offsetTranslateY, transform.translation.z + ItemCameraTransforms.offsetTranslateZ);
         this.rotate(2, 0, (float)Math.toRadians(transform.rotation.y + ItemCameraTransforms.offsetRotateY));
         this.rotate(1, 2, (float)Math.toRadians(transform.rotation.x + ItemCameraTransforms.offsetRotateX));
         this.rotate(0, 1, (float)Math.toRadians(transform.rotation.z + ItemCameraTransforms.offsetRotateZ));
         this.scale(transform.scale.x + ItemCameraTransforms.offsetScaleX, transform.scale.y + ItemCameraTransforms.offsetScaleY,
            transform.scale.z + ItemCameraTransforms.offsetScaleZ);
      }
      this.scale(0.5F, 0.5F, 0.5F);
      this.translate(-0.5F, -0.5F, -0.5F);
   }

   private void translate(float x, float y, float z) {
      float[] m = this.rows;
      for (int i = 0; i < 12; i += 4) {
         m[i + 3] += m[i] * x + m[i + 1] * y + m[i + 2] * z;
      }
   }

   private void scale(float x, float y, float z) {
      for (int i = 0; i < 12; i += 4) {
         this.rows[i] *= x;
         this.rows[i + 1] *= y;
         this.rows[i + 2] *= z;
      }
   }

   private void rotate(int a, int b, float angle) {
      if (angle == 0) {
         return;
      }
      float s = (float)Math.sin(angle);
      float c = (float)Math.cos(angle);
      for (int i = 0; i < 12; i += 4) {
         float x = this.rows[i + a];
         float y = this.rows[i + b];
         this.rows[i + a] = c * x + s * y;
         this.rows[i + b] = c * y - s * x;
      }
   }
}
