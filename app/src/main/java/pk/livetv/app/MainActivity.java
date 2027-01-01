package pk.livetv.app;

import android.app.Activity;
import android.app.UiModeManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.DisplayCutout;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Thin TV shell: shows assets/index.html, forwards the remote, finds each channel's live video. */
public class MainActivity extends Activity {
    // The address YouTube's player sees as the page that embeds it.
    private static final String ORIGIN = "https://pk.livetv.app/";
    private static final String UA =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36";
    private static final Pattern CANONICAL = Pattern.compile(
            "<link rel=\"canonical\" href=\"https://www\\.youtube\\.com/watch\\?v=([\\w-]{11})\"");
    private static final Pattern CHANNEL = Pattern.compile(
            "<link rel=\"canonical\" href=\"https://www\\.youtube\\.com/channel/(UC[\\w-]{22})\"");
    private static final Pattern CHANNEL_ID = Pattern.compile("\"externalId\":\"(UC[\\w-]{22})\"");
    // Run in the broadcaster's own live page: start its player, then let the picture fill the screen.
    private static final String FILL =
            "(function(){var v=document.querySelector('video');if(!v)return 'wait';"
            + "if(v.paused){var p=v.play();if(p&&p.catch)p.catch(function(){});}"
            + "if(v.readyState<3||!(v.currentTime>0))return 'wait';"
            + "v.muted=false;v.volume=1;"
            + "for(var e=v;e&&e!==document.body;e=e.parentElement){var q=e.parentElement;"
            + "for(var i=0;q&&i<q.children.length;i++)if(q.children[i]!==e)q.children[i].style.visibility='hidden';"
            + "if(e!==v)e.style.cssText+=';transform:none!important;overflow:visible!important;contain:none!important';}"
            + "v.style.cssText+=';position:fixed!important;top:0!important;left:0!important;width:100vw!important;"
            + "height:100vh!important;z-index:2147483647!important;background:#000!important;object-fit:contain!important';"
            + "return 'play';})()";
    private static final Pattern DETAILS = Pattern.compile(
            "\"videoDetails\":\\{\"videoId\":\"([\\w-]{11})\"");

