package tr.gk.bugun;

import android.content.Context;
import android.graphics.*;
import android.text.*;
import android.view.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

/** Handwritten pages about one book. Strokes are kept as points on a sheet 1000 units wide: {"ad": title, "s": [{"t": day, "c": [[x, y, x, y, ...], ...]}, ...]}. */
final class Note extends View {
  interface Host { void pen(); void saved(String file); void close(); }
  private static final class Page { final String day; final List<int[]> ink = new ArrayList<>(); Page(String day) { this.day = day; } }

  private static final int INK = 0xFF1A1A1A, MUTED = 0xFF5E5A56, LINE = 0xFFD6D3CE, LILA = 0xFF7A5BB0;
  private final float d = getResources().getDisplayMetrics().density;
  private final TextPaint caps = new TextPaint(Paint.ANTI_ALIAS_FLAG), serif = new TextPaint(Paint.ANTI_ALIAS_FLAG), sans = new TextPaint(Paint.ANTI_ALIAS_FLAG);
  private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(), fill = new Paint();
  private final String title; private final File file; private final Host host; private final List<Page> pages = new ArrayList<>();
  private boolean stylus, rubber, dirty, writing; private int page; private Bitmap sheet; private Canvas on;
  private int[] pts = new int[512]; private int n;

  static File file(File root, String title) {
    String s = java.text.Normalizer.normalize(title.toLowerCase(Locale.ROOT).replace('ı', 'i'), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    return new File(root, "kitapnotlari/" + s.substring(0, Math.min(40, s.length())) + "-" + Integer.toHexString(title.hashCode()) + ".json");
  }
  static int count(File f) { if (!f.exists()) return 0; try { return new JSONObject(Store.read(f)).getJSONArray("s").length(); } catch (JSONException e) { return 0; } }

  /** stylus: a pen has written here before, so a resting hand no longer draws. */
  Note(Context c, String title, File file, boolean stylus, Host host) {
    super(c); this.title = title; this.file = file; this.stylus = stylus; this.host = host;
    caps.setTypeface(DayView.font(c, "inter.ttf", 650)); caps.setTextSize(11 * d); caps.setLetterSpacing(.1f); serif.setTypeface(DayView.font(c, "playfair.ttf", 560)); serif.setTextSize(18 * d); serif.setFontFeatureSettings("'lnum', 'tnum'"); sans.setTypeface(DayView.font(c, "inter.ttf", 450)); sans.setTextSize(15 * d);
    for (TextPaint t : new TextPaint[] {caps, serif, sans}) t.setColor(INK);
    pen.setColor(INK); pen.setStyle(Paint.Style.STROKE); pen.setStrokeWidth(2 * d); pen.setStrokeCap(Paint.Cap.ROUND); pen.setStrokeJoin(Paint.Join.ROUND); setBackgroundColor(DayView.paper);
    try {
      JSONArray s = new JSONObject(Store.read(file)).getJSONArray("s");
      for (int i = 0; i < s.length(); i++) { Page p = new Page(s.getJSONObject(i).getString("t")); JSONArray a = s.getJSONObject(i).getJSONArray("c"); for (int j = 0; j < a.length(); j++) { JSONArray q = a.getJSONArray(j); int[] k = new int[q.length()]; for (int z = 0; z < k.length; z++) k[z] = q.getInt(z); p.ink.add(k); } pages.add(p); }
    } catch (JSONException e) { /* the first note on this book */ }
    if (pages.isEmpty()) pages.add(new Page(today())); page = pages.size() - 1;
  }
  private static String today() { return new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date()); }

  void save() {
    if (!dirty) return; dirty = false;
    try {
      JSONArray s = new JSONArray(); for (Page p : pages) { if (p.ink.isEmpty()) continue; JSONArray c = new JSONArray(); for (int[] k : p.ink) { JSONArray q = new JSONArray(); for (int x : k) q.put(x); c.put(q); } s.put(new JSONObject().put("t", p.day).put("c", c)); }
      Store.write(file, new JSONObject().put("ad", title).put("s", s).toString().getBytes(StandardCharsets.UTF_8)); host.saved(file.getName());
    } catch (JSONException | IOException e) { dirty = true; android.widget.Toast.makeText(getContext(), "Not kaydedilemedi. Cihazda yer kalmamış olabilir.", android.widget.Toast.LENGTH_LONG).show(); }
  }
  void leave() { host.close(); }

  /** Forward from a written last page opens a clean one. */
  void turn(int by) {
    int to = page + by; if (to < 0 || to == pages.size() && pages.get(page).ink.isEmpty()) return;
    if (to == pages.size()) pages.add(new Page(today())); page = to; save(); paint(); invalidate();
  }
  int pageCount() { return pages.size(); }
  int strokes() { return pages.get(page).ink.size(); }

  private float top() { return 48 * d; }
  private float foot() { return getHeight() - 58 * d; }
  private float unit() { return getWidth() / 1000f; }

