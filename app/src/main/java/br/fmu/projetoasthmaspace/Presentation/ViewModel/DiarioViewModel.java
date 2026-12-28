package br.fmu.projetoasthmaspace.Presentation.ViewModel;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.LongSupplier;

import br.fmu.projetoasthmaspace.Core.Domain.Diario.DiarioParser;
import br.fmu.projetoasthmaspace.Core.Domain.Diario.DiarioRequest;
import br.fmu.projetoasthmaspace.Core.Domain.Diario.DiarioResponse;
import br.fmu.projetoasthmaspace.Core.Domain.Diario.HistoricoDiario;
import br.fmu.projetoasthmaspace.Core.Session.UserSessionManager;
import br.fmu.projetoasthmaspace.Core.Util.PaginaResponse;
import br.fmu.projetoasthmaspace.Data.Repository.ArquivosPdf;
import br.fmu.projetoasthmaspace.Data.Repository.ArquivosPdfAndroid;
import br.fmu.projetoasthmaspace.Data.Repository.DiarioRepository;
import br.fmu.projetoasthmaspace.Data.Repository.Resultado;
import br.fmu.projetoasthmaspace.Data.Service.Client.ApiClient;

/** Estado e regras da tela do Diário. Continua vivo quando o celular gira. */
public class DiarioViewModel extends ViewModel {

    private final DiarioRepository repository;
    private final LongSupplier relogio;

    private final MutableLiveData<EstadoDiario> estado = new MutableLiveData<>();
    private final MutableLiveData<String> mensagem = new MutableLiveData<>();
    private final MutableLiveData<Boolean> registrado = new MutableLiveData<>();
    private final MutableLiveData<ArquivosPdf.Salvo> pdf = new MutableLiveData<>();

    private HistoricoDiario diario = new HistoricoDiario();
    private int periodo = 1;

    /** Falta trazer a lista desde o começo; até ela chegar, a anterior continua valendo. */
    private boolean recomecar = true;
    private boolean buscando = false;
    /** Número da última busca; as respostas das anteriores são ignoradas. */
    private int ultimaBusca = 0;

    /** O dia em edição, ou null fora dela: a virada do dia não pode apagar o que está sendo digitado. */
    private String diaEmEdicao;
    /** O que já foi digitado em cada anotação, pelo id. */
    private final Map<Long, EdicaoDeAnotacao> edicoes = new LinkedHashMap<>();
    private int salvando = 0;
    private int falhas = 0;
    private String motivoDaFalha;

    /** A janela de nova anotação, ou null se estiver fechada. */
    private RascunhoDeAnotacao nova;
    private boolean registrando = false;
    private boolean baixandoPdf = false;

    /** @param relogio devolve o momento atual em milissegundos */
    public DiarioViewModel(DiarioRepository repository, LongSupplier relogio) {
        this.repository = repository;
        this.relogio = relogio;
        publicar();
    }

    // ── O que a tela observa ──

    public LiveData<EstadoDiario> estado() {
        return estado;
    }

    /** Aviso a mostrar uma vez; depois de mostrar, chamar {@link #mensagemMostrada()}. */
    public LiveData<String> mensagem() {
        return mensagem;
    }

    /** O servidor confirmou a anotação nova; depois de mostrar a lista, chamar {@link #registroVisto()}. */
    public LiveData<Boolean> registrado() {
        return registrado;
    }

    /** PDF a abrir uma vez; depois de abrir, chamar {@link #pdfAberto()}. */
    public LiveData<ArquivosPdf.Salvo> pdf() {
        return pdf;
    }

    public void mensagemMostrada() {
        mensagem.setValue(null);
    }

    public void registroVisto() {
        registrado.setValue(null);
    }

    public void pdfAberto() {
        pdf.setValue(null);
    }

    // ── Lista ──

    /** Ao mostrar a tela: confere o dia e traz só o que ainda falta. */
    public void carregar() {
        publicar();
        if (diaEmEdicao == null) buscar();
    }

    public void trocarPeriodo(int meses) {
        if (meses == periodo) return;
        periodo = meses;
        publicar();
        buscar();
    }

