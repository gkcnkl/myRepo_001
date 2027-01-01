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
      public void habit(DayView.Habit h, String day) { got.add(h.name + day); } public void drink(int k, int by) { got.add(k + " " + by); }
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
      if (m.getName().equals("finished")) ((DayView.Book) a[0]).percent = 100;
      got.add(a[0] instanceof Integer ? "drink " + a[0] + " " + a[1] : a[0] instanceof String ? (String) a[0] : a[0] instanceof DayView.Habit ? ((DayView.Habit) a[0]).name + " " + a[1] : m.getName() + " " + ((DayView.Book) a[0]).title); return null; });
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
