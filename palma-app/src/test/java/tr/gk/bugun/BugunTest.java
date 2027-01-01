package tr.gk.bugun;

import static org.junit.Assert.*;
import android.app.Application;
import android.graphics.*;
import android.view.View;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "w412dp-h824dp-xhdpi")
public class BugunTest {
  static final String F = "# gun: 2026-12-31\nust: Brifing\nalt: Hafta 1\nhava: bulut | -3 | 7\n## Takvim\n[ ] 20:15-21:30 | Kurs\n## Yapılacaklar\n"
      + "[ ] Açık iş\n[x] Biten iş\n[-] İptal iş\n## Takviyeler\n[x] 10:00 | Birinci\n[ ] 14:00 | İkinci\n## Alışkanlıklar\n[ ] Günce\n## Beslenme\n"
      + "olcu: Protein | 100 | - | g\nolcu: Su | 1500 | 3000 | ml\nolcu: Kalori | - | - | kcal\nolcu: Bozuk | 5 | 0 | x\n## Ölçüler\nolcu: Uyku | 425 | 420 | süre\n"
      + "olcu: Borç | 1000000 | 1000000 | ₺\n## Dinlenecekler\n[ ] Program: Bölüm | ek\n";

  @Test public void parses() {
    Briefing b = Briefing.parse(F);
    assertEquals("2026-12-31", b.day); assertEquals(7, b.sections.size()); assertEquals(-3, b.low);
    assertArrayEquals(new int[] {1, 3}, b.counts());
    assertEquals("10:00", b.sections.get(2).rows.get(0).time); assertEquals(1, b.sections.get(2).done());
    List<Briefing.Measure> m = b.sections.get(4).measures;
    assertEquals(3, m.size()); assertEquals("100 g", Briefing.text(m.get(0))); assertEquals("1.500 / 3.000 ml", Briefing.text(m.get(1))); assertEquals("-", Briefing.text(m.get(2)));
    assertEquals("7 sa 5 dk / 7 sa", Briefing.text(b.sections.get(5).measures.get(0)));
  }

  @Test public void marksSurviveAFreshFileAndReachTheDeviceFile() {
    Briefing b = Briefing.parse(F); Map<String, Character> marks = new HashMap<>();
    marks.put("Takviyeler|14:00|İkinci", 'x'); marks.put("Yapılacaklar||Açık iş", '-'); marks.put("Yapılacaklar||Biten iş", '-');
    b.apply(marks);
    String o = b.deviceFile("2026-12-31 12:00");
    assertTrue(o.startsWith("# Palma cihaz durumu. guncellendi: 2026-12-31 12:00\n# gun: 2026-12-31\n"));
    assertTrue(o.contains("## Takviyeler\n[x] 10:00 | Birinci\n[x] 14:00 | İkinci\n"));
    assertTrue(o.contains("[-] Açık iş\n[x] Biten iş\n"));   // what the server says wins
    assertFalse(o.contains("olcu:"));
  }

  @Test public void tapsMarkTheRowUnderTheFinger() {
    DayView v = view(F); List<String> got = new ArrayList<>();
    v.host = new DayView.Host() {
      public void toggled(Briefing.Section s, Briefing.Row r, boolean c) { got.add(r.text + c); }
      public void sync() { got.add("sync"); } public void settings() { got.add("settings"); }
      public void read(DayView.Book b) { got.add("read " + b.title); } public void finished(DayView.Book b) { got.add("finished " + b.title); } public void listen(DayView.Book b) { got.add("listen " + b.title); } public void voice(String w) { got.add(w); } public void web(String u) { got.add(u); }
      public void habit(DayView.Habit h, String day) { got.add(h.name + day); } public void drink(int k, int by) { got.add(k + " " + by); } public void progress(DayView.Book b) { } public void at(DayView.Book b, String d, int n) { } public void ask(DayView.Book b, String d) { } public void note(DayView.Book b) { }
    };
    v.draw(new Canvas(Bitmap.createBitmap(824, 1648, Bitmap.Config.ARGB_8888)));
    v.tap(400, (136 + 36 + 20) * 2, false); v.tap(400, (136 + 36 + 20) * 2, true); v.tap(780, 30, false);
    v.links(new String[][] {{"G", "Ay", "", "url-ay"}, {"G", "Ayar", "", DayView.SETTINGS}});
    v.tap(780, 1620, false); v.draw(new Canvas(Bitmap.createBitmap(824, 1648, Bitmap.Config.ARGB_8888)));
    v.tap(100, (136 + 36 + 20) * 2, false); v.tap(700, (136 + 36 + 20) * 2, false);
    assertEquals(Arrays.asList("Kursfalse", "Kurstrue", "sync", "url-ay", "settings"), got);
  }

