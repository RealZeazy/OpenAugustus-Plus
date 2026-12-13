package net.minecraft.client.renderer.entity.model;

import java.util.HashMap;
import java.util.Map;

final class RendererOverrides<T> {
   private final Map<Class<?>, T> previous = new HashMap<>();
   private final Map<Class<?>, T> installed = new HashMap<>();
   private Map<Class<?>, T> target;

   boolean owns(Class<?> type, Object renderer) {
      return renderer != null && installed.get(type) == renderer;
   }

   void put(Map<Class<?>, T> renderers, Class<?> type, T renderer) {
      target = renderers;
      if (!installed.containsKey(type) && target.containsKey(type)) {
         previous.put(type, target.get(type));
      }
      T old = target.put(type, renderer);
      installed.put(type, renderer);
      if (old != renderer) {
         invalidateInherited(type, old);
      }
   }

   // The dispatchers memoize superclass hits (including null) in the same map as registrations.
   private void invalidateInherited(Class<?> type, T old) {
      target.entrySet().removeIf(entry -> entry.getValue() == old && type != entry.getKey()
            && type.isAssignableFrom(entry.getKey()) && !installed.containsKey(entry.getKey()));
   }

   void restore() {
      for (Map.Entry<Class<?>, T> entry : installed.entrySet()) {
         Class<?> type = entry.getKey();
         T renderer = entry.getValue();
         invalidateInherited(type, renderer);
         if (target.get(type) == renderer) {
            if (previous.containsKey(type)) {
               target.put(type, previous.get(type));
            } else {
               target.remove(type);
            }
         }
      }
      installed.clear();
      previous.clear();
      target = null;
   }
}
