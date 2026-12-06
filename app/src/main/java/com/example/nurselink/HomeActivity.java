package com.example.nurselink;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.*;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.*;
import com.google.firebase.firestore.*;
import java.text.DateFormat;
import java.util.*;

public class HomeActivity extends AppCompatActivity {

    FirebaseAuth      mAuth;
    FirebaseUser      user;
    FirebaseFirestore db;
    DatabaseReference rtdb;

    Button       btnLogout, btnHeartRate, btnPatientMovement, btnTemperature, btnPatients;
    TextView     tvWelcome, tvLastLogin, tvAlertCount, tvLiveTemp, tvPatientCount;
    LinearLayout llPatientList, llAlerts;

    // Chart
    LineChart         chartHomeTrend;
    List<Entry>       homeTempEntries = new ArrayList<>();
    int               homeTempIndex   = 0;

    ListenerRegistration patientListener;
    ListenerRegistration alertListener;
    ValueEventListener   tempListener;

    private static final String PREFS_NAME        = "NurseLinkPrefs";
    private static final String LAST_LOGIN_PREFIX = "last_login_";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        mAuth = FirebaseAuth.getInstance();
        db    = FirebaseFirestore.getInstance();
        rtdb  = FirebaseDatabase.getInstance().getReference();
        user  = mAuth.getCurrentUser();

        if (user == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        bindViews();
        showWelcome();
        showLastLogin();
    }

    private void bindViews() {
        tvWelcome      = findViewById(R.id.user_details);
        tvLastLogin    = findViewById(R.id.last_login_text);
        tvAlertCount   = findViewById(R.id.tvAlertCount);
        tvLiveTemp     = findViewById(R.id.tvLiveTemp);
        tvPatientCount = findViewById(R.id.patient_count_number);
        llPatientList  = findViewById(R.id.llPatientList);
        llAlerts       = findViewById(R.id.llAlerts);
        chartHomeTrend = findViewById(R.id.chartHomeTrend);

        btnLogout          = findViewById(R.id.logout);
        btnHeartRate       = findViewById(R.id.heart_rate_btn);
        btnPatientMovement = findViewById(R.id.imu_btn);
        btnTemperature     = findViewById(R.id.temp_btn);
        btnPatients        = findViewById(R.id.patients_btn);

        setupHomeChart();

        btnLogout.setOnClickListener(v -> {
            mAuth.signOut();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });

        btnPatients.setOnClickListener(v ->
                startActivity(new Intent(this, PatientListActivity.class)));

        btnHeartRate.setOnClickListener(v ->
                startActivity(new Intent(this, HeartRateActivity.class)));

        btnPatientMovement.setOnClickListener(v ->
                startActivity(new Intent(this, PatientMovementActivity.class)));

        btnTemperature.setOnClickListener(v ->
                startActivity(new Intent(this, TemperatureAmbientActivity.class)));

        Button btnBackup = findViewById(R.id.btnBackup);
        if (btnBackup != null) {
            btnBackup.setOnClickListener(v ->
                    BackupManager.backupAllPatients(
                            user.getUid(),
                            () -> Toast.makeText(this,
                                    "Backup saved", Toast.LENGTH_SHORT).show(),
                            () -> Toast.makeText(this,
                                    "Backup failed", Toast.LENGTH_SHORT).show()));
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        loadPatients();
        loadAlerts();
        startTempListener();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (patientListener != null) patientListener.remove();
        if (alertListener   != null) alertListener.remove();
        if (tempListener    != null)
            rtdb.child("TEMP").removeEventListener(tempListener);
    }

    // ── Welcome ────────────────────────────────────────────────────────────────
    private void showWelcome() {
        db.collection("nurses")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(doc -> {
                    String name = null;

                    if (doc.exists()) {
                        name = doc.getString("name");
                    }

                    // Fallbacks if name not in Firestore
                    if (name == null || name.isEmpty()) {
                        name = user.getDisplayName();
                    }
                    if (name == null || name.isEmpty()) {
                        // Extract name from email e.g. "thanu123@gmail.com" → "Thanu123"
                        String email = user.getEmail();
                        if (email != null && email.contains("@")) {
                            String prefix = email.split("@")[0];
                            name = prefix.substring(0, 1).toUpperCase()
                                    + prefix.substring(1);
                        }
                    }
                    if (name == null || name.isEmpty()) {
                        name = "Nurse";
                    }

                    tvWelcome.setText("Welcome, " + name);
                })
                .addOnFailureListener(e -> {
                    // Fallback on error
                    String email = user.getEmail();
                    String name = "Nurse";
                    if (email != null && email.contains("@")) {
                        String prefix = email.split("@")[0];
                        name = prefix.substring(0, 1).toUpperCase()
                                + prefix.substring(1);
                    }
                    tvWelcome.setText("Welcome, " + name);
                });
    }

    private void showLastLogin() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String key  = LAST_LOGIN_PREFIX + user.getUid();
        long   prev = prefs.getLong(key, -1);
        if (prev == -1) {
            tvLastLogin.setText("First login — welcome!");
        } else {
            DateFormat fmt = DateFormat.getDateTimeInstance(
                    DateFormat.MEDIUM, DateFormat.SHORT);
            tvLastLogin.setText("Last login: " + fmt.format(new Date(prev)));
        }
        prefs.edit().putLong(key, System.currentTimeMillis()).apply();
    }

