package com.example.gatecam;

import android.content.Context;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

class LabelsUtil {
    static List<String> loadLabels(Context ctx, String assetName) throws IOException {
        List<String> out = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(ctx.getAssets().open(assetName)))) {
            String line;
            while ((line = br.readLine()) != null) {
                // üres sorok kiszűrése
                line = line.trim();
                if (!line.isEmpty()) out.add(line);
            }
        }
        return out;
    }
}
