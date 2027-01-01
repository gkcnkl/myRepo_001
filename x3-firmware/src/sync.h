#pragma once
// Two-way sync with a private GitHub repository over the home Wi-Fi:
// brifing.txt (written by the Sabah Brifingi routine) comes down and is
// merged with the done marks made on the device; cihaz.txt (the device's
// view) goes up. Also sets the RTC from NTP. Device only (Wi-Fi, TLS).

#include <stddef.h>
#include <stdint.h>

#include "clock.h"
#include "library.h"
#include "tasks.h"

struct SyncSettings {
  char ssid[33] = "";   // home Wi-Fi
  char pass[65] = "";
  char ssid2[33] = "";  // second network, e.g. the phone's hotspot
  char pass2[65] = "";
  char token[128] = "";
  char repo[64] = "gkcnkl/x3-sync";
  char branch[32] = "main";
  bool configured() const { return (ssid[0] || ssid2[0]) && token[0] && repo[0]; }
};

// Settings live in NVS (Preferences namespace "x3sync").
void loadSyncSettings(SyncSettings& s);
void saveSyncSettings(const SyncSettings& s);

// Minutes since 2000 of the last successful sync (0 = never), in NVS.
uint32_t lastSyncMinutes();

struct SyncOutcome {
  bool ok = false;        // briefing pulled (or absent) and state pushed
  bool changed = false;   // `tasks` was replaced with the merged download
  bool clockSet = false;
  int booksAdded = 0;     // downloaded from the repository's kitaplar/
  int booksRemoved = 0;   // gone from the repository, removed here
  int booksFailed = 0;
  char newVersion[16] = "";  // a firmware update was written; it starts at the restart
  char message[64] = "";  // short Turkish status for the screen
};

// Runs a full sync. `tasks` is the device's briefing (merged in place).
// With `lib` (SD card present) the repository's kitaplar/ folder is mirrored
// into /kitaplar and each book's reading state goes up in cihaz.txt.
// `setClock` writes the RTC. Leaves Wi-Fi off. Blocks for a few seconds
// (longer while books download).
// A firmware update approved on the transfer page (yazilim/x3-kur.txt) is
// written to the free slot when `powerOk`; the caller restarts afterwards.
SyncOutcome runSync(const SyncSettings& s, TaskList& tasks, const Library* lib, bool (*setClock)(const LocalTime&),
                    bool powerOk);
