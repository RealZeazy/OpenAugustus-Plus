package net.minecraft.client.renderer.entity;

import java.util.ArrayList;
import java.util.List;
import net.augustus.utils.render.ItemModelListCache;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemTransformVec3f;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumWorldBlockLayer;

final class HeldItemMeshes {
   private final List<PlayerMesh> meshes = new ArrayList<>();
   private final ItemModelListCache descriptions = new ItemModelListCache();

   static IBakedModel ordinaryModel(RenderItem renderer, ItemStack stack) {
      if (stack.getItem() instanceof ItemBlock) {
         Block block = Block.getBlockFromItem(stack.getItem());
         if (block.getRenderType() == 2 || block.getBlockLayer() == EnumWorldBlockLayer.TRANSLUCENT) return null;
      }
      IBakedModel model = renderer.getItemModelMesher().getItemModel(stack);
      return model != null && model.getClass() == SimpleBakedModel.class && !model.isBuiltInRenderer() ? model : null;
   }

   PlayerMesh get(IBakedModel model, ItemStack stack) {
      ItemTransformVec3f transform = model.getItemCameraTransforms().thirdPerson;
      if (transform != ItemTransformVec3f.DEFAULT) {
         float x = transform.scale.x + ItemCameraTransforms.offsetScaleX;
         if (x <= 0 || x != transform.scale.y + ItemCameraTransforms.offsetScaleY || x != transform.scale.z + ItemCameraTransforms.offsetScaleZ) {
            return null;
         }
      }
      ItemModelListCache.Entry entry = this.descriptions.get(model);
      if (entry.empty || entry.emissive) return null;
      long key = RenderItem.modelListKey(entry, -1, stack);
      if (key == ItemModelListCache.NO_KEY) return null;
      for (int i = 0; i < this.meshes.size(); i++) {
         PlayerMesh mesh = this.meshes.get(i);
         if (mesh.model == model && mesh.tintKey == key) return mesh;
      }
      // Never evict a VBO that is referenced by an unsubmitted group.
      if (this.meshes.size() == 128) return null;
      PlayerMesh mesh = PlayerMesh.bake(model, stack, entry, key);
      if (mesh != null) this.meshes.add(mesh);
      return mesh;
   }

   void release(boolean current) {
      for (PlayerMesh mesh : this.meshes) mesh.release(current);
      this.meshes.clear();
      this.descriptions.clear();
   }
}
