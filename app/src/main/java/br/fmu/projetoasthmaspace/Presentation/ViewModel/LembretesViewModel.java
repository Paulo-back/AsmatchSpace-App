package br.fmu.projetoasthmaspace.Presentation.ViewModel;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteInstancia;
import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteTemplate;
import br.fmu.projetoasthmaspace.Core.Util.DataLembrete;
import br.fmu.projetoasthmaspace.Data.Repository.LembreteRepository;
import br.fmu.projetoasthmaspace.Data.Repository.Resultado;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.EstadoLembretes.Filtro;

/** Estado e regras da tela de Lembretes. Continua vivo quando o celular gira. */
public class LembretesViewModel extends ViewModel {

    private final LembreteRepository repository;
    private final Supplier<String> hoje;

    private final MutableLiveData<EstadoLembretes> estado = new MutableLiveData<>();
    private final MutableLiveData<String> mensagem = new MutableLiveData<>();

    private List<LembreteInstancia> lembretes = new ArrayList<>();
    private final Set<String> diasAbertos = new HashSet<>();
    private Filtro filtro = Filtro.TODOS;
    private boolean editando = false;
    private boolean abrindoEdicao = false;
    /** A janela de lembrete, ou null se estiver fechada. */
    private RascunhoDeLembrete rascunho;
    private boolean salvando = false;

    private boolean carregando = false;
    private boolean carregado = false;
    private int periodo = 7;
    private int periodoCarregado = 7;
    /** Número do último carregamento pedido; as respostas dos anteriores são ignoradas. */
    private int ultimoPedido = 0;

    public LembretesViewModel(LembreteRepository repository, Supplier<String> hoje) {
        this.repository = repository;
        this.hoje = hoje;
        publicar();
    }

    // ── O que a tela observa ──

    public LiveData<EstadoLembretes> estado() {
        return estado;
    }

    /** Aviso a mostrar uma vez; depois de mostrar, chamar {@link #mensagemMostrada()}. */
    public LiveData<String> mensagem() {
        return mensagem;
    }

    public void mensagemMostrada() {
        mensagem.setValue(null);
    }

    // ── Lista ──

    /** Não repete um carregamento que já está em andamento. */
    public void carregar() {
        if (!carregando) recarregar();
    }

    /** Sempre pede de novo: o que estiver em andamento não tem a última mudança. */
    private void recarregar() {
        int pedido = ++ultimoPedido;
        int periodoPedido = periodo;
        carregando = true;
        publicar();

        repository.listar(periodoPedido, new Resultado<List<LembreteInstancia>>() {
            @Override
            public void sucesso(List<LembreteInstancia> lista) {
                if (pedido != ultimoPedido) return;
                lembretes = lista;
                periodoCarregado = periodoPedido;
                carregado = true;
                carregando = false;
                publicar();
            }

            @Override
            public void erro(String texto) {
                if (pedido != ultimoPedido) return;
                periodo = periodoCarregado; // a lista na tela continua a anterior
                carregando = false;
                publicar();
                mensagem.setValue(texto);
            }
        });
    }

    public void trocarPeriodo(int dias) {
        periodo = dias;
        recarregar();
    }

    /** Tocar de novo no filtro ativo volta a mostrar todos. */
    public void filtrar(Filtro escolhido) {
        filtro = escolhido == filtro ? Filtro.TODOS : escolhido;
        publicar();
    }

    public void alternarEdicao() {
        editando = !editando;
        publicar();
    }

    public boolean diaAberto(String data) {
        return diasAbertos.contains(data);
    }

    /** Abre ou fecha o dia e devolve se ele ficou aberto. */
    public boolean alternarDia(String data) {
        if (diasAbertos.remove(data)) return false;
        diasAbertos.add(data);
        return true;
    }

    // ── Janela de lembrete ──

    /** O que está na janela, ou null se ela estiver fechada. */
    public RascunhoDeLembrete rascunho() {
        return rascunho;
    }

