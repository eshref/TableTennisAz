package az.tabletennis;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class LeagueMediaActivity extends Activity {
    private static final String PLAYER = """
            <!doctype html><html lang="az"><head>
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <meta name="referrer" content="strict-origin-when-cross-origin">
            <style>
              html, body, #player { width:100%; height:100%; margin:0; background:#000 }
              #player { min-height:200px; display:block }
            </style></head><body>
            <div id="player"></div>
            <script>
              let player;
              let playbackCheck;
              function onYouTubeIframeAPIReady() {
                player = new YT.Player('player', {
                  videoId: 'VIDEO_ID',
                  playerVars: { origin: location.origin, playsinline: 1, fs: 0, hl: 'az' },
                  events: {
                    onReady: () => document.title = 'ready',
                    onError: event => document.title = 'error:' + event.data,
                    onStateChange: event => {
                      clearInterval(playbackCheck);
                      if (event.data === YT.PlayerState.PLAYING) {
                        const start = player.getCurrentTime();
                        playbackCheck = setInterval(() => {
                          if (player.getCurrentTime() - start < 1) return;
                          document.title = 'playing';
                          clearInterval(playbackCheck);
                        }, 250);
                      } else {
                        document.title = 'ready';
                      }
                    }
                  }
                });
              }
            </script>
            <script async src="https://www.youtube.com/iframe_api"
                    onerror="document.title = 'error:api'"></script>
            </body></html>
            """;

    private WebView web;
    private TextView status;
    private boolean video;
    private boolean failed;
    private final Runnable loadTimeout = this::showUnavailable;

    static Intent open(Activity context, String season, LeagueMedia media) {
        return new Intent(context, LeagueMediaActivity.class).putExtra("season", season).putExtra("media", media);
    }

    @SuppressWarnings("deprecation")
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        String season = getIntent().getStringExtra("season");
        if (season == null || !(getIntent().getSerializableExtra("media") instanceof LeagueMedia media)) {
            finish();
            return;
        }
        video = media.kind() == LeagueMedia.Kind.VIDEO;
        Presentation.systemBars(this);
        var root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.background));
        int padding = Presentation.dp(this, 16);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(padding + insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    padding + insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });

        root.addView(Presentation.detailToolbar(this, getString(video ? R.string.league_video : R.string.league_channel)));
        root.addView(Presentation.label(this, season, 18));
        if (!video) {
            var address = Presentation.label(this, media.target(), 13);
            address.setMaxLines(2);
            address.setEllipsize(android.text.TextUtils.TruncateAt.END);
            root.addView(address);
        }
        status = Presentation.label(this, getString(R.string.league_media_loading), 16);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(status);
        setContentView(root);
        if ((video && !media.canPlay()) || !((RankingsApplication) getApplication()).isOnline()) {
            showUnavailable();
            return;
        }

        web = new WebView(this);
        web.setId(R.id.league_media_web);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setJavaScriptEnabled(true);
        web.setWebViewClient(new MediaClient());
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        status.postDelayed(loadTimeout, 25_000);
        if (video) {
            web.setWebChromeClient(new WebChromeClient() {
                @Override public void onReceivedTitle(WebView view, String title) {
                    if (title == null || failed) return;
                    if (title.startsWith("error:")) {
                        android.util.Log.w("LeagueMedia", "YouTube playback " + title);
                        showUnavailable();
                    } else if (title.equals("ready") || title.equals("playing")) {
                        mediaReady();
                        if (title.equals("playing")) {
                            status.setText(R.string.league_video_playing);
                            status.setVisibility(View.VISIBLE);
                        }
                    }
                }
            });
            // YouTube requires an HTTPS referrer whose host is the installed application ID.
            String origin = "https://" + getPackageName() + "/";
            web.loadDataWithBaseURL(origin, PLAYER.replace("VIDEO_ID", media.target()), "text/html", "UTF-8", null);
        } else {
            web.loadUrl(media.target());
        }
    }

    private final class MediaClient extends WebViewClient {
        @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            return ((RankingsApplication) getApplication()).localLeagueMediaResource(request.getUrl());
        }

        @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            return request.isForMainFrame() && (video || !"https".equals(request.getUrl().getScheme()));
        }

        @Override public void onPageFinished(WebView view, String url) {
            if (!video && !failed) mediaReady();
        }

        @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            if (request.isForMainFrame()) showUnavailable();
        }

        @Override public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse error) {
            if (request.isForMainFrame()) showUnavailable();
        }

        @Override public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
            destroyWebView();
            showUnavailable();
            return true;
        }
    }

    private void mediaReady() {
        status.removeCallbacks(loadTimeout);
        status.setVisibility(View.GONE);
    }

    private void showUnavailable() {
        failed = true;
        status.removeCallbacks(loadTimeout);
        status.setText(video ? R.string.league_video_unavailable : R.string.league_channel_unavailable);
        status.setVisibility(View.VISIBLE);
        if (web != null) {
            web.setVisibility(View.GONE);
            web.stopLoading();
        }
    }

    private void destroyWebView() {
        if (web == null) return;
        ((LinearLayout) web.getParent()).removeView(web);
        web.destroy();
        web = null;
    }

    @Override protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override protected void onPause() {
        if (web != null) {
            if (video) web.evaluateJavascript("""
                    if (typeof player !== 'undefined' && player && typeof player.pauseVideo === 'function') player.pauseVideo();
                    """, null);
            web.onPause();
        }
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (status != null) status.removeCallbacks(loadTimeout);
        destroyWebView();
        super.onDestroy();
    }
}
