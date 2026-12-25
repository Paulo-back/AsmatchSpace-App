package br.fmu.projetoasthmaspace.Core.Domain.Diario;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class DiarioParser {

    private static final TimeZone TZ = TimeZone.getTimeZone("America/Sao_Paulo");

    private static final SimpleDateFormat DATA_FORMAT =
            new SimpleDateFormat("yyyy-MM-dd", Locale.US);

    // 👉 APLICAR TIMEZONE EM TODOS OS FORMATTERS
    static {
        DATA_FORMAT.setTimeZone(TZ);
    }

    /** Data (yyyy-MM-dd) deste momento, no fuso de São Paulo. */
    public static String dataDe(long momento) {
        return DATA_FORMAT.format(new Date(momento));
    }

    /** Horário (HH:mm:ss) deste momento, no fuso de São Paulo. */
    public static String horarioDe(long momento) {
        SimpleDateFormat horario = new SimpleDateFormat("HH:mm:ss", Locale.US);
        horario.setTimeZone(TZ);
        return horario.format(new Date(momento));
    }

    /** Data (yyyy-MM-dd) de tantos meses atrás, no fuso de São Paulo. */
    public static String mesesAtras(int meses, long agora) {
        Calendar c = Calendar.getInstance(TZ);
        c.setTimeInMillis(agora);
        c.add(Calendar.MONTH, -meses);
        return DATA_FORMAT.format(c.getTime());
    }

    /** O fuso é o mesmo da leitura: sem isso, a oeste de São Paulo a data aparece um dia antes. */
    public static String exibirData(String data, String formato) {
        Date dia = parseData(data);
        if (dia == null) return data;
        SimpleDateFormat exibicao = new SimpleDateFormat(formato, new Locale("pt", "BR"));
        exibicao.setTimeZone(TZ);
        return exibicao.format(dia);
    }

    public static Date parseData(String data) {
        try {
            return DATA_FORMAT.parse(data);
        } catch (ParseException e) {
            return null;
        }
    }
}
