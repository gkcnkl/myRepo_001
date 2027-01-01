package tr.gk.bugun;

import java.util.*;

/** brifing.txt: the same file the Xteink reads. Plain Java, no Android classes. */
final class Briefing {
  static final class Row {
    final String time, text;
    final char server;          // ' ' open, 'x' done, '-' cancelled, as the file says
    char local = 0;             // a mark made here, 0 when there is none
    Row(String time, String text, char server) { this.time = time; this.text = text; this.server = server; }
    char mark() { return server != ' ' ? server : local != 0 ? local : ' '; }
    boolean done() { return mark() == 'x'; }
    boolean cancelled() { return mark() == '-'; }
  }
  static final class Measure {
    final String label, unit; final long value, goal;   // value -1: no data, goal 0: plain number
    Measure(String label, long value, long goal, String unit) { this.label = label; this.value = value; this.goal = goal; this.unit = unit; }
  }
  static final class Section {
    final String name;
    final List<Row> rows = new ArrayList<>();
    final List<Measure> measures = new ArrayList<>();
    Section(String name) { this.name = name; }
    /** Ticked every day, never cancelled, and not part of the day's task count. */
    boolean daily() { return name.equals("Alışkanlıklar") || name.equals("Takviyeler"); }
    int done() { int n = 0; for (Row r : rows) if (r.done()) n++; return n; }
  }

  String day = "", kicker = "", sub = "", weather = "";
  int low, high; boolean hasWeather;
  final List<Section> sections = new ArrayList<>();

  static Briefing parse(String src) {
    Briefing b = new Briefing(); Section s = null;
    for (String line : src.split("\n")) {
      line = line.trim();
      if (line.startsWith("# gun:")) b.day = line.substring(6).trim();
      else if (line.startsWith("## ")) b.sections.add(s = new Section(line.substring(3).trim()));
      else if (line.startsWith("#") || line.isEmpty()) continue;
      else if (line.startsWith("ust:")) b.kicker = line.substring(4).trim();
      else if (line.startsWith("alt:")) b.sub = line.substring(4).trim();
      else if (line.startsWith("hava:")) {
        String[] p = split(line.substring(5));
        try { b.low = Integer.parseInt(p[1]); b.high = Integer.parseInt(p[2]); b.weather = p[0]; b.hasWeather = true; } catch (RuntimeException e) { /* no weather */ }
      } else if (line.startsWith("olcu:") && s != null) {
        String[] p = split(line.substring(5));
        if (p.length < 3) continue;
        long goal = number(p[2]);
        if (goal == 0 || goal < 0 && !p[2].equals("-")) continue;
        s.measures.add(new Measure(p[0], number(p[1]), Math.max(goal, 0), p.length > 3 ? p[3] : ""));
      } else if (line.length() > 3 && line.charAt(0) == '[' && line.charAt(2) == ']' && s != null) {
        String body = line.substring(3).trim(), time = "";
        int bar = body.indexOf('|');
        if (bar > 0 && bar <= 17) { time = body.substring(0, bar).trim(); body = body.substring(bar + 1).trim(); }
        char m = Character.toLowerCase(line.charAt(1));
        if (!body.isEmpty()) s.rows.add(new Row(time, body, m == 'x' || m == '-' ? m : ' '));
      }
    }
    b.arrange(); return b;
  }

  private static final List<String> ORDER = Arrays.asList("Takvim", "Yapılacaklar", "Takviyeler", "Alışkanlıklar", "Beslenme", "Ölçüler", "Dinlenecekler");
  private static final List<String> FOOD = Arrays.asList("Protein", "Su", "Kalori", "Karbonhidrat", "Yağ", "Lif", "Kafein");
  /** The section with this name, made when the file has none. */
  Section section(String name) { for (Section s : sections) if (s.name.equals(name)) return s; Section s = new Section(name); sections.add(s); sort(); return s; }
  private void sort() { sections.sort(Comparator.comparingInt(s -> ORDER.contains(s.name) ? ORDER.indexOf(s.name) : 1)); }
  /** The day always reads calendar first, then tasks. Older files keep the measures under the habits: food and the rest get their own sections. */
  private void arrange() {
    for (Section s : new ArrayList<>(sections)) if (s.name.equals("Alışkanlıklar") && !s.measures.isEmpty()) {
      for (Measure m : s.measures) section(FOOD.contains(m.label) ? "Beslenme" : "Ölçüler").measures.add(m);
      s.measures.clear();
    }
    sort();
  }
  /** Habits and supplements the file does not list come from the device's own list. */
  void fill(List<DayView.Habit> habits, int weekday) {
    for (String g : new String[] {"Takviyeler", "Alışkanlıklar"}) {
      Section s = section(g); if (!s.rows.isEmpty()) continue;
      for (DayView.Habit h : habits) if (h.group.equals(g) && (h.weekday == 0 || h.weekday == weekday)) { Row r = new Row(h.time, h.name, ' '); if (h.done.contains(day)) r.local = 'x'; s.rows.add(r); }
    }
  }

