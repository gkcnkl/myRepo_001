package tr.gk.bugun;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/** A newsletter in the sync repository: one small EPUB. Only its words are needed. */
final class Epub {
  final String title, author, date, lang; private final File file; private final String opf, base;

  Epub(File f) throws IOException {
    file = f;
    try (ZipFile z = new ZipFile(f)) {
      String p = first(entry(z, "META-INF/container.xml"), "full-path=\"([^\"]+)\"");
      opf = entry(z, p); base = p.contains("/") ? p.substring(0, p.lastIndexOf('/') + 1) : "";
    }
    title = dc("title"); author = dc("creator"); date = dc("date"); String l = dc("language"); lang = l.isEmpty() ? "tr" : l;
  }
  private String dc(String tag) { return entities(first(opf, "<dc:" + tag + "[^>]*>([^<]*)<")).trim(); }

  String text() throws IOException {
    Map<String, String> items = new HashMap<>(); Matcher m = Pattern.compile("<item\\s[^>]*>").matcher(opf);
    while (m.find()) items.put(first(m.group(), "\\sid=\"([^\"]+)\""), first(m.group(), "href=\"([^\"]+)\""));
    StringBuilder o = new StringBuilder();
    try (ZipFile z = new ZipFile(file)) {
      m = Pattern.compile("<itemref[^>]*idref=\"([^\"]+)\"").matcher(opf);
      while (m.find()) if (items.get(m.group(1)) != null) o.append(words(entry(z, base + java.net.URLDecoder.decode(items.get(m.group(1)), "UTF-8")))).append("\n\n");
    }
    return o.toString().trim();
  }

  /** XHTML to plain paragraphs. */
  static String words(String x) {
    x = x.replaceAll("(?is)<(head|script|style)\\b.*?</\\1>", "").replaceAll("\\s+", " ").replaceAll("(?i)<br\\s*/?>", "\n").replaceAll("(?i)<li\\b[^>]*>", "\n• ")
        .replaceAll("(?i)</?(p|div|h[1-6]|ul|ol|blockquote|section|table|tr|hr|figure)\\b[^>]*>", "\n\n").replaceAll("<[^>]+>", "");
    return DayView.clean(entities(x).replace('\u00a0', ' ').replaceAll("[ \t]*\n[ \t]*", "\n").replaceAll("\n{3,}", "\n\n").replaceAll("• *\n+", "• ").trim());
  }

  private static String entities(String s) {
    Matcher m = Pattern.compile("&(#x?[0-9a-fA-F]+|[a-z]+);").matcher(s); StringBuffer o = new StringBuffer();
    while (m.find()) {
      String e = m.group(1), r;
      switch (e) {
        case "amp": r = "&"; break; case "lt": r = "<"; break; case "gt": r = ">"; break; case "quot": r = "\""; break; case "apos": r = "'"; break; case "nbsp": r = " "; break;
        default: r = m.group(); if (e.charAt(0) == '#') try { r = new String(Character.toChars(e.charAt(1) == 'x' ? Integer.parseInt(e.substring(2), 16) : Integer.parseInt(e.substring(1)))); } catch (IllegalArgumentException x) { /* as written */ }
      }
      m.appendReplacement(o, Matcher.quoteReplacement(r));
    }
    return m.appendTail(o).toString();
  }
  private static String first(String s, String re) { Matcher m = Pattern.compile(re).matcher(s); return m.find() ? m.group(1) : ""; }
  private static String entry(ZipFile z, String name) throws IOException {
    ZipEntry e = z.getEntry(name); if (e == null) return "";
    try (InputStream in = z.getInputStream(e)) { return new String(Store.bytes(in), StandardCharsets.UTF_8); }
  }
}
