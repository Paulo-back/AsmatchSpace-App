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
import br.fmu.projetoasthmaspace.Data.Repository.LembreteRepository;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.EstadoTarefas;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.TarefasViewModel;

/** A tela de Tarefas sem a tela: ViewModel e Repository de verdade, servidor falso. */
public class TarefasViewModelTest {

    private static final String HOJE = "instanciasDeHoje";
    private static final String STATUS = "atualizarStatus";

    @Rule
    public InstantTaskExecutorRule naHora = new InstantTaskExecutorRule();

    private final ServidorFalso servidor = new ServidorFalso();
    private TarefasViewModel vm;

    @Before
    public void preparar() {
        vm = new TarefasViewModel(
                new LembreteRepository(servidor.api, new AlarmesFalsos(), () -> "ana"));
    }

    private static LembreteInstancia tarefa(long id, String horario, String status) {
        LembreteInstancia t = new LembreteInstancia();
        t.instanciaId = id;
        t.titulo = "Bombinha";
        t.horario = horario;
        t.status = status;
        return t;
    }

    /** Fora de ordem, como o servidor pode mandar. */
    private static List<LembreteInstancia> quatro() {
        return new ArrayList<>(Arrays.asList(
                tarefa(1, "20:00:00", "PENDENTE"),
                tarefa(2, "08:00:00", "IGNORADO"),
                tarefa(3, "12:00:00", "CONCLUIDO"),
                tarefa(4, "07:00:00", "CONCLUIDO")));
    }

    private void abrir() {
        vm.carregar();
        servidor.responder(HOJE, quatro());
    }

    private EstadoTarefas estado() {
        return vm.estado().getValue();
    }

    /** Pendentes, uma barra e concluídas. */
    private String ids() {
        StringBuilder s = new StringBuilder();
        for (LembreteInstancia t : estado().pendentes) s.append(t.instanciaId);
        s.append("/");
        for (LembreteInstancia t : estado().concluidas) s.append(t.instanciaId);
        return s.toString();
    }

    @Test
    public void separaEOrdenaPorHorario() {
        abrir();
        assertEquals("21/43", ids());
        assertEquals("2 tarefas pendentes", estado().resumo);
        assertFalse(estado().carregando);
    }

    @Test
    public void resumoAcompanhaAQuantidade() {
        abrir();
        vm.concluir(estado().pendentes.get(0));
        assertEquals("1 tarefa pendente", estado().resumo);
        vm.concluir(estado().pendentes.get(0));
        assertEquals("0 tarefas pendentes", estado().resumo);
    }

    @Test
    public void diaSemTarefas() {
        vm.carregar();
        assertEquals("", estado().resumo);
        servidor.responder(HOJE, new ArrayList<>());
        assertEquals("Nenhuma tarefa para hoje.", estado().resumo);
    }

    @Test
    public void falhaNaPrimeiraCargaAvisaEPermiteTentarDeNovo() {
        vm.carregar();
        vm.carregar();
        assertEquals(1, servidor.abertos(HOJE));
        servidor.semRede(HOJE);
        assertEquals("Não foi possível carregar as tarefas.", estado().resumo);
        assertEquals("Falha de conexão!", vm.mensagem().getValue());
        assertFalse(estado().carregando);
        abrir();
        assertEquals("21/43", ids());
    }

    @Test
    public void falhaAoRecarregarMantemALista() {
        abrir();
        vm.carregar();
        servidor.recusar(HOJE, 500, "");
        assertEquals("21/43", ids());
        assertEquals("2 tarefas pendentes", estado().resumo);
        assertEquals("Erro ao buscar as tarefas (500)", vm.mensagem().getValue());
    }

    @Test
    public void concluirMudaNaHoraEEnviaUmaVez() {
        abrir();
        LembreteInstancia t = estado().pendentes.get(0);
        vm.concluir(t);
        vm.concluir(t);
        assertEquals("1/423", ids());
        assertEquals(1, servidor.abertos(STATUS));
        assertEquals("[2, CONCLUIDO]", servidor.dados(STATUS));
        servidor.responder(STATUS, null);
        assertEquals("1/423", ids());
        assertNull(vm.mensagem().getValue());
    }

    @Test
    public void concluirRecusadoDesfazNoMesmoLugarEDizOMotivo() {
        abrir();
        vm.concluir(estado().pendentes.get(0));
        servidor.recusar(STATUS, 404, "{\"mensagem\":\"Instância não encontrada\"}");
        assertEquals("21/43", ids());
        assertEquals("IGNORADO", estado().pendentes.get(0).status);
        assertEquals("Instância não encontrada", vm.mensagem().getValue());
        vm.mensagemMostrada();
        assertNull(vm.mensagem().getValue());
    }

    @Test
    public void reabrirMudaNaHoraEDesfazSeFalhar() {
        abrir();
        vm.reabrir(estado().concluidas.get(0));
        assertEquals("421/3", ids());
        assertEquals("[4, PENDENTE]", servidor.dados(STATUS));
        servidor.semRede(STATUS);
        assertEquals("21/43", ids());
        assertEquals("Falha de conexão!", vm.mensagem().getValue());
    }

    /** A lista pedida antes da mudança não vale: pede outra, sem deixar a tela presa carregando. */
    @Test
    public void marcarDuranteUmaRecargaPedeAListaDeNovo() {
        abrir();
        vm.carregar();
        vm.concluir(estado().pendentes.get(0));
        servidor.responder(STATUS, null);
        servidor.responder(HOJE, quatro());
        assertEquals("1/423", ids());
        assertTrue(estado().carregando);

        List<LembreteInstancia> nova = quatro();
        nova.get(1).status = "CONCLUIDO";
        servidor.responder(HOJE, nova);
        assertEquals("1/423", ids());
        assertFalse(estado().carregando);
    }
}
