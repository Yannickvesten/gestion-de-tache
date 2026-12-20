package com.yannick.planificateur;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

@CapacitorPlugin(name = "VoiceAlarm")
public class VoiceAlarmPlugin extends Plugin {

  private PendingIntent pi(Context c, int id, String text, String title, String body, float pitch) {
    Intent i = new Intent(c, AlarmReceiver.class);
    i.setAction("plan.alarm." + id);
    i.putExtra("id", id);
    i.putExtra("text", text);
    i.putExtra("title", title);
    i.putExtra("body", body);
    i.putExtra("pitch", pitch);
    return PendingIntent.getBroadcast(c, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
  }

  @PluginMethod
  public void schedule(PluginCall call) {
    try {
      Context c = getContext();
      AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
      SharedPreferences sp = c.getSharedPreferences("va", 0);
      Set<String> old = sp.getStringSet("ids", new HashSet<String>());
      for (String s : old) {
        am.cancel(pi(c, Integer.parseInt(s), "", "", "", 1f));
      }
      JSONArray arr = call.getArray("alarms");
      Float pt = call.getFloat("pitch");
      float pitch = pt == null ? 1f : pt;
      Set<String> ids = new HashSet<String>();
      if (arr != null) {
        for (int k = 0; k < arr.length(); k++) {
          JSONObject o = arr.getJSONObject(k);
          int id = o.getInt("id");
          long at = o.getLong("at");
          if (at <= System.currentTimeMillis()) continue;
          PendingIntent p = pi(c, id, o.getString("text"), o.getString("title"), o.getString("body"), pitch);
          if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
          } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
          }
          ids.add(String.valueOf(id));
        }
      }
      sp.edit().putStringSet("ids", ids).apply();
      call.resolve();
    } catch (Exception e) {
      call.reject(String.valueOf(e.getMessage()));
    }
  }
}
