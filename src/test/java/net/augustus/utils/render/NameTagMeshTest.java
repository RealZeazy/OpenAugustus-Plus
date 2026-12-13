package net.augustus.utils.render;

import java.util.Collections;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class NameTagMeshTest {
   @Test
   public void onlyBufferedGlyphsAndStylesAreEligible() {
      assertTrue(NameTagMesh.accepts("§6[VIP] §lAlex_1§r §O+42~"));
      assertTrue(NameTagMesh.accepts("§L§A!"));
      for (String text : new String[]{"", "§a   ", "end§", "§x?", "AЖ", "語", "x\u0000", "abc§k42", "§Mabc", "§nABC"}) {
         assertFalse(text, NameTagMesh.accepts(text));
      }
   }

   @Test
   public void boundsIncludeStyleCodes() {
      String bold = "§l" + String.join("", Collections.nCopies(62, "A"));
      assertTrue(NameTagMesh.accepts(bold));
      assertFalse(NameTagMesh.accepts(bold + "A"));
   }
}
