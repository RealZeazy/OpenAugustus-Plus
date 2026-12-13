package net.minecraft.client.renderer.culling;

import net.minecraft.util.AxisAlignedBB;

public class Frustum implements ICamera {
   private ClippingHelper clippingHelper;
   private double xPosition;
   private double yPosition;
   private double zPosition;

   @Override
   public boolean isBoundingBoxInFrustum(AxisAlignedBB box) {
      return this.isBoxInFrustum(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
   }

   @Override
   public boolean isBoxInFrustum(double d, double d2, double d3, double d4, double d5, double d6) {
      return this.clippingHelper
         .isBoxInFrustum(
            d - this.xPosition, d2 - this.yPosition, d3 - this.zPosition, d4 - this.xPosition, d5 - this.yPosition, d6 - this.zPosition
         );
   }

   public Frustum() {
      this(ClippingHelperImpl.getInstance());
   }

   public Frustum(ClippingHelper clippingHelper2) {
      this.clippingHelper = clippingHelper2;
   }

   // A new camera can share the previous frame's mutable clipping helper.
   public static final class Snapshot {
      private final float[] planes = new float[6 * 4];
      private double x;
      private double y;
      private double z;
      private boolean valid;
      private boolean disabled;

      public void invalidate() {
         this.valid = false;
      }

      public boolean update(ICamera camera) {
         if (camera == null || camera.getClass() != Frustum.class) {
            this.valid = false;
            return true;
         }
         Frustum view = (Frustum)camera;
         ClippingHelper clip = view.clippingHelper;
         boolean changed = !this.valid || this.disabled != clip.disabled
            || this.x != view.xPosition || this.y != view.yPosition || this.z != view.zPosition;
         this.valid = true;
         this.disabled = clip.disabled;
         this.x = view.xPosition;
         this.y = view.yPosition;
         this.z = view.zPosition;
         if (!this.disabled) {
            int index = 0;
            for (int i = 0; i < 6; ++i) {
               float[] plane = clip.frustum[i];
               for (int j = 0; j < 4; ++j) {
                  if (this.planes[index] != plane[j]) {
                     this.planes[index] = plane[j];
                     changed = true;
                  }
                  ++index;
               }
            }
         }
         return changed;
      }
   }

   public boolean isBoxInFrustumFully(double d, double d2, double d3, double d4, double d5, double d6) {
      return this.clippingHelper
         .isBoxInFrustumFully(d - this.xPosition, d2 - this.yPosition, d3 - this.zPosition, d4 - this.xPosition, d5 - this.yPosition, d6 - this.zPosition);
   }

   @Override
   public void setPosition(double d, double d2, double d3) {
      this.xPosition = d;
      this.yPosition = d2;
      this.zPosition = d3;
   }
}
