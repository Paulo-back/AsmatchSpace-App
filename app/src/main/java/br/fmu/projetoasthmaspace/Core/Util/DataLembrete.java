package br.fmu.projetoasthmaspace.Core.Util;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Datas dos lembretes, em yyyy-MM-dd. O dia segue o horário de Brasília, como no servidor. */
public final class DataLembrete {

    private DataLembrete() {
    }

    public static String hoje(long agora) {
        return formato("yyyy-MM-dd", Locale.US).format(new Date(agora));
    }

    /** @param mes começa em zero, como no calendário do Android */
    public static String de(int ano, int mes, int dia) {
        return String.format(Locale.US, "%04d-%02d-%02d", ano, mes + 1, dia);
    }

    /** Ano, mês (começando em zero) e dia, para abrir o calendário. */
    public static int[] partes(String data) {
        String[] p = data.split("-");
        return new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2])};
    }

    /** Exemplo: 28 de dezembro de 2026. */
    public static String porExtenso(String data) {
        try {
            Date dia = formato("yyyy-MM-dd", Locale.US).parse(data);
            return formato("dd 'de' MMMM 'de' yyyy", new Locale("pt", "BR")).format(dia);
        } catch (ParseException e) {
            return data;
        }
    }

    private static SimpleDateFormat formato(String padrao, Locale idioma) {
        SimpleDateFormat formato = new SimpleDateFormat(padrao, idioma);
        formato.setTimeZone(TimeZone.getTimeZone("America/Sao_Paulo"));
        return formato;
    }
}
