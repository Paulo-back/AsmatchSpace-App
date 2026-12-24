package br.fmu.projetoasthmaspace;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

import br.fmu.projetoasthmaspace.Core.Domain.Diario.DiarioParser;
import br.fmu.projetoasthmaspace.Core.Domain.Diario.DiarioResponse;
import br.fmu.projetoasthmaspace.Core.Domain.Diario.HistoricoDiario;

public class HistoricoDiarioTest {

    private final TimeZone fuso = TimeZone.getDefault();
    private final HistoricoDiario historico = new HistoricoDiario();

    @After
    public void restaurarFuso() {
        TimeZone.setDefault(fuso);
    }

    private static List<DiarioResponse> pagina(int primeiroId, int quantos, String data) {
        List<DiarioResponse> lista = new ArrayList<>();
        for (int i = 0; i < quantos; i++) {
            DiarioResponse r = new DiarioResponse();
            r.id = (long) primeiroId + i;
            r.data = data;
            lista.add(r);
        }
        return lista;
    }

    @Test
    public void carregaAteCobrirOPeriodo() {
        assertTrue(historico.faltaCarregar("2026-02-10"));
        historico.adicionar(pagina(0, 50, "2026-03-01"), false);
        assertTrue(historico.faltaCarregar("2026-02-10"));
        assertEquals(1, historico.proximaPagina());

        historico.adicionar(pagina(50, 50, "2026-02-01"), false);
        assertFalse(historico.faltaCarregar("2026-02-10"));
        assertTrue(historico.faltaCarregar("2025-03-10"));
        assertEquals(50, historico.desde("2026-02-10").size());

        historico.adicionar(pagina(100, 3, "2026-01-01"), true);
        assertFalse(historico.faltaCarregar("2025-03-10"));
        assertEquals(103, historico.desde("2025-03-10").size());
    }

    @Test
    public void primeiroDiaDoPeriodoEntra() {
        historico.adicionar(pagina(0, 1, "2026-02-10"), true);
        assertEquals(1, historico.desde("2026-02-10").size());
    }

    @Test
    public void depoisDeExcluirReleAPaginaSemRepetir() {
        historico.adicionar(pagina(0, 50, "2026-03-01"), false);
        historico.remover(3L);
        assertEquals(0, historico.proximaPagina());
        List<DiarioResponse> relida = pagina(0, 51, "2026-03-01");
        relida.remove(3);
        historico.adicionar(relida, false);
        assertEquals(50, historico.desde("2026-01-01").size());
        assertEquals(1, historico.proximaPagina());
    }

    @Test
    public void paginaRepetidaOuVaziaEncerra() {
        historico.adicionar(Collections.emptyList(), false);
        assertFalse(historico.faltaCarregar("2020-01-01"));
    }

    @Test
    public void registroAntigoMostraOTituloESemIntensidade() {
        DiarioResponse antigo = new DiarioResponse();
        antigo.intensidade = "Crise noturna";
        assertEquals("Crise noturna", antigo.getTitulo());
        assertNull(antigo.getIntensidade());

        DiarioResponse novo = new DiarioResponse();
        novo.titulo = "Falta de ar";
        novo.intensidade = "Leve";
        assertEquals("Falta de ar", novo.getTitulo());
        assertEquals("Leve", novo.getIntensidade());
    }

    @Test
    public void dataNaoMudaComOFusoDoAparelho() {
        for (String id : new String[]{"America/Manaus", "America/Sao_Paulo", "Asia/Tokyo"}) {
            TimeZone.setDefault(TimeZone.getTimeZone(id));
            assertEquals("10/03/2026", DiarioParser.exibirData("2026-03-10", "dd/MM/yyyy"));
        }
        // 31/03 às 23h30 em São Paulo; fevereiro não tem dia 31
        assertEquals("2026-02-28", DiarioParser.mesesAtras(1, 1775010600000L));
    }
}
