package br.fmu.projetoasthmaspace;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteInstancia;
import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteTemplate;
import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteTemplateRequest;
import br.fmu.projetoasthmaspace.Data.Repository.LembreteRepository;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.EstadoLembretes;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.EstadoLembretes.Filtro;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.LembretesViewModel;

/** A tela de Lembretes sem a tela: ViewModel e Repository de verdade, servidor e alarmes falsos. */
public class LembretesViewModelTest {

    private static final String LISTAR = "listarInstanciasPorPeriodo";
    private static final String TEMPLATES = "listarTemplates";
    private static final String STATUS = "atualizarStatus";

    @Rule
    public InstantTaskExecutorRule naHora = new InstantTaskExecutorRule();

    private final ServidorFalso servidor = new ServidorFalso();
    private final AlarmesFalsos alarmes = new AlarmesFalsos();
    private String token = "ana";
    private LembretesViewModel vm;

    @Before
    public void preparar() {
        vm = new LembretesViewModel(
                new LembreteRepository(servidor.api, alarmes, () -> token), () -> "2026-03-10");
    }

    private static LembreteInstancia dia(long id, String data, String horario, String status) {
        LembreteInstancia i = new LembreteInstancia();
        i.instanciaId = id;
        i.templateId = 7L;
        i.titulo = "Bombinha " + id;
        i.data = data;
        i.horario = horario;
        i.status = status;
        return i;
    }

    private static LembreteTemplate template(long id) {
        LembreteTemplate t = new LembreteTemplate();
        t.id = id;
        t.titulo = "Bombinha";
        t.horario = "08:30:00";
        t.dataInicio = "2026-03-10";
        t.tipoRecorrencia = "DIARIA";
        return t;
    }

    private static List<LembreteInstancia> tresDias() {
        return new ArrayList<>(Arrays.asList(
                dia(1, "2026-03-09", "08:00:00", "CONCLUIDO"),
                dia(2, "2026-03-10", "20:00:00", "PENDENTE"),
                dia(3, "2026-03-10", "08:00:00", "IGNORADO"),
                dia(4, "2026-03-11", "08:00:00", "PENDENTE")));
    }

    private void abrirCom(List<LembreteInstancia> lista) {
        vm.carregar();
        servidor.responder(LISTAR, lista);
    }

    private EstadoLembretes estado() {
        return vm.estado().getValue();
    }

    private String ids() {
        StringBuilder s = new StringBuilder();
        for (List<LembreteInstancia> dia : estado().dias.values())
            for (LembreteInstancia i : dia) s.append(i.instanciaId);
        return s.toString();
    }

    private String status(long id) {
        for (List<LembreteInstancia> dia : estado().dias.values())
            for (LembreteInstancia i : dia) if (i.instanciaId == id) return i.status;
        return null;
    }

    // ── Lista e filtros ──

    @Test
    public void mostraOsDiasDoMaisNovoParaOMaisAntigoECadaDiaPorHorario() {
        abrirCom(tresDias());
        assertEquals("[2026-03-11, 2026-03-10, 2026-03-09]", estado().dias.keySet().toString());
        assertEquals("4321", ids());
    }

    @Test
    public void contagensNaoMudamComOFiltro() {
        abrirCom(tresDias());
        for (Filtro f : Filtro.values()) {
            vm.filtrar(f);
            assertEquals(2, estado().hoje);
            assertEquals(3, estado().pendentes);
            assertEquals(4, estado().todos);
            assertEquals(1, estado().concluidos);
        }
    }

    @Test
    public void filtraETocarDeNovoVoltaATodos() {
        abrirCom(tresDias());
        vm.filtrar(Filtro.HOJE);
        assertEquals("32", ids());
        vm.filtrar(Filtro.PENDENTES);
        assertEquals("432", ids());
        vm.filtrar(Filtro.CONCLUIDOS);
        assertEquals("1", ids());
        vm.filtrar(Filtro.CONCLUIDOS);
        assertEquals(Filtro.TODOS, estado().filtro);
        assertEquals("4321", ids());
    }

    @Test
    public void lembraOsDiasAbertosDepoisDeRecarregar() {
        assertTrue(vm.alternarDia("2026-03-10"));
        abrirCom(tresDias());
        assertTrue(vm.diaAberto("2026-03-10"));
        assertFalse(vm.alternarDia("2026-03-10"));
        assertFalse(vm.diaAberto("2026-03-10"));
    }

