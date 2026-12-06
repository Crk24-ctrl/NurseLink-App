package com.example.nurselink;

import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class AssessmentActivity extends AppCompatActivity {

    public static final String EXTRA_PATIENT_ID   = "patient_id";
    public static final String EXTRA_PATIENT_NAME = "patient_name";

    private FirebaseFirestore    db;
    private String               nurseId, patientId;
    private LinearLayout         llAssessments;
    private EditText             etNote;
    private ListenerRegistration registration;
    private final SimpleDateFormat sdf =
            new SimpleDateFormat("MMM dd HH:mm", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_assessment);

        db        = FirebaseFirestore.getInstance();
        nurseId   = FirebaseAuth.getInstance().getCurrentUser().getUid();
        patientId = getIntent().getStringExtra(EXTRA_PATIENT_ID);
        String name = getIntent().getStringExtra(EXTRA_PATIENT_NAME);

        TextView tvTitle = findViewById(R.id.tvAssessmentTitle);
        tvTitle.setText("Assessment — " + name);

        etNote        = findViewById(R.id.etAssessmentNote);
        llAssessments = findViewById(R.id.llAssessments);

        findViewById(R.id.btnSaveAssessment).setOnClickListener(v -> saveNote());
        findViewById(R.id.btnAssessmentBack).setOnClickListener(v -> finish());
    }

    @Override
    protected void onStart() {
        super.onStart();
        loadAssessments();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (registration != null) registration.remove();
    }

    private void saveNote() {
        String note = etNote.getText().toString().trim();
        if (note.isEmpty()) {
            Toast.makeText(this, "Write a note first", Toast.LENGTH_SHORT).show();
            return;
        }

        Map<String, Object> assessment = new HashMap<>();
        assessment.put("note",      note);
        assessment.put("nurseId",   nurseId);
        assessment.put("timestamp", System.currentTimeMillis());

        db.collection("nurses").document(nurseId)
                .collection("patients").document(patientId)
                .collection("assessments")
                .add(assessment)
                .addOnSuccessListener(ref -> {
                    etNote.setText("");
                    Toast.makeText(this, "Note saved", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Save failed: " + e.getMessage(),
                                Toast.LENGTH_SHORT).show());
    }

    private void loadAssessments() {
        registration = db.collection("nurses").document(nurseId)
                .collection("patients").document(patientId)
                .collection("assessments")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(30)
                .addSnapshotListener((snapshots, error) -> {
                    if (snapshots == null) return;
                    llAssessments.removeAllViews();
                    if (snapshots.isEmpty()) {
                        TextView empty = new TextView(this);
                        empty.setText("No notes yet — write the first assessment");
                        empty.setTextSize(13);
                        empty.setTextColor(android.graphics.Color.parseColor("#888888"));
                        empty.setPadding(0, 8, 0, 8);
                        llAssessments.addView(empty);
                        return;
                    }
                    for (QueryDocumentSnapshot doc : snapshots) {
                        String note = doc.getString("note");
                        Long   ts   = doc.getLong("timestamp");
                        addNoteRow(note, ts);
                    }
                });
    }

    private void addNoteRow(String note, Long ts) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, 10, 0, 10);

        TextView time = new TextView(this);
        time.setText(ts != null ? sdf.format(new Date(ts)) : "--");
        time.setTextSize(11);
        time.setTextColor(android.graphics.Color.parseColor("#888888"));

        TextView txt = new TextView(this);
        txt.setText(note);
        txt.setTextSize(13);
        txt.setTextColor(android.graphics.Color.parseColor("#111111"));
        txt.setPadding(0, 4, 0, 0);

        android.view.View divider = new android.view.View(this);
        divider.setBackgroundColor(android.graphics.Color.parseColor("#E0E0E0"));
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1);
        dp.setMargins(0, 8, 0, 0);
        divider.setLayoutParams(dp);

        row.addView(time);
        row.addView(txt);
        row.addView(divider);
        llAssessments.addView(row);
    }
}