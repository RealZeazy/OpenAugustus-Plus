package net.augustus.ui.config;

import net.augustus.Augustus;
import net.augustus.ClientManagers;
import net.augustus.clickgui.ClickGuiWindow;
import net.augustus.clickgui.CreateConfigScreen;
import net.augustus.clickgui.ModuleSettingsPanel;
import net.augustus.config.ClipboardConfigCodec;
import net.augustus.config.ConfigManager;
import net.augustus.config.ConfigPreviewHelper;
import net.augustus.config.ConfigMigration;
import net.augustus.config.ConfigToggles;
import net.augustus.config.ModuleConfigStorage;
import net.augustus.config.ModuleSettingsConfigSection;
import net.augustus.font.CustomFontUtil;
import net.augustus.font.FontManager;
import net.augustus.modules.Categorys;
import net.augustus.modules.FeatureBase;
import net.augustus.modules.Module;
import net.augustus.modules.render.ClickGui;
import net.augustus.render.RenderUtil;
import net.augustus.settings.KeybindSetting;
import net.augustus.settings.Setting;
import net.augustus.settings.SettingVisibilityRegistry;
import net.augustus.settings.property.codec.JsonCodecRegistryHolder;
import net.augustus.settings.options.NotificationCategoryOption;
import net.augustus.settings.property.AbstractConfigProperty;
import net.augustus.settings.property.ConfigProperty;
import net.augustus.settings.property.IntegerProperty;
import net.augustus.ui.notifications.NotificationLevel;
import net.augustus.ui.notifications.NotificationManager;
import net.augustus.ui.widgets.SmoothScrollBar;
import net.augustus.utils.ChatUtil;
import net.augustus.utils.audio.ClientSounds;
import net.augustus.utils.file.ClientFileUtil;
import net.augustus.utils.file.ClientPaths;
import net.augustus.utils.file.DirectoryWatchService;
import net.augustus.utils.file.DirectoryWatcher;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.network.PacketThreadUtil;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

public class ConfigSystemPanel extends ClickGuiWindow {
   private static final float LOAD_BUTTON_SMALL_WIDTH;
   private static final float CREATE_BUTTON_SMALL_WIDTH;
   private static final float MY_CONFIGS_HEADER_WIDTH;
   private final CustomFontUtil itemFont;
   private int userConfigsScrollOffset;
   private final SmoothScrollBar userConfigsScrollBar;
   public final CopyOnWriteArrayList<AbstractConfigListItem> userConfigs;
   public final CopyOnWriteArrayList<AbstractConfigListItem> onlineConfigs;
   private final SmoothScrollBar onlineConfigsScrollBar;
   private int onlineConfigsScrollOffset;
   private CompletableFuture<Boolean> downloadFuture;
   private static final float ONLINE_CONFIGS_HEADER_WIDTH;
   private static final float FOLDER_BUTTON_SMALL_WIDTH;
   private static final float CREATE_BUTTON_WIDTH;
   private static final float REFRESH_BUTTON_WIDTH;
   private static final float FOLDER_BUTTON_WIDTH;
   private final CustomFontUtil headerFont;
   private static final float LOAD_BUTTON_WIDTH;
   private static final float DELETE_BUTTON_WIDTH;
   public CompletableFuture refreshFuture;
   private static final float REFRESH_BUTTON_SMALL_WIDTH;
   private static final String CONFIGS_DIRECTORY = ClientPaths.CLIENT_DIR + File.separator + "configs";
   private static final String ONLINE_CONFIGS_FOLDER = "onlineConfigs";
   private static final float SAVE_BUTTON_SMALL_WIDTH;
   private static final float DELETE_BUTTON_SMALL_WIDTH;
   private static final float RESET_BUTTON_WIDTH;
   private static final float RESET_BUTTON_SMALL_WIDTH;
   // Tracked by name: list entries are recreated whenever a config file changes (file watcher, refresh, save),
   // so holding on to the item object made the highlight silently disappear after such a rebuild.
   private volatile String selectedConfigName;
   private volatile String selectedOnlineConfigName;
   private static final float SAVE_BUTTON_WIDTH;
   private static final Comparator<File> LOCAL_ENTRY_ORDER = Comparator.<File>comparingInt(file -> file.isDirectory() ? 0 : 1)
      .thenComparing(file -> file.getName().toLowerCase());
   private static final int ROW_HEIGHT = 25;
   private static final int TREE_INDENT = 22;
   private static final int MAX_FOLDER_DEPTH = 16;
   private static final float FOLDER_ANIMATION_MS = 180.0F;
   private final Set<String> expandedFolders = ConcurrentHashMap.newKeySet();
   private final Map<String, Float> folderAnimation = new ConcurrentHashMap<>();
   private long lastAnimationTime = System.currentTimeMillis();
   private volatile List<VisibleRow> visibleLocalRows = new ArrayList<>();
   private static final int DRAG_THRESHOLD = 8;
   private String dragCandidateKey;
   private int dragStartX;
   private int dragStartY;
   private boolean draggingEntry;
   // Reading a config header parses the whole file, and the tree is rescanned after every move, create and delete,
   // so a header is kept until its file changes on disk.
   private final Map<String, CachedHeader> headerCache = new ConcurrentHashMap<>();
   private final ModuleSettingsPanel splitSettingsPanel;
   private boolean configSplitMode;
   private String splitConfigName;
   private String splitConfigSubDirectory;
   private Module splitPreviewModule;
   private final Map<String, JsonObject> splitPreviewBackups;
   private int splitModuleScrollOffset;
   private final SmoothScrollBar splitModuleScrollBar;
   private final IntegerProperty splitListWidth;
   private final IntegerProperty splitConfigWidth;
   private final IntegerProperty splitHeaderHeight;
   private boolean draggingSplitListWidth;
   private boolean draggingSplitConfigWidth;
   private boolean draggingSplitHeaderHeight;
   private boolean splitShowOnlineConfigs;
   private int splitConfigListScrollOffset;
   private final SmoothScrollBar splitConfigListScrollBar;
   private final List<VisibleRow> splitVisibleConfigRows = new ArrayList<>();
   private final List<SplitTab> splitTabs = new ArrayList<>();
   private Categorys splitSelectedCategory = Categorys.COMBAT;
   private final List<SplitCategoryTab> splitCategoryTabs = new ArrayList<>();
   private final Map<String, Boolean> splitConfigModuleToggles = new HashMap<>();

   private static final class SplitTab {
      private final String label;
      private final boolean online;
      private final int left;
      private final int right;
      private final int top;
      private final int bottom;

      private SplitTab(String label, boolean online, int left, int right, int top, int bottom) {
         this.label = label;
         this.online = online;
         this.left = left;
         this.right = right;
         this.top = top;
         this.bottom = bottom;
      }
   }

   private static final class SplitCategoryTab {
      private final String label;
      private final Categorys category;
      private final int left;
      private final int right;
      private final int top;
      private final int bottom;

      private SplitCategoryTab(String label, Categorys category, int left, int right, int top, int bottom) {
         this.label = label;
         this.category = category;
         this.left = left;
         this.right = right;
         this.top = top;
         this.bottom = bottom;
      }
   }

   private static final class CachedHeader {
      private final long lastModified;
      private final long length;
      private final String[] info;

      private CachedHeader(long lastModified, long length, String[] info) {
         this.lastModified = lastModified;
         this.length = length;
         this.info = info;
      }
   }

   private static final class VisibleRow {
      private final AbstractConfigListItem item;
      private final float top;
      private final float bottom;

      private VisibleRow(AbstractConfigListItem item, float top, float bottom) {
         this.item = item;
         this.top = top;
         this.bottom = bottom;
      }
   }

   private static final class FolderBlock {
      private final int depth;
      private final float end;
      private final float clipBottom;

      private FolderBlock(int depth, float end, float clipBottom) {
         this.depth = depth;
         this.end = end;
         this.clipBottom = clipBottom;
      }
   }

   private AbstractConfigListItem getSelectedConfig() {
      return this.findLocalEntry(this.selectedConfigName);
   }

   private AbstractConfigListItem findLocalEntry(String name) {
      if (name == null) {
         return null;
      }

      for (AbstractConfigListItem item : this.userConfigs) {
         if (item.getSelectionKey().equals(name)) {
            return item;
         }
      }

      return null;
   }

   private AbstractConfigListItem findOnlineConfigAt(int mouseX, int mouseY) {
      for (AbstractConfigListItem onlineConfig : this.onlineConfigs) {
         if (onlineConfig.getFontRenderer() != null
            && RenderUtil.isHovered(
               (float)(onlineConfig.getX() - 5),
               (float)onlineConfig.getY(),
               (float)((int)(onlineConfig.getFontRenderer().getStringWidth(onlineConfig.getDisplayName()) + 10.0F)),
               (float)(onlineConfig.getHeight() + 2),
               mouseX,
               mouseY
            )) {
            return onlineConfig;
         }
      }
      return null;
   }

   private AbstractConfigListItem getSelectedOnlineConfig() {
      String name = this.selectedOnlineConfigName;
      if (name == null) {
         return null;
      }

      for (AbstractConfigListItem item : this.onlineConfigs) {
         if (item.getConfigName().equals(name)) {
            return item;
         }
      }

      return null;
   }

   private static File getFolderDirectory(String folder) {
      return folder.isEmpty() ? new File(CONFIGS_DIRECTORY) : new File(CONFIGS_DIRECTORY, folder);
   }

   private static String getFolderSubDirectory(String folder) {
      return folder.isEmpty() ? "configs" : "configs" + File.separator + folder;
   }

   public String getTargetFolder() {
      AbstractConfigListItem selected = this.getSelectedConfig();
      if (selected == null) {
         return "";
      }

      return selected instanceof FolderListItem ? ((FolderListItem)selected).getFolderPath() : selected.getParentFolder();
   }

   public File getTargetDirectory() {
      return getFolderDirectory(this.getTargetFolder());
   }

   public String getTargetSubDirectory() {
      return getFolderSubDirectory(this.getTargetFolder());
   }

   public void refreshLocalConfigs() {
      this.scanLocalConfigDirectory();
   }

   public void expandFolder(String folder) {
      while (!folder.isEmpty()) {
         this.expandedFolders.add(folder);
         int index = folder.lastIndexOf(File.separatorChar);
         folder = index < 0 ? "" : folder.substring(0, index);
      }
   }

   private void toggleFolder(String folder) {
      if (!this.expandedFolders.remove(folder)) {
         this.expandedFolders.add(folder);
      }

      ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
   }

