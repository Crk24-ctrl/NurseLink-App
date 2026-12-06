package com.example.nurselink;

import android.content.Intent;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;
import java.util.HashMap;
import java.util.Map;

public class AddEditPatientActivity extends AppCompatActivity {

    public static final String EXTRA_PATIENT_ID = "patient_id";

    private EditText etName, etAge, etGender, etRoomBed, etCondition;
    private TextView tvTitle;
    private Button   btnSave;

    private FirebaseFirestore   db;
    private CollectionReference patientsRef;
    private String              patientId;
    private boolean             isEdit = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_edit_patient);

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        db = FirebaseFirestore.getInstance();
        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        patientsRef = db.collection("nurses")
                .document(uid)
                .collection("patients");

        tvTitle     = findViewById(R.id.tvAddEditTitle);
        etName      = findViewById(R.id.etName);
        etAge       = findViewById(R.id.etAge);
        etGender    = findViewById(R.id.etGender);
        etRoomBed   = findViewById(R.id.etRoomBed);
        etCondition = findViewById(R.id.etCondition);
        btnSave     = findViewById(R.id.btnSave);

        findViewById(R.id.btnAddEditBack).setOnClickListener(v -> finish());

        patientId = getIntent().getStringExtra(EXTRA_PATIENT_ID);
        isEdit    = patientId != null;

        if (isEdit) {
            tvTitle.setText("Edit Patient");
            btnSave.setText("Save Changes");
            loadPatientData();
        } else {
            tvTitle.setText("Add Patient");
            btnSave.setText("Add Patient");
        }

        btnSave.setOnClickListener(v -> savePatient());
    }

    private void loadPatientData() {
        patientsRef.document(patientId).get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) return;
                    Patient p = doc.toObject(Patient.class);
                    if (p == null) return;
                    etName.setText(EncryptionManager.decrypt(p.getName()));
                    etAge.setText(String.valueOf(p.getAge()));
                    etGender.setText(EncryptionManager.decrypt(p.getGender()));
                    etRoomBed.setText(p.getRoomBed());
                    etCondition.setText(EncryptionManager.decrypt(p.getCondition()));
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this,
                                "Failed to load: " + e.getMessage(),
                                Toast.LENGTH_SHORT).show());
    }

    private void savePatient() {
        String name      = etName.getText().toString().trim();
        String ageStr    = etAge.getText().toString().trim();
        String gender    = etGender.getText().toString().trim();
        String roomBed   = etRoomBed.getText().toString().trim();
        String condition = etCondition.getText().toString().trim();

        if (name.isEmpty()) {
            etName.setError("Name is required");
            etName.requestFocus();
            return;
        }
        if (ageStr.isEmpty()) {
            etAge.setError("Age is required");
            etAge.requestFocus();
            return;
        }

        long age;
        try {
            age = Long.parseLong(ageStr);
        } catch (NumberFormatException e) {
            etAge.setError("Enter a valid age");
            etAge.requestFocus();
            return;
        }

        // Store plain text — readable in Firestore
        Map<String, Object> data = new HashMap<>();
        data.put("name",      name);
        data.put("age",       age);
        data.put("gender",    gender);
        data.put("roomBed",   roomBed);
        data.put("condition", condition);

        if (isEdit) {
            data.put("updatedAt", System.currentTimeMillis());
            patientsRef.document(patientId)
                    .update(data)
                    .addOnSuccessListener(v -> {
                        Toast.makeText(this,
                                "Patient updated", Toast.LENGTH_SHORT).show();
                        finish();
                    })
                    .addOnFailureListener(e ->
                            Toast.makeText(this,
                                    "Update failed: " + e.getMessage(),
                                    Toast.LENGTH_SHORT).show());
        } else {
            data.put("createdAt", System.currentTimeMillis());
            patientsRef.add(data)
                    .addOnSuccessListener(ref -> {
                        Toast.makeText(this,
                                "Patient added", Toast.LENGTH_SHORT).show();
                        finish();
                    })
                    .addOnFailureListener(e ->
                            Toast.makeText(this,
                                    "Failed to add: " + e.getMessage(),
                                    Toast.LENGTH_SHORT).show());
        }
    }
}