package com.namah.pawconnect;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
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
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.*;

import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.TimeUnit;

public class VetAppointmentsActivity extends AppCompatActivity {


    private RecyclerView rvVetAppointments;
    private ImageView btnBack;
    private FloatingActionButton fabBookVet;

    // TOP CARD
    private TextView tvNextVet, tvNextTime, tvLocation;

    private List<VetModel> vetList;
    private VetAdapter adapter;

    private String username="", petId="";
    private DatabaseReference vetRef;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_vet_appointments);

        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        btnBack = findViewById(R.id.btnBack);
        rvVetAppointments = findViewById(R.id.rvVetAppointments);
        fabBookVet = findViewById(R.id.fabBookVet);

        tvNextVet = findViewById(R.id.tvNextVet);
        tvNextTime = findViewById(R.id.tvNextTime);
        tvLocation = findViewById(R.id.tvLocation);

        updateUI();

        btnBack.setOnClickListener(v -> finish());
        fabBookVet.setEnabled(false);

        // petId from home
        petId = getIntent().getStringExtra("petId");

        if(petId==null){
            Toast.makeText(this, LanguageManager.getString(this, R.string.en_error_user_data_missing, R.string.hi_error_user_data_missing, R.string.mr_error_user_data_missing), Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        setupRecycler();
        loadUserAndFirebase();

        fabBookVet.setOnClickListener(v -> showAddAppointmentDialog());
    }

    private void updateUI() {
        TextView tvLabel = findViewById(R.id.tvAppointmentsLabel);
        if (tvLabel != null) tvLabel.setText(LanguageManager.getString(this, R.string.en_vet_appointments, R.string.hi_vet_appointments, R.string.mr_vet_appointments));
        
        TextView tvNextVisitLabel = findViewById(R.id.tvNextVisitLabel);
        if (tvNextVisitLabel != null) tvNextVisitLabel.setText(LanguageManager.getString(this, R.string.en_next_visit, R.string.hi_next_visit, R.string.mr_next_visit));
    }

    private void setupRecycler(){
        vetList = new ArrayList<>();
        rvVetAppointments.setLayoutManager(new LinearLayoutManager(this));
        adapter = new VetAdapter();
        rvVetAppointments.setAdapter(adapter);
    }

    // 🔥 LOAD USER + FIREBASE
    private void loadUserAndFirebase(){

        AWSMobileClient.getInstance().getUserAttributes(
                new com.amazonaws.mobile.client.Callback<Map<String,String>>() {

                    @Override
                    public void onResult(Map<String, String> attributes) {

                        username = attributes.get("custom:username");

                        runOnUiThread(() -> {

                            if(username!=null){

                                vetRef = FirebaseDatabase.getInstance()
                                        .getReference("Pets")
                                        .child(username)
                                        .child(petId)
                                        .child("vet");

                                loadVetData();
                                fabBookVet.setEnabled(true);

                            }else{
                                Toast.makeText(VetAppointmentsActivity.this,
                                        LanguageManager.getString(VetAppointmentsActivity.this, R.string.en_error_user_data_missing, R.string.hi_error_user_data_missing, R.string.mr_error_user_data_missing), Toast.LENGTH_LONG).show();
                            }
                        });
                    }

                    @Override public void onError(Exception e) {}
                });
    }

    // 🔥 LOAD + STATUS + NEXT VISIT
    private void loadVetData(){

        vetRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                vetList.clear();

                String nextDoctor = LanguageManager.getString(VetAppointmentsActivity.this, R.string.en_no_visit, R.string.hi_no_visit, R.string.mr_no_visit);
                String nextTime="--";
                String nextLocation="--";
                long nearest=Long.MAX_VALUE;
                long now=System.currentTimeMillis();

                for(DataSnapshot ds: snapshot.getChildren()){

                    String id = ds.getKey();
                    String doctor = ds.child("doctor").getValue(String.class);
                    String date = ds.child("date").getValue(String.class);
                    String time = ds.child("time").getValue(String.class);
                    String reason = ds.child("reason").getValue(String.class);
                    String location = ds.child("location").getValue(String.class);

                    String status = getStatusFromDateTime(date,time);

                    // update status realtime
                    vetRef.child(id).child("status").setValue(status);

                    vetList.add(new VetModel(
                            id,
                            doctor!=null?doctor:"",
                            date!=null?date:"",
                            time!=null?time:"",
                            reason!=null?reason:"",
                            location!=null?location:"",
                            status
                    ));

                    // 🔥 NEXT VISIT FINDER
                    long visitMillis = convertToMillis(date,time);

                    if(visitMillis>=now && visitMillis<nearest){
                        nearest=visitMillis;
                        nextDoctor=doctor;
                        nextTime=date+" • "+time;
                        nextLocation=location;
                    }
                }

                adapter.notifyDataSetChanged();

                // update top card
                tvNextVet.setText(nextDoctor);
                tvNextTime.setText(nextTime);
                tvLocation.setText(nextLocation!=null?nextLocation:"");
            }

            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    // 🔥 STATUS CHECK
    private String getStatusFromDateTime(String date,String time){
        try{
            if(date==null || time==null) return "Upcoming";

            Calendar now = Calendar.getInstance();

            SimpleDateFormat df = new SimpleDateFormat("dd MMM",Locale.getDefault());
            Date d = df.parse(date);

            if(d==null) return "Upcoming";

            Calendar cal = Calendar.getInstance();
            cal.setTime(d);
            cal.set(Calendar.YEAR,now.get(Calendar.YEAR));

            SimpleDateFormat tf = new SimpleDateFormat("hh:mm a",Locale.getDefault());
            Date t = tf.parse(time);

            if(t!=null){
                Calendar tc = Calendar.getInstance();
                tc.setTime(t);
                cal.set(Calendar.HOUR_OF_DAY,tc.get(Calendar.HOUR_OF_DAY));
                cal.set(Calendar.MINUTE,tc.get(Calendar.MINUTE));
            }

            if(cal.before(now)) return "Completed";
            else return "Upcoming";

        }catch(Exception e){
            return "Upcoming";
        }
    }

    // convert millis
    private long convertToMillis(String date,String time){
        try{
            SimpleDateFormat df=new SimpleDateFormat("dd MMM",Locale.getDefault());
            SimpleDateFormat tf=new SimpleDateFormat("hh:mm a",Locale.getDefault());

            Date d=df.parse(date);
            Date t=tf.parse(time);

            if(d==null||t==null) return 0;

            Calendar now=Calendar.getInstance();
            Calendar cal=Calendar.getInstance();

            cal.setTime(d);
            cal.set(Calendar.YEAR,now.get(Calendar.YEAR));

            Calendar tc=Calendar.getInstance();
            tc.setTime(t);

            cal.set(Calendar.HOUR_OF_DAY,tc.get(Calendar.HOUR_OF_DAY));
            cal.set(Calendar.MINUTE,tc.get(Calendar.MINUTE));

            return cal.getTimeInMillis();

        }catch(Exception e){return 0;}
    }

    // 🔥 ADD APPOINTMENT
    private void showAddAppointmentDialog(){

        View view=getLayoutInflater().inflate(R.layout.dialog_add_vet_appointment,null);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(view).create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        TextView tvDialogTitle = view.findViewById(R.id.tvDialogTitle);
        if (tvDialogTitle != null) tvDialogTitle.setText(LanguageManager.getString(this, R.string.en_book_appointment, R.string.hi_book_appointment, R.string.mr_book_appointment));

        TextInputEditText etDoctor=view.findViewById(R.id.etDoctorName);
        TextInputEditText etDate=view.findViewById(R.id.etApptDate);
        TextInputEditText etTime=view.findViewById(R.id.etApptTime);
        TextInputEditText etReason=view.findViewById(R.id.etApptReason);
        TextInputEditText etLocation=view.findViewById(R.id.etClinicLocation);
        com.google.android.material.button.MaterialButton btnConfirm = view.findViewById(R.id.btnConfirmAppt);

        // Hints
        if (etDoctor != null) {
            View p = (View) etDoctor.getParent().getParent();
            if (p instanceof com.google.android.material.textfield.TextInputLayout) ((com.google.android.material.textfield.TextInputLayout)p).setHint(LanguageManager.getString(this, R.string.en_doctor_name, R.string.hi_doctor_name, R.string.mr_doctor_name));
        }
        if (etReason != null) {
            View p = (View) etReason.getParent().getParent();
            if (p instanceof com.google.android.material.textfield.TextInputLayout) ((com.google.android.material.textfield.TextInputLayout)p).setHint(LanguageManager.getString(this, R.string.en_reason, R.string.hi_reason, R.string.mr_reason));
        }
        if (etLocation != null) {
            View p = (View) etLocation.getParent().getParent();
            if (p instanceof com.google.android.material.textfield.TextInputLayout) ((com.google.android.material.textfield.TextInputLayout)p).setHint(LanguageManager.getString(this, R.string.en_location, R.string.hi_location, R.string.mr_location));
        }
        if (btnConfirm != null) btnConfirm.setText(LanguageManager.getString(this, R.string.en_confirm, R.string.hi_confirm, R.string.mr_confirm));

        etDate.setOnClickListener(v->{
            Calendar c=Calendar.getInstance();
            new DatePickerDialog(this,(d,y,m,day)->{
                String date=String.format(Locale.getDefault(),"%02d %s",day,getMonth(m));
                etDate.setText(date);
            },c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).show();
        });

        etTime.setOnClickListener(v->{
            Calendar c=Calendar.getInstance();
            new TimePickerDialog(this,(tp,h,min)->{
                String ampm=(h<12)?"AM":"PM";
                int hr=(h>12)?h-12:(h==0?12:h);
                etTime.setText(String.format(Locale.getDefault(),"%02d:%02d %s",hr,min,ampm));
            },c.get(Calendar.HOUR_OF_DAY),c.get(Calendar.MINUTE),false).show();
        });

        view.findViewById(R.id.btnConfirmAppt).setOnClickListener(v->{

            String doctor=etDoctor.getText().toString();
            String date=etDate.getText().toString();
            String time=etTime.getText().toString();
            String reason=etReason.getText().toString();
            String location=etLocation.getText().toString();

            if(doctor.isEmpty()||date.isEmpty()||time.isEmpty()){
                Toast.makeText(this, LanguageManager.getString(this, R.string.en_fill_required, R.string.hi_fill_required, R.string.mr_fill_required), Toast.LENGTH_SHORT).show();
                return;
            }

            String id=vetRef.push().getKey();
            if(id==null) return;

            HashMap<String,Object> map=new HashMap<>();
            map.put("doctor",doctor);
            map.put("date",date);
            map.put("time",time);
            map.put("reason",reason);
            map.put("location",location);
            map.put("status","Upcoming");

            vetRef.child(id).setValue(map);
            long triggerTime = convertToMillis(date,time) - (6 * 60 * 60 * 1000); // 6 hrs before

            long delay = triggerTime - System.currentTimeMillis();

            Data data = new Data.Builder()
                    .putString("title", "Vet Appointment Reminder")
                    .putString("message", "Your pet has a vet visit today")
                    .build();

            OneTimeWorkRequest request =
                    new OneTimeWorkRequest.Builder(ReminderWorker.class)
                            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                            .setInputData(data)
                            .build();

            WorkManager.getInstance(this).enqueue(request);
            dialog.dismiss();
        });

        dialog.show();
    }

    private String getMonth(int m){
        String[] months={"Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec"};
        return months[m];
    }

    // MODEL
    class VetModel{
        String id,doctor,date,time,reason,location,status;
        VetModel(String id,String doctor,String date,String time,String reason,String location,String status){
            this.id=id;this.doctor=doctor;this.date=date;this.time=time;
            this.reason=reason;this.location=location;this.status=status;
        }
    }

    // ADAPTER
    class VetAdapter extends RecyclerView.Adapter<VetAdapter.VH>{

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent,int viewType){
            View v=getLayoutInflater().inflate(R.layout.item_vet_appointment,parent,false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h,int pos){

            VetModel m=vetList.get(pos);

            h.tvDoctorName.setText(m.doctor);
            h.tvAppointmentReason.setText(m.reason+" • "+m.time);
            h.tvAppointmentDate.setText(m.date);
            h.tvStatus.setText(m.status);

            if(m.status.equalsIgnoreCase("Upcoming"))
                h.tvStatus.setTextColor(getResources().getColor(R.color.paw_orange));
            else
                h.tvStatus.setTextColor(getResources().getColor(R.color.paw_teal));

            h.itemView.setOnLongClickListener(v -> {
                vetRef.child(m.id).removeValue();
                Toast.makeText(VetAppointmentsActivity.this, LanguageManager.getString(VetAppointmentsActivity.this, R.string.en_deleted, R.string.hi_deleted, R.string.mr_deleted), Toast.LENGTH_SHORT).show();
                return true;
            });
        }

        @Override public int getItemCount(){return vetList.size();}

        class VH extends RecyclerView.ViewHolder{
            TextView tvDoctorName,tvAppointmentReason,tvAppointmentDate,tvStatus;
            VH(View v){
                super(v);
                tvDoctorName=v.findViewById(R.id.tvDoctorName);
                tvAppointmentReason=v.findViewById(R.id.tvAppointmentReason);
                tvAppointmentDate=v.findViewById(R.id.tvAppointmentDate);
                tvStatus=v.findViewById(R.id.tvStatus);
            }
        }
    }


}
