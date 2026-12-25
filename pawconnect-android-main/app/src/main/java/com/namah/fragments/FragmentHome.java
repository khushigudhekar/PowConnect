package com.namah.fragments;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.google.firebase.database.*;
import com.namah.pawconnect.*;
import com.namah.pawconnect.R;

import java.util.ArrayList;
import java.util.List;
import de.hdodenhof.circleimageview.CircleImageView;

public class FragmentHome extends Fragment {

    private ImageView ivTimelinePreview;
    private Button btnSos;

    private RecyclerView rvPetSwitcher;
    private PetAdapter adapter;
    private List<PetModel> petList;

    private ProgressBar foodProgress;
    private TextView tvNextMeal, tvHealthInfo, tvVetInfo;

    private String activePetId = "";
    private String usernameGlobal = "";

    public FragmentHome() {}

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {

        LanguageManager.updateResource(requireContext(), LanguageManager.getLang(requireContext()));
        View view = inflater.inflate(R.layout.fragment_home, container, false);

        rvPetSwitcher = view.findViewById(R.id.rvPetSwitcher);

        foodProgress = view.findViewById(R.id.foodProgress);
        tvNextMeal = view.findViewById(R.id.tvNextMeal);
        tvHealthInfo = view.findViewById(R.id.tvHealthInfo);
        tvVetInfo = view.findViewById(R.id.tvVetInfo);
        btnSos = view.findViewById(R.id.btnSos);

        ivTimelinePreview = view.findViewById(R.id.ivTimelinePreview);

        updateUIStrings(view);

        btnSos.setOnClickListener(v -> {
            String phoneNumber = "104"; // change to SOS number
            Intent intent = new Intent(Intent.ACTION_DIAL);
            intent.setData(Uri.parse("tel:" + phoneNumber));
            startActivity(intent);
        });

        // 🔥 AI Assistant Button
        view.findViewById(R.id.btnAiAssistant).setOnClickListener(v -> {
            startActivity(new Intent(requireContext(), AiBotActivity.class));
        });

        view.findViewById(R.id.btnTrainingHub).setOnClickListener(v -> {
            startActivity(new Intent(requireContext(), TrainingActivity.class));
        });


        // 🔥 FOOD CARD OPEN WITH PET ID
        view.findViewById(R.id.foodCard).setOnClickListener(v -> {
            if(activePetId.isEmpty()){
                Toast.makeText(requireContext(), LanguageManager.getString(requireContext(), R.string.en_select_pet_first, R.string.hi_select_pet_first, R.string.mr_select_pet_first), Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(requireContext(), FeedingHubActivity.class);
            intent.putExtra("petId", activePetId);
            startActivity(intent);
        });

        view.findViewById(R.id.healthCard).setOnClickListener(v -> {
            if(activePetId.isEmpty()){
                Toast.makeText(requireContext(), LanguageManager.getString(requireContext(), R.string.en_select_pet_first, R.string.hi_select_pet_first, R.string.mr_select_pet_first), Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(requireContext(), HealthRecordsActivity.class);
            intent.putExtra("petId", activePetId);
            startActivity(intent);
        });

        view.findViewById(R.id.vetCard).setOnClickListener(v -> {
            if(activePetId.isEmpty()){
                Toast.makeText(requireContext(), LanguageManager.getString(requireContext(), R.string.en_select_pet_first, R.string.hi_select_pet_first, R.string.mr_select_pet_first), Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(requireContext(), VetAppointmentsActivity.class);
            intent.putExtra("petId", activePetId);
            startActivity(intent);
        });

        view.findViewById(R.id.timelineCard).setOnClickListener(v -> {
            if(activePetId.isEmpty()){
                Toast.makeText(requireContext(), LanguageManager.getString(requireContext(), R.string.en_select_pet_first, R.string.hi_select_pet_first, R.string.mr_select_pet_first), Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(requireContext(), GrowthTimelineActivity.class);
            intent.putExtra("petId", activePetId);
            startActivity(intent);
        });

        setupPetSwitcher();

        return view;
    }

    private void updateUIStrings(View v) {
        TextView tvGreeting = v.findViewById(R.id.tvGreeting);
        if (tvGreeting != null) tvGreeting.setText(LanguageManager.getString(requireContext(), R.string.en_greeting, R.string.hi_greeting, R.string.mr_greeting));

        TextView tvSubtitle = v.findViewById(R.id.tvSubtitle);
        if (tvSubtitle != null) tvSubtitle.setText(LanguageManager.getString(requireContext(), R.string.en_home_subtitle, R.string.hi_home_subtitle, R.string.mr_home_subtitle));

        View emergencyCard = v.findViewById(R.id.emergencyCard);
        if (emergencyCard instanceof ViewGroup) {
            findAndReplaceText(emergencyCard, "BITE EMERGENCY?", LanguageManager.getString(requireContext(), R.string.en_bite_emergency, R.string.hi_bite_emergency, R.string.mr_bite_emergency));
            findAndReplaceText(emergencyCard, "Tap for immediate First-Aid", LanguageManager.getString(requireContext(), R.string.en_first_aid_tap, R.string.hi_first_aid_tap, R.string.mr_first_aid_tap));
        }

        if (btnSos != null) btnSos.setText(LanguageManager.getString(requireContext(), R.string.en_sos, R.string.hi_sos, R.string.mr_sos));

        View foodCard = v.findViewById(R.id.foodCard);
        if (foodCard instanceof ViewGroup) findAndReplaceText(foodCard, "Hungry Meter", LanguageManager.getString(requireContext(), R.string.en_hungry_meter, R.string.hi_hungry_meter, R.string.mr_hungry_meter));

        View healthCard = v.findViewById(R.id.healthCard);
        if (healthCard instanceof ViewGroup) findAndReplaceText(healthCard, "Health", LanguageManager.getString(requireContext(), R.string.en_health, R.string.hi_health, R.string.mr_health));

        View vetCard = v.findViewById(R.id.vetCard);
        if (vetCard instanceof ViewGroup) findAndReplaceText(vetCard, "Vet Visit", LanguageManager.getString(requireContext(), R.string.en_vet_visit, R.string.hi_vet_visit, R.string.mr_vet_visit));

        View timelineCard = v.findViewById(R.id.timelineCard);
        if (timelineCard instanceof ViewGroup) {
            findAndReplaceText(timelineCard, "Growth Timeline", LanguageManager.getString(requireContext(), R.string.en_growth_timeline, R.string.hi_growth_timeline, R.string.mr_growth_timeline));
            findAndReplaceText(timelineCard, "View Buddy's journey 🐾", LanguageManager.getString(requireContext(), R.string.en_view_buddy_journey, R.string.hi_view_buddy_journey, R.string.mr_view_buddy_journey));
        }
    }

    private void findAndReplaceText(View view, String target, String replacement) {
        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                findAndReplaceText(vg.getChildAt(i), target, replacement);
            }
        } else if (view instanceof TextView) {
            TextView tv = (TextView) view;
            if (tv.getText().toString().equals(target)) {
                tv.setText(replacement);
            }
        }
    }

    private void setupPetSwitcher() {

        petList = new ArrayList<>();
        // 🔥 Add "Add" button initially so it shows up even while loading
        petList.add(PetModel.createAddButton());
        
        adapter = new PetAdapter(getContext(), petList, this);
        rvPetSwitcher.setAdapter(adapter);
        rvPetSwitcher.setLayoutManager(
                new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));

        // 🔥 LOAD USERNAME
        com.amazonaws.mobile.client.AWSMobileClient.getInstance().getUserAttributes(
                new com.amazonaws.mobile.client.Callback<java.util.Map<String, String>>() {

                    @Override
                    public void onResult(java.util.Map<String, String> attributes) {

                        usernameGlobal = attributes.get("custom:username");
                        if (usernameGlobal == null) {
                            // Try common fallback keys
                            usernameGlobal = attributes.get("nickname");
                            if (usernameGlobal == null) usernameGlobal = attributes.get("preferred_username");
                        }
                        
                        if (usernameGlobal == null) return;

                        // 🔥 Changed to addValueEventListener for automatic reloading
                        FirebaseDatabase.getInstance()
                                .getReference("Pets")
                                .child(usernameGlobal)
                                .addValueEventListener(new ValueEventListener() {

                                    @Override
                                    public void onDataChange(@NonNull DataSnapshot snapshot) {

                                        petList.clear();

                                        for (DataSnapshot ds : snapshot.getChildren()) {

                                            String name = ds.child("petName").getValue(String.class);
                                            String breed = ds.child("breed").getValue(String.class);
                                            String age = ds.child("age").getValue(String.class);
                                            String image = ds.child("imageUrl").getValue(String.class);

                                            PetModel model = new PetModel(
                                                    ds.getKey(),   // 🔥 petId
                                                    name != null ? name : "",
                                                    image != null ? image : "",
                                                    breed != null ? breed : "",
                                                    age != null ? age : ""
                                            );

                                            petList.add(model);
                                        }

                                        // 🔥 Always keep "Add" button at the end
                                        petList.add(PetModel.createAddButton());

                                        if (isAdded()) {
                                            requireActivity().runOnUiThread(() -> adapter.notifyDataSetChanged());

                                            // 🔥 AUTO SELECT FIRST PET IF NONE SELECTED
                                            if(activePetId.isEmpty() && !petList.isEmpty() && !petList.get(0).isAddButton){
                                                activePetId = petList.get(0).id;
                                                loadPetDashboardData();
                                            } else if (!activePetId.isEmpty()) {
                                                // Refresh current pet data
                                                loadPetDashboardData();
                                            }
                                        }
                                    }

                                    @Override
                                    public void onCancelled(@NonNull DatabaseError error) { }
                                });
                    }

                    @Override
                    public void onError(Exception e) { }
                }
        );
    }

    // 🔥 WHEN PET SELECTED
    public void setActivePet(String petId){
        activePetId = petId;
        loadPetDashboardData();
    }

    // 🔥 LOAD DASHBOARD DATA FROM FIREBASE
    private void loadPetDashboardData(){

        if(activePetId.isEmpty() || usernameGlobal.isEmpty()) return;

        // ================= FEEDING =================
        FirebaseDatabase.getInstance()
                .getReference("Pets")
                .child(usernameGlobal)
                .child(activePetId)
                .child("feeding")
                .addValueEventListener(new ValueEventListener() { // 🔥 addValueEventListener

                    @Override
                    public void onDataChange(@NonNull DataSnapshot snap) {

                        int total = 0;
                        int fed = 0;

                        String nextMealTime = null;
                        long nearestTime = Long.MAX_VALUE;
                        long currentTime = System.currentTimeMillis();

                        for(DataSnapshot ds : snap.getChildren()){

                            total++;

                            Boolean isFed = ds.child("fed").getValue(Boolean.class);
                            String mealTime = ds.child("mealTime").getValue(String.class);

                            if(isFed != null && isFed){
                                fed++;
                                continue;
                            }

                            if(mealTime != null){
                                long mealMillis = convertTimeToMillis(mealTime);

                                if(mealMillis >= currentTime && mealMillis < nearestTime){
                                    nearestTime = mealMillis;
                                    nextMealTime = mealTime;
                                }
                            }
                        }

                        int progress = total>0 ? (fed*100)/total : 0;

                        final int finalProgress = progress;
                        final String finalNextMeal;

                        if(nextMealTime != null){
                            finalNextMeal = String.format(LanguageManager.getString(requireContext(), R.string.en_next_meal, R.string.hi_next_meal, R.string.mr_next_meal), nextMealTime);
                        }else if(total>0){
                            finalNextMeal = LanguageManager.getString(requireContext(), R.string.en_all_meals_done, R.string.hi_all_meals_done, R.string.mr_all_meals_done);
                        }else{
                            finalNextMeal = LanguageManager.getString(requireContext(), R.string.en_no_schedule, R.string.hi_no_schedule, R.string.mr_no_schedule);
                        }

                        if(getActivity()==null || !isAdded()) return;

                        getActivity().runOnUiThread(() -> {
                            foodProgress.setProgress(finalProgress);
                            tvNextMeal.setText(finalNextMeal);
                        });
                    }

                    @Override public void onCancelled(@NonNull DatabaseError error) {}
                });


        // ================= HEALTH =================
        FirebaseDatabase.getInstance()
                .getReference("Pets")
                .child(usernameGlobal)
                .child(activePetId)
                .child("health")
                .addValueEventListener(new ValueEventListener() { // 🔥 addValueEventListener

                    @Override
                    public void onDataChange(@NonNull DataSnapshot snap) {

                        String latestVaccine = null;
                        String latestDate = null;

                        for(DataSnapshot ds : snap.getChildren()){

                            String vaccine = ds.child("vaccineName").getValue(String.class);
                            String date = ds.child("date").getValue(String.class);

                            if(vaccine != null){
                                latestVaccine = vaccine;
                                latestDate = date;
                            }
                        }

                        final String healthText;

                        if(latestVaccine != null){
                            healthText = latestVaccine + " • " + (latestDate!=null?latestDate:"");
                        }else{
                            healthText = LanguageManager.getString(requireContext(), R.string.en_no_vaccine_data, R.string.hi_no_vaccine_data, R.string.mr_no_vaccine_data);
                        }

                        if(getActivity()==null || !isAdded()) return;

                        getActivity().runOnUiThread(() -> {
                            tvHealthInfo.setText(healthText);
                        });
                    }

                    @Override public void onCancelled(@NonNull DatabaseError error) {}
                });

        loadTimelinePreview();

        // ================= VET =================
        FirebaseDatabase.getInstance()
                .getReference("Pets")
                .child(usernameGlobal)
                .child(activePetId)
                .child("vet")
                .addValueEventListener(new ValueEventListener() { // 🔥 addValueEventListener

                    @Override
                    public void onDataChange(@NonNull DataSnapshot snap) {

                        String nextVisit = null;

                        for(DataSnapshot ds : snap.getChildren()){
                            nextVisit = ds.child("date").getValue(String.class);
                            break;
                        }

                        final String vetText;

                        if(nextVisit != null){
                            vetText = String.format(LanguageManager.getString(requireContext(), R.string.en_next_visit, R.string.hi_next_visit, R.string.mr_next_visit), nextVisit);
                        }else{
                            vetText = LanguageManager.getString(requireContext(), R.string.en_no_visits_scheduled, R.string.hi_no_visits_scheduled, R.string.mr_no_visits_scheduled);
                        }

                        if(getActivity()==null || !isAdded()) return;

                        getActivity().runOnUiThread(() -> {
                            tvVetInfo.setText(vetText);
                        });
                    }

                    @Override public void onCancelled(@NonNull DatabaseError error) {}
                });
    }



    // convert "08:30 PM" → milliseconds
    private long convertTimeToMillis(String time){

        try{
            java.text.SimpleDateFormat sdf =
                    new java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault());

            java.util.Date date = sdf.parse(time);

            if(date==null) return 0;

            java.util.Calendar calendar = java.util.Calendar.getInstance();
            java.util.Calendar mealCal = java.util.Calendar.getInstance();

            mealCal.setTime(date);
            mealCal.set(calendar.get(java.util.Calendar.YEAR),
                    calendar.get(java.util.Calendar.MONTH),
                    calendar.get(java.util.Calendar.DAY_OF_MONTH));

            return mealCal.getTimeInMillis();

        }catch(Exception e){
            return 0;
        }
    }


    // ================= MODEL =================
    public static class PetModel {
        String id,name,imageUrl,breed,age;
        boolean isAddButton;

        public PetModel(){}
        public PetModel(String id,String name,String image,String breed,String age){
            this.id=id; this.name=name; this.imageUrl=image; this.breed=breed; this.age=age;
        }
        public static PetModel createAddButton(){
            PetModel m=new PetModel(); m.isAddButton=true; m.name="Add"; return m;
        }
    }

    // ================= TIMELINE PREVIEW =================
    private void loadTimelinePreview(){

        if(activePetId.isEmpty() || usernameGlobal.isEmpty()) return;

        FirebaseDatabase.getInstance()
                .getReference("Pets")
                .child(usernameGlobal)
                .child(activePetId)
                .child("timeline")
                .orderByChild("date")
                .limitToLast(1)   // 🔥 get latest memory
                .addValueEventListener(new ValueEventListener() { // 🔥 addValueEventListener

                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {

                        String latestImage = null;

                        for(DataSnapshot ds : snapshot.getChildren()){
                            latestImage = ds.child("imageUrl").getValue(String.class);
                        }

                        final String finalImg = latestImage;

                        if(getActivity()==null || !isAdded()) return;

                        getActivity().runOnUiThread(() -> {

                            if(finalImg != null && !finalImg.isEmpty()){
                                Glide.with(requireContext())
                                        .load(finalImg)
                                        .placeholder(R.color.paw_teal_light)
                                        .centerCrop()
                                        .into(ivTimelinePreview);
                            }else{
                                ivTimelinePreview.setImageResource(R.color.paw_teal_light);
                            }
                        });
                    }

                    @Override public void onCancelled(@NonNull DatabaseError error) {}
                });
    }


    // ================= ADAPTER =================
    private static class PetAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

        private Context context;
        private List<PetModel> petList;
        private FragmentHome fragment;

        public PetAdapter(Context context,List<PetModel> petList,FragmentHome fragment){
            this.context=context;
            this.petList=petList;
            this.fragment=fragment;
        }

        @Override
        public int getItemViewType(int position){
            return petList.get(position).isAddButton?2:1;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent,int viewType){
            if(viewType==2){
                return new AddVH(LayoutInflater.from(context).inflate(R.layout.item_pet_switcher_add,parent,false));
            }
            return new PetVH(LayoutInflater.from(context).inflate(R.layout.item_pet_switcher,parent,false));
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder,int position){

            PetModel pet=petList.get(position);

            if(holder instanceof PetVH){
                PetVH h=(PetVH) holder;

                h.tvPetName.setText(pet.name);
                Glide.with(context).load(pet.imageUrl)
                        .placeholder(R.drawable.animal)
                        .into(h.ivPetAvatar);

                // SELECT PET
                h.itemView.setOnClickListener(v -> fragment.setActivePet(pet.id));

                // OPEN DETAILS
                h.itemView.setOnLongClickListener(v -> {
                    Intent intent=new Intent(context, PetDetailsActivity.class);
                    intent.putExtra("petId",pet.id);
                    intent.putExtra("petName",pet.name);
                    intent.putExtra("petBreed",pet.breed);
                    intent.putExtra("petAge",pet.age);
                    intent.putExtra("petImageUrl",pet.imageUrl);
                    context.startActivity(intent);
                    return true;
                });

            }else{
                holder.itemView.setOnClickListener(v ->
                        context.startActivity(new Intent(context, AddPetActivity.class)));
            }
        }

        @Override public int getItemCount(){ return petList.size(); }

        static class PetVH extends RecyclerView.ViewHolder{
            CircleImageView ivPetAvatar;
            TextView tvPetName;
            PetVH(View v){
                super(v);
                ivPetAvatar=v.findViewById(R.id.ivPetAvatar);
                tvPetName=v.findViewById(R.id.tvPetName);
            }
        }

        static class AddVH extends RecyclerView.ViewHolder{
            AddVH(View v){ super(v); }
        }
    }
}
