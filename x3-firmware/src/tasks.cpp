#include "tasks.h"

#include <stdio.h>

#include <string.h>

const char kSampleTasksFile[] =
    "# Günün brifingi. Her satır bir görev; [x] tamamlanmış, [-] iptal demek.\n"
    "# Ayrıntılar: README, \"brifing.txt\" bölümü.\n"
    "baslik: Bugün\n"
    "alt: Örnek dosya, SD karttan düzenle\n"
    "## Günün akışı\n"
    "[ ] 09:00-09:30 | Sabah e-postalarını kontrol et\n"
    "[ ] 10:00-11:00 | Raporun ilk taslağını yaz\n"
    "[ ] 12:30-13:00 | Öğle yürüyüşü\n"
    "[ ] 18:00-19:00 | Kitaptan bir bölüm oku\n"
    "## Bugün due\n"
    "[ ] Şirket toplantısına hazırlan\n";

int TaskList::measuresIn(int sec) const {
  int n = 0;
  for (int i = 0; i < measureCount; ++i) n += measures[i].section == sec ? 1 : 0;
  return n;
}

int TaskList::barsIn(int sec) const {
  int n = 0;
  for (int i = 0; i < measureCount; ++i) n += measures[i].section == sec && measures[i].goal > 0 ? 1 : 0;
  return n;
}

bool TaskList::isDebt(const Measure& m) { return strcmp(m.label, "Borç") == 0 && m.value >= 0 && m.goal > 0; }

int TaskList::debtsIn(int sec) const {
  int n = 0;
  for (int i = 0; i < measureCount; ++i) n += measures[i].section == sec && isDebt(measures[i]) ? 1 : 0;
  return n;
}

// Sections ticked every day: habits and supplements. They keep the file's order
// and stay out of the day's task count.
bool TaskList::isHabitSection(int s) const {
  return s >= 0 && (strcmp(sections[s], "Alışkanlıklar") == 0 || strcmp(sections[s], "Takviyeler") == 0);
}

void TaskList::habitCounts(int s, int& done, int& total) const {
  done = total = 0;
  for (int i = 0; i < count; ++i) {
    if (items[i].section != s || !isHabit(i) || items[i].cancelled) continue;
    ++total;
    done += items[i].done ? 1 : 0;
  }
}

int TaskList::activeCount() const {
  int n = 0;
  for (int i = 0; i < count; ++i) n += (items[i].cancelled || items[i].placeholder || isHabit(i)) ? 0 : 1;
  return n;
}

int TaskList::doneCount() const {
  int n = 0;
  for (int i = 0; i < count; ++i) n += items[i].done && !isHabit(i) ? 1 : 0;
  return n;
}

