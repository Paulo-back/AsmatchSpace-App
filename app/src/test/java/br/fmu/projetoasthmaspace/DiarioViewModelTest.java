package br.fmu.projetoasthmaspace;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import br.fmu.projetoasthmaspace.Core.Domain.Diario.DiarioRequest;
import br.fmu.projetoasthmaspace.Core.Domain.Diario.DiarioResponse;
import br.fmu.projetoasthmaspace.Core.Util.PaginaResponse;
import br.fmu.projetoasthmaspace.Data.Repository.ArquivosPdf;
import br.fmu.projetoasthmaspace.Data.Repository.DiarioRepository;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.DiarioViewModel;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.EdicaoDeAnotacao;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.EstadoDiario;
import okhttp3.MediaType;
import okhttp3.ResponseBody;

/** A tela do Diário sem a tela: ViewModel e Repository de verdade, servidor e arquivos falsos. */
public class DiarioViewModelTest {

    private static final String LISTAR = "listarDiario";
    private static final String REGISTRAR = "registrarSintoma";
    private static final String ATUALIZAR = "atualizarDiario";
    private static final String EXCLUIR = "deletarDiario";
    private static final String PDF = "gerarPdfDiario";

    /** 10/03/2026 às 23:30 em São Paulo, já dia 11 em UTC. */
    private static final long NOITE = 1773196200000L;
    private static final long UMA_HORA = 3600000L;

    @Rule
    public InstantTaskExecutorRule naHora = new InstantTaskExecutorRule();

    private final ServidorFalso servidor = new ServidorFalso();
    private final List<String> salvos = new ArrayList<>();
    private boolean semEspaco = false;
    private long agora = NOITE;
    private DiarioViewModel vm;

    @Before
    public void preparar() {
        ArquivosPdf arquivos = (nome, conteudo) -> {
            if (semEspaco) throw new IOException("sem espaço");
            salvos.add(nome + "=" + new String(conteudo));
            return new ArquivosPdf.Salvo("content://pdf", "PDF salvo");
        };
        vm = new DiarioViewModel(new DiarioRepository(servidor.api, arquivos, () -> "ana"), () -> agora);
    }

    private static DiarioResponse registro(long id, String data, String titulo) {
        DiarioResponse r = new DiarioResponse();
        r.id = id;
        r.data = data;
        r.horario = "09:00:00";
        r.titulo = titulo;
        r.intensidade = "Leve";
        r.descricao = "texto";
        return r;
    }

    private static PaginaResponse<DiarioResponse> pagina(boolean ultima, DiarioResponse... registros) {
        String json = "{\"content\":" + new Gson().toJson(registros) + ",\"last\":" + ultima + "}";
        return new Gson().fromJson(json, new TypeToken<PaginaResponse<DiarioResponse>>() {}.getType());
    }

    /** Dois de hoje, dois do dia 9 e um do dia 1. */
    private static PaginaResponse<DiarioResponse> cinco() {
        return pagina(true, registro(5, "2026-03-10", "Tosse"), registro(4, "2026-03-10", "Chiado"),
                registro(3, "2026-03-09", "Tosse"), registro(2, "2026-03-09", "Tosse"),
                registro(1, "2026-03-01", "Tosse"));
    }

    private void abrir() {
        vm.carregar();
        servidor.responder(LISTAR, cinco());
    }

    private EstadoDiario estado() {
        return vm.estado().getValue();
    }

    private String mensagem() {
        return vm.mensagem().getValue();
    }

    private String hoje() {
        StringBuilder s = new StringBuilder();
        for (DiarioResponse r : estado().hoje) s.append(r.id);
        return s.toString();
    }

    private static EdicaoDeAnotacao campos(long id, String titulo, String intensidade) {
        return new EdicaoDeAnotacao(id, titulo, intensidade, "texto");
    }

    private void preencherNova(String titulo, String intensidade, String descricao) {
        vm.abrirNova();
        vm.novaAnotacao().titulo = titulo;
        vm.novaAnotacao().intensidade = intensidade;
        vm.novaAnotacao().descricao = descricao;
    }

