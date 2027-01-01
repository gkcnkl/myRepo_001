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
      public void book(DayView.Book b) { got.add(b.title); } public void web(String u) { got.add(u); }
    };
    v.draw(new Canvas(Bitmap.createBitmap(824, 1648, Bitmap.Config.ARGB_8888)));
    v.tap(400, (136 + 36 + 20) * 2, false); v.tap(400, (136 + 36 + 20) * 2, true); v.tap(780, 30, false);
    v.links(new String[][] {{"G", "Ay", "", "url-ay"}, {"G", "Ayar", "", DayView.SETTINGS}});
    v.tap(780, 1620, false); v.draw(new Canvas(Bitmap.createBitmap(824, 1648, Bitmap.Config.ARGB_8888)));
    v.tap(100, (136 + 36 + 20) * 2, false); v.tap(700, (136 + 36 + 20) * 2, false);
    assertEquals(Arrays.asList("Kursfalse", "Kurstrue", "sync", "url-ay", "settings"), got);
  }

  @Test public void drawsPages() throws Exception {
    String path = System.getProperty("briefing", "");
    DayView v = view(path.isEmpty() ? F : new String(Files.readAllBytes(Paths.get(path)), "UTF-8"));
    File out = new File(System.getProperty("out")); out.mkdirs();
    String lib = System.getProperty("kitaplar", ""); List<DayView.Book> books = new ArrayList<>();
    if (lib.isEmpty()) books.add(new DayView.Book("Örnek bülten", "Gönderen", "1 Ocak", 40));
    else for (String l : Files.readAllLines(Paths.get(lib))) { String[] p = l.split("\\|"); books.add(new DayView.Book(p[0], p[1], p[2], Integer.parseInt(p[3]))); }
    v.books(books); String nb = System.getProperty("defter", "");
    v.links(Links.parse(nb.isEmpty() ? "G | Ay | not | https://example.com/a" : new String(Files.readAllBytes(Paths.get(nb)), "UTF-8")));
    File covers = new File(System.getProperty("kapaklar", "yok"));
    v.art = show -> { File f = new File(covers, show + ".png"); return f.exists() ? BitmapFactory.decodeFile(f.getPath()) : null; };
    for (int t = 0; t < 4; t++) {
      v.tab(t); assertTrue(v.pageCount() >= 1);
      for (int i = 0; i < v.pageCount(); i++) {
        Bitmap bmp = Bitmap.createBitmap(824, 1648, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bmp));
        try (OutputStream o = new FileOutputStream(new File(out, "palma-" + t + "-" + (i + 1) + ".png"))) { bmp.compress(Bitmap.CompressFormat.PNG, 100, o); }
        v.turn(1);
      }
    }
  }

  private static DayView view(String text) {
    Application a = RuntimeEnvironment.getApplication();
    DayView.testFonts = new File("src/main/assets");
    DayView v = new DayView(a);
    v.measure(View.MeasureSpec.makeMeasureSpec(824, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1648, View.MeasureSpec.EXACTLY));
    v.layout(0, 0, 824, 1648);
    Briefing b = Briefing.parse(text); Calendar c = Calendar.getInstance(); c.set(2026, Calendar.DECEMBER, 31);
    v.show(b, c, "EŞİTLENDİ 09:44");
    return v;
  }
}