  @Test public void habitsAreMarkedOnTheirWeekdayAndNeverInTheFuture() {
    DayView v = view(F); List<String> got = new ArrayList<>(); v.host = host(got);
    Calendar c = Calendar.getInstance(); c.set(2027, Calendar.JANUARY, 7);       // a Thursday
    v.habits(Arrays.asList(new DayView.Habit("Alışkanlıklar", "Günce", 5, 0), new DayView.Habit("Alışkanlıklar", "Oda", 1, 7), new DayView.Habit("Takviyeler", "B12", 7, 0)), c); v.tab(1);
    Canvas k = canvas(); v.draw(k);
    float row = (136 + 50 + 40) * 2, mon = 44 + 50, day = 736 / 7f;
    v.tap(mon + 3 * day, row, false); v.tap(mon, row, false); v.tap(mon + 6 * day, row, false);   // Thursday, Monday, a Sunday still to come
    v.tap(mon, row + 116, false);                                                // Oda is asked on Sundays only
    v.tap(60, 240, false); v.draw(k); v.tap(mon + 6 * day, row + 116, false);      // a week back
    v.tap(300, 240, false); v.tap(300, 240, false); v.draw(k); v.tap(mon, row, false);   // forward, never past this week
    assertEquals(Arrays.asList("Günce 2027-01-07", "Günce 2027-01-04", "Oda 2027-01-03", "Günce 2027-01-04"), got);
    assertEquals(2, v.pageCount());
  }

  @Test public void anItemComesOffTheShelf() {
    DayView v = view(F); List<String> got = new ArrayList<>(); v.host = host(got);
    v.books(Arrays.asList(new DayView.Book("Bültenler", "Bir", "G", "1 Ocak", 0), new DayView.Book("Bültenler", "İki", "G", "2 Ocak", 0))); v.tab(3);
    Canvas k = canvas(); v.draw(k); float y = (136 + 36 + 120) * 2;
    v.tap(70, y, false); v.draw(k); v.tap(300, 1060, false); v.tap(300, 1190, false); v.tap(300, 1320, false);
    v.tap(60, 50, false); v.draw(k); v.tap(44 + 47 * 2 + 30, y, false); v.draw(k); v.tap(300, 1060, false);
    assertEquals(Arrays.asList("read Bir", "listen Bir", "finished Bir", "read İki"), got);
  }

  @Test public void aCupIsAddedByATapAndTakenBackByALongPress() {
    DayView v = view("## Beslenme\nolcu: Protein | 10 | - | g\nolcu: Kafein | 120 | - | mg"); List<String> got = new ArrayList<>(); v.host = host(got); v.draw(canvas());
    float y = (136 + 36 + 62 + 80) * 2; v.tap(100, y, false); v.tap(780, y, false); v.tap(780, y, true); v.drunk[4] = 1; v.tap(780, y, true);
    assertEquals(Arrays.asList("drink 0 1", "drink 4 1", "drink 4 -1"), got);
  }

  @Test public void theVoiceMovesThePageAndMarksTheLetterReadOnceAtTheEnd() {
    DayView v = view(F); List<String> got = new ArrayList<>(); v.host = host(got); DayView.Book k = new DayView.Book("Bültenler", "Bir", "G", "1 Ocak", 0);
    StringBuilder s = new StringBuilder(); for (int i = 0; i < 300; i++) s.append("Cümle sırası ").append(i).append(". "); String t = s.toString().trim(); int n = t.length();
    v.tab(3); v.read(k, t); v.draw(canvas()); v.tap(300, 1600, false); v.speaking(true);
    v.mark(0, 15, 0, 5); v.draw(canvas()); assertEquals(0, k.percent); int half = t.indexOf("Cümle sırası 150"); v.mark(half, half + 17, half, half + 5); v.draw(canvas()); assertEquals(49, k.percent);
    v.mark(n - 17, n, n - 4, n); v.draw(canvas()); v.mark(n - 17, n, n - 4, n); v.tap(300, 1600, false); v.tap(60, 50, false);
    assertEquals(Arrays.asList("oku", "finished Bir", "dur", "dur"), got); assertEquals(100, k.percent);
  }

  @Test public void theReceiptHoldsOneWeekAndNothingFallsOffALongOne() throws Exception {
    DayView v = view(F); Calendar c = Calendar.getInstance(); c.set(2027, Calendar.JANUARY, 7); v.habits(new ArrayList<>(), c); v.host = host(new ArrayList<>());
    List<DayView.Entry> l = new ArrayList<>();
    l.add(new DayView.Entry("2027-01-03", "Kitap", "Geçen", "Hafta", 1)); l.add(new DayView.Entry("2027-01-04", "Kitap", "Pazartesi", "Yazar", 1)); l.add(new DayView.Entry("2027-01-10", "Kitap", "Pazar", "Yazar", 1));
    for (int i = 0; i < 90; i++) l.add(new DayView.Entry("2027-01-05", "Şarkı", "Şarkı " + i, "Sanatçı", i % 5));
    v.entries(l); v.tab(3); v.receipt(true); v.draw(canvas());
    java.lang.reflect.Method m = DayView.class.getDeclaredMethod("ofWeek"); m.setAccessible(true); java.lang.reflect.Field n = DayView.class.getDeclaredField("slips"); n.setAccessible(true);
    assertEquals(92, ((List<?>) m.invoke(v)).size()); assertEquals("Pazartesi - Yazar", ((DayView.Entry) ((List<?>) m.invoke(v)).get(0)).text); assertTrue((Integer) n.get(v) >= 4);
    for (int i = 0; i < 6; i++) { v.turn(1); v.draw(canvas()); }
    v.tap(300, 50, false); v.draw(canvas()); assertEquals(1, ((List<?>) m.invoke(v)).size()); assertEquals(1, n.get(v));
  }

