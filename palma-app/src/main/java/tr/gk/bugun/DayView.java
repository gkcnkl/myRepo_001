package tr.gk.bugun;

import android.content.Context;
import android.graphics.*;
import android.text.*;
import android.view.*;
import java.util.*;

/** The day page, drawn for colour e-ink: the Sabah Brifingi system (lila only says "done" or "open", mor only warns), whole pages instead of scrolling, no animation. */
final class DayView extends View {
  interface Host { void toggled(Briefing.Section s, Briefing.Row r, boolean cancel); void sync(); void settings(); void read(Book b); void summary(Book b); void web(String url); void habit(Habit h, String day); }
  interface Art { Bitmap cover(String show); }

  /** A newsletter, a scan or a book: what stands on a shelf. */
  static final class Book {
    final String shelf, title, from, date; final int percent; int color = SAND, ink = INK; float w = 40, h = 230; String cover = "";
    Book(String shelf, String t, String f, String d, int p) { this.shelf = shelf; title = t; from = f; date = d; percent = p; }
    boolean letter() { return shelf.equals("Bültenler") || shelf.equals("Alan taramaları"); }
  }
  /** One habit: weekly goal, the only weekday it is asked on (0 = every day), and the days it was done (yyyy-MM-dd). */
  static final class Habit {
    final String group, name; final int goal, weekday; final Set<String> done = new HashSet<>();
    Habit(String group, String name, int goal, int weekday) { this.group = group; this.name = name; this.goal = goal; this.weekday = weekday; }
  }
  private static final class Link { final String name, sub, url, icon; Link(String n, String s, String u, String i) { name = n; sub = s; url = u; icon = i; } }

