package tr.gk.bugun;

import android.content.Context;
import android.graphics.*;
import android.text.*;
import android.view.*;
import java.util.*;

/** The day page, drawn for colour e-ink: black text, the Dashboard's lila on the marks only, whole pages instead of scrolling, no animation. */
final class DayView extends View {
  interface Host { void toggled(Briefing.Section s, Briefing.Row r, boolean cancel); void sync(); void settings(); }

  private static final class Item {          // one block that never splits across pages
    Briefing.Section s; Briefing.Row r; int kind; float h; StaticLayout text;
  }
  private static final int HEAD = 0, ROW = 1, NUMBERS = 2, BARS = 3;
  private static final int LILA = 0xFF7A5BB0, LILA2 = 0xFFE8E1F3, MOR = 0xFF3E2063;   // the Dashboard's colours
  private static final Locale TR = new Locale("tr", "TR");

  private final float d = getResources().getDisplayMetrics().density;
  private final TextPaint sans = new TextPaint(Paint.ANTI_ALIAS_FLAG), bold = new TextPaint(Paint.ANTI_ALIAS_FLAG),
      serif = new TextPaint(Paint.ANTI_ALIAS_FLAG), caps = new TextPaint(Paint.ANTI_ALIAS_FLAG);
  private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG), dots = new Paint();
  private final List<List<Item>> pages = new ArrayList<>();
  private final List<RectF> hitBoxes = new ArrayList<>(); private final List<Item> hitItems = new ArrayList<>();
  private Briefing b; private Calendar date = Calendar.getInstance(); private String status = ""; private int page;
  Host host;

  DayView(Context c) {
    super(c);
    Typeface inter = font(c, "inter.ttf", 450), interBold = font(c, "inter.ttf", 650), play = font(c, "playfair.ttf", 560);
    sans.setTypeface(inter); bold.setTypeface(interBold); serif.setTypeface(play); caps.setTypeface(interBold);
    sans.setTextSize(16 * d); bold.setTextSize(16 * d); caps.setTextSize(11 * d); caps.setLetterSpacing(.14f);
    line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(1.2f * d);
    dots.setStyle(Paint.Style.STROKE); dots.setStrokeWidth(d); dots.setPathEffect(new DashPathEffect(new float[] {d, 2 * d}, 0));
    setBackgroundColor(Color.WHITE); setFocusable(true);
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
  void status(String s) { status = s; invalidate(); }
  int pageCount() { return pages.size(); }
  void turn(int by) { int p = Math.max(0, Math.min(pages.size() - 1, page + by)); if (p != page) { page = p; invalidate(); } }

  @Override protected void onSizeChanged(int w, int h, int ow, int oh) { layoutPages(); }

  private float m() { return 22 * d; }
  private float top() { return 136 * d; }
  private float bottom() { return getHeight() - 54 * d; }
  private static int perRow(int n) { return n <= 4 ? Math.max(n, 1) : n <= 6 ? 3 : 4; }

  private void layoutPages() {
    pages.clear();
    if (b == null || getWidth() == 0) return;
    List<Item> flow = new ArrayList<>();
    for (Briefing.Section s : b.sections) {
      if (s.rows.isEmpty() && s.measures.isEmpty()) continue;
      add(flow, s, null, HEAD, 36 * d);
      int numbers = 0, bars = 0;
      for (Briefing.Measure x : s.measures) if (x.goal > 0) bars++; else numbers++;
      if (bars > 0) add(flow, s, null, BARS, bars * 28 * d + 6 * d);
      if (numbers > 0) add(flow, s, null, NUMBERS, (numbers + perRow(numbers) - 1) / perRow(numbers) * 58 * d + 4 * d);
      for (Briefing.Row r : s.rows) {
        Item it = add(flow, s, r, ROW, 0);
        float x = textLeft(s, r);
        it.text = StaticLayout.Builder.obtain(r.text, 0, r.text.length(), sans, (int) (getWidth() - m() - x))
            .setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END).setLineSpacing(0, 1.02f).build();
        it.h = Math.max(s.daily() ? 35 * d : 46 * d, it.text.getHeight() + (s.daily() ? 10 : 16) * d);
      }
    }
    float room = bottom() - top(), y = 0; List<Item> cur = new ArrayList<>();
    for (int i = 0; i < flow.size(); i++) {
      Item it = flow.get(i);
      float need = it.h;
      if (it.kind == HEAD) {                 // start a section here only if all of it or its first three blocks fit
        for (int k = i + 1, n = 0; k < flow.size() && flow.get(k).s == it.s && n < 3; k++, n++) need += flow.get(k).h;
      }
      if (!cur.isEmpty() && y + need > room) {
        pages.add(cur); cur = new ArrayList<>(); y = 0;
        if (it.kind != HEAD) { Item h = add(cur, it.s, null, HEAD, 36 * d); y = h.h; }         // repeat the heading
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
    c.drawText(b == null ? "BUGÜN" : b.kicker.toUpperCase(TR), m, 24 * d, caps);
    right(c, status, w - m, 24 * d, caps);
    String num = String.valueOf(date.get(Calendar.DAY_OF_MONTH));
    serifAt(60).setColor(MOR); c.drawText(num, m - 2 * d, 80 * d, serif); serif.setColor(Color.BLACK);
    float x = m + serif.measureText(num) + 10 * d;
    c.drawText(new java.text.SimpleDateFormat("EEEE", TR).format(date.getTime()), x, 58 * d, serifAt(25));
    c.drawText(new java.text.SimpleDateFormat("MMMM", TR).format(date.getTime()), x, 79 * d, bold);
    if (b == null) { rule(c, 94 * d, 1.6f); return; }
    int[] n = b.counts();
    right(c, n[0] + "/" + n[1], w - m, 58 * d, serifAt(25));
    right(c, "TAMAM", w - m, 78 * d, caps);
    rule(c, 94 * d, 1.6f);
    sans.setTextSize(13.5f * d);
    c.drawText(TextUtils.ellipsize(b.sub, sans, w - 2 * m, TextUtils.TruncateAt.END).toString(), m, 112 * d, sans);
    if (b.hasWeather) c.drawText(weather(b.weather) + "  " + b.low + "° / " + b.high + "°", m, 130 * d, sans);
    sans.setTextSize(16 * d);

    float y = top();
    if (pages.isEmpty()) c.drawText("Bugün için satır yok.", m, y + 30 * d, sans);
    else for (Item it : pages.get(page)) {
      if (it.kind == HEAD) {
        rule(c, y + 5 * d, 1);
        c.drawText(it.s.name.toUpperCase(TR) + (it.s.daily() ? "  ·  " + it.s.done() + "/" + it.s.rows.size() : ""), m, y + 25 * d, caps);
      } else if (it.kind == ROW) row(c, it, y);
      else if (it.kind == BARS) bars(c, it.s, y);
      else numbers(c, it.s, y);
      y += it.h;
    }
    float f = getHeight() - 20 * d;
    rule(c, getHeight() - 48 * d, 1);
    c.drawText("AYARLAR", m, f, caps);
    right(c, "EŞİTLE", w - m, f, caps);
    String p = "‹   " + (page + 1) + " / " + Math.max(1, pages.size()) + "   ›";
    c.drawText(p, (w - serifAt(18).measureText(p)) / 2, f + d, serif);
  }

  private void row(Canvas c, Item it, float y) {
    float m = m(), cy = y + it.h / 2, r = 9.5f * d, cx = m + r + d, x = textLeft(it.s, it.r), ty = y + (it.h - it.text.getHeight()) / 2;
    boolean done = it.r.done(), off = it.r.cancelled();
    if (done) {
      fill.setColor(LILA); c.drawCircle(cx, cy, r, fill); line.setColor(MOR); c.drawCircle(cx, cy, r, line);
      line.setColor(Color.WHITE); line.setStrokeWidth(2 * d);
      Path k = new Path(); k.moveTo(cx - 4.2f * d, cy + .2f * d); k.lineTo(cx - 1.2f * d, cy + 3.4f * d); k.lineTo(cx + 4.4f * d, cy - 3.4f * d); c.drawPath(k, line);
      line.setColor(Color.BLACK); line.setStrokeWidth(1.2f * d);
    } else {
      c.drawCircle(cx, cy, r, line);
      if (off) c.drawLine(cx - 4.5f * d, cy, cx + 4.5f * d, cy, line);
    }
    if (!it.r.time.isEmpty()) c.drawText(it.r.time, m + 34 * d, ty + it.text.getLineBaseline(0), serifAt(16));
    sans.setStrikeThruText(done || off);
    c.save(); c.translate(x, ty); it.text.draw(c); c.restore();
    sans.setStrikeThruText(false);
    c.drawLine(m, y + it.h - d / 2, getWidth() - m, y + it.h - d / 2, dots);
    hitBoxes.add(new RectF(0, y, getWidth(), y + it.h)); hitItems.add(it);
  }

  private void bars(Canvas c, Briefing.Section s, float y) {
    float m = m(), left = m + 92 * d, right = getWidth() - m - 138 * d;
    sans.setTextSize(13.5f * d);
    for (Briefing.Measure x : s.measures) {
      if (x.goal == 0) continue;
      float cy = y + 14 * d, h = 5 * d;
      c.drawText(x.label, m, cy + 5 * d, sans);
      if (x.value < 0) c.drawLine(left, cy, right, cy, dots);
      else {
        fill.setColor(LILA2); c.drawRect(left, cy - h, right, cy + h, fill);
        fill.setColor(LILA); c.drawRect(left, cy - h, left + (right - left) * Math.min(1f, (float) x.value / x.goal), cy + h, fill);
        line.setColor(MOR); c.drawRect(left, cy - h, right, cy + h, line); line.setColor(Color.BLACK);
        if (x.value > x.goal) c.drawRect(right + 2.5f * d, cy - h, right + 4.5f * d, cy + h, fill);
      }
      String t = Briefing.text(x);
      float room = getWidth() - m - right - 8 * d, size = 13.5f * d;
      while (sans.measureText(t) > room && size > 9 * d) sans.setTextSize(size -= d / 2);
      right(c, t, getWidth() - m, cy + 5 * d, sans);
      sans.setTextSize(13.5f * d);
      y += 28 * d;
    }
    sans.setTextSize(16 * d);
  }

  private void numbers(Canvas c, Briefing.Section s, float y) {
    int n = 0, k = 0; for (Briefing.Measure x : s.measures) if (x.goal == 0) n++;
    int per = perRow(n); float w = (getWidth() - 2 * m()) / per;
    sans.setTextSize(13 * d);
    for (Briefing.Measure x : s.measures) {
      if (x.goal > 0) continue;
      float l = m() + k % per * w + (k % per > 0 ? 12 * d : 0), t = y + k / per * 58 * d;
      if (k % per > 0) c.drawLine(l - 12 * d, t + 8 * d, l - 12 * d, t + 50 * d, dots);
      c.drawText(Briefing.text(x), l, t + 27 * d, serifAt(20));
      c.drawText(x.label, l, t + 46 * d, sans);
      k++;
    }
    sans.setTextSize(16 * d);
  }

  private static String weather(String k) {
    switch (k) {
      case "gunes": return "Güneşli"; case "parcali": return "Parçalı bulutlu"; case "bulut": return "Bulutlu"; case "sis": return "Sisli";
      case "yagmur": return "Yağmurlu"; case "kar": return "Karlı"; case "firtina": return "Fırtınalı"; default: return "";
    }
  }
  private void rule(Canvas c, float y, float w) { line.setStrokeWidth(w * d); c.drawLine(m(), y, getWidth() - m(), y, line); line.setStrokeWidth(1.2f * d); }
  private static void right(Canvas c, String s, float x, float y, Paint p) { c.drawText(s, x - p.measureText(s), y, p); }

  boolean tap(float x, float y, boolean hold) {
    if (host == null) return false;
    if (y > getHeight() - 48 * d) {
      if (hold) return true;
      float w = getWidth();
      if (x < w * .28f) host.settings(); else if (x > w * .72f) host.sync(); else turn(x < w / 2 ? -1 : 1);
      return true;
    }
    for (int i = 0; i < hitBoxes.size(); i++) if (hitBoxes.get(i).contains(x, y)) {
      Item it = hitItems.get(i); host.toggled(it.s, it.r, hold && !it.s.daily()); invalidate(); return true;
    }
    return false;
  }
}
