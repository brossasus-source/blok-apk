package tr.ugco.blokapp;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.hardware.Camera;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.provider.Settings;
import android.media.MediaPlayer;
import android.provider.OpenableColumns;
import android.media.ExifInterface;
import android.os.Build;
import android.provider.MediaStore;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.util.Base64;
import org.json.JSONObject;
import java.util.ArrayList;
import android.view.Surface;
import android.view.TextureView;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.Vibrator;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.os.Message;
import android.os.Environment;
import android.app.DownloadManager;
import android.webkit.DownloadListener;
import android.webkit.MimeTypeMap;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.Toast;

import java.util.HashMap;
import java.util.Locale;

public class MainActivity extends Activity implements TextToSpeech.OnInitListener, SensorEventListener {

    private FrameLayout root;
    private WebView web;
    private TextToSpeech tts;
    private boolean ttsHazir = false;
    private boolean geriKilitli = false;
    private SensorManager sm;
    private boolean sensorIstek = false;
    private volatile float ax = 0, ay = 0, az = 0;
    private long sonSalla = 0;
    // Kamera (uygulamanın içinde canlı önizleme)
    private TextureView kameraView;
    private Camera kamera;
    private boolean kameraOn = false;
    private boolean kameraBekliyor = false;
    private double kx, ky, kw, kh;
    private int kameraKimlik = 0;
    private static final int IZIN_KAMERA = 101;
    private SpeechRecognizer konusan;
    private String konusDil = "tr-TR";
    private boolean konusBekliyor = false;
    private static final int IZIN_MIKROFON = 102;
    // Uyarı kutusu açıkken geçici gizlenen yerel katmanlar
    private final ArrayList<View> gizlenen = new ArrayList<View>();
    // Müzik çalar
    private MediaPlayer muz;
    private boolean muzHazir = false;
    private boolean muzDongu = false;
    private float muzSes = 1f;
    private static final int ISTEK_MUZIK = 79;
    // Konum (GPS)
    private LocationManager lm;
    private LocationListener konumDinleyici;
    private boolean konumIstek = false;
    private boolean konumBekliyor = false;
    private long sonGpsZaman = 0;
    private static final int IZIN_KONUM = 103;
    private static final int IZIN_WEB_MEDYA = 104;   // web görüntüleyicideki sitenin kamera / mikrofon isteği
    private static final int IZIN_WEB_KONUM = 105;   // web görüntüleyicideki sitenin konum isteği
    private static final int ISTEK_KONUS = 78;
    private static final int ISTEK_GALERI = 77;
    private static final int ISTEK_DOSYA_YUKLE = 80;   // web görüntüleyicide <input type=file> dosya seçici
    // Tasarımdaki "Web görüntüleyici" bileşenleri: bileşen adı -> gerçek WebView
    private final HashMap<String, WebView> webler = new HashMap<String, WebView>();
    // Web görüntüleyicinin açtığı pencereler (örn. "Google ile giriş" açılır penceresi)
    private final ArrayList<WebView> popuplar = new ArrayList<WebView>();
    // blob: adresli indirmeler için tek kullanımlık, kısa ömürlü izin (yalnızca kullanıcı indirme başlattıysa)
    private String blobJeton = null;
    // Web görüntüleyicide kamera/mikrofon: oturum boyunca onaylanan "site|tür" kayıtları ve Android izni sonucu beklenen istek
    private final java.util.HashSet<String> webMedyaOnayli = new java.util.HashSet<String>();
    private android.webkit.PermissionRequest webMedyaBekleyen = null;
    private String[] webMedyaKaynaklar = null;
    // Web görüntüleyicide konum (navigator.geolocation): oturum boyunca onaylanan siteler ve Android izni sonucu beklenen istek
    private final java.util.HashSet<String> webKonumOnayli = new java.util.HashSet<String>();
    private android.webkit.GeolocationPermissions.Callback webKonumCb = null;
    private String webKonumSite = null;
    // Web görüntüleyicide açık dosya seçici bekleyen yanıt (iptal edilse bile mutlaka yanıtlanmalı)
    private android.webkit.ValueCallback<Uri[]> yuklemeCb = null;
    // Sayfada <a download="ad"> tıklanınca adı kaydeden kanca: WebView bu adı indirme dinleyicisine iletmez
    private static final String INDIR_KANCA =
            "(function(){if(window.__ugcoDlHook)return;window.__ugcoDlHook=1;"
            + "function kayit(a){try{if(a&&a.hasAttribute&&a.hasAttribute('download')){window.__ugcoDl={h:a.href,n:a.getAttribute('download')||'',t:Date.now()};}}catch(e){}}"
            + "var oc=HTMLAnchorElement.prototype.click;"
            + "HTMLAnchorElement.prototype.click=function(){kayit(this);return oc.apply(this,arguments);};"
            + "var od=EventTarget.prototype.dispatchEvent;"
            + "EventTarget.prototype.dispatchEvent=function(e){try{if(e&&e.type==='click'&&this instanceof HTMLAnchorElement)kayit(this);}catch(x){}return od.apply(this,arguments);};"
            + "document.addEventListener('click',function(e){try{var t=e.target;var a=t&&t.closest?t.closest('a[download]'):null;if(a)kayit(a);}catch(x){}},true);"
            + "})();";
    private long blobJetonZaman = 0;
    // Resim öğeleri Web/Kamera üstünde göstermek için native ImageView katmanları
    private final HashMap<String, ImageView> ustler = new HashMap<String, ImageView>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        root = new FrameLayout(this);
        web = new WebView(this);
        root.addView(web, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);   // ses dosyaları dokunmadan da çalabilsin
        s.setAllowFileAccess(false); // assets klasörü bundan etkilenmez

        tts = new TextToSpeech(this, this);