  private static final class Item {          // one block that never splits across pages
    Briefing.Section s; Briefing.Row r; int kind; float h; StaticLayout text;
    String head, show; Book book; List<Book> row; Link a, b; Habit habit;
  }
  private static final int HEAD = 0, ROW = 1, NUMBERS = 2, BARS = 3, EPISODE = 4, SHELF = 5, LINKS = 6, SUMMARY = 7, NOTE = 8, WEEK = 9, HABIT = 10, BREAK = 11;
  private static final String[] TABS = {"GÜN", "ALIŞKANLIK", "DİNLE", "RAF", "DEFTER"}, TITLES = {"", "Alışkanlıklar", "Dinlenecekler", "Raf", "Defter"};
  static final String SETTINGS = "ayarlar";
  private static final int INK = 0xFF1A1A1A, MUTED = 0xFF5E5A56, LINE = 0xFFD6D3CE, SAND = 0xFFEFEDE9, LILA = 0xFF7A5BB0, TINT = 0xFFD5C9EC, MOR = 0xFF3E2063;
  static int paper = Color.WHITE;   // on the device the e-ink sheet itself is the off-white ground; a tint would only dither
  private static final String[] TAB_ICONS = {"gun", "tik", "kulaklik", "raf", "defter"};
  private static final Map<String, String> SECTION_ICONS = new HashMap<>();
  static {
    String[] n = {"Takvim", "gun", "Yapılacaklar", "pano", "Takviyeler", "kapsul", "Beslenme", "elma", "Ölçüler", "grafik", "Alışkanlıklar", "tik", "Bültenler", "gazete", "Alan taramaları", "klasor", "Okunuyor", "kitap", "TBR rafında", "ayrac", "Okundu", "tik"};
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
  private Book open; private boolean receipt;      // the item taken off the shelf, and whether its summary is showing
  private Map<String, List<String>> summaries = new HashMap<>();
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

  private static Typeface font(Context c, String asset, int weight) {
    if (testFonts != null) return new Typeface.Builder(new java.io.File(testFonts, asset)).setFontVariationSettings("'wght' " + weight).build();
    return new Typeface.Builder(c.getAssets(), asset).setFontVariationSettings("'wght' " + weight).build();
  }

  void show(Briefing b, Calendar date, String status) { this.b = b; this.date = date; this.status = status; layoutPages(); invalidate(); }
  void books(List<Book> l) { books = l; layoutPages(); invalidate(); }
  /** Summaries by title: numbered lines first, then "label | value" lines for the foot of the receipt. */
  void summaries(Map<String, List<String>> l) { summaries = l; invalidate(); }
  void open(Book k, boolean receipt) { open = k; this.receipt = receipt; invalidate(); }
  /** Dashboard pages as {group, name, note, url}, two to a row. */
  void links(String[][] l) { links = l; layoutPages(); invalidate(); }
  void habits(List<Habit> l, Calendar now) { habits = l; today = (Calendar) now.clone(); week = (Calendar) now.clone(); layoutPages(); invalidate(); }
  void tab(int t) { tab = t; open = null; page = 0; layoutPages(); invalidate(); }
  void status(String s) { status = s; invalidate(); }
  int pageCount() { return pages.size(); }
  void turn(int by) { int p = Math.max(0, Math.min(pages.size() - 1, page + by)); if (p != page) { page = p; invalidate(); } }

  @Override protected void onSizeChanged(int w, int h, int ow, int oh) { layoutPages(); }

  private float m() { return 22 * d; }
  private float top() { return 136 * d; }
  private float bottom() { return getHeight() - 62 * d; }
  private static int perRow(int n) { return n <= 4 ? Math.max(n, 1) : n <= 6 ? 3 : 4; }

  private void layoutPages() {
    pages.clear();
    if (getWidth() == 0) return;
    List<Item> flow = new ArrayList<>();
    if (tab == 0 && b != null) dayFlow(flow);
    else if (tab == 1) habitFlow(flow);
    else if (tab == 2 && b != null) listenFlow(flow);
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
  private static String shortName(Habit h) { return h.name.replaceAll(" \\d+( kapsül| tablet)?$", ""); }   // the dose stays on the day page

  private void habitFlow(List<Item> flow) {
    if (habits.isEmpty()) return;
    Map<String, List<Habit>> groups = new LinkedHashMap<>();
    for (Habit h : habits) groups.computeIfAbsent(h.group, k -> new ArrayList<>()).add(h);
    for (List<Habit> g : groups.values()) {                 // Monday to Sunday, a page per group
      add(flow, null, null, WEEK, 50 * d);
      for (Habit h : g) add(flow, null, null, HABIT, 58 * d).habit = h;
      add(flow, null, null, NOTE, 40 * d).head = "Günün yuvarlağına dokununca işaretlenir. Kaynak: Dashboard kayıtları.";
      add(flow, null, null, BREAK, 0);
    }
  }

  private final TextPaint s14 = new TextPaint(Paint.ANTI_ALIAS_FLAG);
  private TextPaint small() { s14.set(sans); s14.setTextSize(14 * d); return s14; }

  private void listenFlow(List<Item> flow) {
    for (Briefing.Section s : b.sections) if (s.name.equals("Dinlenecekler")) for (Briefing.Row r : s.rows) {
      Item it = add(flow, s, r, EPISODE, 69 * d);
      int c = r.text.indexOf(": ");                       // "Show: Episode"
      it.show = c > 0 ? r.text.substring(0, c) : "";
      it.text = wrap(c > 0 ? r.text.substring(c + 2) : r.text, sans, getWidth() - 2 * m() - 102 * d);
    }
  }

  private void bookFlow(List<Item> flow) {
    Map<String, List<Book>> shelves = new LinkedHashMap<>();
    for (Book k : books) shelves.computeIfAbsent(k.shelf, x -> new ArrayList<>()).add(k);
    float room = getWidth() - 2 * m(); boolean letters = false;
    for (Map.Entry<String, List<Book>> e : shelves.entrySet()) {
      boolean l = e.getValue().get(0).letter();
      if (letters && !l) add(flow, null, null, BREAK, 0);   // books start on their own page
      letters = l;
      Item h = add(flow, null, null, HEAD, 36 * d); h.head = e.getKey(); h.show = String.valueOf(e.getValue().size());
      List<Book> row = null; float used = 0;
      for (Book k : e.getValue()) {
        float w = width(k) + gap(k);
        if (row == null || used + w > room + gap(k)) { row = new ArrayList<>(); used = 0; add(flow, null, null, SHELF, l ? 176 * d : k.shelf.equals("Okunuyor") ? 150 * d : 130 * d).row = row; }
        row.add(k); used += w;
      }
    }
  }
  private float width(Book k) { return (k.shelf.equals("Bültenler") ? 114 : k.shelf.equals("Alan taramaları") ? 62 : k.shelf.equals("Okunuyor") ? 84 : k.w * .6f) * d; }
  private float gap(Book k) { return (k.shelf.equals("Bültenler") ? 13 : k.letter() ? 10 : k.shelf.equals("Okunuyor") ? 14 : 1.5f) * d; }

  private void linkFlow(List<Item> flow) {
    String group = null; Item open = null;
    for (String[] l : links) {
      if (!l[0].equals(group)) { group = l[0]; add(flow, null, null, HEAD, 36 * d).head = group; open = null; }
      Link k = new Link(l[1], l[2], l[3], l.length > 4 ? l[4] : "");
      if (open == null) { open = add(flow, null, null, LINKS, 53 * d); open.a = k; } else { open.b = k; open = null; }
    }
  }

  private void dayFlow(List<Item> flow) {
    Briefing.Section summary = null;
    for (Briefing.Section s : b.sections) {
      if (s.rows.isEmpty() && s.measures.isEmpty() || s.name.equals("Dinlenecekler")) continue;   // podcasts have their own tab
      if (s.name.equals("Alışkanlıklar")) { summary = s; continue; }                                                              // so do habits
      if (s.name.equals("Ölçüler") && summary != null) { add(flow, summary, null, SUMMARY, 54 * d); summary = null; }
      add(flow, s, null, HEAD, 36 * d);
      int numbers = 0, bars = 0;
      for (Briefing.Measure x : s.measures) if (x.value < 0) continue; else if (x.goal > 0) bars++; else numbers++;   // no data, no row
      if (s.rows.isEmpty() && bars + numbers == 0) { flow.remove(flow.size() - 1); continue; }
      if (bars > 0) add(flow, s, null, BARS, bars * 28 * d + 6 * d);
      if (numbers > 0) add(flow, s, null, NUMBERS, (numbers + perRow(numbers) - 1) / perRow(numbers) * 58 * d + 4 * d);
      if (bars + numbers > 0) add(flow, s, null, NOTE, 26 * d).head = "Kaynak: brifing, " + new java.text.SimpleDateFormat("d MMM", TR).format(date.getTime());
      for (Briefing.Row r : s.rows) {
        Item it = add(flow, s, r, ROW, 0);
        float x = textLeft(s, r);
        it.text = wrap(clean(r.text), sans, getWidth() - m() - x - (s.name.equals("Takviyeler") ? 30 * d : 0));
        it.h = Math.max(44 * d, it.text.getHeight() + 14 * d);
      }
    }
  }

  private void paginate(List<Item> flow) {
    float room = bottom() - top(), y = 0; List<Item> cur = new ArrayList<>();
    for (int i = 0; i < flow.size(); i++) {
      Item it = flow.get(i);
      if (it.kind == BREAK) { if (!cur.isEmpty()) pages.add(cur); cur = new ArrayList<>(); y = 0; continue; }
      float need = it.h;
      if (it.kind == HEAD) {                 // start a section here only if all of it or its first three blocks fit
        for (int k = i + 1, n = 0; k < flow.size() && flow.get(k).kind != HEAD && n < 3; k++, n++) need += flow.get(k).h;
      }
      if (!cur.isEmpty() && y + need > room) {
        pages.add(cur); cur = new ArrayList<>(); y = 0;
        if (it.kind != HEAD && it.s != null && it.kind != EPISODE && it.kind != SUMMARY && it.kind != NOTE) { Item h = add(cur, it.s, null, HEAD, 36 * d); y = h.h; }   // repeat the heading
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
    if (open == null) c.drawText(fit(b == null ? "BUGÜN" : b.kicker.toUpperCase(TR), caps, w - 2 * m - caps.measureText(status) - 12 * d), m, 24 * d, caps);
    if (open == null) right(c, status, w - m, 24 * d, caps);
    if (open != null) { if (receipt) receipt(c, w, m); else item(c, w, m); tabs(c); return; }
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
    int unread = 0; for (Book k : books) if (k.letter() && k.percent < 100) unread++;
    Calendar a = monday(), z = (Calendar) a.clone(); z.add(Calendar.DATE, 6);
    java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("d MMM", TR);
    String note = tab == 1 ? "‹   " + (a.get(Calendar.MONTH) == z.get(Calendar.MONTH) ? a.get(Calendar.DAY_OF_MONTH) + "-" : f.format(a.getTime()) + " - ") + f.format(z.getTime()) + (thisWeek() ? "" : "   ›")
        : tab == 2 ? "Dinleyince satıra dokun." : tab == 3 ? unread + " okunmamış bülten. Dokununca raftan iner." : "Sayfalar canlı Dashboard'u açar, internet ister.";
    sans.setTextSize(13.5f * d); c.drawText(note, m, (tab == 1 ? 123 : 121) * d, tab == 1 ? serifAt(18) : sans); sans.setTextSize(16 * d);
  }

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
      else if (it.kind == SUMMARY) summary(c, it, y);
      else if (it.kind == NOTE) note(c, it.head, y);
      else if (it.kind == WEEK) week(c, it, y);
      else if (it.kind == HABIT) habit(c, it, y);
      else if (it.kind == EPISODE) episode(c, it, y);
      else if (it.kind == SHELF) shelf(c, it, y);
      else if (it.kind == LINKS) links(c, it, y);
      else if (it.kind == BARS) bars(c, it.s, y);
      else numbers(c, it.s, y);
      y += it.h;
    }
    if (pages.size() > 1) right(c, "‹  " + (page + 1) + " / " + pages.size() + "  ›", w - m, 123 * d, serifAt(18));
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
    float cy = y + 41 * d; Habit h = it.habit; Calendar day = monday(); int n = 0;
    icon(c, iconOf(h), m(), y + 14 * d, 21);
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

  private void summary(Canvas c, Item it, float y) {
    rule(c, y + 5 * d, 1);
    icon(c, "tik", m() - d, y + 30 * d, 20); c.drawText("ALIŞKANLIKLAR", m() + 26 * d, y + 34 * d, caps);
    right(c, it.s.done() + "/" + it.s.rows.size() + "  ›", getWidth() - m(), y + 36 * d, serifAt(18));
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
      float w = width(k), h = k.shelf.equals("Okunuyor") ? 128 * d : letters ? 140 * d : Math.min(118 * d, k.h * .46f * d);
      RectF box = new RectF(x, base - h, x + w, base);
      if (k.shelf.equals("Bültenler")) letter(c, k, box); else if (letters) binder(c, k, box); else if (k.shelf.equals("Okunuyor")) cover(c, k, box); else spine(c, k, box);
      if (letters) {
        String t = k.percent >= 100 ? "bitti" : k.percent > 0 ? "%" + k.percent : "yeni"; TextPaint p = small(); p.setTextSize(12.5f * d); if (k.percent == 0) p.setColor(MUTED);
        c.drawText(t, box.centerX() - p.measureText(t) / 2, base + 21 * d, p);
      } else if (k.shelf.equals("Okunuyor") && it.row.size() == 1) {
        float l = x + w + 16 * d, room = getWidth() - m() - l; StaticLayout t = lines(k.title, new TextPaint(serifAt(22)), room, 3);
        c.save(); c.translate(l, base - 100 * d); t.draw(c); c.restore();
        TextPaint p = small(); p.setColor(MUTED); c.drawText(fit(k.from, p, room), l, base - 100 * d + t.getHeight() + 18 * d, p);
      }
      hitBoxes.add(new RectF(x - gap(k) / 2, box.top, x + w + gap(k) / 2, base + 18 * d)); Item own = new Item(); own.kind = SHELF; own.book = k; hitItems.add(own);
      x += w + gap(k);
    }
    fill.setColor(SAND); RectF board = new RectF(m() - 6 * d, base, getWidth() - m() + 6 * d, base + 6 * d); c.drawRect(board, fill); c.drawRect(board, line);
  }

  private StaticLayout lines(String t, TextPaint p, float w, int max) {
    return StaticLayout.Builder.obtain(t, 0, t.length(), p, (int) Math.max(1, w)).setMaxLines(max).setEllipsize(TextUtils.TruncateAt.END).setLineSpacing(0, 1.04f).build();
  }
  private static int hash(String t) { return t.hashCode() & 0x7fffffff; }

  /** A newsletter's front page; the ground changes with the sender. */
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
    fill.setColor(k.color); c.drawRect(o, fill);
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

  private float readY() { return 500 * d; }

  /** One item taken off the shelf: read it, or ask for its summary. */
  private void item(Canvas c, float w, float m) {
    Book k = open; boolean sheet = k.shelf.equals("Bültenler"), binder = k.letter() && !sheet;
    c.drawText("‹  RAF", m, 30 * d, caps); right(c, k.shelf.toUpperCase(TR), w - m, 30 * d, caps); rule(c, 44 * d, 2);
    float bw = (sheet ? 200 : binder ? 110 : 160) * d, bh = (sheet ? 246 : binder ? 248 : 244) * d; RectF o = new RectF((w - bw) / 2, 318 * d - bh, (w + bw) / 2, 318 * d);
    if (sheet) letter(c, k, o); else if (binder) binder(c, k, o); else cover(c, k, o);
    fill.setColor(SAND); RectF board = new RectF(m, 318 * d, w - m, 325 * d); c.drawRect(board, fill); c.drawRect(board, line);
    StaticLayout t = lines(k.title, new TextPaint(serifAt(25)), w - 2 * m, 3); c.save(); c.translate(m, 342 * d); t.draw(c); c.restore();
    sans.setColor(MUTED); c.drawText(fit(k.from + (k.date.isEmpty() ? "" : "  ·  " + k.date), sans, w - 2 * m), m, 342 * d + t.getHeight() + 22 * d, sans); sans.setColor(INK);
    action(c, k.letter() ? "gazete" : "raf", k.letter() ? k.percent > 0 ? "Okumaya devam et" : "Oku" : "Kütüphanem'de aç", k.letter() && k.percent > 0 ? "%" + k.percent : "", readY());
    action(c, "fis", summaries.containsKey(k.title) ? "Özet fişi" : "Özet iste", "", readY() + 64 * d);
    c.drawLine(m, readY() + 128 * d, w - m, readY() + 128 * d, hair);
  }
  private void action(Canvas c, String icon, String name, String more, float y) {
    c.drawLine(m(), y, getWidth() - m(), y, y == readY() ? line : hair); icon(c, icon, m(), y + 32 * d, 30);
    c.drawText(name, m() + 44 * d, y + 39 * d, serifAt(21)); right(c, more + "  ›", getWidth() - m(), y + 39 * d, serif);
  }

  private void receipt(Canvas c, float w, float m) {
    fill.setColor(SAND); c.drawRect(0, 44 * d, w, getHeight() - 58 * d, fill);
    c.drawText("‹  RAF", m, 30 * d, caps); right(c, open.letter() ? "OKU  ›" : "KÜTÜPHANEM  ›", w - m, 30 * d, caps);
    List<String> rows = summaries.getOrDefault(open.title, new ArrayList<>()); List<StaticLayout> text = new ArrayList<>(); List<String[]> foot = new ArrayList<>();
    float l = 30 * d, r = w - 30 * d, in = l + 20 * d, out = r - 20 * d; TextPaint p = new TextPaint(sans); p.setTextSize(14.5f * d); float all = 0;
    for (String s : rows) { int i = s.indexOf(" | "); if (i > 0) foot.add(new String[] {s.substring(0, i), s.substring(i + 3)}); else { StaticLayout x = lines(s, p, out - in - 32 * d, 4); text.add(x); all += x.getHeight() + 11 * d; } }
    StaticLayout title = lines(open.title, new TextPaint(bold), out - in, 2);
    if (rows.isEmpty()) { StaticLayout x = lines("Özet istendi. Bir sonraki eşitlemede bu fiş dolacak.", p, out - in - 32 * d, 3); text.add(x); all += x.getHeight() + 11 * d; }
    float h = 196 * d + title.getHeight() + all + foot.size() * 23 * d, y = Math.max(60 * d, (44 * d + getHeight() - 58 * d - h) / 2);
    Path o = new Path(); int teeth = 26; float s = (r - l) / teeth; o.moveTo(l, y);
    for (int i = 0; i < teeth; i++) { o.lineTo(l + (i + .5f) * s, y - 7 * d); o.lineTo(l + (i + 1) * s, y); }
    o.lineTo(r, y + h); for (int i = teeth; i > 0; i--) { o.lineTo(l + (i - .5f) * s, y + h + 7 * d); o.lineTo(l + (i - 1) * s, y + h); } o.close();
    fill.setColor(Color.WHITE); c.drawPath(o, fill); line.setStrokeWidth(d); c.drawPath(o, line); line.setStrokeWidth(1.3f * d);
    y += 36 * d; middle(c, "Özet fişi", w / 2, y, serifAt(28)); p.setColor(MUTED); p.setTextSize(13 * d); middle(c, fit(open.from + (open.date.isEmpty() ? "" : "  ·  " + open.date), p, out - in), w / 2, y += 21 * d, p);
    dash(c, in, out, y += 14 * d); c.save(); c.translate(in, y += 8 * d); title.draw(c); c.restore(); dash(c, in, out, y += title.getHeight() + 9 * d); y += 10 * d;
    int n = 0; for (StaticLayout x : text) { c.drawText(String.format(Locale.ROOT, "%02d", ++n), in, y + x.getLineBaseline(0), serifAt(15)); c.save(); c.translate(in + 32 * d, y); p.setColor(INK); p.setTextSize(14.5f * d); x.draw(c); c.restore(); y += x.getHeight() + 11 * d; }
    dash(c, in, out, y); y += 2 * d; TextPaint f = new TextPaint(bold); f.setTextSize(14 * d);
    for (String[] x : foot) { y += 23 * d; c.drawText(x[0], in, y, f); right(c, x[1], out, y, f); }
    y += 16 * d; float x = in; int k = hash(open.title); fill.setColor(INK);
    while (x < out - 3 * d) { k = k * 1103515245 + 12345 & 0x7fffffff; float bar = (1 + (k >> 8) % 4) * d * .9f; c.drawRect(x, y, Math.min(out, x + bar), y + 40 * d, fill); x += bar + (1.6f + (k >> 14) % 3) * d; }
  }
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
    if (it.s.name.equals("Takviyeler")) { String ic = Icons.forName(it.r.text); icon(c, ic.isEmpty() ? "kapsul" : ic, getWidth() - m - 24 * d, cy, 24); }
    c.drawLine(m, y + it.h - d / 2, getWidth() - m, y + it.h - d / 2, hair);
    hit(it, y);
  }

  private void bars(Canvas c, Briefing.Section s, float y) {
    float m = m(), left = m + 104 * d, right = getWidth() - m - 138 * d;
    sans.setTextSize(13.5f * d);
    for (Briefing.Measure x : s.measures) {
      if (x.goal == 0 || x.value < 0) continue;
      float cy = y + 14 * d, h = 4 * d; boolean cap = x.label.equals("Harcama"), over = cap && x.value > x.goal;
      icon(c, Icons.forName(x.label), m, cy, 20); c.drawText(fit(x.label, sans, 74 * d), m + 27 * d, cy + 5 * d, sans);
      fill.setColor(LINE); c.drawRect(left, cy - h, right, cy + h, fill);                 // track
      // reached goals are "done" (lila); a passed limit warns (mor); debt is neither
      fill.setColor(over ? MOR : x.value >= x.goal && !cap && !x.label.equals("Borç") ? LILA : INK);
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
    int n = 0, k = 0; for (Briefing.Measure x : s.measures) if (x.goal == 0 && x.value >= 0) n++;
    int per = perRow(n); float w = (getWidth() - 2 * m()) / per;
    sans.setTextSize(13 * d);
    for (Briefing.Measure x : s.measures) {
      if (x.goal > 0 || x.value < 0) continue;
      float l = m() + k % per * w + (k % per > 0 ? 12 * d : 0), t = y + k / per * 58 * d;
      if (k % per > 0) c.drawLine(l - 12 * d, t + 8 * d, l - 12 * d, t + 50 * d, hair);
      c.drawText(Briefing.text(x), l, t + 27 * d, serifAt(20));
      sans.setColor(MUTED); icon(c, Icons.forName(x.label), l, t + 41 * d, 18); c.drawText(fit(x.label, sans, w - 36 * d), l + 22 * d, t + 46 * d, sans); sans.setColor(INK);
      k++;
    }
    sans.setTextSize(16 * d);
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
    if (y > getHeight() - 58 * d) { if (!hold) tab(tabAt(x)); return true; }
    if (open != null) {
      if (hold) return true;
      boolean summary = !receipt && y > readY() + 64 * d && y < readY() + 128 * d;
      if (y < 48 * d && x < getWidth() / 2f) { open = null; }
      else if (receipt ? y < 48 * d : y > readY() && y < readY() + 64 * d) host.read(open);
      else if (summary) { if (!summaries.containsKey(open.title)) host.summary(open); receipt = true; }
      invalidate(); return true;
    }
    if (y < 44 * d && x > getWidth() / 2f) { if (!hold) host.sync(); return true; }
    if (y > 92 * d && y < top() && x > getWidth() * .7f) { if (!hold) turn(x < getWidth() * .84f ? -1 : 1); return true; }
    if (tab == 1 && y > 96 * d && y < top() && x < getWidth() * .6f) {             // one week back or forward
      boolean back = x < getWidth() * .25f; if (!hold && (back || !thisWeek())) week.add(Calendar.DATE, back ? -7 : 7);
      invalidate(); return true;
    }
    for (int i = 0; i < hitBoxes.size(); i++) if (hitBoxes.get(i).contains(x, y)) {
      Item it = hitItems.get(i);
      if (it.kind == SHELF) { if (!hold) open(it.book, false); }
      else if (it.kind == LINKS) {
        Link k = x < getWidth() / 2f ? it.a : it.b;
        if (k != null && !hold) { if (k.url.equals(SETTINGS)) host.settings(); else host.web(k.url); }
      } else if (it.kind == SUMMARY) { if (!hold) tab(1); }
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
