package br.fmu.projetoasthmaspace.Data.worker;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

import br.fmu.projetoasthmaspace.Core.Util.LembreteAgendado;
import br.fmu.projetoasthmaspace.Core.wear.WearSyncManager;
import br.fmu.projetoasthmaspace.Data.Local.NotificacaoDatabase;
import br.fmu.projetoasthmaspace.Data.Local.NotificacaoEntity;
import br.fmu.projetoasthmaspace.R;

public class LembreteReceiver extends BroadcastReceiver {

    private static final String TAG      = "LembreteReceiver";
    private static final String CANAL_ID = "LEMBRETES";

    @Override
    public void onReceive(Context context, Intent intent) {
        String titulo = intent.getStringExtra("titulo");
        String mensagem = intent.getStringExtra("mensagem");
        int hora = intent.getIntExtra("hora", -1);
        int minuto = intent.getIntExtra("minuto", -1);
        String recorrencia = intent.getStringExtra("recorrencia");
        String dataFim = intent.getStringExtra("dataFim");
        long templateId = intent.getLongExtra("templateId", -1L); // ✅
        int requestCode = intent.getIntExtra("requestCode",
                Math.abs((titulo + "_" + hora + "_" + minuto).hashCode()));

        if (titulo == null || mensagem == null || hora < 0 || minuto < 0) return;

        // ✅ Legado (era pré-templateId) ou órfão (sem registro nas prefs): morre mudo
        boolean legado = (templateId == -1L);
        if (legado || !LembreteScheduler.temRegistro(context, requestCode)) {
            LembreteScheduler.cancelar(context, requestCode);
            Log.d(TAG, "Alarme legado/órfão extinto sem notificar — requestCode=" + requestCode);
            return;
        }

        // Desligado, o lembrete fica mudo, mas o próximo é agendado: senão ele não voltaria ao religar
        SharedPreferences config = context.getSharedPreferences("CONFIG", Context.MODE_PRIVATE);
        if (config.getBoolean("lembretes_ativos", true)) {
            dispararNotificacao(context, titulo, mensagem, requestCode);
            guardarNoHistorico(context, titulo, mensagem, templateId);
            new WearSyncManager(context).enviarLembrete(requestCode, titulo,
                    String.format(Locale.ROOT, "%02d:%02d", hora, minuto));
        }

        // Parte da data prevista, não de hoje: um disparo atrasado não muda o dia da semana
        LembreteAgendado salvo = LembreteScheduler.salvo(context, templateId);
        reagendarSeRecorrente(context, salvo != null ? salvo
                : new LembreteAgendado(titulo, mensagem, hora, minuto, recorrencia,
                null, hoje(), templateId, dataFim));
    }

    private void guardarNoHistorico(Context context, String titulo, String mensagem, long templateId) {
        String dataHora = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                .format(Calendar.getInstance(TimeZone.getTimeZone("America/Sao_Paulo")).getTime());
        NotificacaoEntity notif = new NotificacaoEntity(titulo, mensagem, dataHora, "LEMBRETE");
        notif.templateId = templateId;
        new Thread(() ->
                NotificacaoDatabase.getInstance(context).dao().inserir(notif)
        ).start();
    }

    private static String hoje() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("America/Sao_Paulo"));
        return sdf.format(Calendar.getInstance().getTime());
    }

    private void dispararNotificacao(Context context, String titulo, String mensagem, int notifId) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(new NotificationChannel(
                    CANAL_ID, "Lembretes de Medicação", NotificationManager.IMPORTANCE_HIGH));
        }


        Intent intent = new Intent(context, br.fmu.projetoasthmaspace.Presentation.ActivityView.MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtra("ABRIR_NOTIFICACOES", true);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context, notifId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder =
                new NotificationCompat.Builder(context, CANAL_ID)
                        .setSmallIcon(R.drawable.ic_notificacao)
                        .setContentTitle(titulo)
                        .setContentText(mensagem)
                        .setStyle(new NotificationCompat.BigTextStyle().bigText(mensagem))
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setContentIntent(pendingIntent) // ✅
                        .setAutoCancel(true);

        manager.notify(notifId, builder.build());
    }

    private void reagendarSeRecorrente(Context context, LembreteAgendado lembrete) {
        if (lembrete.recorrencia == null || "NENHUMA".equals(lembrete.recorrencia)) return;

        // Um minuto à frente, para nunca repetir o horário que acabou de tocar
        long depoisDeste = System.currentTimeMillis() + 60_000L;
        if (!LembreteScheduler.agendar(context, lembrete, depoisDeste)) {
            LembreteScheduler.cancelar(context, lembrete.templateId);
            Log.d(TAG, "Prazo encerrado — não reagendado. requestCode=" + lembrete.requestCode());
        }
    }
}
