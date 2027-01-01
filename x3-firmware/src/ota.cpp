#include "ota.h"

#include <Update.h>
#include <mbedtls/sha256.h>

#include <new>

#include "version.h"

bool FirmwareWriter::begin(uint32_t size) {
  abort();
  bad_ = false;
  total_ = 0;
  marker_ = MarkerScan{};
  auto* sha = new (std::nothrow) mbedtls_sha256_context;
  if (sha == nullptr || !Update.begin(size > 0 ? size : UPDATE_SIZE_UNKNOWN)) {
    delete sha;
    bad_ = true;
    return false;
  }
  mbedtls_sha256_init(sha);
  mbedtls_sha256_starts(sha, 0);
  sha_ = sha;
  open_ = true;
  return true;
}

size_t FirmwareWriter::write(const uint8_t* data, size_t len) {
  if (!open_ || bad_) return 0;
  for (size_t i = 0; i < len && total_ + i < sizeof head_; ++i) head_[total_ + i] = data[i];
  const uint32_t before = total_;
  total_ += len;
  // An app image starts with 0xE9 and has the descriptor's magic at byte 32;
  // the full-install file starts with the bootloader, which has not.
  if (before < sizeof head_ && total_ >= sizeof head_) {
    const bool app = head_[0] == 0xE9 && head_[32] == 0x32 && head_[33] == 0x54 && head_[34] == 0xCD && head_[35] == 0xAB;
    if (!app) {
      bad_ = true;
      return 0;
    }
  }
  marker_.feed(data, len, X3_MARKER);
  mbedtls_sha256_update(static_cast<mbedtls_sha256_context*>(sha_), data, len);
  const size_t written = Update.write(const_cast<uint8_t*>(data), len);
  if (written != len) bad_ = true;
  return written;
}

bool FirmwareWriter::finish(const char* sha256) {
  if (!open_ || bad_ || total_ < sizeof head_ || !marker_.found) {
    abort();
    return false;
  }
  if (sha256 != nullptr) {
    uint8_t sum[32];
    char hex[65];
    mbedtls_sha256_finish(static_cast<mbedtls_sha256_context*>(sha_), sum);
    for (int i = 0; i < 32; ++i) snprintf(hex + i * 2, 3, "%02x", sum[i]);
    if (strcmp(hex, sha256) != 0) {
      Serial.println("[x3] firmware: wrong checksum");
      abort();
      return false;
    }
  }
  const bool ok = Update.end(true);  // verifies the image, then switches slots
  Serial.printf("[x3] firmware: %lu bytes %s\n", static_cast<unsigned long>(total_), ok ? "ready" : Update.errorString());
  open_ = false;
  abort();
  return ok;
}

void FirmwareWriter::abort() {
  if (open_) Update.abort();
  open_ = false;
  if (sha_ != nullptr) {
    auto* sha = static_cast<mbedtls_sha256_context*>(sha_);
    mbedtls_sha256_free(sha);
    delete sha;
    sha_ = nullptr;
  }
}
