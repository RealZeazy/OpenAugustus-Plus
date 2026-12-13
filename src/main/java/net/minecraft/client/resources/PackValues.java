package net.minecraft.client.resources;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.StringTokenizer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.util.BlockPos;

public final class PackValues {

   private PackValues() {
   }

   public static int[] toPrimitive(Integer[] nums) {
      if (nums == null) {
         return null;
      } else if (nums.length == 0) {
         return new int[0];
      } else {
         int[] ints = new int[nums.length];

         for (int i = 0; i < ints.length; i++) {
            ints[i] = nums[i];
         }

         return ints;
      }
   }

   public static Boolean parseBoolean(String str, Boolean bool) {
      try {
         if (str == null) {
            return bool;
         } else {
            str = str.trim().toLowerCase();
            return str.equals("true") ? Boolean.TRUE : (str.equals("false") ? Boolean.FALSE : bool);
         }
      } catch (NumberFormatException e) {
         return bool;
      }
   }

   public static float clamp(float f, float f2, float f3) {
      return f < f2 ? f2 : (f > f3 ? f3 : f);
   }

   private static String arrayToString(Object[] array, String str) {
      if (array == null) {
         return "";
      } else {
         StringBuffer sb = new StringBuffer(array.length * 5);

         for (int i = 0; i < array.length; i++) {
            Object obj = array[i];
            if (i > 0) {
               sb.append(str);
            }

            sb.append(obj);
         }

         return sb.toString();
      }
   }

   public static String arrayToString(int[] ints, String str) {
      if (ints == null) {
         return "";
      } else {
         StringBuffer sb = new StringBuffer(ints.length * 5);

         for (int i = 0; i < ints.length; i++) {
            int n = ints[i];
            if (i > 0) {
               sb.append(str);
            }

            sb.append(n);
         }

         return sb.toString();
      }
   }

   public static String arrayToString(Object[] array) {
      return arrayToString(array, ", ");
   }

   public static String listToString(List list, String str) {
      if (list == null) {
         return "";
      } else {
         StringBuffer sb = new StringBuffer(list.size() * 5);

         for (int i = 0; i < list.size(); i++) {
            Object obj = list.get(i);
            if (i > 0) {
               sb.append(str);
            }

            sb.append(obj);
         }

         return sb.toString();
      }
   }

   public static String listToString(List list) {
      return listToString(list, ", ");
   }

   public static int parseInt(String str, int n) {
      try {
         if (str == null) {
            return n;
         } else {
            str = str.trim();
            return Integer.parseInt(str);
         }
      } catch (NumberFormatException e) {
         return n;
      }
   }

   public static boolean equalsOne(Object obj, Object[] array) {
      if (array == null) {
         return false;
      } else {
         for (int i = 0; i < array.length; i++) {
            if (equals(obj, array[i])) {
               return true;
            }
         }

         return false;
      }
   }

   public static String arrayToString(float[] floats, String str) {
      if (floats == null) {
         return "";
      } else {
         StringBuffer sb = new StringBuffer(floats.length * 5);

         for (int i = 0; i < floats.length; i++) {
            float f = floats[i];
            if (i > 0) {
               sb.append(str);
            }

            sb.append(f);
         }

         return sb.toString();
      }
   }

   public static String arrayToString(int[] ints) {
      return arrayToString(ints, ", ");
   }

   public static int intHash(int n) {
      n = n ^ 61 ^ n >> 16;
      n += n << 3;
      n ^= n >> 4;
      n *= 668265261;
      return n ^ n >> 15;
   }

   public static boolean between(float f, float f2, float f3) {
      return f >= f2 && f <= f3;
   }

   public static String normalize(String str) {
      return str == null ? "" : str;
   }

   public static int[] addIntToArray(int[] ints, int n) {
      return addIntsToArray(ints, new int[]{n});
   }

   public static boolean equalsOne(int n, int[] ints) {
      for (int i = 0; i < ints.length; i++) {
         if (ints[i] == n) {
            return true;
         }
      }

      return false;
   }

   public static int getRandom(BlockPos pos, int n) {
      int n2 = intHash(n + 37);
      n2 = intHash(n2 + pos.getX());
      n2 = intHash(n2 + pos.getZ());
      return intHash(n2 + pos.getY());
   }

   public static float limitTo1(float f) {
      return f < 0.0F ? 0.0F : (f > 1.0F ? 1.0F : f);
   }