    // ── Carregamento ──

    @Test
    public void naoRepeteUmCarregamentoEmAndamento() {
        vm.carregar();
        vm.carregar();
        assertEquals(1, servidor.abertos(LISTAR));
        assertTrue(estado().carregando);
        assertFalse(estado().carregado);
        servidor.responder(LISTAR, tresDias());
        assertFalse(estado().carregando);
        vm.carregar();
        assertEquals(1, servidor.abertos(LISTAR));
    }

    @Test
    public void trocarOPeriodoDuranteOCarregamentoMostraONovoPeriodo() {
        vm.carregar();
        vm.trocarPeriodo(30);
        servidor.responderUltimo(LISTAR, tresDias());
        servidor.responder(LISTAR, new ArrayList<>()); // a dos 7 dias chega atrasada
        assertEquals(30, estado().periodo);
        assertEquals(4, estado().todos);
    }

    @Test
    public void seATrocaDePeriodoFalharOBotaoVoltaAoQueEstaNaTela() {
        abrirCom(tresDias());
        vm.trocarPeriodo(30);
        assertEquals(30, servidor.dado(LISTAR));
        servidor.semRede(LISTAR);
        assertEquals(7, estado().periodo);
        assertEquals(4, estado().todos);
        assertFalse(estado().carregando);
        assertEquals("Falha de conexão!", vm.mensagem().getValue());
        vm.mensagemMostrada();
        assertNull(vm.mensagem().getValue());
    }

    @Test
    public void falhaNaPrimeiraVezNaoDizQueNaoHaLembretes() {
        vm.carregar();
        servidor.recusar(LISTAR, 500, "");
        assertFalse(estado().carregado);
        assertEquals("Erro ao buscar lembretes (500)", vm.mensagem().getValue());
    }

    // ── Concluir ──

    @Test
    public void concluirMarcaNaHoraEDesfazSeOServidorRecusar() {
        abrirCom(tresDias());
        LembreteInstancia ignorado = estado().dias.get("2026-03-10").get(0);
        vm.concluir(ignorado);
        assertEquals(2, estado().concluidos);
        vm.concluir(ignorado); // segundo toque não envia de novo
        assertEquals(1, servidor.abertos(STATUS));
        servidor.semRede(STATUS);
        assertEquals("IGNORADO", status(3));
        assertEquals(1, estado().concluidos);
    }

    @Test
    public void concluidoContinuaConcluidoSeChegarUmaListaAntiga() {
        abrirCom(tresDias());
        vm.carregar();
        vm.concluir(estado().dias.get("2026-03-11").get(0));
        servidor.responder(LISTAR, tresDias());
        servidor.responder(STATUS, null);
        assertEquals("CONCLUIDO", status(4));
    }

    // ── Criar, editar e excluir ──

    @Test
    public void criarAgendaAvisaERecarrega() {
        preencherNovo();
        vm.salvar();
        servidor.responder("criarTemplate", template(7));
        conferirAlarmeDo7();
        assertEquals("Lembrete salvo!", vm.mensagem().getValue());
        assertEquals(1, servidor.abertos(LISTAR));
    }

    private void preencherNovo() {
        vm.abrirNovo();
        vm.rascunho().titulo = " Bombinha ";
        vm.rascunho().horario = "08:30";
    }

    private LembreteTemplateRequest enviado() {
        return (LembreteTemplateRequest) servidor.dado("criarTemplate");
    }

    private void recusa(String motivo) {
        vm.salvar();
        assertEquals(motivo, vm.mensagem().getValue());
        assertEquals(0, servidor.abertos("criarTemplate"));
    }

    private void conferirAlarmeDo7() {
        assertEquals("[7]", alarmes.agendados.keySet().toString());
        assertEquals(8, alarmes.agendados.get(7L).hora);
        assertEquals(30, alarmes.agendados.get(7L).minuto);
    }

    @Test
    public void mostraOMotivoDoServidorENaoAgenda() {
        preencherNovo();
        vm.salvar();
        servidor.recusar("criarTemplate", 400, "{\"mensagem\":\"Escolha outra data.\"}");
        assertEquals("Escolha outra data.", vm.mensagem().getValue());
        assertTrue(alarmes.agendados.isEmpty());
        assertEquals(0, servidor.abertos(LISTAR));
    }

