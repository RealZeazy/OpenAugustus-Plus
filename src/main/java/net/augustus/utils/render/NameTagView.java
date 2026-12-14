package net.augustus.utils.render;

// Software equivalent of the fixed-function billboard, in eye space.
final class NameTagView {
   private static final float SCALE = -0.016666668F * 1.6F;
   final float[] matrix = new float[16];
   private float yaw;
   private float pitch;
   private float ox, oy, oz;
   private float xx, xy, xz, yx, yy, yz;

   void reset() {
      this.yaw = Float.NaN;
   }

   void transform(float x, float y, float z, float yaw, float pitch) {
      float[] m = this.matrix;
      this.ox = m[0] * x + m[4] * y + m[8] * z + m[12];
      this.oy = m[1] * x + m[5] * y + m[9] * z + m[13];
      this.oz = m[2] * x + m[6] * y + m[10] * z + m[14];

      if (this.yaw == yaw && this.pitch == pitch) {
         return;
      }
      this.yaw = yaw;
      this.pitch = pitch;
      float sy = (float)Math.sin(Math.toRadians(-yaw));
      float cy = (float)Math.cos(Math.toRadians(-yaw));
      float sx = (float)Math.sin(Math.toRadians(pitch));
      float cx = (float)Math.cos(Math.toRadians(pitch));
      this.xx = SCALE * (m[0] * cy - m[8] * sy);
      this.xy = SCALE * (m[1] * cy - m[9] * sy);
      this.xz = SCALE * (m[2] * cy - m[10] * sy);
      this.yx = SCALE * (m[4] * cx + (m[0] * sy + m[8] * cy) * sx);
      this.yy = SCALE * (m[5] * cx + (m[1] * sy + m[9] * cy) * sx);
      this.yz = SCALE * (m[6] * cx + (m[2] * sy + m[10] * cy) * sx);
   }

   float x(float u, float v) {
      return this.ox + this.xx * u + this.yx * v;
   }

   float y(float u, float v) {
      return this.oy + this.xy * u + this.yy * v;
   }

   float z(float u, float v) {
      return this.oz + this.xz * u + this.yz * v;
   }
}
