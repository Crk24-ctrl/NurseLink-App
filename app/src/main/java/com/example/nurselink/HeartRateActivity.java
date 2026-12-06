package com.example.nurselink;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.database.*;

public class HeartRateActivity extends AppCompatActivity {

    private TextView tvStatus, tvHR, tvSpo2, tvFinger, tvLastUpdate;
    private DatabaseReference dbRef;
    private ValueEventListener listener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_heart_rate);

        tvStatus     = findViewById(R.id.tvStatus);
        tvHR         = findViewById(R.id.heart_rate);
        tvSpo2       = findViewById(R.id.spo2_rate);
        tvFinger     = findViewById(R.id.tvFingerStatus);
        tvLastUpdate = findViewById(R.id.tvLastUpdate);

        findViewById(R.id.btnBack).setOnClickListener(v -> {
            startActivity(new Intent(this, HomeActivity.class));
            finish();
        });

        dbRef = FirebaseDatabase.getInstance().getReference("PULSE");
    }

    @Override
    protected void onStart() {
        super.onStart();
        listener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snap) {
                if (!snap.exists()) {
                    tvStatus.setText("No data");
                    tvStatus.setTextColor(0xFF888888);
                    return;
                }

                Double bpm  = snap.child("bpm").getValue(Double.class);
                Double spo2 = snap.child("spo2").getValue(Double.class);
                Boolean fd  = snap.child("fingerDetected").getValue(Boolean.class);
                boolean fingerOn = fd != null && fd;

                tvStatus.setText("Live");
                tvStatus.setTextColor(0xFF009966);

                tvFinger.setText(fingerOn ? "Finger detected" : "No finger on sensor");
                tvFinger.setTextColor(fingerOn ? 0xFF009966 : 0xFFAA6600);

                if (!fingerOn) {
                    tvHR.setText("--");
                    tvSpo2.setText("--");
                } else {
                    tvHR.setText(bpm  != null ? String.format("%.0f", bpm)  : "--");
                    tvSpo2.setText(spo2 != null ? String.format("%.0f", spo2) : "--");

                    // Color HR based on threshold
                    if (bpm != null) {
                        boolean abnormal = bpm > 100 || bpm < 50;
                        tvHR.setTextColor(abnormal ? 0xFFCC0000 : 0xFF111111);
                    }

                    // Color SpO2 based on threshold
                    if (spo2 != null) {
                        tvSpo2.setTextColor(spo2 < 95 ? 0xFFCC0000 : 0xFF111111);
                    }
                }

                tvLastUpdate.setText("Last update: " +
                        new java.text.SimpleDateFormat("HH:mm:ss",
                                java.util.Locale.getDefault()).format(new java.util.Date()));
            }

            @Override
            public void onCancelled(DatabaseError error) {
                tvStatus.setText("Connection error");
                tvStatus.setTextColor(0xFFCC0000);
            }
        };
        dbRef.addValueEventListener(listener);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (listener != null) dbRef.removeEventListener(listener);
    }
}