package com.example.nurselink;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.database.*;

public class TemperatureAmbientActivity extends AppCompatActivity {

    private TextView tvStatus, tvBodyTemp, tvAmbient, tvBodyStatus, tvLastUpdate;
    private DatabaseReference dbRef;
    private ValueEventListener listener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_temperature_ambient);

        tvStatus     = findViewById(R.id.tvStatus);
        tvBodyTemp   = findViewById(R.id.tvTemp);
        tvAmbient    = findViewById(R.id.tvAmbient);
        tvBodyStatus = findViewById(R.id.tvBodyStatus);
        tvLastUpdate = findViewById(R.id.tvLastUpdate);

        findViewById(R.id.btnBack).setOnClickListener(v -> {
            startActivity(new Intent(this, HomeActivity.class));
            finish();
        });

        dbRef = FirebaseDatabase.getInstance().getReference("TEMP");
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

                Double ambient = snap.child("AmbientC").getValue(Double.class);
                Double object  = snap.child("ObjectC").getValue(Double.class);

                tvStatus.setText("Live");
                tvStatus.setTextColor(0xFF009966);

                tvBodyTemp.setText(object  != null
                        ? String.format("%.1f", object)  : "--");
                tvAmbient.setText(ambient != null
                        ? String.format("%.1f", ambient) : "--");

                // Status label
                if (object != null) {
                    if (object > 37.5) {
                        tvBodyStatus.setText("Fever detected");
                        tvBodyStatus.setTextColor(0xFFCC0000);
                        tvBodyTemp.setTextColor(0xFFCC0000);
                    } else if (object > 37.0) {
                        tvBodyStatus.setText("Slightly elevated");
                        tvBodyStatus.setTextColor(0xFFAA6600);
                        tvBodyTemp.setTextColor(0xFFAA6600);
                    } else {
                        tvBodyStatus.setText("Normal");
                        tvBodyStatus.setTextColor(0xFF009966);
                        tvBodyTemp.setTextColor(0xFF111111);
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