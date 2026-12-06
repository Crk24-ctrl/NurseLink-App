package com.example.nurselink;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import java.util.HashMap;
import java.util.Map;

public class BackupManager {

    private static final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public static void backupAllPatients(String nurseId,
                                         Runnable onSuccess,
                                         Runnable onFailure) {
        db.collection("nurses")
                .document(nurseId)
                .collection("patients")
                .get()
                .addOnSuccessListener(snapshots -> {
                    for (QueryDocumentSnapshot doc : snapshots) {
                        Patient p = doc.toObject(Patient.class);
                        p.setId(doc.getId());
                        backupPatient(p, nurseId);
                    }
                    if (onSuccess != null) onSuccess.run();
                })
                .addOnFailureListener(e -> {
                    if (onFailure != null) onFailure.run();
                });
    }

    private static void backupPatient(Patient patient, String nurseId) {
        if (patient == null || patient.getId() == null) return;

        Map<String, Object> backup = new HashMap<>();
        backup.put("name",       EncryptionManager.decrypt(patient.getName()));
        backup.put("age",        patient.getAge());
        backup.put("gender",     EncryptionManager.decrypt(patient.getGender()));
        backup.put("roomBed",    patient.getRoomBed());
        backup.put("condition",  EncryptionManager.decrypt(patient.getCondition()));
        backup.put("patientId",  patient.getId());
        backup.put("nurseId",    nurseId);
        backup.put("backedUpAt", System.currentTimeMillis());

        String docId = patient.getId() + "_" + System.currentTimeMillis();
        db.collection("backups")
                .document(nurseId)
                .collection("patients")
                .document(docId)
                .set(backup);
    }
}