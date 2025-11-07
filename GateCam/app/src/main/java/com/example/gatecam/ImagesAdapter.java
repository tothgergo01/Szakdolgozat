package com.example.gatecam;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ImagesAdapter extends RecyclerView.Adapter<ImagesAdapter.VH> {

    private final Context ctx;
    private final List<ImageItem> items = new ArrayList<>();

    // TensorFlow osztály és háttérszálak
    private LocalImageClassifier classifier;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public ImagesAdapter(Context ctx) {
        this.ctx = ctx;

        try {
            classifier = new LocalImageClassifier(ctx.getApplicationContext());
        } catch (IOException e) {
            e.printStackTrace();
            classifier = null;
        }
    }

    public void setData(List<ImageItem> data) {
        items.clear();
        if (data != null) items.addAll(data);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(ctx).inflate(R.layout.item_image, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        ImageItem it = items.get(pos);

        h.txtTimestamp.setText(it.timestamp != null ? it.timestamp : "—");
        h.txtFilename.setText(it.filename != null ? it.filename : "—");
        h.txtAiLabels.setText("AI: feldolgozás...");

        // Betöltjük a képet BITMAP-ként, hogy átadhassuk az MI-nek
        Glide.with(ctx)
                .asBitmap()
                .load(it.url)
                .thumbnail(0.2f)
                .into(new CustomTarget<Bitmap>() {
                    @Override
                    public void onResourceReady(@NonNull Bitmap resource, @Nullable Transition<? super Bitmap> transition) {
                        h.imgThumb.setImageBitmap(resource);

                        if (classifier == null) {
                            h.txtAiLabels.setText("AI: nem elérhető");
                            return;
                        }

                        // Háttérszálon felismerés
                        executor.execute(() -> {
                            String result = classifier.classify(resource);
                            mainHandler.post(() -> {
                                if (h.getAdapterPosition() == RecyclerView.NO_POSITION) return;
                                h.txtAiLabels.setText(result.isEmpty() ? "AI: nincs felismerés" : result);
                            });
                        });
                    }

                    @Override
                    public void onLoadCleared(@Nullable Drawable placeholder) {
                        // semmi dolgunk
                    }
                });

        // Kattintásra teljes kép megnyitása
        h.itemView.setOnClickListener(v -> {
            Intent i = new Intent(ctx, FullImageActivity.class);
            i.putExtra("url", it.url);
            ctx.startActivity(i);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView imgThumb;
        TextView txtTimestamp, txtFilename, txtAiLabels;

        VH(@NonNull View v) {
            super(v);
            imgThumb = v.findViewById(R.id.imgThumb);
            txtTimestamp = v.findViewById(R.id.txtTimestamp);
            txtFilename = v.findViewById(R.id.txtFilename);
            txtAiLabels = v.findViewById(R.id.txtAiLabels);
        }
    }
}
