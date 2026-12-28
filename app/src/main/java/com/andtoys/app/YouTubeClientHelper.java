package com.andtoys.app;

import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java YouTube InnerTube client emulator (ANDROID client)
 * supporting both Video playback and Audio-Only background playback.
 */
public final class YouTubeClientHelper {

    public interface StatusCallback {
        void onStatus(String message);
    }

    private static final String INNERTUBE_URL = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false";
    private static final String ANDROID_UA = "com.google.android.youtube/19.09.37 (Linux; U; Android 14) gzip";
    private static final Pattern ID_PATTERN = Pattern.compile("(?:v=|youtu\\.be/|shorts/|embed/)([A-Za-z0-9_-]{11})");

    private static MediaPlayer activePlayer;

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

    public static void play(final Context context, final String urlOrId, final boolean audioOnly, final StatusCallback cb) {
        final String videoId = extractVideoId(urlOrId);
        if (videoId == null) {
            cb.onStatus("Enter a valid YouTube URL or 11-char Video ID");
            return;
        }
        cb.onStatus("Emulating YouTube ANDROID client for " + videoId + "...");
        final Handler main = new Handler(Looper.getMainLooper());

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String streamUrl = resolveInnerTubeStream(videoId, audioOnly);
                    if (streamUrl == null) {
                        if (!audioOnly) {
                            main.post(new Runnable() {
                                @Override
                                public void run() {
                                    Intent web = new Intent(Intent.ACTION_VIEW,
                                            Uri.parse("https://m.youtube.com/watch?v=" + videoId));
                                    web.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                    context.startActivity(web);
                                    cb.onStatus("Opened video in viewer (fallback)");
                                }
                            });
                        } else {
                            main.post(new Runnable() {
                                @Override
                                public void run() {
                                    cb.onStatus("Could not resolve direct audio stream for this video");
                                }
                            });
                        }
                        return;
                    }

                    final String resolved = streamUrl;
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (audioOnly) {
                                startAudioPlayer(resolved, cb);
                            } else {
                                Intent view = new Intent(Intent.ACTION_VIEW);
                                view.setDataAndType(Uri.parse(resolved), "video/mp4");
                                view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                try {
                                    context.startActivity(view);
                                    cb.onStatus("Playing video stream (ANDROID client)");
                                } catch (Exception e) {
                                    Intent fallback = new Intent(Intent.ACTION_VIEW,
                                            Uri.parse("https://m.youtube.com/watch?v=" + videoId));
                                    fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                    context.startActivity(fallback);
                                    cb.onStatus("Opened video player");
                                }
                            }
                        }
                    });
                } catch (final Exception e) {
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            cb.onStatus("YouTube client error: " + e.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    private static void startAudioPlayer(String streamUrl, final StatusCallback cb) {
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
                    cb.onStatus("Playing YouTube audio stream ♫");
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
}