  @Override protected void onSizeChanged(int w, int h, int ow, int oh) { if (w > 0 && h > 0) { sheet = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); on = new Canvas(sheet); on.clipRect(0, top(), w, foot()); paint(); } }
  private void paint() { if (sheet == null) return; sheet.eraseColor(0); for (int[] k : pages.get(page).ink) stroke(k, k.length, 0); }

  /** Draws the stroke from this point on, its corners rounded through the midpoints. */
  private void stroke(int[] k, int len, int from) {
    float u = unit(), t = top(); if (len < 4) { on.drawPoint(k[0] * u, k[1] * u + t, pen); return; }
    Path p = new Path(); int a = Math.max(0, from - 4); float x = k[a] * u, y = k[a + 1] * u + t; if (a > 0) { x = (k[a] + k[a + 2]) / 2f * u; y = (k[a + 1] + k[a + 3]) / 2f * u + t; a += 2; } p.moveTo(x, y);
    for (int i = a; i + 3 < len; i += 2) p.quadTo(k[i] * u, k[i + 1] * u + t, (k[i] + k[i + 2]) / 2f * u, (k[i + 1] + k[i + 3]) / 2f * u + t);
    p.lineTo(k[len - 2] * u, k[len - 1] * u + t); on.drawPath(p, pen);
  }

  @Override protected void onDraw(Canvas c) {
    float w = getWidth(), m = 22 * d; line.setColor(LINE); line.setStrokeWidth(d); for (float y = top() + 44 * d; y < foot() - 8 * d; y += 36 * d) c.drawLine(m, y, w - m, y, line);
    if (sheet != null) c.drawBitmap(sheet, 0, 0, null);
    line.setColor(INK); line.setStrokeWidth(2 * d); c.drawLine(m, 44 * d, w - m, 44 * d, line); String s = "‹  " + (page + 1) + " / " + pages.size() + "  ›"; c.drawText(s, w - m - serif.measureText(s), 32 * d, serif);
    String day = pages.get(page).day; try { day = new SimpleDateFormat("d MMM", new Locale("tr", "TR")).format(new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(day)); } catch (java.text.ParseException e) { /* as written */ }
    c.drawText(TextUtils.ellipsize("‹  " + title.toUpperCase(new Locale("tr", "TR")), caps, w * .46f, TextUtils.TruncateAt.END).toString(), m, 30 * d, caps); sans.setColor(MUTED); sans.setTextSize(13.5f * d); c.drawText(day, w * .57f, 31 * d, sans); sans.setTextSize(15 * d); sans.setColor(INK);
    line.setStrokeWidth(1.3f * d); c.drawLine(m, foot(), w - m, foot(), line); String[] b = {"Kalem", "Silgi", "Geri al", "Yeni sayfa"};
    for (int i = 0; i < 4; i++) { float cx = m + (w - 2 * m) * (i + .5f) / 4, t = sans.measureText(b[i]); c.drawText(b[i], cx - t / 2, foot() + 34 * d, sans); if (i == (rubber ? 1 : 0)) { fill.setColor(LILA); c.drawRect(cx - t / 2, foot() + 41 * d, cx + t / 2, foot() + 44 * d, fill); } }
  }

  @Override public boolean onTouchEvent(MotionEvent e) {
    int tool = e.getToolType(0); boolean isPen = tool == MotionEvent.TOOL_TYPE_STYLUS || tool == MotionEvent.TOOL_TYPE_ERASER; float x = e.getX(), y = e.getY();
    boolean wipe = rubber || tool == MotionEvent.TOOL_TYPE_ERASER || isPen && (e.getButtonState() & MotionEvent.BUTTON_STYLUS_PRIMARY) != 0;
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        if (isPen && !stylus) { stylus = true; host.pen(); }
        if (y < top()) { if (x < getWidth() * .5f) leave(); else if (x > getWidth() * .7f) turn(x < getWidth() * .84f ? -1 : 1); return true; }
        if (y > foot()) { int i = Math.max(0, Math.min(3, (int) ((x - 22 * d) * 4 / (getWidth() - 44 * d)))); if (i < 2) rubber = i == 1; else if (i == 2) { List<int[]> k = pages.get(page).ink; if (!k.isEmpty()) { k.remove(k.size() - 1); dirty = true; paint(); } } else turn(pages.size() - page); invalidate(); return true; }
        if (!isPen && stylus) return true;                     // a resting hand
        writing = true; n = 0; requestUnbufferedDispatch(e); // points as they come, not once a frame
        if (wipe) wipe(x, y); else { put(x, y); stroke(pts, n, 0); } break;
      case MotionEvent.ACTION_MOVE:
        if (!writing) return true; int from = n;
        for (int h = 0; h < e.getHistorySize(); h++) if (wipe) wipe(e.getHistoricalX(h), e.getHistoricalY(h)); else put(e.getHistoricalX(h), e.getHistoricalY(h));
        if (wipe) wipe(x, y); else { put(x, y); if (n > from) stroke(pts, n, from); } break;
      case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
        if (writing && n > 0) { pages.get(page).ink.add(Arrays.copyOf(pts, n)); dirty = true; if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) pages.get(page).ink.remove(pages.get(page).ink.size() - 1); paint(); } writing = false; n = 0; break;
      default: return true;
    }
    invalidate(); return true;
  }
  private void put(float x, float y) {
    int a = Math.round(x / unit()), b = Math.round((Math.max(top(), Math.min(foot(), y)) - top()) / unit()); if (n > 1 && Math.abs(pts[n - 2] - a) + Math.abs(pts[n - 1] - b) < 2) return;
    if (n + 2 > pts.length) pts = Arrays.copyOf(pts, n * 2); pts[n++] = a; pts[n++] = b;
  }
  private void wipe(float x, float y) {
    float a = x / unit(), b = (y - top()) / unit(), r = 12 * d / unit(); boolean any = false;
    for (Iterator<int[]> i = pages.get(page).ink.iterator(); i.hasNext(); ) { int[] k = i.next(); for (int j = 0; j < k.length; j += 2) { int z = j + 3 < k.length ? j + 2 : j; if (near(a, b, k[j], k[j + 1], k[z], k[z + 1]) < r) { i.remove(); any = true; break; } } }
    if (any) { dirty = true; paint(); }
  }
  private static double near(float x, float y, float ax, float ay, float bx, float by) { float vx = bx - ax, vy = by - ay, q = vx * vx + vy * vy, t = q == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * vx + (y - ay) * vy) / q)); return Math.hypot(x - ax - t * vx, y - ay - t * vy); }
}
