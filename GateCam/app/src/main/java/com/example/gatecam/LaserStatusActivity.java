package com.example.gatecam;

import androidx.appcompat.app.AppCompatActivity;
import android.os.Bundle;
import android.os.Handler;
import android.widget.TextView;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.json.JSONObject;
import java.io.IOException;

public class LaserStatusActivity extends AppCompatActivity {

    private TextView laserText;
    private OkHttpClient http;
    private Handler handler = new Handler();
    private Runnable pollTask;

    // Az ESP32 szervered címe
    private static final String LASER_URL = "http://188.6.159.131:8080/status";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_laser_status);
        setTitle("Lézer állapot");

        laserText = findViewById(R.id.txtLaserStatus);
        http = new OkHttpClient();

        // Frissítés 1 másodpercenként
        pollTask = new Runnable() {
            @Override
            public void run() {
                loadLaserStatus();
                handler.postDelayed(this, 1000); // 1s
            }
        };
        handler.post(pollTask);
    }

    private void loadLaserStatus() {
        Request req = new Request.Builder().url(LASER_URL).build();

        http.newCall(req).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> {
                    laserText.setText("Lézer állapot: NEM ELÉRHETŐ");
                    laserText.setBackgroundColor(0xFFFF4444); // piros
                });
            }

            @Override
            public void onResponse(Call call, Response resp) throws IOException {
                try {
                    String body = resp.body().string();
                    JSONObject json = new JSONObject(body);
                    String status = json.optString("status", "").toUpperCase();

                    runOnUiThread(() -> {
                        if (status.contains("ÉRVE") || status.contains("AKTÍV")) {
                            laserText.setText("Lézer állapot: AKTÍV");
                            laserText.setBackgroundColor(0xFF4CAF50); // zöld
                        } else {
                            laserText.setText("Lézer állapot: NEM AKTÍV");
                            laserText.setBackgroundColor(0xFFFF4444); // piros
                        }
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        laserText.setText("Lézer állapot: HIBA");
                        laserText.setBackgroundColor(0xFFFFBB33); // sárga
                    });
                }
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(pollTask); // ne fusson tovább
    }
}