    private Long digitarESalvar(EdicaoDeAnotacao... anotacoes) {
        for (EdicaoDeAnotacao a : anotacoes) vm.digitar(a);
        return vm.salvarEdicao();
    }

    // ── Lista ──

    @Test
    public void separaHojeDosAnteriores() {
        vm.carregar();
        assertTrue(estado().carregando);
        servidor.responder(LISTAR, cinco());
        assertFalse(estado().carregando);
        assertEquals("2026-03-10", estado().dia);
        assertEquals("54", hoje());
        assertEquals("[2026-03-09, 2026-03-01]", estado().anteriores.keySet().toString());
        assertEquals(2, estado().anteriores.get("2026-03-09").size());
    }

    @Test
    public void trocarPeriodoMostraOQueTemEBuscaOResto() {
        vm.carregar();
        DiarioResponse[] cheia = new DiarioResponse[50];
        for (int i = 0; i < 50; i++) cheia[i] = registro(100 - i, "2026-01-20", "Tosse");
        cheia[0] = registro(100, "2026-03-05", "Tosse");
        servidor.responder(LISTAR, pagina(false, cheia));
        assertEquals("[2026-03-05]", estado().anteriores.keySet().toString());
        assertEquals(0, servidor.abertos(LISTAR));

        vm.trocarPeriodo(3);
        assertEquals("[2026-03-05, 2026-01-20]", estado().anteriores.keySet().toString());
        assertEquals("[1, 50]", servidor.dados(LISTAR));
        assertFalse(estado().carregando);
        servidor.responder(LISTAR, pagina(true, registro(1, "2025-12-31", "Tosse")));
        assertEquals(3, estado().anteriores.size());
        assertEquals(3, estado().periodo);
    }

    @Test
    public void falhaAoCarregarTentaDeNovoQuandoATelaVolta() {
        vm.carregar();
        servidor.semRede(LISTAR);
        assertEquals("Falha de conexão!", mensagem());
        assertFalse(estado().carregando);
        assertEquals("2026-03-10", estado().dia);
        abrir();
        assertEquals("54", hoje());
        vm.carregar();
        assertEquals(0, servidor.abertos(LISTAR));
    }

    @Test
    public void viradaDoDiaPassaAsAnotacoesParaAnteriores() {
        abrir();
        agora += UMA_HORA;
        vm.carregar();
        assertEquals("2026-03-11", estado().dia);
        assertEquals("", hoje());
        assertEquals(2, estado().anteriores.get("2026-03-10").size());
    }

    // ── Nova anotação ──

    @Test
    public void registrarEnviaADataDeSaoPauloERecarrega() {
        abrir();
        preencherNova("Tosse", "Forte", "seca");
        vm.registrar();
        vm.registrar();
        assertEquals(1, servidor.abertos(REGISTRAR));
        assertTrue(estado().registrando);
        DiarioRequest enviado = (DiarioRequest) servidor.dado(REGISTRAR);
        assertEquals("2026-03-10 23:30:00", enviado.data + " " + enviado.horario);

        servidor.responder(REGISTRAR, null);
        assertTrue(vm.registrado().getValue());
        assertEquals("Sintoma registrado!", mensagem());
        assertTrue(estado().carregando);
        assertFalse(estado().registrando);
        assertFalse(estado().novaAberta);
        assertEquals(1, servidor.abertos(LISTAR));
    }

    /** Ao girar, a tela nova desenha de novo o estado e lê o rascunho. */
    @Test
    public void novaAnotacaoContinuaAbertaComOQueFoiDigitado() {
        abrir();
        preencherNova("Tosse", "Forte", "seca");
        vm.abrirNova(); // não começa outra por cima
        assertTrue(estado().novaAberta);
        assertEquals("Tosse", vm.novaAnotacao().titulo);

        vm.descartarNova();
        assertFalse(estado().novaAberta);
        vm.abrirNova();
        assertEquals("", vm.novaAnotacao().titulo);
        assertNull(vm.novaAnotacao().intensidade);
    }

