import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import net.augustus.alt.AltUsernameGenerator;
import net.augustus.ui.account.SyllableUsernameGenerator;
import net.augustus.utils.OSUtil;
import net.minecraft.client.main.Main;

public class Start {
   public static Object[] concat(Object[] array, Object[] array2) {
      Object[] array3 = Arrays.copyOf(array, array.length + array2.length);
      System.arraycopy(array2, 0, array3, array.length, array2.length);
      return array3;
   }

   public static void main(String[] args) {
      String[] safeArgs = args != null ? args : new String[0];
      List<String> finalArgs = new ArrayList<>();

      if (!hasOption(safeArgs, "--version")) {
         finalArgs.add("--version");
         finalArgs.add("beta");
      }
      if (!hasOption(safeArgs, "--username")) {
         String username = ThreadLocalRandom.current().nextBoolean() ? SyllableUsernameGenerator.generateUsername() : AltUsernameGenerator.generateUsername(16);
         if (!username.isEmpty()) {
            // The client logs in with this same name once it has started, see Augustus.initializeClient.
            System.setProperty("openaugustus.startupUsername", username);
            finalArgs.add("--username");
            finalArgs.add(username);
         }
      }
      if (!hasOption(safeArgs, "--accessToken")) {
         finalArgs.add("--accessToken");
         finalArgs.add("0");
      }
      if (!hasOption(safeArgs, "--assetsDir")) {
         finalArgs.add("--assetsDir");
         finalArgs.add(resolveAssetsDir());
      }
      if (!hasOption(safeArgs, "--gameDir")) {
         finalArgs.add("--gameDir");
         finalArgs.add(resolveGameDir());
      }
      if (!hasOption(safeArgs, "--assetIndex")) {
         finalArgs.add("--assetIndex");
         finalArgs.add("1.8");
      }
      if (!hasOption(safeArgs, "--userProperties")) {
         finalArgs.add("--userProperties");
         finalArgs.add("{}");
      }

      finalArgs.addAll(Arrays.asList(safeArgs));
      Main.main(finalArgs.toArray(new String[0]));
   }

   private static boolean hasOption(String[] args, String option) {
      for (String arg : args) {
         if (option.equals(arg) || arg.startsWith(option + "=")) {
            return true;
         }
      }
      return false;
   }

   private static File resolveMinecraftDir() {
      String osName = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
      if (osName.contains("win")) {
         String appData = System.getenv("APPDATA");
         if (appData != null && !appData.isEmpty()) {
            File appDataMc = new File(appData, ".minecraft");
            if (appDataMc.isDirectory()) {
               return appDataMc;
            }
         }
      }
      return new File(OSUtil.detectOS().getMinecraftDirectory());
   }

   private static String resolveGameDir() {
      File mcDir = resolveMinecraftDir();
      if (mcDir.isDirectory()) {
         return mcDir.getAbsolutePath();
      }
      return ".";
   }

   private static String resolveAssetsDir() {
      File localAssets = new File("assets");
      if (new File(localAssets, "indexes/1.8.json").isFile()) {
         return localAssets.getAbsolutePath();
      }

      File mcAssets = new File(resolveMinecraftDir(), "assets");
      if ((new File(mcAssets, "indexes/1.8.json")).isFile()) {
         return mcAssets.getAbsolutePath();
      }

      return "assets";
   }
}
