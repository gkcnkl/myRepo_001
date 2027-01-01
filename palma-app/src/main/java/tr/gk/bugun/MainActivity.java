package tr.gk.bugun;

import android.app.*;
import android.content.*;
import android.content.pm.PackageInstaller;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.speech.tts.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.BreakIterator;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public final class MainActivity extends Activity implements DayView.Host {
  private final ExecutorService net = Executors.newSingleThreadExecutor();
  private final Handler ui = new Handler(Looper.getMainLooper());
  private final Runnable push = this::sync;
  private final Map<String, Character> marks = new HashMap<>();   // this device's marks for the day below
  private final Map<String, Bitmap> covers = new HashMap<>();
  private SharedPreferences p; private DayView v; private Briefing b; private Store store; private boolean busy, again;
  private List<DayView.Habit> habits = new ArrayList<>(); private List<DayView.Book> books = new ArrayList<>();

  @Override protected void onCreate(Bundle s) {
    super.onCreate(s);
    p = getSharedPreferences("bugun", MODE_PRIVATE); store = new Store(getFilesDir());
    v = new DayView(this); v.host = this; v.art = this::cover; v.setFitsSystemWindows(true); setContentView(v);
    load(); shelves();
    registerInstaller();
    if (p.getString("token", "").isEmpty()) settings();
  }
  @Override protected void onResume() { super.onResume(); show(); if (!p.getString("token", "").isEmpty()) sync(); }
  @Override protected void onPause() { super.onPause(); if (note != null) note.save(); if (ui.hasCallbacks(push)) { ui.removeCallbacks(push); sync(); } }
  @Override protected void onDestroy() { super.onDestroy(); unregisterReceiver(installed); if (tts != null) tts.shutdown(); net.shutdown(); }
  @Override public void onBackPressed() { if (note != null) note.leave(); else if (!v.back()) super.onBackPressed(); }

  @Override public boolean onKeyDown(int k, KeyEvent e) {   // the Palma's volume and page keys turn pages; while it reads aloud, volume is volume
    boolean volume = k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_VOLUME_UP;
    if (volume && on) return super.onKeyDown(k, e);
    if (note != null && (volume || k == KeyEvent.KEYCODE_PAGE_DOWN || k == KeyEvent.KEYCODE_PAGE_UP)) { note.turn(k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_PAGE_DOWN ? 1 : -1); return true; }
    if (k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_PAGE_DOWN) { v.turn(1); return true; }
    if (k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_PAGE_UP) { v.turn(-1); return true; }
    return super.onKeyDown(k, e);
  }
  @Override public boolean onKeyUp(int k, KeyEvent e) { return !on && (k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_VOLUME_UP) || super.onKeyUp(k, e); }

  private static String now(String f) { return new SimpleDateFormat(f, Locale.ROOT).format(new Date()); }

  /** Everything but the shelves, from the files on the device. */
  private void load() {
    Icons.words(store.text("ikonlar.txt")); v.links(Links.parse(store.text("defter.txt")));
    String text = store.text("brifing.txt"); marks.clear();
    if (text.isEmpty()) { b = null; habits = store.habits(); }
    else {
      b = Briefing.parse(text);
      if (b.day.isEmpty()) b.day = p.getString("indi", now("yyyy-MM-dd"));   // a file without "# gun:" counts for the day it came
      habits = store.habits(b, week());
      b.fill(habits, (date().get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1);
      if (b.day.equals(p.getString("isaretGunu", ""))) try {                 // marks never move to another day
        JSONObject o = new JSONObject(p.getString("isaretler", "{}"));
        for (Iterator<String> i = o.keys(); i.hasNext(); ) { String k = i.next(); marks.put(k, o.getString(k).charAt(0)); }
      } catch (JSONException e) { /* start clean */ }
      for (Briefing.Section s : b.sections) for (Briefing.Row r : s.rows) {
        Character c = marks.get(Briefing.key(s, r)); if (c != null) r.local = c;
        DayView.Habit h = s.daily() ? habit(s.name, Briefing.record(s, r)) : null; if (h == null) continue;
        if (h.done.contains(b.day) && r.local == 0) r.local = 'x'; else if (r.done() && h.done.add(b.day)) store.habit(b.day, s.name, Briefing.record(s, r), true);   // the day page and the week show the same mark
      }
    }
    v.habits(habits, Calendar.getInstance());
  }
  private DayView.Habit habit(String group, String name) { for (DayView.Habit h : habits) if (h.group.equals(group) && Briefing.record(h.name).equals(name)) return h; return null; }
  private Set<String> week() {
    Set<String> l = new HashSet<>(); Calendar c = date(); c.add(Calendar.DATE, -((c.get(Calendar.DAY_OF_WEEK) + 5) % 7));
    for (int i = 0; i < 7; i++, c.add(Calendar.DATE, 1)) l.add(DayView.key(c));
    return l;
  }
  private Calendar date() { Calendar c = Calendar.getInstance(); if (b != null) try { c.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(b.day)); } catch (java.text.ParseException e) { /* today */ } return c; }

  private void show() {
    System.arraycopy(store.drinks(now("yyyy-MM-dd")), 0, v.drunk, 0, v.drunk.length);
    v.show(b, date(), p.getString("esitlendi", ""));
  }

  /** The newsletters are opened one by one for their titles, away from the screen's thread. */
  private void shelves() {
    net.execute(() -> { List<DayView.Book> l = store.books(); List<DayView.Entry> e = store.entries(l); ui.post(() -> { if (isDestroyed() || v.reading()) return; books = l; v.books(l); v.entries(e); }); });
  }

  private Bitmap cover(String show) {
    if (!covers.containsKey(show)) covers.put(show, BitmapFactory.decodeFile(new File(store.dir, "kapaklar/" + Store.fileName(show)).getPath()));
    return covers.get(show);
  }

  private void changed() { p.edit().putBoolean("bekliyor", true).apply(); ui.removeCallbacks(push); ui.postDelayed(push, 8000); }

  @Override public void toggled(Briefing.Section s, Briefing.Row r, boolean cancel) {
    if (r.server != ' ') { toast("Bu satır zaten işaretli. Geri almak için Dashboard'u ya da Superfocus'u kullan."); return; }
    char want = cancel ? '-' : 'x';
    r.local = r.local == want || (!cancel && r.local == '-') ? 0 : want;
    if (r.local == 0) marks.remove(Briefing.key(s, r)); else marks.put(Briefing.key(s, r), r.local);
    JSONObject o = new JSONObject();
    try { for (Map.Entry<String, Character> e : marks.entrySet()) o.put(e.getKey(), e.getValue().toString()); } catch (JSONException e) { /* plain strings */ }
    p.edit().putString("isaretGunu", b.day).putString("isaretler", o.toString()).apply();
    if (s.daily()) {
      boolean yes = r.local == 'x'; store.habit(b.day, s.name, Briefing.record(s, r), yes);
      DayView.Habit h = habit(s.name, Briefing.record(s, r)); if (h != null) { if (yes) h.done.add(b.day); else h.done.remove(b.day); }
    } else if (s.name.equals("Dinlenecekler")) { store.heard(r.text, r.local == 'x' ? now("yyyy-MM-dd") : null); v.entries(store.entries(books)); }
    changed();
  }

  @Override public void habit(DayView.Habit h, String day) {
    if (b != null && day.equals(b.day)) for (Briefing.Section s : b.sections) if (s.name.equals(h.group)) for (Briefing.Row r : s.rows) if (Briefing.record(s, r).equals(Briefing.record(h.name))) { toggled(s, r, false); return; }
    boolean yes = !h.done.remove(day); if (yes) h.done.add(day);
    store.habit(day, h.group, h.name, yes); changed();
  }

  @Override public void drink(int kind, int by) { v.drunk[kind] = Math.max(0, v.drunk[kind] + by); store.drinks(now("yyyy-MM-dd"), v.drunk); v.invalidate(); changed(); }

  /* shelf */

  @Override public void progress(DayView.Book k) { store.percent(k, k.percent, now("yyyy-MM-dd HH:mm")); changed(); }
  @Override public void finished(DayView.Book k) { k.percent = k.percent >= 100 ? 0 : 100; progress(k); if (!k.letter()) { k.count(); shelves(); } v.entries(store.entries(books)); v.invalidate(); }
  @Override public void read(DayView.Book k) { if (k.letter()) letter(k); else for (String[] l : Links.parse(store.text("defter.txt"))) if (l[1].equals("Kütüphanem")) { web(l[3]); return; } }
  @Override public void at(DayView.Book k, String day, int value) {
    k.set(day, value); store.days(k); boolean end = k.total > 0 && k.at() >= k.total;
    if (end != k.percent >= 100 && k.total > 0) finished(k); else { k.count(); shelves(); changed(); v.invalidate(); }   // the last page finishes the book
  }
  /** Typed numbers: a day's place, or with no day the book's length and whether it is counted in pages or minutes. */
  @Override public void ask(DayView.Book k, String day) {
    LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); int q = (int) (22 * getResources().getDisplayMetrics().density); l.setPadding(q, q / 2, q, 0);
    EditText n = new EditText(this); n.setInputType(InputType.TYPE_CLASS_NUMBER); int now = day == null ? k.total : k.at(day); n.setText(now > 0 ? String.valueOf(now) : ""); n.selectAll(); l.addView(n);
    CheckBox min = new CheckBox(this); min.setText("Sesli kitap, dakikayla say"); min.setChecked(k.unit.equals("dakika")); if (day == null) l.addView(min);
    new AlertDialog.Builder(this).setTitle(day == null ? "Kitabın toplamı" : "Kaldığım " + k.unit).setView(l).setNegativeButton("Vazgeç", null).setPositiveButton("Kaydet", (a, w) -> {
      int x; try { x = Integer.parseInt(n.getText().toString().trim()); } catch (NumberFormatException e) { return; }
      if (day != null) { at(k, day, x); return; }
      k.total = x; k.unit = min.isChecked() ? "dakika" : "sayfa"; store.days(k); k.count(); shelves(); changed(); v.invalidate();
    }).show();
  }

  /* handwriting */

  private Note note;
  @Override public void note(DayView.Book k) {
    note = new Note(this, k.title, Note.file(getFilesDir(), k.title), p.getBoolean("kalem", false), new Note.Host() {
      public void pen() { p.edit().putBoolean("kalem", true).apply(); }
      public void saved(String file) { Set<String> w = new HashSet<>(p.getStringSet("notlar", Collections.<String>emptySet())); w.add(file); p.edit().putStringSet("notlar", w).apply(); changed(); }
      public void close() { closeNote(); store.fill(k); v.invalidate(); }
    });
    note.setFitsSystemWindows(true); setContentView(note);
  }
  private void closeNote() { if (note == null) return; note.save(); note = null; setContentView(v); }

  @Override public void listen(DayView.Book k) { if (letter(k)) voice("oku"); }
  private boolean letter(DayView.Book k) {
    try { text = new Epub(new File(store.dir, "kitaplar/" + k.file)).text(); } catch (IOException | RuntimeException e) { text = ""; }
    if (text.isEmpty()) { toast("Bu bülten açılamadı. Eşitleyip yeniden dene."); return false; }
    reading = k; parts = sentences(text, Locale.forLanguageTag(k.lang)); cur = -1; v.read(k, text); v.rate(speed()); return true;
  }

  @Override public void web(String url) {
    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (ActivityNotFoundException e) { toast("Bu cihazda tarayıcı bulunamadı."); }
  }

  /* reading aloud, with the device's own voice */

  private static final float[] SPEEDS = {1, 1.25f, 1.5f, .8f};
  private TextToSpeech tts; private boolean ready, on; private volatile int turn; private int cur = -1; private String text = ""; private List<int[]> parts = new ArrayList<>(); private DayView.Book reading;
  private float speed() { return SPEEDS[p.getInt("hiz", 0) % SPEEDS.length]; }

  /** {start, end} of every sentence; very long ones are cut, because engines refuse them. */
  static List<int[]> sentences(String t, Locale l) {
    List<int[]> o = new ArrayList<>(); BreakIterator i = BreakIterator.getSentenceInstance(l);
    for (int p = 0, q; p < t.length(); p = q + 1) {            // a line break always ends one: headings have no full stop
      q = t.indexOf('\n', p); if (q < 0) q = t.length(); i.setText(t.substring(p, q));
      for (int a = i.first(), z = i.next(); z != BreakIterator.DONE; a = z, z = i.next()) {
      int s = p + a, e = p + z; while (s < e && Character.isWhitespace(t.charAt(s))) s++; while (e > s && Character.isWhitespace(t.charAt(e - 1))) e--;
      for (; e - s > 1500; ) { int c = t.lastIndexOf(' ', s + 1500); if (c <= s) c = s + 1500; o.add(new int[] {s, c}); s = c; while (s < e && Character.isWhitespace(t.charAt(s))) s++; }
      if (e > s) o.add(new int[] {s, e});
      }
    }
    return o;
  }

  @Override public void voice(String what) {
    switch (what) {
      case "dur": silence(); break;
      case "hiz": p.edit().putInt("hiz", (p.getInt("hiz", 0) + 1) % SPEEDS.length).apply(); v.rate(speed()); if (on) speak(cur); break;
      case "geri": case "ileri": {
        int i = Math.max(0, Math.min(parts.size() - 1, (cur < 0 ? at(v.place()) : cur) + (what.equals("geri") ? -1 : 1)));
        if (on) speak(i); else { cur = i; int[] s = parts.get(i); v.mark(s[0], s[1], s[0], s[0]); } break;
      }
      default: speak(at(v.place()));
    }
  }
  private int at(int place) { for (int i = 0; i < parts.size(); i++) if (parts.get(i)[1] > place) return i; return Math.max(0, parts.size() - 1); }
  private void silence() { turn++; on = false; if (tts != null) tts.stop(); v.speaking(false); }

  private void speak(int from) {
    if (tts == null) {
      tts = new TextToSpeech(this, st -> ui.post(() -> {
        if (isDestroyed()) return;
        if (st != TextToSpeech.SUCCESS) { tts = null; toast("Bu cihazda sesli okuma motoru yok. Play Store'dan \"Google Konuşma Hizmetleri\"ni kurabilirsin."); return; }
        ready = true; tts.setOnUtteranceProgressListener(heard); if (v.reading()) speak(from);
      }));
      return;
    }
    if (!ready || parts.isEmpty()) return;
    int l = tts.setLanguage(Locale.forLanguageTag(reading.lang));
    if (l == TextToSpeech.LANG_MISSING_DATA || l == TextToSpeech.LANG_NOT_SUPPORTED) { toast("Bu dilin sesi cihazda yüklü değil: " + Locale.forLanguageTag(reading.lang).getDisplayLanguage(new Locale("tr")) + ". Android ayarlarında Metin okuma bölümünden indirebilirsin."); return; }
    tts.setSpeechRate(speed()); int t = ++turn; tts.stop(); on = true; cur = from; v.speaking(true);
    for (int i = from; i < parts.size(); i++) tts.speak(text.substring(parts.get(i)[0], parts.get(i)[1]), TextToSpeech.QUEUE_ADD, null, t + ":" + i);   // all at once, so the voice goes on with the screen off
  }

  private final UtteranceProgressListener heard = new UtteranceProgressListener() {
    private void with(String id, java.util.function.IntConsumer f) { String[] q = id.split(":"); ui.post(() -> { if (Integer.parseInt(q[0]) == turn && v.reading()) f.accept(Integer.parseInt(q[1])); }); }
    @Override public void onStart(String id) { with(id, i -> { cur = i; int[] s = parts.get(i); int before = reading.percent; v.mark(s[0], s[1], s[0], s[0]); if (reading.percent != before) progress(reading); }); }
    @Override public void onRangeStart(String id, int a, int z, int frame) { with(id, i -> { int s = parts.get(i)[0]; v.mark(s, parts.get(i)[1], s + a, s + z); }); }
    @Override public void onDone(String id) { with(id, i -> { if (i < parts.size() - 1) return; int[] s = parts.get(i); v.mark(s[0], s[1], s[1], s[1]); silence(); }); }
    @Override public void onError(String id) { with(id, i -> { silence(); toast("Sesli okuma durdu. Yeniden başlatmak için Sürdür'e dokun."); }); }
  };

  /* sync */

  @Override public void sync() {
    ui.removeCallbacks(push);
    final String token = p.getString("token", ""), repo = p.getString("repo", "");
    if (token.isEmpty() || repo.isEmpty()) { settings(); return; }
    if (busy) { again = true; return; }
    busy = true; v.status("EŞİTLENİYOR");
    final boolean send = (p.getBoolean("bekliyor", false) || !version().equals(p.getString("bildirilen", ""))) && b != null;   // a new version tells the repository so
    Calendar week = Calendar.getInstance(); week.add(Calendar.DATE, -14);
    final String out = send ? b.deviceFile(now("yyyy-MM-dd HH:mm")) + "# surum | " + version() + "\n" + store.lines(DayView.key(week)) : null;
    if (send) p.edit().putBoolean("bekliyor", false).apply();
    final Set<String> ink = new HashSet<>(p.getStringSet("notlar", Collections.<String>emptySet())); p.edit().remove("notlar").apply();
    net.execute(() -> {
      String err = null; boolean sent = !send, got = false; Set<String> fresh = new HashSet<>();
      try {
        GitHub g = new GitHub(repo, token);
        if (send) { g.write("palma.txt", out, "Palma: işaretler"); sent = true; }
        for (Iterator<String> i = ink.iterator(); i.hasNext(); ) { String n = i.next(); g.write("kitapnotlari/" + n, Store.read(new File(getFilesDir(), "kitapnotlari/" + n)), "Palma: kitap notu"); i.remove(); }
        pull(g, fresh); got = true;
      } catch (GitHub.Fail f) {
        err = f.code == 401 ? "Anahtar geçersiz ya da süresi dolmuş." : f.code == 403 || f.code == 404 ? "Anahtarın bu depoya izni yok ya da depo adı yanlış." : "GitHub hatası: " + f.code;
      } catch (Exception e) { err = "Bağlantı yok. İşaretlerin bu cihazda duruyor."; }
      final String er = err; final boolean ok = sent, all = got;
      ui.post(() -> {
        busy = false;
        SharedPreferences.Editor ed = p.edit();
        if (!ok) ed.putBoolean("bekliyor", true); else if (send) ed.putString("bildirilen", version());
        if (!ink.isEmpty()) { ink.addAll(p.getStringSet("notlar", Collections.<String>emptySet())); ed.putStringSet("notlar", ink); }
        if (fresh.contains("brifing.txt")) ed.putString("indi", now("yyyy-MM-dd"));
        if (all) ed.putString("esitlendi", "EŞİTLENDİ " + now("HH:mm"));
        ed.apply();
        if (isDestroyed()) return;
        if (!fresh.isEmpty()) { covers.clear(); if (fresh.contains("brifing.txt") || fresh.contains("aliskanlik.txt") || fresh.contains("defter.txt") || fresh.contains("ikonlar.txt")) load(); shelves(); }
        show();
        if (er != null) toast(er);
        Update u = waiting(); if (u != null && er == null && !u.version.equals(p.getString("soruldu", ""))) { p.edit().putString("soruldu", u.version).apply(); offer(u); }   // asked once; later from the settings
        if (again) { again = false; sync(); }
      });
    });
  }

  /** Brings what changed in the repository, by sha; a file counts as known only once it is safely on the device. */
  private void pull(GitHub g, Set<String> fresh) throws Exception {
    JSONArray root = g.list("");
    for (int i = 0; i < root.length(); i++) {
      JSONObject f = root.getJSONObject(i); String n = f.getString("name"), sha = f.getString("sha");
      if (sha.equals(p.getString("sha/" + n, ""))) continue;
      if (Arrays.asList(Store.FILES).contains(n)) Store.write(new File(store.dir, n), g.blob(sha));
      else if (n.equals("kitaplar") || n.equals("kapaklar")) folder(g, n);
      else if (n.equals("yazilim")) {
        JSONArray l = g.list(n); SharedPreferences.Editor e = p.edit();
        for (int j = 0; j < l.length(); j++) { JSONObject x = l.getJSONObject(j); if (x.getString("name").equals("palma.txt")) e.putString("yeni", new String(g.blob(x.getString("sha")), StandardCharsets.UTF_8).trim()); if (x.getString("name").equals("palma.apk")) e.putString("apk", x.getString("sha")); }
        e.putString("sha/" + n, sha).apply(); continue;
      }
      else if (n.equals("kitapnotlari")) {   // only what this device lacks, after a new install; what is here is the newer one
        JSONArray l = g.list(n); for (int j = 0; j < l.length(); j++) { JSONObject x = l.getJSONObject(j); File to = new File(getFilesDir(), "kitapnotlari/" + x.getString("name")); if (!to.exists() && x.getString("name").endsWith(".json")) Store.write(to, g.blob(x.getString("sha"))); }
      }
      else continue;
      p.edit().putString("sha/" + n, sha).apply(); fresh.add(n);
    }
    if (faces(fresh)) fresh.add("kapaklar");
  }
  private void folder(GitHub g, String dir) throws Exception {
    JSONArray l = g.list(dir); Set<String> there = new HashSet<>();
    for (int i = 0; i < l.length(); i++) {
      JSONObject f = l.getJSONObject(i); String n = f.getString("name"), sha = f.getString("sha"), key = "sha/" + dir + "/" + n; there.add(n); File to = new File(store.dir, dir + "/" + n);
      if (!f.getString("type").equals("file") || f.getLong("size") > 4_000_000 || to.exists() && sha.equals(p.getString(key, ""))) continue;
      Store.write(to, g.blob(sha)); p.edit().putString(key, sha).apply();
    }
    File[] here = new File(store.dir, dir).listFiles(); if (dir.equals("kitaplar") && here != null) for (File f : here) if (!there.contains(f.getName()) && f.delete()) p.edit().remove("sha/" + dir + "/" + f.getName()).apply();
  }

  /** A podcast without a cover in the repository: Apple's public catalogue is asked once, with the show's name only. */
  private boolean faces(Set<String> fresh) {
    if (!fresh.contains("brifing.txt")) return false; boolean any = false;
    for (Briefing.Section s : Briefing.parse(store.text("brifing.txt")).sections) if (s.name.equals("Dinlenecekler")) for (Briefing.Row r : s.rows) {
      int c = r.text.indexOf(": "); if (c < 1) continue; String show = r.text.substring(0, c); File to = new File(store.dir, "kapaklar/" + Store.fileName(show));
      if (to.exists() || p.contains("kapak/" + show)) continue;
      try {
        JSONArray a = new JSONObject(new String(get("https://itunes.apple.com/search?media=podcast&limit=5&country=TR&term=" + URLEncoder.encode(show, "UTF-8")), StandardCharsets.UTF_8)).getJSONArray("results");
        for (int i = 0; i < a.length(); i++) if (same(a.getJSONObject(i).optString("collectionName"), show) && a.getJSONObject(i).optString("artworkUrl100").startsWith("https://")) { Store.write(to, get(a.getJSONObject(i).getString("artworkUrl100").replace("100x100", "300x300"))); any = true; break; }
        p.edit().putBoolean("kapak/" + show, true).apply();
      } catch (IOException | JSONException e) { /* its initial is drawn instead; asked again next time */ }
    }
    return any;
  }
  private static boolean same(String full, String show) { Locale t = new Locale("tr", "TR"); return full.toLowerCase(t).startsWith(show.toLowerCase(t)) || full.equalsIgnoreCase("The " + show); }
  private static byte[] get(String url) throws IOException {
    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
    try { c.setConnectTimeout(10000); c.setReadTimeout(15000); if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode()); try (InputStream in = c.getInputStream()) { return Store.bytes(in); } } finally { c.disconnect(); }
  }

  @Override public void settings() {
    LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);
    int q = (int) (22 * getResources().getDisplayMetrics().density); l.setPadding(q, q / 2, q, 0);
    EditText repo = new EditText(this), token = new EditText(this);
    repo.setHint("kullanıcı/depo"); repo.setSingleLine(); repo.setText(p.getString("repo", ""));
    token.setHint(p.getString("token", "").isEmpty() ? "GitHub anahtarı" : "Anahtar kayıtlı, değiştirmek için yaz");
    token.setSingleLine(); token.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
    l.addView(repo); l.addView(token);
    TextView ver = new TextView(this); Update u = waiting(); ver.setText("Sürüm " + version() + (u == null ? "" : ", yeni sürüm " + u.version + " hazır")); ver.setTextSize(15); ver.setTextColor(0xff1a1a1a); ver.setPadding(0, q / 2, 0, 0); l.addView(ver);
    AlertDialog.Builder box = new AlertDialog.Builder(this); if (u != null) box.setNeutralButton("Yeni sürümü kur", (a, w) -> install(u));
    box.setTitle("Eşitleme").setView(l).setNegativeButton("Vazgeç", null)
        .setPositiveButton("Kaydet", (a, w) -> {
          String t = token.getText().toString().trim(), r = repo.getText().toString().trim();
          SharedPreferences.Editor e = p.edit().putString("repo", r); if (!t.isEmpty()) e.putString("token", t);
          e.apply(); if (!r.isEmpty() && !p.getString("token", "").isEmpty()) sync();
        }).show();
  }

  /* a new version of this app */

  private String version() { try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (android.content.pm.PackageManager.NameNotFoundException e) { return "0"; } }
  private Update waiting() { Update u = Update.parse(p.getString("yeni", "")); return u != null && !p.getString("apk", "").isEmpty() && u.newerThan(version()) ? u : null; }
  private void offer(Update u) {
    new AlertDialog.Builder(this).setTitle("Yeni sürüm hazır: " + u.version).setMessage("İşaretlerin ve notların kalır. İndirdikten sonra Android kurulum için onayını ister.")
        .setPositiveButton("Kur", (a, w) -> install(u)).setNegativeButton("Sonra", null).show();
  }
  private void install(Update u) {
    toast("Yeni sürüm indiriliyor"); String repo = p.getString("repo", ""), token = p.getString("token", ""), sha = p.getString("apk", "");
    net.execute(() -> {
      String er = null;
      try { byte[] f = new GitHub(repo, token).blob(sha); if (u.matches(f)) hand(f); else er = "İnen dosya eksik. Eşitleyip yeniden dene."; }
      catch (IOException | RuntimeException e) { er = "Yeni sürüm kurulamadı. Bağlantıyı denetleyip yeniden dene."; }
      if (er != null) { String s = er; ui.post(() -> { if (!isDestroyed()) toast(s); }); }
    });
  }
  /** Gives the file to Android's own installer, which asks the reader before it does anything. */
  void hand(byte[] apk) throws IOException {
    PackageInstaller i = getPackageManager().getPackageInstaller(); PackageInstaller.SessionParams q = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
    q.setAppPackageName(getPackageName()); q.setSize(apk.length); int id = i.createSession(q);
    try (PackageInstaller.Session s = i.openSession(id)) {
      try (OutputStream o = s.openWrite("bugun", 0, apk.length)) { o.write(apk); s.fsync(o); }
      s.commit(PendingIntent.getBroadcast(this, id, new Intent(INSTALL).setPackage(getPackageName()), PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)).getIntentSender());
    } catch (IOException | RuntimeException e) { i.abandonSession(id); throw e; }
  }
  private static final String INSTALL = "tr.gk.bugun.KURULUM";
  private final BroadcastReceiver installed = new BroadcastReceiver() {
    @Override public void onReceive(Context c, Intent i) {
      int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
      if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) { Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT); if (ask != null) startActivity(ask); }
      else if (st == PackageInstaller.STATUS_FAILURE_CONFLICT || st == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE) toast("Bu dosya kurulu uygulamayla uyuşmuyor.");
      else if (st != PackageInstaller.STATUS_SUCCESS && st != PackageInstaller.STATUS_FAILURE_ABORTED) toast("Android yeni sürümü kuramadı.");
    }
  };
  private void registerInstaller() { IntentFilter f = new IntentFilter(INSTALL); if (Build.VERSION.SDK_INT >= 33) registerReceiver(installed, f, Context.RECEIVER_NOT_EXPORTED); else registerReceiver(installed, f); }

  private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
