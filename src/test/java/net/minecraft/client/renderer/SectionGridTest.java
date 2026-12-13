package net.minecraft.client.renderer;

import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.culling.ClippingHelper;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import org.junit.Test;

public final class SectionGridTest {
   @Test
   public void wrapsSectionsAtViewEdges() {
      ViewFrustum grid = new ViewFrustum(null, 3, null, RenderChunk::new);
      for (int eye : new int[]{0, -1, -16, 15, -256, 255, 256, -257, 300000, -29999984, 0}) {
         grid.updateChunkPositions(eye - 0.01, -eye);
         for (RenderChunk section : grid.renderChunks) {
            BlockPos pos = section.getPosition();
            check(grid.getRenderChunk(pos) == section);
            check(grid.getRenderChunk(pos.add(15, 15, 15)) == section);
            check(grid.getRenderChunk(pos.add(112, 0, 0)) == null);
            check(grid.getRenderChunk(pos.add(0, 0, -112)) == null);
            check(section.regionX == Math.floorDiv(pos.getX(), 256) * 256);
            check(section.regionZ == Math.floorDiv(pos.getZ(), 256) * 256);
            for (EnumFacing face : EnumFacing.VALUES) {
               check(section.getRenderChunkNeighbour(face) == grid.getRenderChunk(pos.offset(face, 16)));
            }
            section.setNeedsUpdate(false);
         }
      }
      check(grid.getRenderChunk(-1, -1, 0) == null && grid.getRenderChunk(0, 256, 0) == null);
      grid.markBlocksForUpdate(-1, -2, -1, 0, 0, 0);
      grid.markBlocksForUpdate(-1, 255, -1, 0, 258, 0);
      grid.markBlocksForUpdate(112, 32, 0, 112, 32, 0);
      int dirty = 0;
      for (RenderChunk section : grid.renderChunks) {
         if (section.isNeedsUpdate()) {
            ++dirty;
            int y = section.getPosition().getY();
            check(y == 0 || y == 240);
         }
      }
      check(dirty == 8);
      checkStationaryCamera();
      grid.deleteGlResources();
      System.out.println("SectionGridTest OK: stationary zoom, 11 ring moves, six neighbors, negative and Y boundaries");
   }

   private static void checkStationaryCamera() {
      ClippingHelper clip = new ClippingHelper();
      for (float[] plane : clip.frustum) plane[3] = 1;
      clip.frustum[0][0] = -1;
      clip.frustum[0][2] = 0.25F;
      Frustum camera = new Frustum(clip);
      Frustum.Snapshot last = new Frustum.Snapshot();
      check(last.update(camera));
      check(!camera.isBoxInFrustum(32, 0, 32, 48, 16, 48));
      check(!last.update(new Frustum(clip)));
      clip.frustum[0][2] = 1;
      check(last.update(camera));
      check(camera.isBoxInFrustum(32, 0, 32, 48, 16, 48));
      check(!last.update(camera));
      for (float[] plane : clip.frustum) {
         for (int i = 0; i < 4; ++i) {
            float old = plane[i];
            plane[i] = Math.nextUp(old);
            check(last.update(camera) && !last.update(camera));
            plane[i] = old;
            check(last.update(camera));
         }
      }
      camera.setPosition(-0.125, 0, 0);
      check(last.update(camera) && !last.update(camera));
      clip.disabled = true;
      check(last.update(camera));
      clip.frustum[0][2] = 0.25F;
      check(!last.update(camera));
      clip.disabled = false;
      check(last.update(camera) && !last.update(camera));
      Frustum custom = new Frustum(clip) {};
      check(last.update(custom) && last.update(custom));
      check(last.update(camera) && !last.update(camera));
   }

   private static void check(boolean value) {
      if (!value) throw new AssertionError();
   }
}
