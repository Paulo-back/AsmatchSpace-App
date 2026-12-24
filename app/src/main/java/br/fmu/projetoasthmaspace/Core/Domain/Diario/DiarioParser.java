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
            new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

    // 👉 APLICAR TIMEZONE EM TODOS OS FORMATTERS
    static {
        DATA_FORMAT.setTimeZone(TZ);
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

    public static boolean isToday(String data) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            sdf.setTimeZone(TimeZone.getTimeZone("America/Sao_Paulo"));

            // Data recebida do backend
            Date dataLembrete = sdf.parse(data);

            // Data atual no fuso correto
            String hojeStr = sdf.format(new Date());
            String dataStr = sdf.format(dataLembrete);

            return hojeStr.equals(dataStr);

        } catch (Exception e) {
            return false;
        }
    }

}
