package com.yannick.planificateur;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

public class AlarmReceiver extends BroadcastReceiver {

  @Override
  public void onReceive(Context ctx, Intent in) {
    final PendingResult pr = goAsync();
    final Context c = ctx.getApplicationContext();
    String tx = in.getStringExtra("text");
    final String text = tx == null ? "" : tx;
    final float pitch = in.getFloatExtra("pitch", 1f);
    final int id = in.getIntExtra("id", 1);
    String ti = in.getStringExtra("title");
    String bo = in.getStringExtra("body");
    notif(c, id, ti == null ? "C'est l'heure" : ti, bo == null ? "" : bo);

    PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
    final PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "plan:alarm");
    wl.acquire(30000);

    final AtomicBoolean fin = new AtomicBoolean(false);
    final TextToSpeech[] t = new TextToSpeech[1];
    final Handler h = new Handler(Looper.getMainLooper());
    final Runnable done = new Runnable() {
      public void run() {
        if (!fin.compareAndSet(false, true)) return;
        try { if (t[0] != null) t[0].shutdown(); } catch (Exception e) {}
        try { if (wl.isHeld()) wl.release(); } catch (Exception e) {}
        pr.finish();
      }
    };

    try {
      t[0] = new TextToSpeech(c, new TextToSpeech.OnInitListener() {
        public void onInit(int status) {
          if (status != TextToSpeech.SUCCESS || t[0] == null) { h.post(done); return; }
          t[0].setLanguage(Locale.FRANCE);
          t[0].setPitch(pitch);
          t[0].setSpeechRate(0.95f);
          t[0].setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build());
          t[0].setOnUtteranceProgressListener(new UtteranceProgressListener() {
            public void onStart(String u) {}
            public void onDone(String u) { if ("va2".equals(u)) h.post(done); }
            public void onError(String u) { h.post(done); }
          });
          t[0].speak(text, TextToSpeech.QUEUE_FLUSH, null, "va1");
          t[0].speak(text, TextToSpeech.QUEUE_ADD, null, "va2");
        }
      });
    } catch (Exception e) {
      h.post(done);
    }
    h.postDelayed(done, 25000);
  }

  static void notif(Context c, int id, String title, String body) {
    NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    if (Build.VERSION.SDK_INT >= 26) {
      NotificationChannel ch = new NotificationChannel("voix", "Alarmes vocales", NotificationManager.IMPORTANCE_HIGH);
      ch.setSound(null, null);
      ch.enableVibration(true);
      nm.createNotificationChannel(ch);
    }
    Intent li = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
    PendingIntent pi = PendingIntent.getActivity(c, id, li, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, "voix") : new Notification.Builder(c);
    b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
      .setContentTitle(title)
      .setContentText(body)
      .setAutoCancel(true)
      .setContentIntent(pi);
    nm.notify(id, b.build());
  }
}