  /** The name a daily mark is kept under: without the dose and the remark in brackets, which may change from day to day. */
  static String record(String text) { return text.replaceAll("\\s*\\([^)]*\\)", "").replaceAll(" \\d+( kapsül| tablet)?$", "").trim(); }
  /** The same for a row; two doses of one thing keep their hour apart. */
  static String record(Section s, Row r) {
    String n = record(r.text); int same = 0; for (Row o : s.rows) if (record(o.text).equals(n)) same++;
    return same > 1 && !r.time.isEmpty() ? n + " · " + r.time : n;
  }

  /** The supplements of the week are the ones the briefing names; older ones stay only while they have marks this week. */
  List<DayView.Habit> follow(List<DayView.Habit> habits, java.util.Set<String> week) {
    Section s = section("Takviyeler"); if (s.rows.isEmpty()) return habits;
    List<DayView.Habit> l = new ArrayList<>(), old = new ArrayList<>();
    for (DayView.Habit h : habits) (h.group.equals(s.name) ? old : l).add(h);
    List<Row> rows = new ArrayList<>(s.rows); rows.sort((a, c) -> a.time.compareTo(c.time));
    for (Row r : rows) {
      DayView.Habit h = new DayView.Habit(s.name, record(s, r), 7, 0, r.time); l.add(h);
      for (DayView.Habit o : old) if (record(o.name).equalsIgnoreCase(h.name)) h.done.addAll(o.done);
    }
    for (DayView.Habit o : old) {
      boolean known = java.util.Collections.disjoint(o.done, week); for (Row r : rows) known |= record(r.text).equalsIgnoreCase(record(o.name));
      if (!known) l.add(o);
    }
    return l;
  }

  private static String[] split(String s) { String[] p = s.split("\\|"); for (int i = 0; i < p.length; i++) p[i] = p[i].trim(); return p; }
  private static long number(String s) {
    String d = s.replace(".", "");
    try { return d.isEmpty() ? -1 : Long.parseLong(d); } catch (NumberFormatException e) { return -1; }
  }

  static String key(Section s, Row r) { return s.name + "|" + r.time + "|" + r.text; }

  /** Puts this device's marks back on a fresh file. */
  void apply(Map<String, Character> marks) {
    for (Section s : sections) for (Row r : s.rows) { Character c = marks.get(key(s, r)); r.local = c == null ? 0 : c; }
  }

  /** {finished, total} over the tasks, without habits, supplements, podcasts and cancelled rows. */
  int[] counts() {
    int d = 0, n = 0;
    for (Section s : sections) if (!s.daily() && !s.name.equals("Dinlenecekler"))
      for (Row r : s.rows) if (!r.cancelled()) { n++; if (r.done()) d++; }
    return new int[] {d, n};
  }

  /** palma.txt: the marks as the scheduled task reads them, in the Xteink's cihaz.txt format. */
  String deviceFile(String stamp) {
    StringBuilder o = new StringBuilder("# Palma cihaz durumu. guncellendi: " + stamp + "\n# gun: " + day + "\n");
    for (Section s : sections) {
      if (s.rows.isEmpty()) continue;
      o.append("## ").append(s.name).append('\n');
      for (Row r : s.rows) o.append('[').append(r.mark()).append("] ").append(r.time.isEmpty() ? "" : r.time + " | ").append(r.text).append('\n');
    }
    return o.toString();
  }

  static String grouped(long v) { return String.format(Locale.ROOT, "%,d", v).replace(',', '.'); }
  static String value(Measure m, long v) {
    if (m.unit.equals("süre")) return v / 60 + " sa" + (v % 60 == 0 ? "" : " " + v % 60 + " dk");
    return grouped(v);
  }
  static String text(Measure m) {
    String u = m.unit.equals("süre") ? "" : " " + m.unit;
    if (m.goal == 0) return m.value < 0 ? "-" : value(m, m.value) + u;
    return m.value < 0 ? "veri yok" : value(m, m.value) + " / " + value(m, m.goal) + u;
  }
}
