package com.namah.pawconnect;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.*;

import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.TimeUnit;

public class HealthRecordsActivity extends AppCompatActivity {

    private RecyclerView rvHealthRecords;
    private FloatingActionButton fabAddRecord;
    private List<HealthModel> healthList;
    private HealthAdapter adapter;

    private String username="", petId="";
    private DatabaseReference healthRef;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_health_records);

        rvHealthRecords = findViewById(R.id.rvHealthRecords);
        fabAddRecord = findViewById(R.id.fabAddRecord);

        petId = getIntent().getStringExtra("petId");

        if(petId==null){
            Toast.makeText(this,"Pet missing",Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        setupRecycler();
        loadUserAndFirebase();

        fabAddRecord.setOnClickListener(v -> showHealthDialog(null));

        // Launch MapsActivity to find nearby hospitals
        findViewById(R.id.btnFindHospitals).setOnClickListener(v -> {
            Intent intent = new Intent(HealthRecordsActivity.this, MapsActivity.class);
            startActivity(intent);
        });

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
    }

    private void setupRecycler(){
        healthList = new ArrayList<>();
        rvHealthRecords.setLayoutManager(new LinearLayoutManager(this));
        adapter = new HealthAdapter();
        rvHealthRecords.setAdapter(adapter);
    }

    private void loadUserAndFirebase(){

        AWSMobileClient.getInstance().getUserAttributes(
                new com.amazonaws.mobile.client.Callback<Map<String,String>>() {

                    @Override
                    public void onResult(Map<String, String> attributes) {

                        username = attributes.get("custom:username");

                        runOnUiThread(() -> {

                            healthRef = FirebaseDatabase.getInstance()
                                    .getReference("Pets")
                                    .child(username)
                                    .child(petId)
                                    .child("health");

                            loadHealthData();
                        });
                    }

                    @Override public void onError(Exception e) {}
                });
    }

    private void loadHealthData(){

        healthRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                healthList.clear();

                for(DataSnapshot ds: snapshot.getChildren()){

                    String id = ds.getKey();
                    String name = ds.child("vaccineName").getValue(String.class);
                    String date = ds.child("date").getValue(String.class);
                    String doctor = ds.child("doctor").getValue(String.class);

                    healthList.add(new HealthModel(id,name,date,"Completed",doctor));
                }

                adapter.notifyDataSetChanged();
            }

            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void showHealthDialog(HealthModel existingModel){

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_add_health_record,null);
        AlertDialog dialog = new AlertDialog.Builder(this).setView(dialogView).create();

        TextInputEditText etName = dialogView.findViewById(R.id.etVaccineName);
        TextInputEditText etDate = dialogView.findViewById(R.id.etVaccineDate);
        TextInputEditText etDoctor = dialogView.findViewById(R.id.etDoctorName);
        MaterialButton btnConfirm = dialogView.findViewById(R.id.btnAddRecordConfirm);

        etDate.setOnClickListener(v -> {
            Calendar calendar = Calendar.getInstance();
            new DatePickerDialog(this,(view,year,month,day)->{
                String date = String.format(Locale.getDefault(),
                        "%02d %s %d", day, getMonth(month), year);
                etDate.setText(date);
            },
                    calendar.get(Calendar.YEAR),
                    calendar.get(Calendar.MONTH),
                    calendar.get(Calendar.DAY_OF_MONTH)).show();
        });

        btnConfirm.setOnClickListener(v -> {

            String name = etName.getText().toString();
            String date = etDate.getText().toString();
            String doctor = etDoctor.getText().toString();

            if(name.isEmpty() || date.isEmpty()){
                Toast.makeText(this,"Fill required fields",Toast.LENGTH_SHORT).show();
                return;
            }

            String id = healthRef.push().getKey();
            if(id==null) return;

            HashMap<String,Object> map = new HashMap<>();
            map.put("vaccineName",name);
            map.put("date",date);
            map.put("doctor",doctor);
            map.put("status","Completed");

            healthRef.child(id).setValue(map);

            // 🔔 VACCINE REMINDER (1 DAY BEFORE 9AM)
            scheduleVaccineReminder(id, name, date);

            dialog.dismiss();
        });

        dialog.show();
    }

    private void scheduleVaccineReminder(String id, String vaccineName, String date){

        try{
            SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy",Locale.getDefault());
            Date vaccineDate = sdf.parse(date);

            Calendar cal = Calendar.getInstance();
            cal.setTime(vaccineDate);
            cal.add(Calendar.DAY_OF_MONTH,-1);
            cal.set(Calendar.HOUR_OF_DAY,9);
            cal.set(Calendar.MINUTE,0);

            long triggerTime = cal.getTimeInMillis();
            long delay = triggerTime - System.currentTimeMillis();

            if(delay < 0){
                delay = 60 * 1000;
            }

            Data data = new Data.Builder()
                    .putString("title","Vaccination Reminder 🐾")
                    .putString("message",vaccineName + " is due tomorrow")
                    .build();

            OneTimeWorkRequest request =
                    new OneTimeWorkRequest.Builder(ReminderWorker.class)
                            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                            .setInputData(data)
                            .build();

            WorkManager.getInstance(this)
                    .enqueueUniqueWork(
                            "vaccine_reminder_" + id,
                            ExistingWorkPolicy.REPLACE,
                            request
                    );

        }catch(Exception e){
            e.printStackTrace();
        }
    }

    private String getMonth(int m){
        String[] months={"Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec"};
        return months[m];
    }

    class HealthModel{
        String id,name,date,status,doctor;
        HealthModel(String id,String name,String date,String status,String doctor){
            this.id=id;
            this.name=name;
            this.date=date;
            this.status=status;
            this.doctor=doctor;
        }
    }

    class HealthAdapter extends RecyclerView.Adapter<HealthAdapter.VH>{

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType){
            View v=getLayoutInflater().inflate(R.layout.item_health_record,parent,false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h,int pos){
            HealthModel m = healthList.get(pos);
            h.tvName.setText(m.name);
            h.tvDate.setText(m.date+" • "+m.doctor);
        }

        @Override public int getItemCount(){ return healthList.size(); }

        class VH extends RecyclerView.ViewHolder{
            TextView tvName,tvDate;
            VH(View v){
                super(v);
                tvName=v.findViewById(R.id.tvVaccineName);
                tvDate=v.findViewById(R.id.tvVaccineDate);
            }
        }
    }
}