    @Test
    public void novaAnotacaoIncompletaNaoEEnviada() {
        abrir();
        for (String[] c : new String[][]{{" ", "Forte", "seca"}, {"Tosse", null, "seca"}, {"Tosse", "Forte", ""}}) {
            preencherNova(c[0], c[1], c[2]);
            vm.registrar();
            assertEquals("Preencha todos os campos e escolha a intensidade", mensagem());
        }
        assertEquals(0, servidor.abertos(REGISTRAR));
    }

    @Test
    public void confirmacaoDaAnteriorNaoFechaAJanelaAbertaDepois() {
        abrir();
        preencherNova("Tosse", "Forte", "seca");
        vm.registrar();
        vm.descartarNova();
        preencherNova("Chiado", "Leve", "noite");
        servidor.responder(REGISTRAR, null);
        assertTrue(estado().novaAberta);
        assertEquals("Chiado", vm.novaAnotacao().titulo);
    }

    @Test
    public void registrarComFalhaNaoFechaAJanelaEPermiteRepetir() {
        abrir();
        preencherNova("Tosse", "Forte", "seca");
        vm.registrar();
        servidor.semRede(REGISTRAR);
        assertNull(vm.registrado().getValue());
        assertTrue(estado().novaAberta);
        assertFalse(estado().registrando);
        assertEquals("Falha na conexão. O sintoma não foi confirmado, tente de novo.", mensagem());

        agora += UMA_HORA; // a nova tentativa repete o horário, para o servidor não duplicar
        vm.registrar();
        assertEquals("23:30:00", ((DiarioRequest) servidor.dado(REGISTRAR)).horario);
        servidor.recusar(REGISTRAR, 400, "{\"mensagem\":\"Título longo demais\"}");
        assertEquals("Título longo demais", mensagem());
    }

    /** Se só a lista falhar depois de registrar, a anterior continua na tela e é trocada na volta. */
    @Test
    public void falhaAoRecarregarMantemAListaAnterior() {
        abrir();
        preencherNova("Tosse", "Forte", "seca");
        vm.registrar();
        servidor.responder(REGISTRAR, null);
        servidor.semRede(LISTAR);
        assertEquals("54", hoje());
        vm.carregar();
        servidor.responder(LISTAR, pagina(true, registro(6, "2026-03-10", "Tosse")));
        assertEquals("6", hoje());
    }

    // ── Edição ──

    @Test
    public void edicaoEnviaSoOQueMudou() {
        abrir();
        vm.editar();
        assertNull(digitarESalvar(campos(5, "Tosse", "Leve"), campos(4, "Chiado", "Forte")));
        assertEquals(1, servidor.abertos(ATUALIZAR));
        assertEquals(4L, servidor.dado(ATUALIZAR));
        assertTrue(estado().salvandoEdicao);
        servidor.responder(ATUALIZAR, registro(4, "2026-03-10", "Chiado"));
        assertFalse(estado().editando);
        assertEquals("Alterações salvas com sucesso!", mensagem());
        assertEquals(1, servidor.abertos(LISTAR));
    }

    @Test
    public void falhaParcialContinuaEditandoERepeteSoOQueFaltou() {
        abrir();
        vm.editar();
        digitarESalvar(campos(5, "A", "Leve"), campos(4, "B", "Leve"));
        servidor.responder(ATUALIZAR, registro(5, "2026-03-10", "A"));
        servidor.recusar(ATUALIZAR, 500, "");
        assertTrue(estado().editando);
        assertFalse(estado().salvandoEdicao);
        assertEquals("Não foi possível salvar a anotação (500)", mensagem());

        vm.salvarEdicao();
        assertEquals(1, servidor.abertos(ATUALIZAR));
        assertEquals(4L, servidor.dado(ATUALIZAR));
    }

    @Test
    public void duasFalhasDizemQuantas() {
        abrir();
        vm.editar();
        digitarESalvar(campos(5, "A", "Leve"), campos(4, "B", "Leve"));
        servidor.semRede(ATUALIZAR);
        servidor.semRede(ATUALIZAR);
        assertEquals("Não foi possível salvar 2 anotações. Tente de novo.", mensagem());
    }

    @Test
    public void campoVazioNaoEnviaNada() {
        abrir();
        vm.editar();
        assertEquals(Long.valueOf(4),
                digitarESalvar(campos(5, "A", "Leve"), campos(4, "", "Leve")));
        assertEquals(0, servidor.abertos(ATUALIZAR));
        assertTrue(estado().editando);
    }

