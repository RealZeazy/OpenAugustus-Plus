package net.minecraft.client.gui;

import com.ibm.icu.text.ArabicShaping;
import com.ibm.icu.text.Bidi;
import org.junit.Test;

import static org.junit.Assert.assertTrue;

public class FontDataTest {
   @Test
   public void bidirectionalTextKeepsSupplementaryCharacters() throws Exception {
      String symbol = "\uD83D\uDE00";
      Bidi bidi = new Bidi(new ArabicShaping(8).shape("שלום " + symbol + " abc"), 127);
      bidi.setReorderingMode(0);
      String visual = bidi.writeReordered(2);

      assertTrue(visual.contains(symbol));
      assertTrue(visual.contains("םולש"));
      assertTrue(visual.contains("abc"));
   }
}
