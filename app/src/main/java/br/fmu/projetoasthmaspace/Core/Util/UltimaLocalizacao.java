package br.fmu.projetoasthmaspace.Core.Util;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Última posição vista com o app aberto. Os avisos de qualidade do ar rodam com ele fechado,
 * quando o Android 10+ não entrega a localização sem a permissão "o tempo todo".
 * Guarda duas casas decimais (cerca de 1 km), o suficiente para o aviso.
 */
public final class UltimaLocalizacao {

    private static final String PREFS = "ultima_localizacao";

    private UltimaLocalizacao() {
    }

    public static void guardar(Context context, double lat, double lon) {
        prefs(context).edit()
                .putInt("lat", (int) Math.round(lat * 100))
                .putInt("lon", (int) Math.round(lon * 100))
                .apply();
    }

    /** {latitude, longitude}, ou null se nenhuma foi guardada. */
    public static double[] ler(Context context) {
        SharedPreferences prefs = prefs(context);
        if (!prefs.contains("lat") || !prefs.contains("lon")) return null;
        return new double[]{prefs.getInt("lat", 0) / 100.0, prefs.getInt("lon", 0) / 100.0};
    }

    public static void apagar(Context context) {
        prefs(context).edit().clear().apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
