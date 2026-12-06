package com.example.nurselink;

import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;

public class PatientAdapter extends RecyclerView.Adapter<PatientAdapter.PatientViewHolder> {

    public interface OnPatientClickListener {
        void onPatientClick(Patient patient);
    }

    public interface OnPatientDeleteListener {
        void onPatientDelete(Patient patient);
    }

    private List<Patient>             patients       = new ArrayList<>();
    private final OnPatientClickListener  clickListener;
    private final OnPatientDeleteListener deleteListener;

    public PatientAdapter(OnPatientClickListener clickListener,
                          OnPatientDeleteListener deleteListener) {
        this.clickListener  = clickListener;
        this.deleteListener = deleteListener;
    }

    public void updateData(List<Patient> newPatients) {
        this.patients = newPatients;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PatientViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_patient, parent, false);
        return new PatientViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PatientViewHolder holder, int position) {
        Patient patient = patients.get(position);

        String name      = patient.getName();
        String gender    = patient.getGender();
        String condition = patient.getCondition();

        if (holder.tvInitials != null) {
            holder.tvInitials.setText(getInitials(name));
        }

        holder.name.setText(name != null ? name : "Unknown");
        holder.details.setText(String.format("%s  ·  Age %d  ·  %s",
                gender    != null ? gender    : "--",
                patient.getAge(),
                patient.getRoomBed() != null ? patient.getRoomBed() : "--"));
        holder.condition.setText(condition != null ? condition : "");

        holder.itemView.setOnClickListener(v ->
                clickListener.onPatientClick(patient));

        holder.btnDelete.setOnClickListener(v ->
                deleteListener.onPatientDelete(patient));

        if (holder.btnEdit != null) {
            holder.btnEdit.setOnClickListener(v -> {
                Intent intent = new Intent(
                        holder.itemView.getContext(),
                        AddEditPatientActivity.class);
                intent.putExtra(AddEditPatientActivity.EXTRA_PATIENT_ID,
                        patient.getId());
                holder.itemView.getContext().startActivity(intent);
            });
        }
    }

    @Override
    public int getItemCount() {
        return patients.size();
    }

    private String getInitials(String name) {
        if (name == null || name.isEmpty()) return "?";
        String[] parts = name.trim().split(" ");
        if (parts.length >= 2)
            return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase();
        return ("" + parts[0].charAt(0)).toUpperCase();
    }

    static class PatientViewHolder extends RecyclerView.ViewHolder {
        TextView    name, details, condition, tvInitials;
        ImageButton btnDelete, btnEdit;

        PatientViewHolder(@NonNull View itemView) {
            super(itemView);
            name       = itemView.findViewById(R.id.text_patient_name);
            details    = itemView.findViewById(R.id.text_patient_details);
            condition  = itemView.findViewById(R.id.text_patient_condition);
            tvInitials = itemView.findViewById(R.id.tvPatientInitials);
            btnDelete  = itemView.findViewById(R.id.btn_delete_item);
            btnEdit    = itemView.findViewById(R.id.btn_edit_item);
        }
    }
}