    private void recarregar() {
        recomecar = true;
        buscarDeNovo();
    }

    /** O que estiver em andamento é de antes da última mudança. */
    private void buscarDeNovo() {
        ultimaBusca++;
        buscando = false;
        buscar();
    }

    /** Baixa página por página até cobrir o período escolhido. */
    private void buscar() {
        if (buscando || !(recomecar || diario.faltaCarregar(inicioDoPeriodo()))) return;
        HistoricoDiario destino = recomecar ? new HistoricoDiario() : diario;
        int busca = ++ultimaBusca;
        buscando = true;
        publicar();

        repository.listar(destino.proximaPagina(), new Resultado<PaginaResponse<DiarioResponse>>() {
            @Override
            public void sucesso(PaginaResponse<DiarioResponse> pagina) {
                if (busca != ultimaBusca) return;
                destino.adicionar(pagina.getContent(), pagina.isLast());
                diario = destino;
                recomecar = false;
                buscando = false;
                publicar();
                buscar();
            }

            @Override
            public void erro(String texto) {
                if (busca != ultimaBusca) return;
                buscando = false;
                publicar();
                mensagem.setValue(texto);
            }
        });
    }

    // ── Nova anotação ──

    public void abrirNova() {
        if (nova != null) return;
        nova = new RascunhoDeAnotacao();
        publicar();
    }

    /** O que está na janela de nova anotação, ou null se ela estiver fechada. */
    public RascunhoDeAnotacao novaAnotacao() {
        return nova;
    }

    public void descartarNova() {
        nova = null;
        publicar();
    }

    public void registrar() {
        if (nova == null || registrando) return;
        if (!nova.completo()) {
            mensagem.setValue("Preencha todos os campos e escolha a intensidade");
            return;
        }
        if (nova.momento == null) nova.momento = relogio.getAsLong();
        RascunhoDeAnotacao enviada = nova;
        registrando = true;
        publicar();
        repository.registrar(new DiarioRequest(DiarioParser.dataDe(enviada.momento),
                DiarioParser.horarioDe(enviada.momento), enviada.titulo.trim(), enviada.intensidade,
                enviada.descricao.trim()), new Resultado<Void>() {
            @Override
            public void sucesso(Void nada) {
                registrando = false;
                if (nova == enviada) nova = null; // a pessoa pode ter cancelado e aberto outra
                registrado.setValue(true);
                mensagem.setValue("Sintoma registrado!");
                recarregar();
            }

            @Override
            public void erro(String texto) {
                registrando = false;
                publicar();
                mensagem.setValue(texto);
            }
        });
    }

    // ── Edição das anotações de hoje ──

    public void editar() {
        if (diaEmEdicao != null || carregando()) return;
        diaEmEdicao = hoje();
        publicar();
    }

    /** O que a pessoa já digitou nesta anotação, ou o que está gravado. */
    public EdicaoDeAnotacao edicaoDe(DiarioResponse r) {
        EdicaoDeAnotacao digitada = edicoes.get(r.getId());
        return digitada != null ? digitada
                : new EdicaoDeAnotacao(r.getId(), r.getTitulo(), r.getIntensidade(), r.getDescricao());
    }

    public void digitar(EdicaoDeAnotacao anotacao) {
        if (diaEmEdicao != null) edicoes.put(anotacao.id, anotacao);
    }

    /**
     * Envia só o que mudou. Se algo falhar, continua na edição para não perder o texto.
     *
     * @return o id da primeira anotação com campo vazio, e nesse caso nada é enviado, ou null
     */
    public Long salvarEdicao() {
        if (diaEmEdicao == null || salvando > 0) return null;

        Map<Long, DiarioRequest> envios = new LinkedHashMap<>();
        for (EdicaoDeAnotacao digitada : edicoes.values()) {
            EdicaoDeAnotacao a = digitada.semSobras();
            DiarioResponse original = diario.buscar(a.id);
            if (original == null || !mudou(a, original)) continue;
            if (a.titulo.isEmpty() || a.descricao.isEmpty()) return a.id;
            envios.put(a.id, pedido(a, original));
        }
        if (envios.isEmpty()) {
            sairDaEdicao();
            return null;
        }

        salvando = envios.size();
        falhas = 0;
        publicar();
        envios.forEach((id, dados) -> repository.atualizar(id, dados, new Resultado<DiarioResponse>() {
            @Override
            public void sucesso(DiarioResponse salva) {
                diario.atualizar(salva); // uma nova tentativa envia só o que faltou
                terminouUma();
            }

            @Override
            public void erro(String texto) {
                falhas++;
                motivoDaFalha = texto;
                terminouUma();
            }
        }));
        return null;
    }