    @Test
    public void editarTrocaOAlarmePeloQueOServidorConfirmou() {
        alarmes.agendar(template(7));
        vm.abrirEdicao(7);
        vm.abrirEdicao(7);
        assertEquals(1, servidor.abertos(TEMPLATES));
        servidor.responder(TEMPLATES, Arrays.asList(template(6), template(7)));
        assertTrue(estado().janelaAberta && vm.rascunho().editando());
        assertEquals("08:30", vm.rascunho().horario);

        LembreteTemplate confirmado = template(7);
        confirmado.dataInicio = "2026-03-20";
        vm.rascunho().titulo = "X";
        vm.salvar();
        assertEquals(7L, servidor.dado("atualizarTemplate"));
        servidor.responder("atualizarTemplate", confirmado);
        assertEquals("2026-03-20", alarmes.agendados.get(7L).data);
        assertFalse(estado().janelaAberta);
        assertEquals("Lembrete atualizado!", vm.mensagem().getValue());
    }

    // ── Janela ──

    /** Ao girar, a tela nova desenha de novo o estado e lê o rascunho. */
    @Test
    public void janelaContinuaAbertaComOQueFoiEscolhido() {
        preencherNovo();
        vm.abrirNovo(); // não começa outro por cima
        assertTrue(estado().janelaAberta);
        assertEquals("08:30", vm.rascunho().horario);

        vm.abrirEdicao(7);
        servidor.responder(TEMPLATES, Arrays.asList(template(7)));
        assertFalse(vm.rascunho().editando());

        vm.descartar();
        assertFalse(estado().janelaAberta);
        vm.abrirNovo();
        assertNull(vm.rascunho().horario);
    }

    @Test
    public void falhaMantemAJanelaEToqueDuploEnviaUmaVez() {
        preencherNovo();
        vm.salvar();
        vm.salvar();
        assertEquals(1, servidor.abertos("criarTemplate"));
        assertTrue(estado().salvando);
        servidor.semRede("criarTemplate");
        assertTrue(estado().janelaAberta);
        assertFalse(estado().salvando);
        assertTrue(vm.mensagem().getValue().contains("confira a lista"));

        vm.salvar();
        servidor.responder("criarTemplate", template(7));
        assertFalse(estado().janelaAberta);
    }

    @Test
    public void confirmacaoDoAnteriorNaoFechaAJanelaAbertaDepois() {
        preencherNovo();
        vm.salvar();
        vm.descartar();
        vm.abrirNovo();
        vm.rascunho().titulo = "Outro";
        servidor.responder("criarTemplate", template(7));
        assertEquals("Outro", vm.rascunho().titulo);
    }

    @Test
    public void confereOsCamposAntesDeEnviar() {
        vm.abrirNovo();
        recusa("Informe o título.");
        vm.rascunho().titulo = "Bombinha";
        recusa("Selecione o horário.");
        vm.rascunho().horario = "08:30";
        vm.rascunho().recorrencia = "SEMANAL";
        recusa("Selecione ao menos um dia.");
        vm.rascunho().dias.addAll(Arrays.asList(5, 1, 3));
        vm.rascunho().dataFim = "2026-03-09";
        recusa("A data final não pode ser antes do início.");
        vm.rascunho().dataFim = "2026-03-10";
        vm.salvar();
        assertEquals("1,3,5", enviado().diasSemana);
        assertEquals("2026-03-10", enviado().dataFim);
    }

    @Test
    public void semRepeticaoNaoEnviaDiasNemDataFinal() {
        preencherNovo();
        vm.rascunho().dias.add(2);
        vm.rascunho().dataFim = "2026-03-01";
        vm.salvar();
        assertEquals("Bombinha", enviado().titulo);
        assertEquals("08:30:00", enviado().horario);
        assertEquals("2026-03-10", enviado().dataInicio); // não escolhida: começa hoje
        assertEquals("NENHUMA", enviado().tipoRecorrencia);
        assertNull(enviado().dataFim);
        assertNull(enviado().diasSemana);
        assertNull(enviado().removerDataFim);
    }

    private LembreteTemplateRequest editar(LembreteTemplate t, String novaDataFim) {
        vm.abrirEdicao(t.id);
        servidor.responder(TEMPLATES, Arrays.asList(t));
        vm.rascunho().titulo = "X";
        vm.rascunho().dataFim = novaDataFim;
        vm.salvar();
        return (LembreteTemplateRequest) servidor.todos("atualizarTemplate")[1];
    }

