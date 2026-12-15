package androidx.media3.exoplayer.rtsp;

import android.net.Uri;
import androidx.annotation.Nullable;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SwitchGuard: ONVIF Profile G kayıttan oynatma. Kayıtlı adres için her istekte "Require: onvif-replay" ve PLAY'de
 * "Range: clock=BAŞLANGIÇ-" gönderilir (ONVIF Streaming Spec 6). Anahtar: sunucu:port + yol (kimlik ve sorgu hariç).
 */
public final class SgReplay {
  private static final Map<String, String> CLOCKS = new ConcurrentHashMap<>();

  private SgReplay() {}

  /** [clockStartUtc] örn. 20261215T101500Z. */
  public static void register(String uri, String clockStartUtc) {
    CLOCKS.put(key(Uri.parse(uri)), clockStartUtc);
  }

  public static void unregister(String uri) {
    CLOCKS.remove(key(Uri.parse(uri)));
  }

  @Nullable
  static String clockFor(Uri uri) {
    if (CLOCKS.isEmpty()) return null;
    String k = key(uri);
    for (Map.Entry<String, String> e : CLOCKS.entrySet()) {
      if (k.startsWith(e.getKey())) return e.getValue();
    }
    return null;
  }

  private static String key(Uri u) {
    String path = u.getPath() == null ? "" : u.getPath();
    while (path.endsWith("/")) path = path.substring(0, path.length() - 1);
    return u.getHost() + ":" + u.getPort() + path;
  }
}
