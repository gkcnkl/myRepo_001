#pragma once
// Writes a firmware image into the unused app slot and makes it the one that
// starts next. Nothing changes until finish() has accepted the whole file:
// the running version stays in its own slot.
#include <Arduino.h>

#include "sync_logic.h"

class FirmwareWriter : public Stream {
 public:
  // `size` 0 = unknown (an upload from the browser).
  bool begin(uint32_t size);
  size_t write(const uint8_t* data, size_t len) override;
  size_t write(uint8_t b) override { return write(&b, 1); }
  // Checks the image (and its SHA-256 when given) and switches slots.
  bool finish(const char* sha256);
  void abort();
  bool failed() const { return bad_; }

  int available() override { return 0; }
  int read() override { return -1; }
  int peek() override { return -1; }

 private:
  bool open_ = false;
  bool bad_ = false;
  uint32_t total_ = 0;
  uint8_t head_[36];
  MarkerScan marker_;
  void* sha_ = nullptr;
};
