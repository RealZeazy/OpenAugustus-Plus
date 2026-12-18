package net.augustus.modules.render.helper;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.augustus.modules.Module;
import net.augustus.render.RenderUtil;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.ColorSetting;
import net.augustus.settings.DoubleValue;
import net.augustus.utils.interfaces.MC;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.MathHelper;

public class BlockingHudElement implements MC {
   private static final List<BlockingHudElement> ELEMENTS = new ArrayList<>();
   private static final String DEFAULT_TEXT = "Blocking";
   private static BlockingHudElement dragging;
   private static double dragOffsetX;
   private static double dragOffsetY;
   private final Module module;
   private final BooleanValue enabled;
   private final DoubleValue xPos;
   private final DoubleValue yPos;
   private final BooleanValue background;
   private final ColorSetting backgroundColor;
   private final ColorSetting textColor;
   private final BooleanValue shadow;
   private final DoubleValue scale;
   private final DoubleValue padding;
   private BooleanSupplier visibleCondition;
   private Supplier<String> textProvider;

   public BlockingHudElement(
      Module module,
      BooleanValue enabled,
      DoubleValue xPos,
      DoubleValue yPos,
      BooleanValue background,
      ColorSetting backgroundColor,
      ColorSetting textColor,
      BooleanValue shadow,
      DoubleValue scale,
      DoubleValue padding
   ) {
      this.module = module;
      this.enabled = enabled;
      this.xPos = xPos;
      this.yPos = yPos;
      this.background = background;
      this.backgroundColor = backgroundColor;
      this.textColor = textColor;
      this.shadow = shadow;
      this.scale = scale;
      this.padding = padding;
      this.visibleCondition = () -> mc.thePlayer != null && mc.thePlayer.isBlocking();
      this.textProvider = () -> DEFAULT_TEXT;
      ELEMENTS.add(this);
   }

   public void setDisplayProviders(BooleanSupplier visibleCondition, Supplier<String> textProvider) {
      this.visibleCondition = visibleCondition != null ? visibleCondition : () -> mc.thePlayer != null && mc.thePlayer.isBlocking();
      this.textProvider = textProvider != null ? textProvider : () -> DEFAULT_TEXT;
   }

   private String getText() {
      String text = this.textProvider != null ? this.textProvider.get() : null;
      return text == null || text.isEmpty() ? DEFAULT_TEXT : text;
   }

   private float getScale() {
      return (float)MathHelper.clamp_double(this.scale.getValue(), 0.25, 4.0);
   }

   private float getPadding() {
      return (float)Math.max(0.0, this.padding.getValue());
   }

   private int getTextWidth() {
      return mc.fontRendererObj.getStringWidth(this.getText());
   }

   private double getBoxWidth() {
      return (double)((float)this.getTextWidth() + this.getPadding() * 2.0F) * (double)this.getScale();
   }

   private double getBoxHeight() {
      return (double)((float)mc.fontRendererObj.FONT_HEIGHT + this.getPadding() * 2.0F) * (double)this.getScale();
   }

   private int getX(ScaledResolution sr) {
      return (int)Math.round((double)((float)sr.getScaledWidth() - (float)this.getBoxWidth()) * (this.xPos.getValue() / 100.0));
   }

   private int getY(ScaledResolution sr) {
      return (int)Math.round((double)((float)sr.getScaledHeight() - (float)this.getBoxHeight()) * (this.yPos.getValue() / 100.0));
   }

   public void renderInGame(ScaledResolution sr) {
      if (this.enabled.getValue() && this.visibleCondition.getAsBoolean()) {
         this.draw(sr, false);
      }
   }

   private void draw(ScaledResolution sr, boolean editing) {
      int x = this.getX(sr);
      int y = this.getY(sr);
      double boxWidth = this.getBoxWidth();
      double boxHeight = this.getBoxHeight();
      float scaleValue = this.getScale();
      float paddingValue = this.getPadding();
      GlStateManager.pushMatrix();
      GlStateManager.enableBlend();
      GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
      if (this.background.getValue()) {
         RenderUtil.drawRect((double)x, (double)y, (double)x + boxWidth, (double)y + boxHeight, this.backgroundColor.getColorInt((byte)0));
      } else if (editing) {
         RenderUtil.drawRect((double)x, (double)y, (double)x + boxWidth, (double)y + boxHeight, 0x33FFFFFF);
      }

      if (editing) {
         int outline = 0x66FFFFFF;
         RenderUtil.drawRect((double)x, (double)y, (double)x + boxWidth, (double)y + 1.0, outline);
         RenderUtil.drawRect((double)x, (double)y + boxHeight - 1.0, (double)x + boxWidth, (double)y + boxHeight, outline);
         RenderUtil.drawRect((double)x, (double)y, (double)x + 1.0, (double)y + boxHeight, outline);
         RenderUtil.drawRect((double)x + boxWidth - 1.0, (double)y, (double)x + boxWidth, (double)y + boxHeight, outline);
      }

      GlStateManager.translate((double)x + (double)paddingValue * (double)scaleValue, (double)y + (double)paddingValue * (double)scaleValue, 0.0);
      GlStateManager.scale(scaleValue, scaleValue, 1.0F);
      int color = this.textColor.getColorInt((byte)0);
      mc.fontRendererObj.drawString(this.getText(), 0.0F, 0.0F, color, this.shadow.getValue());
      GlStateManager.popMatrix();
   }

   public static void renderGuiLayer(ScaledResolution sr) {
      for (BlockingHudElement element : ELEMENTS) {
         if (element.enabled.getValue()) {
            element.draw(sr, true);
         }
      }
   }

   public static boolean mouseClicked(int mouseX, int mouseY, int button) {
      if (button != 0) {
         return false;
      }

      ScaledResolution sr = new ScaledResolution(mc);

      for (int i = ELEMENTS.size() - 1; i >= 0; i--) {
         BlockingHudElement element = ELEMENTS.get(i);
         if (!element.enabled.getValue()) {
            continue;
         }

         int x = element.getX(sr);
         int y = element.getY(sr);
         if ((double)mouseX >= (double)x - 2.0
            && (double)mouseX <= (double)x + element.getBoxWidth() + 2.0
            && (double)mouseY >= (double)y - 2.0
            && (double)mouseY <= (double)y + element.getBoxHeight() + 2.0) {
            dragging = element;
            dragOffsetX = (double)mouseX - (double)x;
            dragOffsetY = (double)mouseY - (double)y;
            return true;
         }
      }

      return false;
   }

   public static boolean mouseClickMove(int mouseX, int mouseY) {
      if (dragging == null) {
         return false;
      }

      ScaledResolution sr = new ScaledResolution(mc);
      double rangeX = Math.max(1.0, (double)sr.getScaledWidth() - dragging.getBoxWidth());
      double rangeY = Math.max(1.0, (double)sr.getScaledHeight() - dragging.getBoxHeight());
      double newX = MathHelper.clamp_double(((double)mouseX - dragOffsetX) / rangeX * 100.0, 0.0, 100.0);
      double newY = MathHelper.clamp_double(((double)mouseY - dragOffsetY) / rangeY * 100.0, 0.0, 100.0);
      dragging.xPos.setValue((double)Math.round(newX * 100.0) / 100.0);
      dragging.yPos.setValue((double)Math.round(newY * 100.0) / 100.0);
      return true;
   }

   public static void mouseReleased() {
      dragging = null;
   }
}
