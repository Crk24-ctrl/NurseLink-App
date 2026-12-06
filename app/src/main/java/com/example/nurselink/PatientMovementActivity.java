package com.example.nurselink;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.database.*;

public class PatientMovementActivity extends AppCompatActivity {

    private TextView tvStatus, tvAccelX, tvAccelY, tvAccelZ;
    private TextView tvGyroX, tvGyroY, tvGyroZ;
    private TextView tvPitch, tvRoll, tvMotionState, tvLastUpdate;
    private DatabaseReference imuRef, alarmRef;
    private ValueEventListener imuListener, alarmListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_patient_movement);

        tvStatus      = findViewById(R.id.tv_connection_status);
        tvAccelX      = findViewById(R.id.tv_accel_x);
        tvAccelY      = findViewById(R.id.tv_accel_y);
        tvAccelZ      = findViewById(R.id.tv_accel_z);
        tvGyroX       = findViewById(R.id.tv_gyro_x);
        tvGyroY       = findViewById(R.id.tv_gyro_y);
        tvGyroZ       = findViewById(R.id.tv_gyro_z);
        tvPitch       = findViewById(R.id.tv_pressure);
        tvRoll        = findViewById(R.id.tv_altitude);
        tvMotionState = findViewById(R.id.tvMotionState);
        tvLastUpdate  = findViewById(R.id.tvLastUpdate);

        findViewById(R.id.btnBack).setOnClickListener(v -> {
            startActivity(new Intent(this, HomeActivity.class));
            finish();
        });

        imuRef   = FirebaseDatabase.getInstance().getReference("IMU");
        alarmRef = FirebaseDatabase.getInstance().getReference("ALARM/MOVEMENT");
    }

    @Override
    protected void onStart() {
        super.onStart();

        imuListener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snap) {
                if (!snap.exists()) return;

                tvStatus.setText("Live");
                tvStatus.setTextColor(0xFF009966);

                tvAccelX.setText(format(snap, "AccelX"));
                tvAccelY.setText(format(snap, "AccelY"));
                tvAccelZ.setText(format(snap, "AccelZ"));
                tvGyroX.setText(format(snap, "GyroX"));
                tvGyroY.setText(format(snap, "GyroY"));
                tvGyroZ.setText(format(snap, "GyroZ"));
                tvPitch.setText(format(snap, "Pitch"));
                tvRoll.setText(format(snap, "Roll"));

                // Calculate motion from accel magnitude
                Double ax = snap.child("AccelX").getValue(Double.class);
                Double ay = snap.child("AccelY").getValue(Double.class);
                Double az = snap.child("AccelZ").getValue(Double.class);
                if (ax != null && ay != null && az != null) {
                    double mag = Math.sqrt(ax*ax + ay*ay + az*az);
                    String state = Math.abs(mag - 1.0) > 0.3 ? "Moving" : "Still";
                    tvMotionState.setText(state);
                    tvMotionState.setTextColor(
                            "Moving".equals(state) ? 0xFFAA6600 : 0xFF009966);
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
        imuRef.addValueEventListener(imuListener);

        alarmListener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snap) {
                Boolean detected = snap.child("Detected").getValue(Boolean.class);
                if (detected != null && detected) {
                    tvMotionState.setText("FALL DETECTED");
                    tvMotionState.setTextColor(0xFFCC0000);
                }
            }
            @Override
            public void onCancelled(DatabaseError error) {}
        };
        alarmRef.addValueEventListener(alarmListener);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (imuListener   != null) imuRef.removeEventListener(imuListener);
        if (alarmListener != null) alarmRef.removeEventListener(alarmListener);
    }

    private String format(DataSnapshot snap, String key) {
        Object val = snap.child(key).getValue();
        if (val == null) return "--";
        try {
            return String.format("%.3f", Double.parseDouble(val.toString()));
        } catch (Exception e) {
            return val.toString();
        }
    }
}