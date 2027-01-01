// Host unit tests for the hardware-independent parts (tasks, text, app).
#include <stdio.h>
#include <string.h>

#include "../../src/app.h"
#include "../../src/clock.h"
#include "../../src/reader/gray.h"
#include "../../src/sync_logic.h"
#include "../../src/tasks.h"
#include "../../src/text.h"

static int failures = 0;
#define CHECK(cond)                                                    \
  do {                                                                 \
    if (!(cond)) {                                                     \
      printf("FAIL %s:%d: %s\n", __FILE__, __LINE__, #cond);          \
      ++failures;                                                      \
    }                                                                  \
  } while (0)

static void testParse() {
  const char* f = "\xEF\xBB\xBF# yorum\r\n[ ] Bir\r\n\r\n[x] İki  \n  - [X] Üç\nDört\n[ ]   \n";
  TaskList t;
  t.parse(f, strlen(f));
  CHECK(t.count == 4);
  CHECK(strcmp(t.items[0].text, "Bir") == 0 && !t.items[0].done);
  CHECK(strcmp(t.items[1].text, "İki") == 0 && t.items[1].done);
  CHECK(strcmp(t.items[2].text, "Üç") == 0 && t.items[2].done);
  CHECK(strcmp(t.items[3].text, "Dört") == 0 && !t.items[3].done);
  CHECK(t.doneCount() == 2);

  char buf[512];
  t.serialize(buf, sizeof buf);
  TaskList u;
  u.parse(buf, strlen(buf));
  CHECK(u.count == 4);
  for (int i = 0; i < 4; ++i) {
    CHECK(strcmp(u.items[i].text, t.items[i].text) == 0);
    CHECK(u.items[i].done == t.items[i].done);
  }
}

static void testBriefingFormat() {
  const char* f =
      "ust: Gökçen'in günlük brifingi\n"
      "başlık: Sabah Brifingi\n"
      "alt: Sprint haftası H6\n"
      "gösterge: Hava | 2,5 °C | kar sağanağı\n"
      "gosterge: Enerji | 67 · dengeli\n"
      "gosterge: yalnız değer\n"
      "gosterge: dördüncü | atlanır\n"
      "## Günün akışı\n"
      "[x] 09:15-10:00 | Sync: (A) Ekip | toplantısı\n"
      "[ ] 18:00-19:00 | Kitap oku\n"
      "## Bugün due\n"
      "[ ] Alt katı temizle.\n"
      "## Boş bölüm\n";
  TaskList t;
  t.parse(f, strlen(f));
  CHECK(strcmp(t.eyebrow, "Gökçen'in günlük brifingi") == 0);
  CHECK(strcmp(t.title, "Sabah Brifingi") == 0);
  CHECK(strcmp(t.subtitle, "Sprint haftası H6") == 0);
  CHECK(t.indicatorCount == 3);
  CHECK(strcmp(t.indicators[0].label, "Hava") == 0 && strcmp(t.indicators[0].value, "2,5 °C") == 0 &&
        strcmp(t.indicators[0].detail, "kar sağanağı") == 0);
  CHECK(strcmp(t.indicators[1].value, "67 · dengeli") == 0 && t.indicators[1].detail[0] == '\0');
  CHECK(strcmp(t.indicators[2].value, "yalnız değer") == 0 && t.indicators[2].label[0] == '\0');
  CHECK(t.sectionCount == 3);
  CHECK(t.count == 3);
  CHECK(strcmp(t.items[0].time, "09:15-10:00") == 0);
  CHECK(strcmp(t.items[0].text, "Sync: (A) Ekip | toplantısı") == 0);  // only the first bar splits
  CHECK(t.items[0].done && t.items[0].section == 0);
  CHECK(t.items[2].time[0] == '\0' && t.items[2].section == 1);

  char buf[2048];
  t.serialize(buf, sizeof buf);
  TaskList u;
  u.parse(buf, strlen(buf));
  CHECK(strcmp(u.eyebrow, t.eyebrow) == 0 && strcmp(u.title, t.title) == 0 && strcmp(u.subtitle, t.subtitle) == 0);
  CHECK(u.indicatorCount == 3 && strcmp(u.indicators[0].detail, "kar sağanağı") == 0);
  CHECK(u.sectionCount == 3 && strcmp(u.sections[2], "Boş bölüm") == 0);
  CHECK(u.count == 3);
  for (int i = 0; i < 3; ++i) {
    CHECK(strcmp(u.items[i].text, t.items[i].text) == 0);
    CHECK(strcmp(u.items[i].time, t.items[i].time) == 0);
    CHECK(u.items[i].done == t.items[i].done && u.items[i].section == t.items[i].section);
  }
}

static void testUpper() {
  char out[64];
  utf8ToFont("salı, çğıöşü iz", out, sizeof out);
  upperFont(out);
  char want[64];
  utf8ToFont("SALI, ÇĞIÖŞÜ İZ", want, sizeof want);
  CHECK(strcmp(out, want) == 0);
  utf8ToFont("rabbit-hole", out, sizeof out);
  upperFont(out, false);
  CHECK(strcmp(out, "RABBIT-HOLE") == 0);
}

static void testLayoutFits() {
  App a;
  a.tasks.loadSample();
  // Sample: 4 tasks under "Günün akışı", 1 under "Bugün due", no indicators.
  CHECK(a.listTop() == App::kTopNoIndicators);
  CHECK(a.rowsFrom(0) == 5);
  // Heading only where a section starts (or at the top of the window).
  CHECK(a.needsHeading(0, 0) && !a.needsHeading(1, 0) && a.needsHeading(4, 0) && a.needsHeading(2, 2));
  a.tasks.indicatorCount = 1;
  CHECK(a.listTop() == App::kTopWithIndicators);
  const int fit = a.rowsFrom(0);
  int used = App::kTopWithIndicators + fit * App::kRowH + App::kSectionH * 2;
  CHECK(used <= App::kListBottom);
}

static void testLongLineKeepsUtf8Whole() {
  char line[400] = "";
  for (int i = 0; i < 100; ++i) strcat(line, "ş");  // 2 bytes each
  TaskList t;
  t.parse(line, strlen(line));
  CHECK(t.count == 1);
  CHECK(strlen(t.items[0].text) % 2 == 0);
  CHECK(strlen(t.items[0].text) < Task::kMaxText);
}

static void testMaxTasks() {
  char f[2000] = "";
  for (int i = 0; i < 50; ++i) strcat(f, "görev\n");
  TaskList t;
  t.parse(f, strlen(f));
  CHECK(t.count == TaskList::kMax);
}

static void testUtf8() {
  char out[64];
  utf8ToFont("Çç Ğğ İı Öö Şş Üü", out, sizeof out);
  const unsigned char want[] = {0x80, 0x81, ' ', 0x82, 0x83, ' ', 0x84, 0x85, ' ',
                                0x86, 0x87, ' ', 0x88, 0x89, ' ', 0x8A, 0x8B, 0};
  CHECK(memcmp(out, want, sizeof want) == 0);
  utf8ToFont("2,5 °C · a–b", out, sizeof out);
  const unsigned char want2[] = {'2', ',', '5', ' ', 0x8D, 'C', ' ', 0x8C, ' ', 'a', 0x8E, 'b', 0};
  CHECK(memcmp(out, want2, sizeof want2) == 0);
  utf8ToFont("a€b", out, sizeof out);
  CHECK(strcmp(out, "a?b") == 0);
  // Emoji are left out with their space (the fonts have none).
  utf8ToFont("💵 Maaş", out, sizeof out);
  CHECK(strcmp(out, "Maa\x89") == 0);
  utf8ToFont("Kahve ☕️ molası 🎬", out, sizeof out);
  CHECK(strcmp(out, "Kahve molas\x85 ") == 0);
  utf8ToFont("abcdef", out, 4);
  CHECK(strcmp(out, "abc") == 0);
}

static void testListNavigation() {
  App a;
  a.tasks.loadSample();
  const int n = a.tasks.count;
  CHECK(n == 5);
  CHECK(a.tasks.sectionCount == 2 && a.tasks.items[4].section == 1);
  a.onButton(Button::Left, 0);
  CHECK(a.selected == n - 1);  // wraps to the bottom
  a.onButton(Button::Right, 0);
  CHECK(a.selected == 0);
  Effects fx = a.onButton(Button::Confirm, 0);
  CHECK(fx.save && fx.redraw && a.tasks.items[0].started && !a.tasks.items[0].done);
  fx = a.onButton(Button::Confirm, 0);
  CHECK(a.tasks.items[0].done && !a.tasks.items[0].started);
  fx = a.onButton(Button::Up, 0);  // the left side key opens the bookshelf
  CHECK(fx.redraw && a.screen == Screen::Library);
  CHECK(a.onButton(Button::Power, 0).sleep);
}

static void testScroll() {
  App a;
  char f[400] = "";
  for (int i = 0; i < 20; ++i) strcat(f, "x\n");
  a.tasks.parse(f, strlen(f));
  CHECK(a.rowsFrom(0) < 20);
  for (int i = 0; i < 17; ++i) {
    a.onButton(Button::Right, 0);
    CHECK(a.selected >= a.scroll && a.selected < a.scroll + a.rowsFrom(a.scroll));  // always on screen
  }
  CHECK(a.selected == 17 && a.scroll > 0);
  a.onButton(Button::Left, 0);
  CHECK(a.selected == 16 && a.selected < a.scroll + a.rowsFrom(a.scroll));
  a.onButton(Button::Right, 0);
  a.onButton(Button::Right, 0);
  a.onButton(Button::Right, 0);
  a.onButton(Button::Right, 0);  // wraps to 0
  CHECK(a.selected == 0 && a.scroll == 0);
}

static void testFocusFlow() {
  App a;
  a.tasks.loadSample();
  a.selected = 2;
  Effects fx = a.onButton(Button::Back, 1000);  // BACK starts a focus session
  CHECK(a.screen == Screen::Focus && a.focusTask == 2 && fx.fullRefresh);
  CHECK(a.focusMinutesLeft(1000) == 25);
  CHECK(a.focusMinutesLeft(1000 + 60000) == 24);
  CHECK(a.focusMinutesLeft(1000 + 60000 - 1) == 25);
  CHECK(!a.onButton(Button::Power, 2000).sleep);  // power ignored while focusing

  // Minute change triggers a redraw; same minute does not.
  CHECK(!a.onTick(1000 + 30000).redraw);
  CHECK(a.onTick(1000 + 60000).redraw);

  // Pause for 10 minutes: time does not run.
  a.onButton(Button::Confirm, 1000 + 5 * 60000);
  CHECK(a.focusPaused);
  CHECK(a.focusMinutesLeft(1000 + 15 * 60000) == 20);
  CHECK(!a.onTick(1000 + 15 * 60000).sleep);  // no idle sleep while focusing
  a.onButton(Button::Confirm, 1000 + 15 * 60000);
  CHECK(!a.focusPaused);
  CHECK(a.focusMinutesLeft(1000 + 16 * 60000) == 19);

  // Finish: 20 more minutes after resume.
  fx = a.onTick(1000 + 35 * 60000);
  CHECK(a.screen == Screen::FocusDone && fx.redraw);
  fx = a.onButton(Button::Confirm, 1000 + 35 * 60000);
  CHECK(fx.save && a.tasks.items[2].done && a.screen == Screen::List);
}

static void testFocusCancel() {
  App a;
  a.tasks.loadSample();
  a.onButton(Button::Back, 0);
  a.onButton(Button::Back, 1000);
  CHECK(a.screen == Screen::List);
  CHECK(!a.tasks.items[0].done);
}

static void testIdleSleep() {
  App a;
  a.tasks.loadSample();
  a.onButton(Button::Right, 1000);
  CHECK(!a.onTick(1000 + App::kIdleSleepMs - 1).sleep);
  CHECK(a.onTick(1000 + App::kIdleSleepMs).sleep);
}

static void testWifiFlow() {
  App a;
  a.tasks.loadSample();
  Effects fx = a.onButton(Button::Down, 0);  // the right side key: Wi-Fi page (sync not set up)
  CHECK(a.screen == Screen::Wifi && fx.startWifi && fx.redraw);
  CHECK(!a.onButton(Button::Right, 0).redraw);  // list keys do nothing here
  // The page restarts the idle timer; 10 minutes without use closes it.
  a.touch(5 * 60000);
  CHECK(!a.onTick(5 * 60000 + App::kIdleSleepMs).sleep);  // the short list timeout does not apply
  fx = a.onTick(5 * 60000 + App::kWifiIdleMs);
  CHECK(fx.sleep && fx.stopWifi);

  App b;
  b.tasks.loadSample();
  b.selected = 4;
  b.onButton(Button::Down, 0);
  b.tasks.parse("[ ] tek\n", 8);  // an upload replaced the list with one task
  fx = b.onButton(Button::Back, 1000);
  CHECK(b.screen == Screen::List && fx.stopWifi && fx.redraw);
  CHECK(b.selected == 0);
  fx = b.onButton(Button::Down, 2000);
  CHECK(b.onButton(Button::Power, 3000).stopWifi);

  App synced;  // set up: the right side key syncs directly, no hotspot
  synced.tasks.loadSample();
  synced.syncConfigured = true;
  fx = synced.onButton(Button::Down, 0);
  CHECK(fx.syncNow && !fx.startWifi && synced.screen == Screen::List);

  App empty;  // works with an empty list too
  CHECK(empty.onButton(Button::Down, 0).startWifi);
  CHECK(!empty.onButton(Button::Confirm, 0).syncNow);  // sync not configured: nothing
  empty.syncConfigured = true;
  fx = empty.onButton(Button::Confirm, 0);
  CHECK(fx.syncNow && fx.stopWifi && empty.screen == Screen::List);
}

static void testCleanTitle() {
  BookInfo b;
  CHECK(bookFromFileName("2026-03-03 [Bülten 12] Haftanın notları.epub", 9000, b));
  CHECK(strcmp(b.title, "Haftanın notları") == 0);
  char t[96] = "[Seri 04]  Uzun bir okuma [x]";
  cleanTitle(t);
  CHECK(strcmp(t, "Uzun bir okuma") == 0);
  char only[96] = "[Sadece köşeli]";
  cleanTitle(only);
  CHECK(strcmp(only, "[Sadece köşeli]") == 0);  // nothing else left: keep it
  char dated[96] = "2026-06-06 Sayı #08 · Başlık- Alt başlık";
  cleanTitle(dated);
  CHECK(strcmp(dated, "Sayı #08 · Başlık- Alt başlık") == 0);
  char year[96] = "1984";
  cleanTitle(year);
  CHECK(strcmp(year, "1984") == 0);
  char plain[96] = "Dubliners";
  cleanTitle(plain);
  CHECK(strcmp(plain, "Dubliners") == 0);
}

static void testRepoSpine() {
  BookInfo book, news;
  CHECK(bookFromFileName("roman.epub", 2000 * 1024, book));
  CHECK(bookFromFileName("bulten.epub", 2000 * 1024, news));
  CHECK(!book.fromRepo);
  news.fromRepo = true;
  CHECK(ShelfLayout::spineWidth(news) == ShelfLayout::kRepoSpineW);
  CHECK(ShelfLayout::spineWidth(book) > ShelfLayout::kRepoSpineW);
}

static void testLibraryModel() {
  BookInfo b;
  CHECK(bookFromFileName("Kürk_Mantolu_Madonna.EPUB", 300000, b));
  CHECK(strcmp(b.title, "Kürk Mantolu Madonna") == 0 && !b.isText && strlen(b.id) == 8);
  CHECK(bookFromFileName("notlar.txt", 10, b) && b.isText);
  CHECK(!bookFromFileName("kapak.jpg", 10, b));
  CHECK(!bookFromFileName(".gizli.epub", 10, b));

  BookInfo s;
  bookFromFileName("x.epub", 1000, s);
  strcpy(s.title, "Suç ve Ceza");
  strcpy(s.author, "Dostoyevski");
  s.started = DateStamp{2026, 11, 10};
  s.lastRead = 202611101530ull;
  s.spine = 7;
  s.charOffset = 12345;
  s.percent = 42;
  char buf[512];
  serializeBookState(s, buf, sizeof buf);
  BookInfo t;
  bookFromFileName("x.epub", 1000, t);
  parseBookState(buf, strlen(buf), t);
  CHECK(strcmp(t.title, "Suç ve Ceza") == 0 && strcmp(t.author, "Dostoyevski") == 0);
  CHECK(t.started.year == 2026 && t.started.month == 11 && t.started.day == 10);
  CHECK(t.lastRead == 202611101530ull && t.spine == 7 && t.charOffset == 12345 && t.percent == 42 && !t.finished);
  CHECK(!t.finishedOn.known());
  {
    // finishedOn round-trips; without it the finish day falls back to lastRead.
    BookInfo f = t;
    f.finished = true;
    f.finishedOn = DateStamp{2026, 11, 20};
    char sbuf[512];
    const size_t sn = serializeBookState(f, sbuf, sizeof sbuf);
    BookInfo g{};
    parseBookState(sbuf, sn, g);
    CHECK(g.finished && g.finishedOn.year == 2026 && g.finishedOn.month == 11 && g.finishedOn.day == 20);
    CHECK(g.finishDay().day == 20);
    BookInfo old{};
    old.finished = true;
    old.lastRead = 202611181530ull;
    CHECK(old.finishDay().year == 2026 && old.finishDay().month == 11 && old.finishDay().day == 18);
    BookInfo none{};
    CHECK(!none.finishDay().known());
  }

  Library lib;
  const char* names[] = {"c.epub", "a.epub", "b.epub", "d.txt"};
  for (const char* n : names) bookFromFileName(n, 50000, lib.books[lib.count++]);
  lib.sortForShelf();
  CHECK(strcmp(lib.books[0].title, "a") == 0 && strcmp(lib.books[3].title, "d") == 0);
  lib.books[1].lastRead = 5;  // b
  lib.books[2].lastRead = 9;  // c
  lib.books[3].lastRead = 7;  // d, finished
  lib.books[3].finished = true;
  const BookInfo* reading[4];
  CHECK(lib.inProgress(reading, 4) == 2);
  CHECK(strcmp(reading[0]->title, "c") == 0 && strcmp(reading[1]->title, "b") == 0);
  CHECK(lib.inProgress(reading, 1) == 1 && strcmp(reading[0]->title, "c") == 0);
  lib.sortForShelf();  // in progress (b, c), then unopened (a), then finished (d)
  CHECK(strcmp(lib.books[0].title, "b") == 0 && strcmp(lib.books[1].title, "c") == 0);
  CHECK(strcmp(lib.books[2].title, "a") == 0 && strcmp(lib.books[3].title, "d") == 0);
}

static void testShelfLayout() {
  Library lib;
  for (int i = 0; i < 20; ++i) {
    char n[16];
    snprintf(n, sizeof n, "k%02d.epub", i);
    bookFromFileName(n, 100000u * (i + 1), lib.books[lib.count++]);
  }
  SpineBox boxes[Library::kMax + 1];
  const int shelves = ShelfLayout::place(lib, boxes, Library::kMax + 1);
  CHECK(shelves >= 2);
  for (int i = 0; i <= lib.count; ++i) {
    CHECK(boxes[i].x >= ShelfLayout::kLeft && boxes[i].x + boxes[i].w <= ShelfLayout::kRight);
    CHECK(boxes[i].h <= ShelfLayout::kMaxSpineH && boxes[i].w >= 30);
    if (i > 0 && boxes[i].shelf == boxes[i - 1].shelf) CHECK(boxes[i].x > boxes[i - 1].x);  // side by side
  }
  CHECK(boxes[lib.count].w == ShelfLayout::kAddW);  // the "+ Ekle" spine comes last

  // Thicker books get thicker spines.
  BookInfo small, big;
  bookFromFileName("s.epub", 20 * 1024, small);
  bookFromFileName("b.epub", 3000 * 1024, big);
  CHECK(ShelfLayout::spineWidth(big) > ShelfLayout::spineWidth(small));
}

static void testLibraryNavigation() {
  App a;
  a.tasks.loadSample();
  Effects fx = a.onButton(Button::Up, 0);  // briefing -> shelf (left side key)
  CHECK(a.screen == Screen::Library && fx.redraw);
  // Empty shelf: only "+ Ekle"; TAMAM opens Wi-Fi and BACK there returns here.
  CHECK(a.libSelected == 0);
  fx = a.onButton(Button::Confirm, 0);
  CHECK(a.screen == Screen::Wifi && fx.startWifi);
  fx = a.onButton(Button::Back, 0);
  CHECK(a.screen == Screen::Library && fx.stopWifi);

  for (int i = 0; i < 20; ++i) {
    char n[16];
    snprintf(n, sizeof n, "k%02d.epub", i);
    bookFromFileName(n, 100000u * (i + 1), a.lib.books[a.lib.count++]);
  }
  a.libSelected = 0;
  a.onButton(Button::Left, 0);
  CHECK(a.libSelected == a.lib.count);  // wraps to "+ Ekle"
  a.onButton(Button::Right, 0);
  CHECK(a.libSelected == 0);
  SpineBox boxes[Library::kMax + 1];
  ShelfLayout::place(a.lib, boxes, Library::kMax + 1);
  a.onButton(Button::Down, 0);
  CHECK(boxes[a.libSelected].shelf == 1);
  a.onButton(Button::Up, 0);
  CHECK(boxes[a.libSelected].shelf == 0);
  CHECK(!a.onButton(Button::Up, 0).redraw);  // no shelf above
  // Walk to the last item: the view scrolls so it stays on screen.
  for (int i = 0; i < a.lib.count; ++i) a.onButton(Button::Right, 0);
  CHECK(boxes[a.libSelected].shelf >= a.shelfScroll &&
        boxes[a.libSelected].shelf < a.shelfScroll + ShelfLayout::kShelves);

  a.libSelected = 3;
  fx = a.onButton(Button::Confirm, 0);
  CHECK(a.screen == Screen::Reader && fx.openBook);
  CHECK(a.onButton(Button::Right, 0).pageDelta == 1);
  CHECK(a.onButton(Button::Down, 0).pageDelta == 1);
  CHECK(a.onButton(Button::Left, 0).pageDelta == -1);
  CHECK(a.onButton(Button::Up, 0).pageDelta == -1);
  fx = a.onButton(Button::Confirm, 0);  // next text size, stays in the book
  CHECK(fx.nextFontSize && !fx.closeBook && a.screen == Screen::Reader);
  CHECK(!a.onTick(App::kIdleSleepMs).sleep);  // reading allows longer idle
  fx = a.onButton(Button::Power, 0);
  CHECK(fx.sleep && fx.closeBook);
  fx = a.onButton(Button::Back, 0);
  CHECK(a.screen == Screen::Library && fx.closeBook);
  fx = a.onButton(Button::Back, 0);
  CHECK(a.screen == Screen::List);
}

static void testSyncLogic() {
  // Done marks carry over by (time, text); never lost.
  TaskList local, fresh;
  const char* l = "## A\n[x] 09:00 | Toplantı\n[ ] 10:00 | Rapor\n[x] Kitap oku\n";
  const char* f = "## A\n[ ] 09:00 | Toplantı\n[ ] 10:00 | Rapor\n[ ] Kitap oku\n[ ] 11:00 | Toplantı\n[x] Yeni\n";
  local.parse(l, strlen(l));
  fresh.parse(f, strlen(f));
  CHECK(mergeDoneMarks(fresh, local) == 2);
  CHECK(fresh.items[0].done && !fresh.items[1].done && fresh.items[2].done);
  CHECK(!fresh.items[3].done);  // same text, different time: another task
  CHECK(fresh.items[4].done);   // done on the server stays done

  char b64[64];
  const char* in = "Merhaba ğ!";
  CHECK(base64Encode(reinterpret_cast<const uint8_t*>(in), strlen(in), b64, sizeof b64) > 0);
  CHECK(strcmp(b64, "TWVyaGFiYSDEnyE=") == 0);
  CHECK(base64Encode(reinterpret_cast<const uint8_t*>("ab"), 2, b64, sizeof b64) == 4 && strcmp(b64, "YWI=") == 0);
  CHECK(base64Encode(reinterpret_cast<const uint8_t*>("abc"), 3, b64, 4) == 0);  // too small

  char sha[48];
  const char* json = "{\"name\": \"cihaz.txt\", \"sha\" : \"3d21ec53a331a6f037a91c368710b99387d012c1\", \"size\": 12}";
  CHECK(jsonStringField(json, "sha", sha, sizeof sha) && strcmp(sha, "3d21ec53a331a6f037a91c368710b99387d012c1") == 0);
  CHECK(!jsonStringField(json, "content", sha, sizeof sha));
  CHECK(!jsonStringField(json, "sha", sha, 8));  // too long for the buffer

  char body[256];
  CHECK(buildPutBody("X3 \"eşitleme\"", "YWI=", "abc", "main", body, sizeof body));
  CHECK(strcmp(body, "{\"message\":\"X3 \\\"eşitleme\\\"\",\"content\":\"YWI=\",\"branch\":\"main\",\"sha\":\"abc\"}") == 0);
  CHECK(buildPutBody("m", "YWI=", "", "main", body, sizeof body) && strstr(body, "sha") == nullptr);
  CHECK(!buildPutBody("m", "YWI=", "", "main", body, 10));

  char state[512];
  const size_t n = buildDeviceStateFile(local, nullptr, "2026-11-11 07:02", state, sizeof state);
  CHECK(n > 0 && strncmp(state, "# X3 cihaz durumu. guncellendi: 2026-11-11 07:02\n", 49) == 0);
  TaskList back;
  back.parse(state, n);
  CHECK(back.count == 3 && back.items[0].done && back.items[2].done);
}

static void testWeather() {
  TaskList t;
  const char* f = "hava: kar | -3,4 | 2,6\n## A\n[ ] x\n";
  t.parse(f, strlen(f));
  CHECK(t.weather.valid && strcmp(t.weather.kind, "kar") == 0 && t.weather.min == -3 && t.weather.max == 3);
  char out[256];
  t.serialize(out, sizeof out);
  CHECK(strstr(out, "hava: kar | -3 | 3\n") != nullptr);
  TaskList bad;
  const char* g = "hava: bulut | ? | 7\n";
  bad.parse(g, strlen(g));
  CHECK(!bad.weather.valid);
  TaskList many;
  char buf[1024] = "## Alışkanlıklar\n";
  for (int i = 0; i < 18; ++i) {
    char line[48];
    snprintf(line, sizeof line, "olcu: M%d | %d | 10 | x\n", i, i);
    strcat(buf, line);
  }
  many.parse(buf, strlen(buf));
  CHECK(many.measureCount == TaskList::kMaxMeasures && TaskList::kMaxMeasures == 16);
}

static // A briefing in the older layout: measures under the habits, tasks first.
void testArrange() {
  TaskList t;
  const char* f =
      "olcu: Önce | 1 | 2 | x\n## Yapılacaklar\n[ ] İş\n[x] İki\n## Mesajlar\n[ ] Ara\n## Takvim\n[ ] 20:15 | Kurs\n## Alışkanlıklar\n"
      "olcu: Uyku | 400 | 420 | süre\nolcu: Su | - | 2500 | ml\nolcu: Borç | 900 | 1000 | ₺\n[ ] Günce\n## Dinlenecekler\n[ ] P: B\n";
  t.parse(f, strlen(f));
  const char* want[] = {"Takvim", "Yapılacaklar", "Mesajlar", "Alışkanlıklar", "Beslenme", "Ölçüler", "Dinlenecekler"};
  CHECK(t.sectionCount == 7);
  for (int i = 0; i < 7; ++i) CHECK(strcmp(t.sections[i], want[i]) == 0 || (i == 1 && strcmp(t.sections[1], "Mesajlar") == 0) || (i == 2 && strcmp(t.sections[2], "Yapılacaklar") == 0));
  CHECK(strcmp(t.items[0].text, "Kurs") == 0);
  CHECK(t.measuresIn(-1) == 1 && t.measuresIn(3) == 0 && t.measuresIn(4) == 1 && t.measuresIn(5) == 2);
  CHECK(t.debtsIn(5) == 1 && t.debtsIn(4) == 0);
  for (int i = 1; i < t.count; ++i) CHECK(t.items[i - 1].section <= t.items[i].section);
  CHECK(t.activeCount() == 5 && t.doneCount() == 1);
  char a[2048], b[2048];
  t.serialize(a, sizeof a);
  TaskList u;
  u.parse(a, strlen(a));
  u.serialize(b, sizeof b);
  CHECK(strcmp(a, b) == 0);
  CHECK(strstr(a, "## Ölçüler\nolcu: Uyku | 400 | 420 | süre\nolcu: Borç | 900 | 1000 | ₺\n") != nullptr);
}

void testSectionLimit() {
  TaskList t;
  const char* f = "## A\n[ ] a\n## B\n[ ] b\n## C\n[ ] c\n## D\n[ ] d\n## E\n[ ] e\n## F\n[ ] f\n## G\n[ ] g\n## H\n[ ] h\n## I\n[ ] i\n";
  t.parse(f, strlen(f));
  CHECK(t.sectionCount == TaskList::kMaxSections && strcmp(t.sections[7], "H") == 0);
  CHECK(t.items[5].section == 5);
}

static void testSupplements() {
  TaskList t;
  const char* f = "# gun: 2026-12-31\n## Yapılacaklar\n[ ] iş\n## Takviyeler\n[x] 10:00 | Birinci\n[ ] 14:00 | İkinci\n"
                  "## Beslenme\nolcu: Protein | 80 | - | g\nolcu: Su | 900 | 3000 | ml\nolcu: Kalori | 1 | - | kcal\n"
                  "olcu: Yağ | 1 | - | g\nolcu: Kafein | 1 | - | mg\nolcu: Karbonhidrat | 1 | - | g\n";
  t.parse(f, strlen(f));
  int done, total;
  t.habitCounts(1, done, total);
  CHECK(done == 1 && total == 2);
  CHECK(t.isHabit(1) && strcmp(t.items[1].time, "10:00") == 0);
  t.sortFinishedLast();
  CHECK(t.items[1].done && !t.items[2].done);  // the clock order stays
  CHECK(t.barsIn(2) == 1 && t.numbersIn(2) == 5);
  CHECK(App::numbersPerRow(4) == 4 && App::numbersPerRow(5) == 3 && App::numberRows(5) == 2 && App::numberRows(0) == 0);
  App a;
  a.tasks = t;
  CHECK(a.measuresHeight(3) == App::kMeasureH + 6 + 2 * App::kNumbersH);
}

static void testMeasures() {
  TaskList t;
  const char* f = "olcu: Önce | 1 | 2 | x\n## Alışkanlıklar\nolcu: Su | - | 2500 | ml\nolcu: Adım | 3.728 | 10000 | adım\n"
                  "olcu: Bozuk | 5\nolcu: Hedefsiz | 5 | 0 | x\n[ ] Sağlık: rutin haftası\n";
  t.parse(f, strlen(f));
  CHECK(t.measureCount == 3);
  CHECK(t.measures[0].section == -1 && t.measuresIn(0) == 0 && t.measuresIn(1) == 1 && t.measuresIn(2) == 1);
  CHECK(t.measures[1].value == -1 && t.measures[1].goal == 2500 && strcmp(t.measures[1].unit, "ml") == 0);
  CHECK(t.measures[2].value == 3728 && strcmp(t.measures[2].label, "Adım") == 0);
  char out[512];
  t.serialize(out, sizeof out);
  CHECK(strstr(out, "## Alışkanlıklar\n[ ] Sağlık") != nullptr);
  CHECK(strstr(out, "## Beslenme\nolcu: Su | - | 2500 | ml\n") && strstr(out, "## Ölçüler\nolcu: Adım | 3728 | 10000 | adım\n"));
  App a;
  a.tasks = t;
  CHECK(a.measuresHeight(0) == 0 && a.measuresHeight(1) == App::kMeasureH + 6);
  char txt[48];
  measureText(t.measures[2], txt, sizeof txt);
  CHECK(strcmp(txt, "3.728 / 10.000 adım") == 0);
  measureText(t.measures[1], txt, sizeof txt);
  CHECK(strcmp(txt, "veri yok") == 0);
  Measure s{"Süre", "süre", 395, 420, 0};
  measureText(s, txt, sizeof txt);
  CHECK(strcmp(txt, "6sa 35dk / 7sa") == 0);
  s.value = 45;
  s.goal = 480;
  measureText(s, txt, sizeof txt);
  CHECK(strcmp(txt, "45dk / 8sa") == 0);
  Measure d{"Tutar", "₺", 1234567, 50000, 0};
  measureText(d, txt, sizeof txt);
  CHECK(strcmp(txt, "1.234.567 ₺ / 50.000 ₺") == 0);
  char enc[8];
  utf8ToFont("₺", enc, sizeof enc);
  CHECK(static_cast<unsigned char>(enc[0]) == 0x8F && enc[1] == '\0');
}

static void testHabitsAndNutrition() {
  const char* f =
      "# gun: 2026-12-31\n## Yapılacaklar\n[x] Rapor\n[ ] Fatura\n## Alışkanlıklar\n[x] Günce\n[ ] Akşam bakımı\n"
      "## Beslenme\nolcu: Protein | 62 | 90 | g\nolcu: Kalori | 1240 | - | kcal\nolcu: Yağ | - | - | g\n"
      "## Dinlenecekler\n[ ] Bölüm\n";
  App a;
  a.tasks.parse(f, strlen(f));
  a.tasks.sortFinishedLast();
  TaskList& t = a.tasks;
  CHECK(strcmp(t.day, "2026-12-31") == 0);
  CHECK(t.doneCount() == 1 && t.activeCount() == 3);  // habits are counted apart
  int d, n;
  t.habitCounts(1, d, n);
  CHECK(d == 1 && n == 2);
  CHECK(strcmp(t.items[2].text, "Günce") == 0);         // done, still first
  CHECK(t.items[4].placeholder && t.items[4].section == 2);  // in its place, not at the end
  CHECK(t.barsIn(2) == 1 && t.numbersIn(2) == 2);
  CHECK(a.measuresHeight(4) == App::kMeasureH + 6 + App::kNumbersH);
  char txt[48];
  measureText(t.measures[1], txt, sizeof txt);
  CHECK(strcmp(txt, "1.240 kcal") == 0);
  a.selected = 3;
  CHECK(a.onButton(Button::Confirm, 0).save && t.items[3].done);
  a.onButton(Button::Confirm, 0);
  CHECK(!t.items[3].done && !t.items[3].cancelled && !t.items[3].started);
  a.onButton(Button::Confirm, 0);

  char out[1024];
  t.serialize(out, sizeof out);
  CHECK(strstr(out, "# gun: 2026-12-31\n") && strstr(out, "olcu: Kalori | 1240 | - | kcal\nolcu: Yağ | - | - | g\n"));
  TaskList today, tomorrow;
  const char* g1 = "# gun: 2026-12-31\n## Alışkanlıklar\n[ ] Akşam bakımı\n";
  const char* g2 = "# gun: 2027-01-01\n## Yapılacaklar\n[ ] Rapor\n## Alışkanlıklar\n[ ] Akşam bakımı\n";
  today.parse(g1, strlen(g1));
  tomorrow.parse(g2, strlen(g2));
  CHECK(mergeDoneMarks(today, t) == 1 && today.items[0].done);
  CHECK(mergeDoneMarks(tomorrow, t) == 1 && tomorrow.items[0].done && !tomorrow.items[1].done);
}

static void testMeasuresOnlySection() {
  TaskList t;
  const char* f = "## Günün akışı\n[ ] 09:00 | Toplantı\n## Ölçüler\nolcu: Uyku | 410 | 420 | dk\nolcu: Adım | 5 | 10 | adım\n";
  t.parse(f, strlen(f));
  CHECK(t.count == 2 && t.items[1].placeholder && t.items[1].section == 1);
  CHECK(t.activeCount() == 1 && t.doneCount() == 0);
  char out[512];
  t.serialize(out, sizeof out);
  CHECK(strstr(out, "## Ölçüler\nolcu: Uyku | 410 | 420 | dk\nolcu: Adım | 5 | 10 | adım\n") != nullptr);
  CHECK(strstr(out, "[ ] \n") == nullptr);  // no empty task line
  App a;
  a.tasks = t;
  a.selected = 0;
  a.onButton(Button::Right, 0);
  CHECK(a.selected == 1);
  Effects fx = a.onButton(Button::Confirm, 0);
  CHECK(!a.tasks.items[1].done && !a.tasks.items[1].cancelled && !fx.save);
  a.onButton(Button::Back, 0);
  CHECK(a.screen == Screen::List);  // no focus timer on the measures block
  TaskList again;
  again.parse(out, strlen(out));
  CHECK(again.count == 2 && again.items[1].placeholder && again.measureCount == 2);
}

static void testSortFinished() {
  TaskList t;
  const char* f = "[x] a\n[ ] b\n## S1\n[-] c\n[x] d\n[ ] e\n[ ] f\n## S2\n[ ] g\n";
  t.parse(f, strlen(f));
  CHECK(strcmp(t.items[0].text, "a") == 0);  // parse keeps the file order
  t.sortFinishedLast();
  const char* want[] = {"b", "a", "e", "f", "d", "c", "g"};
  CHECK(t.count == 7);
  for (int i = 0; i < 7; ++i) CHECK(strcmp(t.items[i].text, want[i]) == 0);
  CHECK(t.items[2].section == 0 && t.items[5].section == 0 && t.items[6].section == 1);
  // Marking in place does not move the row until the list is re-sorted.
  App a;
  a.tasks = t;
  a.selected = 2;
  a.onButton(Button::Confirm, 0);  // started
  a.onButton(Button::Confirm, 0);  // done
  CHECK(strcmp(a.tasks.items[2].text, "e") == 0 && a.tasks.items[2].done);
  a.onButton(Button::Up, 0);  // to the shelf
  a.onButton(Button::Back, 0);  // and back: sorted
  CHECK(a.screen == Screen::List && strcmp(a.tasks.items[2].text, "f") == 0);
}

static void testCancel() {
  TaskList t;
  const char* f = "## A\n[ ] 09:00 | Toplantı\n[x] Rapor\n[-] 11:00 | İptal olan\n[~] Eski iptal\n";
  t.parse(f, strlen(f));
  CHECK(t.count == 4 && t.items[2].cancelled && !t.items[2].done && t.items[3].cancelled);
  CHECK(t.doneCount() == 1 && t.activeCount() == 2);
  char out[512];
  t.serialize(out, sizeof out);
  CHECK(strstr(out, "[-] 11:00 | İptal olan\n") != nullptr && strstr(out, "[-] Eski iptal\n") != nullptr);

  // CONFIRM cycles open -> started -> done -> cancelled -> open.
  App a;
  a.tasks = t;
  a.selected = 0;
  a.onButton(Button::Confirm, 0);
  CHECK(a.tasks.items[0].started && !a.tasks.items[0].done && !a.tasks.items[0].cancelled);
  a.onButton(Button::Confirm, 0);
  CHECK(a.tasks.items[0].done && !a.tasks.items[0].started && !a.tasks.items[0].cancelled);
  Effects fx = a.onButton(Button::Confirm, 0);
  CHECK(!a.tasks.items[0].done && a.tasks.items[0].cancelled && fx.save);
  a.onButton(Button::Confirm, 0);
  CHECK(!a.tasks.items[0].done && !a.tasks.items[0].cancelled && !a.tasks.items[0].started);

  // "[/]" is started: parsed, kept through a sync, written back.
  TaskList st;
  const char* sf = "[/] 10:00 | Rapor\n";
  st.parse(sf, strlen(sf));
  CHECK(st.items[0].started && !st.items[0].done && st.doneCount() == 0 && st.activeCount() == 1);
  TaskList fresh2;
  const char* sr = "[ ] 10:00 | Rapor\n";
  fresh2.parse(sr, strlen(sr));
  CHECK(mergeDoneMarks(fresh2, st) == 1 && fresh2.items[0].started);
  char so[128];
  fresh2.serialize(so, sizeof so);
  CHECK(strstr(so, "[/] 10:00 | Rapor\n") != nullptr);

  // Device marks survive a fresh download; a server "done" wins.
  TaskList local, fresh;
  const char* l = "[-] 09:00 | Toplantı\n[x] Rapor\n[-] Okuma\n";
  const char* r = "[ ] 09:00 | Toplantı\n[ ] Rapor\n[x] Okuma\n[ ] Yeni\n";
  local.parse(l, strlen(l));
  fresh.parse(r, strlen(r));
  CHECK(mergeDoneMarks(fresh, local) == 2);
  CHECK(fresh.items[0].cancelled && !fresh.items[0].done);
  CHECK(fresh.items[1].done && !fresh.items[1].cancelled);
  CHECK(fresh.items[2].done && !fresh.items[2].cancelled);
  CHECK(!fresh.items[3].done && !fresh.items[3].cancelled);
}

static void testPickNetwork() {
  const char* saved[2] = {"Ev", "GKphone"};
  const char* seen[] = {"Komsu", "GKphone", "Ev", "Ev"};
  const int rssi[] = {-40, -60, -80, -70};
  CHECK(pickNetwork(saved, seen, rssi, 4) == 1);  // phone is stronger than home
  const int rssi2[] = {-40, -90, -50, -70};
  CHECK(pickNetwork(saved, seen, rssi2, 4) == 0);
  CHECK(pickNetwork(saved, seen, rssi, 1) == -1);  // only the neighbour
  const char* onlyPhone[2] = {"", "GKphone"};
  CHECK(pickNetwork(onlyPhone, seen, rssi, 4) == 1);
  const char* none[2] = {"", ""};
  CHECK(pickNetwork(none, seen, rssi, 4) == -1);
}

static void testBookSync() {
  CHECK(safeBookName("2026-06-06 SİNYAL #08 · Hasat- Döngüyü Tamamlamak.epub"));
  CHECK(safeBookName("not.TXT"));
  CHECK(!safeBookName("../x.epub") && !safeBookName("a/b.epub") && !safeBookName(".gizli.epub"));
  CHECK(!safeBookName("resim.png") && !safeBookName("a\nb.epub") && !safeBookName(""));

  const char* json =
      "[{\"name\":\"README.md\",\"path\":\"kitaplar/README.md\",\"sha\":\"aaa\",\"size\":10,\"type\":\"file\","
      "\"_links\":{\"self\":\"x\"}},"
      "{\"name\": \"2026-06-06 Bülten #8.epub\", \"path\":\"kitaplar/2026-06-06 Bülten #8.epub\", \"sha\": \"b1\","
      " \"size\": 3587, \"url\":\"u\", \"type\": \"file\", \"_links\": {\"git\":\"g\"}},"
      "{\"name\":\"arsiv\",\"sha\":\"c\",\"size\":0,\"type\":\"dir\"},"
      "{\"name\":\"Kısa.txt\",\"sha\":\"d2\",\"size\":12,\"type\":\"file\"}]";
  RemoteBook rb[4];
  CHECK(parseDirListing(json, rb, 4) == 2);
  CHECK(strcmp(rb[0].name, "2026-06-06 Bülten #8.epub") == 0 && strcmp(rb[0].sha, "b1") == 0 && rb[0].size == 3587);
  CHECK(strcmp(rb[1].name, "Kısa.txt") == 0 && rb[1].size == 12);
  CHECK(parseDirListing(json, rb, 1) == 1);
  CHECK(parseDirListing("[]", rb, 4) == 0);

  char url[96];
  CHECK(urlEncodePath("kitaplar/Bülten #8.epub", url, sizeof url));
  CHECK(strcmp(url, "kitaplar/B%C3%BClten%20%238.epub") == 0);
  CHECK(!urlEncodePath("kitaplar/Bülten #8.epub", url, 12));

  const char* man = "b1 2026-06-06 Bülten #8.epub\nzz Eski bülten.epub\r\nbozuk satır yok\n";
  char sha[44], name[80];
  CHECK(manifestFind(man, "2026-06-06 Bülten #8.epub", sha, sizeof sha) && strcmp(sha, "b1") == 0);
  CHECK(manifestFind(man, "Eski bülten.epub", sha, sizeof sha) && strcmp(sha, "zz") == 0);
  CHECK(!manifestFind(man, "Yok.epub", sha, sizeof sha));
  const char* c = man;
  int lines = 0;
  while (manifestNext(c, name, sizeof name, sha, sizeof sha)) ++lines;
  CHECK(lines == 3);  // "bozuk satır yok" parses as sha "bozuk" + name

  Library* lib = new Library();
  bookFromFileName("Dubliners.epub", 1000, lib->books[0]);
  lib->books[0].lastRead = 202611110702ull;
  lib->books[0].percent = 42;
  bookFromFileName("2026-06-06 Bülten #8.epub", 3587, lib->books[1]);
  lib->books[1].lastRead = 202611101830ull;
  lib->books[1].finished = true;
  lib->books[1].percent = 97;
  bookFromFileName("Yeni.txt", 10, lib->books[2]);
  lib->count = 3;
  TaskList tl;
  tl.parse("[ ] 09:00 | Toplantı\n", 22);
  char state[512];
  const size_t n = buildDeviceStateFile(tl, lib, "2026-11-11 07:05", state, sizeof state);
  CHECK(strstr(state, "# kitap | %42 | okunuyor | 2026-11-11 07:02 | Dubliners.epub\n") != nullptr);
  CHECK(strstr(state, "# kitap | %100 | bitti | 2026-11-10 18:30 | 2026-06-06 Bülten #8.epub\n") != nullptr);
  CHECK(strstr(state, "# kitap | %0 | baslanmadi | - | Yeni.txt\n") != nullptr);
  TaskList back;
  back.parse(state, n);
  CHECK(back.count == 1);  // book lines are comments to the briefing parser
  CHECK(buildDeviceStateFile(tl, lib, "x", state, 90) > 0 && strstr(state, "Yeni.txt") == nullptr);
  delete lib;
}

static void testFirmwareRelease() {
  const char* sum = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
  char line[120];
  snprintf(line, sizeof line, "0.30.1 1972624 %s\n", sum);
  Release r;
  CHECK(parseRelease(line, r) && strcmp(r.version, "0.30.1") == 0 && r.size == 1972624 && strcmp(r.sha256, sum) == 0);
  CHECK(!parseRelease("0.30.1 1972624 abc", r) && !parseRelease("", r) && !parseRelease("yok", r));
  CHECK(compareVersions("0.9.1", "0.10.0") < 0 && compareVersions("0.29.0", "0.29.0") == 0);
  CHECK(compareVersions("0.29", "0.29.0") == 0 && compareVersions("1.0", "0.99.9") > 0);
  MarkerScan m;  // split across pieces, after a false start
  m.feed(reinterpret_cast<const uint8_t*>("..x3-bux3-bug"), 13, "x3-bugun-surum");
  CHECK(!m.found);
  m.feed(reinterpret_cast<const uint8_t*>("un-surum 1"), 10, "x3-bugun-surum");
  CHECK(m.found);
}

static void testEmptyList() {
  App a;
  CHECK(!a.onButton(Button::Confirm, 0).save);
  CHECK(!a.onButton(Button::Right, 0).redraw);
  CHECK(a.screen == Screen::List);
}

static void testClock() {
  CHECK(weekdayOf(2026, 11, 10) == 2);  // Tuesday
  CHECK(weekdayOf(2024, 2, 29) == 4);   // Thursday
  CHECK(weekdayOf(2027, 1, 3) == 0);    // Sunday

  LocalTime t;
  t.year = 2026, t.month = 11, t.day = 10;
  char buf[64];
  formatTurkishDate(t, buf, sizeof buf);
  CHECK(strcmp(buf, "Salı, 10 Kasım") == 0);
  t.year = 2027, t.month = 2, t.day = 3;
  formatTurkishDate(t, buf, sizeof buf);
  CHECK(strcmp(buf, "Çarşamba, 3 Şubat") == 0);
  formatTurkishDateLong(t, buf, sizeof buf);
  CHECK(strcmp(buf, "3 Şubat 2027, Çarşamba") == 0);

  LocalTime never;  // RTC never set reads 2000-01-01
  never.year = 2000, never.month = 1, never.day = 1;
  formatTurkishDate(never, buf, sizeof buf);
  CHECK(buf[0] == '\0');
  t.year = 2026, t.month = 2, t.day = 29;
  CHECK(!isPlausible(t));

  LocalTime p;
  const char* a = "\xEF\xBB\xBF 10.11.2026 15:30\r\n";
  CHECK(parseSetTime(a, strlen(a), p));
  CHECK(p.year == 2026 && p.month == 11 && p.day == 10 && p.hour == 15 && p.minute == 30 && p.second == 0);
  const char* b = "2026-11-10 09:05:42";
  CHECK(parseSetTime(b, strlen(b), p));
  CHECK(p.hour == 9 && p.minute == 5 && p.second == 42);
  LocalTime y2k;
  y2k.year = 2000, y2k.month = 1, y2k.day = 1;
  CHECK(minutesSince2000(y2k) == 0);
  LocalTime late, early;
  late.year = 2026, late.month = 11, late.day = 10, late.hour = 23, late.minute = 50;
  early.year = 2026, early.month = 11, early.day = 11, early.hour = 0, early.minute = 20;
  CHECK(minutesSince2000(early) - minutesSince2000(late) == 30);  // across midnight
  LocalTime leap;
  leap.year = 2024, leap.month = 3, leap.day = 1;
  LocalTime feb;
  feb.year = 2024, feb.month = 2, feb.day = 28;
  CHECK(minutesSince2000(leap) - minutesSince2000(feb) == 2 * 1440);  // Feb 29 exists

  const char* bad[] = {"10.11.2026", "31.02.2026 10:00", "10.11.2026 25:00", "yarın 10:00", "10/11/2026 10:00",
                       "10.11.2026 10:00 x"};
  for (const char* s : bad) CHECK(!parseSetTime(s, strlen(s), p));
}


static void testSyncAge() {
  char b[48];
  const uint32_t day = 1440, now = 9600 * day + 10 * 60 + 30;  // 10:30
  CHECK(!syncAgeText(0, now, b, sizeof b) && b[0] == '\0');
  CHECK(!syncAgeText(now - 46, now, b, sizeof b) && strcmp(b, "eşitlendi 09:44") == 0);
  CHECK(syncAgeText(now - 7 * 60, now, b, sizeof b) && strcmp(b, "eşitlendi 03:30") == 0);  // stale
  CHECK(syncAgeText(now - 13 * 60 - 20, now, b, sizeof b) && strcmp(b, "eşitlendi dün 21:10") == 0);
  CHECK(syncAgeText(now - 3 * day, now, b, sizeof b) && strcmp(b, "eşitlendi 3 gün önce") == 0);
  CHECK(!syncAgeText(now, now - 5, b, sizeof b));  // clock behind the stamp: nothing
}

static void testGray() {
  // Quantize: the ends stay pure, mid gray dithers between the middle levels.
  for (int y = 0; y < 4; ++y)
    for (int x = 0; x < 4; ++x) {
      CHECK(gray::quantize(0, x, y) == 0);
      CHECK(gray::quantize(255, x, y) == 3);
      const uint8_t m = gray::quantize(128, x, y);
      CHECK(m == 1 || m == 2);
    }
  int sum = 0;  // a flat 1/3 gray averages to level 1
  for (int y = 0; y < 4; ++y)
    for (int x = 0; x < 4; ++x) sum += gray::quantize(85, x, y);
  CHECK(sum == 16);

  // Full resolution: 2-bit levels, 4 per byte.
  gray::Map m;
  CHECK(gray::plan(m, 10, 20, 5, 3, 0) == (5 * 3 + 3) / 4);
  CHECK(m.mw == 5 && m.mh == 3 && m.depth == 2);
  uint8_t data[8] = {0};
  m.data = data;
  gray::setCell(m, 4, 2, 2);
  gray::setCell(m, 0, 0, 3);
  CHECK(gray::cell(m, 4, 2) == 2 && gray::cell(m, 0, 0) == 3 && gray::cell(m, 1, 0) == 0);
  CHECK(gray::levelAt(m, 14, 22) == 2);

  // Half resolution: 4-bit gray steps, 2 per byte; even rows only, each cell
  // the average of its block's pixels; the level is dithered per panel pixel.
  CHECK(gray::plan(m, 10, 20, 9, 5, 1) == (5 * 3 + 1) / 2);
  CHECK(m.mw == 5 && m.mh == 3 && m.depth == 4);
  memset(data, 0, sizeof data);
  uint8_t row[9] = {255, 255, 0, 0, 0, 255, 255, 255, 255};
  gray::storeRow(m, 1, row, 9);  // odd row: skipped
  CHECK(gray::cell(m, 0, 0) == 0);
  gray::storeRow(m, 2, row, 9);
  CHECK(gray::cell(m, 0, 1) == 15 && gray::cell(m, 1, 1) == 0 && gray::cell(m, 2, 1) == 7 && gray::cell(m, 4, 1) == 15);
  CHECK(gray::levelAt(m, 10, 22) == 3 && gray::levelAt(m, 12, 22) == 0);

  // buildStrip: frame bits pass through as (1,1) / (0,0); the map wins inside
  // its rectangle. Logical (x, y) is panel row 527 - x, column y.
  static uint8_t fb[gray::kPanelRows * gray::kRowBytes];
  memset(fb, 0xFF, sizeof fb);
  fb[0] = 0x7F;  // panel row 0, column 0 black
  gray::Map img;
  uint8_t px[1] = {0};
  gray::plan(img, 527, 8, 1, 4, 0);  // logical x 527 = panel row 0, columns 8..11
  img.data = px;
  gray::setCell(img, 0, 0, 0);  // black
  gray::setCell(img, 0, 1, 1);  // dark
  gray::setCell(img, 0, 2, 2);  // light
  gray::setCell(img, 0, 3, 3);  // white
  uint8_t lsb[2 * gray::kRowBytes], msb[2 * gray::kRowBytes];
  gray::buildStrip(fb, &img, 1, 0, 2, lsb, msb);
  CHECK(lsb[0] == 0x7F && msb[0] == 0x7F);  // the black frame pixel: (0,0)
  // columns 8..11 are the high nibble of byte 1: LSB 0,1,0,1 / MSB 0,0,1,1
  CHECK((lsb[1] & 0xF0) == 0x50 && (msb[1] & 0xF0) == 0x30);
  CHECK((lsb[1] & 0x0F) == 0x0F && msb[gray::kRowBytes + 1] == 0xFF);  // the rest untouched

}

int main() {
  testClock();
  testCleanTitle();
  testRepoSpine();
  testParse();
  testBriefingFormat();
  testUpper();
  testLayoutFits();
  testLongLineKeepsUtf8Whole();
  testMaxTasks();
  testUtf8();
  testListNavigation();
  testScroll();
  testFocusFlow();
  testFocusCancel();
  testIdleSleep();
  testFirmwareRelease();
  testEmptyList();
  testWifiFlow();
  testSyncLogic();
  testBookSync();
  testPickNetwork();
  testCancel();
  testSortFinished();
  testMeasures();
  testArrange();
  testSectionLimit();
  testSupplements();
  testWeather();
  testHabitsAndNutrition();
  testMeasuresOnlySection();
  testLibraryModel();
  testShelfLayout();
  testLibraryNavigation();
  testGray();
  testSyncAge();
  if (failures) {
    printf("%d check(s) failed\n", failures);
    return 1;
  }
  printf("all host tests passed\n");
  return 0;
}
