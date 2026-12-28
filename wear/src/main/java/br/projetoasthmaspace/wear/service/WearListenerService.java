package br.projetoasthmaspace.wear.service;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.google.android.gms.wearable.DataEvent;
import com.google.android.gms.wearable.DataEventBuffer;
import com.google.android.gms.wearable.DataMap;
import com.google.android.gms.wearable.DataMapItem;
import com.google.android.gms.wearable.WearableListenerService;

import br.projetoasthmaspace.wear.NivelAr;
import br.projetoasthmaspace.wear.R;

public class WearListenerService extends WearableListenerService {

    private static final String TAG = "WearListenerService";

    // Paths — devem ser idênticos aos usados no módulo :app
    public static final String PATH_QUALIDADE_AR = "/qualidade-ar";
    public static final String PATH_LEMBRETE     = "/lembrete";

    // IDs dos canais de notificação
    private static final String CANAL_AR        = "canal_qualidade_ar";
    private static final String CANAL_AR_GRAVE  = "canal_qualidade_ar_grave";
    private static final String CANAL_LEMBRETE  = "canal_lembrete";

    private static final int NOTIF_ID_AR        = 100;

    @Override
    public void onCreate() {
        super.onCreate();
        criarCanaisNotificacao();
    }

    @Override
    public void onDataChanged(DataEventBuffer dataEvents) {
        for (DataEvent event : dataEvents) {
            if (event.getType() != DataEvent.TYPE_CHANGED) continue;

            String path = event.getDataItem().getUri().getPath();
            if (path == null) continue;
            DataMap dataMap = DataMapItem
                    .fromDataItem(event.getDataItem())
                    .getDataMap();

            if (PATH_QUALIDADE_AR.equals(path)) {
                tratarQualidadeAr(dataMap);
            } else if (path.startsWith(PATH_LEMBRETE + "/")) {
                tratarLembrete(dataMap);
            }
        }
    }

    // -------------------------------------------------------------------------
    // Qualidade do Ar
    // -------------------------------------------------------------------------

    private void tratarQualidadeAr(DataMap dataMap) {
        int aqi          = dataMap.getInt("aqi", 0);
        String descricao = dataMap.getString("descricao", "");
        String cidade    = dataMap.getString("cidade", "sua região");

        Log.d(TAG, "AQI recebido: " + aqi + " — " + descricao);

        boolean grave   = NivelAr.grave(aqi);
        String mensagem = "AQI " + aqi + " em " + cidade + ". " + descricao;
        int prioridade  = grave
                ? NotificationCompat.PRIORITY_HIGH
                : NotificationCompat.PRIORITY_DEFAULT;

        exibirNotificacao(grave ? CANAL_AR_GRAVE : CANAL_AR, PATH_QUALIDADE_AR, NOTIF_ID_AR,
                NivelAr.titulo(aqi), mensagem, prioridade);
    }

    // -------------------------------------------------------------------------
    // Lembretes de medicação
    // -------------------------------------------------------------------------

    private void tratarLembrete(DataMap dataMap) {
        String medicamento = dataMap.getString("medicamento", "medicamento");
        String horario     = dataMap.getString("horario", "");

        Log.d(TAG, "Lembrete recebido");

        String titulo   = "💊 Hora do remédio";
        String mensagem = medicamento;
        if (!horario.isEmpty())     mensagem += " — " + horario;

        exibirNotificacao(CANAL_LEMBRETE, PATH_LEMBRETE, dataMap.getInt("id", 0),
                titulo, mensagem, NotificationCompat.PRIORITY_HIGH);
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private void exibirNotificacao(String canalId, String tag, int notifId,
                                   String titulo, String mensagem, int prioridade) {
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, canalId)
                .setSmallIcon(R.drawable.ic_notificacao_wear) // ícone 24x24 monocromático
                .setContentTitle(titulo)
                .setContentText(mensagem)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(mensagem))
                .setPriority(prioridade)
                .setAutoCancel(true);

        try {
            NotificationManagerCompat.from(this).notify(tag, notifId, builder.build());
        } catch (SecurityException e) {
            Log.e(TAG, "Permissão de notificação negada no watch", e);
        }
    }

    private void criarCanaisNotificacao() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;

        NotificationManager nm =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);

        // Canal qualidade do ar
        NotificationChannel canalAr = new NotificationChannel(
                CANAL_AR,
                "Qualidade do Ar",
                NotificationManager.IMPORTANCE_DEFAULT);
        canalAr.setDescription("Alertas de qualidade do ar da sua região");

        // Do Android 8 em diante a prioridade vem do canal, por isso um só para os alertas graves
        NotificationChannel canalArGrave = new NotificationChannel(
                CANAL_AR_GRAVE,
                "Alertas de ar ruim",
                NotificationManager.IMPORTANCE_HIGH);
        canalArGrave.setDescription("Avisos quando o ar está ruim ou muito ruim");

        // Canal lembretes
        NotificationChannel canalLembrete = new NotificationChannel(
                CANAL_LEMBRETE,
                "Lembretes de Medicação",
                NotificationManager.IMPORTANCE_HIGH);
        canalLembrete.setDescription("Avisos de hora de tomar o medicamento");

        nm.createNotificationChannel(canalAr);
        nm.createNotificationChannel(canalArGrave);
        nm.createNotificationChannel(canalLembrete);
    }
}