    public void abrirNovo() {
        abrir(new RascunhoDeLembrete());
    }

    public void abrirEdicao(long templateId) {
        if (abrindoEdicao) return;
        abrindoEdicao = true;
        repository.buscar(templateId, new Resultado<LembreteTemplate>() {
            @Override
            public void sucesso(LembreteTemplate template) {
                abrindoEdicao = false;
                abrir(new RascunhoDeLembrete(template));
            }

            @Override
            public void erro(String texto) {
                abrindoEdicao = false;
                mensagem.setValue(texto);
            }
        });
    }

    /** Uma janela já aberta não perde o que foi digitado. */
    private void abrir(RascunhoDeLembrete novo) {
        if (rascunho != null) return;
        rascunho = novo;
        publicar();
    }

    public void descartar() {
        rascunho = null;
        publicar();
    }

    /** A janela só fecha quando o servidor confirmar. */
    public void salvar() {
        if (rascunho == null || salvando) return;
        String erro = rascunho.erro(hoje.get());
        if (erro != null) {
            mensagem.setValue(erro);
            return;
        }
        RascunhoDeLembrete enviado = rascunho;
        salvando = true;
        publicar();

        Resultado<LembreteTemplate> resultado = new Resultado<LembreteTemplate>() {
            @Override
            public void sucesso(LembreteTemplate salvo) {
                salvando = false;
                if (rascunho == enviado) rascunho = null; // a pessoa pode ter cancelado e aberto outra
                mensagem.setValue(enviado.editando() ? "Lembrete atualizado!" : "Lembrete salvo!");
                recarregar();
            }

            @Override
            public void erro(String texto) {
                salvando = false;
                publicar();
                mensagem.setValue(texto);
            }
        };
        if (enviado.editando()) repository.atualizar(enviado.id(), enviado.pedido(hoje.get()), resultado);
        else repository.criar(enviado.pedido(hoje.get()), resultado);
    }

    // ── Ações ──

    public void excluir(long templateId) {
        repository.excluir(templateId, avisarERecarregar("Lembrete excluído!"));
    }

    public void excluirDia(LembreteInstancia dia) {
        repository.excluirDia(dia, avisarERecarregar("Dia removido!"));
    }

    public void excluirDiaEProximos(LembreteInstancia dia) {
        repository.excluirDiaEProximos(dia, avisarERecarregar("Este e próximos removidos!"));
    }

    /** Marca na hora e desfaz se o servidor recusar. */
    public void concluir(LembreteInstancia lembrete) {
        if (lembrete.isConcluido()) return;
        long id = lembrete.instanciaId;
        String anterior = lembrete.status;
        mudarStatus(id, "CONCLUIDO");

        repository.concluir(id, new Resultado<Void>() {
            @Override
            public void sucesso(Void nada) {
                mudarStatus(id, "CONCLUIDO"); // a lista pode ter sido trocada por uma de antes
            }

            @Override
            public void erro(String texto) {
                mudarStatus(id, anterior);
                mensagem.setValue(texto);
            }
        });
    }

    private void mudarStatus(long instanciaId, String status) {
        for (LembreteInstancia l : lembretes) {
            if (l.instanciaId == instanciaId) l.status = status;
        }
        publicar();
    }

    private <T> Resultado<T> avisarERecarregar(String texto) {
        return new Resultado<T>() {
            @Override
            public void sucesso(T valor) {
                mensagem.setValue(texto);
                recarregar();
            }

            @Override
            public void erro(String erro) {
                mensagem.setValue(erro);
            }
        };
    }

    private void publicar() {
        estado.setValue(new EstadoLembretes(carregando, carregado, editando, rascunho != null, salvando, filtro, periodo,
                lembretes, hoje.get()));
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
            return (T) new LembretesViewModel(LembreteRepository.get(app),
                    () -> DataLembrete.hoje(System.currentTimeMillis()));
        }
    }
}
