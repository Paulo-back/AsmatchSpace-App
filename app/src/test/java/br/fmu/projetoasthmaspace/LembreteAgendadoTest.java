package br.fmu.projetoasthmaspace;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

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
                "2026-03-10", 7L, dataFim);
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
        assertNull(new LembreteAgendado("a", "b", 8, 0, "DIARIA", "invalida", 7L, null).proximo(0));
    }

    @Test
    public void gravarELerPreservaTodosOsCampos() {
        LembreteAgendado l = new LembreteAgendado("Manhã | \"noite\" {1}\n💊", "Oi|tchau", 8, 5, "SEMANAL",
                "2026-03-10", 7L, "2026-04-01");
        LembreteAgendado lido = LembreteAgendado.ler(l.gravar());
        assertEquals(l.titulo, lido.titulo);
        assertEquals(l.mensagem, lido.mensagem);
        assertEquals(8, lido.hora);
        assertEquals(5, lido.minuto);
        assertEquals("SEMANAL", lido.recorrencia);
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
}
