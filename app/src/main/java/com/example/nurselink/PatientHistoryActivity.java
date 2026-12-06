package com.example.nurselink;

import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.LimitLine;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.*;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class PatientHistoryActivity extends AppCompatActivity {

    public static final String EXTRA_PATIENT_ID   = "patient_id";
    public static final String EXTRA_PATIENT_NAME = "patient_name";

    private FirebaseFirestore db;
    private String nurseId, patientId;

    private LineChart tempChart, hrChart, spo2Chart;
    private TextView  tvHistoryTitle, tvReadingCount;
    private TextView  tvTempNow, tvHRNow, tvSpo2Now;
    private TextView  tvAvgTemp, tvAvgHR, tvAvgSpo2;

    private final List<Float>  tempData   = new ArrayList<>();
    private final List<Float>  hrData     = new ArrayList<>();
    private final List<Float>  spo2Data   = new ArrayList<>();
    private final List<String> timeLabels = new ArrayList<>();

    private final SimpleDateFormat sdf =
            new SimpleDateFormat("HH:mm", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_patient_history);

        db        = FirebaseFirestore.getInstance();
        nurseId   = FirebaseAuth.getInstance().getCurrentUser().getUid();
        patientId = getIntent().getStringExtra(EXTRA_PATIENT_ID);
        String name = getIntent().getStringExtra(EXTRA_PATIENT_NAME);

        tvHistoryTitle = findViewById(R.id.tvHistoryTitle);
        tvReadingCount = findViewById(R.id.tvReadingCount);
        tvAvgTemp      = findViewById(R.id.tvAvgTemp);
        tvAvgHR        = findViewById(R.id.tvAvgHR);
        tvAvgSpo2      = findViewById(R.id.tvAvgSpo2);
        tvTempNow      = findViewById(R.id.tvTempNow);
        tvHRNow        = findViewById(R.id.tvHRNow);
        tvSpo2Now      = findViewById(R.id.tvSpo2Now);
        tempChart      = findViewById(R.id.chartTemp);
        hrChart        = findViewById(R.id.chartHR);
        spo2Chart      = findViewById(R.id.chartSpo2);

        tvHistoryTitle.setText(name + " — History");

        findViewById(R.id.btnHistoryBack).setOnClickListener(v -> finish());

        loadReadings();
    }

    private void loadReadings() {
        db.collection("nurses")
                .document(nurseId)
                .collection("patients")
                .document(patientId)
                .collection("readings")
                .orderBy("timestamp", Query.Direction.ASCENDING)
                .limit(50)
                .get()
                .addOnSuccessListener(snapshots -> {
                    tempData.clear();
                    hrData.clear();
                    spo2Data.clear();
                    timeLabels.clear();

                    for (QueryDocumentSnapshot doc : snapshots) {
                        Double temp = doc.getDouble("bodyTemp");
                        Double hr   = doc.getDouble("heartRate");
                        Double spo2 = doc.getDouble("spo2");
                        Long   ts   = doc.getLong("timestamp");

                        if (temp != null) tempData.add(temp.floatValue());
                        if (hr   != null) hrData.add(hr.floatValue());
                        if (spo2 != null) spo2Data.add(spo2.floatValue());
                        timeLabels.add(ts != null ? sdf.format(new Date(ts)) : "");
                    }

                    updateCharts();
                    updateSummary();
                });
    }

    private void updateCharts() {
        String[] labels = timeLabels.toArray(new String[0]);

        // Temp — threshold at 37.5°C
        buildChart(tempChart, tempData, labels,
                Color.parseColor("#E8720C"),
                Color.parseColor("#FFF3E0"),
                37.5f, "37.5°C", 34f, 42f);

        // HR — threshold at 100 bpm
        buildChart(hrChart, hrData, labels,
                Color.parseColor("#E53935"),
                Color.parseColor("#FFEBEE"),
                100f, "100 bpm", 30f, 150f);

        // SpO2 — threshold at 95%
        buildChart(spo2Chart, spo2Data, labels,
                Color.parseColor("#1565C0"),
                Color.parseColor("#E3F2FD"),
                95f, "95%", 80f, 101f);
    }

    private void buildChart(LineChart chart, List<Float> data,
                            String[] labels, int lineColor, int fillColor,
                            float threshold, String thresholdLabel,
                            float yMin, float yMax) {
        if (data.isEmpty()) return;

        // Entries
        List<Entry> entries = new ArrayList<>();
        for (int i = 0; i < data.size(); i++) {
            entries.add(new Entry(i, data.get(i)));
        }

        // Dataset
        LineDataSet set = new LineDataSet(entries, "");
        set.setColor(lineColor);
        set.setCircleColor(lineColor);
        set.setCircleRadius(3f);
        set.setCircleHoleRadius(1.5f);
        set.setLineWidth(2.5f);
        set.setDrawValues(false);
        set.setMode(LineDataSet.Mode.CUBIC_BEZIER);
        set.setCubicIntensity(0.2f);
        set.setDrawFilled(true);
        set.setFillColor(fillColor);
        set.setFillAlpha(255);

        // Highlight last point
        set.setDrawHighlightIndicators(false);

        // Chart styling
        chart.getDescription().setEnabled(false);
        chart.getLegend().setEnabled(false);
        chart.setTouchEnabled(true);
        chart.setDragEnabled(true);
        chart.setScaleEnabled(false);
        chart.setDrawBorders(false);
        chart.setDrawGridBackground(false);
        chart.setExtraBottomOffset(8f);
        chart.setExtraTopOffset(8f);

        // X axis
        XAxis x = chart.getXAxis();
        x.setPosition(XAxis.XAxisPosition.BOTTOM);
        x.setTextSize(9f);
        x.setTextColor(Color.parseColor("#AAAAAA"));
        x.setDrawGridLines(false);
        x.setDrawAxisLine(false);
        x.setGranularity(1f);
        x.setLabelCount(3, true);
        x.setValueFormatter(new IndexAxisValueFormatter(labels));

        // Show first label as "6h ago" style and last as "now"
        if (labels.length > 0) {
            String[] displayLabels = labels.clone();
            displayLabels[0] = "6h ago";
            displayLabels[labels.length - 1] = "now";
            x.setValueFormatter(new IndexAxisValueFormatter(displayLabels));
        }

        // Y axis
        YAxis left = chart.getAxisLeft();
        left.setAxisMinimum(yMin);
        left.setAxisMaximum(yMax);
        left.setTextSize(9f);
        left.setTextColor(Color.parseColor("#AAAAAA"));
        left.setDrawGridLines(true);
        left.setGridColor(Color.parseColor("#F0F0F0"));
        left.setDrawAxisLine(false);
        left.setLabelCount(4, true);

        // Threshold line
        LimitLine limit = new LimitLine(threshold, thresholdLabel);
        limit.setLineWidth(1.5f);
        limit.setLineColor(Color.parseColor("#FFCCBC"));
        limit.enableDashedLine(10f, 5f, 0f);
        limit.setTextColor(Color.parseColor("#AAAAAA"));
        limit.setTextSize(9f);
        left.removeAllLimitLines();
        left.addLimitLine(limit);
        left.setDrawLimitLinesBehindData(true);

        chart.getAxisRight().setEnabled(false);

        // Set data and animate
        chart.setData(new LineData(set));
        chart.animateX(600);
        chart.invalidate();
    }

    private void updateSummary() {
        tvReadingCount.setText("Total readings: " + tempData.size());

        if (!tempData.isEmpty()) {
            float avg = average(tempData);
            float max = max(tempData);
            float now = tempData.get(tempData.size() - 1);
            tvAvgTemp.setText(String.format("Avg: %.1f°C   Max: %.1f°C", avg, max));
            tvTempNow.setText(String.format("%.1f°C now", now));
            tvTempNow.setBackgroundResource(R.drawable.pill_danger);
            tvTempNow.setTextColor(Color.WHITE);
        }

        if (!hrData.isEmpty()) {
            float avg = average(hrData);
            float max = max(hrData);
            float now = hrData.get(hrData.size() - 1);
            tvAvgHR.setText(String.format("Avg: %.0f bpm   Max: %.0f bpm", avg, max));
            boolean abnormal = now > 100 || now < 50;
            tvHRNow.setText(String.format("%.0f bpm now", now));
            tvHRNow.setBackgroundResource(abnormal
                    ? R.drawable.pill_danger : R.drawable.pill_ok);
            tvHRNow.setTextColor(Color.WHITE);
        }

        if (!spo2Data.isEmpty()) {
            float avg = average(spo2Data);
            float min = min(spo2Data);
            float now = spo2Data.get(spo2Data.size() - 1);
            tvAvgSpo2.setText(String.format("Avg: %.0f%%   Min: %.0f%%", avg, min));
            boolean low = now < 95;
            tvSpo2Now.setText(String.format("%.0f%% now", now));
            tvSpo2Now.setBackgroundResource(low
                    ? R.drawable.pill_danger : R.drawable.pill_ok);
            tvSpo2Now.setTextColor(Color.WHITE);
        }
    }

    private float average(List<Float> list) {
        float sum = 0;
        for (float v : list) sum += v;
        return sum / list.size();
    }

    private float max(List<Float> list) {
        float m = list.get(0);
        for (float v : list) if (v > m) m = v;
        return m;
    }

    private float min(List<Float> list) {
        float m = list.get(0);
        for (float v : list) if (v < m) m = v;
        return m;
    }
}