    private final ExecutorService io = Executors.newCachedThreadPool();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private FrameLayout root;
    private WebView web, site;
    private boolean okDown, okLong;
    private volatile boolean tv;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        UiModeManager modes = (UiModeManager) getSystemService(UI_MODE_SERVICE);
        tv = (modes != null && modes.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION)
                || getPackageManager().hasSystemFeature("android.software.leanback")
                || !getPackageManager().hasSystemFeature("android.hardware.touchscreen");
        try {
            web = new WebView(this);
        } catch (RuntimeException e) {
            Toast.makeText(this, "Install or update \"Android System WebView\" from the Play Store, then reopen this app.",
                    Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        web.setBackgroundColor(Color.TRANSPARENT); // a broadcaster page can play underneath
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return r.isForMainFrame(); // never leave the app's own page
            }
        });
        web.addJavascriptInterface(new Bridge(), "Android");
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.addView(web);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            // keep clear of the status bar, navigation bar and camera cut-out
            int l = in.getSystemWindowInsetLeft(), t = in.getSystemWindowInsetTop();
            int r = in.getSystemWindowInsetRight(), b = in.getSystemWindowInsetBottom();
            if (Build.VERSION.SDK_INT >= 28 && in.getDisplayCutout() != null) {
                DisplayCutout c = in.getDisplayCutout();
                l = Math.max(l, c.getSafeInsetLeft());
                t = Math.max(t, c.getSafeInsetTop());
                r = Math.max(r, c.getSafeInsetRight());
                b = Math.max(b, c.getSafeInsetBottom());
            }
            v.setPadding(l, t, r, b);
            return in;
        });
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot) root.post(this::placeSite);
        });
        setContentView(root);
        showBars();
        try {
            String html = new String(readAll(getAssets().open("index.html")), "UTF-8");
            String channels = new String(readAll(getAssets().open("channels.js")), "UTF-8");
            html = html.replace("<script src=\"channels.js\"></script>", "<script>" + channels + "</script>");
            web.loadDataWithBaseURL(ORIGIN, html, "text/html", "UTF-8", null);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Full picture on a TV and on a phone held sideways; normal phone bars when upright. */
    private void showBars() {
        boolean wide = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        root.setSystemUiVisibility(tv || wide
                ? View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                : View.SYSTEM_UI_FLAG_VISIBLE);
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (root != null) showBars();
    }

    /** On an upright phone a broadcaster's page sits in the video area at the top. */
    private void placeSite() {
        if (site == null) return;
        int w = root.getWidth() - root.getPaddingLeft() - root.getPaddingRight();
        int h = root.getHeight() - root.getPaddingTop() - root.getPaddingBottom();
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                !tv && h > w ? w * 9 / 16 : FrameLayout.LayoutParams.MATCH_PARENT);
        site.setLayoutParams(p);
    }

    private void js(String code) {
        if (web != null) web.evaluateJavascript(code, null);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (web == null) return super.dispatchKeyEvent(e);
        int c = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;

        if (c == KeyEvent.KEYCODE_BACK) {
            if (!down) {
                web.evaluateJavascript("onBack()", r -> { if (!"true".equals(r)) finish(); });
            }
            return true;
        }
        if (c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER
                || c == KeyEvent.KEYCODE_NUMPAD_ENTER || c == KeyEvent.KEYCODE_BUTTON_A) {
            if (down && e.getRepeatCount() == 0) {
                okDown = true;
                okLong = false;
            } else if (down && okDown && !okLong) {
                okLong = true; // held
                js("key('fav')");
            } else if (!down) {
                if (okDown && !okLong) js("key('ok')");
                okDown = false;
            }
            return true;
        }
        String k = null;
        if (c >= KeyEvent.KEYCODE_0 && c <= KeyEvent.KEYCODE_9) k = "" + (c - KeyEvent.KEYCODE_0);
        else if (c >= KeyEvent.KEYCODE_NUMPAD_0 && c <= KeyEvent.KEYCODE_NUMPAD_9) k = "" + (c - KeyEvent.KEYCODE_NUMPAD_0);
        else if (c == KeyEvent.KEYCODE_DPAD_UP) k = "up";
        else if (c == KeyEvent.KEYCODE_DPAD_DOWN) k = "down";
        else if (c == KeyEvent.KEYCODE_DPAD_LEFT) k = "left";
        else if (c == KeyEvent.KEYCODE_DPAD_RIGHT) k = "right";
        else if (c == KeyEvent.KEYCODE_CHANNEL_UP) k = "chup";
        else if (c == KeyEvent.KEYCODE_CHANNEL_DOWN) k = "chdown";
        else if (c == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || c == KeyEvent.KEYCODE_MEDIA_PLAY
                || c == KeyEvent.KEYCODE_MEDIA_PAUSE) k = "pp";
        if (k == null) return super.dispatchKeyEvent(e);
        if (down) js("key('" + k + "')");
        return true;
    }

    @Override
    protected void onPause() {
        js("onAppPause()");
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        js("window.onAppResume && onAppResume()");
    }

    @Override
    protected void onDestroy() {
        io.shutdownNow();
        closeSite();
        if (web != null) {
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    private static byte[] readAll(InputStream in) throws IOException {
        try (InputStream s = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = s.read(b)) > 0; ) out.write(b, 0, n);
            return out.toByteArray();
        }
    }

    /** Plays a broadcaster's own live page under the app's page. */
    private void openSite(String url, int token) {
        closeSite();
        final WebView v = new WebView(this);
        final String host = Uri.parse(url).getHost();
        site = v;
        v.setBackgroundColor(Color.BLACK);
        v.getSettings().setJavaScriptEnabled(true);
        v.getSettings().setDomStorageEnabled(true);
        v.getSettings().setMediaPlaybackRequiresUserGesture(false);
        v.setWebChromeClient(new WebChromeClient());
        v.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest r) {
                String h = r.getUrl().getHost();
                return r.isForMainFrame() && (h == null || !(h.equals(host) || h.endsWith("." + host)));
            }
        });
        root.addView(v, 0);
        placeSite();
        v.loadUrl(url);
        pollSite(v, token, 20);
    }

    private void pollSite(WebView v, int token, int left) {
        ui.postDelayed(() -> {
            if (site != v) return;
            v.evaluateJavascript(FILL, r -> {
                if (site != v) return;
                if ("\"play\"".equals(r)) js("onSite(" + token + ",true)");
                else if (left <= 0) js("onSite(" + token + ",false)");
                else pollSite(v, token, left - 1);
            });
        }, 1000);
    }

    private void closeSite() {
        if (site == null) return;
        WebView v = site;
        site = null;
        root.removeView(v);
        v.destroy();
    }

    private static String fetch(String path) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL("https://www.youtube.com/" + path).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(15000);
        c.setRequestProperty("User-Agent", UA);
        c.setRequestProperty("Accept-Language", "en");
        try {
            return new String(readAll(c.getInputStream()), "UTF-8");
        } finally {
            c.disconnect();
        }
    }

    /** The JSON that YouTube puts in its pages to describe what they show. */
    private static String pageData(String page) {
        int a = page.indexOf("ytInitialData = {");
        int b = a < 0 ? -1 : page.indexOf(";</script>", a);
        return b < 0 ? "" : page.substring(a + "ytInitialData = ".length(), b);
    }

    private static String channelPath(String handle) {
        return handle.matches("UC[\\w-]{22}") ? "channel/" + handle : "@" + handle;
    }

    private static String first(String page, Pattern... patterns) {
        for (Pattern p : patterns) {
            Matcher m = p.matcher(page);
            if (m.find()) return m.group(1);
        }
        return "";
    }

    /** Asks YouTube which video a channel is broadcasting now. Empty if it is not live. */
    private static String findLive(String handle) throws IOException {
        String page = fetch(channelPath(handle) + "/live");
        // a scheduled or abandoned stream has a page too, but is not on air
        if (page.contains("\"isLiveNow\":false") && !page.contains("\"isLiveNow\":true")) return "";
        String id = first(page, CANONICAL, DETAILS);
        // YouTube is asking this internet connection to sign in: that is not the same as being off air
        if (id.isEmpty() && page.contains("\"status\":\"LOGIN_REQUIRED\"")) throw new SecurityException();
        return id;
    }

    private boolean launchInstalled(String name) {
        PackageManager pm = getPackageManager();
        for (String cat : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            for (ResolveInfo i : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), 0)) {
                if (!i.loadLabel(pm).toString().toLowerCase(Locale.ROOT).contains(name.toLowerCase(Locale.ROOT))) continue;
                try {
                    startActivity(new Intent(Intent.ACTION_MAIN).addCategory(cat)
                            .setClassName(i.activityInfo.packageName, i.activityInfo.name)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return true;
                } catch (ActivityNotFoundException | SecurityException e) {
                    return false;
                }
            }
        }
        return false;
    }

    private boolean launch(String uri, String pkg) {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
        if (pkg != null) i.setPackage(pkg);
        try {
            startActivity(i);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    /** Called from the page. Inputs are checked because embedded frames can see this object too. */
    private class Bridge {
        @JavascriptInterface
        public void resolve(String handle, boolean episodes, int token) {
            if (handle == null || !handle.matches("[\\w.-]{3,60}")) return;
            io.execute(() -> {
                String id = "", ch = "", list = "", err = "";
                try {
                    if (episodes) {
                        ch = handle.matches("UC[\\w-]{22}") ? handle
                                : first(fetch(channelPath(handle)), CHANNEL, CHANNEL_ID);
                        // UULF... is YouTube's own list of a channel's full-length uploads (no shorts), newest first
                        if (!ch.isEmpty()) list = pageData(fetch("playlist?list=UULF" + ch.substring(2)));
                    } else {
                        id = findLive(handle);
                    }
                } catch (FileNotFoundException e) {
                    id = ""; // the page is gone
                } catch (SecurityException e) {
                    err = "signin";
                } catch (IOException e) {
                    err = "net";
                }
                String code = episodes
                        ? "onList(" + token + ",'" + ch + "'," + JSONObject.quote(list) + ",'" + err + "')"
                        : "onResolved(" + token + ",'" + id + "','','" + err + "')";
                runOnUiThread(() -> js(code));
            });
        }

        @JavascriptInterface
        public void openYouTube(String id, String handle) {
            if (handle == null || !handle.matches("[\\w.-]{3,60}")) return;
            String url = id != null && id.matches("[\\w-]{11}")
                    ? "https://www.youtube.com/watch?v=" + id
                    : "https://www.youtube.com/" + channelPath(handle);
            runOnUiThread(() -> {
                if (!launch(url, "com.google.android.youtube.tv")
                        && !launch(url, "com.google.android.youtube")
                        && !launch(url, null)) {
                    Toast.makeText(MainActivity.this, "The YouTube app is not installed.", Toast.LENGTH_LONG).show();
                }
            });
        }

        @JavascriptInterface
        public void openSite(String url, int token) {
            if (url == null || !url.matches("https://[\\w./-]+")) return;
            runOnUiThread(() -> MainActivity.this.openSite(url, token));
        }

        @JavascriptInterface
        public boolean isTouch() {
            return !tv;
        }

        @JavascriptInterface
        public void fullScreen(boolean on) {
            runOnUiThread(() -> {
                setRequestedOrientation(on ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
                // afterwards follow the phone again
                if (!on) ui.postDelayed(() -> setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_USER), 3000);
            });
        }

        @JavascriptInterface
        public void closeSite() {
            runOnUiThread(() -> MainActivity.this.closeSite());
        }

        @JavascriptInterface
        public void openApp(String name) {
            if (name == null || !name.matches("[\\w ]{2,40}")) return;
            runOnUiThread(() -> {
                if (launchInstalled(name)) return;
                if (!launch("market://search?c=apps&q=" + Uri.encode(name), null)) {
                    Toast.makeText(MainActivity.this, "Search for " + name + " in the Play Store.", Toast.LENGTH_LONG).show();
                }
            });
        }
    }
}
