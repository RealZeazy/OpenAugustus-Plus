package net.augustus.utils.render;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.WorldRenderer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GLCapabilities;

public final class TextListCache {
   public static final int FLAG_SHADOW = 1;
   public static final int FLAG_STRIP_COLORS = 2;
   public static final int FLAG_UNICODE = 4;
   public static final int FLAG_BIDI = 8;
   public static final int FLAG_CUSTOM_COLORS = 16;
   public static final int FLAG_NAME_TAG = 32;
   public static final int FLAG_LOCAL_TEXT = 128;
   public static final int FLAG_HUD_ATLAS = 256;
   private static final int FLAG_BUFFERED_NAME = 64;
   private static final int MAX_BUFFERED_NAMES = 256;
   private static final int MAX_HUD_ROWS = 256;
   private static final int BUCKETS = 2048;
   private static final int MAX_ENTRIES = 6144;
   private static final long SWEEP_INTERVAL_NS = 2000000000L;
   private static final long MAX_IDLE_NS = 6000000000L;
   // Text that changes every frame leaves entries that are never requested again: they go first when the table is full.
   private static final long FULL_IDLE_NS = 250000000L;
   // Bumped when something every font renderer bakes into its lists changes (OptiFine's custom text colours).
   private static int globalEpoch;
   private final Entry[] buckets = new Entry[BUCKETS];
   private GLCapabilities context;
   private int size;
   private int bufferedNames;
   private int bufferedText;
   private int hudRows;
   private ByteBuffer nameData;
   private int epoch = globalEpoch;
   private long lastSweep;

   public static final class Entry {
      private String text;
      private int xBits;
      private int yBits;
      private int shadowOffsetBits;
      private int color;
      private int flags;
      private int hash;
      private Entry next;
      private long lastUsed;
      public int requests;
      public int list;
      public NameTagMesh mesh;
      public int[] hudVertices;
      public boolean reusableName;
      public boolean local;
      public float originX;
      public float originY;
      public boolean dynamic;
      public int result;
      public float posX;
      public float posY;
      public float red;
      public float green;
      public float blue;
      public float alpha;
      public int textColor;
      public boolean randomStyle;
      public boolean boldStyle;
      public boolean italicStyle;
      public boolean underlineStyle;
      public boolean strikethroughStyle;
   }

   static int colorEpoch() {
      return globalEpoch;
   }

   public static void invalidateAll() {
      globalEpoch++;
   }

   public Entry get(String text, float x, float y, int color, int flags, float shadowOffset, long now) {
      GLCapabilities current = GL.getCapabilities();
      if (this.context != current) {
         // List names belong to one context; deleting them here could free a new owner's list.
         this.discard();
         this.context = current;
      }

      if (this.epoch != globalEpoch) {
         this.clear();
         this.epoch = globalEpoch;
      }

      if (now - this.lastSweep > SWEEP_INTERVAL_NS) {
         this.sweep(now, MAX_IDLE_NS, false);
      }

      if ((flags & (FLAG_NAME_TAG | FLAG_BIDI | FLAG_UNICODE)) == FLAG_NAME_TAG && current.OpenGL30 && OpenGlHelper.useVbo()) {
         flags |= FLAG_BUFFERED_NAME;
      }

      if ((flags & FLAG_LOCAL_TEXT) != 0 && (!current.OpenGL30 || !OpenGlHelper.useVbo())) {
         flags &= ~FLAG_LOCAL_TEXT;
      }
      // Integer HUD origins can move without changing any glyph, style or advance.
      boolean local = (flags & FLAG_LOCAL_TEXT) != 0;
      int xBits = local ? 0 : Float.floatToRawIntBits(x);
      int yBits = local ? 0 : Float.floatToRawIntBits(y);
      int shadowOffsetBits = Float.floatToRawIntBits(shadowOffset);
      int hash = text.hashCode();
      hash = hash * 31 + xBits;
      hash = hash * 31 + yBits;
      hash = hash * 31 + color;
      hash = hash * 31 + flags;
      hash = hash * 31 + shadowOffsetBits;
      hash ^= hash >>> 15;
      int index = hash & BUCKETS - 1;

      for (Entry entry = this.buckets[index]; entry != null; entry = entry.next) {
         if (entry.hash == hash
            && entry.color == color
            && entry.flags == flags
            && entry.xBits == xBits
            && entry.yBits == yBits
            && entry.shadowOffsetBits == shadowOffsetBits
            && entry.text.equals(text)) {
            entry.lastUsed = now;
            entry.requests++;
            return entry;
         }
      }

      if (this.size >= MAX_ENTRIES) {
         this.sweep(now, FULL_IDLE_NS, true);
         if (this.size >= MAX_ENTRIES * 3 / 4) {
            this.clear();
         }
      }

      Entry entry = new Entry();
      entry.text = text;
      entry.local = local;
      entry.xBits = xBits;
      entry.yBits = yBits;
      entry.shadowOffsetBits = shadowOffsetBits;
      entry.color = color;
      entry.flags = flags;
      entry.reusableName = (flags & FLAG_BUFFERED_NAME) != 0 && NameTagMesh.accepts(text);
      entry.hash = hash;
      entry.lastUsed = now;
      entry.requests = 1;
      entry.next = this.buckets[index];
      this.buckets[index] = entry;
      this.size++;
      return entry;
   }

