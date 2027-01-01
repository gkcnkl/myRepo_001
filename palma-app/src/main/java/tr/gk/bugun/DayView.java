package tr.gk.bugun;

import android.content.Context;
import android.graphics.*;
import android.text.*;
import android.view.*;
import java.util.*;

/** The day page, drawn for colour e-ink: the Sabah Brifingi system (lila only says "done" or "open", mor only warns), whole pages instead of scrolling, no animation. */
final class DayView extends View {
  interface Host { void toggled(Briefing.Section s, Briefing.Row r, boolean cancel); void sync(); void settings(); void read(Book b); void finished(Book b); void listen(Book b); void voice(String what); void web(String url); void habit(Habit h, String day); void drink(int kind, int by); void progress(Book b); void at(Book b, String day, int value); void ask(Book b, String day); void note(Book b); }
  static final String OWN = "Eklediğim kitaplar";
  interface Art { Bitmap cover(String show); }

  /** A newsletter, a scan or a book: what stands on a shelf. */
  static final class Book {
    final String shelf, title, from, date; int percent; int color = SAND, ink = INK; float w = 40, h = 230; String cover = "", file = "", lang = "tr", more = "", unit = "sayfa";
    int base, total, notes; final TreeMap<String, Integer> days = new TreeMap<>();   // where the reader was before the first entry, and at the end of each day
    Book(String shelf, String t, String f, String d, int p) { this.shelf = shelf; title = t; from = f; date = d; percent = p; }
    boolean listed() { return shelf.equals(READ) || shelf.equals(WATCH); }
    int at(String day) { Map.Entry<String, Integer> e = days.floorEntry(day); return e == null ? base : e.getValue(); }
    int at() { return days.isEmpty() ? base : days.lastEntry().getValue(); }
    /** How much was read on this day. */
    int on(String day) { Integer v = days.get(day); Map.Entry<String, Integer> e = days.lowerEntry(day); return v == null ? 0 : Math.max(0, v - (e == null ? base : e.getValue())); }
    /** A day's entry; later days never stand before it, and a day that adds nothing is no entry. */
    void set(String day, int v) {
      v = Math.max(0, total > 0 ? Math.min(total, v) : v); days.remove(day); if (v != at(day)) days.put(day, v);
      for (Map.Entry<String, Integer> e : days.tailMap(day, false).entrySet()) if (e.getValue() < v) e.setValue(v);
    }
    void count() { if (percent < 100) percent = total > 0 ? Math.min(99, at() * 100 / total) : 0; }
    String place() { return total > 0 ? at() + " / " + total + " " + unit : at() > 0 ? at() + ". " + unit : ""; }
    boolean letter() { return shelf.equals("Bültenler") || shelf.equals("Alan taramaları") || shelf.equals(OWN); }
  }
  /** One habit: weekly goal, the only weekday it is asked on (0 = every day), and the days it was done (yyyy-MM-dd). */
  static final class Habit {
    final String group, name, time; final int goal, weekday; final Set<String> done = new HashSet<>();
    Habit(String group, String name, int goal, int weekday) { this(group, name, goal, weekday, ""); }
    Habit(String group, String name, int goal, int weekday, String time) { this.time = time; this.group = group; this.name = name; this.goal = goal; this.weekday = weekday; }
  }
  static final String[] KINDS = {"Kitap", "Podcast", "Şarkı", "Bülten"};
  /** One line of the week's receipt: "title - author", "show - episode", "song - artist" or "title - blog". */
  static final class Entry {
    final String day, kind, text; final int times; int stands = 1;   // stands: how many a line counts for
    Entry(String day, String kind, String a, String b, int times) { this.day = day; this.kind = kind; text = clean(b.isEmpty() ? a : a + " - " + b); this.times = times; }
  }
  private static final class Link { final String name, sub, url, icon; Link(String n, String s, String u, String i) { name = n; sub = s; url = u; icon = i; } }

  /** A book in its place on the shelf: 'u' upright, 'p' lying in a pile, 'f' with its cover to the front. Measured from the left edge and up from the board. */
  private static final class Part { final Book k; final char way; final float x, up, w, h; Part(Book k, char way, float x, float up, float w, float h) { this.k = k; this.way = way; this.x = x; this.up = up; this.w = w; this.h = h; } }
  private static final class Item {          // one block that never splits across pages
    Briefing.Section s; Briefing.Row r; int kind; float h; StaticLayout text;
    String head, show; Book book; List<Book> row; List<Part> parts; Link a, b; Habit habit; Briefing.Measure debt;
  }
  private static final int HEAD = 0, ROW = 1, NUMBERS = 2, BARS = 3, EPISODE = 4, SHELF = 5, LINKS = 6, NOTE = 8, WEEK = 9, HABIT = 10, BREAK = 11, DRINKS = 12, DEBT = 13, MEDIA = 14, BOOKS = 15, PLACE = 16;
  static final String[] DRINK = {"Filtre kahve", "Sütlü filtre kahve", "Kapuçino", "Latte", "Matcha latte"}; static final int[] CAFFEINE = {140, 120, 70, 70, 70};
  final int[] drunk = new int[DRINK.length];    // today's cups, by kind
  private static boolean apart(Briefing.Measure x) { return x.label.equals("Kafein") || x.label.equals("Borç"); }   // drawn on their own
  private static final String[] TABS = {"GÜN", "ALIŞKANLIK", "MEDYA", "RAF", "DEFTER"}, TITLES = {"", "Alışkanlıklar", "Medya", "Raf", "Defter"};
  static final String READ = "Okuyacaklarım", HEAR = "Dinleyeceklerim", WATCH = "İzleyeceklerim", DONE = "Bu yıl okundu"; private static final String[] LISTS = {READ, HEAR, WATCH};
  static final String SETTINGS = "ayarlar";
  private static final int INK = 0xFF1A1A1A, MUTED = 0xFF5E5A56, LINE = 0xFFD6D3CE, SAND = 0xFFEFEDE9, LILA = 0xFF7A5BB0, TINT = 0xFFD5C9EC, MOR = 0xFF3E2063, GLOW = 0xFFF6CF5B;
  static int paper = Color.WHITE;   // on the device the e-ink sheet itself is the off-white ground; a tint would only dither
  private static final String[] TAB_ICONS = {"gun", "tik", "oynat", "raf", "defter"};
  private static final Map<String, String> SECTION_ICONS = new HashMap<>();
  static {
    String[] n = {"Takvim", "gun", "Yapılacaklar", "pano", "Takviyeler", "kapsul", "Beslenme", "elma", "Ölçüler", "grafik", "Alışkanlıklar", "tik", "Bültenler", "gazete", "Alan taramaları", "klasor", OWN, "kitap", "Okunuyor", "kitap", DONE, "tik"};
    for (int i = 0; i < n.length; i += 2) SECTION_ICONS.put(n[i], n[i + 1]);
  }
  private static final Locale TR = new Locale("tr", "TR");