namespace {

bool startsWith(const char* s, size_t len, const char* prefix) {
  const size_t n = strlen(prefix);
  return len >= n && strncmp(s, prefix, n) == 0;
}

void trim(const char*& s, size_t& n) {
  while (n > 0 && (*s == ' ' || *s == '\t')) { ++s; --n; }
  while (n > 0 && (s[n - 1] == ' ' || s[n - 1] == '\t' || s[n - 1] == '\r')) --n;
}

// Copies at most size-1 bytes without splitting a UTF-8 sequence.
void copyText(char* dst, size_t size, const char* src, size_t n) {
  if (n >= size) {
    n = size - 1;
    while (n > 0 && (static_cast<unsigned char>(src[n]) & 0xC0) == 0x80) --n;
  }
  memcpy(dst, src, n);
  dst[n] = '\0';
}

// Splits "a | b" at the first " | "; returns false when there is none.
bool splitBar(const char* s, size_t n, size_t& leftLen, const char*& right, size_t& rightLen) {
  for (size_t i = 0; i + 2 < n; ++i) {
    if (s[i] == ' ' && s[i + 1] == '|' && s[i + 2] == ' ') {
      leftLen = i;
      right = s + i + 3;
      rightLen = n - i - 3;
      return true;
    }
  }
  return false;
}

// Matches "key:" (any of the given spellings) and returns the trimmed value.
bool keyValue(const char* line, size_t n, const char* const* keys, const char*& value, size_t& valueLen) {
  for (const char* const* k = keys; *k; ++k) {
    const size_t kl = strlen(*k);
    if (n > kl && strncmp(line, *k, kl) == 0 && line[kl] == ':') {
      value = line + kl + 1;
      valueLen = n - kl - 1;
      trim(value, valueLen);
      return true;
    }
  }
  return false;
}

const char* const kDayKeys[] = {"gun", "gün", nullptr};
const char* const kEyebrowKeys[] = {"ust", "üst", nullptr};
const char* const kTitleKeys[] = {"baslik", "başlık", nullptr};
const char* const kSubtitleKeys[] = {"alt", nullptr};
const char* const kIndicatorKeys[] = {"gosterge", "gösterge", nullptr};
const char* const kMeasureKeys[] = {"olcu", "ölçü", nullptr};
const char* const kWeatherKeys[] = {"hava", nullptr};

// "-3", "8", "17,4" -> rounded whole degrees.
int16_t parseDegrees(const char* s, size_t n, bool& ok) {
  ok = false;
  int sign = 1, v = 0, frac = -1;
  size_t i = 0;
  while (i < n && s[i] == ' ') ++i;
  if (i < n && (s[i] == '-' || static_cast<unsigned char>(s[i]) == 0xE2)) {  // '-' or U+2212
    sign = -1;
    i += s[i] == '-' ? 1 : 3;
  }
  for (; i < n; ++i) {
    if (s[i] >= '0' && s[i] <= '9') {
      if (frac < 0) v = v * 10 + (s[i] - '0'), ok = true;
      else if (frac == 0) frac = s[i] - '0';
    } else if (s[i] == ',' || s[i] == '.') {
      frac = 0;
    } else {
      break;
    }
  }
  if (frac >= 5) ++v;
  return static_cast<int16_t>(sign * v);
}

// "3728", "3.728" or "-" (no data) -> number, or -1.
int32_t parseAmount(const char* s, size_t n) {
  int32_t v = 0;
  bool any = false;
  for (size_t i = 0; i < n; ++i) {
    if (s[i] >= '0' && s[i] <= '9') {
      if (v < 100000000) v = v * 10 + (s[i] - '0');
      any = true;
    } else if (s[i] == ',') {
      break;  // decimals are dropped
    }
  }
  return any ? v : -1;
}

}  // namespace

namespace {
int finishRank(const Task& t) { return t.cancelled ? 2 : (t.done ? 1 : 0); }
}  // namespace

void TaskList::sortFinishedLast() {
  // Tasks of a section are contiguous: stable insertion sort inside each run.
  int start = 0;
  while (start < count) {
    int end = start + 1;
    while (end < count && items[end].section == items[start].section) ++end;
    // Habits keep the file's order, as on the Dashboard.
    for (int i = start + 1; i < end && !isHabitSection(items[start].section); ++i) {
      const Task moving = items[i];
      int j = i;
      while (j > start && finishRank(items[j - 1]) > finishRank(moving)) {
        items[j] = items[j - 1];
        --j;
      }
      items[j] = moving;
    }
    start = end;
  }
}

