package br.fmu.projetoasthmaspace.Data.worker;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

import br.fmu.projetoasthmaspace.Core.Util.AlarmeLembreteUtil;
import br.fmu.projetoasthmaspace.Core.Util.LembreteAgendado;
import br.fmu.projetoasthmaspace.Data.Local.NotificacaoDatabase;
import br.fmu.projetoasthmaspace.Data.Local.NotificacaoEntity;
import br.fmu.projetoasthmaspace.R;

public class LembreteReceiver extends BroadcastReceiver {

    private static final String TAG      = "LembreteReceiver";
    private static final String CANAL_ID = "LEMBRETES";

    @Override
    public void onReceive(Context context, Intent intent) {
        SharedPreferences config = context.getSharedPreferences("CONFIG", Context.MODE_PRIVATE);
        if (!config.getBoolean("lembretes_ativos", true)) return;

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
        SharedPreferences reboot = context.getSharedPreferences("lembretes_reboot", Context.MODE_PRIVATE);
        if (legado || !reboot.contains("lembrete_" + requestCode)) {
            reboot.edit().remove("lembrete_" + requestCode).apply();
            Log.d(TAG, "Alarme legado/órfão extinto sem notificar — requestCode=" + requestCode);
            return;
        }

        dispararNotificacao(context, titulo, mensagem, requestCode);


        String dataHora = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                .format(Calendar.getInstance(TimeZone.getTimeZone("America/Sao_Paulo")).getTime());
        NotificacaoEntity notif = new NotificacaoEntity(titulo, mensagem, dataHora, "LEMBRETE");
        notif.templateId = templateId;
        new Thread(() ->
                NotificacaoDatabase.getInstance(context).dao().inserir(notif)
        ).start();

        reagendarSeRecorrente(context, new LembreteAgendado(titulo, mensagem, hora, minuto,
                recorrencia, dataAgendada(reboot, requestCode), templateId, dataFim));
    }

    /** Parte da data prevista, não de hoje: um disparo atrasado não muda o dia da semana. */
    private String dataAgendada(SharedPreferences reboot, int requestCode) {
        LembreteAgendado salvo = LembreteAgendado.ler(
                reboot.getString("lembrete_" + requestCode, null));
        if (salvo != null) return salvo.data;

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
        if (!AlarmeLembreteUtil.agendar(context, lembrete, depoisDeste)) {
            context.getSharedPreferences("lembretes_reboot", Context.MODE_PRIVATE)
                    .edit().remove(lembrete.chave()).apply();
            Log.d(TAG, "Prazo encerrado — não reagendado. requestCode=" + lembrete.requestCode());
        }
    }
}
