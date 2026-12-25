package com.namah.pawconnect;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import java.util.Locale;

public class LanguageManager {

    public static String getLang(Context context){
        SharedPreferences prefs = context.getSharedPreferences("Settings", Context.MODE_PRIVATE);
        return prefs.getString("lang","en");
    }

    public static void setLang(Context context, String lang){
        SharedPreferences.Editor editor =
                context.getSharedPreferences("Settings", Context.MODE_PRIVATE).edit();
        editor.putString("lang",lang);
        editor.apply();
        updateResource(context, lang);
    }

    public static void updateResource(Context context, String lang) {
        Locale locale = new Locale(lang);
        Locale.setDefault(locale);
        Resources resources = context.getResources();
        Configuration configuration = resources.getConfiguration();
        configuration.setLocale(locale);
        resources.updateConfiguration(configuration, resources.getDisplayMetrics());
    }

    public static String getString(Context context,
                                   int en, int hi, int mr){

        String lang = getLang(context);

        if(lang.equals("hi")) return context.getString(hi);
        if(lang.equals("mr")) return context.getString(mr);
        return context.getString(en);
    }
}
