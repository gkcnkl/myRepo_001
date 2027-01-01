package tr.gk.bugun;

import java.util.*;

/** defter.txt in the private sync repository: "group | name | note | url | icon" per line. The addresses stay out of this public code. */
final class Links {
  static String[][] parse(String src) {
    List<String[]> l = new ArrayList<>();
    for (String line : src.split("\n")) {
      if (line.startsWith("#")) continue;
      String[] p = line.split("\\|");
      if (p.length < 4 || !p[3].trim().startsWith("https://")) continue;
      for (int i = 0; i < p.length; i++) p[i] = p[i].trim();
      l.add(p);
    }
    l.add(new String[] {l.isEmpty() ? "Defter" : l.get(l.size() - 1)[0], "Ayarlar", "Eşitleme anahtarı", DayView.SETTINGS, "ayar"});
    return l.toArray(new String[0][]);
  }
}
