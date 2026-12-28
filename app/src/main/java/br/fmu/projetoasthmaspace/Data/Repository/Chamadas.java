package br.fmu.projetoasthmaspace.Data.Repository;

import androidx.annotation.NonNull;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

import br.fmu.projetoasthmaspace.exception.ErroPadrao;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Pedidos ao servidor, com o tratamento de erro comum a todos os repositórios. */
class Chamadas {

    private static final String SEM_CONEXAO = "Falha de conexão!";

    private final Supplier<String> sessao;

    /** @param sessao devolve o token atual, ou null se ninguém estiver na conta */
    Chamadas(Supplier<String> sessao) {
        this.sessao = sessao;
    }

    <T> void fazer(Call<T> chamada, boolean exigeDados, String erro,
                   Consumer<T> noAparelho, Resultado<T> resultado) {
        fazer(chamada, exigeDados, erro, SEM_CONEXAO, noAparelho, resultado);
    }

    /**
     * @param exigeDados se a resposta vazia é um erro; exclusões, por exemplo, não trazem dados
     * @param noAparelho o que ajustar no aparelho antes de avisar a tela, ou null
     * @param resultado  quem espera a resposta, ou null
     */
    <T> void fazer(Call<T> chamada, boolean exigeDados, String erro, String semConexao,
                   Consumer<T> noAparelho, Resultado<T> resultado) {
        String conta = sessao.get();
        chamada.enqueue(new Callback<T>() {
            @Override
            public void onResponse(@NonNull Call<T> call, @NonNull Response<T> response) {
                if (!mesmaConta(conta)) return;
                boolean faltamDados = exigeDados && response.body() == null;
                if (!response.isSuccessful() || faltamDados) {
                    if (resultado != null) {
                        resultado.erro(ErroPadrao.mensagem(response, erro + " (" + response.code() + ")"));
                    }
                    return;
                }
                if (noAparelho != null) noAparelho.accept(response.body());
                if (resultado != null) resultado.sucesso(response.body());
            }

            @Override
            public void onFailure(@NonNull Call<T> call, @NonNull Throwable t) {
                if (resultado != null && mesmaConta(conta)) resultado.erro(semConexao);
            }
        });
    }

    /** O que uma pessoa pediu não pode mexer no aparelho nem na tela de quem entrar depois. */
    private boolean mesmaConta(String conta) {
        return conta != null && Objects.equals(conta, sessao.get());
    }
}
