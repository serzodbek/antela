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
        if (a.startsWith("pip-")) { MainActivity.run("window.anPipA&&anPipA('" + (a.endsWith("e") ? "e" : "m") + "')"); return; }
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) Yangila.after(c);
        if (!Aloqa.TICK.equals(a)) Eslat.next(c);
        if (Aloqa.wanted(c)) Aloqa.start(c, a);
    }
}
