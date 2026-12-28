package br.fmu.projetoasthmaspace;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;
import java.util.TimeZone;

import br.fmu.projetoasthmaspace.Core.Util.LembreteAgendado;

public class LembreteAgendadoTest {

    /** 2026-03-10 é uma terça-feira. */
    private static long em(int dia, int hora, int minuto) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("America/Sao_Paulo"));
        c.clear();
        c.set(2026, Calendar.MARCH, dia, hora, minuto);
        return c.getTimeInMillis();
    }

    private static LembreteAgendado lembrete(String recorrencia, String dataFim) {
        return new LembreteAgendado("Bombinha", "Hora do remédio", 8, 30, recorrencia,
                null, "2026-03-10", 7L, dataFim);
    }

    private static String proximaData(LembreteAgendado l, long agora) {
        LembreteAgendado p = l.proximo(agora);
        return p == null ? null : p.data;
    }

    @Test
    public void horarioFuturoFicaNaPropriaData() {
        LembreteAgendado p = lembrete("NENHUMA", null).proximo(em(10, 8, 0));
        assertEquals("2026-03-10", p.data);
        assertEquals(em(10, 8, 30), p.disparoEmMillis());
    }

    @Test
    public void horarioPassadoAvancaConformeARepeticao() {
        assertNull(proximaData(lembrete("NENHUMA", null), em(10, 9, 0)));
        assertEquals("2026-03-11", proximaData(lembrete("DIARIA", null), em(10, 9, 0)));
        assertEquals("2026-03-17", proximaData(lembrete("SEMANAL", null), em(10, 9, 0)));
    }

    @Test
    public void semanalAtrasadoMantemODiaDaSemana() {
        assertEquals("2026-03-17", proximaData(lembrete("SEMANAL", null), em(11, 0, 20)));
    }

    @Test
    public void naoPassaDaDataFinal() {
        assertEquals("2026-03-12", proximaData(lembrete("DIARIA", "2026-03-12"), em(11, 9, 0)));
        assertNull(proximaData(lembrete("DIARIA", "2026-03-12"), em(12, 9, 0)));
    }

    @Test
    public void dataFinalSobreviveAReinicioSeguidos() {
        LembreteAgendado l = lembrete("DIARIA", "2026-03-12");
        l = LembreteAgendado.ler(l.proximo(em(10, 9, 0)).gravar());
        l = LembreteAgendado.ler(l.proximo(em(11, 9, 0)).gravar());
        assertEquals("2026-03-12", l.dataFim);
        assertNull(l.proximo(em(12, 9, 0)));
    }

    @Test
    public void leFormatoDeSeteCamposDasVersoesAnteriores() {
        LembreteAgendado l = LembreteAgendado.ler("Bombinha|Oi|8|30|DIARIA|2026-03-10|7");
        assertNotNull(l);
        assertNull(l.dataFim);
        assertEquals("lembrete_7", l.chave());
    }

    @Test
    public void entradaInvalidaNaoDerrubaAsOutras() {
        assertNull(LembreteAgendado.ler(null));
        assertNull(LembreteAgendado.ler("a|b|8|30|DIARIA|2026-03-10"));
        assertNull(LembreteAgendado.ler("a|b|x|30|DIARIA|2026-03-10|7"));
        assertNull(new LembreteAgendado("a", "b", 8, 0, "DIARIA", null, "invalida", 7L, null).proximo(0));
    }

    @Test
    public void gravarELerPreservaTodosOsCampos() {
        LembreteAgendado l = new LembreteAgendado("Manhã | \"noite\" {1}\n💊", "Oi|tchau", 8, 5, "SEMANAL",
                "1,3,7", "2026-03-10", 7L, "2026-04-01");
        LembreteAgendado lido = LembreteAgendado.ler(l.gravar());
        assertEquals(l.titulo, lido.titulo);
        assertEquals(l.mensagem, lido.mensagem);
        assertEquals(8, lido.hora);
        assertEquals(5, lido.minuto);
        assertEquals("SEMANAL", lido.recorrencia);
        assertEquals("1,3,7", lido.diasSemana);
        assertEquals("2026-03-10", lido.data);
        assertEquals(7L, lido.templateId);
        assertEquals("2026-04-01", lido.dataFim);
    }

    @Test
    public void formatoAntigoViraJsonAoSerGravado() {
        LembreteAgendado antigo = LembreteAgendado.ler(
                "Bombinha|Oi|8|30|DIARIA|2026-03-10|7|2026-03-12");
        String novo = antigo.gravar();
        assertEquals('{', novo.charAt(0));
        assertEquals("Bombinha", LembreteAgendado.ler(novo).titulo);
        assertEquals("2026-03-12", LembreteAgendado.ler(novo).dataFim);
    }

    @Test
    public void jsonIncompletoOuCorrompidoEIgnorado() {
        assertNull(LembreteAgendado.ler(""));
        assertNull(LembreteAgendado.ler("{}"));
        assertNull(LembreteAgendado.ler("{\"titulo\":\"a\""));
        assertNull(LembreteAgendado.ler("[1,2]"));
        assertNull(LembreteAgendado.ler(lembrete("DIARIA", null).gravar().replace("30", "\"x\"")));
    }

    private static LembreteAgendado semanal(String dias, String inicio, String dataFim) {
        return new LembreteAgendado("Bombinha", "Oi", 8, 30, "SEMANAL", dias, inicio, 7L, dataFim);
    }

    /** Simula os disparos em sequência: cada um reagenda a partir do anterior, já gravado e lido. */
    private static String disparos(LembreteAgendado l, long agora, int quantos) {
        StringBuilder dias = new StringBuilder();
        for (int i = 0; i < quantos; i++) {
            l = l.proximo(agora);
            if (l == null) return dias.append("fim").toString();
            dias.append(l.data.substring(8)).append(' ');
            agora = l.disparoEmMillis() + 60_000L;
            l = LembreteAgendado.ler(l.gravar());
        }
        return dias.toString().trim();
    }

    @Test
    public void semanalTocaEmTodosOsDiasEscolhidos() {
        // Começa na terça 10, que não é um dos dias: qua 11, sex 13, seg 16, qua 18
        assertEquals("11 13 16 18", disparos(semanal("1,3,5", "2026-03-10", null), em(10, 7, 0), 4));
    }

    @Test
    public void semanalComUmDiaSoRepeteACadaSeteDias() {
        assertEquals("10 17 24", disparos(semanal("2", "2026-03-10", null), em(10, 7, 0), 3));
    }

    @Test
    public void semanalNumeraDomingoComoSete() {
        assertEquals("15 16 22", disparos(semanal("1,7", "2026-03-10", null), em(10, 7, 0), 3));
        assertEquals("10 11 12 13 14 15 16 17",
                disparos(semanal("1,2,3,4,5,6,7", "2026-03-10", null), em(10, 7, 0), 8));
    }

    @Test
    public void semanalDoDiaCujoHorarioPassouVaiParaOProximoDiaEscolhido() {
        assertEquals("13", disparos(semanal("2,5", "2026-03-10", null), em(10, 9, 0), 1));
    }

    @Test
    public void semanalAtrasadoParaODiaSeguinteNaoPulaDia() {
        // O disparo de terça só aconteceu na quarta de madrugada; quarta também é dia de tocar
        assertEquals("11", disparos(semanal("2,3", "2026-03-10", null), em(11, 0, 20), 1));
    }

    @Test
    public void semanalComInicioFuturoOuDataFinal() {
        assertEquals("20 23", disparos(semanal("1,5", "2026-03-18", null), em(10, 7, 0), 2));
        assertEquals("11 13 fim", disparos(semanal("1,3,5", "2026-03-10", "2026-03-15"), em(10, 7, 0), 4));
        assertNull(semanal("1", "2026-03-10", "2026-03-15").proximo(em(10, 7, 0)));
    }

    @Test
    public void diasInvalidosNaoTravamOCalculo() {
        for (String dias : new String[]{null, "", "0", "8", "x", "1,", ","}) {
            assertNull(semanal(dias, "2026-03-10", null).diasSemana);
            assertEquals("10 17", disparos(semanal(dias, "2026-03-10", null), em(10, 7, 0), 2));
        }
    }

    @Test
    public void reconheceQuandoARepeticaoDifereDoServidor() {
        LembreteAgendado antigo = LembreteAgendado.ler("Bombinha|Oi|8|30|SEMANAL|2026-03-10|7|");
        assertFalse(antigo.mesmaRepeticao("SEMANAL", "1,3,5", null));
        LembreteAgendado novo = semanal("1,3,5", "2026-03-10", null);
        assertTrue(novo.mesmaRepeticao("SEMANAL", "1,3,5", null));
        assertFalse(novo.mesmaRepeticao("SEMANAL", "1,3", null));
        assertFalse(novo.mesmaRepeticao("SEMANAL", "1,3,5", "2026-04-01"));
        // O servidor guarda os dias mesmo depois de o lembrete virar diário
        assertTrue(lembrete("DIARIA", null).mesmaRepeticao("DIARIA", "1,3,5", null));
    }

    @Test
    public void dataFinalNaoPodeSerAntesDoInicio() {
        assertTrue(LembreteAgendado.terminaAntesDeComecar("2026-03-10", "2026-03-09"));
        assertTrue(LembreteAgendado.terminaAntesDeComecar("2026-01-01", "2025-12-31"));
        assertFalse(LembreteAgendado.terminaAntesDeComecar("2026-03-10", "2026-03-10"));
        assertFalse(LembreteAgendado.terminaAntesDeComecar("2026-03-10", "2026-04-01"));
        assertFalse(LembreteAgendado.terminaAntesDeComecar("2026-03-10", null));
        assertFalse(LembreteAgendado.terminaAntesDeComecar("2026-03-10", ""));
    }

    @Test
    public void seguintePulaSomenteODiaRemovido() {
        long antes = em(10, 7, 0);
        assertEquals("2026-03-11", lembrete("DIARIA", null).seguinte(antes).data);
        assertEquals("2026-03-13", semanal("2,5", "2026-03-10", null).seguinte(antes).data);
        assertEquals("2026-03-17", lembrete("SEMANAL", null).seguinte(antes).data);
        assertNull(lembrete("DIARIA", "2026-03-10").seguinte(antes));
        // Alarme atrasado de um dia antigo: vai para o próximo que ainda não passou
        assertEquals("2026-03-15", lembrete("DIARIA", null).seguinte(em(14, 9, 0)).data);
    }
}
