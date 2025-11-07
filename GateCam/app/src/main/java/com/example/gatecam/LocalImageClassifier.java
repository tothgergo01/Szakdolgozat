package com.example.gatecam;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.RectF;

import org.tensorflow.lite.Interpreter;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class LocalImageClassifier {

    private static final String MODEL_FILE = "ssd_mobilenet_v1_coco.tflite";
    private static final String LABEL_FILE = "coco_labels.txt";

    private static final int INPUT_SIZE = 300;  // SSD Mobilenet input
    private static final int NUM_CHANNELS = 3;
    private static final float CONFIDENCE_THRESHOLD = 0.4f; // min. megbízhatóság

    private final Interpreter interpreter;
    private final List<String> labels;

    public LocalImageClassifier(Context context) throws IOException {
        interpreter = new Interpreter(loadModelFile(context));
        labels = LabelsUtil.loadLabels(context, LABEL_FILE);
    }

    public String classify(Bitmap src) {
        if (src == null) return "Nincs kép";

        Bitmap bmp = Bitmap.createScaledBitmap(src, INPUT_SIZE, INPUT_SIZE, true);

        ByteBuffer input = ByteBuffer.allocateDirect(INPUT_SIZE * INPUT_SIZE * NUM_CHANNELS);
        input.order(ByteOrder.nativeOrder());

        for (int y = 0; y < INPUT_SIZE; y++) {
            for (int x = 0; x < INPUT_SIZE; x++) {
                int px = bmp.getPixel(x, y);
                input.put((byte) Color.red(px));
                input.put((byte) Color.green(px));
                input.put((byte) Color.blue(px));
            }
        }
        input.rewind();

        // Kimeneti tenszorok a COCO SSD modellhez
        float[][][] boxes = new float[1][10][4];       // top 10 találat koordinátái
        float[][] classes = new float[1][10];          // osztály indexek
        float[][] scores = new float[1][10];           // bizalmi értékek
        float[] numDetections = new float[1];          // találatok száma

        Object[] inputs = new Object[]{input};
        java.util.Map<Integer, Object> outputs = new java.util.HashMap<>();
        outputs.put(0, boxes);
        outputs.put(1, classes);
        outputs.put(2, scores);
        outputs.put(3, numDetections);

        interpreter.runForMultipleInputsOutputs(inputs, outputs);

        // Eredmények feldolgozása
        List<Result> results = new ArrayList<>();
        int detections = Math.min(10, (int) numDetections[0]);

        for (int i = 0; i < detections; i++) {
            float conf = scores[0][i];
            if (conf < CONFIDENCE_THRESHOLD) continue;

            int labelIndex = (int) classes[0][i];
            if (labelIndex < 0 || labelIndex >= labels.size()) continue;

            String label = labels.get(labelIndex);
            RectF box = new RectF(
                    boxes[0][i][1] * src.getWidth(),
                    boxes[0][i][0] * src.getHeight(),
                    boxes[0][i][3] * src.getWidth(),
                    boxes[0][i][2] * src.getHeight()
            );

            results.add(new Result(label, conf, box));
        }

        // Legfontosabbak listázása
        results.sort(Comparator.comparingDouble((Result r) -> r.conf).reversed());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(3, results.size()); i++) {
            Result r = results.get(i);
            sb.append(r.label)
                    .append(" (")
                    .append(String.format("%.1f", r.conf * 100f))
                    .append("%)\n");
        }

        return results.isEmpty() ? "Nincs felismerés" : sb.toString().trim();
    }

    private static MappedByteBuffer loadModelFile(Context context) throws IOException {
        AssetFileDescriptor fileDescriptor = context.getAssets().openFd(MODEL_FILE);
        FileInputStream inputStream = new FileInputStream(fileDescriptor.getFileDescriptor());
        FileChannel fileChannel = inputStream.getChannel();
        long startOffset = fileDescriptor.getStartOffset();
        long declaredLength = fileDescriptor.getDeclaredLength();
        return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength);
    }

    private static class Result {
        final String label;
        final float conf;
        final RectF box;
        Result(String label, float conf, RectF box) {
            this.label = label;
            this.conf = conf;
            this.box = box;
        }
    }
}
