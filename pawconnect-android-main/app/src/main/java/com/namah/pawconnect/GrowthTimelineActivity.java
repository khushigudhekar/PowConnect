package com.namah.pawconnect;

import android.app.DatePickerDialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.amazonaws.mobile.client.Callback;
import com.amazonaws.mobileconnectors.s3.transferutility.*;
import com.amazonaws.regions.Region;
import com.amazonaws.regions.Regions;
import com.amazonaws.services.s3.AmazonS3Client;
import com.bumptech.glide.Glide;
import com.github.vipulasri.timelineview.TimelineView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.*;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.*;

public class GrowthTimelineActivity extends AppCompatActivity {

    private static final String BUCKET_NAME = "pawconnect-profile-images";
    private static final Regions REGION = Regions.AP_SOUTH_1;

    private RecyclerView rvTimeline;
    private FloatingActionButton fabAddMemory;

    private List<TimelineModel> timelineList;
    private TimelineAdapter adapter;

    private Uri selectedImageUri;
    private ImageView ivSelectedImage;
    private View layoutPlaceholder;

    private String petId="";
    private DatabaseReference timelineRef;

    private ActivityResultLauncher<String> imagePickerLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_growth_timeline);

        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        rvTimeline = findViewById(R.id.rvTimeline);
        fabAddMemory = findViewById(R.id.fabAddMemory);

        updateUI();

        petId = getIntent().getStringExtra("petId");

        if(petId==null){
            Toast.makeText(this, LanguageManager.getString(this, R.string.en_error_user_data_missing, R.string.hi_error_user_data_missing, R.string.mr_error_user_data_missing), Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        setupRecycler();
        initImagePicker();
        loadUserAndFirebase();

        fabAddMemory.setOnClickListener(v -> showAddMemoryDialog());
    }

    private void updateUI() {
        TextView tvTitle = null;
        View header = findViewById(R.id.header);
        if (header != null) {
            tvTitle = header.findViewById(android.R.id.text1); // Trying to find title textview
            // Actually in activity_growth_timeline.xml it is a TextView inside RelativeLayout inside CardView
            // We can find it by its text if no ID
        }
        // Let's find it by layout position if no ID
        if (header instanceof androidx.cardview.widget.CardView) {
            ViewGroup vg = (ViewGroup) ((androidx.cardview.widget.CardView) header).getChildAt(0);
            for (int i = 0; i < vg.getChildCount(); i++) {
                if (vg.getChildAt(i) instanceof TextView) {
                    ((TextView) vg.getChildAt(i)).setText(LanguageManager.getString(this, R.string.en_growth_timeline, R.string.hi_growth_timeline, R.string.mr_growth_timeline));
                }
            }
        }
    }

    // IMAGE PICKER
    private void initImagePicker(){
        imagePickerLauncher =
                registerForActivityResult(
                        new ActivityResultContracts.GetContent(),
                        uri -> {
                            if(uri != null){
                                selectedImageUri = uri;

                                if(ivSelectedImage != null){
                                    ivSelectedImage.setVisibility(View.VISIBLE);
                                    if (layoutPlaceholder != null) layoutPlaceholder.setVisibility(View.GONE);

                                    Glide.with(this)
                                            .load(uri)
                                            .centerCrop()
                                            .into(ivSelectedImage);
                                }
                            }
                        });
    }

    // LOAD USER + FIREBASE PATH
    private void loadUserAndFirebase(){

        AWSMobileClient.getInstance().getUserAttributes(
                new Callback<Map<String, String>>() {

                    @Override
                    public void onResult(Map<String, String> attributes) {

                        String username = attributes.get("custom:username");

                        runOnUiThread(() -> {

                            timelineRef = FirebaseDatabase.getInstance()
                                    .getReference("Pets")
                                    .child(username)
                                    .child(petId)
                                    .child("timeline");

                            loadTimelineData();
                        });
                    }

                    @Override
                    public void onError(Exception e) {
                        runOnUiThread(() ->
                                Toast.makeText(GrowthTimelineActivity.this,
                                        LanguageManager.getString(GrowthTimelineActivity.this, R.string.en_auth_error, R.string.hi_auth_error, R.string.mr_auth_error),
                                        Toast.LENGTH_SHORT).show());
                    }
                });
    }

    // LOAD DATA
    private void loadTimelineData(){

        timelineRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                timelineList.clear();

                for(DataSnapshot ds : snapshot.getChildren()){

                    String id = ds.getKey();
                    String age = ds.child("petAge").getValue(String.class);
                    String desc = ds.child("description").getValue(String.class);
                    String imageUrl = ds.child("imageUrl").getValue(String.class);
                    Long date = ds.child("date").getValue(Long.class);

                    timelineList.add(new TimelineModel(
                            id,
                            age!=null?age:"",
                            desc!=null?desc:"",
                            imageUrl!=null?imageUrl:"",
                            date!=null?date:System.currentTimeMillis()
                    ));
                }

                Collections.sort(timelineList,(a,b)->Long.compare(b.date,a.date));
                adapter.notifyDataSetChanged();
            }

            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    // ADD MEMORY DIALOG
    private void showAddMemoryDialog() {

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_add_timeline_memory, null);
        AlertDialog dialog = new AlertDialog.Builder(this).setView(dialogView).create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        ivSelectedImage = dialogView.findViewById(R.id.ivSelectedImage);
        layoutPlaceholder = dialogView.findViewById(R.id.layoutPlaceholder);

        TextView tvDialogTitle = null; // Finding Capture Memory textview
        if (dialogView instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) ((ViewGroup) dialogView).getChildAt(0); // ScrollView -> LinearLayout
            if (vg instanceof android.widget.ScrollView) {
                vg = (ViewGroup) vg.getChildAt(0);
            }
            if (vg != null && vg.getChildAt(0) instanceof TextView) {
                ((TextView) vg.getChildAt(0)).setText(LanguageManager.getString(this, R.string.en_capture_memory, R.string.hi_capture_memory, R.string.mr_capture_memory));
            }
        }

        if (layoutPlaceholder != null && layoutPlaceholder instanceof ViewGroup) {
            ViewGroup placeholderVg = (ViewGroup) layoutPlaceholder;
            if (placeholderVg.getChildCount() > 1 && placeholderVg.getChildAt(1) instanceof TextView) {
                ((TextView) placeholderVg.getChildAt(1)).setText(LanguageManager.getString(this, R.string.en_tap_select_photo, R.string.hi_tap_select_photo, R.string.mr_tap_select_photo));
            }
        }

        TextInputEditText etPetAge = dialogView.findViewById(R.id.etPetAge);
        TextInputEditText etDesc = dialogView.findViewById(R.id.etMemoryDesc);
        TextInputEditText etDate = dialogView.findViewById(R.id.etMemoryDate);
        com.google.android.material.button.MaterialButton btnConfirm = dialogView.findViewById(R.id.btnAddMemoryConfirm);

        // Setting hints programmatically
        if (etPetAge != null) {
            View parent = (View) etPetAge.getParent().getParent();
            if (parent instanceof com.google.android.material.textfield.TextInputLayout) {
                ((com.google.android.material.textfield.TextInputLayout) parent).setHint(LanguageManager.getString(this, R.string.en_pet_age_hint, R.string.hi_pet_age_hint, R.string.mr_pet_age_hint));
            }
        }
        if (etDate != null) {
            View parent = (View) etDate.getParent().getParent();
            if (parent instanceof com.google.android.material.textfield.TextInputLayout) {
                ((com.google.android.material.textfield.TextInputLayout) parent).setHint(LanguageManager.getString(this, R.string.en_memory_date_hint, R.string.hi_memory_date_hint, R.string.mr_memory_date_hint));
            }
        }
        if (etDesc != null) {
            View parent = (View) etDesc.getParent().getParent();
            if (parent instanceof com.google.android.material.textfield.TextInputLayout) {
                ((com.google.android.material.textfield.TextInputLayout) parent).setHint(LanguageManager.getString(this, R.string.en_description, R.string.hi_description, R.string.mr_description));
            }
        }
        if (btnConfirm != null) {
            btnConfirm.setText(LanguageManager.getString(this, R.string.en_add_to_timeline, R.string.hi_add_to_timeline, R.string.mr_add_to_timeline));
        }

        long[] selectedTimestamp = {System.currentTimeMillis()};
        etDate.setText(formatDate(selectedTimestamp[0]));

        etDate.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();

            new DatePickerDialog(this,(view,year,month,day)->{
                Calendar selected = Calendar.getInstance();
                selected.set(year,month,day);
                selectedTimestamp[0] = selected.getTimeInMillis();
                etDate.setText(formatDate(selectedTimestamp[0]));
            },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)).show();
        });

        dialogView.findViewById(R.id.cardImageSelect)
                .setOnClickListener(v -> imagePickerLauncher.launch("image/*"));

        dialogView.findViewById(R.id.btnAddMemoryConfirm).setOnClickListener(v -> {

            String age = etPetAge.getText().toString();
            String desc = etDesc.getText().toString();

            if(age.isEmpty() || desc.isEmpty() || selectedImageUri==null){
                Toast.makeText(this, LanguageManager.getString(this, R.string.en_fill_all_image, R.string.hi_fill_all_image, R.string.mr_fill_all_image), Toast.LENGTH_SHORT).show();
                return;
            }

            uploadImageToS3(selectedImageUri, age, desc, selectedTimestamp[0]);
            dialog.dismiss();
        });

        dialog.show();
    }

    // UPLOAD IMAGE S3
    private void uploadImageToS3(Uri uri, String age, String desc,long date){

        File file = createTempFile(uri);
        if(file==null) return;

        AmazonS3Client s3Client = new AmazonS3Client(AWSMobileClient.getInstance());
        s3Client.setRegion(Region.getRegion(REGION));

        TransferUtility transferUtility = TransferUtility.builder()
                .context(this)
                .s3Client(s3Client)
                .build();

        String key = "timeline/" + System.currentTimeMillis()+".jpg";

        TransferObserver observer =
                transferUtility.upload(BUCKET_NAME,key,file);

        observer.setTransferListener(new TransferListener() {
            @Override
            public void onStateChanged(int id, TransferState state) {

                if(state == TransferState.COMPLETED){

                    String url = "https://"+BUCKET_NAME+
                            ".s3."+REGION.getName()+
                            ".amazonaws.com/"+key;

                    saveTimelineToFirebase(age, desc, url,date);
                }
            }

            @Override public void onProgressChanged(int id,long c,long t){}
            @Override public void onError(int id,Exception ex){
                Toast.makeText(GrowthTimelineActivity.this, LanguageManager.getString(GrowthTimelineActivity.this, R.string.en_upload_failed_msg, R.string.hi_upload_failed_msg, R.string.mr_upload_failed_msg), Toast.LENGTH_SHORT).show();
            }
        });
    }

    // SAVE FIREBASE
    private void saveTimelineToFirebase(String age,String desc,String imageUrl,long date){

        String id = timelineRef.push().getKey();
        if(id==null) return;

        Map<String,Object> map = new HashMap<>();
        map.put("petAge",age);
        map.put("description",desc);
        map.put("imageUrl",imageUrl);
        map.put("date",date);

        timelineRef.child(id).setValue(map);
    }

    private File createTempFile(Uri uri){
        try{
            InputStream in = getContentResolver().openInputStream(uri);
            File file = new File(getCacheDir(),"timeline_"+System.currentTimeMillis()+".jpg");
            FileOutputStream out = new FileOutputStream(file);

            byte[] buffer = new byte[4096];
            int len;
            while((len=in.read(buffer))!=-1){
                out.write(buffer,0,len);
            }
            in.close();
            out.close();
            return file;
        }catch(Exception e){
            return null;
        }
    }

    private void setupRecycler(){
        rvTimeline.setLayoutManager(new LinearLayoutManager(this));
        timelineList = new ArrayList<>();
        adapter = new TimelineAdapter(timelineList);
        rvTimeline.setAdapter(adapter);
    }

    private String formatDate(long timestamp){
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(timestamp);
        int day = cal.get(Calendar.DAY_OF_MONTH);
        int month = cal.get(Calendar.MONTH);
        int year = cal.get(Calendar.YEAR);
        String[] months={"Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec"};
        return day+" "+months[month]+" "+year;
    }

    static class TimelineModel{
        String id,age,desc,imageUrl;
        long date;

        TimelineModel(String id,String age,String desc,String imageUrl,long date){
            this.id=id;
            this.age=age;
            this.desc=desc;
            this.imageUrl=imageUrl;
            this.date=date;
        }
    }

    class TimelineAdapter extends RecyclerView.Adapter<TimelineAdapter.VH>{

        List<TimelineModel> list;
        TimelineAdapter(List<TimelineModel> list){this.list=list;}

        @Override
        public int getItemViewType(int position) {
            return TimelineView.getTimeLineViewType(position,getItemCount());
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent,int viewType){
            View v=getLayoutInflater().inflate(R.layout.item_timeline,parent,false);
            return new VH(v,viewType);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h,int pos){

            TimelineModel m=list.get(pos);

            h.tvAge.setText(m.age+" • "+formatDate(m.date));
            h.tvDesc.setText(m.desc);

            Glide.with(GrowthTimelineActivity.this)
                    .load(m.imageUrl)
                    .placeholder(R.drawable.ic_add_svg)
                    .error(R.drawable.ic_add_svg)
                    .centerCrop()
                    .into(h.ivImage);
        }

        @Override public int getItemCount(){return list.size();}

        class VH extends RecyclerView.ViewHolder{
            TimelineView timelineView;
            ImageView ivImage;
            TextView tvAge,tvDesc;

            VH(View v,int viewType){
                super(v);
                timelineView=v.findViewById(R.id.timeline);
                timelineView.initLine(viewType);
                ivImage=v.findViewById(R.id.ivTimelineImage);
                tvAge=v.findViewById(R.id.tvTimelineAge);
                tvDesc=v.findViewById(R.id.tvTimelineDescription);
            }
        }
    }
}
