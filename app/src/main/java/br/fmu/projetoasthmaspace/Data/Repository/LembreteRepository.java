package br.fmu.projetoasthmaspace.Data.Repository;

import android.content.Context;

import androidx.annotation.NonNull;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteInstancia;
import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteTemplate;
import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteTemplateRequest;
import br.fmu.projetoasthmaspace.Core.Session.UserSessionManager;
import br.fmu.projetoasthmaspace.Core.Util.LembreteAgendado;
import br.fmu.projetoasthmaspace.Data.Service.Client.ApiClient;
import br.fmu.projetoasthmaspace.Data.Service.Client.ApiService;
import br.fmu.projetoasthmaspace.exception.ErroPadrao;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Lembretes no servidor e os alarmes correspondentes no aparelho.
 * Não depende de tela: o alarme é ajustado mesmo que ela feche antes de o servidor responder.
 */
public class LembreteRepository {

    private static final String SEM_CONEXAO = "Falha de conexão!";

    private static LembreteRepository instancia;

    private final ApiService api;
    private final AlarmesDeLembrete alarmes;
    private final Supplier<String> sessao;

    /** Quantas vezes os lembretes mudaram, para não ajustar alarmes com uma lista já antiga. */
    private int mudancas = 0;

    /** @param sessao devolve o token atual, ou null se ninguém estiver na conta */
    public LembreteRepository(ApiService api, AlarmesDeLembrete alarmes, Supplier<String> sessao) {
        this.api = api;
        this.alarmes = alarmes;
        this.sessao = sessao;
    }

    /** Uma só para o app inteiro. */
    public static synchronized LembreteRepository get(Context context) {
        if (instancia == null) {
            Context app = context.getApplicationContext();
            instancia = new LembreteRepository(ApiClient.getApiService(app), new AlarmesAndroid(app),
                    () -> new UserSessionManager(app).getToken());
        }
        return instancia;
    }

    /** Traz os lembretes do período e aproveita para conferir os alarmes do aparelho. */
    public void listar(int diasPassados, Resultado<List<LembreteInstancia>> resultado) {
        chamar(api.listarInstanciasPorPeriodo(diasPassados), true, "Erro ao buscar lembretes", lista -> {
            alarmes.migrarAntigos(lista);
            conferirAlarmes();
        }, resultado);
    }

    public void listarHoje(Resultado<List<LembreteInstancia>> resultado) {
        chamar(api.instanciasDeHoje(), true, "Erro ao buscar as tarefas", null, resultado);
    }

    /** A lista só traz o item do dia; a edição precisa do lembrete inteiro, com repetição e datas. */
    public void buscar(long templateId, Resultado<LembreteTemplate> resultado) {
        String erro = "Não foi possível abrir o lembrete.";
        chamar(api.listarTemplates(), true, erro, null, new Resultado<List<LembreteTemplate>>() {
            @Override
            public void sucesso(List<LembreteTemplate> templates) {
                for (LembreteTemplate t : templates) {
                    if (t.id == templateId) {
                        resultado.sucesso(t);
                        return;
                    }
                }
                resultado.erro(erro);
            }

            @Override
            public void erro(String mensagem) {
                resultado.erro(mensagem);
            }
        });
    }

    public void criar(LembreteTemplateRequest dados, Resultado<LembreteTemplate> resultado) {
        chamar(api.criarTemplate(dados), true, "Erro ao salvar", criado -> {
            mudancas++;
            alarmes.agendar(criado);
        }, resultado);
    }

    public void atualizar(long templateId, LembreteTemplateRequest dados, Resultado<LembreteTemplate> resultado) {
        chamar(api.atualizarTemplate(templateId, dados), true, "Erro ao atualizar", salvo -> {
            mudancas++;
            alarmes.cancelar(templateId);
            // O servidor pode ajustar a data inicial: o alarme segue o que ele confirmou
            alarmes.agendar(salvo);
        }, resultado);
    }

    public void excluir(long templateId, Resultado<Void> resultado) {
        chamar(api.deletarTemplate(templateId), false, "Erro ao excluir", nada -> {
            mudancas++;
            alarmes.cancelar(templateId);
            alarmes.limparHistorico(templateId);
        }, resultado);
    }

    public void excluirDia(LembreteInstancia dia, Resultado<Void> resultado) {
        chamar(api.deletarInstancia(dia.instanciaId), false, "Erro ao remover", nada -> {
            mudancas++;
            alarmes.pularDia(dia.templateId, dia.data);
        }, resultado);
    }

    public void excluirDiaEProximos(LembreteInstancia dia, Resultado<Void> resultado) {
        chamar(api.deletarInstanciaEFuturas(dia.instanciaId), false, "Erro ao remover", nada -> {
            mudancas++;
            alarmes.cancelar(dia.templateId);
            conferirAlarmes(); // os dias anteriores ao removido continuam valendo
        }, resultado);
    }

    public void concluir(long instanciaId, Resultado<Void> resultado) {
        chamar(api.atualizarStatus(instanciaId, "CONCLUIDO"), false, "Erro ao concluir", null, resultado);
    }

    public void reabrir(long instanciaId, Resultado<Void> resultado) {
        chamar(api.atualizarStatus(instanciaId, "PENDENTE"), false, "Erro ao reabrir", null, resultado);
    }

    /** Cancela alarmes de lembretes que não existem mais e recria os que faltam, como depois de um novo login. */
    private void conferirAlarmes() {
        int antes = mudancas;
        chamar(api.listarTemplates(), true, "", templates -> {
            if (antes != mudancas) return; // a lista é de antes da mudança; o próximo carregamento confere

            Set<Long> existentes = new HashSet<>();
            for (LembreteTemplate t : templates) existentes.add(t.id);

            for (LembreteAgendado salvo : alarmes.salvos()) {
                if (existentes.contains(salvo.templateId)) continue;
                alarmes.cancelar(salvo.templateId);
                alarmes.limparHistorico(salvo.templateId);
            }
            for (LembreteTemplate t : templates) {
                LembreteAgendado salvo = alarmes.salvo(t.id);
                // Versões antigas não guardavam os dias da semana e perdiam a data final
                if (salvo == null || !salvo.mesmaRepeticao(t.tipoRecorrencia, t.diasSemana, t.dataFim)) {
                    alarmes.cancelar(t.id); // inclui registros ilegíveis
                    alarmes.agendar(t);
                }
            }
        }, null); // sem rede não ajusta nada: nunca cancelar por falta de informação
    }

    /**
     * @param noAparelho o que ajustar no aparelho antes de avisar a tela, ou null
     * @param resultado  quem espera a resposta, ou null
     */
    private <T> void chamar(Call<T> chamada, boolean exigeDados, String erro,
                            Consumer<T> noAparelho, Resultado<T> resultado) {
        String conta = sessao.get();
        chamada.enqueue(new Callback<T>() {
            @Override
            public void onResponse(@NonNull Call<T> call, @NonNull Response<T> response) {
                if (!mesmaConta(conta)) return;
                // Exclusão e conclusão não trazem dados; nas outras, resposta vazia é erro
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
                if (resultado != null && mesmaConta(conta)) resultado.erro(SEM_CONEXAO);
            }
        });
    }

    /** Quem saiu da conta não pode deixar alarmes para a próxima pessoa. */
    private boolean mesmaConta(String conta) {
        return conta != null && Objects.equals(conta, sessao.get());
    }
}
