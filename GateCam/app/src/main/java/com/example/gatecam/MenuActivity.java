package com.example.gatecam;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

public class MenuActivity extends AppCompatActivity {

    private final ActivityResultLauncher<String> requestNotiPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                startWsService(); // akár megadta, akár nem – a csatorna megvan, indulhat a service
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_menu);
        setTitle("GateCam – Főmenü");

        // 1) Értesítési engedély kérése (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestNotiPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
            } else {
                startWsService();
            }
        } else {
            startWsService();
        }

        // Navigáció gombok
        Button btnKepek = findViewById(R.id.btnKepek);
        btnKepek.setOnClickListener(v -> {
            Intent i = new Intent(MenuActivity.this, MainActivity.class);
            startActivity(i);
        });

        Button btnLaser = findViewById(R.id.btnLaserStatus);
        btnLaser.setOnClickListener(v -> {
            Intent i = new Intent(MenuActivity.this, LaserStatusActivity.class);
            startActivity(i);
        });
    }

    private void startWsService() {
        // 2) Foreground Service indítása
        Intent serviceIntent = new Intent(this, LaserWebSocketService.class);
        ContextCompat.startForegroundService(this, serviceIntent);
    }
}
