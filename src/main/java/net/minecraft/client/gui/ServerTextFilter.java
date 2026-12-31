package net.minecraft.client.gui;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ServerTextFilter {
   private String host, title, line, titleName, lineName;
   private boolean advanced;
   private Pattern pattern;
   private static final Pattern FORMATTING = Pattern.compile("§[0-9a-fklmnor]", Pattern.CASE_INSENSITIVE);
   private static final String SOCIAL_URL = "(?<![\\w.-])(?:https?://)?(?:(?:www|m)\\.)?"
      + "(?:t\\.me|telegram\\.me|vk\\.(?:ru|com))"
      + "(?:/[^\\s,;!<>\"()]*[\\p{L}\\p{N}_/#=+~-]|/)?(?![\\w-]|\\.[\\w-])";
   private static final Pattern SOCIAL = Pattern.compile(SOCIAL_URL, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

   static boolean hasSocialLink(String text) {
      return SOCIAL.matcher(strip(text)).find();
   }

   private static String baseDomain(String host) {
      if (host == null || host.isEmpty()) return "";
      if (host.indexOf(':') != host.lastIndexOf(':')) return host;
      String domain = host.replaceFirst(":\\d+$", "");
      // Drop common connection prefixes without treating e.g. co.uk as a server.
      return domain.replaceFirst("(?i)^(?:play|mc|join|www|hub)\\.(?=[^.]+\\.)", "");
   }

   void clear() {
      pattern = null;
   }

   private static String literal(String text, boolean advanced) {
      if (text == null || text.isEmpty()) return "(?!)";
      if (!advanced || text.replace("-", "").isEmpty()) return Pattern.quote(text);
      StringBuilder result = new StringBuilder();
      for (int i = 0; i < text.length(); i++) {
         if (i > 0) result.append("-*");
         char c = text.charAt(i);
         result.append(c == '-' ? "-?" : Pattern.quote(String.valueOf(c)));
      }
      return result.toString();
   }

   void configure(String host, String title, String line, String titleName, String lineName, boolean advanced) {
      if (pattern != null && this.advanced == advanced && Objects.equals(this.host, host)
            && Objects.equals(this.title, title) && Objects.equals(this.line, line)
            && Objects.equals(this.titleName, titleName) && Objects.equals(this.lineName, lineName)) return;
      this.host = host;
      this.title = title;
      this.line = line;
      this.titleName = titleName;
      this.lineName = lineName;
      this.advanced = advanced;

      String domain = baseDomain(host);
      String brand = domain.indexOf('.') >= 3 && domain.matches(".*\\.[a-zA-Z]{2,}")
         ? domain.substring(0, domain.indexOf('.')) : "";
      String names = literal(titleName, advanced) + "|" + literal(lineName, advanced) + "|" + literal(brand, advanced);
      String addresses = literal(domain, advanced) + "|" + literal(title, advanced) + "|" + literal(line, advanced)
         + "|(?:" + names + ")(?:\\.[\\p{L}0-9-]+)*\\.[\\p{L}]{2,}";
      String url = "(?:https?://)?(?:[\\w-]+\\.)*(?:" + addresses + ")(?![\\w-]|\\.[\\w-])(?::\\d+)?(?:/[^\\s]*)?";
      pattern = Pattern.compile("(" + SOCIAL_URL + ")|(?<![\\w-])(" + url + ")|(?<!\\w)(?:" + names + ")(?!\\w)",
         Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
   }

   String replace(String text, String address, String name, String other) {
      if (text.isEmpty()) return text;
      String visible = strip(text);
      Matcher match = pattern.matcher(visible);
      if (!match.find()) return text;
      String[] parts = { text };
      apply(parts, match, address, name, other);
      return parts[0];
   }

   private static String strip(String text) {
      return text.indexOf('§') < 0 ? text : FORMATTING.matcher(text).replaceAll("");
   }

   void replaceParts(String[] parts, String address, String name, String other) {
      // A server can send the name and the TLD as separate styled chat components.
      StringBuilder visible = new StringBuilder();
      for (String part : parts) visible.append(strip(part));
      Matcher match = pattern.matcher(visible);
      if (match.find()) apply(parts, match, address, name, other);
   }

   private static void apply(String[] parts, Matcher match, String address, String name, String other) {
      // Match visible characters, but keep formatting and component boundaries intact.
      int pos = 0;
      boolean found = true;
      for (int i = 0; i < parts.length && found; i++) {
         String text = parts[i];
         StringBuilder out = new StringBuilder(text.length());
         Matcher styles = FORMATTING.matcher(text);
         int raw = 0;
         while (raw < text.length() && found) {
            char c = text.charAt(raw);
            if (c == '§' && styles.region(raw, text.length()).lookingAt()) {
               out.append(text, raw, styles.end());
               raw = styles.end();
               continue;
            }
            if (pos == match.start()) {
               String replacement = match.start(1) >= 0 ? other : match.start(2) >= 0 ? address : name;
               out.append(replacement);
            }
            if (pos < match.start()) out.append(c);
            raw++;
            if (++pos == match.end()) found = match.find();
         }
         parts[i] = out.append(text, raw, text.length()).toString();
      }
   }
}