void TaskList::arrange() {
  static const char* const kOrder[] = {"Takvim", "Yapılacaklar", "Takviyeler", "Alışkanlıklar", "Beslenme", "Ölçüler",
                                       "Dinlenecekler"};
  static const char* const kFood[] = {"Protein", "Su", "Kalori", "Karbonhidrat", "Yağ", "Lif", "Kafein"};
  auto find = [&](const char* name) {
    for (int s = 0; s < sectionCount; ++s)
      if (strcmp(sections[s], name) == 0) return s;
    if (sectionCount >= kMaxSections) return -1;
    strcpy(sections[sectionCount], name);
    return sectionCount++;
  };
  for (int m = 0; m < measureCount; ++m) {
    const int s = measures[m].section;
    if (s < 0 || strcmp(sections[s], "Alışkanlıklar") != 0) continue;
    bool food = false;
    for (const char* f : kFood) food |= strcmp(measures[m].label, f) == 0;
    const int to = find(food ? "Beslenme" : "Ölçüler");
    if (to >= 0) measures[m].section = static_cast<int8_t>(to);
  }
  auto rank = [&](int s) {
    for (int k = 0; k < 7; ++k)
      if (strcmp(sections[s], kOrder[k]) == 0) return k * 2;
    return 1;
  };
  int order[kMaxSections], place[kMaxSections];
  for (int s = 0; s < sectionCount; ++s) {  // stable insertion by rank
    int j = s;
    while (j > 0 && rank(order[j - 1]) > rank(s)) { order[j] = order[j - 1]; --j; }
    order[j] = s;
  }
  bool same = true;
  for (int k = 0; k < sectionCount; ++k) place[order[k]] = k, same &= order[k] == k;
  if (same) return;
  for (int k = 0; k < sectionCount; ++k) {  // permute the names in place
    while (order[k] != k) {
      const int from = order[k];
      char t[sizeof sections[0]];
      memcpy(t, sections[k], sizeof t);
      memcpy(sections[k], sections[from], sizeof t);
      memcpy(sections[from], t, sizeof t);
      for (int q = k + 1; q < sectionCount; ++q)
        if (order[q] == k) { order[q] = from; break; }
      order[k] = k;
    }
  }
  for (int i = 0; i < measureCount; ++i)
    if (measures[i].section >= 0) measures[i].section = static_cast<int8_t>(place[measures[i].section]);
  for (int i = 0; i < count; ++i)
    if (items[i].section >= 0) items[i].section = static_cast<int8_t>(place[items[i].section]);
  for (int i = 1; i < count; ++i) {  // stable: rows keep their order inside a section
    const Task moving = items[i];
    int j = i;
    while (j > 0 && items[j - 1].section > moving.section) { items[j] = items[j - 1]; --j; }
    items[j] = moving;
  }
}