    @Test
    public void apagarADataFinalEPedidoAoServidor() {
        LembreteTemplate t = template(7);
        t.tipoRecorrencia = "SEMANAL";
        t.diasSemana = "2,7";
        t.dataFim = "2026-04-01";
        LembreteTemplateRequest pedido = editar(t, null);
        assertEquals(Boolean.TRUE, pedido.removerDataFim);
        assertEquals("2,7", pedido.diasSemana);
    }

    @Test
    public void lembreteAntigoComDatasErradasAindaPodeSerEditado() {
        LembreteTemplate t = template(7);
        t.dataFim = "2026-03-01";
        assertEquals("X", editar(t, "2026-03-01").titulo);
    }

    @Test
    public void editarLembreteQueNaoExisteMaisAvisa() {
        vm.abrirEdicao(7);
        servidor.responder(TEMPLATES, Arrays.asList(template(6)));
        assertNull(vm.rascunho());
        assertEquals("Não foi possível abrir o lembrete.", vm.mensagem().getValue());
    }

    @Test
    public void asTresFormasDeExcluirAjustamOAlarme() {
        alarmes.agendar(template(7));
        LembreteInstancia dia = dia(4, "2026-03-11", "08:00:00", "PENDENTE");

        vm.excluirDia(dia);
        servidor.responder("deletarInstancia", null);
        assertEquals("[7 2026-03-11]", alarmes.pulados.toString());
        assertTrue(alarmes.agendados.containsKey(7L));

        vm.excluirDiaEProximos(dia);
        servidor.responder("deletarInstanciaEFuturas", null);
        assertTrue(alarmes.agendados.isEmpty());
        LembreteTemplate encurtado = template(7);
        encurtado.dataFim = "2026-03-10";
        servidor.responder(TEMPLATES, Arrays.asList(encurtado)); // ainda toca nos dias anteriores
        assertEquals("2026-03-10", alarmes.agendados.get(7L).dataFim);

        vm.excluir(7);
        servidor.responder("deletarTemplate", null);
        assertTrue(alarmes.agendados.isEmpty());
        assertEquals("[7]", alarmes.historicoApagado.toString());
    }

    @Test
    public void erroAoExcluirMantemOAlarme() {
        alarmes.agendar(template(7));
        vm.excluir(7);
        servidor.recusar("deletarTemplate", 500, "");
        assertEquals("Erro ao excluir (500)", vm.mensagem().getValue());
        conferirAlarmeDo7();
    }

    // ── Conferência dos alarmes ──

    @Test
    public void aoCarregarCancelaOrfaosERecriaOsQueFaltam() {
        alarmes.agendar(template(5));
        abrirCom(tresDias());
        servidor.responder(TEMPLATES, Arrays.asList(template(7)));
        conferirAlarmeDo7();
        assertEquals("[5]", alarmes.historicoApagado.toString());
    }

    @Test
    public void semRedeNaoCancelaNenhumAlarme() {
        alarmes.agendar(template(5));
        abrirCom(tresDias());
        servidor.semRede(TEMPLATES);
        assertEquals("[5]", alarmes.agendados.keySet().toString());
        assertNull(vm.mensagem().getValue());
    }

    @Test
    public void listaDeAntesDaExclusaoNaoTrazOAlarmeDeVolta() {
        alarmes.agendar(template(7));
        abrirCom(tresDias());
        vm.excluir(7);
        servidor.responder("deletarTemplate", null);
        servidor.responder(TEMPLATES, Arrays.asList(template(7))); // pedida antes de excluir
        assertTrue(alarmes.agendados.isEmpty());
    }

    // ── Saída da conta ──

    @Test
    public void respostaDepoisDeSairDaContaNaoCriaAlarme() {
        preencherNovo();
        vm.salvar();
        abrirCom(tresDias());
        for (String depois : new String[]{null, "bia"}) {
            token = depois;
            if (depois == null) servidor.responder("criarTemplate", template(7));
            else servidor.responder(TEMPLATES, Arrays.asList(template(7)));
            assertTrue(alarmes.agendados.isEmpty());
        }
        assertNull(vm.mensagem().getValue());
    }
}