   public static Object[] addObjectsToArray(Object[] array, Object[] array2) {
      if (array == null) {
         throw new NullPointerException("The given array is NULL");
      } else if (array2.length == 0) {
         return array;
      } else {
         int length = array.length;
         int n = length + array2.length;
         Object[] array3 = (Object[])Array.newInstance(array.getClass().getComponentType(), n);
         System.arraycopy(array, 0, array3, 0, length);
         System.arraycopy(array2, 0, array3, length, array2.length);
         return array3;
      }
   }

   public static String[] tokenize(String str, String str2) {
      StringTokenizer stringTokenizer = new StringTokenizer(str, str2);
      ArrayList list = new ArrayList();

      while (stringTokenizer.hasMoreTokens()) {
         list.add(stringTokenizer.nextToken());
      }

      return (String[])list.toArray(new String[list.size()]);
   }

   private static String[] splitRelease(String str) {
      if (str != null && str.length() > 0) {
         Matcher matcher = Pattern.compile("([A-Z])([0-9]+)(.*)").matcher(str);
         if (!matcher.matches()) {
            return new String[]{"", "", ""};
         } else {
            String str2 = normalize(matcher.group(1));
            String str3 = normalize(matcher.group(2));
            String str4 = normalize(matcher.group(3));
            return new String[]{str2, str3, str4};
         }
      } else {
         return new String[]{"", "", ""};
      }
   }

   public static Object[] addObjectToArray(Object[] array, Object obj, int n) {
      ArrayList list = new ArrayList<>(Arrays.asList(array));
      list.add(n, obj);
      return list.toArray((Object[])Array.newInstance(array.getClass().getComponentType(), list.size()));
   }

   public static Object[] addObjectToArray(Object[] array, Object obj) {
      if (array == null) {
         throw new NullPointerException("The given array is NULL");
      } else {
         int length = array.length;
         int n = length + 1;
         Object[] array2 = (Object[])Array.newInstance(array.getClass().getComponentType(), n);
         System.arraycopy(array, 0, array2, 0, length);
         array2[length] = obj;
         return array2;
      }
   }

   private static int[] addIntsToArray(int[] ints, int[] ints2) {
      if (ints != null && ints2 != null) {
         int length = ints.length;
         int[] ints3 = new int[length + ints2.length];
         System.arraycopy(ints, 0, ints3, 0, length);
         System.arraycopy(ints2, 0, ints3, 0 + length, ints2.length);
         return ints3;
      } else {
         throw new NullPointerException("The given array is NULL");
      }
   }

   public static int compareRelease(String str, String str2) {
      String[] strings = splitRelease(str);
      String[] strings2 = splitRelease(str2);
      String str3 = strings[0];
      String str4 = strings2[0];
      if (!str3.equals(str4)) {
         return str3.compareTo(str4);
      } else {
         int n = parseInt(strings[1], -1);
         int n2 = parseInt(strings2[1], -1);
         if (n != n2) {
            return n - n2;
         } else {
            String str5 = strings[2];
            String str6 = strings2[2];
            if (!str5.equals(str6)) {
               if (str5.isEmpty()) {
                  return 1;
               }

               if (str6.isEmpty()) {
                  return -1;
               }
            }

            return str5.compareTo(str6);
         }
      }
   }

   public static boolean isSameOne(Object obj, Object[] array) {
      if (array == null) {
         return false;
      } else {
         for (int i = 0; i < array.length; i++) {
            if (obj == array[i]) {
               return true;
            }
         }

         return false;
      }
   }

   public static float parseFloat(String str, float f) {
      try {
         if (str == null) {
            return f;
         } else {
            str = str.trim();
            return Float.parseFloat(str);
         }
      } catch (NumberFormatException e) {
         return f;
      }
   }

   public static boolean parseOptionalBoolean(String str, boolean flag) {
      try {
         if (str == null) {
            return flag;
         } else {
            str = str.trim();
            return Boolean.parseBoolean(str);
         }
      } catch (NumberFormatException e) {
         return flag;
      }
   }

   public static boolean equals(Object obj, Object obj2) {
      return obj == obj2 || obj != null && obj.equals(obj2);
   }

   public static double clamp(double d, double d2, double d3) {
      return d < d2 ? d2 : (d > d3 ? d3 : d);
   }

   public static boolean isTrue(Boolean bool) {
      return bool != null && bool;
   }

   public static int clamp(int n, int n2, int n3) {
      return n < n2 ? n2 : (n > n3 ? n3 : n);
   }
}