    @Test
    public void registroAntigoSemIntensidadeContinuaNoFormatoAntigo() {
        DiarioResponse antigo = registro(5, "2026-03-10", null);
        antigo.intensidade = "Tosse";
        vm.carregar();
        servidor.responder(LISTAR, pagina(true, antigo));
        vm.editar();
        digitarESalvar(campos(5, "Tosse seca", null));
        assertEquals(1, servidor.abertos(ATUALIZAR));
        DiarioRequest enviado = (DiarioRequest) servidor.todos(ATUALIZAR)[1];
        assertNull(enviado.titulo);
        assertEquals("Tosse seca", enviado.intensidade);
    }

    @Test
    public void viradaDoDiaNaoTiraOQueEstaEmEdicao() {
        abrir();
        vm.editar();
        agora += UMA_HORA;
        vm.carregar();
        assertEquals("54", hoje());
        vm.salvarEdicao(); // sem mudanças, só sai da edição
        assertFalse(estado().editando);
        assertEquals("", hoje());
    }

    @Test
    public void edicaoGuardaOQueFoiDigitadoAteSalvar() {
        abrir();
        DiarioResponse chiado = estado().hoje.get(1);
        vm.editar();
        vm.digitar(campos(4, " Chiado forte ", "Forte"));
        assertTrue(estado().editando);
        assertEquals(" Chiado forte ", vm.edicaoDe(chiado).titulo);
        assertEquals("Forte", vm.edicaoDe(chiado).intensidade);
        assertEquals("Tosse", vm.edicaoDe(estado().hoje.get(0)).titulo);

        vm.salvarEdicao();
        assertEquals("Chiado forte", ((DiarioRequest) servidor.todos(ATUALIZAR)[1]).titulo);
        servidor.responder(ATUALIZAR, registro(4, "2026-03-10", "Chiado forte"));
        vm.editar();
        assertEquals("Chiado", vm.edicaoDe(chiado).titulo); // nada sobra da edição anterior
    }

    @Test
    public void excluirTiraSoAquelaSemSairDaEdicao() {
        abrir();
        vm.editar();
        vm.excluir(5);
        servidor.recusar(EXCLUIR, 500, "");
        assertEquals("54", hoje());
        assertEquals("Falha ao excluir anotação (500)", mensagem());
        vm.excluir(5);
        servidor.responder(EXCLUIR, null);
        assertEquals("4", hoje());
        assertTrue(estado().editando);
        assertEquals(0, servidor.abertos(LISTAR));
    }

    // ── PDF ──

    @Test
    public void pdfUsaOPeriodoEscolhidoEAbreUmaVez() {
        abrir();
        vm.trocarPeriodo(6);
        vm.baixarPdf();
        vm.baixarPdf();
        assertEquals(1, servidor.abertos(PDF));
        assertEquals(6, servidor.dado(PDF));
        assertTrue(estado().baixandoPdf);
        servidor.responder(PDF, ResponseBody.create("abc", MediaType.get("application/pdf")));
        assertEquals("[diario_sintomas_6meses_" + NOITE + ".pdf=abc]", salvos.toString());
        assertEquals("content://pdf", vm.pdf().getValue().uri);
        assertFalse(estado().baixandoPdf);
        vm.pdfAberto();
        assertNull(vm.pdf().getValue());
    }

    @Test
    public void pdfSemRegistrosOuComFalhaAvisa() {
        abrir();
        vm.baixarPdf();
        servidor.responder(PDF, null);
        assertEquals("Não há registros neste período.", mensagem());
        vm.baixarPdf();
        servidor.semRede(PDF);
        assertEquals("Falha de conexão!", mensagem());
        semEspaco = true;
        vm.baixarPdf();
        servidor.responder(PDF, ResponseBody.create("abc", MediaType.get("application/pdf")));
        assertEquals("Não foi possível salvar o PDF no aparelho.", mensagem());
        assertFalse(estado().baixandoPdf);
        assertNull(vm.pdf().getValue());
    }
}
