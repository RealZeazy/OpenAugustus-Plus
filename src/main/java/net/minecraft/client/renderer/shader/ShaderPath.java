package net.minecraft.client.renderer.shader;

public final class ShaderPath {
   private ShaderPath() {
   }

   public static String normalize(String name) {
      if (name == null || name.indexOf(':') >= 0 || name.indexOf('\\') >= 0 || name.indexOf('\0') >= 0) {
         return null;
      }
      int first = name.startsWith("/") ? 1 : 0;
      if (first == name.length()) {
         return "";
      }
      if (!name.endsWith("/") && !name.contains("//") && !name.contains("/.") && name.charAt(first) != '.') {
         return name.substring(first);
      }
      StringBuilder path = new StringBuilder(name.length());
      while (first < name.length()) {
         int end = name.indexOf('/', first);
         if (end == -1) {
            end = name.length();
         }
         String part = name.substring(first, end);
         if (part.equals("..")) {
            if (path.length() == 0) {
               return null;
            }
            path.setLength(Math.max(0, path.lastIndexOf("/")));
         } else if (!part.isEmpty() && !part.equals(".")) {
            if (path.length() > 0) {
               path.append('/');
            }
            path.append(part);
         }
         first = end + 1;
      }
      return path.toString();
   }
}
