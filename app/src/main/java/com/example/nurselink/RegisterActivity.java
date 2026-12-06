package com.example.nurselink;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class RegisterActivity extends AppCompatActivity {

    private FirebaseAuth      mAuth;
    private FirebaseFirestore db;

    private EditText etFullName, etEmail, etPassword, etConfirmPassword;
    private TextView tvError;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        mAuth = FirebaseAuth.getInstance();
        db    = FirebaseFirestore.getInstance();

        etFullName        = findViewById(R.id.etFullName);
        etEmail           = findViewById(R.id.etEmail);
        etPassword        = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        tvError           = findViewById(R.id.tvError);

        Button btnRegister = findViewById(R.id.btnRegister);
        if (btnRegister != null) {
            btnRegister.setOnClickListener(v -> register());
        }

        TextView tvLogin = findViewById(R.id.tvLogin);
        if (tvLogin != null) {
            tvLogin.setOnClickListener(v -> {
                startActivity(new Intent(this, LoginActivity.class));
                finish();
            });
        }
    }

    private void register() {
        String fullName = etFullName.getText().toString().trim();
        String email    = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        String confirm  = etConfirmPassword.getText().toString().trim();

        if (fullName.isEmpty()) {
            tvError.setText("Full name is required");
            return;
        }
        if (email.isEmpty()) {
            tvError.setText("Email is required");
            return;
        }
        if (password.isEmpty()) {
            tvError.setText("Password is required");
            return;
        }
        if (password.length() < 6) {
            tvError.setText("Password must be at least 6 characters");
            return;
        }
        if (!password.equals(confirm)) {
            tvError.setText("Passwords do not match");
            return;
        }

        tvError.setText("Creating account...");

        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    if (result.getUser() == null) {
                        tvError.setText("Registration failed — please try again");
                        return;
                    }
                    String uid = result.getUser().getUid();

                    Map<String, Object> nurse = new HashMap<>();
                    nurse.put("name",             fullName);
                    nurse.put("email",            email);
                    nurse.put("role",             "nurse");
                    nurse.put("assignedPatients", new ArrayList<>());
                    nurse.put("createdAt",        System.currentTimeMillis());

                    db.collection("nurses")
                            .document(uid)
                            .set(nurse)
                            .addOnSuccessListener(v -> {
                                startActivity(new Intent(this, HomeActivity.class));
                                finish();
                            })
                            .addOnFailureListener(e ->
                                    tvError.setText("Profile save failed: " + e.getMessage()));
                })
                .addOnFailureListener(e ->
                        tvError.setText("Registration failed: " + e.getMessage()));
    }
}