  private final float d = getResources().getDisplayMetrics().density;
  private final TextPaint sans = new TextPaint(Paint.ANTI_ALIAS_FLAG), bold = new TextPaint(Paint.ANTI_ALIAS_FLAG),
      serif = new TextPaint(Paint.ANTI_ALIAS_FLAG), caps = new TextPaint(Paint.ANTI_ALIAS_FLAG);
  private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG), hair = new Paint();
  private final List<List<Item>> pages = new ArrayList<>();
  private final List<RectF> hitBoxes = new ArrayList<>(); private final List<Item> hitItems = new ArrayList<>();
  private Briefing b; private Calendar date = Calendar.getInstance(); private String status = ""; private int page, tab;
  private List<Habit> habits = new ArrayList<>(); private Calendar today = Calendar.getInstance(), week = Calendar.getInstance();
  private Book open;                        // the item taken off the shelf
  private Reader reader;                    // the letter being read, on screen or aloud
  private boolean receipt; private int slip, slips = 1;   // the week's receipt, in as many strips as it needs
  private List<Entry> entries = new ArrayList<>();
  private List<Book> books = new ArrayList<>(); private String[][] links = {};
  Host host; Art art = show -> null;

  DayView(Context c) {
    super(c);
    Typeface inter = font(c, "inter.ttf", 450), interBold = font(c, "inter.ttf", 650), play = font(c, "playfair.ttf", 560);
    sans.setTypeface(inter); bold.setTypeface(interBold); serif.setTypeface(play); caps.setTypeface(interBold);
    sans.setTextSize(16 * d); bold.setTextSize(16 * d); caps.setTextSize(11 * d); caps.setLetterSpacing(.1f);
    for (TextPaint t : new TextPaint[] {sans, bold, serif, caps}) { t.setColor(INK); if (t == serif) t.setFontFeatureSettings("'lnum', 'tnum'"); }   // figures line up
    line.setColor(INK); line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(1.2f * d);
    hair.setColor(LINE); hair.setStyle(Paint.Style.STROKE); hair.setStrokeWidth(d);
    setBackgroundColor(paper); setFocusable(true);
    GestureDetector g = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
      @Override public boolean onDown(MotionEvent e) { return true; }
      @Override public boolean onSingleTapUp(MotionEvent e) { return tap(e.getX(), e.getY(), false); }
      @Override public void onLongPress(MotionEvent e) { tap(e.getX(), e.getY(), true); }
      @Override public boolean onFling(MotionEvent a, MotionEvent e, float vx, float vy) {
        turn(Math.abs(vx) > Math.abs(vy) ? (vx < 0 ? 1 : -1) : (vy < 0 ? 1 : -1)); return true;
      }
    });
    setOnTouchListener((v, e) -> g.onTouchEvent(e));
  }

  static java.io.File testFonts;   // unit tests have no packaged assets

  static Typeface font(Context c, String asset, int weight) {
    if (testFonts != null) return new Typeface.Builder(new java.io.File(testFonts, asset)).setFontVariationSettings("'wght' " + weight).build();
    return new Typeface.Builder(c.getAssets(), asset).setFontVariationSettings("'wght' " + weight).build();
  }

  void show(Briefing b, Calendar date, String status) { this.b = b; this.date = date; this.status = status; layoutPages(); invalidate(); }
  void books(List<Book> l) { books = l; layoutPages(); invalidate(); }
  void entries(List<Entry> l) { entries = l; invalidate(); }
  void open(Book k) { day = null; week = (Calendar) today.clone(); open = k; reader = null; invalidate(); }
  void read(Book k, String text) { open = k; reader = new Reader(k, text); invalidate(); }
  int place() { return reader == null ? 0 : reader.place(); }
  boolean reading() { return reader != null; }
  boolean back() { if (reader != null) { host.voice("dur"); reader.leave(); reader = null; } else if (open != null) open = null; else if (receipt) receipt = false; else if (tab > 0) { tab(0); return true; } else return false; invalidate(); return true; }
  void speaking(boolean on) { if (reader != null) { reader.on = on; invalidate(); } }
  void rate(float r) { if (reader != null) { reader.rate = r; invalidate(); } }
  /** The voice is at this word of this sentence (offsets in the text): marked on the page, which turns by itself. At the last word the letter is read. */
  void mark(int from, int to, int word, int end) { if (reader != null && reader.mark(from, to, word, end)) host.finished(reader.book); invalidate(); }
  void receipt(boolean on) { receipt = on; slip = 0; invalidate(); }
  /** Dashboard pages as {group, name, note, url}, two to a row. */
  void links(String[][] l) { links = l; layoutPages(); invalidate(); }
  void habits(List<Habit> l, Calendar now) { habits = l; today = (Calendar) now.clone(); week = (Calendar) now.clone(); layoutPages(); invalidate(); }
  void tab(int t) { tab = t; open = null; reader = null; page = 0; receipt = false; layoutPages(); invalidate(); }
  void status(String s) { status = s; invalidate(); }
  int pageCount() { return pages.size(); }
  void turn(int by) {
    if (receipt) { slip = Math.max(0, Math.min(slips - 1, slip + by)); invalidate(); return; }
    if (reader != null) { reader.go(by); invalidate(); return; }
    if (open != null) return;
    int p = Math.max(0, Math.min(pages.size() - 1, page + by)); if (p != page) { page = p; invalidate(); } }

  @Override protected void onSizeChanged(int w, int h, int ow, int oh) { layoutPages(); }

  private float m() { return 22 * d; }
  private float top() { return 136 * d; }
  private float bottom() { return getHeight() - 62 * d; }
  private static int perRow(int n) { return n <= 3 ? Math.max(n, 1) : n == 4 ? 2 : n <= 6 ? 3 : 4; }

  private void layoutPages() {
    pages.clear();
    if (getWidth() == 0) return;
    List<Item> flow = new ArrayList<>();
    if (tab == 0 && b != null) dayFlow(flow);
    else if (tab == 1) habitFlow(flow);
    else if (tab == 2) mediaFlow(flow);
    else if (tab == 3) bookFlow(flow);
    else if (tab == 4) linkFlow(flow);
    paginate(flow);
  }

  private StaticLayout wrap(String t, TextPaint p, float width) {
    return StaticLayout.Builder.obtain(t, 0, t.length(), p, (int) width).setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END).setLineSpacing(0, 1.02f).build();
  }

  private String fit(String t, TextPaint p, float width) { return TextUtils.ellipsize(t, p, Math.max(0, width), TextUtils.TruncateAt.END).toString(); }

  /** Calendar and task titles arrive with emoji; the design has none. */
  static String clean(String t) {
    StringBuilder o = new StringBuilder();
    t.codePoints().filter(c -> !(c >= 0x1F000 || c >= 0x2600 && c <= 0x27BF || c == 0xFE0F || c == 0x200D || c >= 0x2B00 && c <= 0x2BFF)).forEach(o::appendCodePoint);
    String r = o.toString().trim().replaceAll(" {2,}", " ");
    return r.isEmpty() ? t : r;
  }

  /** An icon whose box is size dp wide, centred on cy. */
  private void icon(Canvas c, String name, float x, float cy, float size) { Icons.draw(c, name, x, cy - size * d / 2, size * d / 24, 1.3f * d, INK, TINT, paper); }
  private static String iconOf(Habit h) { String i = Icons.forName(h.name); return i.isEmpty() ? h.group.equals("Takviyeler") ? "kapsul" : "tik" : i; }
  private static String shortName(Habit h) { String n = Briefing.record(h.name); return h.time.isEmpty() || n.endsWith(h.time) ? n : n + " · " + h.time; }   // without the dose

  private void habitFlow(List<Item> flow) {
    if (habits.isEmpty()) return;
    Map<String, List<Habit>> groups = new LinkedHashMap<>();
    for (Habit h : habits) groups.computeIfAbsent(h.group, k -> new ArrayList<>()).add(h);
    for (List<Habit> g : groups.values()) {                 // Monday to Sunday, a page per group
      float h1 = rowHeight(g.size(), 90 * d, 58 * d, 52 * d); boolean tight = h1 * g.size() + 90 * d > bottom() - top() + 1;   // all on one page: first lower rows, then no note
      if (tight) h1 = rowHeight(g.size(), 50 * d, 58 * d, 44 * d);
      add(flow, null, null, WEEK, 50 * d);
      for (Habit h : g) add(flow, null, null, HABIT, h1).habit = h;
      if (!tight) add(flow, null, null, NOTE, 40 * d).head = "Günün yuvarlağına dokununca işaretlenir. Kaynak: Dashboard kayıtları.";
      add(flow, null, null, BREAK, 0);
    }
  }

  private final TextPaint s14 = new TextPaint(Paint.ANTI_ALIAS_FLAG);
  private TextPaint small() { s14.set(sans); s14.setTextSize(14 * d); return s14; }

  /** Three lists, a page each: to read, to listen to, to watch. */
  private void mediaFlow(List<Item> flow) {
    for (String name : LISTS) {
      if (!flow.isEmpty()) add(flow, null, null, BREAK, 0);
      int from = flow.size(); List<Book> l = new ArrayList<>(); for (Book k : books) if (k.shelf.equals(name) && l.size() < 10) l.add(k);
      if (name.equals(HEAR)) { if (b != null) listenFlow(flow); }
      else for (Book k : l) { Item it = add(flow, null, null, MEDIA, rowHeight(l.size(), 0, 69 * d, 60 * d)); it.book = k; it.text = wrap(k.title, sans, getWidth() - 2 * m() - 88 * d); }
      if (flow.size() == from) add(flow, null, null, NOTE, 40 * d).show = "Bu listede bekleyen bir şey yok.";
      flow.get(from).head = name;
    }
  }
  private int pageOf(String list) { for (int i = 0; i < pages.size(); i++) if (list.equals(pages.get(i).get(0).head)) return i; return 0; }

  private void listenFlow(List<Item> flow) {
    for (Briefing.Section s : b.sections) if (s.name.equals("Dinlenecekler")) for (Briefing.Row r : s.rows) {
      Item it = add(flow, s, r, EPISODE, rowHeight(s.rows.size(), 0, 69 * d, 60 * d));
      int c = r.text.indexOf(": ");                       // "Show: Episode"
      it.show = c > 0 ? r.text.substring(0, c) : "";
      it.text = wrap(c > 0 ? r.text.substring(c + 2) : r.text, sans, getWidth() - 2 * m() - 102 * d);
    }
  }

  private void bookFlow(List<Item> flow) {
    Map<String, List<Book>> shelves = new LinkedHashMap<>();
    for (Book k : books) if (!k.listed()) shelves.computeIfAbsent(k.shelf, x -> new ArrayList<>()).add(k);
    List<Book> reading = shelves.remove("Okunuyor"), done = shelves.remove(DONE);
    if (reading != null || done != null) {                   // the books come first, newsletters start on their own page
      if (reading != null) { head(flow, "Okunuyor", reading.size()); stand(flow, reading, new int[][] {{'f', 1}, {'p', 2}, {'u', 2}}); for (Book k : reading) add(flow, null, null, PLACE, 50 * d).book = k; }
      head(flow, DONE, done == null ? 0 : done.size());
      if (done != null) stand(flow, done, new int[][] {{'u', 3}, {'f', 1}, {'u', 2}, {'p', 4}, {'u', 4}, {'f', 1}});
      else { add(flow, null, null, BOOKS, 122 * d).parts = new ArrayList<>(); add(flow, null, null, NOTE, 40 * d).show = "Bu yıl bitirdiğin ilk kitap buraya dizilecek."; }
      if (!shelves.isEmpty()) add(flow, null, null, BREAK, 0);
    }
    float room = getWidth() - 2 * m();
    for (Map.Entry<String, List<Book>> e : shelves.entrySet()) {
      boolean l = e.getValue().get(0).letter(); head(flow, e.getKey(), e.getValue().size());
      List<Book> row = null; float used = 0;
      for (Book k : e.getValue()) {
        float w = width(k) + gap(k);
        if (row == null || used + w > room + gap(k)) { row = new ArrayList<>(); used = 0; add(flow, null, null, SHELF, k.shelf.equals("Bültenler") ? 254 * d : l ? 194 * d : 148 * d).row = row; }
        row.add(k); used += w;
      }
    }
  }
  private float width(Book k) { return (k.shelf.equals("Bültenler") ? 38 : k.letter() ? 62 : k.w * .6f) * d; }
  private float gap(Book k) { return (k.shelf.equals("Bültenler") ? 9 : k.letter() ? 10 : 1.5f) * d; }
  private void head(List<Item> flow, String name, int n) { Item h = add(flow, null, null, HEAD, 36 * d); h.head = name; h.show = String.valueOf(n); }

  /** Books stand, lie and face the front in turn, as on the library page. */
  private void stand(List<Item> flow, List<Book> l, int[][] rhythm) {
    float room = getWidth() - 2 * m(), x = 0, wide = 8 * d; List<Part> row = null; char last = 'u'; boolean few = rhythm[0][0] == 'f';
    for (int i = 0, r = 0; i < l.size(); r++) {
      char way = (char) rhythm[r % rhythm.length][0]; int n = Math.min(rhythm[r % rhythm.length][1], l.size() - i);
      if (way == 'f' && l.get(i).cover.isEmpty() || way == 'p' && n < 3 && !few) way = 'u';
      for (int j = 0; j < (way == 'u' ? n : 1); j++) {
        Book k = l.get(i + j); float h = Math.max(200, Math.min(256, k.h)) * .56f * d, w = way == 'u' ? Math.max(24, k.w * .7f) * d : way == 'f' ? h * .62f : 128 * d;
        float from = row == null || x == 0 ? 0 : x + (way == 'u' && last == 'u' ? 1.5f * d : wide);
        if (way == 'p' && few) w = Math.max(w, Math.min(room - from, 236 * d));
        if (way == 'p' && from + w > room && room - from >= 92 * d) w = room - from;
        if (row == null || from + w > room) { row = new ArrayList<>(); add(flow, null, null, BOOKS, 180 * d).parts = row; from = 0; }
        if (way == 'u') row.add(new Part(k, way, from, 0, w, h)); else if (way == 'f') row.add(new Part(k, way, from, 0, w, h * .93f));
        else { float up = 0; for (int q = n - 1; q >= 0; q--) { Book b = l.get(i + q); float t = Math.max(24, Math.min(31, b.w * .6f)) * d, bw = w * (86 + hash(b.title) % 15) / 100; row.add(new Part(b, way, from, up, bw, t)); up += t; } }
        x = from + w; last = way;
      }
      i += n;
    }
  }

  private void linkFlow(List<Item> flow) {
    String group = null; Item open = null;
    for (String[] l : links) {
      if (!l[0].equals(group)) { group = l[0]; add(flow, null, null, HEAD, 36 * d).head = group; open = null; }
      Link k = new Link(l[1], l[2], l[3], l.length > 4 ? l[4] : "");
      if (open == null) { open = add(flow, null, null, LINKS, 53 * d); open.a = k; } else { open.b = k; open = null; }
    }
  }

  private void dayFlow(List<Item> flow) {
    for (Briefing.Section s : b.sections) {
      if (s.rows.isEmpty() && s.measures.isEmpty() || s.name.equals("Dinlenecekler") || s.daily()) continue;   // podcasts, habits and supplements have their own tabs
      add(flow, s, null, HEAD, 36 * d);
      int numbers = 0, bars = 0;
      for (Briefing.Measure x : s.measures) if (x.value < 0 || apart(x)) continue; else if (x.goal > 0) bars++; else numbers++;   // no data, no row
      boolean cups = s.name.equals("Beslenme"); Briefing.Measure debt = null; for (Briefing.Measure x : s.measures) if (x.label.equals("Borç") && x.value >= 0) debt = x;
      if (s.rows.isEmpty() && bars + numbers == 0 && !cups && debt == null) { flow.remove(flow.size() - 1); continue; }
      if (bars > 0) add(flow, s, null, BARS, bars * 28 * d + 6 * d);
      if (numbers > 0) add(flow, s, null, NUMBERS, (numbers + perRow(numbers) - 1) / perRow(numbers) * 58 * d + 4 * d);
      if (cups) add(flow, s, null, DRINKS, 146 * d);
      if (debt != null) add(flow, s, null, DEBT, 72 * d).debt = debt;
      if (bars + numbers > 0 || debt != null) add(flow, s, null, NOTE, 26 * d).head = "Kaynak: brifing, " + new java.text.SimpleDateFormat("d MMM", TR).format(date.getTime());
      for (Briefing.Row r : s.rows) {
        Item it = add(flow, s, r, ROW, 0);
        float x = textLeft(s, r);
        it.text = wrap(clean(r.text), sans, getWidth() - m() - x - (s.name.equals("Takviyeler") ? 62 * d : 0));
        it.h = Math.max(44 * d, it.text.getHeight() + 14 * d);
      }
    }
  }

  /** Rows of this height, or a little lower when that keeps the last ones off a page of their own. */
  private float rowHeight(int n, float taken, float full, float least) { float h = (bottom() - top() - taken) / Math.max(1, n); return h < full && h >= least ? h : full; }

  private void paginate(List<Item> flow) {
    float room = bottom() - top(), y = 0; List<Item> cur = new ArrayList<>();
    for (int i = 0; i < flow.size(); i++) {
      Item it = flow.get(i);
      if (it.kind == BREAK) { if (!cur.isEmpty()) pages.add(cur); cur = new ArrayList<>(); y = 0; continue; }
      float need = it.h;
      if (it.kind == HEAD) {                 // start a section here only if all of it or its first three blocks fit
        for (int k = i + 1, n = 0; k < flow.size() && flow.get(k).kind != HEAD && flow.get(k).kind != DRINKS && n < 3; k++, n++) { need += flow.get(k).h; if (flow.get(k).kind == BOOKS && !flow.get(k).parts.isEmpty()) break; }   // one full shelf is enough
      }
      if (!cur.isEmpty() && y + need > room) {
        pages.add(cur); cur = new ArrayList<>(); y = 0;
        if (it.kind != HEAD && it.s != null && it.kind != EPISODE && it.kind != NOTE) { Item h = add(cur, it.s, null, HEAD, 36 * d); y = h.h; }   // repeat the heading
      }
      cur.add(it); y += it.h;
    }
    if (!cur.isEmpty()) pages.add(cur);
    page = Math.max(0, Math.min(page, pages.size() - 1));
  }

  private Item add(List<Item> l, Briefing.Section s, Briefing.Row r, int kind, float h) {
    Item i = new Item(); i.s = s; i.r = r; i.kind = kind; i.h = h; l.add(i); return i;
  }
  private float textLeft(Briefing.Section s, Briefing.Row own) {
    if (own.time.isEmpty()) return m() + 34 * d;
    float w = 0; for (Briefing.Row r : s.rows) w = Math.max(w, r.time.isEmpty() ? 0 : serifAt(16).measureText(r.time) + 14 * d);
    return m() + 34 * d + w;
  }
  private TextPaint serifAt(float dp) { serif.setTextSize(dp * d); return serif; }

  @Override protected void onDraw(Canvas c) {
    hitBoxes.clear(); hitItems.clear();
    float w = getWidth(), m = m();
    if (open == null && !receipt) right(c, status, w - m, 24 * d, caps);
    if (receipt) { receipt(c, w, m); tabs(c); return; }
    if (reader != null) { reader.draw(c, w, m); return; }
    if (open != null) { item(c, w, m); tabs(c); return; }
    if (tab > 0) { listHeader(c, w, m); body(c, w, m); return; }
    String num = String.valueOf(date.get(Calendar.DAY_OF_MONTH));
    c.drawText(num, m - 2 * d, 80 * d, serifAt(58));
    float x = m + serif.measureText(num) + 10 * d;
    c.drawText(new java.text.SimpleDateFormat("EEEE", TR).format(date.getTime()), x, 58 * d, serifAt(25));
    c.drawText(new java.text.SimpleDateFormat("MMMM", TR).format(date.getTime()), x, 79 * d, bold);
    if (b == null) { rule(c, 94 * d, 2); body(c, w, m); return; }
    int[] n = b.counts();
    right(c, n[0] + "/" + n[1], w - m, 58 * d, serifAt(25));
    right(c, "TAMAM", w - m, 78 * d, caps);
    if (b.hasWeather) icon(c, weatherIcon(b.weather), w - m - 118 * d, 63 * d, 44);
    rule(c, 94 * d, 2);
    sans.setTextSize(13.5f * d);
    c.drawText(fit(b.sub, sans, w - 2 * m), m, 112 * d, sans);
    if (b.hasWeather) c.drawText(weather(b.weather) + "  " + b.low + "° / " + b.high + "°", m, 130 * d, sans);
    sans.setTextSize(16 * d);

    body(c, w, m);
  }

  private void listHeader(Canvas c, float w, float m) {
    serifAt(38).setLetterSpacing(-.01f); String title = TITLES[tab]; 
    if (tab == 1 && !pages.isEmpty()) for (Item it : pages.get(page)) { if (it.habit != null) title = it.habit.group; }
    c.drawText(title, m, 74 * d, serif);
    Icons.draw(c, "s" + (tab == 1 ? title.equals("Takviyeler") ? 2 : 1 : tab + 1), w - m - 120 * .86f * d, (93 - 66 * .86f) * d, .86f * d, 1.3f * d, INK, TINT, paper); serif.setLetterSpacing(0);
    rule(c, 94 * d, 2);
    String note = tab == 1 ? "‹   " + span() + (thisWeek() ? "" : "   ›") : tab == 2 ? "" : tab == 3 ? "Haftanın fişi  ›" : "Sayfalar canlı Dashboard'u açar, internet ister.";
    if (tab == 3) { icon(c, "fis", m, 116 * d, 26); m += 34 * d; }
    if (tab == 2 && !pages.isEmpty()) {
      int on = 0; for (int i = 0; i < 3; i++) if (pageOf(LISTS[i]) <= page) on = i;
      for (int i = 0; i < 3; i++) { TextPaint p = small(); if (i == on) p.setTypeface(bold.getTypeface()); else p.setColor(MUTED); float x = listLeft(i); c.drawText(LISTS[i], x, 117 * d, p); if (i == on) { fill.setColor(LILA); c.drawRect(x, 124 * d, x + p.measureText(LISTS[i]), 127 * d, fill); } p.setTypeface(sans.getTypeface()); }
    }
    sans.setTextSize(13.5f * d); c.drawText(note, m, (tab == 1 || tab == 3 ? 123 : 121) * d, tab == 1 || tab == 3 ? serifAt(18) : sans); sans.setTextSize(16 * d);
  }

  private float listLeft(int i) { return m() + i * (getWidth() - 2 * m()) * .37f; }

  private void body(Canvas c, float w, float m) {
    float y = top();
    if (pages.isEmpty()) c.drawText("Burada henüz bir şey yok.", m, y + 30 * d, sans);
    else for (Item it : pages.get(page)) {
      if (it.kind == HEAD) {
        rule(c, y + 5 * d, 1);
        String ic = SECTION_ICONS.get(it.s == null ? it.head : it.s.name); float hx = m;
        if (ic != null) { icon(c, ic, m - d, y + 21 * d, 20); hx = m + 26 * d; }
        c.drawText(it.head != null ? it.head.toUpperCase(TR) + (it.show != null ? "  ·  " + it.show : "") : it.s.name.toUpperCase(TR) + (it.s.daily() ? "  ·  " + it.s.done() + "/" + it.s.rows.size() : ""), hx, y + 25 * d, caps);
      } else if (it.kind == ROW) row(c, it, y);
      else if (it.kind == DRINKS) drinks(c, it, y);
      else if (it.kind == DEBT) debt(c, it, y);
      else if (it.kind == NOTE && it.show != null) { TextPaint p = small(); p.setColor(MUTED); c.drawText(it.show, m, y + 24 * d, p); }
      else if (it.kind == NOTE) note(c, it.head, y);
      else if (it.kind == MEDIA) media(c, it, y);
      else if (it.kind == WEEK) week(c, it, y);
      else if (it.kind == HABIT) habit(c, it, y);
      else if (it.kind == EPISODE) episode(c, it, y);
      else if (it.kind == SHELF) shelf(c, it, y);
      else if (it.kind == BOOKS) books(c, it, y);
      else if (it.kind == PLACE) place(c, it, y);
      else if (it.kind == LINKS) links(c, it, y);
      else if (it.kind == BARS) bars(c, it.s, y);
      else numbers(c, it.s, y);
      y += it.h;
    }
    if (pages.size() > 1 && tab != 2) right(c, "‹  " + (page + 1) + " / " + pages.size() + "  ›", w - m, 123 * d, serifAt(18));
    tabs(c);
  }

  private void tabs(Canvas c) {
    float f = getHeight() - 12 * d;
    rule(c, getHeight() - 58 * d, 1);
    for (int i = 0; i < TABS.length; i++) {
      float x = tabLeft(i);
      if (i == tab) { fill.setColor(LILA); c.drawRect(x, getHeight() - 58 * d, x + caps.measureText(TABS[i]), getHeight() - 54 * d, fill); }
      caps.setColor(i == tab ? INK : MUTED); c.drawText(TABS[i], x, f, caps); caps.setColor(INK);
      Icons.draw(c, TAB_ICONS[i], x + caps.measureText(TABS[i]) / 2 - 12 * d, getHeight() - 51 * d, d, 1.3f * d, i == tab ? INK : MUTED, i == tab ? TINT : paper, paper);
    }
  }

  private float tabLeft(int i) {
    float sum = 0, before = 0;
    for (int k = 0; k < TABS.length; k++) { float t = caps.measureText(TABS[k]); sum += t; if (k < i) before += t; }
    return m() + before + i * (getWidth() - 2 * m() - sum) / (TABS.length - 1);
  }
  private int tabAt(float x) {
    for (int i = 0; i < TABS.length - 1; i++) if (x < (tabLeft(i) + caps.measureText(TABS[i]) + tabLeft(i + 1)) / 2) return i;
    return TABS.length - 1;
  }

  /* habits */

  static String key(Calendar c) { return String.format(Locale.ROOT, "%tF", c); }
  private Calendar monday() { Calendar c = (Calendar) week.clone(); c.add(Calendar.DATE, -((c.get(Calendar.DAY_OF_WEEK) + 5) % 7)); return c; }
  private String span() {
    Calendar a = monday(), z = (Calendar) a.clone(); z.add(Calendar.DATE, 6); java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("d MMM", TR);
    return (a.get(Calendar.MONTH) == z.get(Calendar.MONTH) ? a.get(Calendar.DAY_OF_MONTH) + "-" : f.format(a.getTime()) + " - ") + f.format(z.getTime());
  }
  private boolean thisWeek() { return key(week).equals(key(today)); }
  private static int weekday(Calendar c) { return (c.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1; }
  private float column(float i) { return m() + i * (getWidth() - 2 * m()) / 7; }   // left edge of a weekday column, Monday first
  private static boolean asked(Habit h, Calendar c) { return h.weekday == 0 || h.weekday == weekday(c); }

  private void week(Canvas c, Item it, float y) {
    Calendar day = monday(); String[] names = {"PZT", "SAL", "ÇAR", "PER", "CUM", "CMT", "PAZ"};
    for (int i = 0; i < 7; i++, day.add(Calendar.DATE, 1)) {
      boolean now = key(day).equals(key(today)), later = key(day).compareTo(key(today)) > 0;
      float cx = column(i + .5f); String n = String.valueOf(day.get(Calendar.DAY_OF_MONTH));
      caps.setColor(now ? INK : MUTED); c.drawText(names[i], cx - caps.measureText(names[i]) / 2, y + 16 * d, caps); caps.setColor(INK);
      serifAt(21).setColor(later ? MUTED : INK); c.drawText(n, cx - serif.measureText(n) / 2, y + 38 * d, serif); serif.setColor(INK);
      if (now) { fill.setColor(LILA); c.drawRect(cx - 14 * d, y + 45 * d, cx + 14 * d, y + 49 * d, fill); }
    }
    c.drawLine(m(), y + it.h - 1, getWidth() - m(), y + it.h - 1, line);
  }

  private void habit(Canvas c, Item it, float y) {
    float cy = y + it.h - 17 * d; Habit h = it.habit; Calendar day = monday(); int n = 0;
    if (!h.group.equals("Takviyeler") || !Icons.pills(c, h.name, 1, m() + 22 * d, y + 14 * d, 32 * d, 1.2f * d, INK)) icon(c, iconOf(h), m(), y + 14 * d, 21);
    c.drawText(fit(shortName(h), sans, getWidth() - 2 * m() - 75 * d), m() + 28 * d, y + 20 * d, sans);
    for (int i = 0; i < 7; i++, day.add(Calendar.DATE, 1)) {
      boolean done = h.done.contains(key(day)); if (done) n++;
      float cx = column(i + .5f);
      if (!asked(h, day)) continue;
      if (key(day).compareTo(key(today)) > 0) { fill.setColor(LINE); c.drawCircle(cx, cy, 2.5f * d, fill); }   // still to come
      else circle(c, cx, cy, done, false);
    }
    right(c, n + "/" + h.goal, getWidth() - m(), y + 20 * d, serifAt(17));
    c.drawLine(m(), y + it.h - d / 2, getWidth() - m(), y + it.h - d / 2, hair);
    hit(it, y);
  }

  private void note(Canvas c, String t, float y) {
    TextPaint p = small(); p.setTextSize(12 * d); p.setColor(MUTED);
    StaticLayout l = wrap(t, p, getWidth() - 2 * m()); c.save(); c.translate(m(), y + 5 * d); l.draw(c); c.restore();
  }

  private void hit(Item it, float y) { hitBoxes.add(new RectF(0, y, getWidth(), y + it.h)); hitItems.add(it); }

  private void episode(Canvas c, Item it, float y) {
    float m = m(), s = 56 * d, cy = y + it.h / 2, x = m + s + 14 * d;
    RectF box = new RectF(m, cy - s / 2, m + s, cy + s / 2);
    Bitmap b = art.cover(it.show);
    if (b != null) c.drawBitmap(b, null, box, new Paint(Paint.FILTER_BITMAP_FLAG));
    else {                                                // no cover found: the show's initial
      fill.setColor(SAND); c.drawRect(box, fill);
      String n = it.show.isEmpty() ? "♪" : it.show.substring(0, 1).toUpperCase(TR); serifAt(26);
      c.drawText(n, box.centerX() - serif.measureText(n) / 2, cy + 9 * d, serif);
    }
    c.drawRect(box, line);
    float top = cy - (it.text.getHeight() + 15 * d) / 2;
    sans.setTextSize(12.5f * d); sans.setColor(MUTED); c.drawText(fit(it.show, sans, getWidth() - m - 34 * d - x), x, top + 11 * d, sans); sans.setColor(INK); sans.setTextSize(16 * d);
    boolean done = it.r.done(), off = it.r.cancelled();
    sans.setStrikeThruText(done || off); if (done || off) sans.setColor(MUTED); c.save(); c.translate(x, top + 15 * d); it.text.draw(c); c.restore(); sans.setStrikeThruText(false); sans.setColor(INK);
    circle(c, getWidth() - m - 11 * d, cy, done, off);
    c.drawLine(m, y + it.h - d / 2, getWidth() - m, y + it.h - d / 2, hair);
    hit(it, y);
  }

  /* the shelf */

  private void shelf(Canvas c, Item it, float y) {
    boolean letters = it.row.get(0).letter(); float base = y + it.h - (letters ? 27 : 9) * d, x = m();
    for (Book k : it.row) {
      float w = width(k), h = k.shelf.equals("Bültenler") ? 190 * d : letters ? 140 * d : Math.min(118 * d, k.h * .46f * d);
      RectF box = new RectF(x, base - h, x + w, base);
      if (k.shelf.equals("Bültenler")) file(c, k, box); else if (letters && !k.shelf.equals(OWN)) binder(c, k, box); else spine(c, k, box);
      if (letters) {
        String t = k.percent >= 100 ? "bitti" : k.percent > 0 ? "%" + k.percent : "yeni"; TextPaint p = small(); p.setTextSize(12.5f * d); if (k.percent == 0) p.setColor(MUTED);
        c.drawText(t, box.centerX() - p.measureText(t) / 2, base + 21 * d, p);
      }
      hitBoxes.add(new RectF(x - gap(k) / 2, box.top, x + w + gap(k) / 2, base + 18 * d)); Item own = new Item(); own.kind = SHELF; own.book = k; hitItems.add(own);
      x += w + gap(k);
    }
    board(c, base); lights(c, y + 5 * d);
  }
  /** Fairy lights along a shelf: a thin wire in three slack bows with small warm bulbs. */
  private void lights(Canvas c, float y) {
    float l = m() - 6 * d, bow = (getWidth() - 2 * l) / 3, sag = 13 * d; Path wire = new Path(); wire.moveTo(l, y);
    for (int i = 0; i < 3; i++) wire.quadTo(l + bow * (i + .5f), y + 2 * sag, l + bow * (i + 1), y);
    c.drawPath(wire, line);
    for (int i = 0; i < 3; i++) for (int j = 0; j < 5; j++) {
      float t = (j + .5f) / 5, x = l + bow * (i + t), at = y + 4 * sag * t * (1 - t);
      fill.setColor(INK); c.drawRect(x - 1.6f * d, at, x + 1.6f * d, at + 3 * d, fill);
      RectF b = new RectF(x - 3.2f * d, at + 2.6f * d, x + 3.2f * d, at + 11 * d); fill.setColor(GLOW); c.drawOval(b, fill); c.drawOval(b, line);
    }
    for (int i = 0; i < 4; i++) { fill.setColor(INK); c.drawCircle(l + bow * i, y, 1.8f * d, fill); }
  }
  private void board(Canvas c, float base) {
    fill.setColor(SAND); RectF board = new RectF(m() - 6 * d, base, getWidth() - m() + 6 * d, base + 6 * d); c.drawRect(board, fill); c.drawRect(board, line);
  }

  private void books(Canvas c, Item it, float y) {
    float base = y + it.h - 9 * d, end = 0, top = 0; boolean pile = false;
    for (Part q : it.parts) {
      RectF o = new RectF(m() + q.x, base - q.up - q.h, m() + q.x + q.w, base - q.up);
      if (q.way == 'f') cover(c, q.k, o); else if (q.way == 'u') spine(c, q.k, o); else flat(c, q.k, o);
      hitBoxes.add(new RectF(o)); Item own = new Item(); own.kind = SHELF; own.book = q.k; hitItems.add(own);
      end = Math.max(end, q.x + q.w); pile = q.way == 'p'; top = pile ? q.up + q.h : 0;
    }
    if (pile && top < 80 * d) Icons.draw(c, "gozluk", m() + end - 92 * d, base - top - 27 * d, d, 1.3f * d, INK, TINT, paper);   // reading glasses on a low pile
    else if (getWidth() - 2 * m() - end > 74 * d) Icons.draw(c, "lamba", m() + end + 6 * d, base - 84 * d, d, 1.3f * d, INK, TINT, paper);   // a reading lamp where the row ends early
    board(c, base); lights(c, y + 5 * d);
  }
  /** Where the reader is in one book: its name, the place, and the bar. */
  private void place(Canvas c, Item it, float y) {
    Book k = it.book; float m = m(), r = getWidth() - m, t = y + 24 * d; TextPaint p = small(); p.setColor(INK); String at = k.total > 0 ? k.place() + "  ·  %" + k.percent : k.at() > 0 ? k.place() : "Kaldığın yeri yaz  ›";
    right(c, at, r, t, p); serifAt(17); c.drawText(fit(k.title, serif, r - m - p.measureText(at) - 14 * d), m, t, serif);
    bar(c, k, m, y + 34 * d, r - m);
    hitBoxes.add(new RectF(0, y, getWidth(), y + it.h)); Item own = new Item(); own.kind = SHELF; own.book = k; hitItems.add(own);
  }
  private void flat(Canvas c, Book k, RectF o) {
    fill.setColor(tone(k)); c.drawRect(o, fill); fill.setColor(k.ink);
    c.drawRect(o.left + 6 * d, o.top, o.left + 7.3f * d, o.bottom, fill); c.drawRect(o.right - 7.3f * d, o.top, o.right - 6 * d, o.bottom, fill); c.drawRect(o, line);
    TextPaint p = new TextPaint(bold); p.setTextSize(11.5f * d); p.setColor(k.ink); c.drawText(fit(k.title, p, o.width() - 24 * d), o.left + 12 * d, o.centerY() + 4 * d, p);
  }
  /** A book from the lists has no spine colour of its own; it takes the one its cover has on average. */
  private int tone(Book k) {
    Bitmap b = k.color != SAND || k.cover.isEmpty() ? null : art.cover(k.cover); if (b == null) return k.color;
    long R = 0, G = 0, B = 0; for (int i = 0; i < 64; i++) { int q = b.getPixel((i % 8 * 2 + 1) * b.getWidth() / 16, (i / 8 * 2 + 1) * b.getHeight() / 16); R += Color.red(q); G += Color.green(q); B += Color.blue(q); }
    k.color = Color.rgb((int) R / 64, (int) G / 64, (int) B / 64); k.ink = .299 * R + .587 * G + .114 * B > 64 * 140 ? INK : 0xFFFBF6EE; return k.color;
  }

  private StaticLayout lines(String t, TextPaint p, float w, int max) {
    return StaticLayout.Builder.obtain(t, 0, t.length(), p, (int) Math.max(1, w)).setMaxLines(max).setEllipsize(TextUtils.TruncateAt.END).setLineSpacing(0, 1.04f).build();
  }
  private static int hash(String t) { return t.hashCode() & 0x7fffffff; }

  /** A newsletter on the shelf: a thin file seen from its edge, the title running up it and the date at the foot. */
  private void file(Canvas c, Book k, RectF o) {
    float tab = 9 * d, foot = o.bottom - 36 * d; int ground = k.percent > 0 ? TINT : hash(k.title) % 2 == 0 ? SAND : paper;
    Path e = new Path(); e.moveTo(o.left, o.bottom); e.lineTo(o.left, o.top); e.lineTo(o.left + 5 * d, o.top - tab); e.lineTo(o.centerX() + 3 * d, o.top - tab); e.lineTo(o.centerX() + 8 * d, o.top); e.lineTo(o.right, o.top); e.lineTo(o.right, o.bottom); e.close();
    fill.setColor(ground); c.drawPath(e, fill); c.drawPath(e, line);
    c.drawLine(o.left, o.top + 6 * d, o.right, o.top + 6 * d, line); c.drawLine(o.left, foot, o.right, foot, line);
    TextPaint p = new TextPaint(bold); p.setTextSize(12 * d); StaticLayout t = lines(k.title, p, foot - o.top - 18 * d, 2);
    c.save(); c.translate(o.centerX() - t.getHeight() / 2f, foot - 6 * d); c.rotate(-90); t.draw(c); c.restore();
    String[] dm = k.date.split(" "); TextPaint n = new TextPaint(serif), q = new TextPaint(sans); n.setTextSize(16 * d); q.setTextSize(11 * d); String mo = dm.length > 1 ? dm[1].substring(0, Math.min(3, dm[1].length())) : "";
    middle(c, dm[0], o.centerX(), foot + 17 * d, n); middle(c, mo, o.centerX(), foot + 30 * d, q);
  }

  /** The same file seen from the front, once it is off the shelf. */
  private void letter(Canvas c, Book k, RectF o) {
    boolean tint = hash(k.title) % 3 != 1; float u = o.width() / 114, in = 9 * u;
    fill.setColor(paper); c.drawRect(o, fill);
    fill.setColor(tint ? TINT : SAND); c.drawRect(o.left, o.bottom - 36 * u, o.right, o.bottom, fill);
    TextPaint p = new TextPaint(bold); p.setTextSize(10 * u);
    c.drawText(fit(k.from, p, o.width() - 2 * in - (k.percent > 0 ? 16 * u : 0)), o.left + in, o.top + 16 * u, p);
    c.drawLine(o.left + in, o.top + 22 * u, o.right - in, o.top + 22 * u, line);
    TextPaint t = new TextPaint(serif); t.setTextSize(14 * u); StaticLayout l = lines(k.title, t, o.width() - 2 * in, 4);
    c.save(); c.translate(o.left + in, o.top + 26 * u); l.draw(c); c.restore();
    Icons.draw(c, new String[] {"ampul", "gazete", "kalem", "fincan"}[hash(k.title) % 4], o.left + in - 2 * u, o.bottom - 30 * u, u, 1.3f * u, INK, paper, paper);
    p.setTextSize(11 * u); right(c, k.date, o.right - in, o.bottom - 14 * u, p);
    c.drawRect(o, line);
    if (k.percent > 0) {                                     // a bookmark where the reading stopped
      Path r = new Path(); float a = o.right - 22 * u, z = o.right - 10 * u; r.moveTo(a, o.top - 5 * u); r.lineTo(z, o.top - 5 * u); r.lineTo(z, o.top + 21 * u); r.lineTo((a + z) / 2, o.top + 15 * u); r.lineTo(a, o.top + 21 * u); r.close();
      fill.setColor(LILA); c.drawPath(r, fill);
    }
  }

  private void binder(Canvas c, Book k, RectF o) {
    float u = o.width() / 62; fill.setColor(TINT); c.drawRect(o, fill); c.drawRect(o, line);
    String[] dm = k.date.split(" "); RectF l = new RectF(o.left + 9 * u, o.top + 11 * u, o.right - 9 * u, o.top + 58 * u); fill.setColor(paper); c.drawRect(l, fill); c.drawRect(l, line);
    TextPaint n = new TextPaint(serif), p = new TextPaint(sans); n.setTextSize(21 * u); p.setTextSize(11.5f * u); String mo = dm.length > 1 ? dm[1] : "";
    c.drawText(dm[0], o.centerX() - n.measureText(dm[0]) / 2, l.top + 23 * u, n); c.drawText(mo, o.centerX() - p.measureText(mo) / 2, l.top + 39 * u, p);
    p.setTypeface(bold.getTypeface()); p.setTextSize(10 * u); String t = k.title.replace("Alan Taraması · ", "");
    t = fit(t, p, o.width() - 4 * u); c.drawText(t, o.centerX() - p.measureText(t) / 2, o.top + 79 * u, p);
    fill.setColor(paper); c.drawCircle(o.centerX(), o.bottom - 24 * u, 10 * u, fill); c.drawCircle(o.centerX(), o.bottom - 24 * u, 10 * u, line);
  }

  private void spine(Canvas c, Book k, RectF o) {
    fill.setColor(tone(k)); c.drawRect(o, fill);
    fill.setColor(k.ink); c.drawRect(o.left, o.top + 6 * d, o.right, o.top + 7.3f * d, fill); c.drawRect(o.left, o.bottom - 7.3f * d, o.right, o.bottom - 6 * d, fill);
    c.drawRect(o, line);
    TextPaint p = new TextPaint(bold); p.setTextSize(11.5f * d); p.setColor(k.ink); String t = fit(k.title, p, o.height() - 24 * d);
    c.save(); c.rotate(-90, o.centerX(), o.centerY()); c.drawText(t, o.centerX() - p.measureText(t) / 2, o.centerY() + 4 * d, p); c.restore();
  }

  private void cover(Canvas c, Book k, RectF o) {
    Bitmap b = k.cover.isEmpty() ? null : art.cover(k.cover);
    if (b != null) c.drawBitmap(b, null, o, new Paint(Paint.FILTER_BITMAP_FLAG));
    else {
      fill.setColor(k.color); c.drawRect(o, fill); float u = o.width() / 84; TextPaint t = new TextPaint(serif); t.setColor(k.ink); t.setTextSize(14 * u);
      c.save(); c.translate(o.left + 8 * u, o.top + 14 * u); lines(k.title, t, o.width() - 16 * u, 5).draw(c); c.restore();
    }
    c.drawRect(o, line);
  }

  private float readY() { return (open != null && !open.letter() ? 490 : 500) * d; }
  private void bar(Canvas c, Book k, float x, float y, float w) { fill.setColor(LINE); c.drawRect(x, y, x + w, y + 6 * d, fill); fill.setColor(LILA); c.drawRect(x, y, x + w * (k.percent >= 100 ? 1 : k.total > 0 ? Math.min(1, (float) k.at() / k.total) : 0), y + 6 * d, fill); }

  /** A book or a film of the lists: its cover, who or where, and when. */
  private void media(Canvas c, Item it, float y) {
    Book k = it.book; float m = m(), h = it.h - 7 * d, w = h * .66f, cy = y + it.h / 2, x = m + 40 * d + 12 * d; RectF o = new RectF(m + (40 * d - w) / 2, cy - h / 2, m + (40 * d + w) / 2, cy + h / 2); boolean done = k.percent >= 100;
    Bitmap b = k.cover.isEmpty() ? null : art.cover(k.cover); if (b != null) c.drawBitmap(b, null, o, new Paint(Paint.FILTER_BITMAP_FLAG)); else { fill.setColor(SAND); c.drawRect(o, fill); String n = k.title.substring(0, 1).toUpperCase(TR); serifAt(22); c.drawText(n, o.centerX() - serif.measureText(n) / 2, cy + 8 * d, serif); }
    c.drawRect(o, line); float top = cy - (it.text.getHeight() + 15 * d) / 2;
    sans.setTextSize(12.5f * d); sans.setColor(MUTED); c.drawText(fit(k.from + (k.more.isEmpty() ? "" : "  ·  " + k.more) + (k.date.isEmpty() ? "" : "  ·  " + k.date), sans, getWidth() - m - 30 * d - x), x, top + 11 * d, sans); sans.setColor(done ? MUTED : INK); sans.setTextSize(16 * d);
    sans.setStrikeThruText(done); c.save(); c.translate(x, top + 15 * d); it.text.draw(c); c.restore(); sans.setStrikeThruText(false); sans.setColor(INK);
    circle(c, getWidth() - m - 11 * d, cy, done, false); c.drawLine(m, y + it.h - d / 2, getWidth() - m, y + it.h - d / 2, hair); hit(it, y);
  }

  private String day;   // the day whose place is being written; today unless another was tapped
  private String day() { return day == null ? key(today) : day; }

  /** A book: where the reader is, what each day of the week added, and the way to its handwritten notes. */
  private void book(Canvas c, float w, float m) {
    Book k = open; c.drawText("‹  " + TABS[tab], m, 30 * d, caps); right(c, k.shelf.toUpperCase(TR), w - m, 30 * d, caps); rule(c, 44 * d, 2);
    cover(c, k, new RectF(m, 58 * d, m + 88 * d, 192 * d)); fill.setColor(SAND); RectF board = new RectF(m, 192 * d, w - m, 198 * d); c.drawRect(board, fill); c.drawRect(board, line);
    float x = m + 104 * d, room = w - m - x; StaticLayout t = lines(k.title, new TextPaint(serifAt(23)), room, 3); c.save(); c.translate(x, 58 * d); t.draw(c); c.restore();
    TextPaint p = small(); p.setColor(MUTED); c.drawText(fit(k.from, p, room), x, 58 * d + t.getHeight() + 19 * d, p); if (!k.more.isEmpty() || !k.date.isEmpty()) c.drawText(fit(k.more + (k.more.isEmpty() || k.date.isEmpty() ? "" : "  ·  ") + k.date, p, room), x, 58 * d + t.getHeight() + 38 * d, p);
    c.drawText(k.at() + (k.total > 0 ? " / " + k.total : "") + " " + k.unit, m, 230 * d, serifAt(23)); if (k.total > 0) right(c, "%" + k.percent, w - m, 230 * d, serif); else right(c, "Toplamı yaz  ›", w - m, 229 * d, serifAt(18));
    bar(c, k, m, 242 * d, w - 2 * m); rule(c, 264 * d, 1);
    c.drawText("‹   " + span() + (thisWeek() ? "" : "   ›"), m, 292 * d, serifAt(18)); Calendar q = monday(); int sum = 0; float cell = (w - 2 * m) / 7;
    for (int i = 0; i < 7; i++, q.add(Calendar.DATE, 1)) {
      String key = key(q), n = new java.text.SimpleDateFormat("EEE", TR).format(q.getTime()), v; int r = k.on(key); boolean later = key.compareTo(key(today)) > 0; sum += r; v = later ? "" : r == 0 ? "-" : String.valueOf(r); float cx = m + cell * (i + .5f);
      if (key.equals(day())) { fill.setColor(TINT); c.drawRect(cx - cell / 2 + 2 * d, 306 * d, cx + cell / 2 - 2 * d, 364 * d, fill); fill.setColor(LILA); c.drawRect(cx - cell / 2 + 2 * d, 361 * d, cx + cell / 2 - 2 * d, 364 * d, fill); }
      p = small(); p.setTextSize(12.5f * d); p.setColor(key.equals(day()) ? INK : MUTED); c.drawText(n, cx - p.measureText(n) / 2, 324 * d, p); serifAt(20); c.drawText(v, cx - serif.measureText(v) / 2, 350 * d, serif);
    }
    p = small(); p.setColor(MUTED); right(c, sum == 0 ? "" : "Bu hafta " + sum + " " + k.unit, w - m, 291 * d, p);
    String when = day(); try { when = day().equals(key(today)) ? "Bugün" : new java.text.SimpleDateFormat("d MMMM EEEE", TR).format(new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(day())); } catch (java.text.ParseException e) { /* as written */ }
    c.drawText(when + " kaldığım " + (k.unit.equals("dakika") ? "dakika" : "sayfa"), m, 392 * d, p); String[] s = {"−10", "−1", String.valueOf(k.at(day())), "+1", "+10"};
    for (int i = 0; i < 5; i++) { serifAt(i == 2 ? 34 : 21); float cx = m + (w - 2 * m) * (i + .5f) / 5; c.drawText(s[i], cx - serif.measureText(s[i]) / 2, (i == 2 ? 440 : 436) * d, serif); if (i == 2) c.drawLine(cx - 34 * d, 450 * d, cx + 34 * d, 450 * d, line); }
    action(c, "kalem", "Notlarım", k.notes == 0 ? "yaz" : k.notes + " sayfa", readY()); action(c, "raf", "Kütüphanem'de aç", "", readY() + 64 * d);
    action(c, "tik", k.percent >= 100 ? "Okundu, fişte" : "Okudum", "", readY() + 128 * d); c.drawLine(m, readY() + 192 * d, w - m, readY() + 192 * d, hair);
  }

  private void bookTap(float x, float y) {
    float m = m(), w = getWidth() - 2 * m; Book k = open;
    if (y < 48 * d) { if (x < getWidth() / 2f) open = null; }
    else if (y > 204 * d && y < 258 * d) host.ask(k, null);
    else if (y > 268 * d && y < 303 * d) { boolean back = x < getWidth() * .25f; if (x < getWidth() * .6f && (back || !thisWeek())) { week.add(Calendar.DATE, back ? -7 : 7); day = thisWeek() ? null : key(monday()); } }
    else if (y > 303 * d && y < 368 * d) { Calendar q = monday(); q.add(Calendar.DATE, Math.max(0, Math.min(6, (int) ((x - m) * 7 / w)))); if (key(q).compareTo(key(today)) <= 0) day = key(q); }
    else if (y > 398 * d && y < 460 * d) { int i = Math.max(0, Math.min(4, (int) ((x - m) * 5 / w))); if (i == 2) host.ask(k, day()); else host.at(k, day(), k.at(day()) + new int[] {-10, -1, 0, 1, 10}[i]); }
    else if (y > readY() && y < readY() + 192 * d) { int i = (int) ((y - readY()) / (64 * d)); if (i == 0) host.note(k); else if (i == 1) host.read(k); else host.finished(k); }
  }

  /** One item taken off the shelf: open it, or mark it read, which puts it on the week's receipt. */
  private void item(Canvas c, float w, float m) {
    if (!open.letter()) { book(c, w, m); return; }
    Book k = open; boolean sheet = k.shelf.equals("Bültenler"), binder = k.letter() && !sheet;
    c.drawText("‹  RAF", m, 30 * d, caps); right(c, k.shelf.toUpperCase(TR), w - m, 30 * d, caps); rule(c, 44 * d, 2);
    float bw = (sheet ? 200 : binder ? 110 : 160) * d, bh = (sheet ? 246 : binder ? 248 : 244) * d; RectF o = new RectF((w - bw) / 2, 318 * d - bh, (w + bw) / 2, 318 * d);
    if (sheet) letter(c, k, o); else if (binder) binder(c, k, o); else cover(c, k, o);
    fill.setColor(SAND); RectF board = new RectF(m, 318 * d, w - m, 325 * d); c.drawRect(board, fill); c.drawRect(board, line);
    StaticLayout t = lines(k.title, new TextPaint(serifAt(25)), w - 2 * m, 3); c.save(); c.translate(m, 342 * d); t.draw(c); c.restore();
    sans.setColor(MUTED); c.drawText(fit(k.from + (k.date.isEmpty() ? "" : "  ·  " + k.date), sans, w - 2 * m), m, 342 * d + t.getHeight() + 22 * d, sans); sans.setColor(INK);
    action(c, "gazete", k.percent > 0 && k.percent < 100 ? "Okumaya devam et" : "Oku", k.percent > 0 && k.percent < 100 ? "%" + k.percent : "", readY());
    float y = readY() + 64 * d; action(c, "ses", "Sesli oku", "", y); y += 64 * d;   // read aloud by the device's own voice
    action(c, "tik", k.percent >= 100 ? "Okundu, fişte" : "Okudum", "", y);
    c.drawLine(m, y + 64 * d, w - m, y + 64 * d, hair);
  }
  private void action(Canvas c, String icon, String name, String more, float y) {
    c.drawLine(m(), y, getWidth() - m(), y, y == readY() ? line : hair); icon(c, icon, m(), y + 32 * d, 30);
    c.drawText(name, m() + 44 * d, y + 39 * d, serifAt(21)); if (!icon.equals("tik")) right(c, more + "  ›", getWidth() - m(), y + 39 * d, serif); else circle(c, getWidth() - m() - 11 * d, y + 32 * d, open.percent >= 100, false);
  }

  /** A letter in whole pages. The sentence being read aloud is tinted and its word is white on ink, the one change e-ink shows crisply without a full refresh. */
  private final class Reader {
    final Book book; final String text; boolean on; float rate = 1; int page, from = -1, to, word, end, top;
    private StaticLayout t; private final List<Integer> starts = new ArrayList<>();
    Reader(Book k, String s) { book = k; text = s; }

    private void lay() {
      if (t != null) return;
      TextPaint p = new TextPaint(sans); p.setTextSize(18 * d); int w = (int) (getWidth() - 2 * m());
      t = StaticLayout.Builder.obtain(titled(), 0, text.length(), p, w).setLineSpacing(0, 1.42f).setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE).build();
      float room = getHeight() - 72 * d - 64 * d; starts.add(0);
      for (int i = 0; i < t.getLineCount(); i++) if (t.getLineBottom(i) - t.getLineTop(starts.get(starts.size() - 1)) > room) { if (i + 1 < t.getLineCount() && text.substring(t.getLineStart(i), t.getLineEnd(i)).trim().isEmpty()) i++; starts.add(i); }   // no page opens with a blank line
      if (book.percent < 100) while (page + 1 < starts.size() && 100L * t.getLineStart(starts.get(page + 1)) / text.length() <= book.percent && book.percent > 0) page++;   // where it was left
    }
    private CharSequence titled() {
      if (!text.startsWith(book.title)) return text; SpannableString s = new SpannableString(text); Typeface f = serif.getTypeface();
      s.setSpan(new android.text.style.MetricAffectingSpan() {
        @Override public void updateMeasureState(TextPaint p) { p.setTypeface(f); p.setTextSize(25 * d); } @Override public void updateDrawState(TextPaint p) { updateMeasureState(p); }
      }, 0, book.title.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); return s;
    }
    int pages() { lay(); return starts.size(); }
    /** True once, when the voice reaches the end and the letter was not marked as read before. */
    boolean mark(int a, int b, int w, int e) {
      lay(); from = a; to = b; word = w; end = e; int l = t.getLineForOffset(w); page = 0;
      while (page + 1 < starts.size() && starts.get(page + 1) <= l) page++;
      top = Math.max(top, e); int pc = top >= text.trim().length() ? 100 : Math.min(99, 100 * top / text.length());
      boolean first = pc == 100 && book.percent < 100; if (!first && pc > book.percent) book.percent = pc;
      return first;
    }
    /** Turning pages counts as reading; leaving the last page finishes the letter. */
    void go(int by) {
      lay(); int last = starts.size() - 1; if (by > 0 && page == last) { leave(); return; }
      page = Math.max(0, Math.min(last, page + by)); int pc = Math.min(99, 100 * t.getLineStart(starts.get(page)) / Math.max(1, text.length()));
      if (pc > book.percent) { book.percent = pc; if (host != null) host.progress(book); }
    }
    void leave() { lay(); if (page == starts.size() - 1 && book.percent < 100 && host != null) host.finished(book); }
    /** Where the voice starts: the marked sentence when it is on this page, else the page's first line. */
    int place() { lay(); int a = t.getLineStart(starts.get(page)), z = page + 1 < starts.size() ? t.getLineStart(starts.get(page + 1)) : text.length(); return from >= a && from < z ? from : a; }
    void draw(Canvas c, float w, float m) {
      lay(); page = Math.min(page, starts.size() - 1); float h = getHeight();
      c.drawText("‹  " + fit(book.from.toUpperCase(TR), caps, w * .55f), m, 30 * d, caps); right(c, "‹  " + (page + 1) + " / " + starts.size() + "  ›", w - m, 31 * d, serifAt(18)); rule(c, 44 * d, 2);
      int a = starts.get(page), z = page + 1 < starts.size() ? starts.get(page + 1) : t.getLineCount(); float y = 60 * d - t.getLineTop(a);
      c.save(); c.clipRect(0, 56 * d, w, 60 * d + t.getLineTop(z) - t.getLineTop(a)); c.translate(m, y);
      if (from >= 0) for (int i = Math.max(a, t.getLineForOffset(from)); i < z && i <= t.getLineForOffset(to - 1); i++) box(c, i, Math.max(from, t.getLineStart(i)), Math.min(to, t.getLineVisibleEnd(i)), TINT);
      t.draw(c);
      if (from >= 0 && end > word) {
        int i = t.getLineForOffset(word); RectF o = box(c, i, word, end, INK); c.clipRect(o); int k = t.getPaint().getColor(); t.getPaint().setColor(Color.WHITE); t.draw(c); t.getPaint().setColor(k);
      }
      c.restore();
      float b = h - 72 * d; fill.setColor(SAND); c.drawRect(0, b, w, b + 5 * d, fill); fill.setColor(LILA); c.drawRect(0, b, w * book.percent / 100f, b + 5 * d, fill); c.drawLine(0, b, w, b, line);
      float u = b + 46 * d; TextPaint f = new TextPaint(bold); f.setTextSize(15 * d);
      middle(c, "‹", w * .09f, u, serifAt(28)); icon(c, "ses", w * .22f, b + 39 * d, 26); c.drawText(on ? "Duraklat" : from >= 0 ? "Sürdür" : "Sesli oku", w * .22f + 34 * d, u - 1 * d, f); middle(c, "›", w * .65f, u, serifAt(28));
      middle(c, (rate == 1 ? "1" : String.valueOf(rate).replace('.', ',')) + "×", w * .78f, u - 1 * d, f); right(c, "%" + book.percent, w - m, u - 1 * d, f);
    }
    private RectF box(Canvas c, int i, int a, int b, int color) {
      if (b <= a) return new RectF();
      float r = b >= t.getLineVisibleEnd(i) ? t.getLineRight(i) : t.getPrimaryHorizontal(b), base = t.getLineBaseline(i);
      RectF o = new RectF(t.getPrimaryHorizontal(a) - 2 * d, base - 18 * d, r + 2 * d, base + 6 * d); fill.setColor(color); c.drawRect(o, fill); return o;
    }
  }

  private List<Entry> ofWeek() {
    Calendar a = monday(), z = (Calendar) a.clone(); z.add(Calendar.DATE, 6); List<Entry> l = new ArrayList<>();
    for (String k : KINDS) for (Entry e : entries) if (e.kind.equals(k) && e.day.compareTo(key(a)) >= 0 && e.day.compareTo(key(z)) <= 0) l.add(e);
    return l;
  }

  /** Everything read and listened to in the week, on one strip of till paper that runs over several screens when it is long. */
  private void receipt(Canvas c, float w, float m) {
    float l = 24 * d, r = w - 24 * d, in = l + 18 * d, out = r - 18 * d, y0 = 62 * d, room = getHeight() - 58 * d - 16 * d - y0;
    TextPaint p = new TextPaint(sans); p.setTextSize(14.5f * d);
    List<Entry> all = ofWeek(); Map<String, Integer> sum = new LinkedHashMap<>(); for (Entry e : all) sum.merge(e.kind, e.stands, Integer::sum);
    float foot = (Math.max(1, sum.size()) * 22 + 84) * d, y = 88 * d; String kind = "";
    List<List<Object>> strips = new ArrayList<>(); List<Object> cur = new ArrayList<>(); strips.add(cur); float[] ends = new float[all.size() + 2];
    for (Entry e : all) {
      StaticLayout t = lines(e.text, p, out - in - (e.times > 1 ? 40 * d : 0), 3); boolean head = !e.kind.equals(kind);
      float h = t.getHeight() + 8 * d + (head ? 32 * d : 0);
      if (y + h > room) { ends[strips.size() - 1] = y; cur = new ArrayList<>(); strips.add(cur); y = 14 * d; }
      if (head) cur.add(kind = e.kind);
      cur.add(new Object[] {t, e.times}); y += h;
    }
    if (all.isEmpty()) y += 30 * d;
    if (y + foot > room) { ends[strips.size() - 1] = y; strips.add(new ArrayList<>()); y = 14 * d; }
    ends[strips.size() - 1] = y + foot; slips = strips.size(); slip = Math.min(slip, slips - 1);

    fill.setColor(SAND); c.drawRect(0, 44 * d, w, getHeight() - 58 * d, fill);
    c.drawText("‹  RAF", m, 30 * d, caps); String n = "‹   " + span() + (thisWeek() ? "" : "   ›"); middle(c, n, w / 2, 31 * d, serifAt(18));
    if (slips > 1) right(c, "‹  " + (slip + 1) + " / " + slips + "  ›", w - m, 31 * d, serifAt(18));
    boolean first = slip == 0, last = slip == slips - 1; float top = first ? y0 : 44 * d, end = last ? y0 + ends[slip] : getHeight() - 58 * d;
    Path o = new Path(); int teeth = 28; float s = (r - l) / teeth; o.moveTo(l, top);                  // torn only where the strip really ends
    for (int i = 0; first && i < teeth; i++) { o.lineTo(l + (i + .5f) * s, top - 7 * d); o.lineTo(l + (i + 1) * s, top); }
    o.lineTo(r, top); o.lineTo(r, end);
    for (int i = teeth; last && i > 0; i--) { o.lineTo(l + (i - .5f) * s, end + 7 * d); o.lineTo(l + (i - 1) * s, end); }
    o.lineTo(l, end); o.close(); fill.setColor(Color.WHITE); c.drawPath(o, fill); line.setStrokeWidth(d); c.drawPath(o, line); line.setStrokeWidth(1.3f * d);
    y = y0 + (first ? 0 : 14 * d);
    if (first) {
      middle(c, "Haftanın fişi", w / 2, y + 36 * d, serifAt(28)); p.setColor(MUTED); p.setTextSize(13 * d); middle(c, "Okuduklarım ve dinlediklerim  ·  " + span(), w / 2, y + 58 * d, p);
      dash(c, in, out, y + 73 * d); y += 88 * d;
    }
    if (all.isEmpty()) { middle(c, "Bu haftaya kayıt düşmemiş.", w / 2, y + 12 * d, sans); y += 30 * d; }
    for (Object x : strips.get(slip)) {
      if (x instanceof String) { icon(c, x.equals("Kitap") ? "kitap" : x.equals("Podcast") ? "kulaklik" : x.equals("Şarkı") ? "nota" : "gazete", in, y + 10 * d, 20); c.drawText(plural((String) x).toUpperCase(TR), in + 27 * d, y + 14 * d, caps); y += 32 * d; continue; }
      StaticLayout t = (StaticLayout) ((Object[]) x)[0]; int times = (Integer) ((Object[]) x)[1];
      p.setColor(INK); p.setTextSize(14.5f * d); c.save(); c.translate(in, y - 4 * d); t.draw(c); c.restore();
      if (times > 1) right(c, times + " kez", out, y - 4 * d + t.getLineBaseline(0), p);
      y += t.getHeight() + 8 * d;
    }
    if (!last) return;
    dash(c, in, out, y); TextPaint f = new TextPaint(bold); f.setTextSize(14 * d); y += 2 * d;
    for (Map.Entry<String, Integer> e : sum.entrySet()) { y += 22 * d; c.drawText(e.getKey(), in, y, f); right(c, String.valueOf(e.getValue()), out, y, f); }
    y += 16 * d; float x = in; int k = hash(key(monday())); fill.setColor(INK);
    while (x < out - 3 * d) { k = k * 1103515245 + 12345 & 0x7fffffff; float bar = (1 + (k >> 8) % 4) * d * .9f; c.drawRect(x, y, Math.min(out, x + bar), y + 40 * d, fill); x += bar + (1.6f + (k >> 14) % 3) * d; }
  }
  private static String plural(String k) { return k.equals("Kitap") ? "Kitaplar" : k.equals("Podcast") ? "Podcastler" : k.equals("Şarkı") ? "Şarkılar" : "Bültenler"; }
  private void dash(Canvas c, float a, float b, float y) { line.setPathEffect(new DashPathEffect(new float[] {5 * d, 4 * d}, 0)); c.drawLine(a, y, b, y, line); line.setPathEffect(null); }
  private static void middle(Canvas c, String t, float x, float y, Paint p) { c.drawText(t, x - p.measureText(t) / 2, y, p); }

  private void links(Canvas c, Item it, float y) {
    float m = m(), half = (getWidth() - 2 * m) / 2;
    for (int i = 0; i < 2; i++) {
      Link k = i == 0 ? it.a : it.b; if (k == null) continue;
      float x = m + i * (half + 8 * d);
      icon(c, k.icon, x, y + 27 * d, 28); x += 37 * d;
      c.drawText(k.name, x, y + 24 * d, serifAt(18));
      sans.setTextSize(12.5f * d); sans.setColor(MUTED); c.drawText(fit(k.sub, sans, half - 45 * d), x, y + 42 * d, sans); sans.setTextSize(16 * d); sans.setColor(INK);
    }
    c.drawLine(m, y + it.h - d / 2, getWidth() - m, y + it.h - d / 2, hair);
    hit(it, y);
  }

  private void circle(Canvas c, float cx, float cy, boolean done, boolean off) {
    float r = 9 * d;
    line.setColor(done ? MOR : MUTED); line.setStrokeWidth(1.4f * d); c.drawCircle(cx, cy, r, line);
    if (done) { fill.setColor(LILA); c.drawCircle(cx, cy, r - 3 * d, fill); }
    if (off) c.drawLine(cx - 4.5f * d, cy, cx + 4.5f * d, cy, line);
    line.setColor(INK); line.setStrokeWidth(1.3f * d);
  }

  private void row(Canvas c, Item it, float y) {
    float m = m(), cy = y + it.h / 2, r = 9.5f * d, cx = m + r + d, x = textLeft(it.s, it.r), ty = y + (it.h - it.text.getHeight()) / 2;
    boolean done = it.r.done(), off = it.r.cancelled();
    circle(c, cx, cy, done, off);
    if (!it.r.time.isEmpty()) { serifAt(16).setColor(done || off ? MUTED : INK); c.drawText(it.r.time, m + 34 * d, ty + it.text.getLineBaseline(0), serif); serif.setColor(INK); }
    sans.setStrikeThruText(done || off); if (done || off) sans.setColor(MUTED);
    c.save(); c.translate(x, ty); it.text.draw(c); c.restore();
    sans.setStrikeThruText(false); sans.setColor(INK);
    if (it.s.name.equals("Takviyeler")) if (!Icons.pills(c, it.r.text, count(it.r.text), getWidth() - m, cy, 54 * d, 1.2f * d, INK)) { String ic = Icons.forName(it.r.text); icon(c, ic.isEmpty() ? "kapsul" : ic, getWidth() - m - 24 * d, cy, 24); }
    c.drawLine(m, y + it.h - d / 2, getWidth() - m, y + it.h - d / 2, hair);
    hit(it, y);
  }

  private void bars(Canvas c, Briefing.Section s, float y) {
    float m = m(), left = m + 104 * d, right = getWidth() - m - 138 * d;
    sans.setTextSize(13.5f * d);
    for (Briefing.Measure x : s.measures) {
      if (x.goal == 0 || x.value < 0 || apart(x)) continue;
      float cy = y + 14 * d, h = 4 * d; boolean cap = x.label.equals("Harcama"), over = cap && x.value > x.goal;
      icon(c, Icons.forName(x.label), m, cy, 20); c.drawText(fit(x.label, sans, 74 * d), m + 27 * d, cy + 5 * d, sans);
      fill.setColor(LINE); c.drawRect(left, cy - h, right, cy + h, fill);                 // track
      // reached goals are "done" (lila); a passed limit warns (mor)
      fill.setColor(over ? MOR : x.value >= x.goal && !cap ? LILA : INK);
      c.drawRect(left, cy - h, left + (right - left) * Math.min(1f, (float) x.value / x.goal), cy + h, fill);
      String t = over ? Briefing.value(x, x.value) + " " + x.unit + ", aşıldı" : Briefing.text(x);
      float room = getWidth() - m - right - 8 * d, size = 13.5f * d;
      while (sans.measureText(t) > room && size > 9 * d) sans.setTextSize(size -= d / 2);
      right(c, fit(t, sans, room), getWidth() - m, cy + 5 * d, sans);
      sans.setTextSize(13.5f * d);
      y += 28 * d;
    }
    sans.setTextSize(16 * d);
  }

  private void numbers(Canvas c, Briefing.Section s, float y) {
    int n = 0, k = 0; for (Briefing.Measure x : s.measures) if (x.goal == 0 && x.value >= 0 && !apart(x)) n++;
    int per = perRow(n); float w = (getWidth() - 2 * m()) / per;
    sans.setTextSize(13 * d);
    for (Briefing.Measure x : s.measures) {
      if (x.goal > 0 || x.value < 0 || apart(x)) continue;
      float l = m() + k % per * w + (k % per > 0 ? 12 * d : 0), t = y + k / per * 58 * d;
      if (k % per > 0) c.drawLine(l - 12 * d, t + 8 * d, l - 12 * d, t + 50 * d, hair);
      c.drawText(Briefing.text(x), l, t + 27 * d, serifAt(20));
      sans.setColor(MUTED); icon(c, Icons.forName(x.label), l, t + 41 * d, 18); c.drawText(fit(x.label, sans, w - 36 * d), l + 22 * d, t + 46 * d, sans); sans.setColor(INK);
      k++;
    }
    sans.setTextSize(16 * d);
  }

  /** Caffeine as the five cups it comes from: tap adds one, a long press takes one back. The briefing's number is what was logged elsewhere. */
  private void drinks(Canvas c, Item it, float y) {
    float m = m(), g = 6 * d, w = (getWidth() - 2 * m - 4 * g) / 5; long mg = 0;
    for (Briefing.Measure x : it.s.measures) if (x.label.equals("Kafein")) mg += Math.max(0, x.value);
    for (int i = 0; i < DRINK.length; i++) mg += drunk[i] * CAFFEINE[i];
    sans.setTextSize(13.5f * d); icon(c, "fincan", m, y + 15 * d, 20); c.drawText("Kafein", m + 27 * d, y + 20 * d, sans); right(c, mg + " / 400 mg", getWidth() - m, y + 20 * d, sans);
    for (int i = 0; i < DRINK.length; i++) {
      float l = m + i * (w + g), t = y + 32 * d, b = y + 142 * d; boolean on = drunk[i] > 0;
      if (on) { fill.setColor(LILA); c.drawRect(l + 8 * d, b - 5 * d, l + w - 8 * d, b - d, fill); }      // chosen: a lila line under the cup, no box
      Icons.draw(c, "i" + (i + 1), l + w / 2 - 21 * d, t + 5 * d, .95f * d, 1.3f * d, INK, TINT, Color.WHITE);
      middle(c, on ? drunk[i] + " ×" : CAFFEINE[i] + " mg", l + w / 2, t + 72 * d, serifAt(14.5f));
      sans.setTextSize(11 * d); int cut = DRINK[i].lastIndexOf(' ');
      if (cut < 0 || sans.measureText(DRINK[i]) <= w - 4 * d) middle(c, DRINK[i], l + w / 2, t + 86 * d, sans);
      else { middle(c, DRINK[i].substring(0, cut), l + w / 2, t + 86 * d, sans); middle(c, DRINK[i].substring(cut + 1), l + w / 2, t + 98 * d, sans); }
    }
    sans.setTextSize(16 * d); hit(it, y);
  }

  private static int count(String t) { java.util.regex.Matcher q = java.util.regex.Pattern.compile("(\\d+)( kapsül| tablet)?$").matcher(t); return q.find() && q.group(1).length() < 3 ? Integer.parseInt(q.group(1)) : 1; }

  /** What is left to pay against where it started: the paid part is lila. */
  private void debt(Canvas c, Item it, float y) {
    float m = m(), w = getWidth() - 2 * m, t = y + 40 * d; Briefing.Measure x = it.debt; boolean more = x.value > x.goal, same = x.goal == 0 || x.value == x.goal; float left = same || more ? 1 : (float) x.value / x.goal;
    icon(c, "kart", m, y + 20 * d, 20); sans.setTextSize(13.5f * d); c.drawText("Kalan borç", m + 27 * d, y + 25 * d, sans); right(c, Briefing.grouped(x.value) + " " + x.unit, getWidth() - m, y + 27 * d, serifAt(22));
    fill.setColor(LILA); c.drawRect(m, t, m + w * (1 - left), t + 9 * d, fill); fill.setColor(more ? MOR : INK); c.drawRect(m + w * (1 - left), t, m + w, t + 9 * d, fill);
    String s = same ? "" : more ? "Başlangıçtan " + Briefing.grouped(x.value - x.goal) + " " + x.unit + " fazla" : "%" + Math.round(100 * (1 - left)) + " kapandı, başlangıç " + Briefing.grouped(x.goal) + " " + x.unit;
    sans.setTextSize(12.5f * d); sans.setColor(MUTED); c.drawText(s, m, t + 25 * d, sans); sans.setColor(INK); sans.setTextSize(16 * d);
  }

  private static String weatherIcon(String k) {
    switch (k) { case "gunes": return "gunes"; case "parcali": return "parcali"; case "firtina": return "yagmur"; default: return k; }
  }
  private static String weather(String k) {
    switch (k) {
      case "gunes": return "Güneşli"; case "parcali": return "Parçalı bulutlu"; case "bulut": return "Bulutlu"; case "sis": return "Sisli";
      case "yagmur": return "Yağmurlu"; case "kar": return "Karlı"; case "firtina": return "Fırtınalı"; default: return "";
    }
  }
  private void rule(Canvas c, float y, float w) { line.setStrokeWidth(w * d); c.drawLine(m(), y, getWidth() - m(), y, line); line.setStrokeWidth(1.3f * d); }
  private static void right(Canvas c, String s, float x, float y, Paint p) { c.drawText(s, x - p.measureText(s), y, p); }

  boolean tap(float x, float y, boolean hold) {
    if (host == null) return false;
    if (reader == null && y > getHeight() - 58 * d) { if (!hold) tab(tabAt(x)); return true; }
    if (receipt) {
      if (!hold && y < 48 * d) {
        float q = x / getWidth();
        if (q < .28f) receipt = false; else if (q > .74f) { if (slips > 1) turn(q < .87f ? -1 : 1); } else { boolean back = q < .5f; if (back || !thisWeek()) { week.add(Calendar.DATE, back ? -7 : 7); slip = 0; } }
      } else if (!hold) turn(x < getWidth() / 2f ? -1 : 1);
      invalidate(); return true;
    }
    if (reader != null) {
      if (hold) return true;
      if (y < 48 * d) { if (x < getWidth() / 2f) { host.voice("dur"); reader.leave(); reader = null; } else turn(x < getWidth() * .87f ? -1 : 1); }
      else if (y > getHeight() - 72 * d) { float q = x / getWidth(); host.voice(q < .18f ? "geri" : q < .56f ? reader.on ? "dur" : "oku" : q < .74f ? "ileri" : "hiz"); }
      else turn(x < getWidth() / 2f ? -1 : 1);
      invalidate(); return true;
    }
    if (open != null) {
      if (hold) return true;
      if (!open.letter()) { bookTap(x, y); invalidate(); return true; }
      if (y < 48 * d && x < getWidth() / 2f) open = null;
      else if (y > readY() && y < readY() + 64 * d) host.read(open);
      else if (y > readY()) { int i = (int) ((y - readY()) / (64 * d)) - (open.letter() ? 1 : 0); if (i == 0 && open.letter()) host.listen(open); else if (i == 1) host.finished(open); }
      invalidate(); return true;
    }
    if (y < 44 * d && x > getWidth() / 2f) { if (!hold) host.sync(); return true; }
    if (tab != 2 && y > 92 * d && y < top() && x > getWidth() * .7f) { if (!hold) turn(x < getWidth() * .84f ? -1 : 1); return true; }
    if (tab == 3 && y > 96 * d && y < top() && x < getWidth() * .6f) { if (!hold) receipt(true); return true; }
    if (tab == 2 && y > 96 * d && y < top()) { if (!hold) { int i = 2; while (i > 0 && x < listLeft(i) - 6 * d) i--; page = pageOf(LISTS[i]); invalidate(); } return true; }
    if (tab == 1 && y > 96 * d && y < top() && x < getWidth() * .6f) {             // one week back or forward
      boolean back = x < getWidth() * .25f; if (!hold && (back || !thisWeek())) week.add(Calendar.DATE, back ? -7 : 7);
      invalidate(); return true;
    }
    for (int i = 0; i < hitBoxes.size(); i++) if (hitBoxes.get(i).contains(x, y)) {
      Item it = hitItems.get(i);
      if (it.kind == SHELF) { if (!hold) open(it.book); }
      else if (it.kind == MEDIA) { if (!hold) { if (it.book.shelf.equals(READ) && x < getWidth() - m() - 44 * d) open(it.book); else host.finished(it.book); } }
      else if (it.kind == LINKS) {
        Link k = x < getWidth() / 2f ? it.a : it.b;
        if (k != null && !hold) { if (k.url.equals(SETTINGS)) host.settings(); else host.web(k.url); }
      }
      else if (it.kind == DRINKS) { int k = Math.max(0, Math.min(4, (int) ((x - m()) * 5 / (getWidth() - 2 * m())))); if (!hold || drunk[k] > 0) host.drink(k, hold ? -1 : 1); }
      else if (it.kind == HABIT) {
        int k = (int) Math.floor((x - m()) * 7 / (getWidth() - 2 * m())); Calendar c = monday(); c.add(Calendar.DATE, Math.max(0, Math.min(6, k)));
        if (!hold && asked(it.habit, c) && key(c).compareTo(key(today)) <= 0) host.habit(it.habit, key(c));
      }
      else host.toggled(it.s, it.r, hold && !it.s.daily());
      invalidate(); return true;
    }
    return false;
  }
}
