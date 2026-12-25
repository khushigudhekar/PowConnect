package com.namah.pawconnect;

import android.app.TimePickerDialog;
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
import androidx.cardview.widget.CardView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.*;

import java.util.*;

public class FeedingHubActivity extends AppCompatActivity {

    private RecyclerView rvFeedingSchedule;
    private ImageView btnBack, btnAiNutritionist;
    private FloatingActionButton fabAddMeal;
    private ProgressBar mainProgressBar;
    private TextView tvProgressCount;

    private List<FeedingModel> feedingList;
    private FeedingAdapter adapter;

    private String username="", petId="";
    private DatabaseReference feedingRef;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_feeding_hub);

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
        btnAiNutritionist = findViewById(R.id.btnAiNutritionist);
        rvFeedingSchedule = findViewById(R.id.rvFeedingSchedule);
        fabAddMeal = findViewById(R.id.fabAddMeal);
        mainProgressBar = findViewById(R.id.mainProgressBar);
        tvProgressCount = findViewById(R.id.tvProgressCount);

        updateUIStrings();

        btnBack.setOnClickListener(v -> finish());
        fabAddMeal.setEnabled(false);

        // 🔥 petId from home fragment
        petId = getIntent().getStringExtra("petId");

        if(petId==null){
            Toast.makeText(this, LanguageManager.getString(this, R.string.en_error_user_data_missing, R.string.hi_error_user_data_missing, R.string.mr_error_user_data_missing), Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        setupRecycler();
        loadUserAndFirebase();

        fabAddMeal.setOnClickListener(v -> showAddMealDialog());
        btnAiNutritionist.setOnClickListener(v -> {
            Intent intent = new Intent(this, AiNutritionistActivity.class);
            intent.putExtra("petId", petId);
            startActivity(intent);
        });
    }

    private void updateUIStrings() {
        TextView tvLabel = findViewById(R.id.tvFeedingLabel);
        if (tvLabel != null) tvLabel.setText(LanguageManager.getString(this, R.string.en_hungry_meter, R.string.hi_hungry_meter, R.string.mr_hungry_meter));

        TextView tvDailyProgress = findViewById(R.id.tvDailyProgressLabel);
        if (tvDailyProgress != null) tvDailyProgress.setText(LanguageManager.getString(this, R.string.en_home_subtitle, R.string.hi_home_subtitle, R.string.mr_home_subtitle)); // Reusing similar string

        TextView tvMealsCompleted = findViewById(R.id.tvMealsCompletedLabel);
        if (tvMealsCompleted != null) tvMealsCompleted.setText(LanguageManager.getString(this, R.string.en_all_meals_done, R.string.hi_all_meals_done, R.string.mr_all_meals_done));

        TextView tvTodaysMeals = findViewById(R.id.tvTodaysMealsLabel);
        if (tvTodaysMeals != null) tvTodaysMeals.setText(LanguageManager.getString(this, R.string.en_hungry_meter, R.string.hi_hungry_meter, R.string.mr_hungry_meter));
    }

    private void setupRecycler(){
        feedingList = new ArrayList<>();
        rvFeedingSchedule.setLayoutManager(new LinearLayoutManager(this));
        adapter = new FeedingAdapter();
        rvFeedingSchedule.setAdapter(adapter);
    }

    // 🔥 LOAD USERNAME + FIREBASE PATH
    private void loadUserAndFirebase(){

        AWSMobileClient.getInstance().getUserAttributes(
                new com.amazonaws.mobile.client.Callback<Map<String,String>>() {

                    @Override
                    public void onResult(Map<String, String> attributes) {

                        username = attributes.get("custom:username");

                        runOnUiThread(() -> {

                            if(username!=null){

                                feedingRef = FirebaseDatabase.getInstance()
                                        .getReference("Pets")
                                        .child(username)
                                        .child(petId)
                                        .child("feeding");

                                loadFeedingData();
                                fabAddMeal.setEnabled(true);

                            }else{
                                Toast.makeText(FeedingHubActivity.this,
                                        LanguageManager.getString(FeedingHubActivity.this, R.string.en_error_user_data_missing, R.string.hi_error_user_data_missing, R.string.mr_error_user_data_missing), Toast.LENGTH_LONG).show();
                            }

                        });
                    }

                    @Override public void onError(Exception e) {}
                });
    }

    // 🔥 LOAD FEEDING
    private void loadFeedingData(){

        feedingRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                feedingList.clear();

                for(DataSnapshot ds: snapshot.getChildren()){

                    String id = ds.getKey();
                    String name = ds.child("mealName").getValue(String.class);
                    String time = ds.child("mealTime").getValue(String.class);
                    String details = ds.child("mealDetails").getValue(String.class);
                    Boolean fed = ds.child("fed").getValue(Boolean.class);

                    feedingList.add(new FeedingModel(
                            id,
                            name!=null?name:"",
                            time!=null?time:"",
                            details!=null?details:"",
                            fed!=null && fed
                    ));
                }

                adapter.notifyDataSetChanged();
                updateProgress();
            }

            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    // 🔥 ADD MEAL
    private void showAddMealDialog(){

        if(feedingRef==null){
            Toast.makeText(this, LanguageManager.getString(this, R.string.en_uploading, R.string.hi_uploading, R.string.mr_uploading), Toast.LENGTH_SHORT).show();
            return;
        }

        View view = getLayoutInflater().inflate(R.layout.dialog_add_meal,null);
        AlertDialog dialog = new AlertDialog.Builder(this).setView(view).create();
        
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        TextView tvTitle = view.findViewById(R.id.tvDialogTitle);
        if (tvTitle != null) tvTitle.setText(LanguageManager.getString(this, R.string.en_confirm, R.string.hi_confirm, R.string.mr_confirm));

        TextInputEditText etMealName=view.findViewById(R.id.etMealName);
        TextInputEditText etMealTime=view.findViewById(R.id.etMealTime);
        TextInputEditText etMealDetails=view.findViewById(R.id.etMealDetails);
        com.google.android.material.button.MaterialButton btnConfirm = view.findViewById(R.id.btnAddMealConfirm);

        // Hints
        setHint(etMealName, R.string.en_ad_title, R.string.hi_ad_title, R.string.mr_ad_title);
        setHint(etMealTime, R.string.en_memory_date_hint, R.string.hi_memory_date_hint, R.string.mr_memory_date_hint);
        setHint(etMealDetails, R.string.en_description, R.string.hi_description, R.string.mr_description);
        
        if (btnConfirm != null) btnConfirm.setText(LanguageManager.getString(this, R.string.en_confirm, R.string.hi_confirm, R.string.mr_confirm));

        etMealTime.setOnClickListener(v->{
            Calendar c=Calendar.getInstance();
            new TimePickerDialog(this,(tp,h,m)->{
                String ampm=(h<12)?"AM":"PM";
                int hr=(h>12)?h-12:(h==0?12:h);
                etMealTime.setText(String.format(Locale.getDefault(),"%02d:%02d %s",hr,m,ampm));
            },c.get(Calendar.HOUR_OF_DAY),c.get(Calendar.MINUTE),false).show();
        });

        view.findViewById(R.id.btnAddMealConfirm).setOnClickListener(v->{

            String name=etMealName.getText().toString();
            String time=etMealTime.getText().toString();
            String details=etMealDetails.getText().toString();

            if(name.isEmpty()||time.isEmpty()){
                Toast.makeText(this, LanguageManager.getString(this, R.string.en_fill_required, R.string.hi_fill_required, R.string.mr_fill_required), Toast.LENGTH_SHORT).show();
                return;
            }

            String id=feedingRef.push().getKey();
            if(id==null) return;

            HashMap<String,Object> map=new HashMap<>();
            map.put("mealName",name);
            map.put("mealTime",time);
            map.put("mealDetails",details);
            map.put("fed",false);

            feedingRef.child(id).setValue(map);
            dialog.dismiss();
        });

        dialog.show();
    }

    private void setHint(TextInputEditText et, int en, int hi, int mr) {
        if (et != null) {
            View parent = (View) et.getParent().getParent();
            if (parent instanceof com.google.android.material.textfield.TextInputLayout) {
                ((com.google.android.material.textfield.TextInputLayout) parent).setHint(LanguageManager.getString(this, en, hi, mr));
            }
        }
    }

    // 🔥 PROGRESS
    private void updateProgress(){
        int total=feedingList.size();
        int fed=0;
        for(FeedingModel m:feedingList) if(m.isFed) fed++;

        tvProgressCount.setText(fed+" of "+total);
        mainProgressBar.setProgress(total>0?(fed*100)/total:0);
    }

    // 🔥 MODEL
    class FeedingModel{
        String id,mealName,mealTime,mealDetails;
        boolean isFed;

        FeedingModel(String id,String mealName,String mealTime,String mealDetails,boolean fed){
            this.id=id; this.mealName=mealName; this.mealTime=mealTime; this.mealDetails=mealDetails; this.isFed=fed;
        }
    }

    // 🔥 ADAPTER
    class FeedingAdapter extends RecyclerView.Adapter<FeedingAdapter.VH>{

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent,int viewType){
            View v=getLayoutInflater().inflate(R.layout.item_feeding_schedule,parent,false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h,int pos){

            FeedingModel m=feedingList.get(pos);

            h.tvMealName.setText(m.mealName);
            h.tvMealTime.setText(m.mealTime+" • "+m.mealDetails);

            if(m.isFed){
                h.btnLog.setText("FED");
                h.btnLog.setEnabled(false);
                h.btnLog.setAlpha(0.5f);
            }else{
                h.btnLog.setText("LOG");
                h.btnLog.setEnabled(true);
                h.btnLog.setAlpha(1f);
            }

            h.btnLog.setOnClickListener(v ->
                    feedingRef.child(m.id).child("fed").setValue(true));

            h.btnDelete.setOnClickListener(v -> {
                feedingRef.child(m.id).removeValue();
                Toast.makeText(FeedingHubActivity.this, LanguageManager.getString(FeedingHubActivity.this, R.string.en_deleted, R.string.hi_deleted, R.string.mr_deleted), Toast.LENGTH_SHORT).show();
            });
        }

        @Override public int getItemCount(){ return feedingList.size(); }

        class VH extends RecyclerView.ViewHolder{
            TextView tvMealName,tvMealTime;
            MaterialButton btnLog;
            ImageView btnDelete;

            VH(View v){
                super(v);
                tvMealName=v.findViewById(R.id.tvMealName);
                tvMealTime=v.findViewById(R.id.tvMealTime);
                btnLog=v.findViewById(R.id.btnLog);
                btnDelete=v.findViewById(R.id.btnDelete);
            }
        }
    }
}
