package com.example.gatecam;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import android.os.Bundle;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class MainActivity extends AppCompatActivity {

    private ImagesAdapter adapter;
    private SwipeRefreshLayout swipe;
    private OkHttpClient http;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        http = new OkHttpClient();

        androidx.recyclerview.widget.RecyclerView rv = findViewById(R.id.recycler);
        swipe = findViewById(R.id.swipe);

        adapter = new ImagesAdapter(this);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        // lehúzással frissítés
        swipe.setOnRefreshListener(this::loadImages);

        // első betöltés
        loadImages();
    }

    private void loadImages() {
        swipe.setRefreshing(true);

        Request req = new Request.Builder()
                .url(Config.LIST_URL) // pl. "http://84.2.113.56:5000/list"
                .build();

        http.newCall(req).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> {
                    swipe.setRefreshing(false);
                    Toast.makeText(MainActivity.this,
                            "Nem érhető el a képszerver: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
            }

            @Override
            public void onResponse(Call call, Response resp) throws IOException {
                ArrayList<ImageItem> data = new ArrayList<>();
                if (resp.isSuccessful()) {
                    String body = resp.body().string();
                    try {
                        JSONArray arr = new JSONArray(body);
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject o = arr.getJSONObject(i);
                            String ts = o.optString("timestamp");
                            String url = o.optString("url");
                            String fn = o.optString("filename");
                            data.add(new ImageItem(ts, url, fn));
                        }
                    } catch (Exception ignored) {}
                }
                runOnUiThread(() -> {
                    swipe.setRefreshing(false);
                    adapter.setData(data);
                });
            }
        });
    }
}