  private static Bitmap canvasMap() { return Bitmap.createBitmap(824, 1648, Bitmap.Config.ARGB_8888); }
  private static Canvas canvas() { return new Canvas(Bitmap.createBitmap(824, 1648, Bitmap.Config.ARGB_8888)); }
  private static DayView.Host host(List<String> got) {
    return (DayView.Host) java.lang.reflect.Proxy.newProxyInstance(BugunTest.class.getClassLoader(), new Class<?>[] {DayView.Host.class}, (p, m, a) -> {
      if (m.getName().equals("progress")) return null;
      if (m.getName().equals("finished")) ((DayView.Book) a[0]).percent = 100;
      if (m.getName().equals("at")) { ((DayView.Book) a[0]).set((String) a[1], (Integer) a[2]); got.add("at " + a[1] + " " + a[2]); return null; }
      got.add(a[0] instanceof Integer ? "drink " + a[0] + " " + a[1] : a[0] instanceof String ? (String) a[0] : a[0] instanceof DayView.Habit ? ((DayView.Habit) a[0]).name + " " + a[1] : m.getName() + " " + ((DayView.Book) a[0]).title); return null; });
  }

  @Test public void anOlderFileReadsInTheSameOrderAndTakesItsHabitsFromTheDevicesList() {
    Briefing b = Briefing.parse("## Yapılacaklar\n[ ] İş\n## Takvim\n[ ] Kurs\n## Alışkanlıklar\nolcu: Uyku | 400 | 420 | süre\nolcu: Su | - | 2500 | ml\n"); b.day = "2027-01-03";
    DayView.Habit done = new DayView.Habit("Alışkanlıklar", "Günce", 5, 0); done.done.add("2027-01-03");
    b.fill(Arrays.asList(done, new DayView.Habit("Alışkanlıklar", "Oda", 1, 6), new DayView.Habit("Takviyeler", "Birinci", 7, 0, "10:00")), 7);
    StringBuilder s = new StringBuilder(); for (Briefing.Section x : b.sections) s.append(x.name).append(x.rows.size()).append(x.measures.size()).append(' ');
    assertEquals("Takvim10 Yapılacaklar10 Takviyeler10 Alışkanlıklar10 Beslenme01 Ölçüler01 ", s.toString());
    assertTrue(b.deviceFile("x").contains("## Takviyeler\n[ ] 10:00 | Birinci\n## Alışkanlıklar\n[x] Günce\n"));
  }

