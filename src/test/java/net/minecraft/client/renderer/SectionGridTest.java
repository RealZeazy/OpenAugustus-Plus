package net.minecraft.client.renderer;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import net.minecraft.client.renderer.chunk.ChunkCompileTaskGenerator;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.chunk.SetVisibility;
import net.minecraft.client.renderer.culling.ClippingHelper;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumWorldBlockLayer;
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
      checkShadowSections();
      grid.deleteGlResources();
      System.out.println("SectionGridTest OK: moving shadows, stationary zoom, 11 ring moves, six neighbors, negative and Y boundaries");
   }

   @Test
   public void relightingRebuildsWithoutOpeningSectionPortals() {
      ViewFrustum grid = new ViewFrustum(null, 2, null, RenderChunk::new);
      grid.updateChunkPositions(0, 0);
      for (RenderChunk section : grid.renderChunks) {
         section.setNeedsUpdate(false);
         CompiledChunk mesh = corridor(EnumFacing.NORTH);
         mesh.setLayerUsed(EnumWorldBlockLayer.SOLID);
         section.setCompiledChunk(mesh);
         section.getRenderInfo().recordVisibility(0);
      }

      check(!grid.markBlocksForUpdate(-1, 63, -1, 1, 65, 1, false));
      int dirty = 0;
      for (RenderChunk section : grid.renderChunks) {
         if (section.isNeedsUpdate()) ++dirty;
         check(section.getRenderInfo().visibilityUnchanged());
      }
      check(dirty == 8);
      RenderChunk empty = grid.getRenderChunk(0, 96, 0);
      empty.setCompiledChunk(corridor(EnumFacing.NORTH));
      check(grid.markBlocksForUpdate(0, 96, 0, 0, 96, 0, false));
      check(empty.isNeedsUpdate() && empty.getRenderInfo().visibilityUnchanged());

      RenderChunk section = grid.getRenderChunk(-1, 64, -1);
      ChunkCompileTaskGenerator relight = section.makeCompileTaskChunk();
      check(!section.isNeedsUpdate() && section.getRenderInfo().visibilityUnchanged());
      section.markLightForUpdate();
      check(relight.isFinished() && section.isNeedsUpdate() && section.getRenderInfo().visibilityUnchanged());

      grid.markBlocksForUpdate(-1, 64, -1, -1, 64, -1);
      check(!section.getRenderInfo().visibilityUnchanged());
      ChunkCompileTaskGenerator rebuild = section.makeCompileTaskChunk();
      section.markLightForUpdate();
      check(rebuild.isFinished() && section.isNeedsUpdate() && !section.getRenderInfo().visibilityUnchanged());
      grid.updateChunkPositions(1024, 1024);
      section.markLightForUpdate();
      check(section.hasPendingGeometry() && section.getCompiledChunk() == CompiledChunk.DUMMY);
      grid.deleteGlResources();
   }

   @Test
   public void reusesOnlyUnchangedSectionPortals() {
      RenderChunk section = new RenderChunk(null, null, new BlockPos(-16, 64, -32), 0);
      RenderGlobal.ContainerLocalRenderInformation info = section.getRenderInfo();
      section.setNeedsUpdate(false);
      section.setCompiledChunk(corridor(EnumFacing.NORTH));
      info.recordVisibility(0);

      CompiledChunk replacement = corridor(EnumFacing.NORTH);
      replacement.setLayerUsed(EnumWorldBlockLayer.TRANSLUCENT);
      section.setCompiledChunk(replacement);
      check(info.visibilityUnchanged());
      section.setCompiledChunk(corridor(EnumFacing.SOUTH));
      check(!info.visibilityUnchanged());

      info.recordVisibility(0);
      section.setNeedsUpdate(true);
      check(!info.visibilityUnchanged());
      info.recordVisibility(0);
      section.setNeedsUpdate(false);
      check(!info.visibilityUnchanged());

      section.setCompiledChunk(CompiledChunk.DUMMY);
      info.recordVisibility(0);
      SetVisibility open = new SetVisibility();
      open.setAllVisible(true);
      replacement.setVisibility(open);
      section.setCompiledChunk(replacement);
      check(info.visibilityUnchanged());
      open.setVisible(EnumFacing.DOWN, EnumFacing.EAST, false);
      check(!info.visibilityUnchanged());
   }

   @Test
   public void ignoresOnlyDuplicateEdgesToEarlierOpenSections() {
      ViewFrustum grid = new ViewFrustum(null, 2, null, RenderChunk::new);
      grid.updateChunkPositions(0, 0);
      RenderChunk roof = grid.getRenderChunk(0, 64, 16);
      RenderChunk below = grid.getRenderChunk(0, 48, 16);
      RenderGlobal.ContainerLocalRenderInformation source = roof.getRenderInfo();
      RenderGlobal.ContainerLocalRenderInformation target = below.getRenderInfo();
      List<RenderGlobal.ContainerLocalRenderInformation> order = Arrays.asList(source, target);
      SetVisibility portals = new SetVisibility();
      portals.setAllVisible(true);
      portals.setVisible(EnumFacing.NORTH, EnumFacing.DOWN, false);
      CompiledChunk mesh = new CompiledChunk();
      mesh.setVisibility(portals);
      roof.setCompiledChunk(mesh);
      roof.setNeedsUpdate(false);
      below.setNeedsUpdate(false);
      source.facing = EnumFacing.SOUTH;
      source.recordVisibility(0);
      target.recordVisibility(1);
      source.offerExits(mesh.getVisibleExits(1 << EnumFacing.NORTH.ordinal()));
      source.takeExits(2);

      roof.setNeedsUpdate(true);
      check(source.changesOnlyRedundantExits(order, 1, 72, 1));
      below.setCompiledChunk(corridor(EnumFacing.WEST));
      check(!source.changesOnlyRedundantExits(order, 1, 72, 1));
      below.setCompiledChunk(CompiledChunk.DUMMY);
      check(!source.changesOnlyRedundantExits(Arrays.asList(source, source), 1, 72, 1));

      source.recordVisibility(0);
      roof.setNeedsUpdate(false);
      check(source.changesOnlyRedundantExits(order, 1, 72, 1));
      source.takeExits(1);
      check(!source.changesOnlyRedundantExits(order, 1, 72, 1));
      source.takeExits(2);
      portals.setAllVisible(false);
      check(!source.changesOnlyRedundantExits(order, 1, 72, 1));
      grid.deleteGlResources();
   }

   @Test
   public void rechecksBothSidesOfTheTraversalFrontier() {
      ClippingHelper clip = new ClippingHelper();
      for (float[] plane : clip.frustum) plane[3] = 1;
      clip.frustum[0][0] = -1;
      clip.frustum[0][3] = 32;
      Frustum camera = new Frustum(clip);
      RenderChunk eye = new RenderChunk(null, null, new BlockPos(48, 64, 0), 0);
      RenderChunk inside = new RenderChunk(null, null, new BlockPos(16, 64, 0), 1);
      RenderChunk outside = new RenderChunk(null, null, new BlockPos(32, 64, 0), 2);
      List<RenderGlobal.ContainerLocalRenderInformation> order = Arrays.asList(eye.getRenderInfo(), inside.getRenderInfo());
      List<RenderChunk> clipped = Collections.singletonList(outside);

      check(RenderGlobal.matchesTerrainFrustum(camera, 1, order, clipped));
      camera.setPosition(-0.25, 0, 0);
      check(RenderGlobal.matchesTerrainFrustum(camera, 2, order, clipped));
      camera.setPosition(0.25, 0, 0);
      check(!RenderGlobal.matchesTerrainFrustum(camera, 3, order, clipped));
      clip.frustum[0][3] = 15;
      check(!RenderGlobal.matchesTerrainFrustum(camera, 4, order, clipped));
      clip.frustum[0][3] = 32;
      camera.setPosition(0, 0, 0);
      check(!RenderGlobal.matchesTerrainFrustum(new Frustum(clip) {}, 5, order, clipped));
   }

   private static CompiledChunk corridor(EnumFacing exit) {
      SetVisibility visibility = new SetVisibility();
      visibility.setVisible(EnumFacing.UP, exit, true);
      CompiledChunk mesh = new CompiledChunk();
      mesh.setVisibility(visibility);
      return mesh;
   }

   private static void checkShadowSections() {
      ViewFrustum grid = new ViewFrustum(null, 4, null, RenderChunk::new);
      ShadowSections shadows = new ShadowSections();
      grid.updateChunkPositions(-0.01, 0);
      check(shadows.update(-1, 5, 0, 4, 16, 0, 0));
      Set<RenderChunk> overhead = collect(shadows, grid);
      check(overhead.size() == 150);
      for (int x = -3; x <= 1; ++x) {
         for (int y = 3; y < 9; ++y) {
            for (int z = -2; z <= 2; ++z) check(overhead.contains(grid.getRenderChunk(x << 4, y << 4, z << 4)));
         }
      }

      check(shadows.update(-1, 5, 0, 4, 16, 0.6F, 0));
      Set<RenderChunk> angled = collect(shadows, grid);
      check(!overhead.equals(angled));
      check(!shadows.update(-1, 5, 0, 4, 16, 0.6001F, 0));
      check(shadows.update(-1, 5, 0, 4, 16, 0.6F, 60));
      Set<RenderChunk> tilted = collect(shadows, grid);
      check(!tilted.equals(angled));
      check(shadows.update(-1, 5, 0, 4, 16, 1.57F, 60));
      Set<RenderChunk> sunset = collect(shadows, grid);
      check(shadows.update(-1, 5, 0, 4, 16, 1.58F, 60));
      check(!sunset.equals(collect(shadows, grid)));
      check(shadows.update(0, 5, 0, 4, 16, 1.58F, 60));
      check(shadows.update(0, 5, 0, 4, 17, 1.58F, 60));
      check(shadows.update(0, 5, 0, 4, 48, 1.58F, 60));
      check(collect(shadows, grid).size() == grid.renderChunks.length);
      check(!shadows.update(0, 5, 0, 4, -1, 2, 0));
      shadows.invalidate();
      check(shadows.update(0, 5, 0, 4, -1, 2, 0));
      check(shadows.update(-1, 5, 0, 4, 16, 0, 0));
      check(collect(shadows, grid).equals(overhead));
      grid.deleteGlResources();
   }

   private static Set<RenderChunk> collect(ShadowSections shadows, ViewFrustum grid) {
      Set<RenderChunk> sections = new HashSet<>();
      Iterator<?> it = shadows.iterator(grid);
      while (it.hasNext()) {
         RenderChunk section = (RenderChunk)it.next();
         if (section != null) check(sections.add(section));
      }
      return sections;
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
      last.invalidate();
      check(last.update(camera) && !last.update(camera));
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