    // ── Patients ───────────────────────────────────────────────────────────────
    private void loadPatients() {
        patientListener = db.collection("nurses")
                .document(user.getUid())
                .collection("patients")
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null || snapshots == null) return;
                    tvPatientCount.setText(String.valueOf(snapshots.size()));
                    llPatientList.removeAllViews();
                    for (QueryDocumentSnapshot doc : snapshots) {
                        Patient p = doc.toObject(Patient.class);
                        p.setId(doc.getId());
                        addPatientRow(p);
                    }
                    if (snapshots.isEmpty()) {
                        TextView empty = new TextView(this);
                        empty.setText("No patients assigned yet");
                        empty.setTextSize(13);
                        empty.setTextColor(Color.parseColor("#888888"));
                        llPatientList.addView(empty);
                    }
                });
    }

    private void addPatientRow(Patient p) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(0, 10, 0, 10);

        // Avatar — use plain name now
        TextView avatar = new TextView(this);
        String name = p.getName();
        avatar.setText(getInitials(name));
        avatar.setTextSize(13);
        avatar.setTypeface(null, android.graphics.Typeface.BOLD);
        avatar.setTextColor(android.graphics.Color.parseColor("#185FA5"));
        avatar.setBackgroundResource(R.drawable.avatar_bg);
        avatar.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(88, 88);
        ap.setMarginEnd(12);
        avatar.setLayoutParams(ap);

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        info.setLayoutParams(ip);

        TextView tvName = new TextView(this);
        tvName.setText(name != null ? name : "Unknown");
        tvName.setTextSize(13);
        tvName.setTypeface(null, android.graphics.Typeface.BOLD);
        tvName.setTextColor(android.graphics.Color.parseColor("#111111"));

        TextView meta = new TextView(this);
        meta.setText("Room " + (p.getRoomBed() != null ? p.getRoomBed() : "--")
                + "  ·  Age " + p.getAge());
        meta.setTextSize(11);
        meta.setTextColor(android.graphics.Color.parseColor("#888888"));

        TextView statusView = new TextView(this);
        statusView.setText("Checking...");
        statusView.setTextSize(11);
        statusView.setTextColor(android.graphics.Color.parseColor("#888888"));
        checkDeviceStatus(p.getId(), statusView);

        info.addView(tvName);
        info.addView(meta);
        info.addView(statusView);

        Button btn = new Button(this);
        btn.setText("View");
        btn.setTextSize(11);
        btn.setOnClickListener(v -> {
            Intent intent = new Intent(this, MainActivity.class);
            intent.putExtra(MainActivity.EXTRA_PATIENT_ID, p.getId());
            startActivity(intent);
        });

        if (llPatientList.getChildCount() > 0) {
            android.view.View divider = new android.view.View(this);
            divider.setBackgroundColor(android.graphics.Color.parseColor("#E0E0E0"));
            divider.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 1));
            llPatientList.addView(divider);
        }

        row.addView(avatar);
        row.addView(info);
        row.addView(btn);
        llPatientList.addView(row);
    }

    // ── Alerts ─────────────────────────────────────────────────────────────────
    private void loadAlerts() {
        alertListener = db.collection("alerts")
                .whereEqualTo("nurseId",  user.getUid())
                .whereEqualTo("resolved", false)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null || snapshots == null) return;
                    tvAlertCount.setText(String.valueOf(snapshots.size()));
                    llAlerts.removeAllViews();
                    if (snapshots.isEmpty()) {
                        TextView empty = new TextView(this);
                        empty.setText("No active alerts");
                        empty.setTextSize(13);
                        empty.setTextColor(Color.parseColor("#009966"));
                        llAlerts.addView(empty);
                        return;
                    }
                    for (QueryDocumentSnapshot doc : snapshots) {
                        addAlertRow(doc.getString("type"),
                                doc.getString("message"), doc.getId());
                    }
                });
    }

    private void addAlertRow(String type, String message, String alertId) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(16, 12, 16, 12);
        row.setBackgroundColor(
                "fever".equals(type) || "fall".equals(type)
                        ? Color.parseColor("#FFEEEE")
                        : Color.parseColor("#FFF8E1"));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, 0, 0, 6);
        row.setLayoutParams(rp);

        TextView msg = new TextView(this);
        msg.setText(message != null ? message : type);
        msg.setTextSize(12);
        msg.setTextColor(Color.parseColor("#CC0000"));
        msg.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button resolve = new Button(this);
        resolve.setText("Resolve");
        resolve.setTextSize(10);
        resolve.setOnClickListener(v ->
                db.collection("alerts").document(alertId)
                        .update("resolved", true));

        row.addView(msg);
        row.addView(resolve);
        llAlerts.addView(row);
    }

    // ── Temp listener + chart ──────────────────────────────────────────────────
    private void startTempListener() {
        tempListener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snap) {
                Double obj = snap.child("ObjectC").getValue(Double.class);
                if (obj != null) {
                    tvLiveTemp.setText(String.format("%.1f°C", obj));
                    tvLiveTemp.setTextColor(obj > 37.5
                            ? Color.parseColor("#CC0000")
                            : Color.parseColor("#111111"));
                    updateHomeChart(obj.floatValue());
                }
            }
            @Override
            public void onCancelled(DatabaseError error) {}
        };
        rtdb.child("TEMP").addValueEventListener(tempListener);
    }

    // ── Home chart ─────────────────────────────────────────────────────────────
    private void setupHomeChart() {
        if (chartHomeTrend == null) return;
        chartHomeTrend.getDescription().setEnabled(false);
        chartHomeTrend.getLegend().setEnabled(false);
        chartHomeTrend.setTouchEnabled(false);
        chartHomeTrend.setNoDataText("Waiting for sensor...");
        chartHomeTrend.setNoDataTextColor(Color.GRAY);

        XAxis x = chartHomeTrend.getXAxis();
        x.setPosition(XAxis.XAxisPosition.BOTTOM);
        x.setDrawLabels(false);
        x.setDrawGridLines(false);

        YAxis left = chartHomeTrend.getAxisLeft();
        left.setAxisMinimum(34f);
        left.setAxisMaximum(42f);
        left.setTextSize(9f);
        left.setTextColor(Color.parseColor("#888888"));
        left.setGridColor(Color.parseColor("#F0F0F0"));

        chartHomeTrend.getAxisRight().setEnabled(false);
    }

    private void updateHomeChart(float temp) {
        if (chartHomeTrend == null) return;
        homeTempEntries.add(new Entry(homeTempIndex++, temp));
        if (homeTempEntries.size() > 20) homeTempEntries.remove(0);

        int color = Color.parseColor("#AA6600");
        LineDataSet set = new LineDataSet(
                new ArrayList<>(homeTempEntries), "");
        set.setColor(color);
        set.setCircleColor(color);
        set.setCircleRadius(2f);
        set.setLineWidth(2f);
        set.setDrawValues(false);
        set.setMode(LineDataSet.Mode.CUBIC_BEZIER);
        set.setDrawFilled(true);
        set.setFillColor(color);
        set.setFillAlpha(20);

        chartHomeTrend.setData(new LineData(set));
        chartHomeTrend.invalidate();
    }

    // ── Device status ──────────────────────────────────────────────────────────
    private void checkDeviceStatus(String patientId, TextView statusView) {
        rtdb.child("sensors").child(patientId).child("latest")
                .child("timestamp")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(DataSnapshot snap) {
                        Long ts = snap.getValue(Long.class);
                        if (ts == null) {
                            statusView.setText("Offline");
                            statusView.setTextColor(Color.parseColor("#CC0000"));
                            return;
                        }
                        long age = System.currentTimeMillis() - ts;
                        if (age < 30000) {
                            statusView.setText("Live");
                            statusView.setTextColor(Color.parseColor("#009966"));
                        } else if (age < 120000) {
                            statusView.setText("Delayed");
                            statusView.setTextColor(Color.parseColor("#AA6600"));
                        } else {
                            statusView.setText("Offline");
                            statusView.setTextColor(Color.parseColor("#CC0000"));
                        }
                    }
                    @Override
                    public void onCancelled(DatabaseError error) {}
                });
    }

    // ── Helpers ────────────────────────────────────────────────────────────────
    private String getInitials(String name) {
        if (name == null || name.isEmpty()) return "?";
        String[] parts = name.trim().split(" ");
        if (parts.length >= 2)
            return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase();
        return ("" + parts[0].charAt(0)).toUpperCase();
    }
}