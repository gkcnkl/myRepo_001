package tr.gk.bugun;

import java.security.*;

/** A newer version of this app in the repository's yazilim/: palma.txt says "version size sha-256", palma.apk is the file. */
final class Update {
  final String version, sha; final long size;
  private Update(String v, long n, String s) { version = v; size = n; sha = s; }

  static Update parse(String line) {
    String[] p = line.trim().split("\\s+");
    return p.length == 3 && p[0].matches("\\d+(\\.\\d+)*") && p[1].matches("\\d{1,9}") && p[2].matches("[0-9a-f]{64}") ? new Update(p[0], Long.parseLong(p[1]), p[2]) : null;
  }
  boolean newerThan(String own) {
    String[] a = version.split("\\."), b = own.split("\\.");
    for (int i = 0; i < Math.max(a.length, b.length); i++) { int d = (i < a.length ? Integer.parseInt(a[i]) : 0) - (i < b.length ? Integer.parseInt(b[i]) : 0); if (d != 0) return d > 0; }
    return false;
  }
  /** The file is whole and the one that was meant. Android checks on its own that it carries this app's signature. */
  boolean matches(byte[] file) {
    if (file.length != size) return false;
    try { StringBuilder s = new StringBuilder(); for (byte b : MessageDigest.getInstance("SHA-256").digest(file)) s.append(String.format("%02x", b)); return s.toString().equals(sha); }
    catch (NoSuchAlgorithmException e) { return false; }
  }
}
