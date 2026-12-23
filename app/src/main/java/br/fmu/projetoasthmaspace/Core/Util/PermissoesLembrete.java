package br.fmu.projetoasthmaspace.Core.Util;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.core.app.NotificationManagerCompat;

/** O que o aparelho precisa liberar para um lembrete aparecer, e na hora certa. */
public final class PermissoesLembrete {

    public static final String CANAL_LEMBRETES = "LEMBRETES";
    public static final String CANAL_AR = "QUALIDADE_AR";

    private PermissoesLembrete() {
    }

    /** Falso se a permissão foi negada ou se a pessoa desligou o app ou o canal nas configurações. */
    public static boolean notificacaoLiberada(Context context, String canalId) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true;

        NotificationChannel canal = context.getSystemService(NotificationManager.class)
                .getNotificationChannel(canalId);
        return canal == null || canal.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    /** Antes do Android 12 o alarme exato não depende de permissão. */
    public static boolean alarmeExatoLiberado(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true;
        AlarmManager alarmes = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        return alarmes != null && alarmes.canScheduleExactAlarms();
    }

    public static Intent telaDeNotificacoes(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.getPackageName());
        }
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uriDoApp(context));
    }

    /** Só existe do Android 12 em diante; antes disso {@link #alarmeExatoLiberado} é sempre true. */
    public static Intent telaDeAlarmeExato(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, uriDoApp(context));
        }
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uriDoApp(context));
    }

    private static Uri uriDoApp(Context context) {
        return Uri.fromParts("package", context.getPackageName(), null);
    }
}
