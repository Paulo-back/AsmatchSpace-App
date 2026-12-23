package br.fmu.projetoasthmaspace.Core.Util;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Dados de um lembrete guardados no aparelho, com o cálculo do próximo horário.
 * Não depende do Android, para poder ser testado sem emulador.
 */
public final class LembreteAgendado {

    private static final TimeZone FUSO = TimeZone.getTimeZone("America/Sao_Paulo");

    public final String titulo;
    public final String mensagem;
    public final int hora;
    public final int minuto;
    public final String recorrencia; // NENHUMA, DIARIA ou SEMANAL
    public final String data;        // yyyy-MM-dd do disparo
    public final long templateId;
    public final String dataFim;     // yyyy-MM-dd ou null

    public LembreteAgendado(String titulo, String mensagem, int hora, int minuto,
                            String recorrencia, String data, long templateId, String dataFim) {
        this.titulo = titulo;
        this.mensagem = mensagem;
        this.hora = hora;
        this.minuto = minuto;
        this.recorrencia = recorrencia;
        this.data = data;
        this.templateId = templateId;
        this.dataFim = dataFim == null || dataFim.isEmpty() ? null : dataFim;
    }

    /** Lê titulo|mensagem|hora|minuto|recorrencia|data|templateId|dataFim. Devolve null se for inválido. */
    public static LembreteAgendado ler(String valor) {
        if (valor == null) return null;
        String[] p = valor.split("\\|");
        if (p.length < 7) return null;
        try {
            return new LembreteAgendado(p[0], p[1], Integer.parseInt(p[2]), Integer.parseInt(p[3]),
                    p[4], p[5], Long.parseLong(p[6]), p.length >= 8 ? p[7] : null);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public String gravar() {
        return semSeparador(titulo) + "|" + semSeparador(mensagem) + "|" + hora + "|" + minuto
                + "|" + recorrencia + "|" + data + "|" + templateId
                + "|" + (dataFim == null ? "" : dataFim);
    }

    public int requestCode() {
        return (int) templateId;
    }

    public String chave() {
        return "lembrete_" + requestCode();
    }

    /** Horário exato de {@link #data}, ou -1 se a data for inválida. */
    public long disparoEmMillis() {
        Calendar c = horarioEm(data);
        return c == null ? -1 : c.getTimeInMillis();
    }

    /**
     * O mesmo lembrete na primeira data que ainda não passou.
     * Devolve null se ele não se repete, se o tratamento já terminou ou se a data for inválida.
     */
    public LembreteAgendado proximo(long agora) {
        Calendar c = horarioEm(data);
        if (c == null) return null;

        if (c.getTimeInMillis() < agora) {
            int dias = "DIARIA".equals(recorrencia) ? 1 : "SEMANAL".equals(recorrencia) ? 7 : 0;
            if (dias == 0) return null;
            while (c.getTimeInMillis() < agora) c.add(Calendar.DAY_OF_MONTH, dias);
        }

        String novaData = formato().format(c.getTime());
        // yyyy-MM-dd: a ordem alfabética é a ordem das datas
        if (dataFim != null && novaData.compareTo(dataFim) > 0) return null;

        return new LembreteAgendado(titulo, mensagem, hora, minuto, recorrencia,
                novaData, templateId, dataFim);
    }

    private Calendar horarioEm(String dia) {
        try {
            Date lida = formato().parse(dia);
            Calendar c = Calendar.getInstance(FUSO);
            c.setTime(lida);
            c.set(Calendar.HOUR_OF_DAY, hora);
            c.set(Calendar.MINUTE, minuto);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            return c;
        } catch (ParseException | NullPointerException e) {
            return null;
        }
    }

    private static SimpleDateFormat formato() {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        f.setTimeZone(FUSO);
        return f;
    }

    private static String semSeparador(String texto) {
        return texto == null ? "" : texto.replace('|', '/');
    }
}