void TaskList::parse(const char* data, size_t len) {
  count = 0;
  indicatorCount = 0;
  sectionCount = 0;
  measureCount = 0;
  weather = Weather{};
  day[0] = eyebrow[0] = title[0] = subtitle[0] = '\0';
  int currentSection = -1;

  size_t pos = 0;
  if (len >= 3 && static_cast<unsigned char>(data[0]) == 0xEF && static_cast<unsigned char>(data[1]) == 0xBB &&
      static_cast<unsigned char>(data[2]) == 0xBF) {
    pos = 3;  // UTF-8 BOM (Windows Notepad)
  }
  while (pos < len) {
    size_t end = pos;
    while (end < len && data[end] != '\n') ++end;
    const char* line = data + pos;
    size_t n = end - pos;
    pos = end + 1;
    trim(line, n);
    if (n == 0) continue;

    if (startsWith(line, n, "##")) {
      line += 2;
      n -= 2;
      trim(line, n);
      if (sectionCount < kMaxSections && n > 0) {
        copyText(sections[sectionCount], sizeof sections[0], line, n);
        currentSection = sectionCount++;
      }
      continue;
    }
    if (*line == '#') {
      // A comment to older firmware: "# gun: 2026-12-31".
      const char* c = line + 1;
      size_t cn = n - 1;
      const char* dv;
      size_t dn;
      trim(c, cn);
      if (keyValue(c, cn, kDayKeys, dv, dn)) copyText(day, sizeof day, dv, dn);
      continue;
    }

    const char* v;
    size_t vn;
    if (keyValue(line, n, kEyebrowKeys, v, vn)) { copyText(eyebrow, sizeof eyebrow, v, vn); continue; }
    if (keyValue(line, n, kTitleKeys, v, vn)) { copyText(title, sizeof title, v, vn); continue; }
    if (keyValue(line, n, kSubtitleKeys, v, vn)) { copyText(subtitle, sizeof subtitle, v, vn); continue; }
    if (keyValue(line, n, kWeatherKeys, v, vn)) {
      // hava: kind | min | max
      size_t l1, rest1, l2, rest2;
      const char *r1, *r2;
      if (!splitBar(v, vn, l1, r1, rest1) || !splitBar(r1, rest1, l2, r2, rest2)) continue;
      bool okMin, okMax;
      weather.min = parseDegrees(r1, l2, okMin);
      weather.max = parseDegrees(r2, rest2, okMax);
      copyText(weather.kind, sizeof weather.kind, v, l1);
      weather.valid = okMin && okMax;
      continue;
    }
    if (keyValue(line, n, kMeasureKeys, v, vn)) {
      // olcu: label | value | goal | unit
      size_t l1, rest1, l2, rest2, l3, rest3;
      const char *r1, *r2, *r3;
      if (measureCount >= kMaxMeasures || !splitBar(v, vn, l1, r1, rest1) || !splitBar(r1, rest1, l2, r2, rest2)) continue;
      Measure& m = measures[measureCount];
      copyText(m.label, sizeof m.label, v, l1);
      m.value = parseAmount(r1, l2);
      m.unit[0] = '\0';
      const bool noGoal = rest2 > 0 && r2[0] == '-';  // "-": no goal, just a number
      if (splitBar(r2, rest2, l3, r3, rest3)) {
        m.goal = parseAmount(r2, l3);
        copyText(m.unit, sizeof m.unit, r3, rest3);
      } else {
        m.goal = parseAmount(r2, rest2);
      }
      if (noGoal) m.goal = 0;
      else if (m.goal <= 0) continue;
      m.section = static_cast<int8_t>(currentSection);
      ++measureCount;
      continue;
    }
    if (keyValue(line, n, kIndicatorKeys, v, vn)) {
      if (indicatorCount >= kMaxIndicators) continue;
      Indicator& ind = indicators[indicatorCount++];
      ind.label[0] = ind.value[0] = ind.detail[0] = '\0';
      size_t l1, rest;
      const char* r;
      if (!splitBar(v, vn, l1, r, rest)) {
        copyText(ind.value, sizeof ind.value, v, vn);
        continue;
      }
      copyText(ind.label, sizeof ind.label, v, l1);
      size_t l2, rest2;
      const char* r2;
      if (splitBar(r, rest, l2, r2, rest2)) {
        copyText(ind.value, sizeof ind.value, r, l2);
        copyText(ind.detail, sizeof ind.detail, r2, rest2);
      } else {
        copyText(ind.value, sizeof ind.value, r, rest);
      }
      continue;
    }

    if (count >= kMax) continue;
    bool done = false;
    if (startsWith(line, n, "- ")) { line += 2; n -= 2; }
    bool cancelled = false;
    bool started = false;
    if (startsWith(line, n, "[x]") || startsWith(line, n, "[X]")) { done = true; line += 3; n -= 3; }
    else if (startsWith(line, n, "[-]") || startsWith(line, n, "[~]")) { cancelled = true; line += 3; n -= 3; }
    else if (startsWith(line, n, "[/]")) { started = true; line += 3; n -= 3; }
    else if (startsWith(line, n, "[ ]")) { line += 3; n -= 3; }
    trim(line, n);
    if (n == 0) continue;

    Task& t = items[count++];
    t.done = done;
    t.cancelled = cancelled;
    t.started = started;
    t.placeholder = false;
    t.section = static_cast<int8_t>(currentSection);
    t.time[0] = '\0';
    size_t tl, rn;
    const char* r;
    if (splitBar(line, n, tl, r, rn) && tl < Task::kMaxTime && rn > 0) {
      copyText(t.time, sizeof t.time, line, tl);
      copyText(t.text, sizeof t.text, r, rn);
    } else {
      copyText(t.text, sizeof t.text, line, n);
    }
  }
  arrange();
  // A section that has measures but no tasks still needs a row to hang its
  // heading and bars on: add a placeholder where the section stands.
  for (int sec = 0; sec < sectionCount && count < kMax; ++sec) {
    if (measuresIn(sec) == 0) continue;
    bool has = false;
    for (int k = 0; k < count && !has; ++k) has = items[k].section == sec;
    if (has) continue;
    int at = count++;
    while (at > 0 && items[at - 1].section > sec) {
      items[at] = items[at - 1];
      --at;
    }
    Task& t = items[at];
    t.text[0] = t.time[0] = '\0';
    t.section = static_cast<int8_t>(sec);
    t.done = t.cancelled = t.started = false;
    t.placeholder = true;
  }
}

