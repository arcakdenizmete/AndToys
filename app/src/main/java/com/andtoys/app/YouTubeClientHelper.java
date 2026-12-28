package com.andtoys.app;

import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import com.yausername.youtubedl_android.YoutubeDL;
import com.yausername.youtubedl_android.YoutubeDLRequest;
import com.yausername.youtubedl_android.mapper.VideoInfo;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java YouTube player powered by embedded yt-dlp (youtubedl-android)
 * with ANDROID InnerTube client emulation and fallback.
 * Supports YouTube URLs, Video IDs, and direct search queries (ytsearch1:).
 */
public final class YouTubeClientHelper {

    public interface StatusCallback {
        void onStatus(String message);
    }

    public static final class YtItem {
        public final String id;
        public final String title;
        public final String channel;
        public final String duration;

        public YtItem(String id, String title, String channel, String duration) {
            this.id = id;
            this.title = title;
            this.channel = channel;
            this.duration = duration;
        }
    }

    public interface ListCallback {
        void onResult(List<YtItem> items, String statusMsg);
    }

    private static final String INNERTUBE_URL = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false";
    private static final String INNERTUBE_SEARCH = "https://www.youtube.com/youtubei/v1/search?prettyPrint=false";
    private static final String INNERTUBE_BROWSE = "https://www.youtube.com/youtubei/v1/browse?prettyPrint=false";
    private static final String INNERTUBE_NEXT = "https://www.youtube.com/youtubei/v1/next?prettyPrint=false";
    private static final String WEB_UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36";
    private static final String ANDROID_UA = "com.google.android.youtube/19.09.37 (Linux; U; Android 14) gzip";
    private static final Pattern ID_PATTERN = Pattern.compile("(?:v=|youtu\\.be/|shorts/|embed/)([A-Za-z0-9_-]{11})");

    private static MediaPlayer activePlayer;
    private static boolean ytDlpInitialized = false;

    private YouTubeClientHelper() {
    }

    public static String extractVideoId(String input) {
        if (input == null) return null;
        String trimmed = input.trim();
        if (trimmed.matches("^[A-Za-z0-9_-]{11}$")) {
            return trimmed;
        }
        Matcher m = ID_PATTERN.matcher(trimmed);
        return m.find() ? m.group(1) : null;
    }

    public static void stopAudio(StatusCallback cb) {
        if (activePlayer != null) {
            try {
                activePlayer.stop();
                activePlayer.release();
            } catch (Exception ignored) {
            }
            activePlayer = null;
            if (cb != null) cb.onStatus("YouTube audio playback stopped");
        } else if (cb != null) {
            cb.onStatus("No active audio stream");
        }
    }

    private static synchronized void ensureYtDlp(Context context) {
        if (ytDlpInitialized) return;
        try {
            YoutubeDL.getInstance().init(context.getApplicationContext());
            ytDlpInitialized = true;
        } catch (Exception ignored) {
        }
    }

