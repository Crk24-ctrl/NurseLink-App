package com.example.nurselink;

import android.content.Intent;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.*;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.database.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends AppCompatActivity {

    public static final String EXTRA_PATIENT_ID = "patient_id";

    private static final int  MAX_LOG_ENTRIES  = 20;
    private static final long ALERT_COOLDOWN   = 10000;
    private static final int  MAX_GRAPH_POINTS = 30;

    private final Handler         handler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat sdf =
            new SimpleDateFormat("HH:mm:ss", Locale.getDefault());

    // Firebase
    private FirebaseAuth      mAuth;
    private FirebaseFirestore db;
    private DatabaseReference rtdb;
    private String            currentNurseId;
    private String            currentPatientId;
    private String            currentPatientName;

    // Listeners
    private ValueEventListener tempListener;
    private ValueEventListener pulseListener;
    private ValueEventListener imuListener;
    private ValueEventListener alarmListener;

    // Views
    private TextView     tvStatus, tvAlert, tvBodyTemp, tvAmbTemp, tvTempStatus;
    private TextView     tvHR, tvHRStatus, tvSpO2, tvSpO2Status;
    private TextView     tvMotion, tvAccel, tvLastUpdate, tvPatientName, tvPatientMeta;
    private LinearLayout llEventLog;

    // Charts
    private LineChart         chartLiveHR;
    private LineChart         chartLiveTemp;
    private final List<Entry> hrEntries   = new ArrayList<>();
    private final List<Entry> tempEntries = new ArrayList<>();
    private int               dataIndex   = 0;

    // Sensor state
    private float   latestBodyTemp     = 0;
    private float   latestAmbientTemp  = 0;
    private float   latestHR           = 0;
    private float   latestSpo2         = 0;
    private float   latestAccelX       = 0;
    private float   latestAccelY       = 0;
    private float   latestAccelZ       = 0;
    private boolean latestFallDetected = false;
    private boolean fingerDetected     = false;

    private long        lastAlertTime = 0;
    private MediaPlayer alertPlayer;

    // ── Lifecycle ──────────────────────────────────────────────────────────────
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mAuth = FirebaseAuth.getInstance();
        db    = FirebaseFirestore.getInstance();
        rtdb  = FirebaseDatabase.getInstance().getReference();

        if (mAuth.getCurrentUser() == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        currentNurseId   = mAuth.getCurrentUser().getUid();
        currentPatientId = getIntent().getStringExtra(EXTRA_PATIENT_ID);

        setContentView(R.layout.activity_main);
        bindViews();

        if (currentPatientId != null) {
            loadPatientInfo(currentPatientId);
        } else {
            tvPatientName.setText("No patient selected");
            tvPatientMeta.setText("Go back and select a patient");
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        startListening();
    }

    @Override
    protected void onStop() {
        super.onStop();
        stopListening();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (alertPlayer != null) {
            alertPlayer.release();
            alertPlayer = null;
        }
    }

    // ── Bind views ─────────────────────────────────────────────────────────────
    private void bindViews() {
        tvStatus      = findViewById(R.id.tvStatus);
        tvAlert       = findViewById(R.id.tvAlert);
        tvBodyTemp    = findViewById(R.id.tvBodyTemp);
        tvAmbTemp     = findViewById(R.id.tvAmbTemp);
        tvTempStatus  = findViewById(R.id.tvTempStatus);
        tvHR          = findViewById(R.id.tvHR);
        tvHRStatus    = findViewById(R.id.tvHRStatus);
        tvSpO2        = findViewById(R.id.tvSpO2);
        tvSpO2Status  = findViewById(R.id.tvSpO2Status);
        tvMotion      = findViewById(R.id.tvMotion);
        tvAccel       = findViewById(R.id.tvAccel);
        tvLastUpdate  = findViewById(R.id.tvLastUpdate);
        tvPatientName = findViewById(R.id.tvPatientName);
        tvPatientMeta = findViewById(R.id.tvPatientMeta);
        llEventLog    = findViewById(R.id.llEventLog);

        // Charts
        chartLiveHR   = findViewById(R.id.chartLiveHR);
        chartLiveTemp = findViewById(R.id.chartLiveTemp);
        setupLiveChart(chartLiveHR,   Color.parseColor("#CC0000"), 30f, 140f);
        setupLiveChart(chartLiveTemp, Color.parseColor("#AA6600"), 34f, 42f);

        // Refresh button
        Button btnConnect = findViewById(R.id.btnConnect);
        if (btnConnect != null) {
            btnConnect.setOnClickListener(v -> {
                stopListening();
                startListening();
                addLog("Refreshed sensor connection", "ok");
            });
        }

        // ── Fix: Back button just closes this activity ──
        Button btnBack = findViewById(R.id.btnLogout);
        if (btnBack != null) {
            btnBack.setText("Back");
            btnBack.setOnClickListener(v -> finish());
        }

        // History button
        Button btnHistory = findViewById(R.id.btnHistory);
        if (btnHistory != null) {
            btnHistory.setOnClickListener(v -> {
                if (currentPatientId != null) {
                    Intent intent = new Intent(this, PatientHistoryActivity.class);
                    intent.putExtra(PatientHistoryActivity.EXTRA_PATIENT_ID,
                            currentPatientId);
                    intent.putExtra(PatientHistoryActivity.EXTRA_PATIENT_NAME,
                            currentPatientName != null ? currentPatientName : "Patient");
                    startActivity(intent);
                }
            });
        }

        // Assessment button
        Button btnAssessment = findViewById(R.id.btnAssessment);
        if (btnAssessment != null) {
            btnAssessment.setOnClickListener(v -> {
                if (currentPatientId != null) {
                    Intent intent = new Intent(this, AssessmentActivity.class);
                    intent.putExtra(AssessmentActivity.EXTRA_PATIENT_ID,
                            currentPatientId);
                    intent.putExtra(AssessmentActivity.EXTRA_PATIENT_NAME,
                            currentPatientName != null ? currentPatientName : "Patient");
                    startActivity(intent);
                }
            });
        }
    }

    // ── Chart setup ────────────────────────────────────────────────────────────
    private void setupLiveChart(LineChart chart, int color,
                                float yMin, float yMax) {
        chart.getDescription().setEnabled(false);
        chart.getLegend().setEnabled(false);
        chart.setTouchEnabled(false);
        chart.setNoDataText("Waiting for data...");
        chart.setNoDataTextColor(Color.GRAY);

        XAxis x = chart.getXAxis();
        x.setPosition(XAxis.XAxisPosition.BOTTOM);
        x.setDrawLabels(false);
        x.setDrawGridLines(false);

        YAxis left = chart.getAxisLeft();
        left.setAxisMinimum(yMin);
        left.setAxisMaximum(yMax);
        left.setTextSize(9f);
        left.setTextColor(Color.parseColor("#888888"));
        left.setGridColor(Color.parseColor("#F0F0F0"));

        chart.getAxisRight().setEnabled(false);
    }

    private void addLiveDataPoint(LineChart chart, List<Entry> entries,
                                  float value, int color) {
        entries.add(new Entry(dataIndex, value));
        if (entries.size() > MAX_GRAPH_POINTS) entries.remove(0);

        LineDataSet set = new LineDataSet(new ArrayList<>(entries), "");
        set.setColor(color);
        set.setCircleColor(color);
        set.setCircleRadius(2f);
        set.setLineWidth(2f);
        set.setDrawValues(false);
        set.setMode(LineDataSet.Mode.CUBIC_BEZIER);
        set.setDrawFilled(true);
        set.setFillColor(color);
        set.setFillAlpha(15);

        chart.setData(new LineData(set));
        chart.invalidate();
    }

    // ── Realtime DB listeners ──────────────────────────────────────────────────
    private void startListening() {
        updateStatus("Connecting...", false);

        tempListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snap) {
                Double ambient = snap.child("AmbientC").getValue(Double.class);
                Double object  = snap.child("ObjectC").getValue(Double.class);
                if (ambient != null) latestAmbientTemp = ambient.floatValue();
                if (object  != null) latestBodyTemp    = object.floatValue();
                updateTempUI();
                updateStatus("Live", true);
                tvLastUpdate.setText("Last update: " + sdf.format(new Date()));
                saveCurrentReading();
                if (latestBodyTemp > 0) {
                    addLiveDataPoint(chartLiveTemp, tempEntries,
                            latestBodyTemp, Color.parseColor("#AA6600"));
                    dataIndex++;
                }
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                addLog("TEMP error: " + error.getMessage(), "warn");
            }
        };
        rtdb.child("TEMP").addValueEventListener(tempListener);

        pulseListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snap) {
                Double  bpm = snap.child("bpm").getValue(Double.class);
                Double spo2 = snap.child("spo2").getValue(Double.class);
                Boolean fd  = snap.child("fingerDetected").getValue(Boolean.class);
                if (bpm  != null) latestHR   = bpm.floatValue();
                if (spo2 != null) latestSpo2 = spo2.floatValue();
                fingerDetected = fd != null && fd;
                updatePulseUI();
                tvLastUpdate.setText("Last update: " + sdf.format(new Date()));
                if (fingerDetected && latestHR > 0) {
                    addLiveDataPoint(chartLiveHR, hrEntries,
                            latestHR, Color.parseColor("#CC0000"));
                }
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                addLog("PULSE error: " + error.getMessage(), "warn");
            }
        };
        rtdb.child("PULSE").addValueEventListener(pulseListener);

        imuListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snap) {
                Double ax = snap.child("AccelX").getValue(Double.class);
                Double ay = snap.child("AccelY").getValue(Double.class);
                Double az = snap.child("AccelZ").getValue(Double.class);
                if (ax != null) latestAccelX = ax.floatValue();
                if (ay != null) latestAccelY = ay.floatValue();
                if (az != null) latestAccelZ = az.floatValue();
                updateMotionUI();
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                addLog("IMU error: " + error.getMessage(), "warn");
            }
        };
        rtdb.child("IMU").addValueEventListener(imuListener);

        alarmListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snap) {
                DataSnapshot movement = snap.child("MOVEMENT");
                Boolean detected = movement.child("Detected").getValue(Boolean.class);
                boolean wasFall  = latestFallDetected;
                latestFallDetected = detected != null && detected;
                if (latestFallDetected && !wasFall) {
                    handler.post(() -> showFallAlert());
                }
                updateMotionUI();
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                addLog("ALARM error: " + error.getMessage(), "warn");
            }
        };
        rtdb.child("ALARM").addValueEventListener(alarmListener);

        addLog("Listening to live sensor data...", "ok");
    }

    private void stopListening() {
        if (tempListener  != null) rtdb.child("TEMP").removeEventListener(tempListener);
        if (pulseListener != null) rtdb.child("PULSE").removeEventListener(pulseListener);
        if (imuListener   != null) rtdb.child("IMU").removeEventListener(imuListener);
        if (alarmListener != null) rtdb.child("ALARM").removeEventListener(alarmListener);
    }

    // ── UI updates ─────────────────────────────────────────────────────────────
    private void updateTempUI() {
        tvBodyTemp.setText(String.format(Locale.getDefault(),
                "%.1f °C", latestBodyTemp));
        tvAmbTemp.setText(String.format(Locale.getDefault(),
                "Ambient: %.1f °C", latestAmbientTemp));
        if (latestBodyTemp > 37.5f) {
            tvTempStatus.setText("Fever");
            tvTempStatus.setTextColor(0xFFCC0000);
            triggerAlert("Fever: " + String.format("%.1f°C", latestBodyTemp));
            saveAlertToFirestore("fever",
                    "Fever: " + String.format("%.1f°C", latestBodyTemp));
            addLog("Fever: " + String.format("%.1f°C", latestBodyTemp), "danger");
            playAlertSound();
        } else if (latestBodyTemp > 0) {
            tvTempStatus.setText("Normal");
            tvTempStatus.setTextColor(0xFF009966);
        }
    }

    private void updatePulseUI() {
        if (!fingerDetected) {
            tvHR.setText("-- bpm");
            tvHRStatus.setText("No finger");
            tvHRStatus.setTextColor(0xFF888888);
            tvSpO2.setText("-- %");
            tvSpO2Status.setText("No finger");
            tvSpO2Status.setTextColor(0xFF888888);
            return;
        }
        tvHR.setText(String.format(Locale.getDefault(), "%.0f bpm", latestHR));
        if (latestHR > 100 || (latestHR > 0 && latestHR < 50)) {
            tvHRStatus.setText(latestHR > 100 ? "Tachycardia" : "Bradycardia");
            tvHRStatus.setTextColor(0xFFCC0000);
            triggerAlert("Abnormal HR: " + String.format("%.0f bpm", latestHR));
            saveAlertToFirestore("heartRate",
                    "Abnormal HR: " + String.format("%.0f bpm", latestHR));
            addLog("HR alert: " + String.format("%.0f bpm", latestHR), "danger");
            playAlertSound();
        } else {
            tvHRStatus.setText("Normal");
            tvHRStatus.setTextColor(0xFF009966);
        }
        tvSpO2.setText(String.format(Locale.getDefault(), "%.0f %%", latestSpo2));
        if (latestSpo2 > 0 && latestSpo2 < 95f) {
            tvSpO2Status.setText("Low — check patient");
            tvSpO2Status.setTextColor(0xFFCC0000);
            triggerAlert("Low SpO2: " + String.format("%.0f%%", latestSpo2));
            saveAlertToFirestore("spo2",
                    "Low SpO2: " + String.format("%.0f%%", latestSpo2));
            addLog("SpO2 alert: " + String.format("%.0f%%", latestSpo2), "danger");
            playAlertSound();
        } else {
            tvSpO2Status.setText("Normal");
            tvSpO2Status.setTextColor(0xFF009966);
        }
    }

    private void updateMotionUI() {
        tvAccel.setText(String.format(Locale.getDefault(),
                "X:%.2f Y:%.2f Z:%.2f",
                latestAccelX, latestAccelY, latestAccelZ));
        if (latestFallDetected) {
            tvMotion.setText("Fall detected!");
            tvMotion.setTextColor(0xFFCC0000);
        } else {
            double mag = Math.sqrt(
                    latestAccelX * latestAccelX +
                            latestAccelY * latestAccelY +
                            latestAccelZ * latestAccelZ);
            String state = Math.abs(mag - 1.0) > 0.3 ? "Moving" : "Still";
            tvMotion.setText(state);
            tvMotion.setTextColor(0xFF111111);
        }
    }

    // ── Fall alert ─────────────────────────────────────────────────────────────
    private void showFallAlert() {
        playAlertSound();
        triggerAlert("FALL DETECTED — respond immediately!");
        saveAlertToFirestore("fall", "Fall detected — immediate response required");
        addLog("Fall detection alert triggered", "danger");

        new AlertDialog.Builder(this)
                .setTitle("FALL DETECTED")
                .setMessage("Patient " +
                        (currentPatientName != null ? currentPatientName : "") +
                        " may have fallen.\nPlease respond immediately.")
                .setPositiveButton("Responding now", (d, w) -> d.dismiss())
                .setNegativeButton("False alarm",    (d, w) -> d.dismiss())
                .setCancelable(false)
                .show();
    }

    // ── Sound alert ────────────────────────────────────────────────────────────
    private void playAlertSound() {
        long now = System.currentTimeMillis();
        if (now - lastAlertTime < ALERT_COOLDOWN) return;
        lastAlertTime = now;

        Vibrator vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        if (vibrator != null) {
            vibrator.vibrate(VibrationEffect.createOneShot(
                    800, VibrationEffect.DEFAULT_AMPLITUDE));
        }

        try {
            if (alertPlayer != null) alertPlayer.release();
            alertPlayer = MediaPlayer.create(this,
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION));
            if (alertPlayer != null) {
                alertPlayer.setOnCompletionListener(MediaPlayer::release);
                alertPlayer.start();
            }
        } catch (Exception e) {
            try {
                android.media.Ringtone r = RingtoneManager.getRingtone(this,
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION));
                if (r != null) r.play();
            } catch (Exception ignored) {}
        }
    }

    // ── Firebase ───────────────────────────────────────────────────────────────
    private void loadPatientInfo(String patientId) {
        db.collection("nurses")
                .document(currentNurseId)
                .collection("patients")
                .document(patientId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        addLog("Patient not found", "warn");
                        return;
                    }
                    Patient p = doc.toObject(Patient.class);
                    if (p == null) return;

                    currentPatientName = p.getName();

                    TextView tvInitials = findViewById(R.id.tvPatientInitials);
                    if (tvInitials != null) {
                        tvInitials.setText(getInitials(currentPatientName));
                    }

                    tvPatientName.setText(
                            currentPatientName != null ? currentPatientName : "Unknown");
                    tvPatientMeta.setText(
                            "Room: " + (p.getRoomBed() != null ? p.getRoomBed() : "--") +
                                    "  ·  Age: " + p.getAge() +
                                    "  ·  " + (p.getGender() != null ? p.getGender() : "--"));
                    addLog("Loaded: " + currentPatientName, "ok");
                })
                .addOnFailureListener(e ->
                        addLog("Failed to load patient: " + e.getMessage(), "warn"));
    }

    private void saveCurrentReading() {
        if (currentPatientId == null) return;
        Map<String, Object> reading = new HashMap<>();
        reading.put("bodyTemp",     latestBodyTemp);
        reading.put("ambientTemp",  latestAmbientTemp);
        reading.put("heartRate",    latestHR);
        reading.put("spo2",         latestSpo2);
        reading.put("accelX",       latestAccelX);
        reading.put("accelY",       latestAccelY);
        reading.put("accelZ",       latestAccelZ);
        reading.put("fallDetected", latestFallDetected);
        reading.put("nurseId",      currentNurseId);
        reading.put("timestamp",    System.currentTimeMillis());

        rtdb.child("sensors").child(currentPatientId).child("latest")
                .setValue(reading);

        db.collection("nurses")
                .document(currentNurseId)
                .collection("patients")
                .document(currentPatientId)
                .collection("readings")
                .add(reading)
                .addOnFailureListener(e ->
                        addLog("Save failed: " + e.getMessage(), "warn"));
    }

    private void saveAlertToFirestore(String type, String message) {
        if (currentPatientId == null) return;
        Map<String, Object> alert = new HashMap<>();
        alert.put("patientId", currentPatientId);
        alert.put("nurseId",   currentNurseId);
        alert.put("type",      type);
        alert.put("message",   message);
        alert.put("resolved",  false);
        alert.put("timestamp", System.currentTimeMillis());
        db.collection("alerts").add(alert);
    }

    // ── Helpers ────────────────────────────────────────────────────────────────
    private void triggerAlert(String message) {
        tvAlert.setText("⚠ " + message);
        tvAlert.setVisibility(android.view.View.VISIBLE);
        handler.postDelayed(() ->
                tvAlert.setVisibility(android.view.View.GONE), 8000);
    }

    private void updateStatus(String text, boolean connected) {
        tvStatus.setText(text);
        tvStatus.setTextColor(connected ? 0xFF009966 : 0xFFCC0000);
    }

    private String getInitials(String name) {
        if (name == null || name.isEmpty()) return "?";
        String[] parts = name.trim().split(" ");
        if (parts.length >= 2)
            return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase();
        return ("" + parts[0].charAt(0)).toUpperCase();
    }

    private void addLog(String message, String type) {
        if (llEventLog.getChildCount() >= MAX_LOG_ENTRIES)
            llEventLog.removeViewAt(llEventLog.getChildCount() - 1);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, 6, 0, 6);
        TextView time = new TextView(this);
        time.setText(sdf.format(new Date()));
        time.setTextSize(11);
        time.setTextColor(0xFF888888);
        time.setMinWidth(160);
        time.setTypeface(android.graphics.Typeface.MONOSPACE);
        TextView msg = new TextView(this);
        msg.setText(message);
        msg.setTextSize(12);
        switch (type) {
            case "danger": msg.setTextColor(0xFFCC0000); break;
            case "warn":   msg.setTextColor(0xFFAA6600); break;
            case "ok":     msg.setTextColor(0xFF009966); break;
            default:       msg.setTextColor(0xFF444444); break;
        }
        row.addView(time);
        row.addView(msg);
        llEventLog.addView(row, 0);
    }
}