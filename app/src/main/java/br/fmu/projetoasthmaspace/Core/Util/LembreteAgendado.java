package br.fmu.projetoasthmaspace.Core.Util;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteTemplate;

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
    public final String diasSemana;  // "1,3,5" = seg, qua, sex; null se não for semanal ou for desconhecido
    public final String data;        // yyyy-MM-dd do disparo
    public final long templateId;
    public final String dataFim;     // yyyy-MM-dd ou null

    public LembreteAgendado(String titulo, String mensagem, int hora, int minuto,
                            String recorrencia, String diasSemana, String data,
                            long templateId, String dataFim) {
        this.titulo = titulo;
        this.mensagem = mensagem;
        this.hora = hora;
        this.minuto = minuto;
        this.recorrencia = recorrencia;
        this.diasSemana = diasValidos(recorrencia, diasSemana);
        this.data = data;
        this.templateId = templateId;
        this.dataFim = dataFim == null || dataFim.isEmpty() ? null : dataFim;
    }

    /** Lê o JSON atual ou o texto separado por barra das versões antigas. Devolve null se for inválido. */
    public static LembreteAgendado ler(String valor) {
        if (valor == null) return null;
        LembreteAgendado lembrete = lerJson(valor);
        return lembrete != null ? lembrete : lerFormatoAntigo(valor);
    }

    private static LembreteAgendado lerJson(String valor) {
        try {
            JsonObject j = JsonParser.parseString(valor).getAsJsonObject();
            return new LembreteAgendado(j.get("titulo").getAsString(), j.get("mensagem").getAsString(),
                    j.get("hora").getAsInt(), j.get("minuto").getAsInt(),
                    j.get("recorrencia").getAsString(),
                    j.has("diasSemana") ? j.get("diasSemana").getAsString() : null,
                    j.get("data").getAsString(),
                    j.get("templateId").getAsLong(),
                    j.has("dataFim") ? j.get("dataFim").getAsString() : null);
        } catch (RuntimeException e) { // JSON malformado, campo ausente ou de outro tipo
            return null;
        }
    }

    /** titulo|mensagem|hora|minuto|recorrencia|data|templateId|dataFim */
    private static LembreteAgendado lerFormatoAntigo(String valor) {
        String[] p = valor.split("\\|");
        if (p.length < 7) return null;
        try {
            return new LembreteAgendado(p[0], p[1], Integer.parseInt(p[2]), Integer.parseInt(p[3]),
                    p[4], null, p[5], Long.parseLong(p[6]), p.length >= 8 ? p[7] : null);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public String gravar() {
        JsonObject j = new JsonObject();
        j.addProperty("titulo", titulo == null ? "" : titulo);
        j.addProperty("mensagem", mensagem == null ? "" : mensagem);
        j.addProperty("hora", hora);
        j.addProperty("minuto", minuto);
        j.addProperty("recorrencia", recorrencia == null ? "NENHUMA" : recorrencia);
        if (diasSemana != null) j.addProperty("diasSemana", diasSemana);
        j.addProperty("data", data);
        j.addProperty("templateId", templateId);
        if (dataFim != null) j.addProperty("dataFim", dataFim);
        return j.toString();
    }

    /** O alarme de um lembrete vindo do servidor. */
    public static LembreteAgendado de(LembreteTemplate t) {
        String[] horario = t.horario.split(":");
        return new LembreteAgendado(t.titulo, "Lembrete programado!",
                Integer.parseInt(horario[0]), Integer.parseInt(horario[1]),
                t.tipoRecorrencia, t.diasSemana, t.dataInicio, t.id, t.dataFim);
    }

    /** Datas em yyyy-MM-dd; sem data final, nunca. */
    public static boolean terminaAntesDeComecar(String dataInicio, String dataFim) {
        return dataFim != null && !dataFim.isEmpty() && dataFim.compareTo(dataInicio) < 0;
    }

    /** Falso quando faltam ou mudaram os dias da semana ou a data final em relação ao servidor. */
    public boolean mesmaRepeticao(String recorrenciaServidor, String diasServidor, String dataFimServidor) {
        boolean perdeuDataFim = dataFim == null && dataFimServidor != null && !dataFimServidor.isEmpty();
        return !perdeuDataFim
                && Objects.equals(diasSemana, diasValidos(recorrenciaServidor, diasServidor));
    }

    public int requestCode() {
        return (int) templateId;
    }

    public String chave() {
        return chave(requestCode());
    }

    public static String chave(int requestCode) {
        return "lembrete_" + requestCode;
    }

    /** Horário exato de {@link #data}, ou -1 se a data for inválida. */
    public long disparoEmMillis() {
        Calendar c = horarioEm(data);
        return c == null ? -1 : c.getTimeInMillis();
    }

    /**
     * O mesmo lembrete na primeira data que ainda não passou e, se for semanal, num dos dias escolhidos.
     * Um semanal sem os dias (registro antigo) repete a cada 7 dias até o servidor informá-los.
     * Devolve null se ele não se repete, se o tratamento já terminou ou se a data for inválida.
     */
    public LembreteAgendado proximo(long agora) {
        Calendar c = horarioEm(data);
        if (c == null) return null;

        int passo = "DIARIA".equals(recorrencia) || diasSemana != null ? 1
                : "SEMANAL".equals(recorrencia) ? 7 : 0;
        while (c.getTimeInMillis() < agora || !tocaNoDia(c)) {
            if (passo == 0) return null;
            c.add(Calendar.DAY_OF_MONTH, passo);
        }

        String novaData = formato().format(c.getTime());
        // yyyy-MM-dd: a ordem alfabética é a ordem das datas
        if (dataFim != null && novaData.compareTo(dataFim) > 0) return null;

        return new LembreteAgendado(titulo, mensagem, hora, minuto, recorrencia,
                diasSemana, novaData, templateId, dataFim);
    }

    /** O disparo seguinte ao de {@link #data}, ou null se ele era o último. */
    public LembreteAgendado seguinte(long agora) {
        return proximo(Math.max(agora, disparoEmMillis() + 1));
    }

    private boolean tocaNoDia(Calendar c) {
        if (diasSemana == null) return true;
        // Calendar conta de domingo = 1; o servidor, de segunda = 1 a domingo = 7
        int dia = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1;
        return diasSemana.indexOf('0' + dia) >= 0;
    }

    /** Descarta listas vazias ou inválidas, que nunca encontrariam um dia para tocar. */
    private static String diasValidos(String recorrencia, String dias) {
        return "SEMANAL".equals(recorrencia) && dias != null && dias.matches("[1-7](,[1-7])*")
                ? dias : null;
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
}
