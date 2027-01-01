package tr.gk.bugun;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

/**
 * Everything kept on the device: a copy of the private sync repository (dir) and what was marked here (durum.json).
 * aliskanlik.txt: "group | name | weekly goal | weekday, 0 = every day | time | yyyy-MM-dd,yyyy-MM-dd". kitapraf.txt: "shelf|title|author|date|percent|colour|ink|width|height|cover".
 */
final class Store {
  static final String[] FILES = {"brifing.txt", "cihaz.txt", "dinlendi.txt", "defter.txt", "ikonlar.txt", "aliskanlik.txt", "kitapraf.txt", "sarkilar.txt"};
  final File dir; private final File own; private JSONObject o;

  Store(File root) {
    dir = new File(root, "depo"); own = new File(root, "durum.json"); dir.mkdirs();
    try { o = new JSONObject(read(own)); } catch (JSONException e) { o = new JSONObject(); }
  }

  /* files */
  static byte[] bytes(InputStream in) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[8192]; for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n); return o.toByteArray(); }
  static String read(File f) { try (InputStream in = new FileInputStream(f)) { return new String(bytes(in), StandardCharsets.UTF_8); } catch (IOException e) { return ""; } }
  static void write(File f, byte[] b) throws IOException {
    f.getParentFile().mkdirs(); File t = new File(f.getPath() + ".yeni");
    try (OutputStream out = new FileOutputStream(t)) { out.write(b); }
    if (!t.renameTo(f)) throw new IOException("rename " + f);
  }
  String text(String name) { return read(new File(dir, name)); }

  private synchronized JSONObject part(String k) { JSONObject p = o.optJSONObject(k); if (p == null) try { o.put(k, p = new JSONObject()); } catch (JSONException e) { throw new IllegalStateException(e); } return p; }
  private synchronized void put(String part, String k, Object v) {
    try { if (v == null) part(part).remove(k); else part(part).put(k, v); write(own, o.toString().getBytes(StandardCharsets.UTF_8)); } catch (JSONException | IOException e) { throw new IllegalStateException(e); }
  }
  private static List<String> keys(JSONObject p) { List<String> l = new ArrayList<>(); for (Iterator<String> i = p.keys(); i.hasNext(); ) l.add(i.next()); Collections.sort(l); return l; }

  /* habits and supplements */
  void habit(String day, String group, String name, boolean on) { put("isaret", day + "|" + group + "|" + Briefing.record(name), on ? "x" : " "); }

  List<DayView.Habit> habits() { return habits(null, Collections.<String>emptySet()); }
  synchronized List<DayView.Habit> habits(Briefing b, Set<String> week) {
    List<DayView.Habit> l = new ArrayList<>();
    for (String line : text("aliskanlik.txt").split("\n")) {
      String[] p = cells(line, "\\|"); if (line.startsWith("#") || p.length < 4) continue;
      try {
        DayView.Habit h = new DayView.Habit(p[0], p[1], Integer.parseInt(p[2]), Integer.parseInt(p[3]), p.length > 4 ? p[4] : ""); l.add(h);
        if (p.length > 5) for (String d : p[5].split(",")) if (!d.trim().isEmpty()) h.done.add(d.trim());
      } catch (NumberFormatException e) { /* a broken line is skipped */ }
    }
    if (b != null) l = b.follow(l, week);
    JSONObject m = part("isaret");
    for (String k : keys(m)) { String[] p = k.split("\\|", 3); for (DayView.Habit h : l) if (h.group.equals(p[1]) && Briefing.record(h.name).equals(p[2])) { if (m.optString(k).equals("x")) h.done.add(p[0]); else h.done.remove(p[0]); } }
    return l;
  }

  /* cups */
  synchronized int[] drinks(String day) { int[] n = new int[DayView.DRINK.length]; JSONArray a = part("icecek").optJSONArray(day); for (int i = 0; a != null && i < n.length; i++) n[i] = a.optInt(i); return n; }
  void drinks(String day, int[] n) { JSONArray a = new JSONArray(); for (int x : n) a.put(x); put("icecek", day, a); }

  /* reading */
  void percent(DayView.Book k, int percent, String stamp) {
    try { put("okuma", k.file.isEmpty() ? k.title : k.file, new JSONObject().put("p", percent).put("t", stamp).put("a", k.title).put("b", k.from).put("k", k.letter() ? "Bülten" : "Kitap")); } catch (JSONException e) { throw new IllegalStateException(e); }
  }
  void heard(String text, String day) { put("dinlendi", text, day); }

  /** Newsletters newest first, then field scans, then the library's books. Slow with many files: not on the screen's thread. */
  List<DayView.Book> books() {
    List<DayView.Book> letters = new ArrayList<>(), scans = new ArrayList<>(), books = new ArrayList<>(); Map<String, Integer> xteink = new HashMap<>();
    for (String l : text("cihaz.txt").split("\n")) { String[] p = cells(l, "\\|"); if (p.length == 5 && p[0].equals("# kitap")) try { xteink.put(p[4], Integer.parseInt(p[1].replace("%", ""))); } catch (NumberFormatException e) { /* skip */ } }
    File[] f = new File(dir, "kitaplar").listFiles((d, n) -> n.endsWith(".epub")); if (f == null) f = new File[0];
    Arrays.sort(f, (a, b) -> b.getName().compareTo(a.getName()));
    SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT), out = new SimpleDateFormat("d MMMM", new Locale("tr", "TR"));
    for (File x : f) try {
      Epub e = new Epub(x); String n = x.getName(), d = ""; boolean scan = e.title.startsWith("Alan Taraması");
      try { d = out.format(in.parse(n)); } catch (java.text.ParseException z) { /* undated */ }
      DayView.Book k = new DayView.Book(scan ? "Alan taramaları" : "Bültenler", e.title, e.author, d, 0); k.file = n; k.lang = e.lang;
      k.percent = Math.max(own(n), xteink.getOrDefault(n, 0)); if (part("okuma").has(n) && own(n) == 0) k.percent = 0;   // taken back here
      (scan ? scans : letters).add(k);
    } catch (IOException | RuntimeException e) { /* a half-written or odd file stays off the shelf */ }
    for (String l : text("kitapraf.txt").split("\n")) {
      String[] p = l.split("\\|", -1); if (p.length < 10 || l.startsWith("#")) continue;
      DayView.Book k = new DayView.Book(p[0], p[1], p[2], p[3], own(p[1]));
      try { k.color = android.graphics.Color.parseColor(p[5]); k.ink = android.graphics.Color.parseColor(p[6]); k.w = Float.parseFloat(p[7]); k.h = Float.parseFloat(p[8]); } catch (RuntimeException e) { /* plain spine */ }
      k.cover = p[9]; books.add(k);
    }
    letters.addAll(scans); letters.addAll(books); return letters;
  }
  private synchronized int own(String key) { JSONObject x = part("okuma").optJSONObject(key); return x == null ? 0 : x.optInt("p"); }

  /** What the receipts list: finished here or on the Xteink, and podcasts marked as heard. */
  synchronized List<DayView.Entry> entries(List<DayView.Book> shelf) {
    Map<String, DayView.Entry> l = new LinkedHashMap<>(); Map<String, DayView.Book> byFile = new HashMap<>(); for (DayView.Book k : shelf) if (!k.file.isEmpty()) byFile.put(k.file, k);
    for (String line : text("cihaz.txt").split("\n")) { String[] p = cells(line, "\\|"); DayView.Book k = p.length == 5 && p[0].equals("# kitap") && p[2].equals("bitti") && p[3].length() > 9 ? byFile.get(p[4]) : null; if (k != null && k.percent >= 100) l.put(k.title, new DayView.Entry(p[3].substring(0, 10), "Bülten", k.title, k.from, 1)); }
    JSONObject r = part("okuma");
    for (String key : keys(r)) { JSONObject x = r.optJSONObject(key); if (x != null && x.optInt("p") >= 100) l.put(x.optString("a"), new DayView.Entry(x.optString("t").substring(0, 10), x.optString("k"), x.optString("a"), x.optString("b"), 1)); }
    for (String line : text("dinlendi.txt").split("\n")) { String[] p = line.split(" \\| ", 2); if (p.length == 2 && !line.startsWith("#")) podcast(l, p[1].trim(), p[0].trim()); }
    JSONObject h = part("dinlendi"); for (String k : keys(h)) podcast(l, k, h.optString(k));
    List<DayView.Entry> all = new ArrayList<>(l.values());
    for (String line : text("sarkilar.txt").split("\n")) {   // monday, song, artist, times, how many songs the line stands for
      String[] x = line.split("\t", -1); if (line.startsWith("#") || x.length < 5) continue;
      try { DayView.Entry e = new DayView.Entry(x[0], "Şarkı", x[1], x[2], Integer.parseInt(x[3].trim())); e.stands = Integer.parseInt(x[4].trim()); all.add(e); } catch (NumberFormatException e) { /* skip */ }
    }
    return all;
  }
  private static void podcast(Map<String, DayView.Entry> l, String t, String day) { int c = t.indexOf(": "); l.put(t, new DayView.Entry(day, "Podcast", c > 0 ? t.substring(0, c) : t, c > 0 ? t.substring(c + 2) : "", 1)); }

  /** Added to palma.txt as comments, which the older readers of this format skip. */
  synchronized String lines(String since) {
    StringBuilder s = new StringBuilder(); JSONObject m = part("isaret"), c = part("icecek"), r = part("okuma");
    for (String k : keys(m)) if (k.compareTo(since) >= 0) s.append("# isaret | ").append(k.replace("|", " | ")).append(" | ").append(m.optString(k).equals("x") ? "x" : "-").append('\n');
    for (String k : keys(c)) if (k.compareTo(since) >= 0) { int[] n = drinks(k); for (int i = 0; i < n.length; i++) if (n[i] > 0) s.append("# icecek | ").append(k).append(" | ").append(DayView.DRINK[i]).append(" | ").append(n[i]).append('\n'); }
    for (String k : keys(r)) { JSONObject x = r.optJSONObject(k); if (x != null && k.endsWith(".epub")) s.append("# kitap | %").append(x.optInt("p")).append(" | ").append(x.optInt("p") >= 100 ? "bitti" : x.optInt("p") > 0 ? "okunuyor" : "baslanmadi").append(" | ").append(x.optString("t")).append(" | ").append(k).append('\n'); }
    return s.toString();
  }

  static String fileName(String show) { return show.replaceAll("[/\\\\:|?*\"<>]", "_") + ".png"; }
  private static String[] cells(String l, String re) { String[] p = l.split(re); for (int i = 0; i < p.length; i++) p[i] = p[i].trim(); return p; }
}
