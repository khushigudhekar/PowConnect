package com.namah.pawconnect;

import android.app.Application;
import android.util.Log;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.amazonaws.mobile.client.Callback;
import com.amazonaws.mobile.client.UserStateDetails;
import com.google.firebase.database.FirebaseDatabase;

public class MyApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        
        // Apply saved language globally on app start
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        
        FirebaseDatabase.getInstance().setPersistenceEnabled(true);
        FirebaseDatabase.getInstance().setPersistenceCacheSizeBytes(20 * 1024 * 1024);

        AWSMobileClient.getInstance().initialize(getApplicationContext(), new Callback<UserStateDetails>() {
            @Override
            public void onResult(UserStateDetails userStateDetails) {
                Log.i("MyApplication", "AWSMobileClient initialized. User state: " + userStateDetails.getUserState());
            }

            @Override
            public void onError(Exception e) {
                Log.e("MyApplication", "AWSMobileClient initialization error: ", e);
            }
        });
    }
}