    public static void play(final Context context, final String queryOrUrl, final boolean audioOnly, final StatusCallback cb) {
        final String trimmed = queryOrUrl == null ? "" : queryOrUrl.trim();
        if (trimmed.isEmpty()) {
            cb.onStatus("Enter a YouTube URL, Video ID, or song/video name");
            return;
        }
        cb.onStatus("yt-dlp resolving " + (audioOnly ? "music ♫" : "video ▶") + "...");
        final Handler main = new Handler(Looper.getMainLooper());

        new Thread(new Runnable() {
            @Override
            public void run() {
                String resolvedUrl = null;
                String title = trimmed;

                /* 1. Primary path: Real embedded yt-dlp (youtubedl-android) */
                try {
                    ensureYtDlp(context);
                    if (ytDlpInitialized) {
                        String target;
                        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                            target = trimmed;
                        } else if (trimmed.matches("^[A-Za-z0-9_-]{11}$")) {
                            target = "https://www.youtube.com/watch?v=" + trimmed;
                        } else {
                            target = "ytsearch1:" + trimmed;
                        }
                        YoutubeDLRequest req = new YoutubeDLRequest(target);
                        req.addOption("--no-playlist");
                        req.addOption("--extractor-args", "youtube:player_client=android");
                        req.addOption("-f", audioOnly
                                ? "bestaudio[ext=m4a]/bestaudio/best"
                                : "best[acodec!=none][vcodec!=none][ext=mp4]/best[acodec!=none][vcodec!=none]/best");
                        VideoInfo info = YoutubeDL.getInstance().getInfo(req);
                        if (info != null && info.getUrl() != null && !info.getUrl().isEmpty()) {
                            resolvedUrl = info.getUrl();
                            if (info.getTitle() != null && !info.getTitle().isEmpty()) {
                                title = info.getTitle();
                            }
                        }
                    }
                } catch (Exception ignored) {
                }

                /* 2. Fallback path: Direct ANDROID InnerTube API */
                if (resolvedUrl == null) {
                    String vid = extractVideoId(trimmed);
                    if (vid != null) {
                        try {
                            resolvedUrl = resolveInnerTubeStream(vid, audioOnly);
                        } catch (Exception ignored) {
                        }
                    }
                }

                final String finalUrl = resolvedUrl;
                final String finalTitle = title;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (finalUrl == null) {
                            cb.onStatus("Could not resolve stream via yt-dlp");
                            return;
                        }
                        if (audioOnly) {
                            startAudioPlayer(finalUrl, finalTitle, cb);
                        } else {
                            Intent player = new Intent(context, VideoPlayerActivity.class);
                            player.putExtra(VideoPlayerActivity.EXTRA_URL, finalUrl);
                            player.putExtra(VideoPlayerActivity.EXTRA_TITLE, finalTitle);
                            player.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            context.startActivity(player);
                            cb.onStatus("Playing video ▶ " + finalTitle);
                        }
                    }
                });
            }
        }).start();
    }

    private static void startAudioPlayer(String streamUrl, final String title, final StatusCallback cb) {
        stopAudio(null);
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build());
            mp.setDataSource(streamUrl);
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer player) {
                    player.start();
                    cb.onStatus("♫ Playing: " + title);
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer player, int what, int extra) {
                    cb.onStatus("Audio playback error (" + what + ")");
                    return true;
                }
            });
            mp.prepareAsync();
            activePlayer = mp;
        } catch (Exception e) {
            cb.onStatus("Audio start failed: " + e.getMessage());
        }
    }

    private static String resolveInnerTubeStream(String videoId, boolean audioOnly) throws Exception {
        JSONObject client = new JSONObject();
        client.put("clientName", "ANDROID");
        client.put("clientVersion", "19.09.37");
        client.put("androidSdkVersion", 34);
        client.put("hl", "en");
        client.put("gl", "US");

        JSONObject contextObj = new JSONObject();
        contextObj.put("client", client);

        JSONObject body = new JSONObject();
        body.put("videoId", videoId);
        body.put("context", contextObj);
        body.put("contentCheckOk", true);
        body.put("racyCheckOk", true);

        HttpURLConnection conn = (HttpURLConnection) new URL(INNERTUBE_URL).openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(8000);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setRequestProperty("User-Agent", ANDROID_UA);
        conn.setRequestProperty("X-YouTube-Client-Name", "3");
        conn.setRequestProperty("X-YouTube-Client-Version", "19.09.37");

        byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(payload);
        }

        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
        }
        conn.disconnect();

        JSONObject resp = new JSONObject(sb.toString());
        JSONObject streamingData = resp.optJSONObject("streamingData");
        if (streamingData == null) return null;

        if (audioOnly) {
            JSONArray adaptive = streamingData.optJSONArray("adaptiveFormats");
            if (adaptive != null) {
                for (int i = 0; i < adaptive.length(); i++) {
                    JSONObject fmt = adaptive.optJSONObject(i);
                    if (fmt == null) continue;
                    String mime = fmt.optString("mimeType", "");
                    String url = fmt.optString("url", "");
                    if (mime.startsWith("audio/mp4") && !url.isEmpty()) {
                        return url;
                    }
                }
            }
        }

        JSONArray formats = streamingData.optJSONArray("formats");
        if (formats != null) {
            for (int i = formats.length() - 1; i >= 0; i--) {
                JSONObject fmt = formats.optJSONObject(i);
                if (fmt == null) continue;
                String url = fmt.optString("url", "");
                if (!url.isEmpty()) {
                    return url;
                }
            }
        }
        return null;
    }

    /* ==================== Custom InnerTube Discovery Engine ==================== */

    public static void fetchSearch(final String query, final ListCallback cb) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject body = makeWebContext();
                    body.put("query", query);
                    JSONObject resp = postJson(INNERTUBE_SEARCH, body);
                    final List<YtItem> list = extractVideos(resp, 12);
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            cb.onResult(list, "Found " + list.size() + " video(s) for '" + query + "'");
                        }
                    });
                } catch (final Exception e) {
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            cb.onResult(new ArrayList<YtItem>(), "Search error: " + e.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    public static void fetchHomeFeed(final ListCallback cb) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject body = makeWebContext();
                    body.put("browseId", "FEwhat_to_watch");
                    JSONObject resp = postJson(INNERTUBE_BROWSE, body);
                    List<YtItem> list = extractVideos(resp, 12);
                    if (list.isEmpty()) {
                        JSONObject sb = makeWebContext();
                        sb.put("query", "trending music tech gaming");
                        list = extractVideos(postJson(INNERTUBE_SEARCH, sb), 12);
                    }
                    final List<YtItem> finalList = list;
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            cb.onResult(finalList, "Home Feed loaded (" + finalList.size() + " videos)");
                        }
                    });
                } catch (final Exception e) {
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            cb.onResult(new ArrayList<YtItem>(), "Home Feed error: " + e.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    public static void fetchRecommended(final String videoId, final ListCallback cb) {
        if (videoId == null || videoId.length() != 11) {
            fetchHomeFeed(cb);
            return;
        }
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject body = makeWebContext();
                    body.put("videoId", videoId);
                    JSONObject resp = postJson(INNERTUBE_NEXT, body);
                    final List<YtItem> list = extractVideos(resp, 12);
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            cb.onResult(list, "Loaded " + list.size() + " recommended video(s)");
                        }
                    });
                } catch (final Exception e) {
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            cb.onResult(new ArrayList<YtItem>(), "Recommended error: " + e.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    private static JSONObject makeWebContext() throws Exception {
        JSONObject client = new JSONObject();
        client.put("clientName", "WEB");
        client.put("clientVersion", "2.20250101.00.00");
        client.put("hl", "en");
        client.put("gl", "US");
        JSONObject ctx = new JSONObject();
        ctx.put("client", client);
        JSONObject body = new JSONObject();
        body.put("context", ctx);
        return body;
    }

    private static JSONObject postJson(String endpoint, JSONObject body) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(endpoint).openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(8000);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setRequestProperty("User-Agent", WEB_UA);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
        }
        conn.disconnect();
        return new JSONObject(sb.toString());
    }

    private static List<YtItem> extractVideos(Object node, int maxCount) {
        List<YtItem> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        walkJson(node, out, seen, maxCount);
        return out;
    }

    private static void walkJson(Object node, List<YtItem> out, Set<String> seen, int maxCount) {
        if (node == null || out.size() >= maxCount) return;
        if (node instanceof JSONObject) {
            JSONObject obj = (JSONObject) node;
            JSONObject vr = obj.optJSONObject("videoRenderer");
            if (vr == null) vr = obj.optJSONObject("compactVideoRenderer");
            if (vr != null) {
                String id = vr.optString("videoId", "");
                String title = readText(vr.optJSONObject("title"));
                String chan = readText(vr.optJSONObject("ownerText"));
                if (chan.isEmpty()) chan = readText(vr.optJSONObject("shortBylineText"));
                String dur = readText(vr.optJSONObject("lengthText"));
                if (id.length() == 11 && !title.isEmpty() && seen.add(id)) {
                    out.add(new YtItem(id, title, chan.isEmpty() ? "YouTube" : chan, dur.isEmpty() ? "Video" : dur));
                    if (out.size() >= maxCount) return;
                }
            }
            Iterator<String> it = obj.keys();
            while (it.hasNext() && out.size() < maxCount) {
                walkJson(obj.opt(it.next()), out, seen, maxCount);
            }
        } else if (node instanceof JSONArray) {
            JSONArray arr = (JSONArray) node;
            for (int i = 0; i < arr.length() && out.size() < maxCount; i++) {
                walkJson(arr.opt(i), out, seen, maxCount);
            }
        }
    }

    private static String readText(JSONObject obj) {
        if (obj == null) return "";
        String simple = obj.optString("simpleText", "");
        if (!simple.isEmpty()) return simple;
        JSONArray runs = obj.optJSONArray("runs");
        if (runs != null && runs.length() > 0) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < runs.length(); i++) {
                JSONObject r = runs.optJSONObject(i);
                if (r != null) sb.append(r.optString("text", ""));
            }
            return sb.toString();
        }
        return "";
    }
}
