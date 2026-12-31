package uz.antela.app;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

/** Google’dan bo‘sh “uyg‘on” signali keladi. Xabarning o‘zini telefon ANTELA serveridan oladi. */
public class Push extends FirebaseMessagingService {
    @Override public void onNewToken(String t) { if (Aloqa.wanted(this)) Aloqa.tell(getApplicationContext(), t); }

    @Override
    public void onMessageReceived(RemoteMessage m) {
        if (!Aloqa.wanted(this)) return;
        if ("t".equals(m.getData().get("k"))) Aloqa.proved(getApplicationContext());
        Xabar.of(this).take();
    }

    @Override public void onDeletedMessages() { if (Aloqa.wanted(this)) Xabar.of(this).take(); }
}
