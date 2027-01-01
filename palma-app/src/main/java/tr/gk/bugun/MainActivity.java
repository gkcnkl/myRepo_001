package tr.gk.bugun;

import android.app.*;
import android.content.SharedPreferences;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;

public final class MainActivity extends Activity implements DayView.Host {
  private final ExecutorService net = Executors.newSingleThreadExecutor();
  private final Handler ui = new Handler(Looper.getMainLooper());
  private final Runnable push = this::sync;
  private final Map<String, Character> marks = new HashMap<>();   // this device's marks for the day below
  private SharedPreferences p; private DayView v; private Briefing b; private boolean busy, again;

  @Override protected void onCreate(Bundle s) {
    super.onCreate(s);
    p = getSharedPreferences("bugun", MODE_PRIVATE);
    v = new DayView(this); v.host = this; v.links(Links.parse(p.getString("defter", ""))); v.setFitsSystemWindows(true); setContentView(v);
    load(p.getString("brifing", ""));
    if (p.getString("token", "").isEmpty()) settings();
  }
  @Override protected void onResume() { super.onResume(); show(); if (!p.getString("token", "").isEmpty()) sync(); }
  @Override protected void onPause() { super.onPause(); if (ui.hasCallbacks(push)) { ui.removeCallbacks(push); sync(); } }
  @Override protected void onDestroy() { super.onDestroy(); net.shutdown(); }

  @Override public boolean onKeyDown(int k, KeyEvent e) {   // the Palma's volume and page keys turn pages
    if (k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_PAGE_DOWN) { v.turn(1); return true; }
    if (k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_PAGE_UP) { v.turn(-1); return true; }
    return super.onKeyDown(k, e);
  }

  private static String now(String f) { return new SimpleDateFormat(f, Locale.ROOT).format(new Date()); }

  private void load(String text) {
    if (text.isEmpty()) { b = null; return; }
    Briefing n = Briefing.parse(text);
    if (n.day.isEmpty()) n.day = p.getString("indi", now("yyyy-MM-dd"));   // a file without "# gun:" counts for the day it came
    marks.clear();
    if (n.day.equals(p.getString("isaretGunu", ""))) try {                 // marks never move to another day
      JSONObject o = new JSONObject(p.getString("isaretler", "{}"));
      for (Iterator<String> i = o.keys(); i.hasNext(); ) { String k = i.next(); marks.put(k, o.getString(k).charAt(0)); }
    } catch (org.json.JSONException e) { /* start clean */ }
    n.apply(marks); b = n;
  }

  private void show() {
    Calendar c = Calendar.getInstance();
    if (b != null) try { c.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(b.day)); } catch (java.text.ParseException e) { /* today */ }
    v.show(b, c, p.getString("esitlendi", ""));
  }

  @Override public void toggled(Briefing.Section s, Briefing.Row r, boolean cancel) {
    if (r.server != ' ') { toast("Bu satır zaten işaretli. Geri almak için Dashboard'u ya da Superfocus'u kullan."); return; }
    char want = cancel ? '-' : 'x';
    r.local = r.local == want || (!cancel && r.local == '-') ? 0 : want;
    if (r.local == 0) marks.remove(Briefing.key(s, r)); else marks.put(Briefing.key(s, r), r.local);
    JSONObject o = new JSONObject();
    try { for (Map.Entry<String, Character> e : marks.entrySet()) o.put(e.getKey(), e.getValue().toString()); } catch (org.json.JSONException e) { /* plain strings */ }
    p.edit().putString("isaretGunu", b.day).putString("isaretler", o.toString()).putBoolean("bekliyor", true).apply();
    ui.removeCallbacks(push); ui.postDelayed(push, 8000);
  }

  @Override public void sync() {
    ui.removeCallbacks(push);
    final String token = p.getString("token", ""), repo = p.getString("repo", "");
    if (token.isEmpty() || repo.isEmpty()) { settings(); return; }
    if (busy) { again = true; return; }
    busy = true; v.status("EŞİTLENİYOR");
    final boolean send = p.getBoolean("bekliyor", false) && b != null;
    final String out = send ? b.deviceFile(now("yyyy-MM-dd HH:mm")) : null;
    if (send) p.edit().putBoolean("bekliyor", false).apply();
    net.execute(() -> {
      String text = null, err = null; boolean sent = !send;
      try {
        GitHub g = new GitHub(repo, token);
        if (send) { g.write("palma.txt", out, "Palma: işaretler"); sent = true; }
        text = g.read("brifing.txt");
      } catch (GitHub.Fail f) {
        err = f.code == 401 ? "Anahtar geçersiz ya da süresi dolmuş." : f.code == 403 || f.code == 404 ? "Anahtarın bu depoya izni yok ya da depo adı yanlış." : "GitHub hatası: " + f.code;
      } catch (Exception e) { err = "Bağlantı yok. İşaretlerin bu cihazda duruyor."; }
      final String t = text, er = err; final boolean ok = sent;
      ui.post(() -> {
        busy = false;
        SharedPreferences.Editor ed = p.edit();
        if (!ok) ed.putBoolean("bekliyor", true);
        if (t != null) {
          if (!t.equals(p.getString("brifing", ""))) ed.putString("brifing", t).putString("indi", now("yyyy-MM-dd"));
          ed.putString("esitlendi", "EŞİTLENDİ " + now("HH:mm"));
        }
        ed.apply();
        if (isDestroyed()) return;
        if (t != null) load(t);
        show();
        if (er != null) toast(er);
        if (again) { again = false; sync(); }
      });
    });
  }

  @Override public void read(DayView.Book k) { /* opens the EPUB in the Palma's reader, or the library page: after the design is approved */ }
  @Override public void listen(DayView.Book k) { /* Android TextToSpeech, sentence by sentence: after the design is approved */ }
  @Override public void voice(String what) { /* oku, dur, geri, ileri, hiz: with TextToSpeech, after the design is approved */ }
  @Override public void finished(DayView.Book k) { k.percent = k.percent >= 100 ? 0 : 100; /* writing it to the week's receipt: after the design is approved */ }
  @Override public void drink(int kind, int by) { v.drunk[kind] += by; v.invalidate(); /* saving: after the design is approved */ }
  @Override public void habit(DayView.Habit h, String day) { if (!h.done.remove(day)) h.done.add(day); /* syncing: after the design is approved */ }
  @Override public void web(String url) { /* opens the live Dashboard page: after the design is approved */ }

  @Override public void settings() {
    LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);
    int q = (int) (22 * getResources().getDisplayMetrics().density); l.setPadding(q, q / 2, q, 0);
    EditText repo = new EditText(this), token = new EditText(this);
    repo.setHint("kullanıcı/depo"); repo.setSingleLine(); repo.setText(p.getString("repo", ""));
    token.setHint(p.getString("token", "").isEmpty() ? "GitHub anahtarı" : "Anahtar kayıtlı, değiştirmek için yaz");
    token.setSingleLine(); token.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
    l.addView(repo); l.addView(token);
    new AlertDialog.Builder(this).setTitle("Eşitleme").setView(l).setNegativeButton("Vazgeç", null)
        .setPositiveButton("Kaydet", (a, w) -> {
          SharedPreferences.Editor e = p.edit().putString("repo", repo.getText().toString().trim());
          String t = token.getText().toString().trim(); if (!t.isEmpty()) e.putString("token", t);
          e.apply(); sync();
        }).show();
  }

  private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
