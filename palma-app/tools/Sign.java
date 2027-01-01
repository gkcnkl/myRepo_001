import com.android.apksig.*;
import java.io.*;
import java.security.*;
import java.security.cert.*;
import java.util.*;

/** Signs (and aligns) the APK, then verifies the result. Args: in out keystore password. */
public class Sign {
  public static void main(String[] a) throws Exception {
    if (a[2].isEmpty()) throw new IllegalArgumentException("PALMA_KEYSTORE ve PALMA_KEYSTORE_PASS gerekli");
    KeyStore ks = KeyStore.getInstance("PKCS12");
    try (InputStream in = new FileInputStream(a[2])) { ks.load(in, a[3].toCharArray()); }
    String alias = ks.aliases().nextElement();
    ApkSigner.SignerConfig sc = new ApkSigner.SignerConfig.Builder("bugun", (PrivateKey) ks.getKey(alias, a[3].toCharArray()),
        List.of((X509Certificate) ks.getCertificate(alias))).build();
    new ApkSigner.Builder(List.of(sc)).setInputApk(new File(a[0])).setOutputApk(new File(a[1])).setMinSdkVersion(26).build().sign();
    ApkVerifier.Result r = new ApkVerifier.Builder(new File(a[1])).build().verify();
    System.out.println("imza gecerli: " + r.isVerified() + " v2=" + r.isVerifiedUsingV2Scheme() + " v3=" + r.isVerifiedUsingV3Scheme());
    if (!r.isVerified()) { r.getErrors().forEach(System.out::println); System.exit(1); }
  }
}