        // Bloklardan üretilen JS, "Android.toast(...)" gibi çağrılarla buraya ulaşır
        web.addJavascriptInterface(new Kopru(), "Android");
        web.setWebViewClient(new WebViewClient());
        web.loadUrl("file:///android_asset/index.html");
    }

    private void sensorAc() {
        if (sm == null) sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sm == null) return;
        Sensor s = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (s != null) sm.registerListener(this, s, SensorManager.SENSOR_DELAY_GAME);
    }

    private void sensorKapat() {
        if (sm != null) sm.unregisterListener(this);
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        ax = e.values[0];
        ay = e.values[1];
        az = e.values[2];
        double g = Math.sqrt(ax * ax + ay * ay + az * az);
        long simdi = System.currentTimeMillis();
        if (g > 16.0 && simdi - sonSalla > 800) {   // sallama eşiği (yaklaşık 1.6 G)
            sonSalla = simdi;
            runOnUiThread(new Runnable() { public void run() {
                web.evaluateJavascript("window.ugcoSalla && window.ugcoSalla()", null);
            } });
        }
    }

    @Override
    public void onAccuracyChanged(Sensor s, int hassasiyet) { }

    // ---------- Fotoğraf dosyaları ----------
    private File fotoKlasor() {
        File d = new File(getFilesDir(), "foto");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private String guvenliAd(String ad) {
        return ad == null ? "" : ad.replaceAll("[^A-Za-z0-9_-]", "");
    }

    // "Sesli söyle" bloğundaki dil kısa kodunu TextToSpeech için bir Locale'e çevirir
    private Locale ttsDilEslestir(String kod) {
        if (kod == null) return new Locale("tr", "TR");
        switch (kod) {
            case "tr": return new Locale("tr", "TR");
            case "en": return Locale.US;
            case "de": return new Locale("de", "DE");
            case "fr": return new Locale("fr", "FR");
            case "es": return new Locale("es", "ES");
            case "it": return new Locale("it", "IT");
            case "pt": return new Locale("pt", "BR");
            case "ru": return new Locale("ru", "RU");
            case "ar": return new Locale("ar", "SA");
            case "ja": return Locale.JAPAN;
            case "zh-CN": return Locale.SIMPLIFIED_CHINESE;
            default: return new Locale("tr", "TR");
        }
    }

    // ---- Web görüntüleyici ortak kurulumu (giriş/popup/çerez/hata desteği) ----
    // id == null ise bu bir açılır pencere (popup) WebView'idir.
    private void webAyarla(final WebView v, final String id) {
        WebSettings ws = v.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setJavaScriptCanOpenWindowsAutomatically(true);   // window.open() (giriş pencereleri) çalışsın
        ws.setSupportMultipleWindows(true);                  // onCreateWindow çağrılsın
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setAllowFileAccess(false);
        ws.setGeolocationEnabled(true);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= 21) cm.setAcceptThirdPartyCookies(v, true);   // giriş sağlayıcılarının çerezi

        v.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return webDisAdres(url);
            }

            @Override
            public void onPageStarted(WebView view, String startedUrl, android.graphics.Bitmap icon) {
                view.evaluateJavascript(INDIR_KANCA, null);
            }

            @Override
            public void onPageFinished(WebView view, String finishedUrl) {
                view.evaluateJavascript(INDIR_KANCA, null);
                if (Build.VERSION.SDK_INT >= 21) CookieManager.getInstance().flush();   // oturum kalıcı olsun
                if (id != null) {
                    jsCagir("window.ugcoWebYuklendi&&window.ugcoWebYuklendi(" + JSONObject.quote(id) + "," + JSONObject.quote(finishedUrl == null ? "" : finishedUrl) + ")");
                }
            }

            // Sayfa hiç açılamazsa beyaz ekran yerine nedenini göster
            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    String neden = "";
                    if (Build.VERSION.SDK_INT >= 23 && error != null) neden = String.valueOf(error.getDescription());
                    String adres = request.getUrl() == null ? "" : request.getUrl().toString();
                    String html = "<html><head><meta name='viewport' content='width=device-width,initial-scale=1'></head>"
                            + "<body style='font-family:sans-serif;padding:24px;color:#333'>"
                            + "<h3>Sayfa açılamadı</h3><p>" + android.text.TextUtils.htmlEncode(neden) + "</p>"
                            + "<p style='word-break:break-all;color:#888;font-size:13px'>" + android.text.TextUtils.htmlEncode(adres) + "</p>"
                            + "</body></html>";
                    view.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
                }
            }
        });

        // İndirme düğmeleri/bağlantıları: indirme dinleyicisi yoksa WebView hiçbir şey yapmaz
        v.addJavascriptInterface(new BlobKopru(), "UgcoIndir");
        v.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition, String mimeType, long contentLength) {
                if (id == null) {
                    indirmeBaslat(v, url, userAgent, contentDisposition, mimeType, null);
                } else {
                    indirmeAdSor(v, url, userAgent, contentDisposition, mimeType);
                }
                // İndirme için açılıp boş kalan pencereyi kapat (blob indirmesinde pencere işini bitirene dek açık kalır)
                if (id == null && !v.canGoBack() && url != null && !url.toLowerCase(Locale.ROOT).startsWith("blob:")) popupKapat(v);
            }
        });

        v.setWebChromeClient(new WebChromeClient() {
            // Site yeni pencere açmak isterse (örn. "Google ile giriş") ekranın üstünde ayrı bir WebView'de aç
            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                WebView p = new WebView(MainActivity.this);
                webAyarla(p, null);
                root.addView(p, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                popuplar.add(p);
                WebView.WebViewTransport t = (WebView.WebViewTransport) resultMsg.obj;
                t.setWebView(p);
                resultMsg.sendToTarget();
                return true;
            }

            // <input type="file"> (dosya yükleme): sistemin dosya seçicisini aç, seçileni sayfaya ver
            @Override
            public boolean onShowFileChooser(WebView view, android.webkit.ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (yuklemeCb != null) {
                    yuklemeCb.onReceiveValue(null);   // önceki bekleyen istek açık kalmasın
                    yuklemeCb = null;
                }
                yuklemeCb = cb;
                try {
                    startActivityForResult(params.createIntent(), ISTEK_DOSYA_YUKLE);
                } catch (Exception e) {
                    yuklemeCb = null;
                    cb.onReceiveValue(null);
                    indirMesaj("Dosya seçici açılamadı.");
                }
                return true;
            }

            // Site kamera / mikrofon istediğinde (getUserMedia). Bu yöntem yoksa Android isteği sessizce reddeder.
            @Override
            public void onPermissionRequest(final android.webkit.PermissionRequest request) {
                runOnUiThread(new Runnable() {
                    public void run() { webMedyaIste(request); }
                });
            }

            @Override
            public void onPermissionRequestCanceled(android.webkit.PermissionRequest request) {
                if (request == webMedyaBekleyen) {
                    webMedyaBekleyen = null;
                    webMedyaKaynaklar = null;
                }
            }

            // Site konum istediğinde (navigator.geolocation). Bu yöntem yoksa Android isteği sessizce reddeder.
            @Override
            public void onGeolocationPermissionsShowPrompt(final String origin, final android.webkit.GeolocationPermissions.Callback callback) {
                runOnUiThread(new Runnable() {
                    public void run() { webKonumIste(origin, callback); }
                });
            }

            @Override
            public void onGeolocationPermissionsHidePrompt() {
                // site isteği geri çekti: bekleyen yanıt geçersiz
                webKonumCb = null;
                webKonumSite = null;
            }

            // Site window.close() derse (giriş bitince) açılır pencereyi kapat
            @Override
            public void onCloseWindow(WebView pencere) {
                popupKapat(pencere);
            }
        });
    }

    // http/https/about/data/blob sayfaları WebView'de kalır; mailto:, tel:, intent: gibi adresler ilgili uygulamada açılır
    private boolean webDisAdres(String url) {
        if (url == null) return false;
        String u = url.toLowerCase(Locale.ROOT);
        if (u.startsWith("http:") || u.startsWith("https:") || u.startsWith("about:")
                || u.startsWith("data:") || u.startsWith("blob:") || u.startsWith("javascript:") || u.startsWith("file:")) {
            return false;
        }
        try {
            Intent it = u.startsWith("intent:")
                    ? Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
                    : new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            it.addCategory(Intent.CATEGORY_BROWSABLE);
            it.setComponent(null);
            it.setSelector(null);
            startActivity(it);
        } catch (Exception e) {
            // açacak uygulama yok: sessizce yoksay
        }
        return true;
    }

    private void popupKapat(final WebView p) {
        root.post(new Runnable() {
            public void run() {
                if (popuplar.remove(p)) {
                    root.removeView(p);
                    p.stopLoading();
                    p.destroy();
                }
            }
        });
    }

    // ---- Web görüntüleyicide dosya indirme ----
    private void indirMesaj(final String m) {
        runOnUiThread(new Runnable() {
            public void run() { Toast.makeText(MainActivity.this, m, Toast.LENGTH_LONG).show(); }
        });
    }

    private String indirAdTemizle(String ad) {
        if (ad == null) ad = "";
        ad = ad.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        if (ad.length() > 100) ad = ad.substring(ad.length() - 100);
        if (ad.length() == 0 || ad.equals(".") || ad.equals("..")) ad = "indirilen_dosya";
        return ad;
    }

    // Dosya adı: önce Content-Disposition, sonra adresin son parçası. Var olan uzantıya (.php gibi) ASLA dokunmaz;
    // (URLUtil.guessFileName sunucu türü uyuşmazsa uzantıyı atıp .bin yazıyordu)
    private String indirAdBul(String url, String contentDisposition, String mimeType, String onerilenAd) {
        String ad = null;
        if (contentDisposition != null) {
            java.util.regex.Matcher m1 = java.util.regex.Pattern.compile(
                    "filename\\*\\s*=\\s*[^']*'[^']*'([^;]+)", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(contentDisposition);
            if (m1.find()) {
                ad = Uri.decode(m1.group(1).trim());
            } else {
                java.util.regex.Matcher m2 = java.util.regex.Pattern.compile(
                        "filename\\s*=\\s*(?:\"([^\"]*)\"|([^;]+))", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(contentDisposition);
                if (m2.find()) ad = m2.group(1) != null ? m2.group(1) : m2.group(2).trim();
            }
        }
        if ((ad == null || ad.trim().length() == 0) && onerilenAd != null && onerilenAd.trim().length() > 0) {
            ad = onerilenAd;   // sayfadaki <a download="ad"> adı (blob:/data: ve adı sunucudan gelmeyen indirmelerde)
        }
        if (ad == null || ad.trim().length() == 0) {
            try {
                String son = Uri.parse(url).getLastPathSegment();
                if (son != null) ad = Uri.decode(son);
            } catch (Exception e) {
                ad = null;
            }
        }
        if (ad == null) ad = "";
        int kes = Math.max(ad.lastIndexOf('/'), ad.lastIndexOf('\\'));   // yol parçalarını at
        if (kes >= 0) ad = ad.substring(kes + 1);
        ad = indirAdTemizle(ad);
        if (ad.lastIndexOf('.') <= 0 && mimeType != null && !mimeType.equalsIgnoreCase("application/octet-stream")) {
            String uz = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType);   // yalnızca uzantı HİÇ yoksa ekle
            if (uz != null) ad = ad + "." + uz;
        }
        return ad;
    }

    // Kayıt türünü dosya adındaki uzantıdan seçer: tür ile uzantı uyuşursa sistem adı değiştirmez
    private String indirTur(String ad, String verilenTur) {
        int n = ad.lastIndexOf('.');
        if (n > 0 && n < ad.length() - 1) {
            String t = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ad.substring(n + 1).toLowerCase(Locale.ROOT));
            return t != null ? t : "application/octet-stream";   // bilinmeyen uzantı (örn. .php): ad bozulmasın
        }
        return (verilenTur == null || verilenTur.length() == 0) ? "application/octet-stream" : verilenTur;
    }

    // http/https: Android'in indirme yöneticisi (bildirim + ilerleme); data: ve blob: adresleri kendimiz kaydederiz
    // WebView, <a download="ad"> adını iletmez: sayfada kancayla kaydettiğimiz adı okuyup indirmeyi başlatır
    private void indirmeAdSor(final WebView v, final String url, final String userAgent, final String contentDisposition, final String mimeType) {
        try {
            v.evaluateJavascript("(function(){try{var d=window.__ugcoDl;return d?JSON.stringify({h:d.h,n:d.n,a:Date.now()-d.t}):'';}catch(e){return '';}})()",
                    new android.webkit.ValueCallback<String>() {
                        public void onReceiveValue(String deger) {
                            String ad = null;
                            try {
                                if (deger != null && deger.length() > 2 && !"null".equals(deger)) {
                                    Object o = new org.json.JSONTokener(deger).nextValue();
                                    JSONObject d = new JSONObject(String.valueOf(o));
                                    String n = d.optString("n", "");
                                    String h = d.optString("h", "");
                                    long yas = d.optLong("a", 999999);
                                    // aynı adres ya da son 5 saniye içindeki tıklama
                                    if (n.length() > 0 && (h.equals(url) || yas <= 5000)) ad = n;
                                }
                            } catch (Exception e) {
                                ad = null;
                            }
                            indirmeBaslat(v, url, userAgent, contentDisposition, mimeType, ad);
                        }
                    });
        } catch (Exception e) {
            indirmeBaslat(v, url, userAgent, contentDisposition, mimeType, null);
        }
    }

    private void indirmeBaslat(WebView v, String url, String userAgent, String contentDisposition, String mimeType, String onerilenAd) {
        if (url == null || url.length() == 0) return;
        try {
            String low = url.toLowerCase(Locale.ROOT);
            String ad = indirAdBul(url, contentDisposition, mimeType, onerilenAd);
            if (low.startsWith("data:")) { dataKaydet(url, ad, mimeType); return; }
            if (low.startsWith("blob:")) { blobIndir(v, url, ad, mimeType); return; }
            if (!(low.startsWith("http:") || low.startsWith("https:"))) {
                indirMesaj("Bu adres indirilemiyor.");
                return;
            }
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
            r.setMimeType(indirTur(ad, mimeType));
            String cerez = CookieManager.getInstance().getCookie(url);   // girişli sitelerde indirme için
            if (cerez != null) r.addRequestHeader("Cookie", cerez);
            if (userAgent != null) r.addRequestHeader("User-Agent", userAgent);
            String ref = v.getUrl();
            if (ref != null) r.addRequestHeader("Referer", ref);
            r.setTitle(ad);
            r.setDescription("UGCO");
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            try {
                r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, ad);
                dm.enqueue(r);
            } catch (Exception e1) {
                // eski Android'de depolama izni yoksa uygulamanın kendi indirme klasörüne
                r.setDestinationInExternalFilesDir(MainActivity.this, Environment.DIRECTORY_DOWNLOADS, ad);
                dm.enqueue(r);
            }
            indirMesaj("İndiriliyor: " + ad);
        } catch (Exception e) {
            indirMesaj("İndirme başlatılamadı.");
        }
    }

    private void dataKaydet(final String url, final String ad, final String mimeType) {
        new Thread(new Runnable() {
            public void run() {
                try {
                    int vir = url.indexOf(',');
                    if (vir < 0) throw new IllegalArgumentException("data adresi bozuk");
                    String baslik = url.substring(5, vir);
                    String yuk = url.substring(vir + 1);
                    byte[] b = baslik.toLowerCase(Locale.ROOT).endsWith(";base64")
                            ? Base64.decode(yuk, Base64.DEFAULT)
                            : Uri.decode(yuk).getBytes("UTF-8");
                    String m = baslik.split(";")[0];
                    dosyaKaydet(b, ad, m.length() > 0 ? m : mimeType);
                } catch (Exception e) {
                    indirMesaj("Dosya kaydedilemedi.");
                }
            }
        }).start();
    }

    // blob: adresi yalnızca sayfanın kendi içinden okunabilir: sayfada fetch çalıştırıp sonucu dar köprüye (UgcoIndir) aktarırız
    private void blobIndir(WebView v, String url, String ad, String mimeType) {
        blobJeton = Long.toHexString(System.nanoTime()) + Long.toHexString(Double.doubleToLongBits(Math.random()));
        blobJetonZaman = System.currentTimeMillis();
        String js = "(function(){var J=" + JSONObject.quote(blobJeton) + ",N=" + JSONObject.quote(ad) + ",M=" + JSONObject.quote(mimeType == null ? "" : mimeType) + ";"
                + "fetch(" + JSONObject.quote(url) + ").then(function(r){return r.blob();}).then(function(b){var f=new FileReader();"
                + "f.onloadend=function(){UgcoIndir.kaydet(J,N,M||b.type||'',String(f.result));};f.readAsDataURL(b);})"
                + ".catch(function(e){UgcoIndir.hata(J);});})();";
        v.evaluateJavascript(js, null);
        indirMesaj("Hazırlanıyor: " + ad);
    }

    // Dosyayı kaydeder: Android 10+ ise İndirilenler/UGCO, eskiyse uygulamanın kendi indirme klasörü
    private void dosyaKaydet(byte[] veri, String ad, String mimeType) {
        String temiz = indirAdTemizle(ad);
        String tur = indirTur(temiz, mimeType);
        try {
            String yer;
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Downloads.DISPLAY_NAME, temiz);
                cv.put(MediaStore.Downloads.MIME_TYPE, tur);
                cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/UGCO");
                cv.put(MediaStore.Downloads.IS_PENDING, 1);
                Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (u == null) throw new java.io.IOException("kayıt açılamadı");
                OutputStream o = getContentResolver().openOutputStream(u);
                try { o.write(veri); } finally { o.close(); }
                cv.clear();
                cv.put(MediaStore.Downloads.IS_PENDING, 0);
                getContentResolver().update(u, cv, null, null);
                yer = "İndirilenler/UGCO";
            } else {
                File k = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (k == null) throw new java.io.IOException("klasör yok");
                if (!k.exists()) k.mkdirs();
                File f = new File(k, temiz);
                if (f.exists()) f = new File(k, System.currentTimeMillis() + "_" + temiz);
                FileOutputStream o = new FileOutputStream(f);
                try { o.write(veri); } finally { o.close(); }
                yer = f.getAbsolutePath();
            }
            indirMesaj("Kaydedildi: " + temiz + "  (" + yer + ")");
        } catch (Exception e) {
            indirMesaj("Dosya kaydedilemedi.");
        }
    }

    // Web görüntüleyicideki sayfaların kullanabildiği TEK köprü. Yalnızca kullanıcı bir blob indirmesi başlattıktan sonraki
    // 60 saniye içinde, doğru tek kullanımlık jetonla ve en çok ~45 MB için çalışır; başka bir şey yapamaz.
    private class BlobKopru {
        private boolean gecerli(String jeton) {
            boolean ok = blobJeton != null && blobJeton.equals(jeton)
                    && System.currentTimeMillis() - blobJetonZaman < 60000;
            if (ok) blobJeton = null;   // tek kullanım
            return ok;
        }

        @JavascriptInterface
        public void kaydet(String jeton, String ad, String mimeType, String veri) {
            if (!gecerli(jeton) || veri == null) return;
            if (veri.length() > 60000000) { indirMesaj("Dosya çok büyük."); return; }
            int vir = veri.indexOf(',');
            if (vir < 0) { indirMesaj("Dosya kaydedilemedi."); return; }
            try {
                dosyaKaydet(Base64.decode(veri.substring(vir + 1), Base64.DEFAULT), ad, mimeType);
            } catch (Exception e) {
                indirMesaj("Dosya kaydedilemedi.");
            }
        }

        @JavascriptInterface
        public void hata(String jeton) {
            if (gecerli(jeton)) indirMesaj("Dosya indirilemedi.");
        }
    }

    // İzin AndroidManifest.xml'de hiç tanımlı değilse Android izin penceresini göstermez, uygulama ayarlarında da listelemez
    private boolean izinTanimliMi(String izin) {
        try {
            android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), PackageManager.GET_PERMISSIONS);
            if (pi.requestedPermissions != null) {
                for (String p : pi.requestedPermissions) {
                    if (izin.equals(p)) return true;
                }
            }
            return false;
        } catch (Exception e) {
            return true;   // bilinmiyorsa yanlış suçlama yapma
        }
    }

    // ---- Web görüntüleyicide kamera / mikrofon (getUserMedia) ----
    // Sitenin isteğini önce kullanıcıya sorar (oturum boyunca site başına hatırlanır), sonra gerekirse Android iznini ister.
    private void webMedyaIste(final android.webkit.PermissionRequest r) {
        boolean kam = false, mik = false;
        for (String k : r.getResources()) {
            if (android.webkit.PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(k)) kam = true;
            else if (android.webkit.PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(k)) mik = true;
        }
        if (!kam && !mik) {   // yalnızca kamera/mikrofon desteklenir
            webMedyaRed(r);
            return;
        }
        String yok = "";
        if (kam && !izinTanimliMi(Manifest.permission.CAMERA)) yok += " CAMERA";
        if (mik && !izinTanimliMi(Manifest.permission.RECORD_AUDIO)) yok += " RECORD_AUDIO";
        if (yok.length() > 0) {
            webMedyaRed(r);
            indirMesaj("AndroidManifest.xml dosyasında şu izin tanımlı değil:" + yok + ". Eklenip APK yeniden derlenmeli.");
            return;
        }
        final String[] kaynaklar;
        if (kam && mik) kaynaklar = new String[]{android.webkit.PermissionRequest.RESOURCE_VIDEO_CAPTURE, android.webkit.PermissionRequest.RESOURCE_AUDIO_CAPTURE};
        else if (kam) kaynaklar = new String[]{android.webkit.PermissionRequest.RESOURCE_VIDEO_CAPTURE};
        else kaynaklar = new String[]{android.webkit.PermissionRequest.RESOURCE_AUDIO_CAPTURE};
        final String site = r.getOrigin() == null ? "" : r.getOrigin().toString();
        final String anahtar = site + "|" + (kam ? "k" : "") + (mik ? "m" : "");
        if (webMedyaOnayli.contains(anahtar)) {
            webMedyaAndroidIzni(r, kaynaklar);
            return;
        }
        if (isFinishing()) {
            webMedyaRed(r);
            return;
        }
        String ne = (kam && mik) ? "kamerayı ve mikrofonu" : (kam ? "kamerayı" : "mikrofonu");
        try {
            new AlertDialog.Builder(MainActivity.this)
                    .setTitle("İzin isteği")
                    .setMessage(site + " adresi " + ne + " kullanmak istiyor. İzin verilsin mi?")
                    .setPositiveButton("İzin ver", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) {
                            webMedyaOnayli.add(anahtar);
                            webMedyaAndroidIzni(r, kaynaklar);
                        }
                    })
                    .setNegativeButton("Reddet", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) { webMedyaRed(r); }
                    })
                    .setOnCancelListener(new DialogInterface.OnCancelListener() {
                        public void onCancel(DialogInterface d) { webMedyaRed(r); }
                    })
                    .show();
        } catch (Exception e) {
            webMedyaRed(r);
        }
    }

    private String webMedyaIzinAdi(String kaynak) {
        return android.webkit.PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(kaynak)
                ? Manifest.permission.CAMERA : Manifest.permission.RECORD_AUDIO;
    }

    private void webMedyaRed(android.webkit.PermissionRequest r) {
        try { r.deny(); } catch (Exception e) { /* istek zaten iptal edilmiş olabilir */ }
    }

    // Android (çalışma zamanı) iznini kontrol eder; eksikse ister, sonucu onRequestPermissionsResult'ta işlenir
    private void webMedyaAndroidIzni(android.webkit.PermissionRequest r, String[] kaynaklar) {
        ArrayList<String> eksik = new ArrayList<String>();
        if (Build.VERSION.SDK_INT >= 23) {
            for (String k : kaynaklar) {
                String p = webMedyaIzinAdi(k);
                if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) eksik.add(p);
            }
        }
        if (eksik.isEmpty()) {
            try { r.grant(kaynaklar); } catch (Exception e) { /* istek iptal edilmiş olabilir */ }
            return;
        }
        if (webMedyaBekleyen != null) webMedyaRed(webMedyaBekleyen);   // önceki bekleyen istek açık kalmasın
        webMedyaBekleyen = r;
        webMedyaKaynaklar = kaynaklar;
        requestPermissions(eksik.toArray(new String[eksik.size()]), IZIN_WEB_MEDYA);
    }

    // Android izin penceresi kapandı: hepsi verildiyse siteye ver, değilse reddet
    private void webMedyaSonuc() {
        android.webkit.PermissionRequest r = webMedyaBekleyen;
        String[] k = webMedyaKaynaklar;
        webMedyaBekleyen = null;
        webMedyaKaynaklar = null;
        if (r == null || k == null) return;
        boolean hepsi = true;
        for (String x : k) {
            if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(webMedyaIzinAdi(x)) != PackageManager.PERMISSION_GRANTED) hepsi = false;
        }
        if (hepsi) {
            try { r.grant(k); } catch (Exception e) { /* istek iptal edilmiş olabilir */ }
        } else {
            webMedyaRed(r);
            indirMesaj("Kamera/mikrofon izni verilmedi. Uygulama ayarlarından izin verebilirsiniz.");
        }
    }

    // ---- Web görüntüleyicide konum (navigator.geolocation) ----
    // Sitenin isteğini önce kullanıcıya sorar (oturum boyunca site başına hatırlanır), sonra gerekirse Android konum iznini ister.
    private void webKonumIste(String site, final android.webkit.GeolocationPermissions.Callback cb) {
        final String adres = site == null ? "" : site;
        if (!izinTanimliMi(Manifest.permission.ACCESS_FINE_LOCATION) && !izinTanimliMi(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            webKonumYanit(cb, adres, false);
            indirMesaj("AndroidManifest.xml dosyasında konum izni (ACCESS_FINE_LOCATION) tanımlı değil. Eklenip APK yeniden derlenmeli.");
            return;
        }
        if (webKonumOnayli.contains(adres)) {
            webKonumAndroidIzni(adres, cb);
            return;
        }
        if (isFinishing()) {
            webKonumYanit(cb, adres, false);
            return;
        }
        try {
            new AlertDialog.Builder(MainActivity.this)
                    .setTitle("İzin isteği")
                    .setMessage(adres + " adresi konumunuzu görmek istiyor. İzin verilsin mi?")
                    .setPositiveButton("İzin ver", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) {
                            webKonumOnayli.add(adres);
                            webKonumAndroidIzni(adres, cb);
                        }
                    })
                    .setNegativeButton("Reddet", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) { webKonumYanit(cb, adres, false); }
                    })
                    .setOnCancelListener(new DialogInterface.OnCancelListener() {
                        public void onCancel(DialogInterface d) { webKonumYanit(cb, adres, false); }
                    })
                    .show();
        } catch (Exception e) {
            webKonumYanit(cb, adres, false);
        }
    }

    private void webKonumYanit(android.webkit.GeolocationPermissions.Callback cb, String site, boolean izin) {
        try { cb.invoke(site, izin, false); } catch (Exception e) { /* istek geri çekilmiş olabilir */ }
    }

    // Kesin ya da yaklaşık konum izninden biri yeterli
    private boolean webKonumAndroidVar() {
        return Build.VERSION.SDK_INT < 23
                || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void webKonumAndroidIzni(String site, android.webkit.GeolocationPermissions.Callback cb) {
        if (webKonumAndroidVar()) {
            webKonumYanit(cb, site, true);
            return;
        }
        if (webKonumCb != null) webKonumYanit(webKonumCb, webKonumSite, false);   // önceki bekleyen istek açık kalmasın
        webKonumCb = cb;
        webKonumSite = site;
        requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, IZIN_WEB_KONUM);
    }

    // Android izin penceresi kapandı: izin varsa siteye ver, yoksa reddet
    private void webKonumSonuc() {
        android.webkit.GeolocationPermissions.Callback cb = webKonumCb;
        String site = webKonumSite;
        webKonumCb = null;
        webKonumSite = null;
        if (cb == null) return;
        boolean var = webKonumAndroidVar();
        webKonumYanit(cb, site, var);
        if (!var) indirMesaj("Konum izni verilmedi. Uygulama ayarlarından izin verebilirsiniz.");
    }

    private void jsCagir(String js) {
        web.evaluateJavascript(js, null);
    }

    // Ham JPEG verisini döndürüp küçülterek foto/<ad>.jpg olarak kaydeder
    private String fotoKaydet(byte[] ham, String ad) {
        try {
            File gecici = new File(fotoKlasor(), "_gecici.jpg");
            FileOutputStream f = new FileOutputStream(gecici);
            f.write(ham);
            f.close();
            int derece = 0;
            try {
                ExifInterface ex = new ExifInterface(gecici.getAbsolutePath());
                int o = ex.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                if (o == ExifInterface.ORIENTATION_ROTATE_90) derece = 90;
                else if (o == ExifInterface.ORIENTATION_ROTATE_180) derece = 180;
                else if (o == ExifInterface.ORIENTATION_ROTATE_270) derece = 270;
            } catch (Exception e) { }
            BitmapFactory.Options sinir = new BitmapFactory.Options();
            sinir.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(gecici.getAbsolutePath(), sinir);
            int ornek = 1;
            while (Math.max(sinir.outWidth, sinir.outHeight) / ornek > 2400) ornek *= 2;
            BitmapFactory.Options sec = new BitmapFactory.Options();
            sec.inSampleSize = ornek;
            Bitmap bm = BitmapFactory.decodeFile(gecici.getAbsolutePath(), sec);
            if (bm == null) return null;
            int enb = Math.max(bm.getWidth(), bm.getHeight());
            if (enb > 1600) {
                float k = 1600f / enb;
                bm = Bitmap.createScaledBitmap(bm, Math.round(bm.getWidth() * k), Math.round(bm.getHeight() * k), true);
            }
            if (derece != 0) {
                Matrix m = new Matrix();
                m.postRotate(derece);
                bm = Bitmap.createBitmap(bm, 0, 0, bm.getWidth(), bm.getHeight(), m, true);
            }
            FileOutputStream cikis = new FileOutputStream(new File(fotoKlasor(), ad + ".jpg"));
            bm.compress(Bitmap.CompressFormat.JPEG, 88, cikis);
            cikis.close();
            gecici.delete();
            return ad;
        } catch (Exception e) {
            return null;
        }
    }

    // ---------- Kamera ----------
    private int ekranDerece() {
        int r = getWindowManager().getDefaultDisplay().getRotation();
        return r == Surface.ROTATION_90 ? 90 : (r == Surface.ROTATION_180 ? 180 : (r == Surface.ROTATION_270 ? 270 : 0));
    }

    private void kameraKapat() {
        if (kamera != null) {
            try { kamera.stopPreview(); } catch (Exception e) { }
            try { kamera.release(); } catch (Exception e) { }
            kamera = null;
        }
    }

    private void kameraGoster(double x, double y, double w, double h) {
        if (kameraView != null) return;
        kameraView = new TextureView(this);
        int rw = root.getWidth();
        int rh = root.getHeight();
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams((int) (w * rw), (int) (h * rh));
        lp.leftMargin = (int) (x * rw);
        lp.topMargin = (int) (y * rh);
        root.addView(kameraView, lp);
        kameraView.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            public void onSurfaceTextureAvailable(SurfaceTexture st, int w2, int h2) { kameraKur(st, w2, h2); }
            public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w2, int h2) { }
            public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { kameraKapat(); return true; }
            public void onSurfaceTextureUpdated(SurfaceTexture st) { }
        });
    }

    private void kameraKur(SurfaceTexture st, int vw, int vh) {
        if (kameraView == null || st == null || vw == 0 || vh == 0) return;
        try {
            kameraKapat();
            int hedef = kameraOn ? Camera.CameraInfo.CAMERA_FACING_FRONT : Camera.CameraInfo.CAMERA_FACING_BACK;
            kameraKimlik = 0;
            Camera.CameraInfo bilgi = new Camera.CameraInfo();
            int n = Camera.getNumberOfCameras();
            for (int i = 0; i < n; i++) {
                Camera.getCameraInfo(i, bilgi);
                if (bilgi.facing == hedef) { kameraKimlik = i; break; }
            }
            kamera = Camera.open(kameraKimlik);
            Camera.getCameraInfo(kameraKimlik, bilgi);
            int derece = ekranDerece();
            int sonuc;
            if (bilgi.facing == Camera.CameraInfo.CAMERA_FACING_FRONT) {
                sonuc = (bilgi.orientation + derece) % 360;
                sonuc = (360 - sonuc) % 360;
            } else {
                sonuc = (bilgi.orientation - derece + 360) % 360;
            }
            kamera.setDisplayOrientation(sonuc);

            Camera.Parameters p = kamera.getParameters();
            boolean dik = derece % 180 == 0;
            double oran = (double) Math.max(vw, vh) / Math.min(vw, vh);
            Camera.Size en = null;
            double fark = 1e9;
            for (Camera.Size s : p.getSupportedPreviewSizes()) {
                if (s.width > 1920) continue;
                double f = Math.abs((double) s.width / s.height - oran) + Math.abs(s.width - 1280) / 100000.0;
                if (f < fark) { fark = f; en = s; }
            }
            if (en != null) p.setPreviewSize(en.width, en.height);
            if (en != null) {
                Camera.Size foto = null;
                double ff = 1e9;
                for (Camera.Size s : p.getSupportedPictureSizes()) {
                    if (s.width > 2600) continue;
                    double f = Math.abs((double) s.width / s.height - (double) en.width / en.height) + Math.abs(s.width - 2000) / 100000.0;
                    if (f < ff) { ff = f; foto = s; }
                }
                if (foto != null) p.setPictureSize(foto.width, foto.height);
            }
            List<String> odak = p.getSupportedFocusModes();
            if (odak != null && odak.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
                p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            }
            kamera.setParameters(p);
            kamera.setPreviewTexture(st);
            kamera.startPreview();

            // Görüntüyü bozmadan kutuyu dolduracak şekilde ortadan kırp
            if (en != null) {
                double pw = en.width;
                double ph = en.height;
                if (dik) { double t = pw; pw = ph; ph = t; }
                double olcek = Math.max(vw / pw, vh / ph);
                Matrix m = new Matrix();
                m.setScale((float) (pw * olcek / vw), (float) (ph * olcek / vh), vw / 2f, vh / 2f);
                kameraView.setTransform(m);
            }
        } catch (Exception e) {
            kameraKapat();
        }
    }

    private int fotoDonme() {
        Camera.CameraInfo bilgi = new Camera.CameraInfo();
        Camera.getCameraInfo(kameraKimlik, bilgi);
        int cihaz = (360 - ekranDerece()) % 360;
        if (bilgi.facing == Camera.CameraInfo.CAMERA_FACING_FRONT) return (bilgi.orientation - cihaz + 360) % 360;
        return (bilgi.orientation + cihaz) % 360;
    }

    @Override
    public void onRequestPermissionsResult(int istek, String[] izinler, int[] sonuclar) {
        super.onRequestPermissionsResult(istek, izinler, sonuclar);
        if (istek == IZIN_WEB_MEDYA) {
            webMedyaSonuc();
            return;
        }
        if (istek == IZIN_WEB_KONUM) {
            webKonumSonuc();
            return;
        }
        if (istek == IZIN_KAMERA && kameraBekliyor) {
            kameraBekliyor = false;
            if (sonuclar.length > 0 && sonuclar[0] == PackageManager.PERMISSION_GRANTED) {
                kameraGoster(kx, ky, kw, kh);
            } else {
                Toast.makeText(this, "Kamera izni verilmedi", Toast.LENGTH_LONG).show();
            }
        } else if (istek == IZIN_MIKROFON && konusBekliyor) {
            konusBekliyor = false;
            if (sonuclar.length > 0 && sonuclar[0] == PackageManager.PERMISSION_GRANTED) konusBaslatIc();
            else jsKonus("", "izin");
        } else if (istek == IZIN_KONUM && konumBekliyor) {
            konumBekliyor = false;
            boolean verildi = false;
            for (int s : sonuclar) if (s == PackageManager.PERMISSION_GRANTED) verildi = true;
            if (verildi) konumBaslatIc(true);
            else konumIzinDialog();
        }
    }

    // ---------- Konuşma tanıma (sesi yazıya çevirme) ----------
    private void jsKonus(String metin, String hata) {
        jsCagir("window.ugcoKonusSonuc && window.ugcoKonusSonuc(" + JSONObject.quote(metin) + "," + JSONObject.quote(hata) + ")");
    }

    private Intent konusNiyeti() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, konusDil);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        return i;
    }

    private void konusBaslatIc() {
        try {
            if (!SpeechRecognizer.isRecognitionAvailable(this)) {
                startActivityForResult(konusNiyeti(), ISTEK_KONUS);   // sistemin kendi ses penceresi
                return;
            }
            if (konusan == null) {
                konusan = SpeechRecognizer.createSpeechRecognizer(this);
                konusan.setRecognitionListener(new RecognitionListener() {
                    public void onReadyForSpeech(Bundle b) { }
                    public void onBeginningOfSpeech() { }
                    public void onRmsChanged(float v) { }
                    public void onBufferReceived(byte[] b) { }
                    public void onEndOfSpeech() { }
                    public void onError(int hata) { jsKonus("", "hata" + hata); }
                    public void onResults(Bundle b) {
                        ArrayList<String> l = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                        String t = (l != null && l.size() > 0) ? l.get(0) : "";
                        jsKonus(t, t.length() == 0 ? "bos" : "");
                    }
                    public void onPartialResults(Bundle b) { }
                    public void onEvent(int tur, Bundle b) { }
                });
            }
            konusan.startListening(konusNiyeti());
        } catch (Exception e) {
            jsKonus("", "hata");
        }
    }

    // ---------- Müzik çalar ----------
    private File muzikKlasor() {
        File d = new File(getFilesDir(), "muzik");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private String muzikAdi(String ad) {
        return ad == null ? "" : ad.replaceAll("[^A-Za-z0-9_.-]", "");
    }

    private void muzKapat() {
        if (muz != null) {
            try { muz.release(); } catch (Exception e) { }
            muz = null;
        }
        muzHazir = false;
    }

    // tur: m = medya (uygulamanın içindeki), u = internet adresi, d = telefondan seçilip kaydedilen dosya
    private void muzCal(String tur, String deger) {
        muzKapat();
        try {
            muz = new MediaPlayer();
            if ("m".equals(tur)) {
                AssetFileDescriptor a = getAssets().openFd("img/m/" + muzikAdi(deger));
                muz.setDataSource(a.getFileDescriptor(), a.getStartOffset(), a.getLength());
                a.close();
            } else if ("u".equals(tur)) {
                muz.setDataSource(deger);
            } else {
                muz.setDataSource(new File(muzikKlasor(), muzikAdi(deger)).getAbsolutePath());
            }
            muz.setLooping(muzDongu);
            muz.setVolume(muzSes, muzSes);
            muz.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                public void onPrepared(MediaPlayer mp) { muzHazir = true; mp.start(); }
            });
            muz.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                public void onCompletion(MediaPlayer mp) { jsCagir("window.ugcoMuzikBitti && window.ugcoMuzikBitti()"); }
            });
            muz.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                public boolean onError(MediaPlayer mp, int ne, int ekstra) {
                    jsCagir("window.ugcoMuzikHata && window.ugcoMuzikHata()");
                    return true;
                }
            });
            muz.prepareAsync();
        } catch (Exception e) {
            muzKapat();
            jsCagir("window.ugcoMuzikHata && window.ugcoMuzikHata()");
        }
    }

    // ---------- Konum (GPS) ----------
    private void konumGonder(Location l) {
        jsCagir("window.ugcoKonum && window.ugcoKonum({lat:" + l.getLatitude() + ",lon:" + l.getLongitude()
                + ",hiz:" + (l.hasSpeed() ? l.getSpeed() : 0) + ",yon:" + (l.hasBearing() ? l.getBearing() : 0)
                + ",yuk:" + (l.hasAltitude() ? l.getAltitude() : 0) + ",dog:" + (l.hasAccuracy() ? l.getAccuracy() : 0) + "})");
    }

    private void konumDialog() {
        new AlertDialog.Builder(this)
            .setTitle("Konum kapalı")
            .setMessage("Konumunuzu bulabilmemiz için telefonun konum (GPS) servisini açmanız gerekiyor.")
            .setPositiveButton("Ayarları aç", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int i) {
                    try { startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)); } catch (Exception e) { }
                }
            })
            .setNegativeButton("Vazgeç", null)
            .show();
    }

    private void konumIzinDialog() {
        new AlertDialog.Builder(this)
            .setTitle("Konum izni gerekli")
            .setMessage("Konumunuzu görebilmek için uygulamaya konum izni vermeniz gerekiyor. Uygulama ayarlarından izin verebilirsiniz.")
            .setPositiveButton("Ayarları aç", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int i) {
                    try {
                        Intent it = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                        it.setData(Uri.parse("package:" + getPackageName()));
                        startActivity(it);
                    } catch (Exception e) { }
                }
            })
            .setNegativeButton("Vazgeç", null)
            .show();
    }

    private void konumBaslatIc(boolean sor) {
        try {
            if (lm == null) lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) return;
            boolean gps = lm.isProviderEnabled(LocationManager.GPS_PROVIDER);
            boolean ag = lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
            if (!gps && !ag) {
                konumIstek = true;          // ayardan dönünce yeniden denensin
                if (sor) konumDialog();
                return;
            }
            konumIstek = true;
            if (konumDinleyici == null) {
                konumDinleyici = new LocationListener() {
                    public void onLocationChanged(Location l) {
                        long simdi = System.currentTimeMillis();
                        if (LocationManager.GPS_PROVIDER.equals(l.getProvider())) sonGpsZaman = simdi;
                        else if (simdi - sonGpsZaman < 10000) return;   // GPS varken ağ konumunu yok say
                        konumGonder(l);
                    }
                    public void onStatusChanged(String p, int durum, Bundle b) { }
                    public void onProviderEnabled(String p) { }
                    public void onProviderDisabled(String p) { }
                };
            }
            lm.removeUpdates(konumDinleyici);
            if (gps) lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 1, konumDinleyici);
            if (ag) lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2000, 5, konumDinleyici);
            Location son = gps ? lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) : null;
            if (son == null && ag) son = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            if (son != null) konumGonder(son);
        } catch (SecurityException e) {
            jsCagir("window.ugcoKonumHata && window.ugcoKonumHata('izin')");
        } catch (Exception e) { }
    }

    private void konumKapat() {
        if (lm != null && konumDinleyici != null) {
            try { lm.removeUpdates(konumDinleyici); } catch (Exception e) { }
        }
    }

    // ---------- Galeri sonucu ----------
    @Override
    protected void onActivityResult(int istek, int sonuc, Intent veri) {
        super.onActivityResult(istek, sonuc, veri);
        if (istek == ISTEK_DOSYA_YUKLE) {
            android.webkit.ValueCallback<Uri[]> cb = yuklemeCb;
            yuklemeCb = null;
            if (cb != null) cb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(sonuc, veri));   // iptalde null
            return;
        }
        if (istek == ISTEK_KONUS) {
            ArrayList<String> l = (sonuc == RESULT_OK && veri != null) ? veri.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS) : null;
            String t = (l != null && l.size() > 0) ? l.get(0) : "";
            jsKonus(t, t.length() == 0 ? "iptal" : "");
            return;
        }
        if (istek == ISTEK_MUZIK && sonuc == RESULT_OK && veri != null && veri.getData() != null) {
            final Uri muzikUri = veri.getData();
            new Thread(new Runnable() {
                public void run() {
                    String ad = null;
                    String gorunen = "";
                    try {
                        Cursor c = getContentResolver().query(muzikUri, null, null, null, null);
                        if (c != null) {
                            try {
                                int k = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                                if (c.moveToFirst() && k >= 0) gorunen = c.getString(k);
                            } finally {
                                c.close();
                            }
                        }
                        String uz = "mp3";
                        String ml = getContentResolver().getType(muzikUri);
                        if (ml != null) {
                            if (ml.contains("ogg")) uz = "ogg";
                            else if (ml.contains("wav")) uz = "wav";
                            else if (ml.contains("mp4") || ml.contains("m4a") || ml.contains("aac")) uz = "m4a";
                        }
                        ad = "muzik" + System.currentTimeMillis() + "." + uz;
                        InputStream giris = getContentResolver().openInputStream(muzikUri);
                        FileOutputStream cikis = new FileOutputStream(new File(muzikKlasor(), ad));
                        byte[] t = new byte[16384];
                        int n;
                        while ((n = giris.read(t)) > 0) cikis.write(t, 0, n);
                        giris.close();
                        cikis.close();
                    } catch (Exception e) {
                        ad = null;
                    }
                    final String sonucAd = ad == null ? "" : ad;
                    final String gor = gorunen;
                    runOnUiThread(new Runnable() {
                        public void run() {
                            jsCagir("window.ugcoMuzikSecildi && window.ugcoMuzikSecildi(" + JSONObject.quote(sonucAd) + "," + JSONObject.quote(gor) + ")");
                        }
                    });
                }
            }).start();
            return;
        }
        if (istek == ISTEK_GALERI && sonuc == RESULT_OK && veri != null && veri.getData() != null) {
            final Uri uri = veri.getData();
            new Thread(new Runnable() {
                public void run() {
                    String ad = null;
                    try {
                        InputStream giris = getContentResolver().openInputStream(uri);
                        ByteArrayOutputStream tampon = new ByteArrayOutputStream();
                        byte[] t = new byte[8192];
                        int n;
                        while ((n = giris.read(t)) > 0) tampon.write(t, 0, n);
                        giris.close();
                        ad = fotoKaydet(tampon.toByteArray(), "galeri" + System.currentTimeMillis());
                    } catch (Exception e) { }
                    final String sonucAd = ad;
                    runOnUiThread(new Runnable() {
                        public void run() {
                            jsCagir("window.ugcoGaleri && window.ugcoGaleri(" + (sonucAd == null ? "''" : "'" + sonucAd + "'") + ")");
                        }
                    });
                }
            }).start();
        }
    }

    @Override
    protected void onPause() {
        if (Build.VERSION.SDK_INT >= 21) CookieManager.getInstance().flush();
        sensorKapat();
        kameraKapat();
        konumKapat();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sensorIstek) sensorAc();
        if (konumIstek) konumBaslatIc(false);
        if (kameraView != null && kameraView.isAvailable()) {
            kameraKur(kameraView.getSurfaceTexture(), kameraView.getWidth(), kameraView.getHeight());
        }
    }

    @Override
    public void onInit(int durum) {
        if (durum == TextToSpeech.SUCCESS) {
            tts.setLanguage(new Locale("tr", "TR"));
            ttsHazir = true;
        }
    }

    private class Kopru {
        @JavascriptInterface
        public void toast(final String mesaj) {
            runOnUiThread(new Runnable() {
                public void run() {
                    Toast.makeText(MainActivity.this, mesaj, Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void vibrate(int ms) {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) v.vibrate((long) ms);
        }

        @JavascriptInterface
        public void speak(String metin) {
            speak(metin, "tr");
        }

        // Bloktan seçilen dile göre sesli okur (dil kısa kodu: tr, en, de, fr, es, it, pt, ru, ar, ja, zh-CN)
        @JavascriptInterface
        public void speak(String metin, String dil) {
            if (!ttsHazir) return;
            Locale loc = ttsDilEslestir(dil);
            if (loc != null) {
                try {
                    int sonuc = tts.setLanguage(loc);
                    if (sonuc == TextToSpeech.LANG_MISSING_DATA || sonuc == TextToSpeech.LANG_NOT_SUPPORTED) {
                        tts.setLanguage(new Locale("tr", "TR"));
                    }
                } catch (Exception e) {
                    tts.setLanguage(new Locale("tr", "TR"));
                }
            }
            tts.speak(metin, TextToSpeech.QUEUE_FLUSH, null, "ugco");
        }

        @JavascriptInterface
        public void kapat() {
            runOnUiThread(new Runnable() {
                public void run() {
                    if (Build.VERSION.SDK_INT >= 21) finishAndRemoveTask(); else finish();
                }
            });
        }

        @JavascriptInterface
        public void linkAc(final String url) {
            runOnUiThread(new Runnable() { public void run() {
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception e) { }
            } });
        }

        @JavascriptInterface
        public void paylas(final String metin) {
            runOnUiThread(new Runnable() { public void run() {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT, metin);
                startActivity(Intent.createChooser(i, "Paylaş"));
            } });
        }

        @JavascriptInterface
        public void panoya(final String metin) {
            runOnUiThread(new Runnable() { public void run() {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("ugco", metin));
            } });
        }

        @JavascriptInterface
        public void ekranAcik(final boolean acik) {
            runOnUiThread(new Runnable() { public void run() { web.setKeepScreenOn(acik); } });
        }

        @JavascriptInterface
        public void kameraEkle(final String id, final boolean on, final double x, final double y, final double w, final double h) {
            runOnUiThread(new Runnable() {
                public void run() {
                    if (kameraView != null) return;
                    kameraOn = on;
                    if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                        kx = x; ky = y; kw = w; kh = h;
                        kameraBekliyor = true;
                        requestPermissions(new String[]{Manifest.permission.CAMERA}, IZIN_KAMERA);
                        return;
                    }
                    kameraGoster(x, y, w, h);
                }
            });
        }

        @JavascriptInterface
        public void kameraGor(final boolean goster) {
            runOnUiThread(new Runnable() {
                public void run() {
                    if (kameraView != null) kameraView.setVisibility(goster ? View.VISIBLE : View.GONE);
                }
            });
        }

        @JavascriptInterface
        public void fotoCek() {
            runOnUiThread(new Runnable() {
                public void run() {
                    if (kamera == null) {
                        Toast.makeText(MainActivity.this, "Kamera açık değil", Toast.LENGTH_SHORT).show();
                        jsCagir("window.ugcoFoto && window.ugcoFoto('')");
                        return;
                    }
                    try {
                        Camera.Parameters p = kamera.getParameters();
                        p.setRotation(fotoDonme());
                        kamera.setParameters(p);
                        kamera.takePicture(null, null, new Camera.PictureCallback() {
                            public void onPictureTaken(final byte[] veri, Camera c) {
                                try { c.startPreview(); } catch (Exception e) { }
                                new Thread(new Runnable() {
                                    public void run() {
                                        final String ad = fotoKaydet(veri, "foto" + System.currentTimeMillis());
                                        runOnUiThread(new Runnable() {
                                            public void run() {
                                                jsCagir("window.ugcoFoto && window.ugcoFoto(" + (ad == null ? "''" : "'" + ad + "'") + ")");
                                            }
                                        });
                                    }
                                }).start();
                            }
                        });
                    } catch (Exception e) {
                        jsCagir("window.ugcoFoto && window.ugcoFoto('')");
                    }
                }
            });
        }

        @JavascriptInterface
        public void galeriAc() {
            runOnUiThread(new Runnable() {
                public void run() {
                    try {
                        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                        i.setType("image/*");
                        i.addCategory(Intent.CATEGORY_OPENABLE);
                        startActivityForResult(Intent.createChooser(i, "Resim seç"), ISTEK_GALERI);
                    } catch (Exception e) { }
                }
            });
        }

        // Kayıtlı fotoğrafı sayfada gösterilebilecek şekilde (data adresi) verir
        @JavascriptInterface
        public String resimOku(String ad) {
            try {
                File f = new File(fotoKlasor(), guvenliAd(ad) + ".jpg");
                if (!f.exists()) return "";
                BitmapFactory.Options sinir = new BitmapFactory.Options();
                sinir.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(f.getAbsolutePath(), sinir);
                int ornek = 1;
                while (Math.max(sinir.outWidth, sinir.outHeight) / ornek > 1280) ornek *= 2;
                BitmapFactory.Options sec = new BitmapFactory.Options();
                sec.inSampleSize = ornek;
                Bitmap bm = BitmapFactory.decodeFile(f.getAbsolutePath(), sec);
                if (bm == null) return "";
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                bm.compress(Bitmap.CompressFormat.JPEG, 80, bos);
                return "data:image/jpeg;base64," + Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP);
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public boolean fotoVar(String ad) {
            return new File(fotoKlasor(), guvenliAd(ad) + ".jpg").exists();
        }

        @JavascriptInterface
        public void fotoSil(String ad) {
            new File(fotoKlasor(), guvenliAd(ad) + ".jpg").delete();
        }

        // Tuval (boyama) çizimini doğrudan base64 veriden fotoğraf olarak kaydeder (foto/galeri akışını kullanmadan)
        @JavascriptInterface
        public String fotoYaz(String ad, String base64) {
            try {
                String veri = base64 != null && base64.contains(",") ? base64.split(",", 2)[1] : base64;
                if (veri == null || veri.length() == 0) return "";
                byte[] ham = Base64.decode(veri, Base64.DEFAULT);
                Bitmap bm = BitmapFactory.decodeByteArray(ham, 0, ham.length);
                if (bm == null) return "";
                int enb = Math.max(bm.getWidth(), bm.getHeight());
                if (enb > 1600) {
                    float k = 1600f / enb;
                    bm = Bitmap.createScaledBitmap(bm, Math.round(bm.getWidth() * k), Math.round(bm.getHeight() * k), true);
                }
                String guvenli = guvenliAd(ad);
                if (guvenli.length() == 0) return "";
                FileOutputStream cikis = new FileOutputStream(new File(fotoKlasor(), guvenli + ".jpg"));
                bm.compress(Bitmap.CompressFormat.JPEG, 90, cikis);
                cikis.close();
                return guvenli;
            } catch (Exception e) {
                return "";
            }
        }

        // Uygulamaya paketlenmiş bir varlık (assets) dosyasını base64 veri adresi olarak okur.
        // <canvas>'a çizerken (Tuval) ya da yerel resim katmanına (ustResimEkle) verirken
        // "img/..." gibi göreli yollar yerine bunu kullanmak, tuvalin kirlenmesini (taint) önler.
        @JavascriptInterface
        public String assetOku(String yol) {
            try {
                if (yol == null || yol.length() == 0) return "";
                InputStream giris = getAssets().open(yol);
                ByteArrayOutputStream tampon = new ByteArrayOutputStream();
                byte[] t = new byte[8192];
                int n;
                while ((n = giris.read(t)) > 0) tampon.write(t, 0, n);
                giris.close();
                String uzanti = yol.toLowerCase(Locale.US);
                String mime = uzanti.endsWith(".png") ? "image/png" : (uzanti.endsWith(".webp") ? "image/webp" : "image/jpeg");
                return "data:" + mime + ";base64," + Base64.encodeToString(tampon.toByteArray(), Base64.NO_WRAP);
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public void galeriyeKaydet(final String ad) {
            new Thread(new Runnable() {
                public void run() {
                    boolean ok = false;
                    try {
                        File f = new File(fotoKlasor(), guvenliAd(ad) + ".jpg");
                        if (f.exists()) {
                            if (Build.VERSION.SDK_INT >= 29) {
                                ContentValues v = new ContentValues();
                                v.put(MediaStore.Images.Media.DISPLAY_NAME, "UGCO_" + guvenliAd(ad) + ".jpg");
                                v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                                v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/UGCO");
                                v.put(MediaStore.Images.Media.IS_PENDING, 1);
                                Uri u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                                OutputStream os = getContentResolver().openOutputStream(u);
                                FileInputStream fi = new FileInputStream(f);
                                byte[] t = new byte[8192];
                                int n;
                                while ((n = fi.read(t)) > 0) os.write(t, 0, n);
                                fi.close();
                                os.close();
                                v.clear();
                                v.put(MediaStore.Images.Media.IS_PENDING, 0);
                                getContentResolver().update(u, v, null, null);
                                ok = true;
                            } else {
                                ok = MediaStore.Images.Media.insertImage(getContentResolver(), f.getAbsolutePath(), "UGCO_" + guvenliAd(ad), "") != null;
                            }
                        }
                    } catch (Exception e) { }
                    final boolean sonuc = ok;
                    runOnUiThread(new Runnable() {
                        public void run() {
                            Toast.makeText(MainActivity.this, sonuc ? "Galeriye kaydedildi" : "Galeriye kaydedilemedi", Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }).start();
        }

        @JavascriptInterface
        public void konusBaslat(final String dil) {
            runOnUiThread(new Runnable() {
                public void run() {
                    konusDil = dil;
                    if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        konusBekliyor = true;
                        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, IZIN_MIKROFON);
                        return;
                    }
                    konusBaslatIc();
                }
            });
        }

        @JavascriptInterface
        public void konusDur() {
            runOnUiThread(new Runnable() {
                public void run() {
                    if (konusan != null) konusan.cancel();
                }
            });
        }

        @JavascriptInterface
        public void muzikCal(final String tur, final String deger) {
            runOnUiThread(new Runnable() { public void run() { muzCal(tur, deger); } });
        }

        @JavascriptInterface
        public void muzikDuraklat() {
            runOnUiThread(new Runnable() { public void run() {
                try { if (muz != null && muzHazir && muz.isPlaying()) muz.pause(); } catch (Exception e) { }
            } });
        }

        @JavascriptInterface
        public void muzikDevam() {
            runOnUiThread(new Runnable() { public void run() {
                try { if (muz != null && muzHazir && !muz.isPlaying()) muz.start(); } catch (Exception e) { }
            } });
        }

        @JavascriptInterface
        public void muzikDur() {
            runOnUiThread(new Runnable() { public void run() { muzKapat(); } });
        }

        @JavascriptInterface
        public void muzikSeviye(final int yuzde) {
            runOnUiThread(new Runnable() { public void run() {
                muzSes = Math.max(0, Math.min(100, yuzde)) / 100f;
                try { if (muz != null) muz.setVolume(muzSes, muzSes); } catch (Exception e) { }
            } });
        }

        @JavascriptInterface
        public void muzikGit(final int saniye) {
            runOnUiThread(new Runnable() { public void run() {
                try { if (muz != null && muzHazir) muz.seekTo(Math.max(0, saniye) * 1000); } catch (Exception e) { }
            } });
        }

        @JavascriptInterface
        public void muzikDongu(final boolean dongu) {
            runOnUiThread(new Runnable() { public void run() {
                muzDongu = dongu;
                try { if (muz != null) muz.setLooping(dongu); } catch (Exception e) { }
            } });
        }

        @JavascriptInterface
        public int muzikKonum() {
            try { return (muz != null && muzHazir) ? muz.getCurrentPosition() / 1000 : 0; } catch (Exception e) { return 0; }
        }

        @JavascriptInterface
        public int muzikSure() {
            try { return (muz != null && muzHazir) ? muz.getDuration() / 1000 : 0; } catch (Exception e) { return 0; }
        }

        @JavascriptInterface
        public boolean muzikCaliyor() {
            try { return muz != null && muzHazir && muz.isPlaying(); } catch (Exception e) { return false; }
        }

        @JavascriptInterface
        public boolean muzikVar(String ad) {
            return new File(muzikKlasor(), muzikAdi(ad)).exists();
        }

        @JavascriptInterface
        public void muzikSec() {
            runOnUiThread(new Runnable() { public void run() {
                try {
                    Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                    i.setType("audio/*");
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    startActivityForResult(Intent.createChooser(i, "Müzik seç"), ISTEK_MUZIK);
                } catch (Exception e) { }
            } });
        }

        @JavascriptInterface
        public void konumBaslat() {
            runOnUiThread(new Runnable() {
                public void run() {
                    if (Build.VERSION.SDK_INT >= 23
                            && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                            && checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                        konumBekliyor = true;
                        requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, IZIN_KONUM);
                        return;
                    }
                    konumBaslatIc(true);
                }
            });
        }

        @JavascriptInterface
        public void konumDur() {
            runOnUiThread(new Runnable() {
                public void run() {
                    konumIstek = false;
                    konumKapat();
                }
            });
        }

        @JavascriptInterface
        public boolean konumAcikMi() {
            try {
                LocationManager m = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
                return m != null && (m.isProviderEnabled(LocationManager.GPS_PROVIDER) || m.isProviderEnabled(LocationManager.NETWORK_PROVIDER));
            } catch (Exception e) {
                return false;
            }
        }

        @JavascriptInterface
        public void konumAyarAc() {
            runOnUiThread(new Runnable() {
                public void run() {
                    try { startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)); } catch (Exception e) { }
                }
            });
        }

        // Sayfadaki uyarı/popup kutuları yerel katmanların (kamera, web) arkasında kalmasın diye
        @JavascriptInterface
        public void katmanGizle(final boolean gizle) {
            runOnUiThread(new Runnable() {
                public void run() {
                    if (gizle) {
                        ArrayList<View> adaylar = new ArrayList<View>(webler.values());
                        adaylar.addAll(ustler.values());
                        if (kameraView != null) adaylar.add(kameraView);
                        for (View v : adaylar) {
                            if (v.getVisibility() == View.VISIBLE) {
                                v.setVisibility(View.INVISIBLE);
                                gizlenen.add(v);
                            }
                        }
                    } else {
                        for (View v : gizlenen) v.setVisibility(View.VISIBLE);
                        gizlenen.clear();
                    }
                }
            });
        }

        @JavascriptInterface
        public void sensorBaslat() {
            runOnUiThread(new Runnable() { public void run() {
                if (!sensorIstek) { sensorIstek = true; sensorAc(); }
            } });
        }

        @JavascriptInterface
        public double egim(String eksen) {
            return "x".equals(eksen) ? ax : ("y".equals(eksen) ? ay : az);
        }

        @JavascriptInterface
        public void geriKilit(boolean kilit) {
            geriKilitli = kilit;
        }

        // Resim öğesini Web/Kamera katmanının üstünde native ImageView olarak gösterir
        @JavascriptInterface
        public void ustResimEkle(final String id, final double x, final double y, final double w, final double h, final String src, final String fit) {
            runOnUiThread(new Runnable() {
                public void run() {
                    ImageView iv = ustler.get(id);
                    if (iv == null) {
                        iv = new ImageView(MainActivity.this);
                        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                        ustler.put(id, iv);
                        root.addView(iv);
                    }
                    int rw = root.getWidth();
                    int rh = root.getHeight();
                    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams((int) (w * rw), (int) (h * rh));
                    lp.leftMargin = (int) (x * rw);
                    lp.topMargin  = (int) (y * rh);
                    iv.setLayoutParams(lp);
                    if ("cover".equals(fit))       iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    else if ("fill".equals(fit))   iv.setScaleType(ImageView.ScaleType.FIT_XY);
                    else                           iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    if (src != null && src.startsWith("data:image")) {
                        try {
                            String b64 = src.contains(",") ? src.split(",", 2)[1] : src;
                            byte[] bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT);
                            iv.setImageBitmap(android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length));
                        } catch (Exception ignored) {}
                    } else if (src != null && src.length() > 0) {
                        iv.setImageURI(android.net.Uri.parse(src));
                    }
                    // Tıklamayı WebView'e ilet (dokunma saydam geçsin)
                    iv.setOnTouchListener(new android.view.View.OnTouchListener() {
                        public boolean onTouch(android.view.View v2, android.view.MotionEvent ev) {
                            web.dispatchTouchEvent(ev);
                            return false;
                        }
                    });
                }
            });
        }

        // Resim öğesinin kaynağını günceller (resminde göster bloğu kullanıldığında)
        @JavascriptInterface
        public void ustResimKaynak(final String id, final String src) {
            runOnUiThread(new Runnable() {
                public void run() {
                    ImageView iv = ustler.get(id);
                    if (iv == null) return;
                    if (src == null || src.isEmpty()) { iv.setImageDrawable(null); return; }
                    if (src.startsWith("data:image")) {
                        try {
                            String b64 = src.contains(",") ? src.split(",", 2)[1] : src;
                            byte[] bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT);
                            iv.setImageBitmap(android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length));
                        } catch (Exception ignored) {}
                    } else {
                        // assets veya dosya yolu
                        try {
                            java.io.File f = new java.io.File(getFilesDir(), "foto/" + src);
                            if (f.exists()) {
                                iv.setImageBitmap(android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath()));
                                return;
                            }
                        } catch (Exception ignored) {}
                        iv.setImageURI(android.net.Uri.parse(src));
                    }
                }
            });
        }

        // Resim öğesi yerel katmanının görünürlüğünü değiştirir (görünür/gizli yap bloğu)
        @JavascriptInterface
        public void ustResimGor(final String id, final boolean goster) {
            runOnUiThread(new Runnable() {
                public void run() {
                    ImageView iv = ustler.get(id);
                    if (iv != null) iv.setVisibility(goster ? View.VISIBLE : View.GONE);
                }
            });
        }

        // Web görüntüleyiciyi ekrandaki yerine koyar (konum ve boyut, ekranın oranı olarak gelir: 0..1)
        @JavascriptInterface
        public void webEkle(final String id, final String url, final double x, final double y, final double w, final double h) {
            runOnUiThread(new Runnable() {
                public void run() {
                    WebView v = webler.get(id);
                    if (v == null) {
                        v = new WebView(MainActivity.this);
                        webAyarla(v, id);
                        webler.put(id, v);
                        root.addView(v);
                    }
                    int rw = root.getWidth();
                    int rh = root.getHeight();
                    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams((int) (w * rw), (int) (h * rh));
                    lp.leftMargin = (int) (x * rw);
                    lp.topMargin = (int) (y * rh);
                    v.setLayoutParams(lp);
                    if (url != null && url.length() > 0) v.loadUrl(url);
                }
            });
        }

        @JavascriptInterface
        public void webGit(final String id, final String url) {
            runOnUiThread(new Runnable() {
                public void run() {
                    WebView v = webler.get(id);
                    if (v != null && url != null) v.loadUrl(url);
                }
            });
        }

        @JavascriptInterface
        public void webGor(final String id, final boolean goster) {
            runOnUiThread(new Runnable() {
                public void run() {
                    WebView v = webler.get(id);
                    if (v != null) v.setVisibility(goster ? View.VISIBLE : View.GONE);
                }
            });
        }

        // Web görüntüleyicide açık sayfayı yeniden yükler (tarayıcıdaki yenile düğmesi gibi)
        @JavascriptInterface
        public void webYenile(final String id) {
            runOnUiThread(new Runnable() {
                public void run() {
                    WebView v = webler.get(id);
                    if (v != null) v.reload();
                }
            });
        }

        // Web görüntüleyicide tarama verilerini temizler. tip: gecmis | onbellek | cerez | hepsi
        // Not: önbellek ve çerezler uygulamadaki TÜM web görüntüleyicileri etkiler. localStorage'a (uygulamanın
        // kendi "Kaydet" blokları) bilerek dokunulmaz; WebStorage.deleteAllData() onları da silerdi.
        @JavascriptInterface
        public void webTemizle(final String id, final String tip) {
            runOnUiThread(new Runnable() {
                public void run() {
                    boolean hepsi = "hepsi".equals(tip);
                    WebView v = webler.get(id);
                    if ((hepsi || "gecmis".equals(tip)) && v != null) v.clearHistory();
                    if (hepsi || "onbellek".equals(tip)) (v != null ? v : web).clearCache(true);
                    if (hepsi || "cerez".equals(tip)) {
                        CookieManager cm = CookieManager.getInstance();
                        if (Build.VERSION.SDK_INT >= 21) {
                            cm.removeAllCookies(null);
                            cm.flush();
                        } else {
                            cm.removeAllCookie();
                        }
                    }
                }
            });
        }

        // Web görüntüleyicide açık sayfanın HTML kodunu/yazısını/adresini/başlığını okuyup
        // window.ugcoWebKod(id, durum, değer) ile JS tarafına bildirir (durum: 0=henüz yok,1=tamam,2=hata)
        @JavascriptInterface
        public void webOku(final String id, final String tip) {
            runOnUiThread(new Runnable() {
                public void run() {
                    final WebView v = webler.get(id);
                    if (v == null) {
                        jsCagir("window.ugcoWebKod&&window.ugcoWebKod(" + JSONObject.quote(id) + ",2,'')");
                        return;
                    }
                    if ("adres".equals(tip)) {
                        String u = v.getUrl();
                        jsCagir("window.ugcoWebKod&&window.ugcoWebKod(" + JSONObject.quote(id) + ",1," + JSONObject.quote(u == null ? "" : u) + ")");
                        return;
                    }
                    if ("baslik".equals(tip)) {
                        String t = v.getTitle();
                        jsCagir("window.ugcoWebKod&&window.ugcoWebKod(" + JSONObject.quote(id) + ",1," + JSONObject.quote(t == null ? "" : t) + ")");
                        return;
                    }
                    String js = "yazi".equals(tip) ? "document.body.innerText" : "document.documentElement.outerHTML";
                    v.evaluateJavascript(js, new android.webkit.ValueCallback<String>() {
                        @Override
                        public void onReceiveValue(String deger) {
                            // evaluateJavascript sonucu JSON dizge olarak (tırnaklı) gelir; JS tarafı zaten JSON.parse ile çözecek
                            String d = deger == null ? "null" : deger;
                            jsCagir("window.ugcoWebKod&&window.ugcoWebKod(" + JSONObject.quote(id) + ",1,JSON.parse(" + JSONObject.quote(d) + "))");
                        }
                    });
                }
            });
        }
    }

    @Override
    public void onBackPressed() {
        if (!popuplar.isEmpty()) {
            WebView p = popuplar.get(popuplar.size() - 1);
            if (p.canGoBack()) p.goBack(); else popupKapat(p);
            return;
        }
        for (WebView v : webler.values()) {
            if (v.getVisibility() == View.VISIBLE && v.canGoBack()) {
                v.goBack();
                return;
            }
        }
        if (geriKilitli) {
            web.evaluateJavascript("window.ugcoGeri && window.ugcoGeri()", null);
            return;
        }
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (yuklemeCb != null) {
            yuklemeCb.onReceiveValue(null);
            yuklemeCb = null;
        }
        if (webMedyaBekleyen != null) {
            webMedyaRed(webMedyaBekleyen);
            webMedyaBekleyen = null;
        }
        if (webKonumCb != null) {
            webKonumYanit(webKonumCb, webKonumSite, false);
            webKonumCb = null;
        }
        muzKapat();
        konumKapat();
        kameraKapat();
        if (konusan != null) konusan.destroy();
        for (WebView p : popuplar) p.destroy();
        popuplar.clear();
        for (WebView v : webler.values()) v.destroy();
        webler.clear();
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }
}
