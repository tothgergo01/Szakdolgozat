package com.example.gatecam;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

public class LaserWebSocketService extends Service {
    private static final String TAG = "GateCamWS";
    private static final String CHANNEL_ID = "laser_alerts";

    private OkHttpClient client;
    private WebSocket socket;
    private final Handler handler = new Handler();
    private int reconnectMs = 3000;
    private boolean reconnecting = false;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("GateCam figyelés")
                .setContentText("Kapcsolódás a szerverhez…")
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setOngoing(true)
                .build();
        startForeground(1, notification);

        connectWebSocket();
    }

    private void connectWebSocket() {
        try {
            if (client == null) client = new OkHttpClient();

            Request request = new Request.Builder()
                    .url(Config.WS_URL)
                    .build();

            socket = client.newWebSocket(request, new WebSocketListener() {
                @Override
                public void onOpen(WebSocket webSocket, Response response) {
                    Log.i(TAG, "✅ WebSocket OPEN");
                    reconnectMs = 3000;
                    reconnecting = false;
                    updateForegroundText("Kapcsolódva a szerverhez");
                }

                @Override
                public void onMessage(WebSocket webSocket, String text) {
                    Log.i(TAG, "📩 WebSocket MSG: " + text);

                    // --- Rugalmas ellenőrzés ---
                    if (text != null && text.toUpperCase().contains("NEW_IMAGE")) {
                        Log.i(TAG, "📸 Új kép érkezett – értesítés indítása");
                        showNotification("Új kép érkezett", "Nézd meg a GateCam alkalmazásban.");
                    } else {
                        Log.d(TAG, "Ping / egyéb üzenet: " + text);
                    }
                }

                @Override
                public void onClosing(WebSocket webSocket, int code, String reason) {
                    Log.w(TAG, "WebSocket CLOSING: " + reason);
                    webSocket.close(1000, null);
                }

                @Override
                public void onClosed(WebSocket webSocket, int code, String reason) {
                    Log.w(TAG, "WebSocket CLOSED: " + reason);
                    scheduleReconnect();
                }

                @Override
                public void onFailure(WebSocket webSocket, Throwable t, @Nullable Response response) {
                    Log.e(TAG, "WebSocket FAILURE", t);
                    scheduleReconnect();
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "connectWebSocket error", e);
            scheduleReconnect();
        }
    }

    private void scheduleReconnect() {
        if (reconnecting) return;
        reconnecting = true;
        updateForegroundText("Újracsatlakozás a szerverhez…");

        if (reconnectMs < 60000)
            reconnectMs = Math.min(reconnectMs * 2, 60000);

        handler.postDelayed(this::connectWebSocket, reconnectMs);
    }

    private void showNotification(String title, String text) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(title)
                .setContentText(text)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build();
        nm.notify(1002, notification);
    }

    private void updateForegroundText(String text) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        Notification notif = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("GateCam figyelés")
                .setContentText(text)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setOngoing(true)
                .build();
        nm.notify(1, notif);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "GateCam értesítések", NotificationManager.IMPORTANCE_HIGH);
            NotificationManager nm = getSystemService(NotificationManager.class);
            nm.createNotificationChannel(ch);
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        super.onDestroy();
        try { if (socket != null) socket.cancel(); } catch (Exception ignored) {}
        try { if (client != null) client.dispatcher().executorService().shutdown(); } catch (Exception ignored) {}
    }
}