   private String getDropTargetFolder(int mouseX, int mouseY, int columnWidth) {
      if (mouseX < columnWidth + 3 || mouseX > columnWidth * 2 - 3 || mouseY < 90 || mouseY > this.getHeight() - this.cornerRadius) {
         return null;
      }

      for (VisibleRow row : this.visibleLocalRows) {
         if ((float)mouseY >= row.top && (float)mouseY < row.bottom) {
            return row.item instanceof FolderListItem ? ((FolderListItem)row.item).getFolderPath() : row.item.getParentFolder();
         }
      }

      return "";
   }

   private static boolean canMoveInto(AbstractConfigListItem item, String targetFolder) {
      if (targetFolder == null || targetFolder.equals(item.getParentFolder())) {
         return false;
      }

      if (item instanceof FolderListItem) {
         String path = ((FolderListItem)item).getFolderPath();
         return !targetFolder.equals(path) && !targetFolder.startsWith(path + File.separator);
      }

      return true;
   }

   private void moveLocalEntry(AbstractConfigListItem item, String targetFolder) {
      boolean isFolder = item.isFolder();
      String name = item.getConfigName();
      String fileName = isFolder ? name : name + ".json";
      File source = new File(getFolderDirectory(item.getParentFolder()), fileName);
      File destination = new File(getFolderDirectory(targetFolder), fileName);
      String targetName = targetFolder.isEmpty() ? "MyConfigs" : targetFolder.replace(File.separatorChar, '/');
      if (destination.exists()) {
         notifyConfigStatus("§c" + name + " §7already exists in §c" + targetName, NotificationLevel.ERROR);
         return;
      }

      try {
         Files.move(source.toPath(), destination.toPath());
      } catch (IOException e) {
         notifyConfigStatus("Failed to move: §c" + name, NotificationLevel.ERROR);
         return;
      }

      this.moveCachedHeaders(source, destination);

      if (isFolder) {
         String newPath = targetFolder.isEmpty() ? name : targetFolder + File.separator + name;
         this.renameFolderState(((FolderListItem)item).getFolderPath(), newPath);
      }

      this.expandFolder(targetFolder);
      this.selectedConfigName = (isFolder ? "/" : "") + (targetFolder.isEmpty() ? "" : targetFolder + File.separator) + name;
      ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE2);
      notifyConfigStatus((isFolder ? "Folder" : "Config") + " moved: §c" + name + " §7-> §c" + targetName, NotificationLevel.INFO);
      this.scanLocalConfigDirectory();
   }

   private void renameFolderState(String oldPath, String newPath) {
      String prefix = oldPath + File.separator;
      for (String folder : new ArrayList<>(this.expandedFolders)) {
         if (folder.equals(oldPath) || folder.startsWith(prefix)) {
            this.expandedFolders.remove(folder);
            this.expandedFolders.add(newPath + folder.substring(oldPath.length()));
         }
      }

      for (String folder : new ArrayList<>(this.folderAnimation.keySet())) {
         if (folder.equals(oldPath) || folder.startsWith(prefix)) {
            Float progress = this.folderAnimation.remove(folder);
            if (progress != null) {
               this.folderAnimation.put(newPath + folder.substring(oldPath.length()), progress);
            }
         }
      }
   }

   private void renderDragOverlay(int columnWidth, int mouseX, int mouseY, int highlightColor, int textColor) {
      AbstractConfigListItem item = this.draggingEntry ? this.findLocalEntry(this.dragCandidateKey) : null;
      if (item == null) {
         return;
      }

      String target = this.getDropTargetFolder(mouseX, mouseY, columnWidth);
      if (canMoveInto(item, target)) {
         int color = highlightColor & 16777215 | 1342177280;
         if (target.isEmpty()) {
            RenderUtil.drawRect3(columnWidth + 3, 90, columnWidth * 2 - 3, this.getHeight() - this.cornerRadius, color & 16777215 | 536870912);
         } else {
            for (VisibleRow row : this.visibleLocalRows) {
               if (row.item instanceof FolderListItem && ((FolderListItem)row.item).getFolderPath().equals(target)) {
                  RenderUtil.drawRect3(columnWidth + 3, (int)row.top, columnWidth * 2 - 3, (int)row.bottom, color);
               }
            }
         }
      }

      this.itemFont.drawString(item.getDisplayName(), (double)(mouseX + 12), (double)(mouseY + 4), textColor);
   }

   private float getFolderOpenFactor(String folder) {
      float progress = this.folderAnimation.getOrDefault(folder, 0.0F);
      return progress * progress * (3.0F - 2.0F * progress);
   }

   private void updateFolderAnimations(List<AbstractConfigListItem> items) {
      long now = System.currentTimeMillis();
      float step = (float)Math.min(100L, now - this.lastAnimationTime) / FOLDER_ANIMATION_MS;
      this.lastAnimationTime = now;

      for (AbstractConfigListItem item : items) {
         if (item instanceof FolderListItem) {
            String path = ((FolderListItem)item).getFolderPath();
            float target = this.expandedFolders.contains(path) ? 1.0F : 0.0F;
            float progress = this.folderAnimation.getOrDefault(path, 0.0F);
            progress = target > progress ? Math.min(target, progress + step) : Math.max(target, progress - step);
            this.folderAnimation.put(path, progress);
         }
      }
   }

   private int renderLocalConfigTree(int columnWidth, int mouseX, int mouseY) {
      int columnLeft = this.getX() + columnWidth + 3;
      int columnRight = this.getX() + columnWidth * 2 - 3;
      float columnTop = 90.0F;
      float columnBottom = (float)(this.getHeight() - this.cornerRadius);
      List<AbstractConfigListItem> items = new ArrayList<>(this.userConfigs);
      this.updateFolderAnimations(items);

      Map<String, Float> contentHeights = new HashMap<>();
      for (int i = items.size() - 1; i >= 0; i--) {
         AbstractConfigListItem item = items.get(i);
         float height = (float)ROW_HEIGHT;
         if (item instanceof FolderListItem) {
            String path = ((FolderListItem)item).getFolderPath();
            height += this.getFolderOpenFactor(path) * contentHeights.getOrDefault(path, 0.0F);
         }

         contentHeights.merge(item.getParentFolder(), height, Float::sum);
      }

      List<VisibleRow> rows = new ArrayList<>();
      Deque<FolderBlock> blocks = new ArrayDeque<>();
      float startY = columnTop + (float)this.userConfigsScrollOffset;
      float y = startY;
      int fontHeight = (int)this.itemFont.getFontHeight();

      for (AbstractConfigListItem item : items) {
         while (!blocks.isEmpty() && blocks.peek().depth >= item.getDepth()) {
            y = blocks.pop().end;
         }

         float clipBottom = blocks.isEmpty() ? columnBottom : blocks.peek().clipBottom;
         float visibleTop = Math.max(y, columnTop);
         float visibleBottom = Math.min(y + (float)ROW_HEIGHT, clipBottom);
         if (visibleBottom > visibleTop) {
            RenderUtil.scissorRectScaled(
               (float)columnLeft, (float)this.getY() + visibleTop, (float)columnRight, (float)this.getY() + visibleBottom, 1.0
            );
            int x = columnWidth + 15 + item.getDepth() * TREE_INDENT;
            boolean selected = item.getSelectionKey().equals(this.selectedConfigName);
            item.renderItem(x, (int)y, columnWidth - 3, fontHeight, mouseX, mouseY, this.itemFont, selected);
            rows.add(new VisibleRow(item, visibleTop, visibleBottom));
         }

         y += (float)ROW_HEIGHT;
         if (item instanceof FolderListItem) {
            String path = ((FolderListItem)item).getFolderPath();
            float end = y + this.getFolderOpenFactor(path) * contentHeights.getOrDefault(path, 0.0F);
            blocks.push(new FolderBlock(item.getDepth(), end, Math.min(clipBottom, end)));
         }
      }

      while (!blocks.isEmpty()) {
         y = blocks.pop().end;
      }

      this.visibleLocalRows = rows;
      RenderUtil.scissorRectScaled((float)columnLeft, (float)this.getY() + columnTop, (float)columnRight, (float)this.getY() + columnBottom, 1.0);
      return (int)(y - startY);
   }

   private static boolean isValidFolderName(String name) {
      if (name.isEmpty() || name.equals(".") || name.equals("..") || name.endsWith(".")) {
         return false;
      }

      for (int i = 0; i < name.length(); i++) {
         char ch = name.charAt(i);
         if (ch < ' ' || "\\/:*?\"<>|".indexOf(ch) >= 0) {
            return false;
         }
      }

      return true;
   }

   public void createFolder(String name) {
      String folderName = name.trim();
      if (!isValidFolderName(folderName)) {
         notifyConfigStatus("Invalid folder name: §c" + folderName, NotificationLevel.ERROR);
         return;
      }

      String parentFolder = this.getTargetFolder();
      File folder = new File(getFolderDirectory(parentFolder), folderName);
      if (folder.exists()) {
         notifyConfigStatus("Folder already exists: §c" + folderName, NotificationLevel.ERROR);
      } else if (folder.mkdirs()) {
         ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE2);
         notifyConfigStatus("Folder created: §c" + folderName, NotificationLevel.INFO);
         this.expandFolder(parentFolder);
         this.scanLocalConfigDirectory();
      } else {
         notifyConfigStatus("Failed to create folder: §c" + folderName, NotificationLevel.ERROR);
      }
   }

   private synchronized void scanLocalConfigDirectory() {
      List<AbstractConfigListItem> items = new ArrayList<>();
      this.collectLocalEntries(getFolderDirectory(""), "", 0, items);
      this.userConfigs.clear();
      this.userConfigs.addAll(items);
   }

   private void collectLocalEntries(File directory, String folder, int depth, List<AbstractConfigListItem> items) {
      File[] files;
      try {
         files = directory.listFiles();
      } catch (Exception e) {
         return;
      }

      if (files == null) {
         return;
      }

      Arrays.sort(files, LOCAL_ENTRY_ORDER);
      for (File file : files) {
         AbstractConfigListItem item = this.createLocalEntry(file, folder);
         if (item != null) {
            item.setTreePosition(folder, depth);
            items.add(item);
            if (item instanceof FolderListItem && depth < MAX_FOLDER_DEPTH) {
               this.collectLocalEntries(file, ((FolderListItem)item).getFolderPath(), depth + 1, items);
            }
         }
      }
   }

   private void scanOnlineConfigDirectory() {
      List<AbstractConfigListItem> items = new ArrayList<>();
      File[] files = new File(ConfigManager.ONLINE_CONFIGS_DIRECTORY).listFiles(file -> file.getName().endsWith(".json"));
      if (files != null) {
         for (File file : files) {
            String name = file.getName().substring(0, file.getName().length() - 5);
            String[] info = Augustus.getInstance().getConfigManager().moduleConfigStorage.getConfigHeaderInfo(name, "onlineConfigs");
            items.add(new AbstractConfigListItem(name, info == null ? "" : info[info.length - 1], info == null ? "" : info[1], info == null ? "" : info[2], false) {
               @Override
               public void loadConfig() {
                  Augustus.getInstance().getConfigManager().snapshotAll();
                  Augustus.getInstance().getConfigManager().moduleConfigStorage.loadConfig(this.getConfigName(), "onlineConfigs");
               }
            });
         }
      }

      items.sort(Comparator.comparing(item -> item.getConfigName().toLowerCase()));
      this.onlineConfigs.clear();
      this.onlineConfigs.addAll(items);
   }

   private void downloadOnlineConfigs() {
      if (this.downloadFuture != null && !this.downloadFuture.isDone()) {
         notifyConfigStatus("The download is still running...", NotificationLevel.INFO);
         return;
      }

      notifyConfigStatus("Started configs download...", NotificationLevel.INFO);
      this.downloadFuture = CompletableFuture.supplyAsync(ConfigManager::downloadOnlineConfigs);
      this.downloadFuture.thenAccept(success -> {
         this.reloadAllConfigs();
         PacketThreadUtil.runOnMainThreadImmediate(
            () -> notifyConfigStatus(success ? "Finished configs download successfully." : "Failed to download configs.", success ? NotificationLevel.INFO : NotificationLevel.ERROR)
         );
      });
   }

   private void copyOnlineConfigToLocal(AbstractConfigListItem item) {
      String name = item.getConfigName();
      File source = new File(ConfigManager.ONLINE_CONFIGS_DIRECTORY, name + ".json");
      File destination = new File(getFolderDirectory(ONLINE_CONFIGS_FOLDER), name + ".json");
      boolean replaced = destination.exists();

      try {
         destination.getParentFile().mkdirs();
         Files.copy(source.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING);
      } catch (IOException e) {
         notifyConfigStatus("Failed to copy: §c" + name, NotificationLevel.ERROR);
         return;
      }

      this.expandFolder(ONLINE_CONFIGS_FOLDER);
      this.scanLocalConfigDirectory();
      if (replaced) {
         item.loadConfig();
         return;
      }

      ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE2);
      notifyConfigStatus("Config copied: §c" + name + " §7-> §c" + ONLINE_CONFIGS_FOLDER, NotificationLevel.INFO);
   }

   private void onLocalConfigFileModified(File file) {
      this.loadLocalConfigEntry(file);
   }

   private void onLocalConfigFileDeleted(Path path) {
      this.scanLocalConfigDirectory();
   }

   @Override
   public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
      if (this.isVisible()) {
         super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
         if (this.configSplitMode) {
            ScaledResolution sr = new ScaledResolution(mc);
            int localX = mouseX * sr.getScaleFactor() - this.getX();
            int localY = mouseY * sr.getScaleFactor() - this.getY();
            if (this.draggingSplitListWidth) {
               this.splitListWidth.setValue(this.clampSplitListWidth(localX - 19));
               return;
            }
            if (this.draggingSplitHeaderHeight) {
               this.splitHeaderHeight.setValue(this.clampSplitPaneTop(localY + 3));
               return;
            }
            return;
         }
         if (clickedMouseButton == 0 && this.dragCandidateKey != null && !this.draggingEntry) {
            ScaledResolution sr = new ScaledResolution(mc);
            int localX = mouseX * sr.getScaleFactor() - this.getX();
            int localY = mouseY * sr.getScaleFactor() - this.getY();
            if (Math.abs(localX - this.dragStartX) > DRAG_THRESHOLD || Math.abs(localY - this.dragStartY) > DRAG_THRESHOLD) {
               this.draggingEntry = true;
            }
         }
      }
   }

   public static void notifyConfigStatus(String str, NotificationLevel notificationLevel) {
      if (mc.theWorld != null) {
         ChatUtil.sendChat3(str);
         if (Augustus.getInstance().getModuleManager().notifications.isToggled() && NotificationCategoryOption.CONFIG_SYSTEM.isSelected()) {
            NotificationManager.pushNotification("Configsystem", str, notificationLevel);
         }
      }
   }

   static {
      ONLINE_CONFIGS_HEADER_WIDTH = FontManager.consolas32.getStringWidth("OnlineConfigs");
      String str2 = "MyConfigs";
      MY_CONFIGS_HEADER_WIDTH = FontManager.consolas32.getStringWidth(str2);
      String str4 = "Create";
      CREATE_BUTTON_WIDTH = FontManager.consolas32.getStringWidth(str4);
      String str5 = "Load";
      LOAD_BUTTON_WIDTH = FontManager.consolas32.getStringWidth(str5);
      String str6 = "Save";
      SAVE_BUTTON_WIDTH = FontManager.consolas32.getStringWidth(str6);
      String str7 = "Folder";
      FOLDER_BUTTON_WIDTH = FontManager.consolas32.getStringWidth(str7);
      String str8 = "Refresh";
      REFRESH_BUTTON_WIDTH = FontManager.consolas32.getStringWidth(str8);
      String str9 = "Delete";
      DELETE_BUTTON_WIDTH = FontManager.consolas32.getStringWidth(str9);
      String str10 = "Create";
      CREATE_BUTTON_SMALL_WIDTH = FontManager.consolas30.getStringWidth(str10);
      String str11 = "Load";
      LOAD_BUTTON_SMALL_WIDTH = FontManager.consolas30.getStringWidth(str11);
      String str12 = "Save";
      SAVE_BUTTON_SMALL_WIDTH = FontManager.consolas30.getStringWidth(str12);
      String str13 = "Folder";
      FOLDER_BUTTON_SMALL_WIDTH = FontManager.consolas30.getStringWidth(str13);
      String str14 = "Refresh";
      REFRESH_BUTTON_SMALL_WIDTH = FontManager.consolas30.getStringWidth(str14);
      String str15 = "Delete";
      DELETE_BUTTON_SMALL_WIDTH = FontManager.consolas30.getStringWidth(str15);
      RESET_BUTTON_WIDTH = FontManager.consolas32.getStringWidth("Reset");
      RESET_BUTTON_SMALL_WIDTH = FontManager.consolas30.getStringWidth("Reset");
   }

   private void loadLocalConfigEntry(File file) {
      String folder = getRelativeFolder(file.getAbsoluteFile().getParentFile());
      AbstractConfigListItem item = folder == null || file.isDirectory() ? null : this.createLocalEntry(file, folder);
      if (item == null) {
         this.scanLocalConfigDirectory();
         return;
      }

      item.setTreePosition(folder, folder.isEmpty() ? 0 : folder.split(Pattern.quote(File.separator)).length);
      int index = -1;
      for (int i = 0; i < this.userConfigs.size(); i++) {
         if (this.userConfigs.get(i).getSelectionKey().equals(item.getSelectionKey())) {
            index = i;
            break;
         }
      }

      if (index >= 0) {
         this.userConfigs.set(index, item);
      } else {
         this.scanLocalConfigDirectory();
      }
   }

   private static String getRelativeFolder(File directory) {
      Path root = new File(CONFIGS_DIRECTORY).toPath().toAbsolutePath().normalize();
      Path path = directory.toPath().toAbsolutePath().normalize();
      return path.startsWith(root) ? root.relativize(path).toString() : null;
   }

   private String[] getLocalHeaderInfo(File file, String name, String subDirectory) {
      String key = file.getAbsolutePath();
      long lastModified = file.lastModified();
      long length = file.length();
      CachedHeader cached = this.headerCache.get(key);
      if (cached != null && cached.lastModified == lastModified && cached.length == length) {
         return cached.info;
      }

      String[] info = Augustus.getInstance().getConfigManager().moduleConfigStorage.getConfigHeaderInfo(name, subDirectory);
      if (info == null) {
         // A file that could not be read is tried again on the next scan.
         this.headerCache.remove(key);
      } else {
         this.headerCache.put(key, new CachedHeader(lastModified, length, info));
      }

      return info;
   }

   // A move keeps the modification time, so the headers follow the files instead of being read again.
   private void moveCachedHeaders(File source, File destination) {
      String oldPath = source.getAbsolutePath();
      String newPath = destination.getAbsolutePath();
      String prefix = oldPath + File.separator;
      for (String key : new ArrayList<>(this.headerCache.keySet())) {
         if (key.equals(oldPath) || key.startsWith(prefix)) {
            CachedHeader header = this.headerCache.remove(key);
            if (header != null) {
               this.headerCache.put(newPath + key.substring(oldPath.length()), header);
            }
         }
      }
   }

   private AbstractConfigListItem createLocalEntry(File file, String folder) {
      String name = file.getName();
      if (file.isDirectory()) {
         String childFolder = folder.isEmpty() ? name : folder + File.separator + name;
         return new FolderListItem(name, () -> this.toggleFolder(childFolder), this.expandedFolders::contains);
      }

      if (name.endsWith(".json")) {
         try {
            String str = name.substring(0, name.length() - 5);
            String str2 = getFolderSubDirectory(folder);
            String[] configHeaderInfo = this.getLocalHeaderInfo(file, str, str2);
            String str3 = configHeaderInfo == null ? "" : configHeaderInfo[1];
            String str4 = configHeaderInfo == null ? "" : configHeaderInfo[2];
            String str5;
            if (configHeaderInfo != null && configHeaderInfo.length == 5) {
               str5 = configHeaderInfo[3];
            } else {
               str5 = "true";
            }

            String str6 = str5;
            String str7 = configHeaderInfo != null ? (configHeaderInfo.length == 5 ? configHeaderInfo[4] : configHeaderInfo[3]) : "";
            return new UserConfigListItem(str, str7, str3, str4, true, Boolean.parseBoolean(str6), str2);
         } catch (Exception e) {
            if (mc.theWorld != null) {
               notifyConfigStatus("Failed to load config: " + file.getName(), NotificationLevel.ERROR);
            }
         }
      }

      return null;
   }

   @Override
   public void drawWindow(int n, int n2, float f) {
      super.drawWindow(n, n2, f);
      if (this.isRendered()) {
         ScaledResolution sr = new ScaledResolution(mc);
         GL11.glPushMatrix();
         GL11.glScaled(1.0 / (double)sr.getScaleFactor(), 1.0 / (double)sr.getScaleFactor(), 1.0);
         n *= sr.getScaleFactor();
         n2 *= sr.getScaleFactor();
         GL11.glPushMatrix();
         n -= this.getX();
         n2 -= this.getY();
         GL11.glTranslatef((float)this.getX(), (float)this.getY(), 0.0F);
         if (this.configSplitMode) {
            this.drawConfigSplitView(n, n2);
            GL11.glPopMatrix();
            GL11.glPopMatrix();
            return;
         }
         int n3 = this.getWidth() / 3;
         int colorInt = ClientManagers.moduleManager.clickGui.headerColor.getColorInt((byte)0);
         RenderUtil.drawRect3(n3 - 1, 30, n3 + 1, this.getHeight(), colorInt);
         RenderUtil.drawRect3(n3 * 2 - 1, 30, n3 * 2 + 1, this.getHeight(), colorInt);
         RenderUtil.drawRect3(0, 82, n3 * 2, 84, colorInt);
         this.drawClassicOutline();
         int colorInt2 = ClientManagers.moduleManager.clickGui.textColor.getColorInt((byte)0);
         GL11.glEnable(3089);
         RenderUtil.scissorRectScaled(
            (float)this.getX(),
            (float)this.getY(),
            (float)(this.getX() + this.getWidth()),
            (float)(this.getY() + this.getHeight()),
            1.0
         );
         this.headerFont.drawString("OnlineConfigs", (double)((int)((float)n3 / 2.0F - ONLINE_CONFIGS_HEADER_WIDTH / 2.0F)), 50.0, colorInt2);
         this.headerFont.drawString("MyConfigs", (double)((int)((float)n3 + (float)n3 / 2.0F - MY_CONFIGS_HEADER_WIDTH / 2.0F)), 50.0, colorInt2);
         int n13;
         int n14;
         int n19;
         RenderUtil.scissorRectScaled(
            (float)(this.getX() + this.cornerRadius),
            (float)(this.getY() + 90),
            (float)(this.getX() + n3 - 3),
            (float)(this.getY() + this.getHeight() - this.cornerRadius),
            1.0
         );
         int onlineHeight = 0;

         for (AbstractConfigListItem onlineConfig : this.onlineConfigs) {
            int itemWidth = n3 - 3;
            int itemX = (int)((float)itemWidth / 2.0F - this.itemFont.getStringWidth(onlineConfig.getConfigName()) / 2.0F);
            onlineConfig.renderItem(itemX, 90 + onlineHeight + this.onlineConfigsScrollOffset, itemWidth, (int)this.itemFont.getFontHeight(), n, n2, this.itemFont, onlineConfig.getConfigName().equals(this.selectedOnlineConfigName));
            onlineHeight += 25;
         }

         this.onlineConfigsScrollBar.drawVerticalBar(n3 - 15, (byte)90, n3 - 5, this.getHeight() - this.cornerRadius, 90 - this.onlineConfigsScrollOffset, onlineHeight, colorInt);
         this.onlineConfigsScrollOffset = this.onlineConfigsScrollBar
            .updateScrollOffset(onlineHeight, (byte)90, this.getHeight() - this.cornerRadius, this.onlineConfigsScrollOffset, 0, (byte)90, n3, this.getHeight() - this.cornerRadius - 90, n, n2);
         int n23 = this.renderLocalConfigTree(n3, n, n2);

         SmoothScrollBar smoothScrollBar = this.userConfigsScrollBar;
         int n30 = n3 * 2 - 15;
         n13 = n3 * 2 - 5;
         n14 = this.getHeight() - this.cornerRadius;
         smoothScrollBar.drawVerticalBar(n30, (byte)90, n13, n14, 90 - this.userConfigsScrollOffset, n23, colorInt);
         SmoothScrollBar userConfigsScrollBar2 = this.userConfigsScrollBar;
         n14 = this.getHeight() - this.cornerRadius;
         n19 = this.userConfigsScrollOffset;
         this.userConfigsScrollOffset = userConfigsScrollBar2.updateScrollOffset(n23, (byte)90, n14, n19, n3, (byte)90, n3, this.getHeight() - this.cornerRadius - 90, n, n2);
         RenderUtil.scissorRectScaled(
            (float)(this.getX() + n3 * 2 + 3),
            (float)(this.getY() + 40),
            (float)(this.getX() + this.getWidth() - this.cornerRadius),
            (float)(this.getY() + this.getHeight() - this.cornerRadius),
            1.0
         );
         int n55 = 50;
         CustomFontUtil headerFont2 = this.headerFont;
         double d = (double)((int)((float)(n3 * 2) + (float)n3 / 2.0F - CREATE_BUTTON_WIDTH / 2.0F));
         double d8 = (double)n55;
         int hoveredColor = RenderUtil.getHoveredColor(
            colorInt2,
            0.2,
            n,
            n2,
            (int)((float)(n3 * 2) + (float)n3 / 2.0F - CREATE_BUTTON_WIDTH / 2.0F - 10.0F),
            47,
            (int)CREATE_BUTTON_SMALL_WIDTH + 20,
            (int)this.itemFont.getFontHeight() + 6
         );
         double d10 = d;
         headerFont2.drawString("Create", d10, d8, hoveredColor);
         n55 += 35;
         CustomFontUtil headerFont3 = this.headerFont;
         d = (double)((int)((float)(n3 * 2) + (float)n3 / 2.0F - LOAD_BUTTON_WIDTH / 2.0F));
         double d11 = (double)n55;
         int hoveredColor2 = RenderUtil.getHoveredColor(
            colorInt2,
            0.2,
            n,
            n2,
            (int)((float)(n3 * 2) + (float)n3 / 2.0F - LOAD_BUTTON_WIDTH / 2.0F - 10.0F),
            82,
            (int)LOAD_BUTTON_SMALL_WIDTH + 20,
            (int)this.itemFont.getFontHeight() + 6
         );
         double d13 = d;
         headerFont3.drawString("Load", d13, d11, hoveredColor2);
         n55 += 35;
         CustomFontUtil headerFont4 = this.headerFont;
         d = (double)((int)((float)(n3 * 2) + (float)n3 / 2.0F - SAVE_BUTTON_WIDTH / 2.0F));
         double d14 = (double)n55;
         int hoveredColor3 = RenderUtil.getHoveredColor(
            colorInt2,
            0.2,
            n,
            n2,
            (int)((float)(n3 * 2) + (float)n3 / 2.0F - SAVE_BUTTON_WIDTH / 2.0F - 10.0F),
            117,
            (int)SAVE_BUTTON_SMALL_WIDTH + 20,
            (int)this.itemFont.getFontHeight() + 6
         );
         double d16 = d;
         headerFont4.drawString("Save", d16, d14, hoveredColor3);
         n55 += 35;
         CustomFontUtil headerFont5 = this.headerFont;
         d = (double)((int)((float)(n3 * 2) + (float)n3 / 2.0F - FOLDER_BUTTON_WIDTH / 2.0F));
         double d17 = (double)n55;
         int hoveredColor4 = RenderUtil.getHoveredColor(
            colorInt2,
            0.2,
            n,
            n2,
            (int)((float)(n3 * 2) + (float)n3 / 2.0F - FOLDER_BUTTON_WIDTH / 2.0F - 10.0F),
            152,
            (int)FOLDER_BUTTON_SMALL_WIDTH + 20,
            (int)this.itemFont.getFontHeight() + 6
         );
         double d19 = d;
         headerFont5.drawString("Folder", d19, d17, hoveredColor4);
         n55 += 35;
         CustomFontUtil headerFont6 = this.headerFont;
         d = (double)((int)((float)(n3 * 2) + (float)n3 / 2.0F - REFRESH_BUTTON_WIDTH / 2.0F));
         double d20 = (double)n55;
         int hoveredColor5 = RenderUtil.getHoveredColor(
            colorInt2,
            0.2,
            n,
            n2,
            (int)((float)(n3 * 2) + (float)n3 / 2.0F - REFRESH_BUTTON_WIDTH / 2.0F - 10.0F),
            187,
            (int)REFRESH_BUTTON_SMALL_WIDTH + 20,
            (int)this.itemFont.getFontHeight() + 6
         );
         double d22 = d;
         headerFont6.drawString("Refresh", d22, d20, hoveredColor5);
         n55 += 35;
         String renderLabel = "Render: " + (ConfigToggles.isRenderModulesLoadingEnabled() ? "On" : "Off");
         int renderLabelWidth = (int)this.headerFont.getStringWidth(renderLabel);
         int renderLabelX = (int)((float)(n3 * 2) + (float)n3 / 2.0F - (float)renderLabelWidth / 2.0F);
         int renderHoveredColor = RenderUtil.getHoveredColor(
            colorInt2, 0.2, n, n2, renderLabelX - 10, 217, renderLabelWidth + 20, (int)this.itemFont.getFontHeight() + 6
         );
         this.headerFont.drawString(renderLabel, (double)renderLabelX, (double)n55, renderHoveredColor);

         float deleteBaseY = (int)((float)this.getHeight() - this.headerFont.getFontHeight() - 2.0F - (float)this.cornerRadius);
         float resetY = deleteBaseY - 35.0F;
         d = (int)((float)(n3 * 2) + (float)n3 / 2.0F - RESET_BUTTON_WIDTH / 2.0F);
         int resetHoveredColor = RenderUtil.getHoveredColor(
            colorInt2,
            0.2,
            n,
            n2,
            (int)((float)(n3 * 2) + (float)n3 / 2.0F - RESET_BUTTON_WIDTH / 2.0F - 10.0F),
            (int)(resetY - 3.0F),
            (int)RESET_BUTTON_SMALL_WIDTH + 20,
            (int)this.itemFont.getFontHeight() + 6
         );
         this.headerFont.drawString("Reset", d, (double)resetY, resetHoveredColor);

         CustomFontUtil headerFont8 = this.headerFont;
         d = (double)((int)((float)(n3 * 2) + (float)n3 / 2.0F - DELETE_BUTTON_WIDTH / 2.0F));
         double d26 = (double)deleteBaseY;
         int hoveredColor7 = RenderUtil.getHoveredColor(
            colorInt2,
            0.2,
            n,
            n2,
            (int)((float)(n3 * 2) + (float)n3 / 2.0F - DELETE_BUTTON_WIDTH / 2.0F - 10.0F),
            (int)((float)this.getHeight() - this.headerFont.getFontHeight() - 2.0F - (float)this.cornerRadius - 3.0F),
            (int)DELETE_BUTTON_SMALL_WIDTH + 20,
            (int)this.itemFont.getFontHeight() + 6
         );
         double d28 = d;
         headerFont8.drawString("Delete", d28, d26, hoveredColor7);
         GL11.glDisable(3089);
         this.renderDragOverlay(n3, n, n2, colorInt, colorInt2);
         n14 = this.getWidth();
         if (this.isMouseOver((byte)0, (byte)0, n14, this.getHeight() - this.cornerRadius, n, n2)) {
            for (AbstractConfigListItem onlineConfig : this.onlineConfigs) {
               onlineConfig.renderTooltip();
            }

            for (VisibleRow row : this.visibleLocalRows) {
               if ((float)n2 >= row.top && (float)n2 < row.bottom) {
                  row.item.renderTooltip();
               }
            }
         }

         GL11.glPopMatrix();
         GL11.glPopMatrix();
      }
   }

   public ConfigSystemPanel(String str, int n, int n2, int n3, int n4) {
      super(str, n, n2, n3, n4);
      this.userConfigs = new CopyOnWriteArrayList<>();
      this.userConfigsScrollBar = new SmoothScrollBar();
      this.onlineConfigs = new CopyOnWriteArrayList<>();
      this.onlineConfigsScrollBar = new SmoothScrollBar();
      this.userConfigsScrollOffset = 0;
      this.itemFont = FontManager.consolas30;
      this.headerFont = FontManager.consolas32;
      this.splitSettingsPanel = new ModuleSettingsPanel();
      this.splitSettingsPanel.setHeaderAction("Export", this::exportSplitPreviewModule);
      this.splitSettingsPanel.setProfileButtonsEnabled(false);
      this.splitPreviewBackups = new HashMap<>();
      this.splitModuleScrollBar = new SmoothScrollBar();
      this.splitListWidth = new IntegerProperty(this, "SplitListWidth", 0);
      this.splitConfigWidth = new IntegerProperty(this, "SplitConfigWidth", 0);
      this.splitHeaderHeight = new IntegerProperty(this, "SplitHeaderHeight", 0);
      this.splitConfigListScrollBar = new SmoothScrollBar();
      this.splitConfigListScrollOffset = 0;
      this.splitShowOnlineConfigs = false;
      this.refreshFuture = null;
      DirectoryWatcher directoryWatcher = DirectoryWatchService.watch(CONFIGS_DIRECTORY);
      Consumer consumer = obj -> {
         this.onLocalConfigFileModified(((Path)obj).toFile());
      };
      directoryWatcher = directoryWatcher.includeDirectories().onCreate(consumer).onModify(consumer);
      directoryWatcher.onDelete(obj2 -> this.onLocalConfigFileDeleted((Path)obj2)).register();
   }

   @Override
   public void mouseReleased(int mouseX, int mouseY, int state) {
      if (this.isVisible()) {
         super.mouseReleased(mouseX, mouseY, state);
      }

      if (this.configSplitMode) {
         ScaledResolution sr = new ScaledResolution(mc);
         int localX = mouseX * sr.getScaleFactor() - this.getX();
         int localY = mouseY * sr.getScaleFactor() - this.getY();
         this.splitModuleScrollBar.mouseReleased(localX, localY, state);
         this.splitConfigListScrollBar.mouseReleased(localX, localY, state);
         boolean dividerChanged = this.draggingSplitListWidth || this.draggingSplitHeaderHeight;
         this.draggingSplitListWidth = false;
         this.draggingSplitHeaderHeight = false;
         if (dividerChanged) {
            ClickGuiWindow.saveLayout(false);
         }
         return;
      }

      if (state != 0 || this.dragCandidateKey == null) {
         return;
      }

      AbstractConfigListItem item = this.findLocalEntry(this.dragCandidateKey);
      boolean dragged = this.draggingEntry;
      this.dragCandidateKey = null;
      this.draggingEntry = false;
      if (item == null || !this.isVisible()) {
         return;
      }

      if (!dragged) {
         if (item.isFolder()) {
            item.loadConfig();
         }

         return;
      }

      ScaledResolution sr = new ScaledResolution(mc);
      int localX = mouseX * sr.getScaleFactor() - this.getX();
      int localY = mouseY * sr.getScaleFactor() - this.getY();
      String target = this.getDropTargetFolder(localX, localY, this.getWidth() / 3);
      if (canMoveInto(item, target)) {
         this.moveLocalEntry(item, target);
      }
   }

   @Override
   public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      if (this.isVisible()) {
         int n = this.getWidth() / 3;
         super.mouseClicked(mouseX, mouseY, mouseButton);
         ScaledResolution sr = new ScaledResolution(mc);
         mouseX *= sr.getScaleFactor();
         mouseY *= sr.getScaleFactor();
         mouseX -= this.getX();
         mouseY -= this.getY();
         if (this.configSplitMode) {
            this.handleConfigSplitClick(mouseX, mouseY, mouseButton);
            return;
         }
         if ((mouseButton == 0 || mouseButton == 1) && GuiScreen.isShiftKeyDown()) {
            AbstractConfigListItem splitTarget = null;
            boolean splitOnline = false;
            if (mouseX >= n + 3 && mouseX <= n * 2 - 3) {
               for (VisibleRow row : this.visibleLocalRows) {
                  if ((float)mouseY >= row.top && (float)mouseY < row.bottom && !row.item.isFolder()) {
                     splitTarget = row.item;
                     break;
                  }
               }
            } else if (mouseX >= this.cornerRadius && mouseX <= n - 3) {
               splitTarget = this.findOnlineConfigAt(mouseX, mouseY);
               splitOnline = splitTarget != null;
            }
            if (splitTarget == null) {
               AbstractConfigListItem selected = this.getSelectedConfig();
               if (selected != null && !selected.isFolder()) {
                  splitTarget = selected;
               } else {
                  AbstractConfigListItem selectedOnline = this.getSelectedOnlineConfig();
                  if (selectedOnline != null) {
                     splitTarget = selectedOnline;
                     splitOnline = true;
                  }
               }
            }
            if (splitTarget != null) {
               this.openConfigSplitView(splitTarget, splitOnline);
               return;
            }
         }
         if (mouseButton == 0) {
            String renderLabel = "Render: " + (ConfigToggles.isRenderModulesLoadingEnabled() ? "On" : "Off");
            int renderLabelWidth = (int)this.headerFont.getStringWidth(renderLabel);
            int renderLabelX = (int)((float)(n * 2) + (float)n / 2.0F - (float)renderLabelWidth / 2.0F);
            if (RenderUtil.isHovered(
               (float)(renderLabelX - 10), 217.0F, (float)(renderLabelWidth + 20), (float)((int)this.itemFont.getFontHeight() + 6), mouseX, mouseY
            )) {
               ConfigToggles.toggleRenderModulesLoading();
               Augustus.getInstance().getConfigManager().clientSettingsConfig.save();
               ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
               return;
            }
         }
         AbstractConfigListItem selectedConfig = this.getSelectedConfig();
         if (!Augustus.getInstance().isConfigEditingEnabled()) {
            Augustus.getInstance().getClass();
         } else {
            float f = (float)(n * 2) + (float)n / 2.0F;
            String str = "Create";
            f = (float)((int)(f - this.headerFont.getStringWidth(str) / 2.0F - 10.0F));
            String str2 = "Create";
            if (RenderUtil.isHovered(
               f, 47.0F, (float)((int)this.itemFont.getStringWidth(str2) + 20), (float)((int)this.itemFont.getFontHeight() + 6), mouseX, mouseY
            )) {
               System.out.println("Create");
               ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
               mc.displayGuiScreen(new CreateConfigScreen(Augustus.getInstance().getClickGui(), this));
            }
         }

         float f2 = (float)(n * 2) + (float)n / 2.0F;
         int n2;
         String str3 = "Load";
         f2 = (float)((int)(f2 - this.headerFont.getStringWidth(str3) / 2.0F - 10.0F));
         int n3;
         String str4 = "Load";
         if (RenderUtil.isHovered(f2, 82.0F, (float)((int)this.itemFont.getStringWidth(str4) + 20), (float)((int)this.itemFont.getFontHeight() + 6), mouseX, mouseY)) {
            AbstractConfigListItem selectedOnlineConfig = this.getSelectedOnlineConfig();
            if (selectedConfig != null) {
               selectedConfig.loadConfig();
            } else if (selectedOnlineConfig != null) {
               selectedOnlineConfig.loadConfig();
            }
         }

         if (!Augustus.getInstance().isConfigEditingEnabled()) {
            Augustus.getInstance().getClass();
         } else {
            f2 = (float)(n * 2) + (float)n / 2.0F;
            String str7 = "Save";
            f2 = (float)((int)(f2 - this.headerFont.getStringWidth(str7) / 2.0F - 10.0F));
            String str8 = "Save";
            if (RenderUtil.isHovered(
                  f2, 117.0F, (float)((int)this.itemFont.getStringWidth(str8) + 20), (float)((int)this.itemFont.getFontHeight() + 6), mouseX, mouseY
               )
               && selectedConfig != null
               && !selectedConfig.isFolder()) {
               String configName2 = selectedConfig.getConfigName();
               ModuleConfigStorage moduleConfigStorage2 = Augustus.getInstance().getConfigManager().moduleConfigStorage;
               boolean isEditable = selectedConfig.isEditable();
               String parentFolder = selectedConfig.getParentFolder();
               moduleConfigStorage2.saveConfig(configName2, getFolderSubDirectory(parentFolder), isEditable);
               this.loadLocalConfigEntry(new File(getFolderDirectory(parentFolder), configName2 + ".json"));
            }
         }

         f2 = (float)(n * 2) + (float)n / 2.0F;
         String str12 = "Folder";
         f2 = (float)((int)(f2 - this.headerFont.getStringWidth(str12) / 2.0F - 10.0F));
         String str13 = "Folder";
         if (RenderUtil.isHovered(f2, 152.0F, (float)((int)this.itemFont.getStringWidth(str13) + 20), (float)((int)this.itemFont.getFontHeight() + 6), mouseX, mouseY)
            )
          {
            ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);

            try {
               Desktop.getDesktop().open(this.getTargetDirectory().getAbsoluteFile());
            } catch (Exception e) {
               NotificationLevel error = NotificationLevel.ERROR;
               notifyConfigStatus("Error opening folder", error);
            }

            System.out.println("Opend Folder");
         }

         f2 = (float)(n * 2) + (float)n / 2.0F;
         String str14 = "Refresh";
         f2 = (float)((int)(f2 - this.headerFont.getStringWidth(str14) / 2.0F - 10.0F));
         String str15 = "Refresh";
         if (RenderUtil.isHovered(f2, 187.0F, (float)((int)this.itemFont.getStringWidth(str15) + 20), (float)((int)this.itemFont.getFontHeight() + 6), mouseX, mouseY)
            )
          {
            this.downloadOnlineConfigs();
            ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
         }

         f2 = (float)(n * 2) + (float)n / 2.0F;
         String resetLabel = "Reset";
         f2 = (float)((int)(f2 - this.headerFont.getStringWidth(resetLabel) / 2.0F - 10.0F));
         float resetClickY = (float)((int)((float)this.getHeight() - this.headerFont.getFontHeight() - 2.0F - (float)this.cornerRadius - 3.0F)) - 35.0F;
         if (RenderUtil.isHovered(
            f2, resetClickY, (float)((int)this.itemFont.getStringWidth("Reset") + 20), (float)((int)this.itemFont.getFontHeight() + 6), mouseX, mouseY
         )) {
            this.resetConfigToDefaults();
            ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE2);
         }

         f2 = (float)(n * 2) + (float)n / 2.0F;
         String str18 = "Delete";
         f2 = (float)((int)(f2 - this.headerFont.getStringWidth(str18) / 2.0F - 10.0F));
         float f3 = (float)((int)((float)this.getHeight() - this.headerFont.getFontHeight() - 2.0F - (float)this.cornerRadius - 3.0F));
         String str19 = "Delete";
         if (RenderUtil.isHovered(f2, f3, (float)((int)this.itemFont.getStringWidth(str19) + 20), (float)((int)this.itemFont.getFontHeight() + 6), mouseX, mouseY)
            && selectedConfig != null) {
            String configName5 = selectedConfig.getConfigName();
            String selectionKey = selectedConfig.getSelectionKey();
            boolean isFolder = selectedConfig.isFolder();
            File target = new File(getFolderDirectory(selectedConfig.getParentFolder()), isFolder ? configName5 : configName5 + ".json");
            if (this.refreshFuture == null || this.refreshFuture.isDone()) {
               this.refreshFuture = CompletableFuture.runAsync(() -> {
                  ClientFileUtil.moveToTrashOrDelete(target);
                  if (selectionKey.equals(this.selectedConfigName)) {
                     this.selectedConfigName = null;
                  }

                  PacketThreadUtil.runOnMainThreadImmediate(this::scanLocalConfigDirectory);
               });
               ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE2);
               notifyConfigStatus((isFolder ? "Folder" : "Config") + " moved to trash bin: §c" + configName5, NotificationLevel.ERROR);
               System.out.println("Delete");
            }
         }

         if (mouseButton == 0) {
            this.dragCandidateKey = null;
            this.draggingEntry = false;
         }

         for (VisibleRow row : this.visibleLocalRows) {
            AbstractConfigListItem configListItem5 = row.item;
            int n24 = this.getX() + n + 3;
            n2 = this.getY() + 90;
            int n25 = this.getX() + n * 2 - 3;
            n3 = this.getY() + this.getHeight() - this.cornerRadius;
            boolean isMouseWithinBounds = this.isMouseWithinBounds(n24, n2, n25, n3, mouseX + this.getX(), mouseY + this.getY())
               && (float)mouseY >= row.top
               && (float)mouseY < row.bottom;
            if (isMouseWithinBounds && configListItem5.getFontRenderer() != null) {
               f2 = (float)(configListItem5.getX() - 5);
               if (RenderUtil.isHovered(f2, (float)configListItem5.getY(), (float)((int)(configListItem5.getFontRenderer().getStringWidth(configListItem5.getDisplayName()) + 10.0F)), (float)(configListItem5.getHeight() + 2), mouseX, mouseY)
                  && mouseButton == 0) {
                  this.selectedConfigName = configListItem5.getSelectionKey();
                  this.selectedOnlineConfigName = null;
                  this.dragCandidateKey = configListItem5.getSelectionKey();
                  this.dragStartX = mouseX;
                  this.dragStartY = mouseY;
               }
            }

            if (isMouseWithinBounds && !configListItem5.isFolder()) {
               configListItem5.mouseClicked(mouseX, mouseY, mouseButton);
            }
         }

         if (mouseButton == 0
            && this.isMouseWithinBounds(this.getX() + this.cornerRadius, this.getY() + 90, this.getX() + n - 3, this.getY() + this.getHeight() - this.cornerRadius, mouseX + this.getX(), mouseY + this.getY())) {
            for (AbstractConfigListItem onlineConfig : this.onlineConfigs) {
               if (onlineConfig.getFontRenderer() != null
                  && RenderUtil.isHovered((float)(onlineConfig.getX() - 5), (float)onlineConfig.getY(), (float)((int)(onlineConfig.getFontRenderer().getStringWidth(onlineConfig.getDisplayName()) + 10.0F)), (float)(onlineConfig.getHeight() + 2), mouseX, mouseY)) {
                  this.selectedOnlineConfigName = onlineConfig.getConfigName();
                  this.selectedConfigName = null;
                  this.copyOnlineConfigToLocal(onlineConfig);
                  break;
               }
            }
         }
      }
   }

   public ConfigSystemPanel initPanel() {
      this.refreshFuture = CompletableFuture.runAsync(() -> this.reloadAllConfigs());
      super.closeWindow();
      return this;
   }

   @Override
   public void setVisible(boolean flag) {
      if (!flag && this.configSplitMode) {
         this.closeConfigSplitView();
      }
      super.setVisible(flag);
   }

   @Override
   public void closeWindow() {
      this.closeConfigSplitView();
      super.closeWindow();
   }

   public void onClose() {
      this.closeConfigSplitView();
   }

   private void restoreSplitPreviewBackups() {
      for (Map.Entry<String, JsonObject> entry : this.splitPreviewBackups.entrySet()) {
         Module module = ClientManagers.moduleManager.getModuleByName(entry.getKey());
         if (module != null && entry.getValue() != null) {
            ConfigPreviewHelper.deserializePreviewModule(entry.getValue(), module);
         }
      }
      this.splitPreviewBackups.clear();
   }

   private void openConfigSplitView(AbstractConfigListItem item, boolean online) {
      if (item == null || item.isFolder()) {
         return;
      }
      if (this.configSplitMode) {
         this.closeConfigSplitView();
      }
      if (online) {
         this.selectedOnlineConfigName = item.getConfigName();
         this.selectedConfigName = null;
         this.splitConfigSubDirectory = "onlineConfigs";
         this.splitShowOnlineConfigs = true;
      } else {
         this.selectedConfigName = item.getSelectionKey();
         this.selectedOnlineConfigName = null;
         this.splitConfigSubDirectory = getFolderSubDirectory(item.getParentFolder());
         this.splitShowOnlineConfigs = false;
      }
      this.splitConfigName = item.getConfigName();
      this.refreshSplitConfigToggles();
      this.splitPreviewModule = null;
      this.configSplitMode = true;
      this.splitModuleScrollOffset = 0;
      this.splitModuleScrollBar.resetPendingScroll();
      this.splitConfigListScrollOffset = 0;
      this.splitConfigListScrollBar.resetPendingScroll();
      this.splitSettingsPanel.onClose();
      this.splitSettingsPanel.resetAnimation();
      ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
   }

   private void closeConfigSplitView() {
      if (!this.configSplitMode) {
         return;
      }
      this.restoreSplitPreviewBackups();
      this.splitSettingsPanel.onClose();
      this.splitPreviewModule = null;
      this.configSplitMode = false;
      this.splitConfigName = null;
      this.splitConfigSubDirectory = null;
      this.splitModuleScrollOffset = 0;
      this.splitModuleScrollBar.resetPendingScroll();
      this.splitConfigListScrollOffset = 0;
      this.splitConfigListScrollBar.resetPendingScroll();
      this.draggingSplitListWidth = false;
      this.draggingSplitConfigWidth = false;
      this.draggingSplitHeaderHeight = false;
      this.splitConfigModuleToggles.clear();
   }

   private void refreshSplitConfigToggles() {
      this.splitConfigModuleToggles.clear();
      if (this.splitConfigName != null && this.splitConfigSubDirectory != null) {
         this.splitConfigModuleToggles.putAll(ConfigPreviewHelper.readModuleToggles(this.splitConfigName, this.splitConfigSubDirectory));
      }
   }

   private void selectSplitConfig(AbstractConfigListItem item, boolean online) {
      if (item == null || item.isFolder()) {
         return;
      }
      this.splitConfigName = item.getConfigName();
      this.splitConfigSubDirectory = online ? "onlineConfigs" : getFolderSubDirectory(item.getParentFolder());
      this.splitShowOnlineConfigs = online;
      if (online) {
         this.selectedOnlineConfigName = item.getConfigName();
         this.selectedConfigName = null;
      } else {
         this.selectedConfigName = item.getSelectionKey();
         this.selectedOnlineConfigName = null;
      }
      this.refreshSplitConfigToggles();
      this.splitConfigListScrollBar.resetPendingScroll();
   }

   private void loadSplitPreviewModule(Module module) {
      if (module == null || this.splitConfigName == null) {
         return;
      }
      String backupKey = module.getName();
      if (!this.splitPreviewBackups.containsKey(backupKey)) {
         JsonObject backup = ConfigPreviewHelper.serializePreviewModule(module);
         if (backup == null) {
            notifyConfigStatus("Failed to preview " + module.getName(), NotificationLevel.ERROR);
            return;
         }
         this.splitPreviewBackups.put(backupKey, backup);
      }
      if (!ConfigPreviewHelper.loadModuleFromConfig(module, this.splitConfigName, this.splitConfigSubDirectory)) {
         notifyConfigStatus("Failed to read config: §c" + this.splitConfigName, NotificationLevel.ERROR);
         return;
      }
      this.splitPreviewModule = module;
      this.splitSettingsPanel.beforeDraw(module);
      this.splitSettingsPanel.resetAnimation();
   }

   private void exportSplitPreviewModule() {
      if (this.splitPreviewModule == null) {
         return;
      }
      if (!ClipboardConfigCodec.exportModule(this.splitPreviewModule, false)) {
         ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE6);
         ChatUtil.sendChat3("Failed to export " + this.splitPreviewModule.getName() + " to clipboard");
      }
   }

   private List<Module> getSplitModules() {
      List<Module> modules = new ArrayList<>();
      Categorys category = this.splitSelectedCategory != null ? this.splitSelectedCategory : Categorys.COMBAT;
      for (Object obj : category.getModules()) {
         if (obj instanceof Module) {
            Module module = (Module)obj;
            if (!module.isHiddenInGui()) {
               modules.add(module);
            }
         }
      }
      return modules;
   }

   private static String getCategoryDisplayName(Categorys category) {
      String name = category.name();
      return name.isEmpty() ? name : name.charAt(0) + name.substring(1).toLowerCase();
   }

   private List<Categorys> getSplitCategories() {
      List<Categorys> categories = new ArrayList<>();
      for (Categorys category : Categorys.values()) {
         if (!category.hidden) {
            categories.add(category);
         }
      }
      return categories;
   }

   private CustomFontUtil getSplitCategoryFont() {
      int available = this.getWidth() - 28;
      int total = 0;
      for (Categorys category : this.getSplitCategories()) {
         total += (int)Math.ceil((double)this.headerFont.getStringWidth(getCategoryDisplayName(category))) + 24;
      }
      return total <= available ? this.headerFont : this.itemFont;
   }

   private CustomFontUtil getSplitConfigTabFont() {
      int available = Math.max(1, this.getSplitConfigWidth() - 8);
      int total = (int)Math.ceil((double)this.headerFont.getStringWidth("MyConfigs")) + 12
         + (int)Math.ceil((double)this.headerFont.getStringWidth("OnlineConfigs")) + 12 + 2;
      return total <= available ? this.headerFont : this.itemFont;
   }

   private int getSplitTabHeight() {
      return (int)Math.ceil((double)this.getSplitCategoryFont().getFontHeight()) + 4;
   }

   private int getSplitConfigTabHeight() {
      return (int)Math.ceil((double)this.getSplitConfigTabFont().getFontHeight()) + 4;
   }

   private int getSplitConfigListTop() {
      return this.getSplitPaneTop() + this.getSplitConfigTabHeight() + 4;
   }

   private int getSplitMinPaneTop() {
      return 40 + this.getSplitTabHeight() + 10;
   }

   private int getSplitMaxPaneTop() {
      return Math.max(this.getSplitMinPaneTop(), this.getHeight() - this.cornerRadius - this.getSplitCloseAreaHeight() - 80);
   }

   private int clampSplitPaneTop(int value) {
      return Math.max(this.getSplitMinPaneTop(), Math.min(this.getSplitMaxPaneTop(), value));
   }

   private int getSplitPaneTop() {
      int automatic = Math.max(84, 40 + this.getSplitTabHeight() + 6);
      int stored = (Integer)this.splitHeaderHeight.getValue();
      return this.clampSplitPaneTop(stored <= 0 ? automatic : stored);
   }

   private int getSplitCloseAreaHeight() {
      return (int)Math.ceil((double)this.itemFont.getFontHeight()) + 4;
   }

   private int getSplitPaneBottom() {
      return this.getHeight() - this.cornerRadius - this.getSplitCloseAreaHeight();
   }

   private int clampSplitListWidth(int value) {
      int max = Math.max(110, this.getWidth() - 14 - 14 - 10 - 160);
      return Math.max(110, Math.min(max, value));
   }

   private int getSplitListWidth() {
      int automatic = Math.max(130, Math.min(210, (int)((float)this.getWidth() * 0.22F)));
      int stored = (Integer)this.splitListWidth.getValue();
      return this.clampSplitListWidth(stored <= 0 ? automatic : stored);
   }

   private int getSplitConfigX() {
      return 14 + this.getSplitListWidth() + 10;
   }

   private int clampSplitConfigWidth(int value) {
      return value;
   }

   private int getSplitConfigWidth() {
      return Math.max(1, this.getSplitConfigRight() - this.getSplitConfigX());
   }

   private int getSplitConfigRight() {
      return this.getWidth() - 14;
   }

   private int getSplitSettingsX() {
      return this.getSplitConfigRight();
   }

   private int getSplitSettingsWidth() {
      return 0;
   }

   private void layoutSplitCategoryTabs() {
      this.splitCategoryTabs.clear();
      CustomFontUtil font = this.getSplitCategoryFont();
      int padding = font == this.headerFont ? 12 : 8;
      int top = 40;
      int height = this.getSplitTabHeight();
      int x = 14;
      int maxRight = this.getWidth() - 14;
      for (Categorys category : this.getSplitCategories()) {
         String label = getCategoryDisplayName(category);
         int tabWidth = (int)Math.ceil((double)font.getStringWidth(label)) + padding * 2;
         if (x + tabWidth > maxRight) {
            break;
         }
         this.splitCategoryTabs.add(new SplitCategoryTab(label, category, x, x + tabWidth, top, top + height));
         x += tabWidth + 2;
      }
   }

   private void layoutSplitTabs() {
      this.splitTabs.clear();
      CustomFontUtil tabFont = this.getSplitConfigTabFont();
      int left = this.getSplitConfigX();
      int right = this.getSplitConfigRight();
      int top = this.getSplitPaneTop();
      int height = this.getSplitConfigTabHeight();
      int padding = tabFont == this.headerFont ? 6 : 4;
      int x = left;
      String[] labels = new String[]{"MyConfigs", "OnlineConfigs"};
      for (int i = 0; i < labels.length; i++) {
         int tabWidth = (int)Math.ceil((double)tabFont.getStringWidth(labels[i])) + padding * 2;
         int tabRight = Math.min(right, x + tabWidth);
         if (x >= right) {
            break;
         }
         this.splitTabs.add(new SplitTab(labels[i], i == 1, x, tabRight, top, top + height));
         x += tabWidth + 2;
      }
   }

   private boolean isOverSplitClose(int mouseX, int mouseY) {
      int closeH = this.getSplitCloseAreaHeight();
      int areaY = this.getHeight() - this.cornerRadius - closeH;
      int closeW = (int)Math.ceil((double)this.itemFont.getStringWidth("Close")) + 12;
      int closeX = this.getWidth() - this.cornerRadius - closeW;
      return mouseX >= closeX - 2 && mouseX <= closeX + closeW + 2 && mouseY >= areaY && mouseY <= areaY + closeH;
   }

   private void drawConfigSplitView(int mouseX, int mouseY) {
      int width = this.getWidth();
      int height = this.getHeight();
      ClickGui clickGui = ClientManagers.moduleManager.clickGui;
      int headerColor = clickGui.headerColor.getColorInt((byte)0);
      int textColor = clickGui.textColor.getColorInt((byte)0);
      int enabledColor = clickGui.enabledColor.getColorInt((byte)0);
      this.drawClassicOutline();
      this.layoutSplitCategoryTabs();
      CustomFontUtil categoryFont = this.getSplitCategoryFont();
      int categoryPadding = categoryFont == this.headerFont ? 12 : 8;
      for (SplitCategoryTab tab : this.splitCategoryTabs) {
         boolean selected = tab.category == this.splitSelectedCategory;
         int color = RenderUtil.getHoveredColor(textColor, 0.2, mouseX, mouseY, tab.left, tab.top, tab.right - tab.left, tab.bottom - tab.top);
         categoryFont.drawString(tab.label, (double)(tab.left + categoryPadding), (double)(tab.top + 2), color);
         if (selected) {
            RenderUtil.drawLine2(tab.left + 4, tab.bottom - 1, tab.right - 4, tab.bottom - 1, 2.0F, textColor);
         }
      }
      int paneTop = this.getSplitPaneTop();
      int paneBottom = this.getSplitPaneBottom();
      int listLeft = 14;
      int listWidth = this.getSplitListWidth();
      int listScrollX = listLeft + listWidth - 6;
      int listTextRight = listScrollX - 2;
      int configX = this.getSplitConfigX();
      int configRight = this.getSplitConfigRight();
      RenderUtil.drawRect3(14, paneTop - 4, width - 14, paneTop - 2, headerColor);
      RenderUtil.drawRect3(configX - 6, paneTop, configX - 4, paneBottom, headerColor);
      List<Module> modules = this.getSplitModules();
      int rowHeight = 22;
      int contentHeight = modules.size() * rowHeight;
      int offset = this.splitModuleScrollOffset;
      GL11.glEnable(3089);
      RenderUtil.scissorRectScaled(
         (float)this.getX() + listLeft, (float)this.getY() + paneTop, (float)this.getX() + listTextRight, (float)this.getY() + paneBottom, 1.0
      );
      for (int i = 0; i < modules.size(); i++) {
         Module module = modules.get(i);
         int y = paneTop + offset + i * rowHeight;
         if (y + rowHeight < paneTop || y > paneBottom) {
            continue;
         }
         boolean toggled = Boolean.TRUE.equals(this.splitConfigModuleToggles.get(module.getName()));
         String label = module.getName2();
         int baseColor = toggled ? enabledColor : textColor;
         int color = RenderUtil.getHoveredColor(baseColor, 0.2, mouseX, mouseY, listLeft, y, listTextRight - listLeft, rowHeight);
         this.itemFont.drawString(label, (double)(listLeft + 4), (double)(y + 4), color);
      }
      GL11.glDisable(3089);
      this.splitModuleScrollBar.drawVerticalBar(listScrollX, paneTop, listScrollX + 6, paneBottom, paneTop - offset, contentHeight, headerColor);
      this.splitModuleScrollOffset = this.splitModuleScrollBar.updateScrollOffset(
         contentHeight, paneTop, paneBottom, offset, listLeft, paneTop, listWidth, paneBottom - paneTop, mouseX, mouseY
      );
      this.layoutSplitTabs();
      CustomFontUtil tabFont = this.getSplitConfigTabFont();
      int tabPadding = tabFont == this.headerFont ? 6 : 4;
      for (SplitTab tab : this.splitTabs) {
         boolean selected = tab.online == this.splitShowOnlineConfigs;
         int color = RenderUtil.getHoveredColor(textColor, 0.2, mouseX, mouseY, tab.left, tab.top, tab.right - tab.left, tab.bottom - tab.top);
         tabFont.drawString(tab.label, (double)(tab.left + tabPadding), (double)(tab.top + 2), color);
         if (selected) {
            RenderUtil.drawLine2(tab.left + 4, tab.bottom - 1, tab.right - 4, tab.bottom - 1, 2.0F, textColor);
         }
      }
      this.drawSplitConfigPicker(configX, configRight, this.getSplitConfigListTop(), paneBottom, mouseX, mouseY);
      int closeH = this.getSplitCloseAreaHeight();
      int closeAreaY = height - this.cornerRadius - closeH;
      String closeLabel = "Close";
      int closeW = (int)Math.ceil((double)this.itemFont.getStringWidth(closeLabel));
      int closeX = width - this.cornerRadius - closeW - 8;
      int closeColor = RenderUtil.getHoveredColor(textColor, 0.2, mouseX, mouseY, closeX - 4, closeAreaY, closeW + 8, closeH);
      this.itemFont.drawString(closeLabel, (double)closeX, (double)(closeAreaY + 2), closeColor);
   }

   private void drawSplitConfigPicker(int left, int right, int top, int bottom, int mouseX, int mouseY) {
      int headerColor = ClientManagers.moduleManager.clickGui.headerColor.getColorInt((byte)0);
      int rowHeight = 25;
      int fontHeight = (int)this.itemFont.getFontHeight();
      int itemWidth = right - left - 16;
      int contentHeight = 0;
      List<VisibleRow> rows = new ArrayList<>();
      if (this.splitShowOnlineConfigs) {
         int offset = this.splitConfigListScrollOffset;
         GL11.glEnable(3089);
         RenderUtil.scissorRectScaled(
            (float)this.getX() + left, (float)this.getY() + top, (float)this.getX() + right - 8, (float)this.getY() + bottom, 1.0
         );
         float y = (float)top + (float)offset;
         for (AbstractConfigListItem item : this.onlineConfigs) {
            float visibleTop = Math.max(y, (float)top);
            float visibleBottom = Math.min(y + (float)rowHeight, (float)bottom);
            if (visibleBottom > visibleTop) {
               boolean selected = item.getConfigName().equals(this.splitConfigName)
                  && "onlineConfigs".equals(this.splitConfigSubDirectory);
               item.renderItem(left + 8, (int)y, itemWidth, fontHeight, mouseX, mouseY, this.itemFont, selected);
               rows.add(new VisibleRow(item, visibleTop, visibleBottom));
            }
            y += (float)rowHeight;
         }
         GL11.glDisable(3089);
         contentHeight = this.onlineConfigs.size() * rowHeight;
      } else {
         List<AbstractConfigListItem> items = new ArrayList<>(this.userConfigs);
         this.updateFolderAnimations(items);
         Map<String, Float> contentHeights = new HashMap<>();
         for (int i = items.size() - 1; i >= 0; i--) {
            AbstractConfigListItem item = items.get(i);
            float height = (float)rowHeight;
            if (item instanceof FolderListItem) {
               String path = ((FolderListItem)item).getFolderPath();
               height += this.getFolderOpenFactor(path) * contentHeights.getOrDefault(path, 0.0F);
            }
            contentHeights.merge(item.getParentFolder(), height, Float::sum);
         }
         Deque<FolderBlock> blocks = new ArrayDeque<>();
         float y = (float)top + (float)this.splitConfigListScrollOffset;
         float startY = y;
         GL11.glEnable(3089);
         RenderUtil.scissorRectScaled(
            (float)this.getX() + left, (float)this.getY() + top, (float)this.getX() + right - 8, (float)this.getY() + bottom, 1.0
         );
         for (AbstractConfigListItem item : items) {
            while (!blocks.isEmpty() && blocks.peek().depth >= item.getDepth()) {
               y = blocks.pop().end;
            }
            float clipBottom = blocks.isEmpty() ? (float)bottom : blocks.peek().clipBottom;
            float visibleTop = Math.max(y, (float)top);
            float visibleBottom = Math.min(y + (float)rowHeight, clipBottom);
            if (visibleBottom > visibleTop) {
               RenderUtil.scissorRectScaled(
                  (float)this.getX() + left,
                  (float)this.getY() + visibleTop,
                  (float)this.getX() + right - 8,
                  (float)this.getY() + visibleBottom,
                  1.0
               );
               boolean selected = !item.isFolder()
                  && item.getConfigName().equals(this.splitConfigName)
                  && getFolderSubDirectory(item.getParentFolder()).equals(this.splitConfigSubDirectory);
               item.renderItem(left + 8 + item.getDepth() * 18, (int)y, Math.max(1, itemWidth - item.getDepth() * 18), fontHeight, mouseX, mouseY, this.itemFont, selected);
               rows.add(new VisibleRow(item, visibleTop, visibleBottom));
            }
            y += (float)rowHeight;
            if (item instanceof FolderListItem) {
               String path = ((FolderListItem)item).getFolderPath();
               float end = y + this.getFolderOpenFactor(path) * contentHeights.getOrDefault(path, 0.0F);
               blocks.push(new FolderBlock(item.getDepth(), end, Math.min(clipBottom, end)));
            }
         }
         while (!blocks.isEmpty()) {
            y = blocks.pop().end;
         }
         GL11.glDisable(3089);
         contentHeight = (int)(y - startY);
      }
      this.splitVisibleConfigRows.clear();
      this.splitVisibleConfigRows.addAll(rows);
      int scrollX = right - 6;
      this.splitConfigListScrollBar.drawVerticalBar(scrollX, top, scrollX + 6, bottom, top - this.splitConfigListScrollOffset, contentHeight, headerColor);
      this.splitConfigListScrollOffset = this.splitConfigListScrollBar.updateScrollOffset(
         contentHeight, top, bottom, this.splitConfigListScrollOffset, left, top, right - left - 8, bottom - top, mouseX, mouseY
      );
   }

   private void handleSplitConfigPickerClick(int mouseX, int mouseY, int mouseButton, int left, int right, int top, int bottom) throws IOException {
      if (mouseButton != 0 && mouseButton != 1) {
         return;
      }
      int scrollX = right - 6;
      if (mouseX >= scrollX && mouseX < scrollX + 8) {
         this.splitConfigListScrollBar.mouseClicked(mouseX, mouseY, mouseButton);
         return;
      }
      for (VisibleRow row : this.splitVisibleConfigRows) {
         if ((float)mouseY >= row.top && (float)mouseY < row.bottom && mouseX >= left && mouseX < right - 8) {
            AbstractConfigListItem item = row.item;
            if (item.isFolder()) {
               if (mouseButton == 0) {
                  item.loadConfig();
                  ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
               }
            } else {
               this.selectSplitConfig(item, this.onlineConfigs.contains(item));
               ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
            }
            return;
         }
      }
   }

   private void handleConfigSplitClick(int mouseX, int mouseY, int mouseButton) throws IOException {
      if (this.isOverSplitClose(mouseX, mouseY)) {
         if (mouseButton == 0 || mouseButton == 1) {
            this.closeConfigSplitView();
            ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
         }
         return;
      }
      this.layoutSplitCategoryTabs();
      this.layoutSplitTabs();
      int paneTop = this.getSplitPaneTop();
      int paneBottom = this.getSplitPaneBottom();
      int listLeft = 14;
      int listWidth = this.getSplitListWidth();
      int listScrollX = listLeft + listWidth - 6;
      int listTextRight = listScrollX - 2;
      int configX = this.getSplitConfigX();
      int configRight = this.getSplitConfigRight();
      if (mouseButton == 0) {
         if (mouseY >= paneTop - 8 && mouseY <= paneTop - 1 && mouseX >= 14 && mouseX <= this.getWidth() - 14) {
            this.draggingSplitHeaderHeight = true;
            this.draggingSplitListWidth = false;
            return;
         }
         if (mouseY >= paneTop && mouseY < paneBottom && mouseX >= configX - 8 && mouseX <= configX - 2) {
            this.draggingSplitListWidth = true;
            this.draggingSplitHeaderHeight = false;
            return;
         }
      }
      for (SplitCategoryTab tab : this.splitCategoryTabs) {
         if (mouseX >= tab.left && mouseX < tab.right && mouseY >= tab.top && mouseY < tab.bottom) {
            if (this.splitSelectedCategory != tab.category) {
               this.splitSelectedCategory = tab.category;
               this.splitModuleScrollOffset = 0;
               this.splitModuleScrollBar.resetPendingScroll();
            }
            if (mouseButton == 0 || mouseButton == 1) {
               ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
            }
            return;
         }
      }
      for (SplitTab tab : this.splitTabs) {
         if (mouseX >= tab.left && mouseX < tab.right && mouseY >= tab.top && mouseY < tab.bottom) {
            if (this.splitShowOnlineConfigs != tab.online) {
               this.splitShowOnlineConfigs = tab.online;
               this.splitConfigListScrollOffset = 0;
               this.splitConfigListScrollBar.resetPendingScroll();
            }
            if (mouseButton == 0 || mouseButton == 1) {
               ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
            }
            return;
         }
      }
      if (mouseY >= paneTop && mouseY < paneBottom) {
         if (mouseX >= listScrollX && mouseX < listScrollX + 8) {
            this.splitModuleScrollBar.mouseClicked(mouseX, mouseY, mouseButton);
            return;
         }
         if ((mouseButton == 0 || mouseButton == 1) && mouseX >= listLeft && mouseX < listTextRight) {
            int relativeY = mouseY - paneTop - this.splitModuleScrollOffset;
            if (relativeY >= 0) {
               int index = relativeY / 22;
               List<Module> modules = this.getSplitModules();
               if (index >= 0 && index < modules.size()) {
                  Module module = modules.get(index);
                  if (this.splitConfigName == null) {
                     notifyConfigStatus("Select a config first", NotificationLevel.ERROR);
                     return;
                  }
                  String configName = this.splitConfigName;
                  String configSubDirectory = this.splitConfigSubDirectory;
                  this.restoreSplitPreviewBackups();
                  this.splitSettingsPanel.onClose();
                  this.splitPreviewModule = null;
                  Augustus.getInstance().getClickGui().openMainWindowWithConfigPreview(module, configName, configSubDirectory);
                  ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
                  return;
               }
            }
         }
         if (mouseX >= configX && mouseX < configRight) {
            this.handleSplitConfigPickerClick(mouseX, mouseY, mouseButton, configX, configRight, this.getSplitConfigListTop(), paneBottom);
            return;
         }
      }
   }

   private void reloadAllConfigs() {
      this.scanLocalConfigDirectory();
      this.scanOnlineConfigDirectory();
   }

   private void resetConfigToDefaults() {
      try {
         for (Object obj : ClientManagers.settingManager.getSettings()) {
            if (obj instanceof Setting && !(obj instanceof KeybindSetting)) {
               try {
                  ((Setting)obj).resetToDefault();
               } catch (Throwable e) {
                  System.err.println("[OpenAugustus] Failed to reset setting: " + obj);
               }
            }
         }

         for (Object obj : ClientManagers.moduleManager.getModules()) {
            if (!(obj instanceof Module)) {
               continue;
            }
            Module module = (Module)obj;
            for (Object property : new ArrayList<>(module.getProperties())) {
               if (property instanceof AbstractConfigProperty
                  && !(property instanceof Setting)
                  && !"M_K".equals(((AbstractConfigProperty)property).getName())) {
                  try {
                     ((AbstractConfigProperty)property).resetToDefault();
                  } catch (Throwable e) {
                     System.err.println("[OpenAugustus] Failed to reset property: " + property);
                  }
               }
            }
            for (Setting setting : (Iterable<Setting>)(module.getSettings())) {
               try {
                  setting.updateVisibility();
               } catch (Throwable e) {
                  System.err.println("[OpenAugustus] Failed to update setting visibility: " + setting);
               }
            }
         }

         ClientManagers.moduleManager.sortModules();
         notifyConfigStatus("Config reset to default", NotificationLevel.INFO);
      } catch (Throwable e) {
         e.printStackTrace();
      }
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      if (this.isVisible()) {
         super.keyTyped(typedChar, keyCode);

      }
   }

}