    private static boolean mudou(EdicaoDeAnotacao a, DiarioResponse original) {
        return !a.titulo.equals(original.getTitulo())
                || !a.descricao.equals(original.getDescricao())
                || (a.intensidade != null && !a.intensidade.equals(original.getIntensidade()));
    }

    private static DiarioRequest pedido(EdicaoDeAnotacao a, DiarioResponse original) {
        String intensidade = a.intensidade != null ? a.intensidade : original.getIntensidade();
        return intensidade != null
                ? new DiarioRequest(original.getData(), original.getHorario(), a.titulo, intensidade, a.descricao)
                // Registro antigo sem intensidade escolhida: continua no formato antigo
                : new DiarioRequest(original.getData(), original.getHorario(), null, a.titulo, a.descricao);
    }

    private void terminouUma() {
        if (--salvando > 0) return;
        if (falhas == 0) {
            mensagem.setValue("Alterações salvas com sucesso!");
            sairDaEdicao();
            return;
        }
        publicar();
        mensagem.setValue(falhas == 1 ? motivoDaFalha
                : "Não foi possível salvar " + falhas + " anotações. Tente de novo.");
    }

    private void sairDaEdicao() {
        diaEmEdicao = null;
        edicoes.clear();
        recarregar();
    }

    public void excluir(long id) {
        repository.excluir(id, new Resultado<Void>() {
            @Override
            public void sucesso(Void nada) {
                diario.remover(id);
                publicar();
                mensagem.setValue("Anotação excluída");
                if (buscando) buscarDeNovo(); // as páginas do servidor andaram uma posição
            }

            @Override
            public void erro(String texto) {
                mensagem.setValue(texto);
            }
        });
    }

    // ── PDF ──

    public void baixarPdf() {
        if (baixandoPdf) return;
        baixandoPdf = true;
        publicar();
        String nome = "diario_sintomas_" + periodo + "meses_" + relogio.getAsLong() + ".pdf";
        repository.baixarPdf(periodo, nome, new Resultado<ArquivosPdf.Salvo>() {
            @Override
            public void sucesso(ArquivosPdf.Salvo salvo) {
                baixandoPdf = false;
                publicar();
                pdf.setValue(salvo);
            }

            @Override
            public void erro(String texto) {
                baixandoPdf = false;
                publicar();
                mensagem.setValue(texto);
            }
        });
    }

    // ── Estado ──

    private String hoje() {
        return DiarioParser.dataDe(relogio.getAsLong());
    }

    private String inicioDoPeriodo() {
        return DiarioParser.mesesAtras(periodo, relogio.getAsLong());
    }

    private boolean carregando() {
        return buscando && recomecar;
    }

    private void publicar() {
        estado.setValue(new EstadoDiario(carregando(), diaEmEdicao != null, salvando > 0, nova != null, registrando,
                baixandoPdf, periodo, diaEmEdicao != null ? diaEmEdicao : hoje(),
                diario.desde(inicioDoPeriodo())));
    }

    /** Ensina o Android a criar o ViewModel com o Repository do app. */
    public static class Fabrica implements ViewModelProvider.Factory {

        private final Context app;

        public Fabrica(Context context) {
            this.app = context.getApplicationContext();
        }

        @NonNull
        @Override
        @SuppressWarnings("unchecked")
        public <T extends ViewModel> T create(@NonNull Class<T> tipo) {
            return (T) new DiarioViewModel(new DiarioRepository(ApiClient.getApiService(app),
                    new ArquivosPdfAndroid(app), () -> new UserSessionManager(app).getToken()),
                    System::currentTimeMillis);
        }
    }
}
