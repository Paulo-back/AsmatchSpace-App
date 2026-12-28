package br.fmu.projetoasthmaspace.Core.Util;

import java.util.Calendar;
import java.util.TimeZone;

/** Horários de verificação da qualidade do ar. Não depende do Android, para poder ser testado. */
public final class JanelaQualidadeAr {

    private static final TimeZone FUSO = TimeZone.getTimeZone("America/Sao_Paulo");
    private static final int[] HORAS = {7, 10, 13, 16, 19, 22};

    /** Evita agendar para "agora" quando o cálculo roda junto com o disparo. */
    private static final long MARGEM = 2 * 60 * 1000L;

    private JanelaQualidadeAr() {
    }

    /** Das 7h às 22h59: o alarme das 22h pode atrasar alguns minutos. */
    public static boolean permitida(long agora) {
        Calendar c = Calendar.getInstance(FUSO);
        c.setTimeInMillis(agora);
        int hora = c.get(Calendar.HOUR_OF_DAY);
        return hora >= HORAS[0] && hora <= HORAS[HORAS.length - 1];
    }

    public static long proxima(long agora) {
        for (int hora : HORAS) {
            long candidata = horario(agora, 0, hora);
            if (candidata > agora + MARGEM) return candidata;
        }
        return horario(agora, 1, HORAS[0]);
    }

    private static long horario(long agora, int diasDepois, int hora) {
        Calendar c = Calendar.getInstance(FUSO);
        c.setTimeInMillis(agora);
        c.add(Calendar.DAY_OF_MONTH, diasDepois);
        c.set(Calendar.HOUR_OF_DAY, hora);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }
}
