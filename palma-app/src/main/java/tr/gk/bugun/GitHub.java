package tr.gk.bugun;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.json.JSONObject;

/** Reads brifing.txt from and writes palma.txt to the private sync repository. */
final class GitHub {
  static final class Fail extends IOException {
    final int code;
    Fail(int code) { super("HTTP " + code); this.code = code; }
  }
  private final String repo, token;
  GitHub(String repo, String token) { this.repo = repo; this.token = token; }

  String read(String path) throws IOException { return call("GET", path, "application/vnd.github.raw+json", null); }

  void write(String path, String text, String message) throws Exception {
    for (int attempt = 0; ; attempt++) {
      String sha = "";
      try { sha = new JSONObject(call("GET", path, "application/vnd.github+json", null)).getString("sha"); }
      catch (Fail f) { if (f.code != 404) throw f; }
      JSONObject o = new JSONObject().put("message", message)
          .put("content", Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8)));
      if (!sha.isEmpty()) o.put("sha", sha);
      try { call("PUT", path, "application/vnd.github+json", o.toString()); return; }
      catch (Fail f) { if (f.code != 409 || attempt > 1) throw f; }   // someone else pushed: read again
    }
  }

  private String call(String method, String path, String accept, String body) throws IOException {
    HttpURLConnection c = (HttpURLConnection) new URL("https://api.github.com/repos/" + repo + "/contents/" + path).openConnection();
    try {
      c.setRequestMethod(method); c.setConnectTimeout(15000); c.setReadTimeout(20000); c.setUseCaches(false);
      c.setInstanceFollowRedirects(false);   // the token goes to api.github.com only
      c.setRequestProperty("Authorization", "Bearer " + token);
      c.setRequestProperty("Accept", accept);
      c.setRequestProperty("User-Agent", "palma-bugun");
      if (body != null) {
        c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/json");
        try (OutputStream o = c.getOutputStream()) { o.write(body.getBytes(StandardCharsets.UTF_8)); }
      }
      int code = c.getResponseCode();
      if (code / 100 != 2) throw new Fail(code);
      ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] buf = new byte[8192];
      try (InputStream in = c.getInputStream()) { for (int n; (n = in.read(buf)) > 0; ) o.write(buf, 0, n); }
      return o.toString("UTF-8");
    } finally { c.disconnect(); }
  }
}
