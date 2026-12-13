package net.minecraft.client.renderer.entity.cosmetic;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.resources.download.IFileDownloadListener;

public class PlayerConfigurationReceiver implements IFileDownloadListener {
   private String player = null;

   public PlayerConfigurationReceiver(String str) {
      this.player = str;
   }

   @Override
   public void fileDownloadFinished(String str, byte[] bytes, Throwable t) {
      if (bytes != null) {
         try {
            String str2 = new String(bytes, "ASCII");
            JsonElement elem = new JsonParser().parse(str2);
            PlayerConfiguration playerConfiguration = new PlayerConfigurationParser(this.player).parsePlayerConfiguration(elem);
            if (playerConfiguration != null) {
               playerConfiguration.setInitialized(true);
               PlayerConfigurations.setPlayerConfiguration(this.player, playerConfiguration);
            }
         } catch (Exception e) {
            RenderLog.debug("Error parsing configuration: " + str + ", " + e.getClass().getName() + ": " + e.getMessage());
         }
      }
   }
}