size_t TaskList::serialize(char* buf, size_t bufSize) const {
  if (bufSize == 0) return 0;
  size_t o = 0;
  auto put = [&](const char* s) {
    while (*s && o + 1 < bufSize) buf[o++] = *s++;
  };
  put("# Günün brifingi. Her satır bir görev; [x] tamamlanmış, [-] iptal demek.\n");
  if (day[0]) { put("# gun: "); put(day); put("\n"); }
  if (eyebrow[0]) { put("ust: "); put(eyebrow); put("\n"); }
  if (title[0]) { put("baslik: "); put(title); put("\n"); }
  if (subtitle[0]) { put("alt: "); put(subtitle); put("\n"); }
  if (weather.valid) {
    char w[48];
    snprintf(w, sizeof w, "hava: %s | %d | %d\n", weather.kind, weather.min, weather.max);
    put(w);
  }
  for (int i = 0; i < indicatorCount; ++i) {
    put("gosterge: ");
    put(indicators[i].label);
    put(" | ");
    put(indicators[i].value);
    if (indicators[i].detail[0]) { put(" | "); put(indicators[i].detail); }
    put("\n");
  }
  auto putMeasures = [&](int sec) {
    for (int m = 0; m < measureCount; ++m) {
      if (measures[m].section != sec) continue;
      char line[96];
      char val[16];
      if (measures[m].value < 0) snprintf(val, sizeof val, "-");
      else snprintf(val, sizeof val, "%ld", static_cast<long>(measures[m].value));
      char goal[16] = "-";
      if (measures[m].goal > 0) snprintf(goal, sizeof goal, "%ld", static_cast<long>(measures[m].goal));
      snprintf(line, sizeof line, "olcu: %s | %s | %s | %s\n", measures[m].label, val, goal, measures[m].unit);
      put(line);
    }
  };
  putMeasures(-1);
  int section = -1;
  for (int i = 0; i < count; ++i) {
    const Task& t = items[i];
    if (t.section != section && t.section >= 0) {
      section = t.section;
      put("## ");
      put(sections[section]);
      put("\n");
      putMeasures(section);
    }
    if (t.placeholder) continue;  // its heading and measures are written above
    put(t.done ? "[x] " : t.cancelled ? "[-] " : t.started ? "[/] " : "[ ] ");
    if (t.time[0]) { put(t.time); put(" | "); }
    put(t.text);
    put("\n");
  }
  // Keep empty sections so the file round-trips.
  for (int s = 0; s < sectionCount; ++s) {
    bool used = false;
    for (int i = 0; i < count && !used; ++i) used = items[i].section == s;
    if (!used) { put("## "); put(sections[s]); put("\n"); putMeasures(s); }
  }
  buf[o] = '\0';
  return o;
}

void TaskList::loadSample() { parse(kSampleTasksFile, strlen(kSampleTasksFile)); }

namespace {

// "12.345" with Turkish thousands dots.
void groupDigits(long v, char* out, size_t n) {
  char raw[16];
  snprintf(raw, sizeof raw, "%ld", v);
  const size_t len = strlen(raw);
  size_t o = 0;
  for (size_t i = 0; i < len && o + 2 < n; ++i) {
    if (i > 0 && (len - i) % 3 == 0) out[o++] = '.';
    out[o++] = raw[i];
  }
  out[o] = '\0';
}

// 410 -> "6sa 50dk", 420 -> "7sa", 45 -> "45dk".
void hoursMinutes(long minutes, char* out, size_t n) {
  const long h = minutes / 60, mi = minutes % 60;
  if (h == 0) snprintf(out, n, "%lddk", mi);
  else if (mi == 0) snprintf(out, n, "%ldsa", h);
  else snprintf(out, n, "%ldsa %lddk", h, mi);
}

}  // namespace

void measureText(const Measure& m, char* out, size_t n) {
  if (m.value < 0) {
    snprintf(out, n, "veri yok");
    return;
  }
  char v[20], g[20];
  if (m.goal <= 0) {  // no goal: the number and its unit
    groupDigits(m.value, v, sizeof v);
    snprintf(out, n, "%s %s", v, m.unit);
    return;
  }
  if (strcmp(m.unit, "süre") == 0) {
    hoursMinutes(m.value, v, sizeof v);
    hoursMinutes(m.goal, g, sizeof g);
    snprintf(out, n, "%s / %s", v, g);
    return;
  }
  groupDigits(m.value, v, sizeof v);
  groupDigits(m.goal, g, sizeof g);
  if (strcmp(m.unit, "₺") == 0) {  // the sign follows each amount
    snprintf(out, n, "%s ₺ / %s ₺", v, g);
    return;
  }
  snprintf(out, n, "%s / %s %s", v, g, m.unit);
}