   public boolean beginName(Entry entry) {
      if (entry.requests != 2 || !(entry.reusableName || entry.local)
         || (entry.local ? this.bufferedText : this.bufferedNames) >= MAX_BUFFERED_NAMES) {
         return false;
      }

      if (this.nameData == null) {
         this.nameData = BufferUtils.createByteBuffer(NameTagMesh.capacity());
      }
      this.nameData.clear();
      return true;
   }

   public void captureLayer(WorldRenderer renderer) {
      ByteBuffer vertices = renderer.getByteBuffer().duplicate();
      vertices.position(0).limit(renderer.getVertexCount() * renderer.getVertexFormat().getNextOffset());
      this.nameData.put(vertices);
   }

   public boolean finishName(Entry entry) {
      this.nameData.flip();
      entry.mesh = NameTagMesh.upload(this.nameData, entry.reusableName);
      if (entry.mesh == null) {
         return false;
      }
      if (entry.local) {
         this.bufferedText++;
      } else {
         this.bufferedNames++;
      }
      return true;
   }

   public void captureHudRow(Entry entry, WorldRenderer renderer, int first) {
      if (entry.requests < 2 || this.hudRows >= MAX_HUD_ROWS || entry.hudVertices != null || renderer.isMultiTexture()) {
         return;
      }

      int stride = renderer.getVertexFormat().getIntegerSize();
      IntBuffer data = renderer.getByteBuffer().asIntBuffer();
      data.position(first * stride);
      int[] vertices = new int[(renderer.getVertexCount() - first) * stride];
      data.get(vertices);
      entry.hudVertices = vertices;
      this.hudRows++;
   }

   private void release(Entry entry) {
      if (entry.hudVertices != null) {
         entry.hudVertices = null;
         this.hudRows--;
      }

      if (entry.list != 0) {
         GL11.glDeleteLists(entry.list, 1);
         entry.list = 0;
      }
      if (entry.mesh != null) {
         entry.mesh.delete();
         entry.mesh = null;
         if (entry.local) {
            this.bufferedText--;
         } else {
            this.bufferedNames--;
         }
      }
   }

   private void sweep(long now, long maxIdle, boolean evictSingleUse) {
      this.lastSweep = now;

      for (int i = 0; i < BUCKETS; i++) {
         Entry previous = null;

         for (Entry entry = this.buckets[i]; entry != null; entry = entry.next) {
            if (now - entry.lastUsed > maxIdle || evictSingleUse && entry.requests == 1) {
               this.release(entry);

               if (previous == null) {
                  this.buckets[i] = entry.next;
               } else {
                  previous.next = entry.next;
               }

               this.size--;
            } else {
               previous = entry;
            }
         }
      }
   }

   private void discard() {
      Arrays.fill(this.buckets, null);
      this.size = 0;
      this.bufferedNames = 0;
      this.bufferedText = 0;
      this.hudRows = 0;
   }

   public void clear() {
      if (this.size == 0) {
         return;
      }

      if (!Display.isCreated() || this.context != GL.getCapabilities()) {
         this.discard();
         return;
      }

      for (int i = 0; i < BUCKETS; i++) {
         for (Entry entry = this.buckets[i]; entry != null; entry = entry.next) {
            this.release(entry);
         }

         this.buckets[i] = null;
      }

      this.size = 0;
   }
}