  private static File epub(File to, String title, String body) throws IOException {
    to.getParentFile().mkdirs();
    try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(new FileOutputStream(to))) {
      String[] f = {"META-INF/container.xml", "<container><rootfiles><rootfile full-path=\"OEBPS/c.opf\"/></rootfiles></container>",
          "OEBPS/c.opf", "<package><metadata><dc:title>" + title + "</dc:title><dc:creator>A &amp; B</dc:creator><dc:language>en</dc:language></metadata><manifest><item id=\"n\" href=\"nav.xhtml\"/><item id=\"c1\" href=\"b.xhtml\"/></manifest><spine><itemref idref=\"c1\"/></spine></package>",
          "OEBPS/b.xhtml", "<html><head><title>x</title></head><body>" + body + "</body></html>"};
      for (int i = 0; i < f.length; i += 2) { z.putNextEntry(new java.util.zip.ZipEntry(f[i])); z.write(f[i + 1].getBytes("UTF-8")); }
    }
    return to;
  }

  @Test public void aNewsletterBecomesPlainParagraphsAndSentences() throws Exception {
    Epub e = new Epub(epub(new File(Files.createTempDirectory("e").toFile(), "a.epub"), "Bir &#8220;iki&#8221;", "<h1>Başlık</h1>\n<p>İlk <b>cümle</b>. İkinci\ncümle &lt;3.</p><ul><li><p>Madde</p></li></ul>"));
    assertEquals("Bir \u201ciki\u201d", e.title); assertEquals("A & B", e.author); assertEquals("en", e.lang);
    String t = e.text(); assertEquals("Başlık\n\nİlk cümle. İkinci cümle <3.\n\n• Madde", t);
    StringBuilder s = new StringBuilder(); for (int[] x : MainActivity.sentences(t, new Locale("tr"))) s.append('[').append(t, x[0], x[1]).append(']');
    assertEquals("[Başlık][İlk cümle.][İkinci cümle <3.][• Madde]", s.toString());
  }

  @Test public void marksReadingAndCupsSurviveAndReachPalmaTxt() throws Exception {
    File root = Files.createTempDirectory("s").toFile(); Store s = new Store(root);
    epub(new File(s.dir, "kitaplar/2027-01-01 Yeni.epub"), "Yeni", "<p>a</p>"); epub(new File(s.dir, "kitaplar/2026-12-01 Eski.epub"), "Eski", "<p>a</p>");
    Store.write(new File(s.dir, "cihaz.txt"), "# kitap | %100 | bitti | 2026-12-30 17:06 | 2026-12-01 Eski.epub\n".getBytes("UTF-8")); Store.write(new File(s.dir, "dinlendi.txt"), "2026-12-31 | P: B\n".getBytes("UTF-8"));
    Store.write(new File(s.dir, "aliskanlik.txt"), "Alışkanlıklar | Günce | 5 | 0 | | 2026-12-30, 2026-12-31\nbozuk\n".getBytes("UTF-8"));
    s.habit("2026-12-31", "Alışkanlıklar", "Günce", false); s.habit("2027-01-01", "Alışkanlıklar", "Günce", true); s.drinks("2027-01-01", new int[] {1, 0, 0, 0, 2});
    List<DayView.Book> l = s.books(); assertEquals("Yeni", l.get(0).title); assertEquals("1 Ocak", l.get(0).date); assertEquals(100, l.get(1).percent);
    s.percent(l.get(0), 40, "2027-01-01 10:00"); s = new Store(root); l = s.books(); assertEquals(40, l.get(0).percent);
    assertEquals(new HashSet<>(Arrays.asList("2026-12-30", "2027-01-01")), s.habits().get(0).done); assertEquals(2, s.entries(l).size()); assertEquals("2026-12-30", s.entries(l).get(0).day);
    String o = s.lines("2027-01-01"); assertEquals("# isaret | 2027-01-01 | Alışkanlıklar | Günce | x\n# icecek | 2027-01-01 | Filtre kahve | 1\n# icecek | 2027-01-01 | Matcha latte | 2\n# kitap | %40 | okunuyor | 2027-01-01 10:00 | 2027-01-01 Yeni.epub\n", o);
    s.percent(l.get(1), 0, "2027-01-01 11:00"); assertEquals(0, s.books().get(1).percent);   // taken back, although the Xteink finished it
  }

  @Test public void leavingTheLastPageFinishesALetterAndReopeningGoesBackToTheSamePage() {
    DayView v = view(F); List<String> got = new ArrayList<>(); v.host = host(got); DayView.Book k = new DayView.Book("Bültenler", "Bir", "G", "1 Ocak", 0);
    StringBuilder s = new StringBuilder(); for (int i = 0; i < 300; i++) s.append("Cümle sırası ").append(i).append(". "); String t = s.toString().trim();
    v.tab(3); v.read(k, t); v.draw(canvas()); v.turn(1); v.turn(1); int place = v.place(), pc = k.percent; assertTrue(pc > 0 && pc < 100); v.back(); assertEquals(pc, k.percent);
    v.read(k, t); v.draw(canvas()); assertEquals(place, v.place());
    for (int i = 0; i < 40; i++) v.turn(1);
    assertEquals(100, k.percent); assertEquals(Arrays.asList("dur", "finished Bir"), got);
  }

  @Test public void theWeekFollowsTheSupplementsOfTheBriefing() {
    Briefing b = Briefing.parse("# gun: 2027-01-01\n## Takviyeler\n[ ] 20:00 | Mine\n[x] 10:00 | Mine\n[ ] 14:00 | Yeni (ilk hafta) 2 kapsül\n");
    DayView.Habit gone = new DayView.Habit("Takviyeler", "Eski 1", 7, 0), kept = new DayView.Habit("Takviyeler", "Kalan 1", 7, 0), same = new DayView.Habit("Takviyeler", "yeni 3 kapsül", 7, 0), other = new DayView.Habit("Alışkanlıklar", "Günce", 5, 0);
    kept.done.add("2026-12-30"); gone.done.add("2026-11-30"); same.done.add("2026-12-30");
    List<DayView.Habit> l = b.follow(Arrays.asList(other, gone, kept, same), Collections.singleton("2026-12-30")); StringBuilder o = new StringBuilder(); for (DayView.Habit h : l) o.append(h.name).append(h.done.size()).append(", ");
    assertEquals("Günce0, Mine · 10:000, Yeni1, Mine · 20:000, Kalan 11, ", o.toString()); assertEquals("immun", Icons.lower("Immun")); assertFalse(Icons.forName("Adım").isEmpty());
  }

  @Test public void theWeeksSongsReachTheReceipt() throws Exception {
    Store s = new Store(Files.createTempDirectory("s").toFile());
    Store.write(new File(s.dir, "sarkilar.txt"), "# not\n2026-12-28\tA | x\tB\t43\t1\n2026-12-28\tve 3 şarkı daha\t\t1\t3\nbozuk\n2026-12-28\tC\tD\t?\t1\n".getBytes("UTF-8"));
    List<DayView.Entry> e = s.entries(new ArrayList<>()); assertEquals(2, e.size()); assertEquals("A | x - B", e.get(0).text); assertEquals("Şarkı", e.get(0).kind); assertEquals(43, e.get(0).times); assertEquals("ve 3 şarkı daha", e.get(1).text); assertEquals(3, e.get(1).stands);
  }

  @Test public void theAppOpensAndItsDayPageAndWeekShareTheirMarks() throws Exception {
    DayView.testFonts = new File("src/main/assets"); Application a = RuntimeEnvironment.getApplication(); Store s = new Store(a.getFilesDir());
    Store.write(new File(s.dir, "brifing.txt"), "# gun: 2027-01-01\n## Yapılacaklar\n[ ] İş\n## Dinlenecekler\n[ ] P: B\n".getBytes("UTF-8")); Store.write(new File(s.dir, "aliskanlik.txt"), "Alışkanlıklar | Günce | 5 | 0 | |\n".getBytes("UTF-8"));
    epub(new File(s.dir, "kitaplar/2027-01-01 Yeni.epub"), "Yeni", "<p>Bir cümle. İki cümle.</p>");
    android.app.Activity before = Robolectric.buildActivity(MainActivity.class).setup().get();
    MainActivity m = (MainActivity) before; java.lang.reflect.Field f = MainActivity.class.getDeclaredField("b"), g = MainActivity.class.getDeclaredField("habits"); f.setAccessible(true); g.setAccessible(true);
    Briefing b = (Briefing) f.get(m); DayView.Habit h = ((List<DayView.Habit>) g.get(m)).get(0); Briefing.Row r = b.section("Alışkanlıklar").rows.get(0);
    m.habit(h, "2027-01-01"); assertTrue(r.done()); assertTrue(h.done.contains("2027-01-01")); m.toggled(b.section("Alışkanlıklar"), r, false); assertFalse(h.done.contains("2027-01-01"));
    m.habit(h, "2026-12-31"); m.drink(1, 1); m.drink(0, -1); m.toggled(b.section("Dinlenecekler"), b.section("Dinlenecekler").rows.get(0), false);
    s = new Store(a.getFilesDir()); assertEquals(Collections.singleton("2026-12-31"), s.habits().get(0).done); assertEquals(1, s.entries(s.books()).size()); assertTrue(s.lines("2026").contains("Sütlü filtre kahve | 1\n")); assertFalse(s.lines("2026").contains("| Filtre"));
    DayView.Book k = s.books().get(0); m.listen(k); m.voice("ileri"); m.voice("hiz"); m.finished(k); assertEquals(100, k.percent); m.onBackPressed();
  }

  /** The pages as the app shows them, from a copy of the sync repository. */
  @Test public void drawsTheRealPages() throws Exception {
    String depo = System.getProperty("depo", ""); org.junit.Assume.assumeFalse(depo.isEmpty());
    Store s = new Store(new File(depo)); File out = new File(System.getProperty("out")); out.mkdirs();
    Icons.words(s.text("ikonlar.txt")); Briefing b = Briefing.parse(s.text("brifing.txt")); Calendar c = Calendar.getInstance(); c.set(2027, Calendar.JANUARY, 1); if (b.day.isEmpty()) b.day = "2027-01-01";
    List<DayView.Habit> h = s.habits(b, new HashSet<>(Arrays.asList("2026-12-28", "2026-12-29", "2026-12-30", "2026-12-31", "2027-01-01"))); b.fill(h, 5);
    for (Briefing.Section x : b.sections) if (x.daily()) for (Briefing.Row r : x.rows) if (r.done()) for (DayView.Habit k : h) if (k.group.equals(x.name) && Briefing.record(k.name).equals(Briefing.record(x, r))) k.done.add(b.day); DayView v = view(F); v.show(b, c, "EŞİTLENDİ 21:10"); v.host = host(new ArrayList<>());
    v.art = x -> BitmapFactory.decodeFile(new File(s.dir, "kapaklar/" + Store.fileName(x)).getPath());
    List<DayView.Book> l = s.books(); v.habits(h, c); v.books(l); v.entries(s.entries(l)); v.links(Links.parse(s.text("defter.txt")));
    for (int t = 0; t < 5; t++) { v.tab(t); for (int i = 0; i < v.pageCount(); i++) { snap(v, out, t + "-" + (i + 1)); v.turn(1); } }
    v.tab(3); v.open(l.get(0)); snap(v, out, "bulten"); String text = new Epub(new File(s.dir, "kitaplar/" + l.get(0).file)).text(); int keep = l.get(0).percent; v.read(l.get(0), text); snap(v, out, "oku");
    int[] q = MainActivity.sentences(text, new Locale("tr")).get(9); int w = text.indexOf(' ', q[0] + 12) + 1, e = text.indexOf(' ', w); v.speaking(true); v.mark(q[0], q[1], w, e < 0 || e > q[1] ? q[1] : e); snap(v, out, "sesli"); l.get(0).percent = keep;
    for (DayView.Book k : l) if (k.shelf.equals("Okunuyor")) {
      v.tab(3); v.open(k); snap(v, out, "kitap"); if (k.total == 0) continue; int[] was = {31, 0, 24, 40}; String[] on = {"2026-12-28", "2026-12-29", "2026-12-30", "2026-12-31"}; k.base = 60; int at = 60; for (int i = 0; i < 4; i++) { at += was[i]; k.set(on[i], at); } k.set("2027-01-01", 188); k.notes = 2; k.count(); snap(v, out, "kitap-ornek"); break;
    }
    File ink = new File(System.getProperty("not", "yok")); if (ink.exists()) { Note n = note(ink, System.getProperty("ad", "Kitap"), true, new ArrayList<>()); Bitmap sheet = canvasMap(); n.draw(new Canvas(sheet)); save(sheet, new File(out, "not.png")); }
    v.tab(3); v.receipt(true); snap(v, out, "fis");
    File slip = new File(System.getProperty("fis", "yok")); List<DayView.Entry> sample = new ArrayList<>();   // made-up lines, to see a full receipt
    if (slip.exists()) { for (String x : Files.readAllLines(slip.toPath())) { String[] p = x.split(" \\| "); if (p.length == 5) sample.add(new DayView.Entry(p[0], p[1], p[2], p[3], Integer.parseInt(p[4]))); } v.entries(sample); v.receipt(true); snap(v, out, "fis-ornek"); }
  }
  private static void snap(DayView v, File out, String name) throws IOException { Bitmap b = canvasMap(); v.draw(new Canvas(b)); save(b, new File(out, name + ".png")); }

  @Test public void aBookKeepsADayByDayRecord() {
    DayView.Book k = new DayView.Book("Okunuyor", "K", "Y", "", 0); k.total = 300; k.base = 50;
    k.set("2027-01-04", 80); k.set("2027-01-06", 100); assertEquals(30, k.on("2027-01-04")); assertEquals(0, k.on("2027-01-05")); assertEquals(20, k.on("2027-01-06")); assertEquals(80, k.at("2027-01-05"));
    k.set("2027-01-05", 120); assertEquals(40, k.on("2027-01-05")); assertEquals(120, k.at()); k.set("2027-01-05", 80); assertEquals(0, k.on("2027-01-05")); assertFalse(k.days.containsKey("2027-01-05"));
    k.set("2027-01-07", 999); assertEquals(300, k.at()); k.count(); assertEquals(99, k.percent);   // the end is marked by the reader or the app, not by a rounding
    DayView v = view(F); List<String> got = new ArrayList<>(); v.host = host(got); Calendar c = Calendar.getInstance(); c.set(2027, Calendar.JANUARY, 7); v.habits(new ArrayList<>(), c); k.days.clear(); v.tab(3); v.open(k); v.draw(canvas());
    float cell = 736 / 7f; v.tap(44 + 4.5f * 736 / 5, 430 * 2, false); v.tap(44 + cell * 6.5f, 340 * 2, false); v.tap(44 + cell * 1.5f, 340 * 2, false); v.tap(44 + 3.5f * 736 / 5, 430 * 2, false); v.draw(canvas());   // +10 today; Sunday is still to come; Tuesday, +1
    v.tap(400, (490 + 32) * 2, false); v.tap(400, (490 + 160) * 2, false);
    assertEquals(Arrays.asList("at 2027-01-07 60", "at 2027-01-05 51", "note K", "finished K"), got); assertEquals(9, k.on("2027-01-07"));
  }

  @Test public void theShelfHoldsThisYearAndTheListsHoldTheRest() throws Exception {
    File root = Files.createTempDirectory("s").toFile(); Store s = new Store(root); String y = String.valueOf(Calendar.getInstance().get(Calendar.YEAR)), t = DayView.key(Calendar.getInstance());
    Store.write(new File(s.dir, "kitapraf.txt"), ("Okunuyor|A|Y||0|#000000|#ffffff|40|230||dakika|188|366\nOkundu|B|Y|2 Oca " + y + "|0|#000000|#ffffff|40|230|\nOkundu|C|Y|2 Oca 2020|0|#000000|#ffffff|40|230|\nTBR rafında|D|Y||0|#000000|#ffffff|40|230|\n").getBytes("UTF-8"));
    Store.write(new File(s.dir, "medya.txt"), "Okuyacaklarım\tE\tYazar · Kulüp\t2027-03\t\nOkuyacaklarım\tA\tY\t\t\nİzleyeceklerim\tF\tNetflix\t2020-01-01\t\n".getBytes("UTF-8"));
    assertEquals("Okunuyor A 51, Bu yıl okundu B 100, Okuyacaklarım E 0, İzleyeceklerim F 0, ", shelf(s)); DayView.Book e = s.books().get(2); assertEquals("Mart", e.date); assertEquals("Kulüp", e.more);
    e.set(t, 20); s.days(e); s = new Store(root); assertEquals("Okunuyor A 51, Okunuyor E 0, Bu yıl okundu B 100, İzleyeceklerim F 0, ", shelf(s)); assertEquals(20, s.books().get(1).on(t)); assertTrue(s.lines("2026").contains("# ilerleme | " + t + " | 20 / 0 sayfa | E\n"));
    s.percent(s.books().get(1), 100, t + " 10:00"); s.percent(s.books().get(s.books().size() - 1), 100, t + " 10:00");
    assertEquals("Okunuyor A 51, Bu yıl okundu E 100, Bu yıl okundu B 100, Okuyacaklarım E 100, İzleyeceklerim F 100, ", shelf(s)); assertEquals(1, s.entries(s.books()).size()); assertEquals("E - Yazar", s.entries(s.books()).get(0).text);
  }
  private static String shelf(Store s) { StringBuilder o = new StringBuilder(); for (DayView.Book k : s.books()) o.append(k.shelf).append(' ').append(k.title).append(' ').append(k.percent).append(", "); return o.toString(); }

  private static void pen(Note n, int tool, float... p) {
    android.view.MotionEvent.PointerProperties q = new android.view.MotionEvent.PointerProperties(); q.toolType = tool; int last = p.length / 2 - 1;
    for (int i = 0; i <= last; i++) { android.view.MotionEvent.PointerCoords c = new android.view.MotionEvent.PointerCoords(); c.x = p[2 * i]; c.y = p[2 * i + 1]; n.onTouchEvent(android.view.MotionEvent.obtain(0, i, i == 0 ? 0 : 2, 1, new android.view.MotionEvent.PointerProperties[] {q}, new android.view.MotionEvent.PointerCoords[] {c}, 0, 0, 1, 1, 0, 0, 0, 0)); if (i == last) n.onTouchEvent(android.view.MotionEvent.obtain(0, i, 1, 1, new android.view.MotionEvent.PointerProperties[] {q}, new android.view.MotionEvent.PointerCoords[] {c}, 0, 0, 1, 1, 0, 0, 0, 0)); }
  }
  private static Note note(File f, String title, boolean stylus, List<String> got) {
    DayView.testFonts = new File("src/main/assets"); DayView.paper = 0xFFF4F3F1;
    Note n = new Note(RuntimeEnvironment.getApplication(), title, f, stylus, new Note.Host() { public void pen() { got.add("pen"); } public void saved(String x) { got.add("saved"); } public void close() { got.add("close"); } });
    n.measure(View.MeasureSpec.makeMeasureSpec(824, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1648, View.MeasureSpec.EXACTLY)); n.layout(0, 0, 824, 1648); return n;
  }

  @Test public void thePenWritesErasesAndTheHandRests() throws Exception {
    File root = Files.createTempDirectory("n").toFile(), f = Note.file(root, "Şu Çılgın Kitap"); assertTrue(f.getName().startsWith("su-cilgin-kitap-")); List<String> got = new ArrayList<>(); Note n = note(f, "Şu Çılgın Kitap", false, got);
    pen(n, 1, 100, 300, 200, 300); assertEquals(1, n.strokes());                                          // a finger, before any pen was seen
    pen(n, 2, 100, 500, 300, 500, 300, 700); pen(n, 1, 100, 900, 400, 900); assertEquals(2, n.strokes());   // the pen; then the hand
    pen(n, 4, 200, 480, 200, 520); assertEquals(1, n.strokes()); pen(n, 2, 510, 1590); assertEquals(0, n.strokes());   // the pen's eraser, then undo
    pen(n, 2, 100, 500, 300, 500); n.turn(1); n.turn(1); assertEquals(2, n.pageCount()); pen(n, 2, 50, 50);
    assertEquals(Arrays.asList("pen", "saved", "close"), got); assertEquals(1, Note.count(f)); assertEquals(1, note(f, "x", true, got).strokes());
  }

  @Test public void aNewVersionIsTakenOnlyWhenItIsNewerAndWhole() throws Exception {
    byte[] f = "apk".getBytes("UTF-8"); StringBuilder h = new StringBuilder(); for (byte b : java.security.MessageDigest.getInstance("SHA-256").digest(f)) h.append(String.format("%02x", b));
    Update u = Update.parse("0.10.0 3 " + h + "\n"); assertNotNull(u);
    assertTrue(u.newerThan("0.9.9")); assertFalse(u.newerThan("0.10.0")); assertFalse(u.newerThan("1.0"));
    assertTrue(u.matches(f)); assertFalse(u.matches("apq".getBytes("UTF-8"))); assertFalse(u.matches("ap".getBytes("UTF-8")));
    assertNull(Update.parse("")); assertNull(Update.parse("0.5.0 3 abc")); assertNull(Update.parse("yok 3 " + h));
  }

  @Test public void theNewVersionIsHandedToAndroidsInstaller() throws Exception {
    MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get(); android.content.pm.PackageInstaller i = a.getPackageManager().getPackageInstaller();
    a.hand("apk".getBytes("UTF-8"));
    assertEquals(1, i.getMySessions().size()); assertEquals(a.getPackageName(), i.getMySessions().get(0).getAppPackageName());
  }

  @Test public void aBookYouAddStandsApartFromTheNewsletters() throws Exception {
    File dir = Files.createTempDirectory("raf").toFile(), from = new File(System.getProperty("depo", ""), "kitaplar"); File[] l = from.listFiles((d, n) -> n.endsWith(".epub")); if (l == null || l.length == 0) return;
    Store s = new Store(dir); File to = new File(s.dir, "kitaplar"); to.mkdirs();
    Files.copy(l[0].toPath(), new File(to, "Roman.epub").toPath()); Files.copy(l[0].toPath(), new File(to, "2026-12-29 Bülten.epub").toPath());
    List<DayView.Book> b = s.books(); assertEquals(DayView.OWN, b.get(0).shelf); assertEquals("Bültenler", b.get(1).shelf); assertTrue(b.get(0).letter());
  }

  @Test public void emojiNeverReachThePage() { assertEquals("Maaş · ₺ 5", DayView.clean("\uD83D\uDCB5 Maaş · ₺ 5")); }

  @Test public void drawsPages() throws Exception {
    String path = System.getProperty("briefing", "");
    DayView v = view(path.isEmpty() ? F : new String(Files.readAllBytes(Paths.get(path)), "UTF-8"));
    v.drunk[0] = 1; v.drunk[3] = 2;
    File out = new File(System.getProperty("out")); out.mkdirs();
    String lib = System.getProperty("kitaplar", ""); List<DayView.Book> books = new ArrayList<>();
    if (lib.isEmpty()) books.add(new DayView.Book("Bültenler", "Örnek bülten", "Gönderen", "1 Ocak", 40));
    else for (String l : Files.readAllLines(Paths.get(lib))) {
      String[] p = l.split("\\|", -1); DayView.Book k = new DayView.Book(p[0], p[1], p[2], p[3], Integer.parseInt(p[4])); books.add(k);
      if (p.length > 9) { k.color = Color.parseColor(p[5]); k.ink = Color.parseColor(p[6]); k.w = Float.parseFloat(p[7]); k.h = Float.parseFloat(p[8]); k.cover = p[9]; }
    }
    DayView.Book taken = books.get(0);
    File slip = new File(System.getProperty("fis", "yok")); List<DayView.Entry> heard = new ArrayList<>();
    if (slip.exists()) for (String l : Files.readAllLines(slip.toPath())) { String[] p = l.split(" \\| "); if (p.length == 5) heard.add(new DayView.Entry(p[0], p[1], p[2], p[3], Integer.parseInt(p[4]))); }
    v.entries(heard); v.books(books); String nb = System.getProperty("defter", "");
    v.links(Links.parse(nb.isEmpty() ? "G | Ay | not | https://example.com/a" : new String(Files.readAllBytes(Paths.get(nb)), "UTF-8")));
    File covers = new File(System.getProperty("kapaklar", "yok"));
    v.art = show -> { File f = new File(covers, show + ".png"); return f.exists() ? BitmapFactory.decodeFile(f.getPath()) : null; };
    File icons = new File(System.getProperty("ikonlar", "yok")); if (icons.exists()) Icons.words(new String(Files.readAllBytes(icons.toPath()), "UTF-8"));
    habits(v);
    for (int t = 0; t < 5; t++) {
      v.tab(t); assertTrue(v.pageCount() >= 1);
      for (int i = 0; i < v.pageCount(); i++) {
        Bitmap bmp = Bitmap.createBitmap(824, 1648, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bmp));
        save(bmp, new File(out, "palma-" + t + "-" + (i + 1) + ".png"));
        v.turn(1);
      }
    }
    v.tab(3);
    for (int i = 0; i < 3; i++) {
      if (i == 2) v.turn(1); else if (i == 1) v.receipt(true); else v.open(taken);
      Bitmap bmp = Bitmap.createBitmap(824, 1648, Bitmap.Config.ARGB_8888); v.draw(new Canvas(bmp)); save(bmp, new File(out, "palma-3-x" + i + ".png"));
    }
    String t = "Bu sayfa bir örnek metindir. Bülten açıldığında yazısı burada sayfa sayfa durur, parmağını sağa ya da sola dokundurunca sayfa değişir.\n\nSesli okuma başlayınca okunan cümle açık lila olur, o anda söylenen kelime ise siyah zeminde beyaz yazılır. Göz, sesi kaybetmeden metni izler.\n\nSayfanın sonuna gelince yeni sayfa kendiliğinden açılır. Duraklatınca yer tutulur, sonra kaldığı cümleden sürer.\n\nAlttaki çizgi bültenin ne kadarının okunduğunu gösterir. Yüzde yüze ulaşınca bülten okundu olarak işaretlenir ve haftanın fişine yazılır. ";
    StringBuilder all = new StringBuilder(); for (int i = 0; i < 3; i++) all.append(t).append("\n\n"); String s = all.toString().trim();
    taken.percent = 0; v.host = host(new ArrayList<>()); v.tab(3); v.read(taken, s); v.speaking(true); int a = s.indexOf("Sesli okuma"), w = s.indexOf("kelime", a); v.mark(a, s.indexOf(". Göz", a) + 1, w, w + 6);
    Bitmap bmp = canvasMap(); v.draw(new Canvas(bmp)); save(bmp, new File(out, "palma-3-oku.png"));
  }

  private static void save(Bitmap b, File f) throws IOException { try (OutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); } }

  /** Made-up marks for the preview. */
  private static void habits(DayView v) {
    String[] n = {System.getProperty("ilk", "").isEmpty() ? "Sabah rutini" : System.getProperty("ilk"), "Uyku 6 saat ve üstü", "Günce", "Kitap, podcast ya da newsletter", "Zone 2 egzersizi", "10 dk kuvvet", "Akşam bakımı", "Gereksiz harcama yok", "Oda sıfırlama"};
    int[] g = {7, 4, 5, 5, 7, 7, 5, 7, 1}; double[] p = {1, .7, .6, .75, .45, .5, .65, .8, 1};
    Random r = new Random(7); List<DayView.Habit> l = new ArrayList<>(); Calendar c = Calendar.getInstance(); c.set(2027, Calendar.JANUARY, 22);
    for (int i = 0; i < n.length; i++) {
      DayView.Habit h = new DayView.Habit("Alışkanlıklar", n[i], g[i], i == 8 ? 7 : 0); l.add(h);
      for (int k = 1; k <= 22; k++) { Calendar x = (Calendar) c.clone(); x.set(Calendar.DAY_OF_MONTH, k); if ((i < 8 || x.get(Calendar.DAY_OF_WEEK) == 1) && (k < 22 || i < 3) && r.nextDouble() < p[i]) h.done.add(DayView.key(x)); }
    }
    String path = System.getProperty("briefing", "");
    try {
      for (Briefing.Section s : Briefing.parse(path.isEmpty() ? F : new String(Files.readAllBytes(Paths.get(path)), "UTF-8")).sections) if (s.name.equals("Takviyeler")) for (Briefing.Row x : s.rows) {
        DayView.Habit h = new DayView.Habit("Takviyeler", x.text, 7, 0); l.add(h);
        for (int k = 1; k <= 22; k++) { Calendar y = (Calendar) c.clone(); y.set(Calendar.DAY_OF_MONTH, k); if (r.nextDouble() < (k == 22 ? .4 : .85)) h.done.add(DayView.key(y)); }
      }
    } catch (IOException e) { throw new RuntimeException(e); }
    v.habits(l, c);
  }

  private static DayView view(String text) {
    Application a = RuntimeEnvironment.getApplication();
    DayView.testFonts = new File("src/main/assets");
    DayView.paper = 0xFFF4F3F1;   // what the sheet looks like
    DayView v = new DayView(a);
    v.measure(View.MeasureSpec.makeMeasureSpec(824, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1648, View.MeasureSpec.EXACTLY));
    v.layout(0, 0, 824, 1648);
    Briefing b = Briefing.parse(text); Calendar c = Calendar.getInstance(); c.set(2026, Calendar.DECEMBER, 31);
    v.show(b, c, "EŞİTLENDİ 09:44");
    return v;
  }
}
