package uz.antela.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Telefon yoqilganda, ilova yangilanganda va vaqti-vaqti bilan aloqani tiklaydi; “Rad etish”ni yetkazadi. */
public class Yoqish extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String a = String.valueOf(i.getAction());
        if ("rad".equals(a)) {
            final PendingResult r = goAsync();
            final String ac = String.valueOf(i.getStringExtra("ac")), call = String.valueOf(i.getStringExtra("call"));
            new Thread(() -> { try { Aloqa.deny(c.getApplicationContext(), ac, call); } finally { r.finish(); } }).start();
            return;
        }
        if (Aloqa.wanted(c)) Aloqa.start(c, a);
    }
}
