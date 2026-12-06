package com.example.nurselink;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;
import java.util.ArrayList;
import java.util.List;

public class PatientListActivity extends AppCompatActivity {

    FirebaseAuth         auth;
    CollectionReference  patientsRef;
    ListenerRegistration registration;

    List<Patient> allPatients = new ArrayList<>();
    PatientAdapter adapter;

    RecyclerView        recyclerView;
    TextInputEditText   searchInput;
    TextView            emptyView;
    ProgressBar         progressBar;
    Button              btnAddPatient, btnBack;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_patient_list);

        auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        String uid = auth.getCurrentUser().getUid();
        patientsRef = FirebaseFirestore.getInstance()
                .collection("nurses").document(uid).collection("patients");

        recyclerView  = findViewById(R.id.recycler_patients);
        searchInput   = findViewById(R.id.search_input);
        emptyView     = findViewById(R.id.text_empty);
        progressBar   = findViewById(R.id.progress_bar);
        btnAddPatient = findViewById(R.id.btn_add_patient);
        btnBack       = findViewById(R.id.btn_back);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new PatientAdapter(this::onPatientClick, this::onPatientDeleteClick);
        recyclerView.setAdapter(adapter);

        btnAddPatient.setOnClickListener(v ->
                startActivity(new Intent(this, AddEditPatientActivity.class)));

        btnBack.setOnClickListener(v -> {
            startActivity(new Intent(this, HomeActivity.class));
            finish();
        });

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {
                applyFilter(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        progressBar.setVisibility(View.VISIBLE);
        registration = patientsRef.addSnapshotListener((snapshots, error) -> {
            progressBar.setVisibility(View.GONE);
            if (error != null) {
                Toast.makeText(this, "Failed to load patients",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            allPatients.clear();
            if (snapshots != null) {
                for (QueryDocumentSnapshot doc : snapshots) {
                    Patient p = doc.toObject(Patient.class);
                    p.setId(doc.getId());
                    allPatients.add(p);
                }
            }
            applyFilter(searchInput.getText() != null
                    ? searchInput.getText().toString() : "");
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (registration != null) {
            registration.remove();
            registration = null;
        }
    }

    // Search by name, ID or room
    private void applyFilter(String query) {
        List<Patient> filtered;
        if (TextUtils.isEmpty(query)) {
            filtered = allPatients;
        } else {
            String q = query.trim().toLowerCase();
            filtered = new ArrayList<>();
            for (Patient p : allPatients) {
                String decryptedName = EncryptionManager.decrypt(p.getName());
                boolean nameMatch = decryptedName != null &&
                        decryptedName.toLowerCase().contains(q);
                boolean idMatch   = p.getId() != null &&
                        p.getId().toLowerCase().contains(q);
                boolean roomMatch = p.getRoomBed() != null &&
                        p.getRoomBed().toLowerCase().contains(q);
                if (nameMatch || idMatch || roomMatch) filtered.add(p);
            }
        }
        adapter.updateData(filtered);
        emptyView.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        recyclerView.setVisibility(filtered.isEmpty() ? View.GONE : View.VISIBLE);
    }

    // Tap patient → open dashboard
    private void onPatientClick(Patient patient) {
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_PATIENT_ID, patient.getId());
        startActivity(intent);
    }

    // Long press → edit patient details
    private void onPatientDeleteClick(Patient patient) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_patient)
                .setMessage(getString(R.string.delete_patient_confirm_message,
                        EncryptionManager.decrypt(patient.getName())))
                .setPositiveButton(R.string.delete, (dialog, which) ->
                        patientsRef.document(patient.getId()).delete()
                                .addOnFailureListener(e -> Toast.makeText(this,
                                        "Delete failed", Toast.LENGTH_SHORT).show()))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}