package br.fmu.projetoasthmaspace.Presentation.ViewModel;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import java.util.List;

import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteInstancia;
import br.fmu.projetoasthmaspace.Data.Repository.LembreteRepository;
import br.fmu.projetoasthmaspace.Data.Repository.Resultado;

/** Estado e regras da tela de Tarefas. Continua vivo quando o celular gira. */
public class TarefasViewModel extends ViewModel {

    private final LembreteRepository repository;

    private final MutableLiveData<EstadoTarefas> estado = new MutableLiveData<>();
    private final MutableLiveData<String> mensagem = new MutableLiveData<>();

    private List<LembreteInstancia> tarefas; // null até a primeira resposta
    private boolean carregando = false;
    /** Quantas vezes uma tarefa mudou, para não mostrar uma lista pedida antes da mudança. */
    private int mudancas = 0;

    public TarefasViewModel(LembreteRepository repository) {
        this.repository = repository;
        publicar();
    }

    public LiveData<EstadoTarefas> estado() {
        return estado;
    }

    /** Aviso a mostrar uma vez; depois de mostrar, chamar {@link #mensagemMostrada()}. */
    public LiveData<String> mensagem() {
        return mensagem;
    }

    public void mensagemMostrada() {
        mensagem.setValue(null);
    }

    /** Não repete um carregamento que já está em andamento. */
    public void carregar() {
        if (carregando) return;
        carregando = true;
        publicar();
        pedirLista();
    }

    private void pedirLista() {
        int antes = mudancas;
        repository.listarHoje(new Resultado<List<LembreteInstancia>>() {
            @Override
            public void sucesso(List<LembreteInstancia> lista) {
                if (antes != mudancas) {
                    pedirLista();
                    return;
                }
                tarefas = lista;
                carregando = false;
                publicar();
            }

            @Override
            public void erro(String texto) {
                carregando = false;
                publicar();
                mensagem.setValue(texto);
            }
        });
    }

    public void concluir(LembreteInstancia tarefa) {
        if (tarefa.isConcluido()) return;
        mudar(tarefa, "CONCLUIDO");
    }

    public void reabrir(LembreteInstancia tarefa) {
        if (!tarefa.isConcluido()) return;
        mudar(tarefa, "PENDENTE");
    }

    /** Muda na hora e desfaz se o servidor recusar. */
    private void mudar(LembreteInstancia tarefa, String novo) {
        long id = tarefa.instanciaId;
        String anterior = tarefa.status;
        aplicar(id, novo);

        Resultado<Void> resultado = new Resultado<Void>() {
            @Override
            public void sucesso(Void nada) {
                aplicar(id, novo);
            }

            @Override
            public void erro(String texto) {
                aplicar(id, anterior);
                mensagem.setValue(texto);
            }
        };
        if (novo.equals("CONCLUIDO")) repository.concluir(id, resultado);
        else repository.reabrir(id, resultado);
    }

    private void aplicar(long instanciaId, String status) {
        mudancas++;
        if (tarefas == null) return;
        for (LembreteInstancia t : tarefas) {
            if (t.instanciaId == instanciaId) t.status = status;
        }
        publicar();
    }

    private void publicar() {
        estado.setValue(new EstadoTarefas(carregando, tarefas));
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
            return (T) new TarefasViewModel(LembreteRepository.get(app));
        }
    }
}
